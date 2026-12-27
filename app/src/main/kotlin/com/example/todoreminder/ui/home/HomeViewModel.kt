package com.example.todoreminder.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.todoreminder.data.AppSettings
import com.example.todoreminder.data.ReminderRepository
import com.example.todoreminder.data.SettingsRepository
import com.example.todoreminder.data.ThemeMode
import com.example.todoreminder.domain.DaySectionGrouper
import com.example.todoreminder.domain.GroupedReminders
import com.example.todoreminder.model.Reminder
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
  val groupedReminders: GroupedReminders = GroupedReminders(emptyList(), emptyList()),
  val settings: AppSettings = AppSettings(),
  val isLoaded: Boolean = false,
) {
  val isEmpty: Boolean
    get() = groupedReminders.sections.isEmpty() && groupedReminders.pausedReminders.isEmpty()
}

class HomeViewModel(
  private val reminderRepository: ReminderRepository,
  private val settingsRepository: SettingsRepository,
  private val clock: () -> Long = System::currentTimeMillis,
  private val zoneIdProvider: () -> ZoneId = ZoneId::systemDefault,
  startTicker: Boolean = true,
) : ViewModel() {

  private val nowMillisFlow = MutableStateFlow(clock())

  init {
    if (startTicker) {
      viewModelScope.launch {
        while (true) {
          delay(30_000L)
          nowMillisFlow.value = clock()
        }
      }
    }
  }

  val uiState: StateFlow<HomeUiState> =
    combine(
      reminderRepository.reminders,
      settingsRepository.settings,
      nowMillisFlow,
    ) { reminders, settings, nowMillis ->
      HomeUiState(
        groupedReminders =
          DaySectionGrouper.groupReminders(
            reminders = reminders,
            nowMillis = nowMillis,
            zoneId = zoneIdProvider(),
          ),
        settings = settings,
        isLoaded = true,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = HomeUiState(),
    )

  fun refreshNow() {
    nowMillisFlow.value = clock()
  }

  fun setEnabled(id: Int, enabled: Boolean) {
    viewModelScope.launch {
      reminderRepository.setEnabled(id, enabled)
      nowMillisFlow.value = clock()
    }
  }

  fun deleteReminder(reminder: Reminder) {
    viewModelScope.launch {
      reminderRepository.deleteReminder(reminder.id)
      nowMillisFlow.value = clock()
    }
  }

  fun restoreReminder(reminder: Reminder) {
    viewModelScope.launch {
      reminderRepository.restoreReminder(reminder)
      nowMillisFlow.value = clock()
    }
  }

  fun setAccentId(accentId: String) {
    viewModelScope.launch { settingsRepository.setAccentId(accentId) }
  }

  fun setThemeMode(themeMode: ThemeMode) {
    viewModelScope.launch { settingsRepository.setThemeMode(themeMode) }
  }

  fun setUseDynamicColor(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setUseDynamicColor(enabled) }
  }

  fun setDefaultPreAlertMinutes(minutes: Int) {
    viewModelScope.launch { settingsRepository.setDefaultPreAlertMinutes(minutes) }
  }

  fun setDefaultSnoozeMinutes(minutes: Int) {
    viewModelScope.launch { settingsRepository.setDefaultSnoozeMinutes(minutes) }
  }
}
