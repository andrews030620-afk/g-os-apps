package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.ThreadEntity
import com.example.data.preferences.ThemeMode
import com.example.ui.components.ContactAvatar
import com.example.ui.components.DateTimeFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.viewmodel.SettingsUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchivedThreadsScreen(
  archivedThreads: List<ThreadEntity>,
  onBack: () -> Unit,
  onOpenThread: (Long) -> Unit,
  onUnarchive: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("archived_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
          }
        },
        title = { Text("Archived") },
      )
    },
  ) { innerPadding ->
    if (archivedThreads.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
        EmptyStateView(
          title = "No archived threads",
          subtitle = "Swipe left on any conversation in your inbox to archive it cleanly.",
          showIllustration = false,
        )
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentPadding = PaddingValues(vertical = 8.dp),
      ) {
        items(items = archivedThreads, key = { it.threadId }) { thread ->
          ListItem(
            headlineContent = { Text(thread.displayName) },
            supportingContent = {
              Text(thread.snippet, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            leadingContent = {
              ContactAvatar(displayName = thread.displayName, address = thread.address)
            },
            trailingContent = {
              IconButton(onClick = { onUnarchive(thread.threadId) }) {
                Icon(Icons.Filled.Unarchive, contentDescription = "Unarchive")
              }
            },
            modifier = Modifier.clickable { onOpenThread(thread.threadId) },
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredMessagesScreen(
  starredMessages: List<MessageEntity>,
  onBack: () -> Unit,
  onOpenThread: (Long) -> Unit,
  onUnstar: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboard = LocalClipboardManager.current
  val context = LocalContext.current

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("starred_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
          }
        },
        title = { Text("Starred Messages") },
      )
    },
  ) { innerPadding ->
    if (starredMessages.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
        EmptyStateView(
          title = "No starred messages",
          subtitle = "Long-press any SMS bubble inside a thread to star important details.",
          showIllustration = false,
        )
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(items = starredMessages, key = { it.id }) { msg ->
          ElevatedCard(
            onClick = { onOpenThread(msg.threadId) },
            colors =
              CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
              ),
          ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = msg.address,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(
                    text = DateTimeFormatters.formatDateTime(msg.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  IconButton(onClick = { onUnstar(msg.id) }) {
                    Icon(
                      Icons.Filled.Star,
                      contentDescription = "Remove star",
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }
              Text(
                text = msg.body,
                style = MaterialTheme.typography.bodyMedium,
                modifier =
                  Modifier.clickable {
                    clipboard.setText(AnnotatedString(msg.body))
                    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                  },
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  uiState: SettingsUiState,
  onBack: () -> Unit,
  onRequestSmsPermissions: () -> Unit,
  onRequestDefaultSmsRole: () -> Unit,
  onThemeModeChange: (ThemeMode) -> Unit,
  onDynamicColorChange: (Boolean) -> Unit,
  onDeliveryReportsChange: (Boolean) -> Unit,
  onNotificationsChange: (Boolean) -> Unit,
  onSaveQuickReply: (title: String, body: String, existingId: Long) -> Unit,
  onDeleteQuickReply: (Long) -> Unit,
  onUnblockNumber: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showAddReplyDialog by remember { mutableStateOf(false) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
          }
        },
        title = { Text("Settings") },
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(bottom = 32.dp),
    ) {
      item {
        SectionHeader("SMS Platform & Permissions")
        ListItem(
          headlineContent = { Text("Default SMS App") },
          supportingContent = {
            Text(
              if (uiState.permissionStatus.isDefaultSmsApp) "Relay is your default SMS app"
              else "Set Relay as default to intercept incoming SMS and delete system threads"
            )
          },
          trailingContent = {
            if (uiState.permissionStatus.isDefaultSmsApp) {
              Icon(
                Icons.Filled.CheckCircle,
                contentDescription = "Active",
                tint = MaterialTheme.colorScheme.primary,
              )
            } else {
              FilledTonalButton(onClick = onRequestDefaultSmsRole) { Text("Set default") }
            }
          },
        )
        ListItem(
          headlineContent = { Text("SMS & Contacts Permissions") },
          supportingContent = {
            Text(
              if (uiState.permissionStatus.hasCoreSmsPermissions) "SMS access granted"
              else "Grant SMS permissions to sync and send messages"
            )
          },
          trailingContent = {
            if (uiState.permissionStatus.hasCoreSmsPermissions) {
              Icon(
                Icons.Filled.CheckCircle,
                contentDescription = "Granted",
                tint = MaterialTheme.colorScheme.primary,
              )
            } else {
              FilledTonalButton(onClick = onRequestSmsPermissions) { Text("Grant") }
            }
          },
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
      }

      item {
        SectionHeader("Appearance")
        ListItem(
          headlineContent = { Text("Material You Dynamic Color") },
          supportingContent = { Text("Adapt colors to your device wallpaper (Android 12+)") },
          trailingContent = {
            Switch(
              checked = uiState.preferences.useDynamicColor,
              onCheckedChange = onDynamicColorChange,
            )
          },
        )
        ThemeMode.entries.forEach { mode ->
          ListItem(
            headlineContent = { Text(mode.label) },
            leadingContent = {
              RadioButton(
                selected = uiState.preferences.themeMode == mode,
                onClick = { onThemeModeChange(mode) },
              )
            },
            modifier = Modifier.clickable { onThemeModeChange(mode) },
          )
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
      }

      item {
        SectionHeader("Messaging")
        ListItem(
          headlineContent = { Text("SMS delivery reports") },
          supportingContent = { Text("Request carrier confirmation when sent SMS are delivered") },
          trailingContent = {
            Switch(
              checked = uiState.preferences.deliveryReportsEnabled,
              onCheckedChange = onDeliveryReportsChange,
            )
          },
        )
        ListItem(
          headlineContent = { Text("Incoming SMS notifications") },
          supportingContent = { Text("Show high-priority alerts for unmuted threads") },
          trailingContent = {
            Switch(
              checked = uiState.preferences.notificationsEnabled,
              onCheckedChange = onNotificationsChange,
            )
          },
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Quick Reply Templates",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          TextButton(onClick = { showAddReplyDialog = true }) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add")
          }
        }
      }

      items(items = uiState.quickReplies, key = { "qr_${it.id}" }) { reply ->
        ListItem(
          headlineContent = { Text(reply.title) },
          supportingContent = { Text(reply.body, maxLines = 2, overflow = TextOverflow.Ellipsis) },
          leadingContent = { Icon(Icons.Filled.Bolt, contentDescription = null) },
          trailingContent = {
            IconButton(onClick = { onDeleteQuickReply(reply.id) }) {
              Icon(Icons.Filled.Delete, contentDescription = "Delete template")
            }
          },
        )
      }

      if (uiState.blockedNumbers.isNotEmpty()) {
        item {
          HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
          SectionHeader("Blocked Numbers")
        }
        items(items = uiState.blockedNumbers, key = { "blk_${it.normalizedAddress}" }) { blocked ->
          ListItem(
            headlineContent = { Text(blocked.rawAddress) },
            leadingContent = { Icon(Icons.Filled.Block, contentDescription = null) },
            trailingContent = {
              TextButton(onClick = { onUnblockNumber(blocked.normalizedAddress) }) {
                Text("Unblock")
              }
            },
          )
        }
      }
    }
  }

  if (showAddReplyDialog) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAddReplyDialog = false },
      title = { Text("New quick reply") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Label (e.g. Driving)") },
            singleLine = true,
          )
          OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text("Message text") },
            minLines = 2,
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            if (title.isNotBlank() && body.isNotBlank()) {
              onSaveQuickReply(title, body, 0L)
              showAddReplyDialog = false
            }
          }
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddReplyDialog = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun SectionHeader(title: String) {
  Text(
    text = title,
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
  )
}
