package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SmsRepository
import com.example.data.local.entity.BlockedNumberEntity
import com.example.data.local.entity.QuickReplyEntity
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.platform.DeviceContact
import com.example.platform.PermissionStatus
import com.example.platform.SmsPlatformBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ComposeUiState(
  val recipientInput: String = "",
  val selectedContact: DeviceContact? = null,
  val messageBody: String = "",
  val allContacts: List<DeviceContact> = emptyList(),
  val filteredContacts: List<DeviceContact> = emptyList(),
  val hasContactsPermission: Boolean = false,
  val isSending: Boolean = false,
)

class ComposeViewModel(
  private val repository: SmsRepository,
  private val platformBridge: SmsPlatformBridge,
) : ViewModel() {

  private val recipientInputFlow = MutableStateFlow("")
  private val selectedContactFlow = MutableStateFlow<DeviceContact?>(null)
  private val messageBodyFlow = MutableStateFlow("")
  private val allContactsFlow = MutableStateFlow<List<DeviceContact>>(emptyList())
  private val hasContactsPermFlow =
    MutableStateFlow(platformBridge.getPermissionStatus().hasReadContacts)
  private val isSendingFlow = MutableStateFlow(false)

  val uiState: StateFlow<ComposeUiState> =
    combine(
        recipientInputFlow,
        selectedContactFlow,
        messageBodyFlow,
        allContactsFlow,
        hasContactsPermFlow,
        isSendingFlow,
      ) { values ->
        val query = values[0] as String
        val selected = values[1] as DeviceContact?
        val body = values[2] as String
        @Suppress("UNCHECKED_CAST")
        val contacts = values[3] as List<DeviceContact>
        val hasPerm = values[4] as Boolean
        val sending = values[5] as Boolean

        val trimmed = query.trim().lowercase()
        val filtered =
          if (trimmed.isEmpty()) contacts
          else
            contacts.filter {
              it.displayName.lowercase().contains(trimmed) ||
                it.phoneNumber.contains(trimmed) ||
                it.normalizedNumber.contains(trimmed)
            }
        ComposeUiState(
          recipientInput = query,
          selectedContact = selected,
          messageBody = body,
          allContacts = contacts,
          filteredContacts = filtered,
          hasContactsPermission = hasPerm,
          isSending = sending,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ComposeUiState())

  init {
    refreshContacts()
  }

  fun refreshContacts() {
    hasContactsPermFlow.value = platformBridge.getPermissionStatus().hasReadContacts
    viewModelScope.launch { allContactsFlow.value = repository.loadContacts() }
  }

  fun updateRecipient(input: String) {
    recipientInputFlow.value = input
    selectedContactFlow.value = null
  }

  fun selectContact(contact: DeviceContact) {
    selectedContactFlow.value = contact
    recipientInputFlow.value = contact.phoneNumber
  }

  fun pickContactFromUri(uri: Uri) {
    viewModelScope.launch {
      val contact = platformBridge.resolveContactFromUri(uri)
      if (contact != null) {
        selectedContactFlow.value = contact
        recipientInputFlow.value = contact.phoneNumber
      }
    }
  }

  fun updateMessageBody(body: String) {
    messageBodyFlow.value = body
  }

  fun openOrSendToRecipient(
    sendImmediately: Boolean,
    scheduledAtMillis: Long? = null,
    onNavigateToThread: (Long) -> Unit,
  ) {
    val address = (selectedContactFlow.value?.phoneNumber ?: recipientInputFlow.value).trim()
    if (address.isEmpty()) return
    val name = selectedContactFlow.value?.displayName ?: address
    val body = messageBodyFlow.value.trim()

    isSendingFlow.value = true
    viewModelScope.launch {
      val threadId = repository.getOrCreateThreadForRecipient(address, name)
      if (body.isNotEmpty() && scheduledAtMillis != null) {
        repository.scheduleMessage(threadId, address, name, body, scheduledAtMillis)
      } else if (body.isNotEmpty() && sendImmediately) {
        repository.sendMessageNow(threadId, address, name, body)
      } else if (body.isNotEmpty()) {
        repository.saveDraft(threadId, body)
      }
      isSendingFlow.value = false
      onNavigateToThread(threadId)
    }
  }

  class Factory(
    private val repository: SmsRepository,
    private val platformBridge: SmsPlatformBridge,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return ComposeViewModel(repository, platformBridge) as T
    }
  }
}

data class SettingsUiState(
  val preferences: UserPreferences = UserPreferences(),
  val permissionStatus: PermissionStatus =
    PermissionStatus(false, false, false, false, true, false),
  val quickReplies: List<QuickReplyEntity> = emptyList(),
  val blockedNumbers: List<BlockedNumberEntity> = emptyList(),
)

class SettingsViewModel(
  private val repository: SmsRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val platformBridge: SmsPlatformBridge,
) : ViewModel() {

  private val permStatusFlow = MutableStateFlow(platformBridge.getPermissionStatus())

  val uiState: StateFlow<SettingsUiState> =
    combine(
        preferencesRepository.preferencesFlow,
        permStatusFlow,
        repository.observeQuickReplies(),
        repository.observeBlockedNumbers(),
      ) { prefs, perms, replies, blocked ->
        SettingsUiState(
          preferences = prefs,
          permissionStatus = perms,
          quickReplies = replies,
          blockedNumbers = blocked,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(permissionStatus = platformBridge.getPermissionStatus()),
      )

  fun refreshPermissions() {
    permStatusFlow.value = platformBridge.getPermissionStatus()
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
  }

  fun setDynamicColor(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setDynamicColor(enabled) }
  }

  fun setDeliveryReports(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setDeliveryReports(enabled) }
  }

  fun setNotificationsEnabled(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setNotificationsEnabled(enabled) }
  }

  fun saveQuickReply(title: String, body: String, existingId: Long = 0L) {
    if (title.isBlank() || body.isBlank()) return
    viewModelScope.launch { repository.saveQuickReply(title, body, existingId) }
  }

  fun deleteQuickReply(id: Long) {
    viewModelScope.launch { repository.deleteQuickReply(id) }
  }

  fun unblockNumber(normalizedAddress: String) {
    viewModelScope.launch { repository.unblockNumber(normalizedAddress) }
  }

  class Factory(
    private val repository: SmsRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val platformBridge: SmsPlatformBridge,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return SettingsViewModel(repository, preferencesRepository, platformBridge) as T
    }
  }
}
