package com.example.todoreminder.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager

object NotificationChannels {
  const val CHANNEL_UPCOMING = "upcoming_reminders"
  const val CHANNEL_ALARM = "reminder_alarms"

  const val ACTIVE_ALARM_NOTIFICATION_ID = 10_001
  const val TEST_ALARM_ID = -999

  fun preAlertNotificationId(reminderId: Int): Int =
    if (reminderId == TEST_ALARM_ID) 29_999 else 20_000 + reminderId

  fun missedNotificationId(reminderId: Int): Int =
    if (reminderId == TEST_ALARM_ID) 39_999 else 30_000 + reminderId

  fun createAll(context: Context) {
    val notificationManager = context.getSystemService(NotificationManager::class.java) ?: return

    val upcomingSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    val upcomingAudioAttrs =
      AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    val upcomingChannel =
      NotificationChannel(
        CHANNEL_UPCOMING,
        "Upcoming",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Pre-alert notifications"
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        setSound(upcomingSound, upcomingAudioAttrs)
        enableVibration(true)
      }

    // Alarm channel audio & vibration are controlled explicitly by AlarmRingingService
    // so playback uses USAGE_ALARM and loops reliably without double-playing.
    val alarmChannel =
      NotificationChannel(
        CHANNEL_ALARM,
        "Alarms",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Ringing alarms"
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        setSound(null, null)
        enableVibration(false)
        setBypassDnd(true)
      }

    notificationManager.createNotificationChannel(upcomingChannel)
    notificationManager.createNotificationChannel(alarmChannel)
  }
}
