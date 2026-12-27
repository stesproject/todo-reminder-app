package com.example.todoreminder.model

import kotlinx.serialization.Serializable

@Serializable
enum class RepeatMode {
  EVERY_X_HOURS,
  EVERY_X_DAYS,
  ONE_TIME,
}

@Serializable
data class Reminder(
  val id: Int,
  val title: String,
  val note: String = "",
  val repeatMode: RepeatMode = RepeatMode.EVERY_X_HOURS,
  val intervalHours: Int = 2,
  val intervalDays: Int = 1,
  val nextScheduledEpochMillis: Long,
  val snoozedUntilEpochMillis: Long? = null,
  val preAlertMinutes: Int = 10,
  val isEnabled: Boolean = true,
  val vibrate: Boolean = true,
  val activeWindowStartHour: Int? = null,
  val activeWindowEndHour: Int? = null,
  val createdAtEpochMillis: Long,
) {
  val effectiveTriggerEpochMillis: Long
    get() = snoozedUntilEpochMillis ?: nextScheduledEpochMillis

  val isSnoozed: Boolean
    get() = snoozedUntilEpochMillis != null

  val hasActiveWindow: Boolean
    get() =
      repeatMode == RepeatMode.EVERY_X_HOURS &&
        activeWindowStartHour != null &&
        activeWindowEndHour != null &&
        activeWindowStartHour != activeWindowEndHour

  fun cadenceLabel(): String =
    when (repeatMode) {
      RepeatMode.ONE_TIME -> "Once"
      RepeatMode.EVERY_X_HOURS ->
        if (intervalHours == 1) "Hourly" else "Every ${intervalHours}h"
      RepeatMode.EVERY_X_DAYS ->
        if (intervalDays == 1) "Daily" else "Every ${intervalDays}d"
    }

  fun activeWindowLabel(): String? {
    if (!hasActiveWindow) return null
    val start = activeWindowStartHour ?: return null
    val end = activeWindowEndHour ?: return null
    return "%02d:00–%02d:00".format(start, end)
  }
}

@Serializable
data class ReminderDraft(
  val title: String,
  val note: String = "",
  val repeatMode: RepeatMode = RepeatMode.EVERY_X_HOURS,
  val intervalHours: Int = 2,
  val intervalDays: Int = 1,
  val firstTriggerEpochMillis: Long,
  val preAlertMinutes: Int = 10,
  val vibrate: Boolean = true,
  val activeWindowStartHour: Int? = null,
  val activeWindowEndHour: Int? = null,
)

@Serializable
data class ReminderStore(
  val nextId: Int = 1,
  val reminders: List<Reminder> = emptyList(),
)
