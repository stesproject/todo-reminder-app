package com.example.todoreminder.alarm

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.todoreminder.TodoReminderApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AlarmActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    val reminderId = intent.getIntExtra(EXTRA_REMINDER_ID, -1)
    if (reminderId == -1) return

    val pendingResult = goAsync()
    val app = context.applicationContext as? TodoReminderApp
    val requestedSnoozeMinutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, -1)

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.cancel(NotificationChannels.preAlertNotificationId(reminderId))
        nm?.cancel(NotificationChannels.missedNotificationId(reminderId))

        if (action == ACTION_DISMISS || action == ACTION_SNOOZE) {
          val stopIntent =
            Intent(context, AlarmRingingService::class.java).apply {
              this.action = AlarmRingingService.ACTION_STOP_ALARM
              putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
            }
          context.startService(stopIntent)
        }

        val container = app?.container ?: return@launch
        val defaultSnooze = container.settingsRepository.settings.first().defaultSnoozeMinutes
        val snoozeMinutes = if (requestedSnoozeMinutes > 0) requestedSnoozeMinutes else defaultSnooze

        if (reminderId == NotificationChannels.TEST_ALARM_ID) {
          if (action == ACTION_SNOOZE) {
            container.alarmScheduler.scheduleTestAlarm(snoozeMinutes * 60)
          } else {
            container.alarmScheduler.cancelTestAlarm()
          }
          return@launch
        }

        when (action) {
          ACTION_DISMISS, ACTION_DONE_EARLY -> {
            container.reminderRepository.dismissReminder(reminderId)
          }
          ACTION_SNOOZE -> {
            container.reminderRepository.snoozeReminder(reminderId, snoozeMinutes)
          }
        }
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    const val ACTION_DISMISS = "com.example.todoreminder.ACTION_DISMISS"
    const val ACTION_SNOOZE = "com.example.todoreminder.ACTION_SNOOZE"
    const val ACTION_DONE_EARLY = "com.example.todoreminder.ACTION_DONE_EARLY"

    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
  }
}
