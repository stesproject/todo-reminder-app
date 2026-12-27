package com.example.todoreminder.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.todoreminder.data.ReminderRepository
import com.example.todoreminder.data.SettingsRepository
import com.example.todoreminder.domain.DaySectionGrouper
import com.example.todoreminder.domain.ReminderScheduleCalculator
import com.example.todoreminder.model.ReminderDraft
import com.example.todoreminder.model.RepeatMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderEditorScreen(
  reminderId: Int?,
  reminderRepository: ReminderRepository,
  settingsRepository: SettingsRepository,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()
  val zoneId = remember { ZoneId.systemDefault() }
  val isEditing = reminderId != null

  var title by remember { mutableStateOf("") }
  var note by remember { mutableStateOf("") }
  var repeatMode by remember { mutableStateOf(RepeatMode.EVERY_X_HOURS) }
  var intervalHours by remember { mutableIntStateOf(2) }
  var intervalDays by remember { mutableIntStateOf(1) }
  var selectedDate by remember { mutableStateOf(LocalDate.now(zoneId)) }
  var selectedHour by remember { mutableIntStateOf(9) }
  var selectedMinute by remember { mutableIntStateOf(0) }
  var preAlertMinutes by remember { mutableIntStateOf(10) }
  var vibrate by remember { mutableStateOf(true) }
  var activeWindowEnabled by remember { mutableStateOf(false) }
  var windowStartHour by remember { mutableIntStateOf(8) }
  var windowEndHour by remember { mutableIntStateOf(22) }
  var titleError by remember { mutableStateOf(false) }
  var initialized by remember { mutableStateOf(false) }

  var showTimePicker by remember { mutableStateOf(false) }
  var showDatePicker by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }

  LaunchedEffect(reminderId) {
    val settings = settingsRepository.settings.first()
    if (reminderId != null) {
      val existing = reminderRepository.getById(reminderId)
      if (existing != null) {
        val zdt = Instant.ofEpochMilli(existing.nextScheduledEpochMillis).atZone(zoneId)
        title = existing.title
        note = existing.note
        repeatMode = existing.repeatMode
        intervalHours = existing.intervalHours
        intervalDays = existing.intervalDays
        selectedDate = zdt.toLocalDate()
        selectedHour = zdt.hour
        selectedMinute = zdt.minute
        preAlertMinutes = existing.preAlertMinutes
        vibrate = existing.vibrate
        if (existing.hasActiveWindow) {
          activeWindowEnabled = true
          windowStartHour = existing.activeWindowStartHour!!
          windowEndHour = existing.activeWindowEndHour!!
        }
      }
    } else {
      val defaultSlot =
        ZonedDateTime.now(zoneId)
          .plusHours(1)
          .withMinute(0)
          .withSecond(0)
          .withNano(0)
      selectedDate = defaultSlot.toLocalDate()
      selectedHour = defaultSlot.hour
      selectedMinute = defaultSlot.minute
      preAlertMinutes = settings.defaultPreAlertMinutes
    }
    initialized = true
  }

  val nowMillis = System.currentTimeMillis()
  val triggerMillis =
    remember(selectedDate, selectedHour, selectedMinute, zoneId) {
      ReminderScheduleCalculator.computeInitialTriggerMillis(
        date = selectedDate,
        hour = selectedHour,
        minute = selectedMinute,
        zoneId = zoneId,
      )
    }

  val previewTimes =
    remember(
      triggerMillis,
      repeatMode,
      intervalHours,
      intervalDays,
      activeWindowEnabled,
      windowStartHour,
      windowEndHour,
      zoneId,
    ) {
      ReminderScheduleCalculator.previewNextOccurrences(
        firstTriggerMillis = triggerMillis,
        repeatMode = repeatMode,
        intervalHours = intervalHours,
        intervalDays = intervalDays,
        activeWindowStartHour = if (activeWindowEnabled) windowStartHour else null,
        activeWindowEndHour = if (activeWindowEnabled) windowEndHour else null,
        zoneId = zoneId,
        count = 3,
      )
    }

  fun save() {
    val cleanTitle = title.trim()
    if (cleanTitle.isEmpty()) {
      titleError = true
      return
    }
    val adjustedFirst =
      if (repeatMode == RepeatMode.ONE_TIME && triggerMillis <= System.currentTimeMillis()) {
        ZonedDateTime.of(selectedDate.plusDays(1), java.time.LocalTime.of(selectedHour, selectedMinute), zoneId)
          .toInstant()
          .toEpochMilli()
      } else {
        triggerMillis
      }

    scope.launch {
      reminderRepository.saveReminder(
        draft =
          ReminderDraft(
            title = cleanTitle,
            note = note.trim(),
            repeatMode = repeatMode,
            intervalHours = intervalHours,
            intervalDays = intervalDays,
            firstTriggerEpochMillis = adjustedFirst,
            preAlertMinutes = preAlertMinutes,
            vibrate = vibrate,
            activeWindowStartHour =
              if (repeatMode == RepeatMode.EVERY_X_HOURS && activeWindowEnabled) windowStartHour else null,
            activeWindowEndHour =
              if (repeatMode == RepeatMode.EVERY_X_HOURS && activeWindowEnabled) windowEndHour else null,
          ),
        existingId = reminderId,
      )
      onBack()
    }
  }

  Scaffold(
    modifier = modifier,
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.Rounded.Close, contentDescription = "Close")
          }
        },
        title = {
          Text(
            text = if (isEditing) "Edit" else "New",
            style = MaterialTheme.typography.titleLarge,
          )
        },
        actions = {
          if (isEditing) {
            IconButton(onClick = { showDeleteConfirm = true }) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete reminder",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
          Button(
            onClick = ::save,
            enabled = initialized,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.padding(end = 10.dp),
          ) {
            Text("Save", fontWeight = FontWeight.SemiBold)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = {
            title = it
            if (titleError && it.isNotBlank()) titleError = false
          },
          label = { Text("Title") },
          isError = titleError,
          supportingText = if (titleError) ({ Text("Required") }) else null,
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Note") },
          maxLines = 2,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Repeat")
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          SegmentedButton(
            selected = repeatMode == RepeatMode.EVERY_X_HOURS,
            onClick = { repeatMode = RepeatMode.EVERY_X_HOURS },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
          ) {
            Text("Hours")
          }
          SegmentedButton(
            selected = repeatMode == RepeatMode.EVERY_X_DAYS,
            onClick = { repeatMode = RepeatMode.EVERY_X_DAYS },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
          ) {
            Text("Days")
          }
          SegmentedButton(
            selected = repeatMode == RepeatMode.ONE_TIME,
            onClick = { repeatMode = RepeatMode.ONE_TIME },
            shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
          ) {
            Text("Once")
          }
        }

        AnimatedVisibility(visible = repeatMode == RepeatMode.EVERY_X_HOURS) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              listOf(1, 2, 3, 4, 6, 8, 12, 24).forEach { hours ->
                FilterChip(
                  selected = intervalHours == hours,
                  onClick = { intervalHours = hours },
                  label = { Text("${hours}h") },
                )
              }
            }

            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              shape = RoundedCornerShape(16.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Every",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  FilledTonalIconButton(
                    onClick = { if (intervalHours > 1) intervalHours -= 1 },
                    enabled = intervalHours > 1,
                    modifier = Modifier.size(36.dp),
                  ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease hours")
                  }
                  Text(
                    text = if (intervalHours == 1) "1 hour" else "$intervalHours hours",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                  )
                  FilledTonalIconButton(
                    onClick = { if (intervalHours < 168) intervalHours += 1 },
                    enabled = intervalHours < 168,
                    modifier = Modifier.size(36.dp),
                  ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase hours")
                  }
                }
              }
            }
          }
        }

        AnimatedVisibility(visible = repeatMode == RepeatMode.EVERY_X_DAYS) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              listOf(1, 2, 3, 5, 7, 14, 30).forEach { days ->
                FilterChip(
                  selected = intervalDays == days,
                  onClick = { intervalDays = days },
                  label = { Text("${days}d") },
                )
              }
            }

            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              shape = RoundedCornerShape(16.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Every",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  FilledTonalIconButton(
                    onClick = { if (intervalDays > 1) intervalDays -= 1 },
                    enabled = intervalDays > 1,
                    modifier = Modifier.size(36.dp),
                  ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease days")
                  }
                  Text(
                    text = if (intervalDays == 1) "1 day" else "$intervalDays days",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                  )
                  FilledTonalIconButton(
                    onClick = { if (intervalDays < 365) intervalDays += 1 },
                    enabled = intervalDays < 365,
                    modifier = Modifier.size(36.dp),
                  ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase days")
                  }
                }
              }
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionLabel("Time")
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          PickerPill(
            icon = Icons.Rounded.Schedule,
            value = "%02d:%02d".format(selectedHour, selectedMinute),
            onClick = { showTimePicker = true },
            modifier = Modifier.weight(1f),
          )
          PickerPill(
            icon = Icons.Rounded.CalendarToday,
            value = selectedDate.format(DATE_FORMATTER),
            onClick = { showDatePicker = true },
            modifier = Modifier.weight(1f),
          )
        }

        if (repeatMode != RepeatMode.ONE_TIME) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            val previewSummary =
              previewTimes.joinToString(" · ") { epoch ->
                val zdt = Instant.ofEpochMilli(epoch).atZone(zoneId)
                val day = DaySectionGrouper.formatRelativeDay(epoch, nowMillis, zoneId)
                val time = zdt.toLocalTime().format(TIME_FORMATTER)
                if (day == "Today") time else "$day $time"
              }
            Text(
              text = previewSummary,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionLabel("Pre-alert")
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          listOf(0, 5, 10, 15, 30).forEach { minutes ->
            FilterChip(
              selected = preAlertMinutes == minutes,
              onClick = { preAlertMinutes = minutes },
              label = { Text(if (minutes == 0) "Off" else "${minutes}m") },
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionLabel("Options")
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Vibrate",
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              Switch(
                checked = vibrate,
                onCheckedChange = { vibrate = it },
              )
            }

            if (repeatMode == RepeatMode.EVERY_X_HOURS) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Active hours",
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                Switch(
                  checked = activeWindowEnabled,
                  onCheckedChange = { activeWindowEnabled = it },
                )
              }

              AnimatedVisibility(visible = activeWindowEnabled) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  HourStepperCard(
                    label = "From",
                    hour = windowStartHour,
                    onChange = { windowStartHour = it },
                    modifier = Modifier.weight(1f),
                  )
                  HourStepperCard(
                    label = "Until",
                    hour = windowEndHour,
                    onChange = { windowEndHour = it },
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))
    }
  }

  if (showTimePicker) {
    val timePickerState =
      rememberTimePickerState(
        initialHour = selectedHour,
        initialMinute = selectedMinute,
        is24Hour = true,
      )
    AlertDialog(
      onDismissRequest = { showTimePicker = false },
      text = {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
          TimePicker(state = timePickerState)
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            selectedHour = timePickerState.hour
            selectedMinute = timePickerState.minute
            showTimePicker = false
          },
        ) {
          Text("OK")
        }
      },
      dismissButton = {
        TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
      },
    )
  }

  if (showDatePicker) {
    val initialUtcMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { millis ->
              selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
            }
            showDatePicker = false
          },
        ) {
          Text("OK")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = datePickerState)
    }
  }

  if (showDeleteConfirm && reminderId != null) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      title = { Text("Delete reminder?") },
      confirmButton = {
        TextButton(
          onClick = {
            showDeleteConfirm = false
            scope.launch {
              reminderRepository.deleteReminder(reminderId)
              onBack()
            }
          },
        ) {
          Text("Delete", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun SectionLabel(text: String) {
  Text(
    text = text.uppercase(),
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(horizontal = 4.dp),
  )
}

@Composable
private fun PickerPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  value: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    modifier = modifier,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun HourStepperCard(
  label: String,
  hour: Int,
  onChange: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(12.dp),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      IconButton(
        onClick = { onChange((hour + 23) % 24) },
        modifier = Modifier.size(30.dp),
      ) {
        Icon(Icons.Rounded.Remove, contentDescription = "Previous hour", modifier = Modifier.size(18.dp))
      }
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "%02d:00".format(hour),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
      }
      IconButton(
        onClick = { onChange((hour + 1) % 24) },
        modifier = Modifier.size(30.dp),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "Next hour", modifier = Modifier.size(18.dp))
      }
    }
  }
}

private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d")
