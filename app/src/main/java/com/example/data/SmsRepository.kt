package com.example.data

import com.example.data.local.AppDatabase
import com.example.data.local.dao.ThreadSearchHit
import com.example.data.local.entity.BlockedNumberEntity
import com.example.data.local.entity.MessageCategory
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.MessageStatus
import com.example.data.local.entity.QuickReplyEntity
import com.example.data.local.entity.ScheduledMessageEntity
import com.example.data.local.entity.ScheduledStatus
import com.example.data.local.entity.ThreadEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.SmsClassifier
import com.example.platform.DeviceContact
import com.example.platform.ScheduledSmsManager
import com.example.platform.SmsPlatformBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class ConversationFilter(val label: String) {
  ALL("All"),
  UNREAD("Unread"),
  PINNED("Pinned"),
  PERSONAL("Personal"),
  OTP("OTP & Codes"),
  TRANSACTION("Transactions"),
  PROMOTION("Promotions"),
}

enum class DateRangePreset(val label: String) {
  ANY("Any time"),
  TODAY("Today"),
  LAST_7_DAYS("7 days"),
  LAST_30_DAYS("30 days"),
  CUSTOM("Custom"),
}

data class SearchFilterCriteria(
  val query: String = "",
  val filter: ConversationFilter = ConversationFilter.ALL,
  val datePreset: DateRangePreset = DateRangePreset.ANY,
  val customStartMillis: Long? = null,
  val customEndMillis: Long? = null,
)

class SmsRepository(
  private val database: AppDatabase,
  private val platformBridge: SmsPlatformBridge,
  private val scheduledSmsManager: ScheduledSmsManager,
  private val preferencesRepository: UserPreferencesRepository,
) {
  private val threadDao = database.threadDao()
  private val messageDao = database.messageDao()
  private val scheduledDao = database.scheduledMessageDao()
  private val quickReplyDao = database.quickReplyDao()
  private val blockedDao = database.blockedNumberDao()
  private val syncMutex = Mutex()

  fun searchConversations(criteria: SearchFilterCriteria): Flow<List<ThreadSearchHit>> {
    val (startMillis, endMillis) = resolveDateBounds(criteria)
    val messageCategory =
      when (criteria.filter) {
        ConversationFilter.PERSONAL -> MessageCategory.PERSONAL
        ConversationFilter.OTP -> MessageCategory.OTP
        ConversationFilter.TRANSACTION -> MessageCategory.TRANSACTION
        ConversationFilter.PROMOTION -> MessageCategory.PROMOTION
        else -> null
      }
    return threadDao.searchActiveThreads(
      query = criteria.query.trim(),
      startMillis = startMillis,
      endMillis = endMillis,
      messageCategory = messageCategory,
      onlyUnread = criteria.filter == ConversationFilter.UNREAD,
      onlyPinned = criteria.filter == ConversationFilter.PINNED,
    )
  }

  private fun resolveDateBounds(criteria: SearchFilterCriteria): Pair<Long?, Long?> {
    val now = System.currentTimeMillis()
    val dayMillis = 86_400_000L
    return when (criteria.datePreset) {
      DateRangePreset.ANY -> null to null
      DateRangePreset.TODAY -> {
        val cal =
          java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
          }
        cal.timeInMillis to null
      }
      DateRangePreset.LAST_7_DAYS -> (now - 7 * dayMillis) to null
      DateRangePreset.LAST_30_DAYS -> (now - 30 * dayMillis) to null
      DateRangePreset.CUSTOM -> criteria.customStartMillis to criteria.customEndMillis
    }
  }

  fun observeArchivedThreads(): Flow<List<ThreadEntity>> = threadDao.observeArchivedThreads()

  fun observeThread(threadId: Long): Flow<ThreadEntity?> = threadDao.observeThread(threadId)

  fun observeMessages(threadId: Long): Flow<List<MessageEntity>> =
    messageDao.observeMessagesForThread(threadId)

  fun observeStarredMessages(): Flow<List<MessageEntity>> = messageDao.observeStarredMessages()

  fun observePendingScheduled(): Flow<List<ScheduledMessageEntity>> =
    scheduledDao.observePendingMessages()

  fun observeAllScheduled(): Flow<List<ScheduledMessageEntity>> =
    scheduledDao.observeAllScheduledMessages()

  fun observePendingScheduledCount(): Flow<Int> = scheduledDao.observePendingCount()

  fun observePendingForThread(threadId: Long): Flow<List<ScheduledMessageEntity>> =
    scheduledDao.observePendingForThread(threadId)

  fun observeQuickReplies(): Flow<List<QuickReplyEntity>> = quickReplyDao.observeQuickReplies()

  fun observeBlockedNumbers(): Flow<List<BlockedNumberEntity>> = blockedDao.observeBlockedNumbers()

  suspend fun syncFromDevice() =
    withContext(Dispatchers.IO) {
      syncMutex.withLock {
        val records = platformBridge.loadSystemSmsRecords()
        if (records.isEmpty()) return@withLock

        val contacts = platformBridge.loadDeviceContacts().associateBy { it.normalizedNumber }
        val existingIds = messageDao.getAllSystemIds().toHashSet()
        val existingThreads = threadDao.getAllThreadsOnce().associateBy { it.threadId }

        val newMessages =
          records
            .filter { it.systemSmsId !in existingIds }
            .map { rec ->
              val norm = SmsClassifier.normalizePhoneNumber(rec.address)
              val isContact = contacts.containsKey(norm)
              MessageEntity(
                systemSmsId = rec.systemSmsId,
                threadId = rec.threadId,
                address = rec.address,
                body = rec.body,
                timestamp = rec.timestamp,
                isIncoming = rec.isIncoming,
                status = rec.status,
                isRead = rec.isRead,
                category = SmsClassifier.classify(rec.body, isContact),
                extractedOtp = SmsClassifier.extractOtp(rec.body),
              )
            }
        if (newMessages.isNotEmpty()) {
          messageDao.insertSyncedMessages(newMessages)
        }

        val grouped = records.groupBy { it.threadId }
        val updatedThreads =
          grouped.map { (threadId, threadRecords) ->
            val latest = threadRecords.maxBy { it.timestamp }
            val norm = SmsClassifier.normalizePhoneNumber(latest.address)
            val contact = contacts[norm]
            val existing = existingThreads[threadId]
            val unreadCount = threadRecords.count { it.isIncoming && !it.isRead }
            val primaryCat = SmsClassifier.classify(latest.body, contact != null)

            ThreadEntity(
              threadId = threadId,
              address = latest.address,
              normalizedAddress = norm,
              displayName = contact?.displayName ?: existing?.displayName ?: latest.address,
              snippet = latest.body,
              lastTimestamp = latest.timestamp,
              unreadCount = unreadCount,
              isPinned = existing?.isPinned ?: false,
              isArchived = existing?.isArchived ?: false,
              isMuted = existing?.isMuted ?: false,
              isContact = contact != null,
              primaryCategory = primaryCat,
              draftText = existing?.draftText ?: "",
            )
          }
        if (updatedThreads.isNotEmpty()) {
          threadDao.upsertThreads(updatedThreads)
        }
      }
    }

  suspend fun getOrCreateThreadForRecipient(address: String, displayName: String? = null): Long =
    withContext(Dispatchers.IO) {
      val norm = SmsClassifier.normalizePhoneNumber(address)
      val existing = threadDao.getThreadByNormalizedAddress(norm)
      if (existing != null) return@withContext existing.threadId

      val contacts = platformBridge.loadDeviceContacts().associateBy { it.normalizedNumber }
      val contact = contacts[norm]
      val threadId = platformBridge.getOrCreateSystemThreadId(address)
      val resolvedName = displayName?.takeIf { it.isNotBlank() } ?: contact?.displayName ?: address
      threadDao.upsertThread(
        ThreadEntity(
          threadId = threadId,
          address = address,
          normalizedAddress = norm,
          displayName = resolvedName,
          snippet = "",
          lastTimestamp = System.currentTimeMillis(),
          isContact = contact != null,
          primaryCategory =
            if (contact != null) MessageCategory.PERSONAL else MessageCategory.OTHER,
        )
      )
      threadId
    }

  suspend fun sendMessageNow(
    threadId: Long,
    address: String,
    displayName: String,
    body: String,
    scheduledId: Long? = null,
  ): Result<Long> =
    withContext(Dispatchers.IO) {
      val cleanBody = body.trim()
      if (cleanBody.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Empty body"))
      val norm = SmsClassifier.normalizePhoneNumber(address)
      val existingThread = threadDao.getThread(threadId)
      val now = System.currentTimeMillis()
      val category = SmsClassifier.classify(cleanBody, existingThread?.isContact == true)

      val msgId =
        messageDao.insertMessage(
          MessageEntity(
            threadId = threadId,
            address = address,
            body = cleanBody,
            timestamp = now,
            isIncoming = false,
            status = MessageStatus.SENDING,
            isRead = true,
            category = category,
          )
        )

      threadDao.upsertThread(
        (existingThread
            ?: ThreadEntity(
              threadId = threadId,
              address = address,
              normalizedAddress = norm,
              displayName = displayName.ifBlank { address },
              snippet = cleanBody,
              lastTimestamp = now,
            ))
          .copy(
            snippet = cleanBody,
            lastTimestamp = now,
            draftText = "",
            isArchived = false,
            primaryCategory = category,
          )
      )

      val prefs = preferencesRepository.preferencesFlow.first()
      val sendResult =
        platformBridge.sendPlatformSms(
          address = address,
          body = cleanBody,
          localMessageId = msgId,
          scheduledId = scheduledId,
          requestDeliveryReport = prefs.deliveryReportsEnabled,
        )
      sendResult.fold(
        onSuccess = { sysId ->
          if (sysId != null) {
            messageDao.updateStatus(msgId, MessageStatus.SENT, sysId)
          }
          Result.success(msgId)
        },
        onFailure = { err ->
          messageDao.updateStatus(msgId, MessageStatus.FAILED)
          Result.failure(err)
        },
      )
    }

  suspend fun retryMessage(messageId: Long): Result<Unit> =
    withContext(Dispatchers.IO) {
      val msg = messageDao.getMessageById(messageId) ?: return@withContext Result.failure(IllegalStateException("Message not found"))
      messageDao.updateStatus(msg.id, MessageStatus.SENDING)
      val prefs = preferencesRepository.preferencesFlow.first()
      val result =
        platformBridge.sendPlatformSms(
          address = msg.address,
          body = msg.body,
          localMessageId = msg.id,
          requestDeliveryReport = prefs.deliveryReportsEnabled,
        )
      result.fold(
        onSuccess = { sysId ->
          if (sysId != null) messageDao.updateStatus(msg.id, MessageStatus.SENT, sysId)
          Result.success(Unit)
        },
        onFailure = { err ->
          messageDao.updateStatus(msg.id, MessageStatus.FAILED)
          Result.failure(err)
        },
      )
    }

  suspend fun handleSmsDeliveryBroadcast(messageId: Long, status: MessageStatus, scheduledId: Long?) =
    withContext(Dispatchers.IO) {
      if (messageId > 0) {
        messageDao.updateStatus(messageId, status)
      }
      if (scheduledId != null && scheduledId > 0) {
        val schedStatus =
          if (status == MessageStatus.FAILED) ScheduledStatus.FAILED else ScheduledStatus.SENT
        scheduledDao.updateStatus(
          scheduledId,
          schedStatus,
          if (status == MessageStatus.FAILED) "Carrier or permission failure" else null,
        )
      }
    }

  suspend fun handleIncomingSms(address: String, body: String, timestamp: Long, writeToProvider: Boolean) =
    withContext(Dispatchers.IO) {
      val norm = SmsClassifier.normalizePhoneNumber(address)
      if (blockedDao.isBlocked(norm)) return@withContext

      val contacts = platformBridge.loadDeviceContacts().associateBy { it.normalizedNumber }
      val contact = contacts[norm]
      val threadId = platformBridge.getOrCreateSystemThreadId(address)
      val existingThread = threadDao.getThread(threadId)

      val systemSmsId =
        if (writeToProvider) {
          platformBridge.insertInboxToSystemProviderIfDefault(address, body, timestamp)
        } else null

      // Avoid duplicating if ContentObserver/sync already stored this exact system message
      if (systemSmsId != null && messageDao.getBySystemId(systemSmsId) != null) {
        return@withContext
      }

      val category = SmsClassifier.classify(body, contact != null)
      messageDao.insertMessage(
        MessageEntity(
          systemSmsId = systemSmsId,
          threadId = threadId,
          address = address,
          body = body,
          timestamp = timestamp,
          isIncoming = true,
          status = MessageStatus.RECEIVED,
          isRead = false,
          category = category,
          extractedOtp = SmsClassifier.extractOtp(body),
        )
      )

      val senderName = contact?.displayName ?: existingThread?.displayName ?: address
      threadDao.upsertThread(
        (existingThread
            ?: ThreadEntity(
              threadId = threadId,
              address = address,
              normalizedAddress = norm,
              displayName = senderName,
              snippet = body,
              lastTimestamp = timestamp,
            ))
          .copy(
            displayName = senderName,
            snippet = body,
            lastTimestamp = timestamp,
            unreadCount = (existingThread?.unreadCount ?: 0) + 1,
            isArchived = false,
            isContact = contact != null,
            primaryCategory = category,
          )
      )

      val prefs = preferencesRepository.preferencesFlow.first()
      if (existingThread?.isMuted != true) {
        platformBridge.showIncomingNotification(threadId, senderName, body, prefs.notificationsEnabled)
      }
    }

  // --- Scheduled Messages Management ---

  suspend fun scheduleMessage(
    threadId: Long,
    address: String,
    displayName: String,
    body: String,
    scheduledAtMillis: Long,
  ): Long =
    withContext(Dispatchers.IO) {
      val id =
        scheduledDao.insert(
          ScheduledMessageEntity(
            threadId = threadId,
            address = address,
            displayName = displayName.ifBlank { address },
            body = body.trim(),
            scheduledAtMillis = scheduledAtMillis,
            status = ScheduledStatus.PENDING,
          )
        )
      scheduledSmsManager.scheduleDispatch(id, scheduledAtMillis)
      id
    }

  suspend fun updateScheduledMessage(
    id: Long,
    newBody: String,
    newScheduledAtMillis: Long,
  ) =
    withContext(Dispatchers.IO) {
      val current = scheduledDao.getById(id) ?: return@withContext
      scheduledSmsManager.cancelDispatch(id)
      val updated =
        current.copy(
          body = newBody.trim(),
          scheduledAtMillis = newScheduledAtMillis,
          status = ScheduledStatus.PENDING,
          errorMessage = null,
        )
      scheduledDao.update(updated)
      scheduledSmsManager.scheduleDispatch(id, newScheduledAtMillis)
    }

  suspend fun cancelScheduledMessage(id: Long): ScheduledMessageEntity? =
    withContext(Dispatchers.IO) {
      val current = scheduledDao.getById(id) ?: return@withContext null
      scheduledSmsManager.cancelDispatch(id)
      scheduledDao.updateStatus(id, ScheduledStatus.CANCELLED)
      current
    }

  suspend fun restoreScheduledMessage(previous: ScheduledMessageEntity) =
    withContext(Dispatchers.IO) {
      val restored = previous.copy(status = ScheduledStatus.PENDING, errorMessage = null)
      scheduledDao.update(restored)
      scheduledSmsManager.scheduleDispatch(restored.id, restored.scheduledAtMillis)
    }

  suspend fun deleteScheduledRecord(id: Long) =
    withContext(Dispatchers.IO) {
      scheduledSmsManager.cancelDispatch(id)
      scheduledDao.deleteById(id)
    }

  suspend fun cancelAllPendingScheduled() =
    withContext(Dispatchers.IO) {
      val pending = scheduledDao.getPendingOnce()
      pending.forEach { scheduledSmsManager.cancelDispatch(it.id) }
      scheduledDao.cancelAllPending()
    }

  suspend fun executeScheduledMessage(id: Long) =
    withContext(Dispatchers.IO) {
      val item = scheduledDao.getById(id) ?: return@withContext
      if (item.status != ScheduledStatus.PENDING) return@withContext
      scheduledDao.updateStatus(id, ScheduledStatus.SENDING)
      val result =
        sendMessageNow(
          threadId = item.threadId,
          address = item.address,
          displayName = item.displayName,
          body = item.body,
          scheduledId = item.id,
        )
      if (result.isSuccess) {
        scheduledDao.updateStatus(id, ScheduledStatus.SENT)
      } else {
        scheduledDao.updateStatus(
          id,
          ScheduledStatus.FAILED,
          result.exceptionOrNull()?.localizedMessage ?: "Failed to send SMS",
        )
      }
    }

  suspend fun sendScheduledNow(id: Long): Result<Unit> =
    withContext(Dispatchers.IO) {
      val item = scheduledDao.getById(id) ?: return@withContext Result.failure(IllegalStateException("Scheduled message missing"))
      scheduledSmsManager.cancelDispatch(id)
      scheduledDao.updateStatus(id, ScheduledStatus.SENDING)
      val res =
        sendMessageNow(
          threadId = item.threadId,
          address = item.address,
          displayName = item.displayName,
          body = item.body,
          scheduledId = item.id,
        )
      if (res.isSuccess) {
        scheduledDao.updateStatus(id, ScheduledStatus.SENT)
        Result.success(Unit)
      } else {
        val err = res.exceptionOrNull() ?: IllegalStateException("Send failed")
        scheduledDao.updateStatus(id, ScheduledStatus.FAILED, err.localizedMessage)
        Result.failure(err)
      }
    }

  suspend fun rescheduleAllPendingAlarms() =
    withContext(Dispatchers.IO) {
      val pending = scheduledDao.getPendingOnce()
      val now = System.currentTimeMillis()
      for (item in pending) {
        if (item.scheduledAtMillis <= now) {
          executeScheduledMessage(item.id)
        } else {
          scheduledSmsManager.scheduleDispatch(item.id, item.scheduledAtMillis)
        }
      }
    }

  // --- Thread & Message Actions ---

  suspend fun togglePin(threadId: Long, pinned: Boolean) =
    withContext(Dispatchers.IO) { threadDao.setPinned(threadId, pinned) }

  suspend fun setArchived(threadId: Long, archived: Boolean) =
    withContext(Dispatchers.IO) { threadDao.setArchived(threadId, archived) }

  suspend fun toggleMuted(threadId: Long, muted: Boolean) =
    withContext(Dispatchers.IO) { threadDao.setMuted(threadId, muted) }

  suspend fun saveDraft(threadId: Long, draft: String) =
    withContext(Dispatchers.IO) { threadDao.updateDraft(threadId, draft) }

  suspend fun markThreadRead(threadId: Long) =
    withContext(Dispatchers.IO) {
      messageDao.markThreadRead(threadId)
      threadDao.updateUnreadCount(threadId, 0)
      platformBridge.markSystemThreadReadIfDefault(threadId)
    }

  suspend fun markThreadUnread(threadId: Long) =
    withContext(Dispatchers.IO) {
      messageDao.markLatestUnread(threadId)
      threadDao.updateUnreadCount(threadId, 1)
    }

  suspend fun toggleStarred(messageId: Long, starred: Boolean) =
    withContext(Dispatchers.IO) { messageDao.setStarred(messageId, starred) }

  suspend fun deleteMessage(messageId: Long) =
    withContext(Dispatchers.IO) { messageDao.deleteMessage(messageId) }

  suspend fun deleteThread(threadId: Long) =
    withContext(Dispatchers.IO) {
      messageDao.deleteMessagesForThread(threadId)
      threadDao.deleteThread(threadId)
      platformBridge.deleteSystemThreadIfDefault(threadId)
    }

  suspend fun blockNumber(address: String) =
    withContext(Dispatchers.IO) {
      val norm = SmsClassifier.normalizePhoneNumber(address)
      if (norm.isNotEmpty()) {
        blockedDao.block(BlockedNumberEntity(normalizedAddress = norm, rawAddress = address))
      }
    }

  suspend fun unblockNumber(normalizedAddress: String) =
    withContext(Dispatchers.IO) { blockedDao.unblock(normalizedAddress) }

  suspend fun saveQuickReply(title: String, body: String, existingId: Long = 0L) =
    withContext(Dispatchers.IO) {
      quickReplyDao.insert(QuickReplyEntity(id = existingId, title = title.trim(), body = body.trim()))
    }

  suspend fun deleteQuickReply(id: Long) =
    withContext(Dispatchers.IO) { quickReplyDao.deleteById(id) }

  suspend fun loadContacts(): List<DeviceContact> = platformBridge.loadDeviceContacts()
}
