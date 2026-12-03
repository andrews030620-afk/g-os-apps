package com.example.platform

import android.app.Activity
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.provider.Telephony
import com.example.RelayApplication
import com.example.data.local.entity.MessageStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsDeliverReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
    val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
    if (messages.isEmpty()) return

    val pendingResult = goAsync()
    val app = context.applicationContext as RelayApplication
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val grouped = messages.groupBy { it.displayOriginatingAddress ?: "Unknown" }
        grouped.forEach { (address, parts) ->
          val fullBody = parts.joinToString(separator = "") { it.displayMessageBody.orEmpty() }
          val timestamp = parts.firstOrNull()?.timestampMillis ?: System.currentTimeMillis()
          app.container.smsRepository.handleIncomingSms(
            address = address,
            body = fullBody,
            timestamp = timestamp,
            writeToProvider = true,
          )
        }
      } finally {
        pendingResult.finish()
      }
    }
  }
}

class SmsObservedReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
    val app = context.applicationContext as RelayApplication
    // When Relay is default SMS app, SMS_DELIVER handles insertion to avoid double handling
    if (app.container.platformBridge.isDefaultSmsApp()) return
    val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
    if (messages.isEmpty()) return

    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val grouped = messages.groupBy { it.displayOriginatingAddress ?: "Unknown" }
        grouped.forEach { (address, parts) ->
          val fullBody = parts.joinToString(separator = "") { it.displayMessageBody.orEmpty() }
          val timestamp = parts.firstOrNull()?.timestampMillis ?: System.currentTimeMillis()
          app.container.smsRepository.handleIncomingSms(
            address = address,
            body = fullBody,
            timestamp = timestamp,
            writeToProvider = false,
          )
        }
      } finally {
        pendingResult.finish()
      }
    }
  }
}

class MmsWapPushReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    // Required by Android Default SMS specification for MMS WAP_PUSH_DELIVER
  }
}

class HeadlessSmsSendService : Service() {
  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == android.telephony.TelephonyManager.ACTION_RESPOND_VIA_MESSAGE) {
      val recipient = intent.data?.schemeSpecificPart?.substringBefore('?')
      val body = intent.getStringExtra(Intent.EXTRA_TEXT)
      if (!recipient.isNullOrBlank() && !body.isNullOrBlank()) {
        val app = applicationContext as RelayApplication
        CoroutineScope(Dispatchers.IO).launch {
          val threadId = app.container.smsRepository.getOrCreateThreadForRecipient(recipient)
          app.container.smsRepository.sendMessageNow(threadId, recipient, recipient, body)
          stopSelf(startId)
        }
      } else {
        stopSelf(startId)
      }
    } else {
      stopSelf(startId)
    }
    return START_NOT_STICKY
  }
}

class SmsStatusReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val msgId = intent.getLongExtra(SmsPlatformBridge.EXTRA_MESSAGE_ID, -1L)
    val schedId = intent.getLongExtra(SmsPlatformBridge.EXTRA_SCHEDULED_ID, -1L).takeIf { it > 0 }
    if (msgId <= 0) return

    val newStatus =
      when (intent.action) {
        SmsPlatformBridge.ACTION_SMS_SENT ->
          if (resultCode == Activity.RESULT_OK) MessageStatus.SENT else MessageStatus.FAILED
        SmsPlatformBridge.ACTION_SMS_DELIVERED ->
          if (resultCode == Activity.RESULT_OK) MessageStatus.DELIVERED else MessageStatus.SENT
        else -> return
      }

    val pendingResult = goAsync()
    val app = context.applicationContext as RelayApplication
    CoroutineScope(Dispatchers.IO).launch {
      try {
        app.container.smsRepository.handleSmsDeliveryBroadcast(msgId, newStatus, schedId)
      } finally {
        pendingResult.finish()
      }
    }
  }
}

class ScheduledSmsReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val scheduledId = intent.getLongExtra(ScheduledSmsManager.EXTRA_SCHEDULED_MESSAGE_ID, -1L)
    if (scheduledId <= 0L) return

    val pendingResult = goAsync()
    val app = context.applicationContext as RelayApplication
    CoroutineScope(Dispatchers.IO).launch {
      try {
        app.container.smsRepository.executeScheduledMessage(scheduledId)
      } finally {
        pendingResult.finish()
      }
    }
  }
}

class BootCompletedReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    if (
      action == Intent.ACTION_BOOT_COMPLETED ||
        action == Intent.ACTION_TIME_CHANGED ||
        action == Intent.ACTION_TIMEZONE_CHANGED
    ) {
      val pendingResult = goAsync()
      val app = context.applicationContext as RelayApplication
      CoroutineScope(Dispatchers.IO).launch {
        try {
          app.container.smsRepository.rescheduleAllPendingAlarms()
        } finally {
          pendingResult.finish()
        }
      }
    }
  }
}
