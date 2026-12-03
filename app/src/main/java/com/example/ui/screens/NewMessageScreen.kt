package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.platform.DeviceContact
import com.example.ui.components.ContactAvatar
import com.example.ui.components.DateTimeFormatters
import com.example.ui.components.ScheduleMessageSheet
import com.example.ui.viewmodel.ComposeUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMessageScreen(
  uiState: ComposeUiState,
  onBack: () -> Unit,
  onRecipientChange: (String) -> Unit,
  onSelectContact: (DeviceContact) -> Unit,
  onPickContactUri: (android.net.Uri) -> Unit,
  onBodyChange: (String) -> Unit,
  onOpenOrSend: (sendImmediately: Boolean, scheduledAtMillis: Long?, onCreated: (Long) -> Unit) -> Unit,
  onThreadOpened: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showScheduleSheet by remember { mutableStateOf(false) }

  val contactPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
      uri?.let { onPickContactUri(it) }
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("compose_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
          }
        },
        title = { Text("New message") },
        actions = {
          IconButton(
            onClick = { contactPickerLauncher.launch(null) },
            modifier = Modifier.testTag("pick_contact_button"),
          ) {
            Icon(Icons.Filled.Contacts, contentDescription = "Pick contact")
          }
        },
      )
    },
    bottomBar = {
      Surface(
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().imePadding().navigationBarsPadding(),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = uiState.messageBody,
            onValueChange = onBodyChange,
            placeholder = { Text("Type a message (optional)") },
            maxLines = 4,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().testTag("compose_body_input"),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            FilledTonalButton(
              onClick = { showScheduleSheet = true },
              enabled = uiState.recipientInput.isNotBlank() && uiState.messageBody.isNotBlank(),
              modifier = Modifier.weight(1f).testTag("compose_schedule_button"),
            ) {
              Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Schedule")
            }
            Button(
              onClick = {
                onOpenOrSend(uiState.messageBody.isNotBlank(), null, onThreadOpened)
              },
              enabled = uiState.recipientInput.isNotBlank() && !uiState.isSending,
              modifier = Modifier.weight(1f).testTag("compose_send_button"),
            ) {
              Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(if (uiState.messageBody.isNotBlank()) "Send" else "Open Chat")
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      OutlinedTextField(
        value = uiState.recipientInput,
        onValueChange = onRecipientChange,
        label = { Text("To (name or phone number)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        shape = RoundedCornerShape(16.dp),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("compose_recipient_input"),
      )

      HorizontalDivider()

      if (uiState.filteredContacts.isEmpty()) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text =
              if (uiState.hasContactsPermission) "Enter any phone number above to message."
              else "Type a phone number above or tap the Contacts icon to pick a recipient.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(vertical = 8.dp),
        ) {
          items(items = uiState.filteredContacts, key = { "${it.id}_${it.normalizedNumber}" }) { contact ->
            ListItem(
              headlineContent = { Text(contact.displayName) },
              supportingContent = { Text(contact.phoneNumber) },
              leadingContent = {
                ContactAvatar(displayName = contact.displayName, address = contact.phoneNumber)
              },
              modifier =
                Modifier.clickable {
                  onSelectContact(contact)
                  if (uiState.messageBody.isBlank()) {
                    onOpenOrSend(false, null, onThreadOpened)
                  }
                },
            )
          }
        }
      }
    }
  }

  if (showScheduleSheet) {
    ScheduleMessageSheet(
      title = "Schedule message",
      initialBody = uiState.messageBody,
      allowEditingBody = true,
      confirmLabel = "Schedule",
      onConfirm = { body, triggerMillis ->
        onBodyChange(body)
        showScheduleSheet = false
        onOpenOrSend(false, triggerMillis) { threadId ->
          Toast.makeText(
              context,
              "Scheduled for ${DateTimeFormatters.formatDateTime(triggerMillis)}",
              Toast.LENGTH_SHORT,
            )
            .show()
          onThreadOpened(threadId)
        }
      },
      onDismiss = { showScheduleSheet = false },
    )
  }
}
