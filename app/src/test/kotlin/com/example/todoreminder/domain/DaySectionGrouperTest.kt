package com.example.todoreminder.domain

import com.example.todoreminder.model.Reminder
import com.example.todoreminder.model.RepeatMode
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DaySectionGrouperTest {
  private val utc: ZoneId = ZoneId.of("UTC")

  private fun epoch(day: Int, hour: Int, minute: Int = 0): Long =
    ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, utc).toInstant().toEpochMilli()

  private fun reminder(
    id: Int,
    title: String,
    triggerMillis: Long,
    enabled: Boolean = true,
    snoozedUntil: Long? = null,
    createdAt: Long = triggerMillis,
  ): Reminder =
    Reminder(
      id = id,
      title = title,
      repeatMode = RepeatMode.EVERY_X_HOURS,
      intervalHours = 4,
      nextScheduledEpochMillis = triggerMillis,
      snoozedUntilEpochMillis = snoozedUntil,
      isEnabled = enabled,
      createdAtEpochMillis = createdAt,
    )

  @Test
  fun groupsChronologicallyWithRelativeLabelsAndSeparatesPaused() {
    val now = epoch(27, 10, 0)
    val items =
      listOf(
        reminder(id = 1, title = "Later today", triggerMillis = epoch(27, 18, 0)),
        reminder(id = 2, title = "Morning today", triggerMillis = epoch(27, 12, 0)),
        reminder(id = 3, title = "Tomorrow morning", triggerMillis = epoch(28, 9, 0)),
        reminder(id = 4, title = "Two days out", triggerMillis = epoch(29, 15, 0)),
        reminder(id = 5, title = "Overdue item", triggerMillis = epoch(26, 20, 0)),
        reminder(id = 6, title = "Paused item", triggerMillis = epoch(27, 11, 0), enabled = false),
      )

    val grouped = DaySectionGrouper.groupReminders(items, now, utc, Locale.US)

    assertEquals(
      listOf("Overdue", "Today", "Tomorrow", "In 2 days"),
      grouped.sections.map { it.relativeTitle },
    )
    assertTrue(grouped.sections[0].isOverdue)
    assertEquals(listOf("Morning today", "Later today"), grouped.sections[1].reminders.map { it.title })
    assertEquals(listOf("Paused item"), grouped.pausedReminders.map { it.title })
  }

  @Test
  fun snoozedReminderAcrossMidnightMovesToTomorrow() {
    val now = epoch(27, 23, 50)
    val items =
      listOf(
        reminder(
          id = 1,
          title = "Night pills",
          triggerMillis = epoch(27, 23, 55),
          snoozedUntil = epoch(28, 0, 10),
        ),
      )

    val grouped = DaySectionGrouper.groupReminders(items, now, utc, Locale.US)
    assertEquals(1, grouped.sections.size)
    assertEquals("Tomorrow", grouped.sections.first().relativeTitle)
  }
}
