package com.example.todoreminder.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.todoreminder.MainActivity
import com.example.todoreminder.domain.ReminderScheduleCalculator
import com.example.todoreminder.model.Reminder

class AlarmScheduler(private val context: Context) {
  private val alarmManager: AlarmManager? = context.getSystemService(AlarmManager::class.java)

  fun schedule(reminder: Reminder) {
    cancel(reminder.id)
    if (!reminder.isEnabled) return
    val manager = alarmManager ?: return

    val triggerMillis = reminder.effectiveTriggerEpochMillis
    val ringPendingIntent =
      buildAlarmPendingIntent(
        requestCode = ringRequestCode(reminder.id),
        action = AlarmReceiver.ACTION_RING,
        reminderId = reminder.id,
        title = reminder.title,
        note = reminder.note,
        cadenceLabel = reminder.cadenceLabel(),
        vibrate = reminder.vibrate,
        triggerMillis = triggerMillis,
        preAlertMinutes = reminder.preAlertMinutes,
      )

    scheduleExactAlarmClock(manager, triggerMillis, ringPendingIntent)

    val preAlertMillis =
      ReminderScheduleCalculator.computePreAlertEpochMillis(
        reminder = reminder,
        nowMillis = System.currentTimeMillis(),
      )
    if (preAlertMillis != null) {
      val preAlertPendingIntent =
        buildAlarmPendingIntent(
          requestCode = preAlertRequestCode(reminder.id),
          action = AlarmReceiver.ACTION_PRE_ALERT,
          reminderId = reminder.id,
          title = reminder.title,
          note = reminder.note,
          cadenceLabel = reminder.cadenceLabel(),
          vibrate = reminder.vibrate,
          triggerMillis = triggerMillis,
          preAlertMinutes = reminder.preAlertMinutes,
        )
      scheduleExactWakeup(manager, preAlertMillis, preAlertPendingIntent)
    }
  }

  fun scheduleTestAlarm(delaySeconds: Int = 5) {
    val manager = alarmManager ?: return
    val triggerMillis = System.currentTimeMillis() + delaySeconds.coerceAtLeast(1) * 1_000L
    val pendingIntent =
      buildAlarmPendingIntent(
        requestCode = TEST_ALARM_REQUEST_CODE,
        action = AlarmReceiver.ACTION_RING,
        reminderId = NotificationChannels.TEST_ALARM_ID,
        title = "Test alarm",
        note = "",
        cadenceLabel = "Test",
        vibrate = true,
        triggerMillis = triggerMillis,
        preAlertMinutes = 0,
      )
    scheduleExactAlarmClock(manager, triggerMillis, pendingIntent)
  }

  fun cancel(reminderId: Int) {
    val manager = alarmManager ?: return
    cancelPendingIntent(manager, ringRequestCode(reminderId), AlarmReceiver.ACTION_RING)
    cancelPendingIntent(manager, preAlertRequestCode(reminderId), AlarmReceiver.ACTION_PRE_ALERT)
  }

  fun cancelTestAlarm() {
    val manager = alarmManager ?: return
    cancelPendingIntent(manager, TEST_ALARM_REQUEST_CODE, AlarmReceiver.ACTION_RING)
  }

  fun rescheduleAll(reminders: List<Reminder>) {
    reminders.forEach { reminder ->
      if (reminder.isEnabled) {
        schedule(reminder)
      } else {
        cancel(reminder.id)
      }
    }
  }

  private fun scheduleExactAlarmClock(
    manager: AlarmManager,
    triggerMillis: Long,
    pendingIntent: PendingIntent,
  ) {
    val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
    if (canExact) {
      val showIntent =
        Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
      val showPendingIntent =
        PendingIntent.getActivity(
          context,
          SHOW_APP_REQUEST_CODE,
          showIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
      manager.setAlarmClock(
        AlarmManager.AlarmClockInfo(triggerMillis, showPendingIntent),
        pendingIntent,
      )
    } else {
      manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
    }
  }

  private fun scheduleExactWakeup(
    manager: AlarmManager,
    triggerMillis: Long,
    pendingIntent: PendingIntent,
  ) {
    val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
    if (canExact) {
      manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
    } else {
      manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
    }
  }

  private fun buildAlarmPendingIntent(
    requestCode: Int,
    action: String,
    reminderId: Int,
    title: String,
    note: String,
    cadenceLabel: String,
    vibrate: Boolean,
    triggerMillis: Long,
    preAlertMinutes: Int,
  ): PendingIntent {
    val intent =
      Intent(context, AlarmReceiver::class.java).apply {
        this.action = action
        putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
        putExtra(AlarmReceiver.EXTRA_TITLE, title)
        putExtra(AlarmReceiver.EXTRA_NOTE, note)
        putExtra(AlarmReceiver.EXTRA_CADENCE, cadenceLabel)
        putExtra(AlarmReceiver.EXTRA_VIBRATE, vibrate)
        putExtra(AlarmReceiver.EXTRA_TRIGGER_MILLIS, triggerMillis)
        putExtra(AlarmReceiver.EXTRA_PRE_ALERT_MINUTES, preAlertMinutes)
      }
    return PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun cancelPendingIntent(
    manager: AlarmManager,
    requestCode: Int,
    action: String,
  ) {
    val intent = Intent(context, AlarmReceiver::class.java).apply { this.action = action }
    val pendingIntent =
      PendingIntent.getBroadcast(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
      )
    if (pendingIntent != null) {
      manager.cancel(pendingIntent)
      pendingIntent.cancel()
    }
  }

  companion object {
    private const val SHOW_APP_REQUEST_CODE = 800_000
    private const val TEST_ALARM_REQUEST_CODE = 999_001

    private fun ringRequestCode(reminderId: Int): Int =
      if (reminderId == NotificationChannels.TEST_ALARM_ID) TEST_ALARM_REQUEST_CODE else reminderId * 2

    private fun preAlertRequestCode(reminderId: Int): Int = reminderId * 2 + 1
  }
}
