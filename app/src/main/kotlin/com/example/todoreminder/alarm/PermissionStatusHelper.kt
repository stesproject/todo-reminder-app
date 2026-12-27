package com.example.todoreminder.alarm

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class PhonePermissionStatus(
  val notificationsGranted: Boolean,
  val exactAlarmsGranted: Boolean,
  val fullScreenIntentGranted: Boolean,
  val batteryUnrestricted: Boolean,
) {
  val allCriticalGranted: Boolean
    get() = notificationsGranted && exactAlarmsGranted && fullScreenIntentGranted
}

object PermissionStatusHelper {
  fun check(context: Context): PhonePermissionStatus {
    val notificationManager = context.getSystemService(NotificationManager::class.java)
    val alarmManager = context.getSystemService(AlarmManager::class.java)
    val powerManager = context.getSystemService(PowerManager::class.java)

    val notificationsGranted =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED &&
          NotificationManagerCompat.from(context).areNotificationsEnabled()
      } else {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
      }

    val exactAlarmsGranted =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        alarmManager?.canScheduleExactAlarms() ?: true
      } else {
        true
      }

    val fullScreenIntentGranted =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        notificationManager?.canUseFullScreenIntent() ?: true
      } else {
        true
      }

    val batteryUnrestricted =
      powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false

    return PhonePermissionStatus(
      notificationsGranted = notificationsGranted,
      exactAlarmsGranted = exactAlarmsGranted,
      fullScreenIntentGranted = fullScreenIntentGranted,
      batteryUnrestricted = batteryUnrestricted,
    )
  }

  fun notificationSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
      putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }

  fun fullScreenIntentSettingsIntent(context: Context): Intent =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
        data = Uri.parse("package:${context.packageName}")
      }
    } else {
      notificationSettingsIntent(context)
    }

  fun exactAlarmSettingsIntent(context: Context): Intent =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
        data = Uri.parse("package:${context.packageName}")
      }
    } else {
      appDetailsIntent(context)
    }

  @SuppressLint("BatteryLife")
  fun batteryOptimizationIntent(context: Context): Intent =
    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

  fun appDetailsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
      data = Uri.parse("package:${context.packageName}")
    }
}
