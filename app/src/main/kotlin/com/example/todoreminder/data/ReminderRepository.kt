package com.example.todoreminder.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.example.todoreminder.alarm.AlarmScheduler
import com.example.todoreminder.domain.ReminderScheduleCalculator
import com.example.todoreminder.model.Reminder
import com.example.todoreminder.model.ReminderDraft
import com.example.todoreminder.model.ReminderStore
import com.example.todoreminder.model.RepeatMode
import java.io.InputStream
import java.io.OutputStream
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private val storeJson = Json {
  ignoreUnknownKeys = true
  encodeDefaults = true
}

private object ReminderStoreSerializer : Serializer<ReminderStore> {
  override val defaultValue: ReminderStore = ReminderStore()

  override suspend fun readFrom(input: InputStream): ReminderStore =
    try {
      val text = input.readBytes().decodeToString()
      if (text.isBlank()) ReminderStore() else storeJson.decodeFromString(ReminderStore.serializer(), text)
    } catch (e: SerializationException) {
      throw CorruptionException("Cannot read reminders.json", e)
    }

  override suspend fun writeTo(t: ReminderStore, output: OutputStream) {
    output.write(storeJson.encodeToString(ReminderStore.serializer(), t).encodeToByteArray())
  }
}

interface ReminderRepository {
  val reminders: Flow<List<Reminder>>

  suspend fun getById(id: Int): Reminder?

  suspend fun saveReminder(draft: ReminderDraft, existingId: Int? = null): Reminder

  suspend fun restoreReminder(reminder: Reminder)

  suspend fun deleteReminder(id: Int)

  suspend fun setEnabled(id: Int, enabled: Boolean)

  suspend fun dismissReminder(id: Int, nowMillis: Long = System.currentTimeMillis())

  suspend fun snoozeReminder(id: Int, snoozeMinutes: Int, nowMillis: Long = System.currentTimeMillis())

  suspend fun rescheduleAllActive(nowMillis: Long = System.currentTimeMillis())
}

class DefaultReminderRepository(
  context: Context,
  private val alarmScheduler: AlarmScheduler,
  private val clock: () -> Long = System::currentTimeMillis,
  private val zoneIdProvider: () -> ZoneId = ZoneId::systemDefault,
) : ReminderRepository {

  private val dataStore: DataStore<ReminderStore> =
    DataStoreFactory.create(
      serializer = ReminderStoreSerializer,
      corruptionHandler = ReplaceFileCorruptionHandler { ReminderStore() },
      produceFile = { context.dataStoreFile("reminders.json") },
    )

  override val reminders: Flow<List<Reminder>> =
    dataStore.data
      .catch { emit(ReminderStore()) }
      .map { it.reminders }

  override suspend fun getById(id: Int): Reminder? =
    reminders.first().firstOrNull { it.id == id }

  override suspend fun saveReminder(draft: ReminderDraft, existingId: Int?): Reminder {
    val now = clock()
    val zoneId = zoneIdProvider()
    val isHourly = draft.repeatMode == RepeatMode.EVERY_X_HOURS
    val windowStart = if (isHourly) draft.activeWindowStartHour else null
    val windowEnd = if (isHourly) draft.activeWindowEndHour else null
    val normalizedFirst =
      if (windowStart != null && windowEnd != null && windowStart != windowEnd) {
        ReminderScheduleCalculator.adjustForActiveWindow(
          candidateMillis = draft.firstTriggerEpochMillis,
          startHour = windowStart,
          endHour = windowEnd,
          zoneId = zoneId,
        )
      } else {
        draft.firstTriggerEpochMillis
      }

    var saved: Reminder? = null
    dataStore.updateData { store ->
      if (existingId != null) {
        val existing = store.reminders.firstOrNull { it.id == existingId }
        val updated =
          Reminder(
            id = existingId,
            title = draft.title.trim(),
            note = draft.note.trim(),
            repeatMode = draft.repeatMode,
            intervalHours = draft.intervalHours.coerceIn(1, 168),
            intervalDays = draft.intervalDays.coerceIn(1, 365),
            nextScheduledEpochMillis = normalizedFirst,
            snoozedUntilEpochMillis = null,
            preAlertMinutes = draft.preAlertMinutes.coerceAtLeast(0),
            isEnabled = true,
            vibrate = draft.vibrate,
            activeWindowStartHour = windowStart,
            activeWindowEndHour = windowEnd,
            createdAtEpochMillis = existing?.createdAtEpochMillis ?: now,
          )
        saved = updated
        val nextList =
          if (existing != null) {
            store.reminders.map { if (it.id == existingId) updated else it }
          } else {
            store.reminders + updated
          }
        store.copy(
          nextId = maxOf(store.nextId, existingId + 1),
          reminders = nextList,
        )
      } else {
        val id = store.nextId
        val created =
          Reminder(
            id = id,
            title = draft.title.trim(),
            note = draft.note.trim(),
            repeatMode = draft.repeatMode,
            intervalHours = draft.intervalHours.coerceIn(1, 168),
            intervalDays = draft.intervalDays.coerceIn(1, 365),
            nextScheduledEpochMillis = normalizedFirst,
            snoozedUntilEpochMillis = null,
            preAlertMinutes = draft.preAlertMinutes.coerceAtLeast(0),
            isEnabled = true,
            vibrate = draft.vibrate,
            activeWindowStartHour = windowStart,
            activeWindowEndHour = windowEnd,
            createdAtEpochMillis = now,
          )
        saved = created
        store.copy(
          nextId = id + 1,
          reminders = store.reminders + created,
        )
      }
    }

    val result = requireNotNull(saved)
    alarmScheduler.schedule(result)
    return result
  }

  override suspend fun restoreReminder(reminder: Reminder) {
    dataStore.updateData { store ->
      val filtered = store.reminders.filterNot { it.id == reminder.id }
      store.copy(
        nextId = maxOf(store.nextId, reminder.id + 1),
        reminders = filtered + reminder,
      )
    }
    if (reminder.isEnabled) {
      alarmScheduler.schedule(reminder)
    }
  }

  override suspend fun deleteReminder(id: Int) {
    alarmScheduler.cancel(id)
    dataStore.updateData { store ->
      store.copy(reminders = store.reminders.filterNot { it.id == id })
    }
  }

  override suspend fun setEnabled(id: Int, enabled: Boolean) {
    val now = clock()
    val zoneId = zoneIdProvider()
    var target: Reminder? = null
    dataStore.updateData { store ->
      val updatedList =
        store.reminders.map { reminder ->
          if (reminder.id != id) {
            reminder
          } else {
            val next =
              if (enabled) {
                val refreshedTrigger =
                  ReminderScheduleCalculator.computeNextEnabledTrigger(
                    reminder = reminder,
                    nowMillis = now,
                    zoneId = zoneId,
                  )
                reminder.copy(
                  isEnabled = true,
                  nextScheduledEpochMillis = refreshedTrigger,
                  snoozedUntilEpochMillis = null,
                )
              } else {
                reminder.copy(
                  isEnabled = false,
                  snoozedUntilEpochMillis = null,
                )
              }
            target = next
            next
          }
        }
      store.copy(reminders = updatedList)
    }
    val updated = target ?: return
    if (updated.isEnabled) {
      alarmScheduler.schedule(updated)
    } else {
      alarmScheduler.cancel(updated.id)
    }
  }

  override suspend fun dismissReminder(id: Int, nowMillis: Long) {
    val zoneId = zoneIdProvider()
    var updatedReminder: Reminder? = null
    dataStore.updateData { store ->
      val updatedList =
        store.reminders.map { reminder ->
          if (reminder.id != id) {
            reminder
          } else {
            val nextTrigger =
              ReminderScheduleCalculator.computeNextOccurrenceAfterDismiss(
                reminder = reminder,
                nowMillis = nowMillis,
                zoneId = zoneId,
              )
            val next =
              if (nextTrigger == null) {
                reminder.copy(
                  isEnabled = false,
                  snoozedUntilEpochMillis = null,
                )
              } else {
                reminder.copy(
                  nextScheduledEpochMillis = nextTrigger,
                  snoozedUntilEpochMillis = null,
                )
              }
            updatedReminder = next
            next
          }
        }
      store.copy(reminders = updatedList)
    }
    val result = updatedReminder ?: return
    if (result.isEnabled) {
      alarmScheduler.schedule(result)
    } else {
      alarmScheduler.cancel(result.id)
    }
  }

  override suspend fun snoozeReminder(id: Int, snoozeMinutes: Int, nowMillis: Long) {
    val snoozeUntil = ReminderScheduleCalculator.computeSnoozeEpochMillis(nowMillis, snoozeMinutes)
    var updatedReminder: Reminder? = null
    dataStore.updateData { store ->
      val updatedList =
        store.reminders.map { reminder ->
          if (reminder.id != id) {
            reminder
          } else {
            val next =
              reminder.copy(
                isEnabled = true,
                snoozedUntilEpochMillis = snoozeUntil,
              )
            updatedReminder = next
            next
          }
        }
      store.copy(reminders = updatedList)
    }
    updatedReminder?.let { alarmScheduler.schedule(it) }
  }

  override suspend fun rescheduleAllActive(nowMillis: Long) {
    val zoneId = zoneIdProvider()
    var activeReminders: List<Reminder> = emptyList()
    dataStore.updateData { store ->
      val updatedList =
        store.reminders.map { reminder ->
          if (!reminder.isEnabled) {
            reminder
          } else if (reminder.effectiveTriggerEpochMillis <= nowMillis &&
            reminder.repeatMode != RepeatMode.ONE_TIME
          ) {
            val nextTrigger =
              ReminderScheduleCalculator.computeNextOccurrenceAfterDismiss(
                reminder = reminder.copy(snoozedUntilEpochMillis = null),
                nowMillis = nowMillis,
                zoneId = zoneId,
              ) ?: reminder.nextScheduledEpochMillis
            reminder.copy(
              nextScheduledEpochMillis = nextTrigger,
              snoozedUntilEpochMillis = null,
            )
          } else {
            reminder
          }
        }
      activeReminders = updatedList.filter { it.isEnabled }
      store.copy(reminders = updatedList)
    }
    alarmScheduler.rescheduleAll(activeReminders)
  }
}
