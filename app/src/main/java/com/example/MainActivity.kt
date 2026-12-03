package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.components.EmptyStateView
import com.example.ui.screens.ArchivedThreadsScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.NewMessageScreen
import com.example.ui.screens.ScheduledDashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StarredMessagesScreen
import com.example.ui.screens.ThreadScreen
import com.example.ui.theme.RelayTheme
import com.example.ui.viewmodel.ComposeViewModel
import com.example.ui.viewmodel.InboxViewModel
import com.example.ui.viewmodel.ScheduledMessagesViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.ThreadViewModel
import kotlinx.serialization.Serializable

@Serializable data object InboxRoute

@Serializable data class ThreadRoute(val threadId: Long)

@Serializable data object NewMessageRoute

@Serializable data object ScheduledRoute

@Serializable data object ArchivedRoute

@Serializable data object StarredRoute

@Serializable data object SettingsRoute

class MainActivity : ComponentActivity() {

  private val pendingIntentThreadId = mutableStateOf<Long?>(null)
  private val pendingSmsRecipient = mutableStateOf<Pair<String, String?>?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    handleIncomingIntent(intent)

    val container = (application as RelayApplication).container

    setContent {
      val prefs by
        container.preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
          initialValue = com.example.data.preferences.UserPreferences()
        )
      RelayTheme(themeMode = prefs.themeMode, dynamicColor = prefs.useDynamicColor) {
        RelayAppRoot(
          container = container,
          pendingThreadId = pendingIntentThreadId.value,
          onConsumedPendingThreadId = { pendingIntentThreadId.value = null },
          pendingSmsRecipient = pendingSmsRecipient.value,
          onConsumedPendingRecipient = { pendingSmsRecipient.value = null },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleIncomingIntent(intent)
  }

  private fun handleIncomingIntent(intent: Intent?) {
    if (intent == null) return
    val threadExtra = intent.getLongExtra("open_thread_id", -1L)
    if (threadExtra > 0L) {
      pendingIntentThreadId.value = threadExtra
      return
    }
    if (intent.action == Intent.ACTION_SENDTO || intent.action == Intent.ACTION_SEND) {
      val recipient = intent.data?.schemeSpecificPart?.substringBefore('?')?.trim()
      val body = intent.getStringExtra(Intent.EXTRA_TEXT)
      if (!recipient.isNullOrBlank()) {
        pendingSmsRecipient.value = recipient to body
      }
    }
  }
}

@Composable
private fun RelayAppRoot(
  container: AppContainer,
  pendingThreadId: Long?,
  onConsumedPendingThreadId: () -> Unit,
  pendingSmsRecipient: Pair<String, String?>?,
  onConsumedPendingRecipient: () -> Unit,
) {
  val inboxViewModel: InboxViewModel =
    viewModel(factory = InboxViewModel.Factory(container.smsRepository, container.platformBridge))
  val inboxState by inboxViewModel.uiState.collectAsStateWithLifecycle()

  val scheduledViewModel: ScheduledMessagesViewModel =
    viewModel(factory = ScheduledMessagesViewModel.Factory(container.smsRepository))
  val scheduledState by scheduledViewModel.uiState.collectAsStateWithLifecycle()

  val settingsViewModel: SettingsViewModel =
    viewModel(
      factory =
        SettingsViewModel.Factory(
          container.smsRepository,
          container.preferencesRepository,
          container.platformBridge,
        )
    )
  val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()

  val archivedThreads by inboxViewModel.archivedThreads.collectAsStateWithLifecycle()
  val starredMessages by inboxViewModel.starredMessages.collectAsStateWithLifecycle()

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
      inboxViewModel.refreshPermissionAndSync()
      settingsViewModel.refreshPermissions()
    }

  val defaultSmsLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
      inboxViewModel.refreshPermissionAndSync()
      settingsViewModel.refreshPermissions()
    }

  val requestSmsPermissions = {
    val perms =
      buildList {
          add(Manifest.permission.READ_SMS)
          add(Manifest.permission.SEND_SMS)
          add(Manifest.permission.RECEIVE_SMS)
          add(Manifest.permission.READ_CONTACTS)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
          }
        }
        .toTypedArray()
    permissionLauncher.launch(perms)
  }

  val requestDefaultSmsRole = {
    container.platformBridge.createDefaultSmsRoleIntent()?.let { defaultSmsLauncher.launch(it) }
    Unit
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        inboxViewModel.refreshPermissionAndSync()
        settingsViewModel.refreshPermissions()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val navController = rememberNavController()
  var activeDetailThreadId by remember { mutableStateOf<Long?>(null) }

  LaunchedEffect(pendingThreadId) {
    if (pendingThreadId != null) {
      activeDetailThreadId = pendingThreadId
      navController.navigate(ThreadRoute(pendingThreadId)) { launchSingleTop = true }
      onConsumedPendingThreadId()
    }
  }

  LaunchedEffect(pendingSmsRecipient) {
    if (pendingSmsRecipient != null) {
      val (address, initialBody) = pendingSmsRecipient
      val threadId = container.smsRepository.getOrCreateThreadForRecipient(address)
      if (!initialBody.isNullOrBlank()) {
        container.smsRepository.saveDraft(threadId, initialBody)
      }
      activeDetailThreadId = threadId
      navController.navigate(ThreadRoute(threadId)) { launchSingleTop = true }
      onConsumedPendingRecipient()
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpandedLayout = maxWidth >= 840.dp

    if (isExpandedLayout) {
      Row(modifier = Modifier.fillMaxSize()) {
        InboxScreen(
          uiState = inboxState,
          selectedActiveThreadId = activeDetailThreadId,
          onThreadClick = { threadId ->
            activeDetailThreadId = threadId
            if (navController.currentDestination?.route != InboxRoute::class.qualifiedName) {
              navController.popBackStack(InboxRoute, inclusive = false)
            }
          },
          onComposeClick = { navController.navigate(NewMessageRoute) },
          onOpenScheduled = { navController.navigate(ScheduledRoute) },
          onOpenArchived = { navController.navigate(ArchivedRoute) },
          onOpenStarred = { navController.navigate(StarredRoute) },
          onOpenSettings = { navController.navigate(SettingsRoute) },
          onRequestSmsPermissions = requestSmsPermissions,
          onRequestDefaultSmsRole = requestDefaultSmsRole,
          onDismissSetupBanner = inboxViewModel::dismissSetupBanner,
          onQueryChange = inboxViewModel::updateQuery,
          onCategoryFilterChange = inboxViewModel::setCategoryFilter,
          onDatePresetChange = inboxViewModel::setDatePreset,
          onCustomDateRangeChange = inboxViewModel::setCustomDateRange,
          onClearAllFilters = inboxViewModel::clearAllFilters,
          onToggleThreadSelection = inboxViewModel::toggleThreadSelection,
          onClearSelection = inboxViewModel::clearSelection,
          onPinSelected = inboxViewModel::togglePinSelected,
          onMarkSelectedRead = inboxViewModel::markSelectedRead,
          onArchiveSelected = inboxViewModel::archiveSelected,
          onDeleteSelected = inboxViewModel::deleteSelected,
          onArchiveThread = inboxViewModel::archiveThread,
          onUnarchiveThread = inboxViewModel::unarchiveThread,
          onTogglePinThread = { id, pin ->
            inboxViewModel.toggleThreadSelection(id)
            inboxViewModel.togglePinSelected()
          },
          modifier = Modifier.width(380.dp).fillMaxHeight(),
        )
        VerticalDivider()
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          NavHost(navController = navController, startDestination = InboxRoute) {
            composable<InboxRoute> {
              val tid = activeDetailThreadId
              if (tid != null) {
                val threadViewModel: ThreadViewModel =
                  viewModel(
                    key = "thread_$tid",
                    factory = ThreadViewModel.Factory(tid, container.smsRepository),
                  )
                val threadState by threadViewModel.uiState.collectAsStateWithLifecycle()
                ThreadScreen(
                  uiState = threadState,
                  showBackNavigation = false,
                  onBack = { activeDetailThreadId = null },
                  onOpenScheduledDashboard = { navController.navigate(ScheduledRoute) },
                  onComposerChanged = threadViewModel::onComposerTextChanged,
                  onInsertQuickReply = threadViewModel::insertQuickReply,
                  onSendNow = threadViewModel::sendNow,
                  onScheduleMessage = threadViewModel::scheduleCurrentMessage,
                  onRetryMessage = threadViewModel::retryFailedMessage,
                  onToggleStarred = threadViewModel::toggleStarred,
                  onDeleteMessage = threadViewModel::deleteMessage,
                  onTogglePin = threadViewModel::togglePin,
                  onToggleMuted = threadViewModel::toggleMuted,
                  onArchiveThread = {
                    threadViewModel.archiveThread()
                    activeDetailThreadId = null
                  },
                  onBlockContact = {
                    threadViewModel.blockContact()
                    activeDetailThreadId = null
                  },
                  onDeleteThread = {
                    threadViewModel.deleteThread()
                    activeDetailThreadId = null
                  },
                  onDismissError = threadViewModel::clearError,
                )
              } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  EmptyStateView(
                    title = "Select a conversation",
                    subtitle = "Choose a thread from the left or start a new SMS.",
                    showIllustration = true,
                    actionLabel = "New message",
                    onAction = { navController.navigate(NewMessageRoute) },
                  )
                }
              }
            }
            composable<ThreadRoute> { entry ->
              val route = entry.toRoute<ThreadRoute>()
              val threadViewModel: ThreadViewModel =
                viewModel(
                  key = "thread_route_${route.threadId}",
                  factory = ThreadViewModel.Factory(route.threadId, container.smsRepository),
                )
              val threadState by threadViewModel.uiState.collectAsStateWithLifecycle()
              ThreadScreen(
                uiState = threadState,
                showBackNavigation = true,
                onBack = { navController.popBackStack() },
                onOpenScheduledDashboard = { navController.navigate(ScheduledRoute) },
                onComposerChanged = threadViewModel::onComposerTextChanged,
                onInsertQuickReply = threadViewModel::insertQuickReply,
                onSendNow = threadViewModel::sendNow,
                onScheduleMessage = threadViewModel::scheduleCurrentMessage,
                onRetryMessage = threadViewModel::retryFailedMessage,
                onToggleStarred = threadViewModel::toggleStarred,
                onDeleteMessage = threadViewModel::deleteMessage,
                onTogglePin = threadViewModel::togglePin,
                onToggleMuted = threadViewModel::toggleMuted,
                onArchiveThread = threadViewModel::archiveThread,
                onBlockContact = threadViewModel::blockContact,
                onDeleteThread = threadViewModel::deleteThread,
                onDismissError = threadViewModel::clearError,
              )
            }
            composable<NewMessageRoute> {
              val composeVm: ComposeViewModel =
                viewModel(
                  factory =
                    ComposeViewModel.Factory(container.smsRepository, container.platformBridge)
                )
              val composeState by composeVm.uiState.collectAsStateWithLifecycle()
              NewMessageScreen(
                uiState = composeState,
                onBack = { navController.popBackStack() },
                onRecipientChange = composeVm::updateRecipient,
                onSelectContact = composeVm::selectContact,
                onPickContactUri = composeVm::pickContactFromUri,
                onBodyChange = composeVm::updateMessageBody,
                onOpenOrSend = composeVm::openOrSendToRecipient,
                onThreadOpened = { tid ->
                  activeDetailThreadId = tid
                  navController.popBackStack(InboxRoute, inclusive = false)
                },
              )
            }
            composable<ScheduledRoute> {
              ScheduledDashboardScreen(
                uiState = scheduledState,
                showBackNavigation = true,
                onBack = { navController.popBackStack() },
                onOpenThread = { tid ->
                  activeDetailThreadId = tid
                  navController.popBackStack(InboxRoute, inclusive = false)
                },
                onSelectTab = scheduledViewModel::setTab,
                onStartEditing = scheduledViewModel::startEditing,
                onDismissEditing = scheduledViewModel::dismissEditing,
                onSaveEdit = scheduledViewModel::saveEditedScheduledMessage,
                onCancelScheduled = scheduledViewModel::cancelScheduledMessage,
                onUndoCancel = scheduledViewModel::undoLastCancel,
                onSendNow = scheduledViewModel::sendNow,
                onDeleteRecord = scheduledViewModel::deleteRecord,
                onCancelAllPending = scheduledViewModel::cancelAllPending,
              )
            }
            composable<ArchivedRoute> {
              ArchivedThreadsScreen(
                archivedThreads = archivedThreads,
                onBack = { navController.popBackStack() },
                onOpenThread = { tid ->
                  activeDetailThreadId = tid
                  navController.popBackStack(InboxRoute, inclusive = false)
                },
                onUnarchive = inboxViewModel::unarchiveThread,
              )
            }
            composable<StarredRoute> {
              StarredMessagesScreen(
                starredMessages = starredMessages,
                onBack = { navController.popBackStack() },
                onOpenThread = { tid ->
                  activeDetailThreadId = tid
                  navController.popBackStack(InboxRoute, inclusive = false)
                },
                onUnstar = { id -> inboxViewModel.toggleStar(id, false) },
              )
            }
            composable<SettingsRoute> {
              SettingsScreen(
                uiState = settingsState,
                onBack = { navController.popBackStack() },
                onRequestSmsPermissions = requestSmsPermissions,
                onRequestDefaultSmsRole = requestDefaultSmsRole,
                onThemeModeChange = settingsViewModel::setThemeMode,
                onDynamicColorChange = settingsViewModel::setDynamicColor,
                onDeliveryReportsChange = settingsViewModel::setDeliveryReports,
                onNotificationsChange = settingsViewModel::setNotificationsEnabled,
                onSaveQuickReply = settingsViewModel::saveQuickReply,
                onDeleteQuickReply = settingsViewModel::deleteQuickReply,
                onUnblockNumber = settingsViewModel::unblockNumber,
              )
            }
          }
        }
      }
    } else {
      NavHost(navController = navController, startDestination = InboxRoute) {
        composable<InboxRoute> {
          InboxScreen(
            uiState = inboxState,
            selectedActiveThreadId = null,
            onThreadClick = { threadId ->
              navController.navigate(ThreadRoute(threadId))
            },
            onComposeClick = { navController.navigate(NewMessageRoute) },
            onOpenScheduled = { navController.navigate(ScheduledRoute) },
            onOpenArchived = { navController.navigate(ArchivedRoute) },
            onOpenStarred = { navController.navigate(StarredRoute) },
            onOpenSettings = { navController.navigate(SettingsRoute) },
            onRequestSmsPermissions = requestSmsPermissions,
            onRequestDefaultSmsRole = requestDefaultSmsRole,
            onDismissSetupBanner = inboxViewModel::dismissSetupBanner,
            onQueryChange = inboxViewModel::updateQuery,
            onCategoryFilterChange = inboxViewModel::setCategoryFilter,
            onDatePresetChange = inboxViewModel::setDatePreset,
            onCustomDateRangeChange = inboxViewModel::setCustomDateRange,
            onClearAllFilters = inboxViewModel::clearAllFilters,
            onToggleThreadSelection = inboxViewModel::toggleThreadSelection,
            onClearSelection = inboxViewModel::clearSelection,
            onPinSelected = inboxViewModel::togglePinSelected,
            onMarkSelectedRead = inboxViewModel::markSelectedRead,
            onArchiveSelected = inboxViewModel::archiveSelected,
            onDeleteSelected = inboxViewModel::deleteSelected,
            onArchiveThread = inboxViewModel::archiveThread,
            onUnarchiveThread = inboxViewModel::unarchiveThread,
            onTogglePinThread = { id, _ ->
              inboxViewModel.toggleThreadSelection(id)
              inboxViewModel.togglePinSelected()
            },
          )
        }
        composable<ThreadRoute> { entry ->
          val route = entry.toRoute<ThreadRoute>()
          val threadViewModel: ThreadViewModel =
            viewModel(
              key = "thread_${route.threadId}",
              factory = ThreadViewModel.Factory(route.threadId, container.smsRepository),
            )
          val threadState by threadViewModel.uiState.collectAsStateWithLifecycle()
          ThreadScreen(
            uiState = threadState,
            showBackNavigation = true,
            onBack = { navController.popBackStack() },
            onOpenScheduledDashboard = { navController.navigate(ScheduledRoute) },
            onComposerChanged = threadViewModel::onComposerTextChanged,
            onInsertQuickReply = threadViewModel::insertQuickReply,
            onSendNow = threadViewModel::sendNow,
            onScheduleMessage = threadViewModel::scheduleCurrentMessage,
            onRetryMessage = threadViewModel::retryFailedMessage,
            onToggleStarred = threadViewModel::toggleStarred,
            onDeleteMessage = threadViewModel::deleteMessage,
            onTogglePin = threadViewModel::togglePin,
            onToggleMuted = threadViewModel::toggleMuted,
            onArchiveThread = threadViewModel::archiveThread,
            onBlockContact = threadViewModel::blockContact,
            onDeleteThread = threadViewModel::deleteThread,
            onDismissError = threadViewModel::clearError,
          )
        }
        composable<NewMessageRoute> {
          val composeVm: ComposeViewModel =
            viewModel(
              factory = ComposeViewModel.Factory(container.smsRepository, container.platformBridge)
            )
          val composeState by composeVm.uiState.collectAsStateWithLifecycle()
          NewMessageScreen(
            uiState = composeState,
            onBack = { navController.popBackStack() },
            onRecipientChange = composeVm::updateRecipient,
            onSelectContact = composeVm::selectContact,
            onPickContactUri = composeVm::pickContactFromUri,
            onBodyChange = composeVm::updateMessageBody,
            onOpenOrSend = composeVm::openOrSendToRecipient,
            onThreadOpened = { tid ->
              navController.navigate(ThreadRoute(tid)) {
                popUpTo(NewMessageRoute) { inclusive = true }
              }
            },
          )
        }
        composable<ScheduledRoute> {
          ScheduledDashboardScreen(
            uiState = scheduledState,
            showBackNavigation = true,
            onBack = { navController.popBackStack() },
            onOpenThread = { tid -> navController.navigate(ThreadRoute(tid)) },
            onSelectTab = scheduledViewModel::setTab,
            onStartEditing = scheduledViewModel::startEditing,
            onDismissEditing = scheduledViewModel::dismissEditing,
            onSaveEdit = scheduledViewModel::saveEditedScheduledMessage,
            onCancelScheduled = scheduledViewModel::cancelScheduledMessage,
            onUndoCancel = scheduledViewModel::undoLastCancel,
            onSendNow = scheduledViewModel::sendNow,
            onDeleteRecord = scheduledViewModel::deleteRecord,
            onCancelAllPending = scheduledViewModel::cancelAllPending,
          )
        }
        composable<ArchivedRoute> {
          ArchivedThreadsScreen(
            archivedThreads = archivedThreads,
            onBack = { navController.popBackStack() },
            onOpenThread = { tid -> navController.navigate(ThreadRoute(tid)) },
            onUnarchive = inboxViewModel::unarchiveThread,
          )
        }
        composable<StarredRoute> {
          StarredMessagesScreen(
            starredMessages = starredMessages,
            onBack = { navController.popBackStack() },
            onOpenThread = { tid -> navController.navigate(ThreadRoute(tid)) },
            onUnstar = { id -> inboxViewModel.toggleStar(id, false) },
          )
        }
        composable<SettingsRoute> {
          SettingsScreen(
            uiState = settingsState,
            onBack = { navController.popBackStack() },
            onRequestSmsPermissions = requestSmsPermissions,
            onRequestDefaultSmsRole = requestDefaultSmsRole,
            onThemeModeChange = settingsViewModel::setThemeMode,
            onDynamicColorChange = settingsViewModel::setDynamicColor,
            onDeliveryReportsChange = settingsViewModel::setDeliveryReports,
            onNotificationsChange = settingsViewModel::setNotificationsEnabled,
            onSaveQuickReply = settingsViewModel::saveQuickReply,
            onDeleteQuickReply = settingsViewModel::deleteQuickReply,
            onUnblockNumber = settingsViewModel::unblockNumber,
          )
        }
      }
    }
  }
}
