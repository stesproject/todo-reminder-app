package com.example.todoreminder

import android.app.Application
import com.example.todoreminder.alarm.AlarmScheduler
import com.example.todoreminder.alarm.NotificationChannels
import com.example.todoreminder.data.DefaultReminderRepository
import com.example.todoreminder.data.DefaultSettingsRepository
import com.example.todoreminder.data.ReminderRepository
import com.example.todoreminder.data.SettingsRepository

class AppContainer(application: Application) {
  val alarmScheduler: AlarmScheduler = AlarmScheduler(application)
  val reminderRepository: ReminderRepository = DefaultReminderRepository(application, alarmScheduler)
  val settingsRepository: SettingsRepository = DefaultSettingsRepository(application)
}

class TodoReminderApp : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    NotificationChannels.createAll(this)
    container = AppContainer(this)
  }
}
