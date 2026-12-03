package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ConversationFilter
import com.example.data.DateRangePreset
import com.example.data.local.dao.ThreadSearchHit
import com.example.data.local.entity.MessageCategory
import com.example.ui.components.ContactAvatar
import com.example.ui.components.DateRangeFilterModal
import com.example.ui.components.DateTimeFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.viewmodel.InboxUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
  uiState: InboxUiState,
  selectedActiveThreadId: Long?,
  onThreadClick: (Long) -> Unit,
  onComposeClick: () -> Unit,
  onOpenScheduled: () -> Unit,
  onOpenArchived: () -> Unit,
  onOpenStarred: () -> Unit,
  onOpenSettings: () -> Unit,
  onRequestSmsPermissions: () -> Unit,
  onRequestDefaultSmsRole: () -> Unit,
  onDismissSetupBanner: () -> Unit,
  onQueryChange: (String) -> Unit,
  onCategoryFilterChange: (ConversationFilter) -> Unit,
  onDatePresetChange: (DateRangePreset) -> Unit,
  onCustomDateRangeChange: (Long?, Long?) -> Unit,
  onClearAllFilters: () -> Unit,
  onToggleThreadSelection: (Long) -> Unit,
  onClearSelection: () -> Unit,
  onPinSelected: () -> Unit,
  onMarkSelectedRead: (Boolean) -> Unit,
  onArchiveSelected: () -> Unit,
  onDeleteSelected: () -> Unit,
  onArchiveThread: (Long) -> Unit,
  onUnarchiveThread: (Long) -> Unit,
  onTogglePinThread: (Long, Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var showOverflowMenu by remember { mutableStateOf(false) }
  var showDateRangeModal by remember { mutableStateOf(false) }

  val inSelectionMode = uiState.selectedThreadIds.isNotEmpty()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      if (inSelectionMode) {
        TopAppBar(
          title = { Text("${uiState.selectedThreadIds.size} selected") },
          navigationIcon = {
            IconButton(onClick = onClearSelection, modifier = Modifier.testTag("clear_selection_button")) {
              Icon(Icons.Filled.Close, contentDescription = "Clear selection")
            }
          },
          actions = {
            IconButton(onClick = onPinSelected, modifier = Modifier.testTag("bulk_pin_button")) {
              Icon(Icons.Filled.PushPin, contentDescription = "Pin or unpin")
            }
            IconButton(
              onClick = { onMarkSelectedRead(true) },
              modifier = Modifier.testTag("bulk_read_button"),
            ) {
              Icon(Icons.Filled.MarkChatRead, contentDescription = "Mark as read")
            }
            IconButton(onClick = onArchiveSelected, modifier = Modifier.testTag("bulk_archive_button")) {
              Icon(Icons.Filled.Archive, contentDescription = "Archive")
            }
            IconButton(onClick = onDeleteSelected, modifier = Modifier.testTag("bulk_delete_button")) {
              Icon(Icons.Filled.Delete, contentDescription = "Delete")
            }
          },
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        )
      } else {
        TopAppBar(
          title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
              )
            }
          },
          actions = {
            IconButton(onClick = onOpenScheduled, modifier = Modifier.testTag("nav_scheduled_button")) {
              BadgedBox(
                badge = {
                  if (uiState.pendingScheduledCount > 0) {
                    Badge { Text(uiState.pendingScheduledCount.toString()) }
                  }
                }
              ) {
                Icon(Icons.Filled.Schedule, contentDescription = "Scheduled messages")
              }
            }
            Box {
              IconButton(
                onClick = { showOverflowMenu = true },
                modifier = Modifier.testTag("inbox_more_button"),
              ) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
              }
              DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                DropdownMenuItem(
                  text = { Text("Scheduled messages") },
                  leadingIcon = { Icon(Icons.Filled.Schedule, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onOpenScheduled()
                  },
                )
                DropdownMenuItem(
                  text = { Text("Archived") },
                  leadingIcon = { Icon(Icons.Filled.Archive, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onOpenArchived()
                  },
                )
                DropdownMenuItem(
                  text = { Text("Starred") },
                  leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onOpenStarred()
                  },
                )
                HorizontalDivider()
                DropdownMenuItem(
                  text = { Text("Settings") },
                  leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onOpenSettings()
                  },
                )
              }
            }
          },
        )
      }
    },
    floatingActionButton = {
      if (!inSelectionMode) {
        ExtendedFloatingActionButton(
          onClick = onComposeClick,
          icon = { Icon(Icons.Filled.Edit, contentDescription = null) },
          text = { Text(stringResource(R.string.compose_fab)) },
          modifier = Modifier.testTag("compose_fab"),
        )
      }
    },
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      // Search Bar Pill
      InboxSearchBar(
        query = uiState.criteria.query,
        hasDateFilter = uiState.criteria.datePreset != DateRangePreset.ANY,
        onQueryChange = onQueryChange,
        onOpenDatePicker = { showDateRangeModal = true },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
      )

      // Multi-Faceted Category & Date Preset Filter Chips
      FilterBarRow(
        selectedCategory = uiState.criteria.filter,
        selectedDatePreset = uiState.criteria.datePreset,
        customStartMillis = uiState.criteria.customStartMillis,
        customEndMillis = uiState.criteria.customEndMillis,
        onCategorySelected = onCategoryFilterChange,
        onDatePresetSelected = { preset ->
          if (preset == DateRangePreset.CUSTOM) {
            showDateRangeModal = true
          } else {
            onDatePresetChange(preset)
          }
        },
      )

      // Active Filter Summary Banner
      AnimatedVisibility(visible = uiState.hasActiveFilters) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
          shape = RoundedCornerShape(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            val summaryText =
              buildString {
                append("${uiState.conversations.size} result")
                if (uiState.conversations.size != 1) append("s")
                if (uiState.criteria.datePreset == DateRangePreset.CUSTOM &&
                  uiState.criteria.customStartMillis != null
                ) {
                  append(" · ${DateTimeFormatters.formatShortDate(uiState.criteria.customStartMillis)}")
                  uiState.criteria.customEndMillis?.let {
                    append("–${DateTimeFormatters.formatShortDate(it)}")
                  }
                } else if (uiState.criteria.datePreset != DateRangePreset.ANY) {
                  append(" · ${uiState.criteria.datePreset.label}")
                }
              }
            Text(
              text = summaryText,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            TextButton(
              onClick = onClearAllFilters,
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
              modifier = Modifier.testTag("clear_filters_button"),
            ) {
              Text("Clear all")
            }
          }
        }
      }

      // Permission & Default SMS Setup Card
      val needsSetup =
        !uiState.permissionStatus.hasCoreSmsPermissions || !uiState.permissionStatus.isDefaultSmsApp
      AnimatedVisibility(visible = needsSetup && !uiState.setupBannerDismissed) {
        SetupPermissionsBanner(
          hasCorePermissions = uiState.permissionStatus.hasCoreSmsPermissions,
          isDefaultSmsApp = uiState.permissionStatus.isDefaultSmsApp,
          onGrantPermissions = onRequestSmsPermissions,
          onSetDefaultSms = onRequestDefaultSmsRole,
          onDismiss = onDismissSetupBanner,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
      }

      if (uiState.conversations.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          if (uiState.hasActiveFilters) {
            EmptyStateView(
              title = stringResource(R.string.empty_search_title),
              subtitle = stringResource(R.string.empty_search_subtitle),
              showIllustration = false,
              actionLabel = stringResource(R.string.action_clear_filters),
              onAction = onClearAllFilters,
            )
          } else {
            EmptyStateView(
              title = stringResource(R.string.empty_inbox_title),
              subtitle = stringResource(R.string.empty_inbox_subtitle),
              showIllustration = true,
              actionLabel = if (uiState.permissionStatus.hasCoreSmsPermissions) "New message" else "Grant SMS access",
              onAction =
                if (uiState.permissionStatus.hasCoreSmsPermissions) onComposeClick
                else onRequestSmsPermissions,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize().testTag("conversation_list"),
          contentPadding = PaddingValues(bottom = 96.dp),
        ) {
          items(items = uiState.conversations, key = { it.thread.threadId }) { hit ->
            val thread = hit.thread
            val dismissState =
              rememberSwipeToDismissBoxState(
                confirmValueChange = { value ->
                  when (value) {
                    SwipeToDismissBoxValue.EndToStart -> {
                      onArchiveThread(thread.threadId)
                      scope.launch {
                        val res =
                          snackbarHostState.showSnackbar(
                            message = "Archived ${thread.displayName}",
                            actionLabel = "Undo",
                            duration = SnackbarDuration.Short,
                          )
                        if (res == SnackbarResult.ActionPerformed) {
                          onUnarchiveThread(thread.threadId)
                        }
                      }
                      true
                    }
                    SwipeToDismissBoxValue.StartToEnd -> {
                      onTogglePinThread(thread.threadId, !thread.isPinned)
                      false
                    }
                    SwipeToDismissBoxValue.Settled -> false
                  }
                }
              )

            SwipeToDismissBox(
              state = dismissState,
              backgroundContent = {
                val direction = dismissState.dismissDirection
                val bgColor =
                  when (direction) {
                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.secondaryContainer
                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                    SwipeToDismissBoxValue.Settled -> MaterialTheme.colorScheme.surface
                  }
                Box(
                  modifier = Modifier.fillMaxSize().background(bgColor).padding(horizontal = 24.dp),
                  contentAlignment =
                    if (direction == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd
                    else Alignment.CenterStart,
                ) {
                  if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Icon(
                      Icons.Filled.Archive,
                      contentDescription = "Archive",
                      tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                  } else if (direction == SwipeToDismissBoxValue.StartToEnd) {
                    Icon(
                      Icons.Filled.PushPin,
                      contentDescription = "Pin",
                      tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                }
              },
            ) {
              ConversationRow(
                hit = hit,
                isQueryActive = uiState.hasActiveFilters,
                isSelected = thread.threadId in uiState.selectedThreadIds,
                isDetailActive = selectedActiveThreadId == thread.threadId,
                onClick = {
                  if (inSelectionMode) onToggleThreadSelection(thread.threadId)
                  else onThreadClick(thread.threadId)
                },
                onLongClick = { onToggleThreadSelection(thread.threadId) },
              )
            }
          }
        }
      }
    }
  }

  if (showDateRangeModal) {
    DateRangeFilterModal(
      initialStartMillis = uiState.criteria.customStartMillis,
      initialEndMillis = uiState.criteria.customEndMillis,
      onConfirm = { start, end ->
        onCustomDateRangeChange(start, end)
        showDateRangeModal = false
      },
      onDismiss = { showDateRangeModal = false },
    )
  }
}

@Composable
private fun InboxSearchBar(
  query: String,
  hasDateFilter: Boolean,
  onQueryChange: (String) -> Unit,
  onOpenDatePicker: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth().height(52.dp),
    shape = RoundedCornerShape(28.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tonalElevation = 1.dp,
  ) {
    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Filled.Search,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.width(10.dp))
      Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (query.isEmpty()) {
          Text(
            text = stringResource(R.string.search_placeholder),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        BasicTextField(
          value = query,
          onValueChange = onQueryChange,
          singleLine = true,
          textStyle =
            MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
          cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
          modifier = Modifier.fillMaxWidth().testTag("inbox_search_input"),
        )
      }
      if (query.isNotEmpty()) {
        IconButton(
          onClick = { onQueryChange("") },
          modifier = Modifier.testTag("clear_search_button"),
        ) {
          Icon(
            Icons.Filled.Close,
            contentDescription = stringResource(R.string.cd_clear_search),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      IconButton(
        onClick = onOpenDatePicker,
        modifier = Modifier.testTag("open_date_range_button"),
      ) {
        BadgedBox(
          badge = {
            if (hasDateFilter) {
              Badge(containerColor = MaterialTheme.colorScheme.primary)
            }
          }
        ) {
          Icon(
            imageVector = Icons.Filled.CalendarMonth,
            contentDescription = stringResource(R.string.cd_date_filter),
            tint =
              if (hasDateFilter) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun FilterBarRow(
  selectedCategory: ConversationFilter,
  selectedDatePreset: DateRangePreset,
  customStartMillis: Long?,
  customEndMillis: Long?,
  onCategorySelected: (ConversationFilter) -> Unit,
  onDatePresetSelected: (DateRangePreset) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      ConversationFilter.entries.forEach { filter ->
        val selected = filter == selectedCategory
        FilterChip(
          selected = selected,
          onClick = {
            if (selected && filter != ConversationFilter.ALL) {
              onCategorySelected(ConversationFilter.ALL)
            } else {
              onCategorySelected(filter)
            }
          },
          label = { Text(filter.label) },
          leadingIcon =
            if (selected) {
              { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
            } else null,
          modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
        )
      }
    }

    Row(
      modifier =
        Modifier.fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp)
          .padding(bottom = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      DateRangePreset.entries.forEach { preset ->
        val selected = preset == selectedDatePreset
        val label =
          if (preset == DateRangePreset.CUSTOM && selected && customStartMillis != null) {
            val endText = customEndMillis?.let { "–${DateTimeFormatters.formatShortDate(it)}" } ?: ""
            "${DateTimeFormatters.formatShortDate(customStartMillis)}$endText"
          } else {
            preset.label
          }
        FilterChip(
          selected = selected,
          onClick = { onDatePresetSelected(preset) },
          label = { Text(label) },
          leadingIcon =
            if (preset == DateRangePreset.CUSTOM) {
              {
                Icon(
                  Icons.Filled.CalendarMonth,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              }
            } else null,
          modifier = Modifier.testTag("date_chip_${preset.name.lowercase()}"),
        )
      }
    }
  }
}

@Composable
private fun SetupPermissionsBanner(
  hasCorePermissions: Boolean,
  isDefaultSmsApp: Boolean,
  onGrantPermissions: () -> Unit,
  onSetDefaultSms: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  ElevatedCard(
    modifier = modifier.fillMaxWidth(),
    colors =
      CardDefaults.elevatedCardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
      ),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            Icons.Filled.Sms,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = stringResource(R.string.setup_banner_title),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Filled.Close, contentDescription = "Dismiss setup card")
        }
      }
      Text(
        text = stringResource(R.string.setup_banner_body),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!hasCorePermissions) {
          Button(
            onClick = onGrantPermissions,
            modifier = Modifier.testTag("grant_sms_permission_button"),
          ) {
            Text(stringResource(R.string.action_grant_permissions))
          }
        }
        if (!isDefaultSmsApp) {
          OutlinedButton(
            onClick = onSetDefaultSms,
            modifier = Modifier.testTag("set_default_sms_button"),
          ) {
            Text(stringResource(R.string.action_set_default_sms))
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
  hit: ThreadSearchHit,
  isQueryActive: Boolean,
  isSelected: Boolean,
  isDetailActive: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
) {
  val thread = hit.thread
  val isUnread = thread.unreadCount > 0
  val displaySnippet =
    when {
      isQueryActive && !hit.matchedBody.isNullOrBlank() -> hit.matchedBody
      thread.draftText.isNotBlank() -> "Draft: ${thread.draftText}"
      else -> thread.snippet.ifBlank { "No messages yet" }
    }
  val displayTime =
    if (isQueryActive && hit.matchedTimestamp != null) hit.matchedTimestamp else thread.lastTimestamp

  val rowBg =
    when {
      isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
      isDetailActive -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
      else -> MaterialTheme.colorScheme.surface
    }

  Surface(
    color = rowBg,
    modifier =
      Modifier.fillMaxWidth()
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .testTag("thread_row_${thread.threadId}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (isSelected) {
        Box(
          modifier =
            Modifier.size(48.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            Icons.Filled.Check,
            contentDescription = "Selected",
            tint = MaterialTheme.colorScheme.onPrimary,
          )
        }
      } else {
        ContactAvatar(
          displayName = thread.displayName,
          address = thread.address,
          isPinned = thread.isPinned,
          size = 48.dp,
        )
      }

      Spacer(modifier = Modifier.width(14.dp))

      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = thread.displayName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (thread.isMuted) {
              Icon(
                imageVector = Icons.Filled.NotificationsOff,
                contentDescription = "Muted",
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = DateTimeFormatters.formatRelativeTimestamp(displayTime),
            style = MaterialTheme.typography.labelSmall,
            color =
              if (isUnread) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
          )
        }

        Spacer(modifier = Modifier.height(3.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = displaySnippet,
            style = MaterialTheme.typography.bodyMedium,
            color =
              when {
                thread.draftText.isNotBlank() && !isQueryActive -> MaterialTheme.colorScheme.tertiary
                isUnread -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              },
            fontWeight = if (isUnread) FontWeight.Medium else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (isUnread) {
              Box(
                modifier =
                  Modifier.clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = thread.unreadCount.toString(),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              }
            } else if (isQueryActive && hit.matchCount > 1) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
              ) {
                Text(
                  text = "${hit.matchCount} hits",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            } else if (thread.primaryCategory != MessageCategory.OTHER &&
              thread.primaryCategory != MessageCategory.PERSONAL
            ) {
              Text(
                text = thread.primaryCategory.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
              )
            }
          }
        }
      }
    }
  }
}
