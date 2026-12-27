package com.example.todoreminder.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.todoreminder.MainActivity
import com.example.todoreminder.R
import com.example.todoreminder.TodoReminderApp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    val reminderId = intent.getIntExtra(EXTRA_REMINDER_ID, -1)
    if (reminderId == -1) return

    when (action) {
      ACTION_PRE_ALERT -> handlePreAlert(context, reminderId, intent)
      ACTION_RING -> handleRing(context, reminderId, intent)
    }
  }

  private fun handlePreAlert(context: Context, reminderId: Int, intent: Intent) {
    val pendingResult = goAsync()
    val app = context.applicationContext as? TodoReminderApp
    val fallbackTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Reminder" }
    val fallbackTrigger = intent.getLongExtra(EXTRA_TRIGGER_MILLIS, System.currentTimeMillis())
    val fallbackMinutes = intent.getIntExtra(EXTRA_PRE_ALERT_MINUTES, 10)

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val reminder = app?.container?.reminderRepository?.getById(reminderId)
        if (reminder != null && !reminder.isEnabled) return@launch

        val title = reminder?.title ?: fallbackTitle
        val triggerMillis = reminder?.effectiveTriggerEpochMillis ?: fallbackTrigger
        val minutesBefore = reminder?.preAlertMinutes ?: fallbackMinutes
        val formattedTime =
          Instant.ofEpochMilli(triggerMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(TIME_FORMATTER)

        val openAppIntent =
          Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
          }
        val openAppPendingIntent =
          PendingIntent.getActivity(
            context,
            reminderId * 10 + 1,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )

        val doneEarlyIntent =
          Intent(context, AlarmActionReceiver::class.java).apply {
            action = AlarmActionReceiver.ACTION_DONE_EARLY
            putExtra(AlarmActionReceiver.EXTRA_REMINDER_ID, reminderId)
          }
        val doneEarlyPendingIntent =
          PendingIntent.getBroadcast(
            context,
            reminderId * 10 + 2,
            doneEarlyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )

        val notification =
          NotificationCompat.Builder(context, NotificationChannels.CHANNEL_UPCOMING)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle("In $minutesBefore min")
            .setContentText("$title · $formattedTime")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent)
            .addAction(0, "Done", doneEarlyPendingIntent)
            .build()

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager?.notify(NotificationChannels.preAlertNotificationId(reminderId), notification)
      } finally {
        pendingResult.finish()
      }
    }
  }

  private fun handleRing(context: Context, reminderId: Int, intent: Intent) {
    val notificationManager = context.getSystemService(NotificationManager::class.java)
    notificationManager?.cancel(NotificationChannels.preAlertNotificationId(reminderId))

    val powerManager = context.getSystemService(PowerManager::class.java)
    val wakeLock =
      powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TodoReminder:AlarmHandoff")
    wakeLock?.acquire(10_000L)

    try {
      val serviceIntent =
        Intent(context, AlarmRingingService::class.java).apply {
          action = AlarmRingingService.ACTION_START_ALARM
          putExtra(EXTRA_REMINDER_ID, reminderId)
          putExtra(EXTRA_TITLE, intent.getStringExtra(EXTRA_TITLE))
          putExtra(EXTRA_NOTE, intent.getStringExtra(EXTRA_NOTE))
          putExtra(EXTRA_CADENCE, intent.getStringExtra(EXTRA_CADENCE))
          putExtra(EXTRA_VIBRATE, intent.getBooleanExtra(EXTRA_VIBRATE, true))
          putExtra(
            EXTRA_TRIGGER_MILLIS,
            intent.getLongExtra(EXTRA_TRIGGER_MILLIS, System.currentTimeMillis()),
          )
        }
      ContextCompat.startForegroundService(context, serviceIntent)
    } finally {
      if (wakeLock?.isHeld == true) {
        wakeLock.release()
      }
    }
  }

  companion object {
    const val ACTION_PRE_ALERT = "com.example.todoreminder.ACTION_PRE_ALERT"
    const val ACTION_RING = "com.example.todoreminder.ACTION_RING"

    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_NOTE = "extra_note"
    const val EXTRA_CADENCE = "extra_cadence"
    const val EXTRA_VIBRATE = "extra_vibrate"
    const val EXTRA_TRIGGER_MILLIS = "extra_trigger_millis"
    const val EXTRA_PRE_ALERT_MINUTES = "extra_pre_alert_minutes"

    private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
  }
}
