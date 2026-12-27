package com.example.todoreminder.ui.home

import com.example.todoreminder.data.AppSettings
import com.example.todoreminder.data.ReminderRepository
import com.example.todoreminder.data.SettingsRepository
import com.example.todoreminder.data.ThemeMode
import com.example.todoreminder.model.Reminder
import com.example.todoreminder.model.ReminderDraft
import com.example.todoreminder.model.RepeatMode
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val utc: ZoneId = ZoneId.of("UTC")
  private val nowMillis: Long = ZonedDateTime.of(2026, 12, 27, 10, 0, 0, 0, utc).toInstant().toEpochMilli()

  @Before
  fun setUp() {
    Dispatchers.setMain(dispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun groupsRemindersAndSupportsToggleDeleteRestore() = runTest(dispatcher) {
    val fakeReminders = FakeReminderRepository(
      listOf(
        Reminder(
          id = 1,
          title = "Drink water",
          repeatMode = RepeatMode.EVERY_X_HOURS,
          intervalHours = 2,
          nextScheduledEpochMillis = nowMillis + 3_600_000L,
          createdAtEpochMillis = nowMillis,
        ),
        Reminder(
          id = 2,
          title = "Stretch",
          repeatMode = RepeatMode.EVERY_X_HOURS,
          intervalHours = 4,
          nextScheduledEpochMillis = nowMillis + 26 * 3_600_000L,
          createdAtEpochMillis = nowMillis,
        ),
      ),
    )
    val fakeSettings = FakeSettingsRepository()
    val viewModel =
      HomeViewModel(
        reminderRepository = fakeReminders,
        settingsRepository = fakeSettings,
        clock = { nowMillis },
        zoneIdProvider = { utc },
        startTicker = false,
      )

    val initialState = viewModel.uiState.first { it.isLoaded }
    assertEquals(listOf("Today", "Tomorrow"), initialState.groupedReminders.sections.map { it.relativeTitle })

    // Pause first reminder
    viewModel.setEnabled(1, false)
    advanceUntilIdle()
    val pausedState = viewModel.uiState.first { it.groupedReminders.pausedReminders.size == 1 }
    assertEquals(listOf("Tomorrow"), pausedState.groupedReminders.sections.map { it.relativeTitle })

    // Delete and restore second reminder
    val stretch = pausedState.groupedReminders.sections.first().reminders.first()
    viewModel.deleteReminder(stretch)
    advanceUntilIdle()
    val deletedState = viewModel.uiState.first { it.groupedReminders.sections.isEmpty() }
    assertTrue(deletedState.groupedReminders.sections.isEmpty())

    viewModel.restoreReminder(stretch)
    advanceUntilIdle()
    val restoredState = viewModel.uiState.first { it.groupedReminders.sections.size == 1 }
    assertEquals("Stretch", restoredState.groupedReminders.sections.first().reminders.first().title)
  }
}

private class FakeReminderRepository(initial: List<Reminder>) : ReminderRepository {
  private val state = MutableStateFlow(initial)
  override val reminders: Flow<List<Reminder>> = state

  override suspend fun getById(id: Int): Reminder? = state.value.firstOrNull { it.id == id }

  override suspend fun saveReminder(draft: ReminderDraft, existingId: Int?): Reminder {
    val id = existingId ?: ((state.value.maxOfOrNull { it.id } ?: 0) + 1)
    val reminder =
      Reminder(
        id = id,
        title = draft.title,
        note = draft.note,
        repeatMode = draft.repeatMode,
        intervalHours = draft.intervalHours,
        intervalDays = draft.intervalDays,
        nextScheduledEpochMillis = draft.firstTriggerEpochMillis,
        preAlertMinutes = draft.preAlertMinutes,
        vibrate = draft.vibrate,
        activeWindowStartHour = draft.activeWindowStartHour,
        activeWindowEndHour = draft.activeWindowEndHour,
        createdAtEpochMillis = 0L,
      )
    state.value = state.value.filterNot { it.id == id } + reminder
    return reminder
  }

  override suspend fun restoreReminder(reminder: Reminder) {
    state.value = state.value.filterNot { it.id == reminder.id } + reminder
  }

  override suspend fun deleteReminder(id: Int) {
    state.value = state.value.filterNot { it.id == id }
  }

  override suspend fun setEnabled(id: Int, enabled: Boolean) {
    state.value = state.value.map { if (it.id == id) it.copy(isEnabled = enabled) else it }
  }

  override suspend fun dismissReminder(id: Int, nowMillis: Long) = Unit

  override suspend fun snoozeReminder(id: Int, snoozeMinutes: Int, nowMillis: Long) = Unit

  override suspend fun rescheduleAllActive(nowMillis: Long) = Unit
}

private class FakeSettingsRepository : SettingsRepository {
  private val state = MutableStateFlow(AppSettings())
  override val settings: Flow<AppSettings> = state

  override suspend fun setAccentId(accentId: String) {
    state.value = state.value.copy(accentId = accentId)
  }

  override suspend fun setThemeMode(themeMode: ThemeMode) {
    state.value = state.value.copy(themeMode = themeMode)
  }

  override suspend fun setUseDynamicColor(enabled: Boolean) {
    state.value = state.value.copy(useDynamicColor = enabled)
  }

  override suspend fun setDefaultPreAlertMinutes(minutes: Int) {
    state.value = state.value.copy(defaultPreAlertMinutes = minutes)
  }

  override suspend fun setDefaultSnoozeMinutes(minutes: Int) {
    state.value = state.value.copy(defaultSnoozeMinutes = minutes)
  }
}
