package com.example.platform

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.role.RoleManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.MessageStatus
import com.example.domain.SmsClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

data class DeviceContact(
  val id: Long,
  val displayName: String,
  val phoneNumber: String,
  val normalizedNumber: String,
)

data class PermissionStatus(
  val hasReadSms: Boolean,
  val hasSendSms: Boolean,
  val hasReceiveSms: Boolean,
  val hasReadContacts: Boolean,
  val hasNotifications: Boolean,
  val isDefaultSmsApp: Boolean,
) {
  val hasCoreSmsPermissions: Boolean
    get() = hasReadSms && hasSendSms && hasReceiveSms
}

data class DeviceSmsRecord(
  val systemSmsId: Long,
  val threadId: Long,
  val address: String,
  val body: String,
  val timestamp: Long,
  val isIncoming: Boolean,
  val isRead: Boolean,
  val status: MessageStatus,
)

class SmsPlatformBridge(private val context: Context) {

  companion object {
    const val CHANNEL_INCOMING_SMS = "relay_incoming_sms"
    const val ACTION_SMS_SENT = "com.example.ACTION_SMS_SENT"
    const val ACTION_SMS_DELIVERED = "com.example.ACTION_SMS_DELIVERED"
    const val EXTRA_MESSAGE_ID = "extra_message_id"
    const val EXTRA_SCHEDULED_ID = "extra_scheduled_id"
  }

  fun createNotificationChannels() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(NotificationManager::class.java)
      val channel =
        NotificationChannel(
            CHANNEL_INCOMING_SMS,
            "Incoming Messages",
            NotificationManager.IMPORTANCE_HIGH,
          )
          .apply { description = "Notifications for newly received SMS messages" }
      manager?.createNotificationChannel(channel)
    }
  }

  fun getPermissionStatus(): PermissionStatus {
    val readSms = hasPermission(Manifest.permission.READ_SMS)
    val sendSms = hasPermission(Manifest.permission.SEND_SMS)
    val receiveSms = hasPermission(Manifest.permission.RECEIVE_SMS)
    val readContacts = hasPermission(Manifest.permission.READ_CONTACTS)
    val notifications =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        hasPermission(Manifest.permission.POST_NOTIFICATIONS)
      } else {
        true
      }
    return PermissionStatus(
      hasReadSms = readSms,
      hasSendSms = sendSms,
      hasReceiveSms = receiveSms,
      hasReadContacts = readContacts,
      hasNotifications = notifications,
      isDefaultSmsApp = isDefaultSmsApp(),
    )
  }

  fun hasPermission(permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) ==
      PackageManager.PERMISSION_GRANTED
  }

  fun isDefaultSmsApp(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val roleManager = context.getSystemService(RoleManager::class.java)
      roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
    } else {
      Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
    }
  }

  fun createDefaultSmsRoleIntent(): Intent? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val roleManager = context.getSystemService(RoleManager::class.java)
      if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_SMS)) {
        roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
      } else {
        null
      }
    } else {
      Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
        putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
      }
    }
  }

  fun observeSystemSmsChanges(): Flow<Unit> = callbackFlow {
    if (!hasPermission(Manifest.permission.READ_SMS)) {
      close()
      return@callbackFlow
    }
    val observer =
      object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
          trySend(Unit)
        }
      }
    context.contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer)
    awaitClose { context.contentResolver.unregisterContentObserver(observer) }
  }

  suspend fun loadDeviceContacts(): List<DeviceContact> =
    withContext(Dispatchers.IO) {
      if (!hasPermission(Manifest.permission.READ_CONTACTS)) return@withContext emptyList()
      val contacts = mutableListOf<DeviceContact>()
      val seen = HashSet<String>()
      val projection =
        arrayOf(
          ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
          ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
          ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
      runCatching {
        context.contentResolver
          .query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
          )
          ?.use { cursor ->
            val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext()) {
              val id = if (idIdx >= 0) cursor.getLong(idIdx) else 0L
              val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
              val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
              val normalized = SmsClassifier.normalizePhoneNumber(number)
              if (number.isNotBlank() && normalized.isNotBlank() && seen.add(normalized)) {
                contacts.add(
                  DeviceContact(
                    id = id,
                    displayName = name.ifBlank { number },
                    phoneNumber = number,
                    normalizedNumber = normalized,
                  )
                )
              }
            }
          }
      }
      contacts
    }

  suspend fun resolveContactFromUri(contactUri: Uri): DeviceContact? =
    withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.query(contactUri, null, null, null, null)?.use { cursor ->
          if (!cursor.moveToFirst()) return@use null
          val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
          val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
          val contactId = if (idIdx >= 0) cursor.getLong(idIdx) else return@use null
          val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
          context.contentResolver
            .query(
              ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
              arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
              "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
              arrayOf(contactId.toString()),
              null,
            )
            ?.use { phoneCursor ->
              if (phoneCursor.moveToFirst()) {
                val num = phoneCursor.getString(0).orEmpty()
                if (num.isNotBlank()) {
                  return@use DeviceContact(
                    id = contactId,
                    displayName = name.ifBlank { num },
                    phoneNumber = num,
                    normalizedNumber = SmsClassifier.normalizePhoneNumber(num),
                  )
                }
              }
              null
            }
        }
      }.getOrNull()
    }

  suspend fun loadSystemSmsRecords(): List<DeviceSmsRecord> =
    withContext(Dispatchers.IO) {
      if (!hasPermission(Manifest.permission.READ_SMS)) return@withContext emptyList()
      val records = mutableListOf<DeviceSmsRecord>()
      val projection =
        arrayOf(
          Telephony.Sms._ID,
          Telephony.Sms.THREAD_ID,
          Telephony.Sms.ADDRESS,
          Telephony.Sms.BODY,
          Telephony.Sms.DATE,
          Telephony.Sms.TYPE,
          Telephony.Sms.READ,
          Telephony.Sms.STATUS,
        )
      runCatching {
        context.contentResolver
          .query(
            Telephony.Sms.CONTENT_URI,
            projection,
            null,
            null,
            "${Telephony.Sms.DATE} DESC LIMIT 1500",
          )
          ?.use { cursor ->
            val idIdx = cursor.getColumnIndex(Telephony.Sms._ID)
            val threadIdx = cursor.getColumnIndex(Telephony.Sms.THREAD_ID)
            val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
            val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
            val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
            val typeIdx = cursor.getColumnIndex(Telephony.Sms.TYPE)
            val readIdx = cursor.getColumnIndex(Telephony.Sms.READ)
            val statusIdx = cursor.getColumnIndex(Telephony.Sms.STATUS)

            while (cursor.moveToNext()) {
              val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
              val threadId = if (threadIdx >= 0) cursor.getLong(threadIdx) else id
              val address = if (addrIdx >= 0) cursor.getString(addrIdx).orEmpty() else ""
              val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
              val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()
              val type = if (typeIdx >= 0) cursor.getInt(typeIdx) else Telephony.Sms.MESSAGE_TYPE_INBOX
              val isRead = if (readIdx >= 0) cursor.getInt(readIdx) == 1 else true
              val sysStatus = if (statusIdx >= 0) cursor.getInt(statusIdx) else Telephony.Sms.STATUS_NONE

              if (address.isBlank()) continue
              val isIncoming = type == Telephony.Sms.MESSAGE_TYPE_INBOX
              val mappedStatus =
                when {
                  isIncoming -> MessageStatus.RECEIVED
                  type == Telephony.Sms.MESSAGE_TYPE_FAILED -> MessageStatus.FAILED
                  type == Telephony.Sms.MESSAGE_TYPE_OUTBOX || type == Telephony.Sms.MESSAGE_TYPE_QUEUED ->
                    MessageStatus.SENDING
                  sysStatus == Telephony.Sms.STATUS_COMPLETE -> MessageStatus.DELIVERED
                  else -> MessageStatus.SENT
                }
              records.add(
                DeviceSmsRecord(
                  systemSmsId = id,
                  threadId = threadId,
                  address = address,
                  body = body,
                  timestamp = date,
                  isIncoming = isIncoming,
                  isRead = if (isIncoming) isRead else true,
                  status = mappedStatus,
                )
              )
            }
          }
      }
      records
    }

  fun sendPlatformSms(
    address: String,
    body: String,
    localMessageId: Long,
    scheduledId: Long? = null,
    requestDeliveryReport: Boolean = true,
  ): Result<Long?> {
    if (!hasPermission(Manifest.permission.SEND_SMS)) {
      return Result.failure(SecurityException("SEND_SMS permission is not granted"))
    }
    return runCatching {
      val smsManager =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          context.getSystemService(SmsManager::class.java)
        } else {
          @Suppress("DEPRECATION") SmsManager.getDefault()
        } ?: throw IllegalStateException("SMS service is unavailable on this device")

      val sentIntent =
        PendingIntent.getBroadcast(
          context,
          localMessageId.toInt(),
          Intent(context, SmsStatusReceiver::class.java).apply {
            action = ACTION_SMS_SENT
            putExtra(EXTRA_MESSAGE_ID, localMessageId)
            if (scheduledId != null) putExtra(EXTRA_SCHEDULED_ID, scheduledId)
          },
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

      val deliveredIntent =
        if (requestDeliveryReport) {
          PendingIntent.getBroadcast(
            context,
            (localMessageId + 100_000).toInt(),
            Intent(context, SmsStatusReceiver::class.java).apply {
              action = ACTION_SMS_DELIVERED
              putExtra(EXTRA_MESSAGE_ID, localMessageId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
        } else null

      val parts = smsManager.divideMessage(body)
      if (parts.size > 1) {
        val sentIntents = ArrayList<PendingIntent?>(parts.size).apply {
          repeat(parts.size - 1) { add(null) }
          add(sentIntent)
        }
        val deliveryIntents =
          if (deliveredIntent != null) {
            ArrayList<PendingIntent?>(parts.size).apply {
              repeat(parts.size - 1) { add(null) }
              add(deliveredIntent)
            }
          } else null
        smsManager.sendMultipartTextMessage(address, null, parts, sentIntents, deliveryIntents)
      } else {
        smsManager.sendTextMessage(address, null, body, sentIntent, deliveredIntent)
      }

      insertSentToSystemProviderIfDefault(address, body)
    }
  }

  fun insertSentToSystemProviderIfDefault(address: String, body: String): Long? {
    if (!isDefaultSmsApp()) return null
    return runCatching {
      val values =
        ContentValues().apply {
          put(Telephony.Sms.ADDRESS, address)
          put(Telephony.Sms.BODY, body)
          put(Telephony.Sms.DATE, System.currentTimeMillis())
          put(Telephony.Sms.READ, 1)
          put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
        }
      val uri = context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
      uri?.lastPathSegment?.toLongOrNull()
    }.getOrNull()
  }

  fun insertInboxToSystemProviderIfDefault(address: String, body: String, timestamp: Long): Long? {
    if (!isDefaultSmsApp()) return null
    return runCatching {
      val values =
        ContentValues().apply {
          put(Telephony.Sms.ADDRESS, address)
          put(Telephony.Sms.BODY, body)
          put(Telephony.Sms.DATE, timestamp)
          put(Telephony.Sms.READ, 0)
          put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
        }
      val uri = context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
      uri?.lastPathSegment?.toLongOrNull()
    }.getOrNull()
  }

  fun markSystemThreadReadIfDefault(threadId: Long) {
    if (!isDefaultSmsApp()) return
    runCatching {
      val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
      context.contentResolver.update(
        Telephony.Sms.CONTENT_URI,
        values,
        "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
        arrayOf(threadId.toString()),
      )
    }
  }

  fun deleteSystemThreadIfDefault(threadId: Long) {
    if (!isDefaultSmsApp()) return
    runCatching {
      context.contentResolver.delete(
        Telephony.Sms.CONTENT_URI,
        "${Telephony.Sms.THREAD_ID} = ?",
        arrayOf(threadId.toString()),
      )
    }
  }

  fun getOrCreateSystemThreadId(address: String): Long {
    return runCatching {
      Telephony.Threads.getOrCreateThreadId(context, address)
    }.getOrElse {
      SmsClassifier.normalizePhoneNumber(address).hashCode().toLong().let {
        if (it == 0L) System.currentTimeMillis() else kotlin.math.abs(it)
      }
    }
  }

  fun showIncomingNotification(
    threadId: Long,
    senderName: String,
    body: String,
    notificationsEnabled: Boolean,
  ) {
    if (!notificationsEnabled) return
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !hasPermission(Manifest.permission.POST_NOTIFICATIONS)
    ) {
      return
    }
    createNotificationChannels()
    val intent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra("open_thread_id", threadId)
      }
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        threadId.toInt(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val notification =
      NotificationCompat.Builder(context, CHANNEL_INCOMING_SMS)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle(senderName)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()
    val manager = context.getSystemService(NotificationManager::class.java)
    manager?.notify(threadId.toInt(), notification)
  }
}
