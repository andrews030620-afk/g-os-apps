package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SmsRepository
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.QuickReplyEntity
import com.example.data.local.entity.ScheduledMessageEntity
import com.example.data.local.entity.ThreadEntity
import com.example.domain.SmsClassifier
import com.example.domain.SmsSegmentInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ThreadUiState(
  val thread: ThreadEntity? = null,
  val messages: List<MessageEntity> = emptyList(),
  val pendingScheduled: List<ScheduledMessageEntity> = emptyList(),
  val quickReplies: List<QuickReplyEntity> = emptyList(),
  val composerText: String = "",
  val segmentInfo: SmsSegmentInfo = SmsClassifier.calculateSegments(""),
  val errorBanner: String? = null,
)

class ThreadViewModel(
  private val threadId: Long,
  private val repository: SmsRepository,
) : ViewModel() {

  private val composerTextFlow = MutableStateFlow("")
  private val errorBannerFlow = MutableStateFlow<String?>(null)
  private var draftInitialized = false
  private var draftSaveJob: Job? = null

  val uiState: StateFlow<ThreadUiState> =
    combine(
        repository.observeThread(threadId),
        repository.observeMessages(threadId),
        repository.observePendingForThread(threadId),
        repository.observeQuickReplies(),
        composerTextFlow,
        errorBannerFlow,
      ) { values ->
        @Suppress("UNCHECKED_CAST")
        val thread = values[0] as ThreadEntity?
        @Suppress("UNCHECKED_CAST")
        val messages = values[1] as List<MessageEntity>
        @Suppress("UNCHECKED_CAST")
        val pending = values[2] as List<ScheduledMessageEntity>
        @Suppress("UNCHECKED_CAST")
        val quickReplies = values[3] as List<QuickReplyEntity>
        val text = values[4] as String
        val error = values[5] as String?

        if (!draftInitialized && thread != null) {
          draftInitialized = true
          if (thread.draftText.isNotEmpty() && composerTextFlow.value.isEmpty()) {
            composerTextFlow.value = thread.draftText
          }
        }
        val activeText = composerTextFlow.value
        ThreadUiState(
          thread = thread,
          messages = messages,
          pendingScheduled = pending,
          quickReplies = quickReplies,
          composerText = activeText,
          segmentInfo = SmsClassifier.calculateSegments(activeText),
          errorBanner = error,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThreadUiState(),
      )

  init {
    viewModelScope.launch { repository.markThreadRead(threadId) }
  }

  fun onComposerTextChanged(newText: String) {
    composerTextFlow.value = newText
    errorBannerFlow.value = null
    draftSaveJob?.cancel()
    draftSaveJob =
      viewModelScope.launch {
        delay(350)
        repository.saveDraft(threadId, newText)
      }
  }

  fun insertQuickReply(body: String) {
    val current = composerTextFlow.value
    val updated =
      if (current.isBlank()) body else "${current.trimEnd()} $body"
    onComposerTextChanged(updated)
  }

  fun clearError() {
    errorBannerFlow.value = null
  }

  fun sendNow() {
    val thread = uiState.value.thread ?: return
    val text = composerTextFlow.value.trim()
    if (text.isEmpty()) return

    composerTextFlow.value = ""
    draftSaveJob?.cancel()
    viewModelScope.launch {
      val result =
        repository.sendMessageNow(
          threadId = thread.threadId,
          address = thread.address,
          displayName = thread.displayName,
          body = text,
        )
      if (result.isFailure) {
        errorBannerFlow.value =
          result.exceptionOrNull()?.localizedMessage
            ?: "Unable to send SMS. Check SMS permissions or carrier signal."
      }
    }
  }

  fun scheduleCurrentMessage(scheduledAtMillis: Long, onScheduled: () -> Unit) {
    val thread = uiState.value.thread ?: return
    val text = composerTextFlow.value.trim()
    if (text.isEmpty()) return

    composerTextFlow.value = ""
    draftSaveJob?.cancel()
    viewModelScope.launch {
      repository.saveDraft(threadId, "")
      repository.scheduleMessage(
        threadId = thread.threadId,
        address = thread.address,
        displayName = thread.displayName,
        body = text,
        scheduledAtMillis = scheduledAtMillis,
      )
      onScheduled()
    }
  }

  fun retryFailedMessage(messageId: Long) {
    viewModelScope.launch {
      val result = repository.retryMessage(messageId)
      if (result.isFailure) {
        errorBannerFlow.value =
          result.exceptionOrNull()?.localizedMessage ?: "Retry failed. Check SEND_SMS permission."
      }
    }
  }

  fun toggleStarred(messageId: Long, starred: Boolean) {
    viewModelScope.launch { repository.toggleStarred(messageId, starred) }
  }

  fun deleteMessage(messageId: Long) {
    viewModelScope.launch { repository.deleteMessage(messageId) }
  }

  fun togglePin() {
    val thread = uiState.value.thread ?: return
    viewModelScope.launch { repository.togglePin(thread.threadId, !thread.isPinned) }
  }

  fun toggleMuted() {
    val thread = uiState.value.thread ?: return
    viewModelScope.launch { repository.toggleMuted(thread.threadId, !thread.isMuted) }
  }

  fun archiveThread() {
    viewModelScope.launch { repository.setArchived(threadId, true) }
  }

  fun blockContact() {
    val thread = uiState.value.thread ?: return
    viewModelScope.launch { repository.blockNumber(thread.address) }
  }

  fun deleteThread() {
    viewModelScope.launch { repository.deleteThread(threadId) }
  }

  class Factory(
    private val threadId: Long,
    private val repository: SmsRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return ThreadViewModel(threadId, repository) as T
    }
  }
}
