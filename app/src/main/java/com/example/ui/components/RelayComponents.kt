package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object DateTimeFormatters {
  private val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
  private val shortDateFormat = SimpleDateFormat("MMM d", Locale.getDefault())
  private val fullDateFormat = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
  private val dateTimeFormat = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
  private val dayOfWeekFormat = SimpleDateFormat("EEE", Locale.getDefault())

  fun formatRelativeTimestamp(millis: Long): String {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = millis }
    return when {
      isSameDay(now, target) -> timeFormat.format(Date(millis))
      isYesterday(now, target) -> "Yesterday"
      now.timeInMillis - millis < 6 * 86_400_000L -> dayOfWeekFormat.format(Date(millis))
      else -> shortDateFormat.format(Date(millis))
    }
  }

  fun formatDayHeader(millis: Long): String {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = millis }
    return when {
      isSameDay(now, target) -> "Today"
      isYesterday(now, target) -> "Yesterday"
      else -> fullDateFormat.format(Date(millis))
    }
  }

  fun formatTimeOnly(millis: Long): String = timeFormat.format(Date(millis))

  fun formatDateTime(millis: Long): String = dateTimeFormat.format(Date(millis))

  fun formatShortDate(millis: Long): String = shortDateFormat.format(Date(millis))

  fun formatCountdown(targetMillis: Long): String {
    val diff = targetMillis - System.currentTimeMillis()
    if (diff <= 0L) return "Due now"
    val minutes = diff / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
      days >= 1 -> "In ${days}d ${hours % 24}h"
      hours >= 1 -> "In ${hours}h ${minutes % 60}m"
      minutes >= 1 -> "In ${minutes}m"
      else -> "In <1m"
    }
  }

  fun isSameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
      a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

  private fun isYesterday(now: Calendar, target: Calendar): Boolean {
    val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    return isSameDay(yesterday, target)
  }
}

@Composable
fun ContactAvatar(
  displayName: String,
  address: String,
  modifier: Modifier = Modifier,
  size: Dp = 46.dp,
  isPinned: Boolean = false,
) {
  val seed = abs((displayName.ifBlank { address }).hashCode())
  val palette =
    listOf(
      MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer,
      MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer,
      MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer,
    )
  val (bgColor, fgColor) = palette[seed % palette.size]
  val initials =
    remember(displayName, address) {
      val clean = displayName.trim()
      val words = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
      when {
        words.size >= 2 && words[0].first().isLetter() && words[1].first().isLetter() ->
          "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
        clean.isNotEmpty() && clean.first().isLetter() -> clean.first().uppercaseChar().toString()
        else -> "#"
      }
    }

  Box(modifier = modifier.size(size)) {
    Box(
      modifier = Modifier.size(size).clip(CircleShape).background(bgColor),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = initials,
        style = MaterialTheme.typography.titleMedium,
        color = fgColor,
        fontWeight = FontWeight.SemiBold,
      )
    }
    if (isPinned) {
      Surface(
        modifier = Modifier.size(18.dp).align(Alignment.BottomEnd),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        tonalElevation = 2.dp,
      ) {
        Icon(
          imageVector = Icons.Filled.PushPin,
          contentDescription = "Pinned",
          tint = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.padding(3.dp),
        )
      }
    }
  }
}

@Composable
fun EmptyStateView(
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  showIllustration: Boolean = true,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    if (showIllustration) {
      Image(
        painter = painterResource(id = R.drawable.img_empty_inbox),
        contentDescription = title,
        modifier =
          Modifier.fillMaxWidth(0.72f)
            .height(160.dp)
            .clip(RoundedCornerShape(24.dp)),
        contentScale = ContentScale.Crop,
      )
      Spacer(modifier = Modifier.height(20.dp))
    }
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    if (actionLabel != null && onAction != null) {
      Spacer(modifier = Modifier.height(16.dp))
      FilledTonalButton(onClick = onAction) { Text(actionLabel) }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeFilterModal(
  initialStartMillis: Long?,
  initialEndMillis: Long?,
  onConfirm: (Long?, Long?) -> Unit,
  onDismiss: () -> Unit,
) {
  val state =
    rememberDateRangePickerState(
      initialSelectedStartDateMillis = initialStartMillis,
      initialSelectedEndDateMillis = initialEndMillis,
    )
  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(
        onClick = {
          onConfirm(state.selectedStartDateMillis, state.selectedEndDateMillis)
        },
        modifier = Modifier.testTag("date_range_confirm_button"),
      ) {
        Text("Apply")
      }
    },
    dismissButton = {
      Row {
        if (initialStartMillis != null || initialEndMillis != null) {
          TextButton(onClick = { onConfirm(null, null) }) { Text("Reset") }
        }
        TextButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
  ) {
    DateRangePicker(
      state = state,
      title = {
        Text(
          text = "Filter SMS by date range",
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.padding(start = 24.dp, top = 16.dp),
        )
      },
      modifier = Modifier.height(440.dp),
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleMessageSheet(
  title: String,
  initialBody: String,
  initialScheduledMillis: Long? = null,
  allowEditingBody: Boolean = false,
  confirmLabel: String = "Schedule SMS",
  onConfirm: (body: String, scheduledAtMillis: Long) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var bodyText by remember(initialBody) { mutableStateOf(initialBody) }

  val defaultCal =
    remember(initialScheduledMillis) {
      Calendar.getInstance().apply {
        timeInMillis = initialScheduledMillis ?: (System.currentTimeMillis() + 30 * 60_000L)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    }

  var selectedDateMillis by remember { mutableLongStateOf(defaultCal.timeInMillis) }
  var selectedHour by remember { mutableIntStateOf(defaultCal.get(Calendar.HOUR_OF_DAY)) }
  var selectedMinute by remember { mutableIntStateOf(defaultCal.get(Calendar.MINUTE)) }
  var showDatePicker by remember { mutableStateOf(false) }
  var showTimePicker by remember { mutableStateOf(false) }
  var validationError by remember { mutableStateOf<String?>(null) }

  val combinedMillis =
    remember(selectedDateMillis, selectedHour, selectedMinute) {
      val dateCal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
      Calendar.getInstance()
        .apply {
          set(Calendar.YEAR, dateCal.get(Calendar.YEAR))
          set(Calendar.MONTH, dateCal.get(Calendar.MONTH))
          set(Calendar.DAY_OF_MONTH, dateCal.get(Calendar.DAY_OF_MONTH))
          set(Calendar.HOUR_OF_DAY, selectedHour)
          set(Calendar.MINUTE, selectedMinute)
          set(Calendar.SECOND, 0)
          set(Calendar.MILLISECOND, 0)
        }
        .timeInMillis
    }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 24.dp)
          .padding(bottom = 24.dp)
          .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Schedule,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(text = title, style = MaterialTheme.typography.titleLarge)
      }

      if (allowEditingBody) {
        OutlinedTextField(
          value = bodyText,
          onValueChange = {
            bodyText = it
            validationError = null
          },
          label = { Text("Message text") },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier.fillMaxWidth().testTag("schedule_edit_body_input"),
        )
      } else {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = bodyText,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(14.dp),
          )
        }
      }

      Text(
        text = "Quick presets",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AssistChip(
          onClick = {
            val cal =
              Calendar.getInstance().apply {
                add(Calendar.MINUTE, 30)
                set(Calendar.SECOND, 0)
              }
            selectedDateMillis = cal.timeInMillis
            selectedHour = cal.get(Calendar.HOUR_OF_DAY)
            selectedMinute = cal.get(Calendar.MINUTE)
            validationError = null
          },
          label = { Text("In 30 min") },
        )
        AssistChip(
          onClick = {
            val cal =
              Calendar.getInstance().apply {
                add(Calendar.HOUR_OF_DAY, 2)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
              }
            selectedDateMillis = cal.timeInMillis
            selectedHour = cal.get(Calendar.HOUR_OF_DAY)
            selectedMinute = cal.get(Calendar.MINUTE)
            validationError = null
          },
          label = { Text("In 2 hours") },
        )
        AssistChip(
          onClick = {
            val cal =
              Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
              }
            selectedDateMillis = cal.timeInMillis
            selectedHour = 9
            selectedMinute = 0
            validationError = null
          },
          label = { Text("Tomorrow 9:00 AM") },
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        FilledTonalButton(
          onClick = { showDatePicker = true },
          modifier = Modifier.weight(1f).testTag("pick_schedule_date_button"),
        ) {
          Text(DateTimeFormatters.formatDayHeader(selectedDateMillis))
        }
        FilledTonalButton(
          onClick = { showTimePicker = true },
          modifier = Modifier.weight(1f).testTag("pick_schedule_time_button"),
        ) {
          Text(DateTimeFormatters.formatTimeOnly(combinedMillis))
        }
      }

      if (validationError != null) {
        Text(
          text = validationError!!,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(onClick = onDismiss) { Text("Cancel") }
        Spacer(modifier = Modifier.width(8.dp))
        Button(
          onClick = {
            when {
              bodyText.isBlank() -> validationError = "Message text cannot be empty."
              combinedMillis <= System.currentTimeMillis() + 5_000L ->
                validationError = "Choose a future date and time."
              else -> onConfirm(bodyText.trim(), combinedMillis)
            }
          },
          modifier = Modifier.testTag("confirm_schedule_button"),
        ) {
          Text(confirmLabel)
        }
      }
    }
  }

  if (showDatePicker) {
    val todayStart =
      Calendar.getInstance()
        .apply {
          set(Calendar.HOUR_OF_DAY, 0)
          set(Calendar.MINUTE, 0)
          set(Calendar.SECOND, 0)
          set(Calendar.MILLISECOND, 0)
        }
        .timeInMillis
    val datePickerState =
      rememberDatePickerState(
        initialSelectedDateMillis = selectedDateMillis,
        selectableDates =
          object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= todayStart
          },
      )
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let {
              selectedDateMillis = it
              validationError = null
            }
            showDatePicker = false
          }
        ) {
          Text("OK")
        }
      },
      dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
    ) {
      DatePicker(state = datePickerState)
    }
  }

  if (showTimePicker) {
    val timePickerState =
      rememberTimePickerState(
        initialHour = selectedHour,
        initialMinute = selectedMinute,
        is24Hour = false,
      )
    DatePickerDialog(
      onDismissRequest = { showTimePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            selectedHour = timePickerState.hour
            selectedMinute = timePickerState.minute
            validationError = null
            showTimePicker = false
          }
        ) {
          Text("OK")
        }
      },
      dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Cancel") } },
    ) {
      Box(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        TimePicker(state = timePickerState)
      }
    }
  }
}
