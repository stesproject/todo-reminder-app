package com.example.todoreminder.domain

import com.example.todoreminder.model.Reminder
import com.example.todoreminder.model.RepeatMode
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderScheduleCalculatorTest {
  private val utc: ZoneId = ZoneId.of("UTC")

  private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
    ZonedDateTime.of(year, month, day, hour, minute, 0, 0, utc).toInstant().toEpochMilli()

  private fun hourlyReminder(
    nextMillis: Long,
    intervalHours: Int = 3,
    preAlertMinutes: Int = 10,
    snoozedUntil: Long? = null,
    windowStart: Int? = null,
    windowEnd: Int? = null,
    enabled: Boolean = true,
  ): Reminder =
    Reminder(
      id = 1,
      title = "Hydrate",
      repeatMode = RepeatMode.EVERY_X_HOURS,
      intervalHours = intervalHours,
      nextScheduledEpochMillis = nextMillis,
      snoozedUntilEpochMillis = snoozedUntil,
      preAlertMinutes = preAlertMinutes,
      isEnabled = enabled,
      activeWindowStartHour = windowStart,
      activeWindowEndHour = windowEnd,
      createdAtEpochMillis = nextMillis,
    )

  @Test
  fun dismissOnTime_advancesByExactInterval() {
    val start = epoch(2026, 12, 27, 9, 0)
    val reminder = hourlyReminder(nextMillis = start, intervalHours = 3)

    val next = ReminderScheduleCalculator.computeNextOccurrenceAfterDismiss(reminder, start, utc)
    assertEquals(epoch(2026, 12, 27, 12, 0), next)
  }

  @Test
  fun dismissLate_skipsMissedSlotsWithoutDrift() {
    val start = epoch(2026, 12, 27, 9, 0)
    val nowLate = epoch(2026, 12, 27, 16, 20) // missed 9:00, 12:00, 15:00
    val reminder = hourlyReminder(nextMillis = start, intervalHours = 3)

    val next = ReminderScheduleCalculator.computeNextOccurrenceAfterDismiss(reminder, nowLate, utc)
    assertEquals(epoch(2026, 12, 27, 18, 0), next)
  }

  @Test
  fun dismissEarlyFromPreAlert_advancesOneInterval() {
    val scheduled = epoch(2026, 12, 27, 12, 0)
    val earlyNow = epoch(2026, 12, 27, 11, 52)
    val reminder = hourlyReminder(nextMillis = scheduled, intervalHours = 2)

    val next = ReminderScheduleCalculator.computeNextOccurrenceAfterDismiss(reminder, earlyNow, utc)
    assertEquals(epoch(2026, 12, 27, 14, 0), next)
  }

  @Test
  fun dismissAfterSnooze_preservesCanonicalHourlyGrid() {
    val canonical = epoch(2026, 12, 27, 12, 0)
    val snoozed = epoch(2026, 12, 27, 12, 15)
    val reminder = hourlyReminder(nextMillis = canonical, intervalHours = 3, snoozedUntil = snoozed)

    val next = ReminderScheduleCalculator.computeNextOccurrenceAfterDismiss(reminder, snoozed, utc)
    assertEquals(epoch(2026, 12, 27, 15, 0), next)
  }

  @Test
  fun dismissOneTime_returnsNull() {
    val oneTime =
      Reminder(
        id = 2,
        title = "Call doctor",
        repeatMode = RepeatMode.ONE_TIME,
        nextScheduledEpochMillis = epoch(2026, 12, 27, 14, 0),
        createdAtEpochMillis = epoch(2026, 12, 27, 9, 0),
      )

    assertNull(
      ReminderScheduleCalculator.computeNextOccurrenceAfterDismiss(
        reminder = oneTime,
        nowMillis = epoch(2026, 12, 27, 14, 0),
        zoneId = utc,
      ),
    )
  }

  @Test
  fun activeWindowDaytime_rollsOvernightToNextMorning() {
    val lastValid = epoch(2026, 12, 27, 22, 0)
    val reminder =
      hourlyReminder(
        nextMillis = lastValid,
        intervalHours = 3,
        windowStart = 8,
        windowEnd = 22,
      )

    val next = ReminderScheduleCalculator.computeNextOccurrenceAfterDismiss(reminder, lastValid, utc)
    assertEquals(epoch(2026, 12, 28, 8, 0), next)
  }

  @Test
  fun activeWindowOvernight_shiftsMiddayToWindowStart() {
    val candidate = epoch(2026, 12, 27, 13, 30)
    val adjusted =
      ReminderScheduleCalculator.adjustForActiveWindow(
        candidateMillis = candidate,
        startHour = 22,
        endHour = 6,
        zoneId = utc,
      )
    assertEquals(epoch(2026, 12, 27, 22, 30), adjusted)
  }

  @Test
  fun preAlertComputation_respectsDisabledFuturePastAndSnooze() {
    val trigger = epoch(2026, 12, 27, 12, 0)
    val futureReminder = hourlyReminder(nextMillis = trigger, preAlertMinutes = 10)
    assertEquals(
      epoch(2026, 12, 27, 11, 50),
      ReminderScheduleCalculator.computePreAlertEpochMillis(futureReminder, epoch(2026, 12, 27, 11, 30)),
    )
    assertNull(
      ReminderScheduleCalculator.computePreAlertEpochMillis(futureReminder, epoch(2026, 12, 27, 11, 55)),
    )

    val disabledPreAlert = hourlyReminder(nextMillis = trigger, preAlertMinutes = 0)
    assertNull(
      ReminderScheduleCalculator.computePreAlertEpochMillis(disabledPreAlert, epoch(2026, 12, 27, 11, 0)),
    )

    val snoozedShort =
      hourlyReminder(
        nextMillis = trigger,
        preAlertMinutes = 10,
        snoozedUntil = epoch(2026, 12, 27, 12, 5),
      )
    assertNull(
      ReminderScheduleCalculator.computePreAlertEpochMillis(snoozedShort, epoch(2026, 12, 27, 12, 0)),
    )
  }

  @Test
  fun previewOccurrences_returnsExpectedSequence() {
    val start = epoch(2026, 12, 27, 18, 0)
    val list =
      ReminderScheduleCalculator.previewNextOccurrences(
        firstTriggerMillis = start,
        repeatMode = RepeatMode.EVERY_X_HOURS,
        intervalHours = 3,
        activeWindowStartHour = 8,
        activeWindowEndHour = 22,
        zoneId = utc,
        count = 3,
      )
    val hours = list.map { Instant.ofEpochMilli(it).atZone(utc).hour }
    val days = list.map { Instant.ofEpochMilli(it).atZone(utc).dayOfMonth }
    assertEquals(listOf(18, 21, 8), hours)
    assertEquals(listOf(27, 27, 28), days)
  }

  private fun dailyReminder(
    nextMillis: Long,
    intervalDays: Int = 3,
    snoozedUntil: Long? = null,
    zone: ZoneId = utc,
  ): Reminder =
    Reminder(
      id = 10,
      title = "Water plants",
      repeatMode = RepeatMode.EVERY_X_DAYS,
      intervalDays = intervalDays,
      nextScheduledEpochMillis = nextMillis,
      snoozedUntilEpochMillis = snoozedUntil,
      createdAtEpochMillis = nextMillis,
    )

  @Test
  fun dismissDailyOnTime_advancesByExactDays() {
    val start = epoch(2026, 12, 27, 9, 0)
    val reminder = dailyReminder(nextMillis = start, intervalDays = 3)

    val next = ReminderScheduleCalculator.computeNextOccurrenceAfterDismiss(reminder, start, utc)
    assertEquals(epoch(2026, 12, 30, 9, 0), next)
  }

  @Test
  fun dismissDailyLate_skipsMissedCyclesAndPreservesClockTime() {
    val start = epoch(2026, 12, 10, 9, 0)
    val nowLate = epoch(2026, 12, 17, 14, 30) // missed 10th, 13th, 16th
    val reminder = dailyReminder(nextMillis = start, intervalDays = 3)

    val next = ReminderScheduleCalculator.computeNextOccurrenceAfterDismiss(reminder, nowLate, utc)
    assertEquals(epoch(2026, 12, 19, 9, 0), next)
  }

  @Test
  fun dismissDailyEarlyFromPreAlert_advancesOneCycle() {
    val scheduled = epoch(2026, 12, 27, 9, 0)
    val earlyNow = epoch(2026, 12, 27, 8, 52)
    val reminder = dailyReminder(nextMillis = scheduled, intervalDays = 2)

    val next = ReminderScheduleCalculator.computeNextOccurrenceAfterDismiss(reminder, earlyNow, utc)
    assertEquals(epoch(2026, 12, 29, 9, 0), next)
  }

  @Test
  fun dismissDailyAfterSnooze_preservesCanonicalSchedule() {
    val canonical = epoch(2026, 12, 27, 9, 0)
    val snoozed = epoch(2026, 12, 27, 9, 20)
    val reminder = dailyReminder(nextMillis = canonical, intervalDays = 3, snoozedUntil = snoozed)

    val next = ReminderScheduleCalculator.computeNextOccurrenceAfterDismiss(reminder, snoozed, utc)
    assertEquals(epoch(2026, 12, 30, 9, 0), next)
  }

  @Test
  fun dismissDailyAcrossDstSpringForward_preservesWallClockHour() {
    val rome = ZoneId.of("Europe/Rome")
    val beforeDst = ZonedDateTime.of(2026, 3, 28, 9, 0, 0, 0, rome).toInstant().toEpochMilli()
    val expectedAfterDst = ZonedDateTime.of(2026, 3, 29, 9, 0, 0, 0, rome).toInstant().toEpochMilli()
    val reminder = dailyReminder(nextMillis = beforeDst, intervalDays = 1, zone = rome)

    val next = ReminderScheduleCalculator.computeNextOccurrenceAfterDismiss(reminder, beforeDst, rome)
    assertEquals(expectedAfterDst, next)
  }

  @Test
  fun previewOccurrencesDaily_returnsExpectedDates() {
    val start = epoch(2026, 12, 27, 9, 0)
    val list =
      ReminderScheduleCalculator.previewNextOccurrences(
        firstTriggerMillis = start,
        repeatMode = RepeatMode.EVERY_X_DAYS,
        intervalHours = 2,
        intervalDays = 3,
        activeWindowStartHour = null,
        activeWindowEndHour = null,
        zoneId = utc,
        count = 3,
      )
    val days = list.map { Instant.ofEpochMilli(it).atZone(utc).dayOfMonth }
    val hours = list.map { Instant.ofEpochMilli(it).atZone(utc).hour }
    assertEquals(listOf(27, 30, 2), days)
    assertEquals(listOf(9, 9, 9), hours)
  }
}
