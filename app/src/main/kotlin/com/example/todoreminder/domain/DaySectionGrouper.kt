package com.example.todoreminder.domain

import com.example.todoreminder.model.Reminder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class DaySection(
  val date: LocalDate,
  val relativeTitle: String,
  val dateSubtitle: String,
  val isOverdue: Boolean,
  val reminders: List<Reminder>,
)

data class GroupedReminders(
  val sections: List<DaySection>,
  val pausedReminders: List<Reminder>,
)

object DaySectionGrouper {
  fun groupReminders(
    reminders: List<Reminder>,
    nowMillis: Long,
    zoneId: ZoneId,
    locale: Locale = Locale.getDefault(),
  ): GroupedReminders {
    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val (enabled, disabled) = reminders.partition { it.isEnabled }

    val sameYearFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", locale)
    val otherYearFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", locale)

    val sections =
      enabled
        .groupBy { reminder ->
          Instant.ofEpochMilli(reminder.effectiveTriggerEpochMillis).atZone(zoneId).toLocalDate()
        }
        .toSortedMap()
        .map { (date, items) ->
          val daysBetween = ChronoUnit.DAYS.between(today, date)
          val relativeTitle =
            when {
              daysBetween < 0L -> "Overdue"
              daysBetween == 0L -> "Today"
              daysBetween == 1L -> "Tomorrow"
              else -> "In $daysBetween days"
            }
          val dateSubtitle =
            if (date.year == today.year) {
              date.format(sameYearFormatter)
            } else {
              date.format(otherYearFormatter)
            }
          DaySection(
            date = date,
            relativeTitle = relativeTitle,
            dateSubtitle = dateSubtitle,
            isOverdue = daysBetween < 0L,
            reminders =
              items.sortedWith(compareBy<Reminder> { it.effectiveTriggerEpochMillis }.thenBy { it.id }),
          )
        }

    val paused = disabled.sortedByDescending { it.createdAtEpochMillis }
    return GroupedReminders(sections = sections, pausedReminders = paused)
  }

  fun formatRelativeDay(epochMillis: Long, nowMillis: Long, zoneId: ZoneId): String {
    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val date = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
    val daysBetween = ChronoUnit.DAYS.between(today, date)
    return when {
      daysBetween < 0L -> "Overdue"
      daysBetween == 0L -> "Today"
      daysBetween == 1L -> "Tomorrow"
      else -> "In $daysBetween days"
    }
  }
}
