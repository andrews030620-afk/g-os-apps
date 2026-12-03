package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ConversationFilter
import com.example.data.DateRangePreset
import com.example.data.SearchFilterCriteria
import com.example.data.SmsRepository
import com.example.data.local.dao.ThreadSearchHit
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.ThreadEntity
import com.example.platform.PermissionStatus
import com.example.platform.SmsPlatformBridge
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InboxUiState(
  val conversations: List<ThreadSearchHit> = emptyList(),
  val criteria: SearchFilterCriteria = SearchFilterCriteria(),
  val selectedThreadIds: Set<Long> = emptySet(),
  val pendingScheduledCount: Int = 0,
  val permissionStatus: PermissionStatus =
    PermissionStatus(
      hasReadSms = false,
      hasSendSms = false,
      hasReceiveSms = false,
      hasReadContacts = false,
      hasNotifications = true,
      isDefaultSmsApp = false,
    ),
  val isSyncing: Boolean = false,
  val setupBannerDismissed: Boolean = false,
) {
  val hasActiveFilters: Boolean
    get() =
      criteria.query.isNotBlank() ||
        criteria.filter != ConversationFilter.ALL ||
        criteria.datePreset != DateRangePreset.ANY
}

@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModel(
  private val repository: SmsRepository,
  private val platformBridge: SmsPlatformBridge,
) : ViewModel() {

  private val criteriaFlow = MutableStateFlow(SearchFilterCriteria())
  private val selectedThreadIdsFlow = MutableStateFlow<Set<Long>>(emptySet())
  private val permissionStatusFlow = MutableStateFlow(platformBridge.getPermissionStatus())
  private val isSyncingFlow = MutableStateFlow(false)
  private val bannerDismissedFlow = MutableStateFlow(false)

  private val conversationsFlow =
    criteriaFlow.flatMapLatest { criteria -> repository.searchConversations(criteria) }

  val uiState: StateFlow<InboxUiState> =
    combine(
        conversationsFlow,
        criteriaFlow,
        selectedThreadIdsFlow,
        repository.observePendingScheduledCount(),
        permissionStatusFlow,
        isSyncingFlow,
        bannerDismissedFlow,
      ) { values ->
        @Suppress("UNCHECKED_CAST")
        InboxUiState(
          conversations = values[0] as List<ThreadSearchHit>,
          criteria = values[1] as SearchFilterCriteria,
          selectedThreadIds = values[2] as Set<Long>,
          pendingScheduledCount = values[3] as Int,
          permissionStatus = values[4] as PermissionStatus,
          isSyncing = values[5] as Boolean,
          setupBannerDismissed = values[6] as Boolean,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InboxUiState(permissionStatus = platformBridge.getPermissionStatus()),
      )

  val archivedThreads: StateFlow<List<ThreadEntity>> =
    repository
      .observeArchivedThreads()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val starredMessages: StateFlow<List<MessageEntity>> =
    repository
      .observeStarredMessages()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  init {
    refreshPermissionAndSync()
    observeSystemChanges()
  }

  private fun observeSystemChanges() {
    viewModelScope.launch {
      platformBridge
        .observeSystemSmsChanges()
        .catch { }
        .collect { repository.syncFromDevice() }
    }
  }

  fun refreshPermissionAndSync() {
    val status = platformBridge.getPermissionStatus()
    permissionStatusFlow.value = status
    if (status.hasReadSms) {
      viewModelScope.launch {
        isSyncingFlow.value = true
        runCatching { repository.syncFromDevice() }
        isSyncingFlow.value = false
      }
    }
  }

  fun dismissSetupBanner() {
    bannerDismissedFlow.value = true
  }

  fun updateQuery(query: String) {
    criteriaFlow.update { it.copy(query = query) }
  }

  fun setCategoryFilter(filter: ConversationFilter) {
    criteriaFlow.update { it.copy(filter = filter) }
  }

  fun setDatePreset(preset: DateRangePreset) {
    criteriaFlow.update {
      if (preset != DateRangePreset.CUSTOM) {
        it.copy(datePreset = preset, customStartMillis = null, customEndMillis = null)
      } else {
        it.copy(datePreset = preset)
      }
    }
  }

  fun setCustomDateRange(startMillis: Long?, endMillis: Long?) {
    val adjustedEnd =
      endMillis?.let { it + 86_399_999L }
    criteriaFlow.update {
      it.copy(
        datePreset = if (startMillis != null || adjustedEnd != null) DateRangePreset.CUSTOM else DateRangePreset.ANY,
        customStartMillis = startMillis,
        customEndMillis = adjustedEnd,
      )
    }
  }

  fun clearAllFilters() {
    criteriaFlow.value = SearchFilterCriteria()
  }

  fun toggleThreadSelection(threadId: Long) {
    selectedThreadIdsFlow.update { current ->
      if (threadId in current) current - threadId else current + threadId
    }
  }

  fun clearSelection() {
    selectedThreadIdsFlow.value = emptySet()
  }

  fun togglePinSelected() {
    val ids = selectedThreadIdsFlow.value
    val threads = uiState.value.conversations.map { it.thread }.filter { it.threadId in ids }
    val shouldPin = threads.any { !it.isPinned }
    viewModelScope.launch {
      ids.forEach { repository.togglePin(it, shouldPin) }
      clearSelection()
    }
  }

  fun archiveThread(threadId: Long) {
    viewModelScope.launch { repository.setArchived(threadId, true) }
  }

  fun unarchiveThread(threadId: Long) {
    viewModelScope.launch { repository.setArchived(threadId, false) }
  }

  fun archiveSelected() {
    val ids = selectedThreadIdsFlow.value
    viewModelScope.launch {
      ids.forEach { repository.setArchived(it, true) }
      clearSelection()
    }
  }

  fun markSelectedRead(read: Boolean) {
    val ids = selectedThreadIdsFlow.value
    viewModelScope.launch {
      ids.forEach { id ->
        if (read) repository.markThreadRead(id) else repository.markThreadUnread(id)
      }
      clearSelection()
    }
  }

  fun deleteThread(threadId: Long) {
    viewModelScope.launch { repository.deleteThread(threadId) }
  }

  fun deleteSelected() {
    val ids = selectedThreadIdsFlow.value
    viewModelScope.launch {
      ids.forEach { repository.deleteThread(it) }
      clearSelection()
    }
  }

  fun toggleStar(messageId: Long, starred: Boolean) {
    viewModelScope.launch { repository.toggleStarred(messageId, starred) }
  }

  class Factory(
    private val repository: SmsRepository,
    private val platformBridge: SmsPlatformBridge,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return InboxViewModel(repository, platformBridge) as T
    }
  }
}
