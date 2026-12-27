package com.example.todoreminder.domain

import com.example.todoreminder.model.Reminder
import com.example.todoreminder.model.RepeatMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

object ReminderScheduleCalculator {
  const val MINUTE_MILLIS = 60_000L
  const val HOUR_MILLIS = 3_600_000L

  fun computeNextOccurrenceAfterDismiss(
    reminder: Reminder,
    nowMillis: Long,
    zoneId: ZoneId,
  ): Long? {
    if (reminder.repeatMode == RepeatMode.ONE_TIME) return null

    if (reminder.repeatMode == RepeatMode.EVERY_X_DAYS) {
      val stepDays = reminder.intervalDays.coerceAtLeast(1).toLong()
      val baseZdt = Instant.ofEpochMilli(reminder.nextScheduledEpochMillis).atZone(zoneId)
      val candidateZdt =
        if (baseZdt.toInstant().toEpochMilli() <= nowMillis) {
          val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
          val daysDiff = ChronoUnit.DAYS.between(baseZdt.toLocalDate(), today).coerceAtLeast(0L)
          var next = baseZdt.plusDays((daysDiff / stepDays) * stepDays)
          while (next.toInstant().toEpochMilli() <= nowMillis) {
            next = next.plusDays(stepDays)
          }
          next
        } else {
          baseZdt.plusDays(stepDays)
        }
      return candidateZdt.toInstant().toEpochMilli()
    }

    val stepMillis = reminder.intervalHours.coerceAtLeast(1) * HOUR_MILLIS
    var candidate = reminder.nextScheduledEpochMillis
    if (candidate <= nowMillis) {
      val stepsNeeded = ((nowMillis - candidate) / stepMillis) + 1L
      candidate += stepsNeeded * stepMillis
    } else {
      // Dismissed early (e.g. via "Done early" from pre-alert): advance one slot.
      candidate += stepMillis
    }

    if (reminder.hasActiveWindow) {
      candidate =
        adjustForActiveWindow(
          candidateMillis = candidate,
          startHour = reminder.activeWindowStartHour!!,
          endHour = reminder.activeWindowEndHour!!,
          zoneId = zoneId,
        )
      // Safety check in case adjustment landed in the past due to unusual DST/time edge case.
      if (candidate <= nowMillis) {
        val nextZdt =
          Instant.ofEpochMilli(candidate).atZone(zoneId).toLocalDate().plusDays(1)
            .atTime(reminder.activeWindowStartHour, Instant.ofEpochMilli(candidate).atZone(zoneId).minute)
            .atZone(zoneId)
        candidate = nextZdt.toInstant().toEpochMilli()
      }
    }

    return candidate
  }

  fun adjustForActiveWindow(
    candidateMillis: Long,
    startHour: Int,
    endHour: Int,
    zoneId: ZoneId,
  ): Long {
    val safeStart = startHour.coerceIn(0, 23)
    val safeEnd = endHour.coerceIn(0, 23)
    if (safeStart == safeEnd) return candidateMillis

    val zdt = Instant.ofEpochMilli(candidateMillis).atZone(zoneId)
    val time = zdt.toLocalTime()
    val start = LocalTime.of(safeStart, 0)
    val end = LocalTime.of(safeEnd, 0)

    return if (safeStart < safeEnd) {
      // Normal daytime window (e.g. 08:00..22:00 inclusive).
      when {
        !time.isBefore(start) && !time.isAfter(end) -> candidateMillis
        time.isBefore(start) ->
          zdt.toLocalDate()
            .atTime(safeStart, zdt.minute)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
        else ->
          zdt.toLocalDate()
            .plusDays(1)
            .atTime(safeStart, zdt.minute)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
      }
    } else {
      // Overnight window (e.g. 22:00..06:00 inclusive).
      if (!time.isBefore(start) || !time.isAfter(end)) {
        candidateMillis
      } else {
        zdt.toLocalDate()
          .atTime(safeStart, zdt.minute)
          .atZone(zoneId)
          .toInstant()
          .toEpochMilli()
      }
    }
  }

  fun computeSnoozeEpochMillis(nowMillis: Long, snoozeMinutes: Int): Long =
    nowMillis + snoozeMinutes.coerceAtLeast(1) * MINUTE_MILLIS

  fun computePreAlertEpochMillis(reminder: Reminder, nowMillis: Long): Long? {
    if (!reminder.isEnabled || reminder.preAlertMinutes <= 0) return null
    val preAlert = reminder.effectiveTriggerEpochMillis - reminder.preAlertMinutes * MINUTE_MILLIS
    if (reminder.isSnoozed && preAlert <= nowMillis) return null
    return preAlert.takeIf { it > nowMillis }
  }

  fun computeNextEnabledTrigger(
    reminder: Reminder,
    nowMillis: Long,
    zoneId: ZoneId,
  ): Long {
    val current = reminder.effectiveTriggerEpochMillis
    if (current > nowMillis) {
      return if (reminder.hasActiveWindow) {
        adjustForActiveWindow(
          candidateMillis = current,
          startHour = reminder.activeWindowStartHour!!,
          endHour = reminder.activeWindowEndHour!!,
          zoneId = zoneId,
        )
      } else {
        current
      }
    }

    return when (reminder.repeatMode) {
      RepeatMode.EVERY_X_HOURS, RepeatMode.EVERY_X_DAYS ->
        computeNextOccurrenceAfterDismiss(
          reminder = reminder.copy(snoozedUntilEpochMillis = null),
          nowMillis = nowMillis,
          zoneId = zoneId,
        ) ?: current
      RepeatMode.ONE_TIME -> {
        val originalTime = Instant.ofEpochMilli(reminder.nextScheduledEpochMillis).atZone(zoneId).toLocalTime()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val todayCandidate = ZonedDateTime.of(today, originalTime, zoneId).toInstant().toEpochMilli()
        if (todayCandidate > nowMillis) {
          todayCandidate
        } else {
          ZonedDateTime.of(today.plusDays(1), originalTime, zoneId).toInstant().toEpochMilli()
        }
      }
    }
  }

  fun computeInitialTriggerMillis(
    date: LocalDate,
    hour: Int,
    minute: Int,
    zoneId: ZoneId,
  ): Long =
    ZonedDateTime.of(date, LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)), zoneId)
      .toInstant()
      .toEpochMilli()

  fun previewNextOccurrences(
    firstTriggerMillis: Long,
    repeatMode: RepeatMode,
    intervalHours: Int,
    intervalDays: Int = 1,
    activeWindowStartHour: Int?,
    activeWindowEndHour: Int?,
    zoneId: ZoneId,
    count: Int = 3,
  ): List<Long> {
    if (count <= 0) return emptyList()
    if (repeatMode == RepeatMode.ONE_TIME) return listOf(firstTriggerMillis)
    if (repeatMode == RepeatMode.EVERY_X_DAYS) {
      val stepDays = intervalDays.coerceAtLeast(1).toLong()
      val baseZdt = Instant.ofEpochMilli(firstTriggerMillis).atZone(zoneId)
      return (0 until count).map { i ->
        baseZdt.plusDays(i.toLong() * stepDays).toInstant().toEpochMilli()
      }
    }

    val windowStart = activeWindowStartHour
    val windowEnd = activeWindowEndHour
    val hasWindow = windowStart != null && windowEnd != null && windowStart != windowEnd
    val first =
      if (hasWindow) {
        adjustForActiveWindow(firstTriggerMillis, windowStart, windowEnd, zoneId)
      } else {
        firstTriggerMillis
      }

    val stepMillis = intervalHours.coerceAtLeast(1) * HOUR_MILLIS
    val result = mutableListOf(first)
    var current = first
    repeat(count - 1) {
      var next = current + stepMillis
      if (hasWindow) {
        next = adjustForActiveWindow(next, windowStart, windowEnd, zoneId)
      }
      result.add(next)
      current = next
    }
    return result
  }
}
