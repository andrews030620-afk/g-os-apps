package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.MessageStatus
import com.example.data.local.entity.QuickReplyEntity
import com.example.domain.SmsSegmentInfo
import com.example.ui.components.ContactAvatar
import com.example.ui.components.DateTimeFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ScheduleMessageSheet
import com.example.ui.viewmodel.ThreadUiState
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadScreen(
  uiState: ThreadUiState,
  showBackNavigation: Boolean,
  onBack: () -> Unit,
  onOpenScheduledDashboard: () -> Unit,
  onComposerChanged: (String) -> Unit,
  onInsertQuickReply: (String) -> Unit,
  onSendNow: () -> Unit,
  onScheduleMessage: (Long, () -> Unit) -> Unit,
  onRetryMessage: (Long) -> Unit,
  onToggleStarred: (Long, Boolean) -> Unit,
  onDeleteMessage: (Long) -> Unit,
  onTogglePin: () -> Unit,
  onToggleMuted: () -> Unit,
  onArchiveThread: () -> Unit,
  onBlockContact: () -> Unit,
  onDeleteThread: () -> Unit,
  onDismissError: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val listState = rememberLazyListState()

  var showOverflow by remember { mutableStateOf(false) }
  var showQuickReplySheet by remember { mutableStateOf(false) }
  var showScheduleSheet by remember { mutableStateOf(false) }
  var selectedMessageForSheet by remember { mutableStateOf<MessageEntity?>(null) }
  var confirmDeleteThread by remember { mutableStateOf(false) }
  var expandedMessageIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

  val thread = uiState.thread
  val messages = uiState.messages

  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.size - 1)
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      TopAppBar(
        navigationIcon = {
          if (showBackNavigation) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("thread_back_button")) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
          }
        },
        title = {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ContactAvatar(
              displayName = thread?.displayName ?: "Message",
              address = thread?.address ?: "",
              size = 38.dp,
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
              Text(
                text = thread?.displayName ?: "Conversation",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (thread != null && thread.displayName != thread.address) {
                Text(
                  text = thread.address,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                )
              }
            }
          }
        },
        actions = {
          if (thread != null) {
            IconButton(
              onClick = {
                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${thread.address}"))
                runCatching { context.startActivity(dialIntent) }
              },
              modifier = Modifier.testTag("thread_call_button"),
            ) {
              Icon(Icons.Filled.Call, contentDescription = stringResource(R.string.cd_call_contact))
            }
            Box {
              IconButton(
                onClick = { showOverflow = true },
                modifier = Modifier.testTag("thread_more_button"),
              ) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
              }
              DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                DropdownMenuItem(
                  text = { Text(if (thread.isPinned) "Unpin conversation" else "Pin conversation") },
                  leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                  onClick = {
                    showOverflow = false
                    onTogglePin()
                  },
                )
                DropdownMenuItem(
                  text = { Text(if (thread.isMuted) "Unmute notifications" else "Mute notifications") },
                  leadingIcon = { Icon(Icons.Filled.NotificationsOff, contentDescription = null) },
                  onClick = {
                    showOverflow = false
                    onToggleMuted()
                  },
                )
                DropdownMenuItem(
                  text = { Text("Archive") },
                  leadingIcon = { Icon(Icons.Filled.Archive, contentDescription = null) },
                  onClick = {
                    showOverflow = false
                    onArchiveThread()
                    if (showBackNavigation) onBack()
                  },
                )
                DropdownMenuItem(
                  text = { Text("Block number") },
                  leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                  onClick = {
                    showOverflow = false
                    onBlockContact()
                    Toast.makeText(context, "Blocked ${thread.displayName}", Toast.LENGTH_SHORT).show()
                    if (showBackNavigation) onBack()
                  },
                )
                HorizontalDivider()
                DropdownMenuItem(
                  text = { Text("Delete conversation") },
                  leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                  onClick = {
                    showOverflow = false
                    confirmDeleteThread = true
                  },
                )
              }
            }
          }
        },
      )
    },
    bottomBar = {
      ThreadComposerBar(
        text = uiState.composerText,
        segmentInfo = uiState.segmentInfo,
        onTextChange = onComposerChanged,
        onOpenQuickReplies = { showQuickReplySheet = true },
        onOpenSchedule = { showScheduleSheet = true },
        onSend = onSendNow,
      )
    },
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      AnimatedVisibility(visible = uiState.errorBanner != null) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = uiState.errorBanner.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismissError) { Text("Dismiss") }
          }
        }
      }

      AnimatedVisibility(visible = uiState.pendingScheduled.isNotEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.tertiaryContainer,
          onClick = onOpenScheduledDashboard,
          modifier = Modifier.fillMaxWidth().testTag("thread_pending_scheduled_banner"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                Icons.Filled.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(18.dp),
              )
              val nextTime =
                uiState.pendingScheduled.firstOrNull()?.scheduledAtMillis?.let {
                  DateTimeFormatters.formatDateTime(it)
                } ?: ""
              Text(
                text = "${uiState.pendingScheduled.size} scheduled · Next: $nextTime",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }
            Text(
              text = "Manage",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      if (messages.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          EmptyStateView(
            title = "Start the conversation",
            subtitle = "Send a text now or tap the clock icon to schedule an SMS for later.",
            showIllustration = false,
          )
        }
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize().testTag("thread_message_list"),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          itemsIndexed(items = messages, key = { _, msg -> msg.id }) { index, msg ->
            val prev = messages.getOrNull(index - 1)
            val next = messages.getOrNull(index + 1)

            val showDateHeader =
              prev == null ||
                !DateTimeFormatters.isSameDay(
                  Calendar.getInstance().apply { timeInMillis = prev.timestamp },
                  Calendar.getInstance().apply { timeInMillis = msg.timestamp },
                )

            val sameAsPrev =
              prev != null &&
                !showDateHeader &&
                prev.isIncoming == msg.isIncoming &&
                (msg.timestamp - prev.timestamp) < 120_000L
            val sameAsNext =
              next != null &&
                DateTimeFormatters.isSameDay(
                  Calendar.getInstance().apply { timeInMillis = msg.timestamp },
                  Calendar.getInstance().apply { timeInMillis = next.timestamp },
                ) &&
                next.isIncoming == msg.isIncoming &&
                (next.timestamp - msg.timestamp) < 120_000L

            if (showDateHeader) {
              Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Surface(
                  color = MaterialTheme.colorScheme.surfaceContainerHigh,
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Text(
                    text = DateTimeFormatters.formatDayHeader(msg.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }
            }

            MessageBubbleItem(
              message = msg,
              sameSenderAsPrev = sameAsPrev,
              sameSenderAsNext = sameAsNext,
              showTimestampDetails = msg.id in expandedMessageIds || index == messages.lastIndex,
              onToggleDetails = {
                expandedMessageIds =
                  if (msg.id in expandedMessageIds) expandedMessageIds - msg.id
                  else expandedMessageIds + msg.id
              },
              onLongPress = { selectedMessageForSheet = msg },
              onRetry = { onRetryMessage(msg.id) },
              onCopyOtp = { otp ->
                clipboard.setText(AnnotatedString(otp))
                Toast.makeText(context, "Copied code $otp", Toast.LENGTH_SHORT).show()
              },
            )
          }
        }
      }
    }
  }

  if (showQuickReplySheet) {
    QuickRepliesBottomSheet(
      quickReplies = uiState.quickReplies,
      onSelect = { reply ->
        onInsertQuickReply(reply.body)
        showQuickReplySheet = false
      },
      onDismiss = { showQuickReplySheet = false },
    )
  }

  if (showScheduleSheet) {
    ScheduleMessageSheet(
      title = "Schedule message",
      initialBody = uiState.composerText,
      allowEditingBody = true,
      confirmLabel = "Schedule",
      onConfirm = { body, triggerMillis ->
        onComposerChanged(body)
        onScheduleMessage(triggerMillis) {
          showScheduleSheet = false
          Toast.makeText(
              context,
              "Scheduled for ${DateTimeFormatters.formatDateTime(triggerMillis)}",
              Toast.LENGTH_SHORT,
            )
            .show()
        }
      },
      onDismiss = { showScheduleSheet = false },
    )
  }

  selectedMessageForSheet?.let { msg ->
    MessageActionsBottomSheet(
      message = msg,
      onCopy = {
        clipboard.setText(AnnotatedString(msg.body))
        Toast.makeText(context, "Copied message", Toast.LENGTH_SHORT).show()
        selectedMessageForSheet = null
      },
      onToggleStar = {
        onToggleStarred(msg.id, !msg.isStarred)
        selectedMessageForSheet = null
      },
      onDelete = {
        onDeleteMessage(msg.id)
        selectedMessageForSheet = null
      },
      onDismiss = { selectedMessageForSheet = null },
    )
  }

  if (confirmDeleteThread) {
    AlertDialog(
      onDismissRequest = { confirmDeleteThread = false },
      title = { Text("Delete conversation?") },
      text = { Text("This removes all local messages in this thread.") },
      confirmButton = {
        TextButton(
          onClick = {
            confirmDeleteThread = false
            onDeleteThread()
            if (showBackNavigation) onBack()
          }
        ) {
          Text("Delete", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmDeleteThread = false }) { Text("Cancel") }
      },
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleItem(
  message: MessageEntity,
  sameSenderAsPrev: Boolean,
  sameSenderAsNext: Boolean,
  showTimestampDetails: Boolean,
  onToggleDetails: () -> Unit,
  onLongPress: () -> Unit,
  onRetry: () -> Unit,
  onCopyOtp: (String) -> Unit,
) {
  val isIncoming = message.isIncoming
  val bubbleShape =
    if (isIncoming) {
      RoundedCornerShape(
        topStart = if (sameSenderAsPrev) 6.dp else 20.dp,
        topEnd = 20.dp,
        bottomEnd = 20.dp,
        bottomStart = if (sameSenderAsNext) 6.dp else 20.dp,
      )
    } else {
      RoundedCornerShape(
        topStart = 20.dp,
        topEnd = if (sameSenderAsPrev) 6.dp else 20.dp,
        bottomEnd = if (sameSenderAsNext) 6.dp else 20.dp,
        bottomStart = 20.dp,
      )
    }

  val containerColor =
    when {
      message.status == MessageStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
      isIncoming -> MaterialTheme.colorScheme.surfaceContainerHigh
      else -> MaterialTheme.colorScheme.primaryContainer
    }
  val contentColor =
    when {
      message.status == MessageStatus.FAILED -> MaterialTheme.colorScheme.onErrorContainer
      isIncoming -> MaterialTheme.colorScheme.onSurface
      else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

  Column(
    modifier = Modifier.fillMaxWidth().padding(top = if (sameSenderAsPrev) 0.dp else 4.dp),
    horizontalAlignment = if (isIncoming) Alignment.Start else Alignment.End,
  ) {
    Surface(
      color = containerColor,
      contentColor = contentColor,
      shape = bubbleShape,
      modifier =
        Modifier.widthIn(max = 310.dp)
          .clip(bubbleShape)
          .combinedClickable(onClick = onToggleDetails, onLongClick = onLongPress)
          .testTag("message_bubble_${message.id}"),
    ) {
      Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(text = message.body, style = MaterialTheme.typography.bodyLarge)
        if (message.extractedOtp != null) {
          Spacer(modifier = Modifier.height(6.dp))
          AssistChip(
            onClick = { onCopyOtp(message.extractedOtp) },
            leadingIcon = {
              Icon(
                Icons.Filled.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            label = { Text("Copy code ${message.extractedOtp}") },
          )
        }
      }
    }

    AnimatedVisibility(visible = showTimestampDetails || message.status == MessageStatus.FAILED || message.isStarred) {
      Row(
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        if (message.isStarred) {
          Icon(
            Icons.Filled.Star,
            contentDescription = "Starred",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(12.dp),
          )
        }
        Text(
          text = DateTimeFormatters.formatTimeOnly(message.timestamp),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!isIncoming) {
          when (message.status) {
            MessageStatus.SENDING -> {
              Text(
                text = "Sending…",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            MessageStatus.SENT -> {
              Icon(
                Icons.Filled.Done,
                contentDescription = "Sent",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
              )
            }
            MessageStatus.DELIVERED -> {
              Icon(
                Icons.Filled.DoneAll,
                contentDescription = "Delivered",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
              )
            }
            MessageStatus.FAILED -> {
              Surface(
                onClick = onRetry,
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(8.dp),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(12.dp),
                  )
                  Text(
                    text = "Failed · Tap to retry",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                  )
                }
              }
            }
            MessageStatus.RECEIVED -> {}
          }
        }
      }
    }
  }
}

@Composable
private fun ThreadComposerBar(
  text: String,
  segmentInfo: SmsSegmentInfo,
  onTextChange: (String) -> Unit,
  onOpenQuickReplies: () -> Unit,
  onOpenSchedule: () -> Unit,
  onSend: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    modifier = Modifier.fillMaxWidth().imePadding().navigationBarsPadding(),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
      AnimatedVisibility(visible = segmentInfo.messageCount > 1 || text.length > 110) {
        Text(
          text =
            "${segmentInfo.codeUnitsRemaining} left · ${segmentInfo.messageCount} SMS" +
              if (segmentInfo.isUnicode) " (Unicode)" else "",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(start = 52.dp, bottom = 4.dp),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        IconButton(
          onClick = onOpenQuickReplies,
          modifier = Modifier.size(48.dp).testTag("quick_replies_button"),
        ) {
          Icon(
            Icons.Filled.Bolt,
            contentDescription = stringResource(R.string.cd_quick_replies),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier.weight(1f),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier.weight(1f).padding(vertical = 6.dp),
              contentAlignment = Alignment.CenterStart,
            ) {
              if (text.isEmpty()) {
                Text(
                  text = "Text message",
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              BasicTextField(
                value = text,
                onValueChange = onTextChange,
                maxLines = 5,
                textStyle =
                  MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().testTag("thread_composer_input"),
              )
            }
            IconButton(
              onClick = onOpenSchedule,
              enabled = text.isNotBlank(),
              modifier = Modifier.size(48.dp).testTag("composer_schedule_button"),
            ) {
              Icon(
                Icons.Filled.Schedule,
                contentDescription = stringResource(R.string.cd_schedule_sms),
                tint =
                  if (text.isNotBlank()) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
              )
            }
          }
        }

        FilledIconButton(
          onClick = onSend,
          enabled = text.isNotBlank(),
          modifier = Modifier.size(48.dp).testTag("composer_send_button"),
          shape = CircleShape,
        ) {
          Icon(
            Icons.AutoMirrored.Filled.Send,
            contentDescription = stringResource(R.string.cd_send_sms),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickRepliesBottomSheet(
  quickReplies: List<QuickReplyEntity>,
  onSelect: (QuickReplyEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp).navigationBarsPadding()) {
      Text(
        text = "Quick replies",
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
      )
      quickReplies.forEach { reply ->
        ListItem(
          headlineContent = { Text(reply.title) },
          supportingContent = { Text(reply.body, maxLines = 2, overflow = TextOverflow.Ellipsis) },
          leadingContent = { Icon(Icons.Filled.Bolt, contentDescription = null) },
          modifier = Modifier.clickable { onSelect(reply) },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageActionsBottomSheet(
  message: MessageEntity,
  onCopy: () -> Unit,
  onToggleStar: () -> Unit,
  onDelete: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp).navigationBarsPadding()) {
      ListItem(
        headlineContent = { Text("Copy text") },
        leadingContent = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
        modifier = Modifier.clickable { onCopy() },
      )
      ListItem(
        headlineContent = { Text(if (message.isStarred) "Remove star" else "Star message") },
        leadingContent = {
          Icon(
            if (message.isStarred) Icons.Filled.Star else Icons.Outlined.StarBorder,
            contentDescription = null,
          )
        },
        modifier = Modifier.clickable { onToggleStar() },
      )
      ListItem(
        headlineContent = { Text("Delete message", color = MaterialTheme.colorScheme.error) },
        leadingContent = {
          Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        },
        modifier = Modifier.clickable { onDelete() },
      )
    }
  }
}
