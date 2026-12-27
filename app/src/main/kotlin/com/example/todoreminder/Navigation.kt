package com.example.todoreminder

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.todoreminder.ui.editor.ReminderEditorScreen
import com.example.todoreminder.ui.home.HomeScreen
import com.example.todoreminder.ui.home.HomeViewModel

@Composable
fun MainNavigation(
  container: AppContainer,
  modifier: Modifier = Modifier,
) {
  val backStack = rememberNavBackStack(Home)
  val homeViewModel: HomeViewModel = viewModel {
    HomeViewModel(
      reminderRepository = container.reminderRepository,
      settingsRepository = container.settingsRepository,
    )
  }

  NavDisplay(
    modifier = modifier,
    backStack = backStack,
    onBack = {
      if (backStack.size > 1) {
        backStack.removeLastOrNull()
      }
    },
    entryProvider =
      entryProvider {
        entry<Home> {
          HomeScreen(
            viewModel = homeViewModel,
            alarmScheduler = container.alarmScheduler,
            onCreateReminder = { backStack.add(ReminderEditor(reminderId = null)) },
            onEditReminder = { id -> backStack.add(ReminderEditor(reminderId = id)) },
          )
        }
        entry<ReminderEditor> { key ->
          ReminderEditorScreen(
            reminderId = key.reminderId,
            reminderRepository = container.reminderRepository,
            settingsRepository = container.settingsRepository,
            onBack = {
              if (backStack.size > 1) {
                backStack.removeLastOrNull()
              }
            },
          )
        }
      },
  )
}
