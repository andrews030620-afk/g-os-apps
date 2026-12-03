package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.ScheduledMessageEntity
import com.example.data.local.entity.ScheduledStatus
import com.example.ui.components.ContactAvatar
import com.example.ui.components.DateTimeFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ScheduleMessageSheet
import com.example.ui.viewmodel.ScheduledDashboardUiState
import com.example.ui.viewmodel.ScheduledTab
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduledDashboardScreen(
  uiState: ScheduledDashboardUiState,
  showBackNavigation: Boolean,
  onBack: () -> Unit,
  onOpenThread: (Long) -> Unit,
  onSelectTab: (ScheduledTab) -> Unit,
  onStartEditing: (ScheduledMessageEntity) -> Unit,
  onDismissEditing: () -> Unit,
  onSaveEdit: (id: Long, body: String, scheduledAtMillis: Long) -> Unit,
  onCancelScheduled: (id: Long, onCancelled: () -> Unit) -> Unit,
  onUndoCancel: () -> Unit,
  onSendNow: (id: Long, onResult: (Boolean, String?) -> Unit) -> Unit,
  onDeleteRecord: (id: Long) -> Unit,
  onCancelAllPending: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var showOverflow by remember { mutableStateOf(false) }
  var confirmCancelAll by remember { mutableStateOf(false) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        navigationIcon = {
          if (showBackNavigation) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("scheduled_back_button")) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
          }
        },
        title = { Text("Scheduled Messages") },
        actions = {
          if (uiState.pendingMessages.isNotEmpty()) {
            Box {
              IconButton(
                onClick = { showOverflow = true },
                modifier = Modifier.testTag("scheduled_more_button"),
              ) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
              }
              DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                DropdownMenuItem(
                  text = { Text("Cancel all pending") },
                  leadingIcon = { Icon(Icons.Filled.Cancel, contentDescription = null) },
                  onClick = {
                    showOverflow = false
                    confirmCancelAll = true
                  },
                )
              }
            }
          }
        },
      )
    },
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      // Summary Hero Card for Pending Queue
      if (uiState.pendingMessages.isNotEmpty()) {
        val nextItem = uiState.pendingMessages.first()
        Surface(
          color = MaterialTheme.colorScheme.tertiaryContainer,
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.12f),
              ) {
                Icon(
                  imageVector = Icons.Filled.Schedule,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onTertiaryContainer,
                  modifier = Modifier.padding(10.dp),
                )
              }
              Column {
                Text(
                  text = "${uiState.pendingMessages.size} pending message${if (uiState.pendingMessages.size == 1) "" else "s"}",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Text(
                  text =
                    "Next to ${nextItem.displayName} · ${DateTimeFormatters.formatCountdown(nextItem.scheduledAtMillis)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                )
              }
            }
          }
        }
      }

      TabRow(selectedTabIndex = uiState.activeTab.ordinal) {
        Tab(
          selected = uiState.activeTab == ScheduledTab.PENDING,
          onClick = { onSelectTab(ScheduledTab.PENDING) },
          text = { Text("Pending (${uiState.pendingMessages.size})") },
          modifier = Modifier.testTag("scheduled_tab_pending"),
        )
        Tab(
          selected = uiState.activeTab == ScheduledTab.HISTORY,
          onClick = { onSelectTab(ScheduledTab.HISTORY) },
          text = { Text("History (${uiState.historyMessages.size})") },
          modifier = Modifier.testTag("scheduled_tab_history"),
        )
      }

      val activeList =
        if (uiState.activeTab == ScheduledTab.PENDING) uiState.pendingMessages
        else uiState.historyMessages

      if (activeList.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          EmptyStateView(
            title =
              if (uiState.activeTab == ScheduledTab.PENDING) stringResource(R.string.empty_scheduled_title)
              else "No scheduled history yet",
            subtitle =
              if (uiState.activeTab == ScheduledTab.PENDING) stringResource(R.string.empty_scheduled_subtitle)
              else "Sent, cancelled, or failed scheduled messages appear here.",
            showIllustration = uiState.activeTab == ScheduledTab.PENDING,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize().testTag("scheduled_list"),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(items = activeList, key = { it.id }) { item ->
            ScheduledMessageCard(
              item = item,
              onOpenThread = { onOpenThread(item.threadId) },
              onEdit = { onStartEditing(item) },
              onSendNow = {
                onSendNow(item.id) { ok, err ->
                  val msg = if (ok) "Sent to ${item.displayName}" else (err ?: "Failed to send SMS")
                  Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
              },
              onCancel = {
                onCancelScheduled(item.id) {
                  scope.launch {
                    val res =
                      snackbarHostState.showSnackbar(
                        message = "Scheduled message cancelled",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short,
                      )
                    if (res == SnackbarResult.ActionPerformed) {
                      onUndoCancel()
                    }
                  }
                }
              },
              onDeleteRecord = { onDeleteRecord(item.id) },
            )
          }
        }
      }
    }
  }

  uiState.editingItem?.let { item ->
    ScheduleMessageSheet(
      title = "Edit scheduled message",
      initialBody = item.body,
      initialScheduledMillis = item.scheduledAtMillis,
      allowEditingBody = true,
      confirmLabel = "Save changes",
      onConfirm = { newBody, newTime ->
        onSaveEdit(item.id, newBody, newTime)
        Toast.makeText(context, "Updated scheduled message", Toast.LENGTH_SHORT).show()
      },
      onDismiss = onDismissEditing,
    )
  }

  if (confirmCancelAll) {
    AlertDialog(
      onDismissRequest = { confirmCancelAll = false },
      title = { Text("Cancel all pending messages?") },
      text = {
        Text("All ${uiState.pendingMessages.size} queued outgoing SMS messages will be cancelled and will not be sent.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            confirmCancelAll = false
            onCancelAllPending()
          }
        ) {
          Text("Cancel all", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmCancelAll = false }) { Text("Keep") }
      },
    )
  }
}

@Composable
private fun ScheduledMessageCard(
  item: ScheduledMessageEntity,
  onOpenThread: () -> Unit,
  onEdit: () -> Unit,
  onSendNow: () -> Unit,
  onCancel: () -> Unit,
  onDeleteRecord: () -> Unit,
) {
  val isPending = item.status == ScheduledStatus.PENDING || item.status == ScheduledStatus.SENDING
  ElevatedCard(
    onClick = onOpenThread,
    modifier = Modifier.fillMaxWidth().testTag("scheduled_card_${item.id}"),
    colors =
      CardDefaults.elevatedCardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
      ),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ContactAvatar(displayName = item.displayName, address = item.address, size = 40.dp)
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = item.displayName,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (item.displayName != item.address) {
              Text(
                text = item.address,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        val badgeBg =
          when (item.status) {
            ScheduledStatus.PENDING -> MaterialTheme.colorScheme.primaryContainer
            ScheduledStatus.SENDING -> MaterialTheme.colorScheme.secondaryContainer
            ScheduledStatus.SENT -> MaterialTheme.colorScheme.secondaryContainer
            ScheduledStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
            ScheduledStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceContainerHigh
          }
        val badgeFg =
          when (item.status) {
            ScheduledStatus.PENDING -> MaterialTheme.colorScheme.onPrimaryContainer
            ScheduledStatus.SENDING -> MaterialTheme.colorScheme.onSecondaryContainer
            ScheduledStatus.SENT -> MaterialTheme.colorScheme.onSecondaryContainer
            ScheduledStatus.FAILED -> MaterialTheme.colorScheme.onErrorContainer
            ScheduledStatus.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
          }

        Surface(color = badgeBg, shape = RoundedCornerShape(10.dp)) {
          Text(
            text =
              if (item.status == ScheduledStatus.PENDING)
                DateTimeFormatters.formatCountdown(item.scheduledAtMillis)
              else item.status.name.lowercase().replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = badgeFg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = item.body,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(12.dp),
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          Icons.Filled.Schedule,
          contentDescription = null,
          modifier = Modifier.size(15.dp),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = DateTimeFormatters.formatDateTime(item.scheduledAtMillis),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (item.errorMessage != null) {
        Text(
          text = item.errorMessage,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }

      if (isPending) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledTonalButton(
            onClick = onEdit,
            modifier = Modifier.weight(1f).testTag("edit_scheduled_${item.id}"),
          ) {
            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_edit))
          }
          OutlinedButton(
            onClick = onSendNow,
            modifier = Modifier.weight(1f).testTag("send_now_scheduled_${item.id}"),
          ) {
            Icon(
              Icons.AutoMirrored.Filled.Send,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_send_now))
          }
          IconButton(
            onClick = onCancel,
            modifier = Modifier.size(48.dp).testTag("cancel_scheduled_${item.id}"),
          ) {
            Icon(
              Icons.Filled.Cancel,
              contentDescription = stringResource(R.string.action_cancel),
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(onClick = onEdit) { Text("Reschedule") }
          TextButton(onClick = onDeleteRecord) {
            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Remove")
          }
        }
      }
    }
  }
}
