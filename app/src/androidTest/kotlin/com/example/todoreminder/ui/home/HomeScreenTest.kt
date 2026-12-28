package com.example.todoreminder.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.example.todoreminder.alarm.PhonePermissionStatus
import com.example.todoreminder.domain.DaySectionGrouper
import com.example.todoreminder.model.Reminder
import com.example.todoreminder.model.RepeatMode
import com.example.todoreminder.ui.theme.TodoReminderTheme
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun displaysDayGroupedRemindersAndCreateFab() {
    val zone = ZoneId.systemDefault()
    val now = ZonedDateTime.of(2026, 12, 27, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
    val reminders =
      listOf(
        Reminder(
          id = 1,
          title = "Drink water",
          repeatMode = RepeatMode.EVERY_X_HOURS,
          intervalHours = 2,
          nextScheduledEpochMillis = now + 2 * 3_600_000L,
          createdAtEpochMillis = now,
        ),
        Reminder(
          id = 2,
          title = "Evening meds",
          repeatMode = RepeatMode.EVERY_X_HOURS,
          intervalHours = 24,
          nextScheduledEpochMillis = now + 26 * 3_600_000L,
          createdAtEpochMillis = now,
        ),
        Reminder(
          id = 3,
          title = "Check plants",
          repeatMode = RepeatMode.ONE_TIME,
          nextScheduledEpochMillis = now + 50 * 3_600_000L,
          createdAtEpochMillis = now,
        ),
      )

    val uiState =
      HomeUiState(
        groupedReminders = DaySectionGrouper.groupReminders(reminders, now, zone),
        isLoaded = true,
      )

    composeTestRule.setContent {
      TodoReminderTheme {
        HomeScreenContent(
          uiState = uiState,
          permissionStatus =
            PhonePermissionStatus(
              notificationsGranted = true,
              exactAlarmsGranted = true,
              fullScreenIntentGranted = true,
              batteryUnrestricted = true,
            ),
          showPermissionBanner = false,
          snackbarHostState = SnackbarHostState(),
          onCreateReminder = {},
          onEditReminder = {},
          onToggleEnabled = { _, _ -> },
          onDeleteReminder = {},
          onOpenSettings = {},
          onDismissBanner = {},
        )
      }
    }

    composeTestRule.onNodeWithText("Today").assertExists()
    composeTestRule.onNodeWithText("Tomorrow").assertExists()
    composeTestRule.onNodeWithText("In 2 days").assertExists()
    composeTestRule.onNodeWithText("Drink water").assertExists()
    composeTestRule.onNodeWithText("Evening meds").assertExists()
    composeTestRule.onNodeWithContentDescription("Create reminder").assertExists()
    composeTestRule.onNodeWithContentDescription("Settings").assertExists()
  }
}
