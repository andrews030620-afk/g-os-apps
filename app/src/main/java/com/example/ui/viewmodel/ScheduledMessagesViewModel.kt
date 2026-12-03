package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SmsRepository
import com.example.data.local.entity.ScheduledMessageEntity
import com.example.data.local.entity.ScheduledStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ScheduledTab(val label: String) {
  PENDING("Pending"),
  HISTORY("History"),
}

data class ScheduledDashboardUiState(
  val pendingMessages: List<ScheduledMessageEntity> = emptyList(),
  val historyMessages: List<ScheduledMessageEntity> = emptyList(),
  val activeTab: ScheduledTab = ScheduledTab.PENDING,
  val editingItem: ScheduledMessageEntity? = null,
  val lastCancelledItem: ScheduledMessageEntity? = null,
)

class ScheduledMessagesViewModel(
  private val repository: SmsRepository,
) : ViewModel() {

  private val activeTabFlow = MutableStateFlow(ScheduledTab.PENDING)
  private val editingItemFlow = MutableStateFlow<ScheduledMessageEntity?>(null)
  private val lastCancelledFlow = MutableStateFlow<ScheduledMessageEntity?>(null)

  val uiState: StateFlow<ScheduledDashboardUiState> =
    combine(
        repository.observeAllScheduled(),
        activeTabFlow,
        editingItemFlow,
        lastCancelledFlow,
      ) { all, tab, editing, lastCancelled ->
        val pending =
          all.filter {
            it.status == ScheduledStatus.PENDING || it.status == ScheduledStatus.SENDING
          }
        val history =
          all
            .filter {
              it.status == ScheduledStatus.SENT ||
                it.status == ScheduledStatus.FAILED ||
                it.status == ScheduledStatus.CANCELLED
            }
            .sortedByDescending { it.scheduledAtMillis }

        ScheduledDashboardUiState(
          pendingMessages = pending,
          historyMessages = history,
          activeTab = tab,
          editingItem = editing,
          lastCancelledItem = lastCancelled,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScheduledDashboardUiState(),
      )

  fun setTab(tab: ScheduledTab) {
    activeTabFlow.value = tab
  }

  fun startEditing(item: ScheduledMessageEntity) {
    editingItemFlow.value = item
  }

  fun dismissEditing() {
    editingItemFlow.value = null
  }

  fun saveEditedScheduledMessage(id: Long, newBody: String, newScheduledAtMillis: Long) {
    if (newBody.isBlank()) return
    editingItemFlow.value = null
    viewModelScope.launch {
      repository.updateScheduledMessage(id, newBody, newScheduledAtMillis)
    }
  }

  fun cancelScheduledMessage(id: Long, onCancelled: () -> Unit) {
    viewModelScope.launch {
      val previous = repository.cancelScheduledMessage(id)
      lastCancelledFlow.value = previous
      if (previous != null) onCancelled()
    }
  }

  fun undoLastCancel() {
    val item = lastCancelledFlow.value ?: return
    lastCancelledFlow.value = null
    viewModelScope.launch { repository.restoreScheduledMessage(item) }
  }

  fun sendNow(id: Long, onResult: (Boolean, String?) -> Unit) {
    viewModelScope.launch {
      val result = repository.sendScheduledNow(id)
      onResult(result.isSuccess, result.exceptionOrNull()?.localizedMessage)
    }
  }

  fun deleteRecord(id: Long) {
    viewModelScope.launch { repository.deleteScheduledRecord(id) }
  }

  fun cancelAllPending() {
    viewModelScope.launch { repository.cancelAllPendingScheduled() }
  }

  class Factory(private val repository: SmsRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return ScheduledMessagesViewModel(repository) as T
    }
  }
}
