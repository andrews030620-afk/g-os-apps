package com.example.platform

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

class ScheduledSmsManager(private val context: Context) {

  companion object {
    const val EXTRA_SCHEDULED_MESSAGE_ID = "extra_scheduled_message_id"
  }

  private val alarmManager: AlarmManager?
    get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

  fun scheduleDispatch(scheduledMessageId: Long, triggerAtMillis: Long) {
    val safeTrigger = maxOf(triggerAtMillis, System.currentTimeMillis() + 1_000L)
    val pendingIntent = buildPendingIntent(scheduledMessageId)
    val manager = alarmManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
    } else {
      manager.set(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
    }
  }

  fun cancelDispatch(scheduledMessageId: Long) {
    val pendingIntent = buildPendingIntent(scheduledMessageId)
    alarmManager?.cancel(pendingIntent)
    pendingIntent.cancel()
  }

  private fun buildPendingIntent(scheduledMessageId: Long): PendingIntent {
    val intent =
      Intent(context, ScheduledSmsReceiver::class.java).apply {
        putExtra(EXTRA_SCHEDULED_MESSAGE_ID, scheduledMessageId)
      }
    return PendingIntent.getBroadcast(
      context,
      scheduledMessageId.toInt(),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }
}
