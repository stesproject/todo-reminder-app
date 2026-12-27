package com.example.todoreminder.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.todoreminder.alarm.AlarmScheduler
import com.example.todoreminder.alarm.PermissionStatusHelper
import com.example.todoreminder.alarm.PhonePermissionStatus
import com.example.todoreminder.domain.DaySection
import com.example.todoreminder.model.Reminder
import com.example.todoreminder.ui.settings.AppearanceAndPermissionsSheet
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
  viewModel: HomeViewModel,
  alarmScheduler: AlarmScheduler,
  onCreateReminder: () -> Unit,
  onEditReminder: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var permissionStatus by remember { mutableStateOf(PermissionStatusHelper.check(context)) }
  var showAppearanceSheet by rememberSaveable { mutableStateOf(false) }
  var bannerDismissed by rememberSaveable { mutableStateOf(false) }
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        permissionStatus = PermissionStatusHelper.check(context)
        viewModel.refreshNow()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  HomeScreenContent(
    uiState = uiState,
    permissionStatus = permissionStatus,
    showPermissionBanner = !permissionStatus.allCriticalGranted && !bannerDismissed,
    snackbarHostState = snackbarHostState,
    onCreateReminder = onCreateReminder,
    onEditReminder = onEditReminder,
    onToggleEnabled = viewModel::setEnabled,
    onDeleteReminder = { reminder ->
      viewModel.deleteReminder(reminder)
      scope.launch {
        snackbarHostState.currentSnackbarData?.dismiss()
        val result =
          snackbarHostState.showSnackbar(
            message = "Deleted",
            actionLabel = "Undo",
            duration = SnackbarDuration.Short,
          )
        if (result == SnackbarResult.ActionPerformed) {
          viewModel.restoreReminder(reminder)
        }
      }
    },
    onOpenSettings = { showAppearanceSheet = true },
    onDismissBanner = { bannerDismissed = true },
    modifier = modifier,
  )

  if (showAppearanceSheet) {
    AppearanceAndPermissionsSheet(
      settings = uiState.settings,
      permissionStatus = permissionStatus,
      onRefreshPermissions = { permissionStatus = PermissionStatusHelper.check(context) },
      onSelectAccent = viewModel::setAccentId,
      onSelectThemeMode = viewModel::setThemeMode,
      onToggleDynamicColor = viewModel::setUseDynamicColor,
      onSelectDefaultPreAlert = viewModel::setDefaultPreAlertMinutes,
      onSelectDefaultSnooze = viewModel::setDefaultSnoozeMinutes,
      onTestAlarm = {
        alarmScheduler.scheduleTestAlarm(delaySeconds = 5)
        showAppearanceSheet = false
        scope.launch {
          snackbarHostState.showSnackbar(
            message = "Test alarm in 5s",
            duration = SnackbarDuration.Short,
          )
        }
      },
      onDismiss = { showAppearanceSheet = false },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreenContent(
  uiState: HomeUiState,
  permissionStatus: PhonePermissionStatus,
  showPermissionBanner: Boolean,
  snackbarHostState: SnackbarHostState,
  onCreateReminder: () -> Unit,
  onEditReminder: (Int) -> Unit,
  onToggleEnabled: (Int, Boolean) -> Unit,
  onDeleteReminder: (Reminder) -> Unit,
  onOpenSettings: () -> Unit,
  onDismissBanner: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var pausedExpanded by rememberSaveable { mutableStateOf(false) }

  Scaffold(
    modifier = modifier,
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "Todo Reminder",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
          )
        },
        actions = {
          IconButton(onClick = onOpenSettings) {
            Box {
              Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = "Appearance and phone setup",
                tint = MaterialTheme.colorScheme.onSurface,
              )
              if (!permissionStatus.allCriticalGranted) {
                Box(
                  modifier =
                    Modifier
                      .align(Alignment.TopEnd)
                      .size(8.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.primary),
                )
              }
            }
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
          ),
      )
    },
    floatingActionButton = {
      if (!uiState.isEmpty) {
        FloatingActionButton(
          onClick = onCreateReminder,
          shape = RoundedCornerShape(18.dp),
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Create reminder",
            modifier = Modifier.size(26.dp),
          )
        }
      }
    },
  ) { innerPadding ->
    if (uiState.isLoaded && uiState.isEmpty) {
      EmptyRemindersState(
        showPermissionBanner = showPermissionBanner,
        onReviewPermissions = onOpenSettings,
        onDismissBanner = onDismissBanner,
        onCreateReminder = onCreateReminder,
        modifier = Modifier.fillMaxSize().padding(innerPadding),
      )
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (showPermissionBanner) {
          item(key = "permission_banner") {
            PermissionBannerCard(
              onReview = onOpenSettings,
              onDismiss = onDismissBanner,
            )
          }
        }

        uiState.groupedReminders.sections.forEach { section ->
          item(key = "header_${section.date}") {
            DaySectionHeader(
              section = section,
              modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
            )
          }
          items(
            items = section.reminders,
            key = { "active_${it.id}" },
          ) { reminder ->
            SwipeableReminderCard(
              reminder = reminder,
              onClick = { onEditReminder(reminder.id) },
              onToggleEnabled = { enabled -> onToggleEnabled(reminder.id, enabled) },
              onDelete = { onDeleteReminder(reminder) },
            )
          }
        }

        if (uiState.groupedReminders.pausedReminders.isNotEmpty()) {
          item(key = "paused_header") {
            PausedSectionHeader(
              count = uiState.groupedReminders.pausedReminders.size,
              expanded = pausedExpanded,
              onToggle = { pausedExpanded = !pausedExpanded },
              modifier = Modifier.padding(top = 16.dp),
            )
          }
          if (pausedExpanded) {
            items(
              items = uiState.groupedReminders.pausedReminders,
              key = { "paused_${it.id}" },
            ) { reminder ->
              SwipeableReminderCard(
                reminder = reminder,
                onClick = { onEditReminder(reminder.id) },
                onToggleEnabled = { enabled -> onToggleEnabled(reminder.id, enabled) },
                onDelete = { onDeleteReminder(reminder) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PermissionBannerCard(
  onReview: () -> Unit,
  onDismiss: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
  ) {
    Row(
      modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Rounded.Tune,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = "Alarm permissions needed",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      TextButton(onClick = onDismiss) {
        Text("Later")
      }
      TextButton(onClick = onReview) {
        Text("Fix", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
private fun DaySectionHeader(
  section: DaySection,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = section.relativeTitle,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color =
          if (section.isOverdue) {
            MaterialTheme.colorScheme.error
          } else {
            MaterialTheme.colorScheme.onSurface
          },
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = section.dateSubtitle,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = RoundedCornerShape(50),
    ) {
      Text(
        text = section.reminders.size.toString(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }
  }
}

@Composable
private fun PausedSectionHeader(
  count: Int,
  expanded: Boolean,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onToggle)
        .padding(horizontal = 4.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = "Paused ($count)",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Icon(
      imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
      contentDescription = if (expanded) "Collapse paused" else "Expand paused",
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableReminderCard(
  reminder: Reminder,
  onClick: () -> Unit,
  onToggleEnabled: (Boolean) -> Unit,
  onDelete: () -> Unit,
) {
  val dismissState =
    rememberSwipeToDismissBoxState(
      confirmValueChange = { value ->
        if (value == SwipeToDismissBoxValue.EndToStart) {
          onDelete()
          true
        } else {
          false
        }
      },
    )

  SwipeToDismissBox(
    state = dismissState,
    enableDismissFromStartToEnd = false,
    backgroundContent = {
      val bgColor by
        animateColorAsState(
          targetValue =
            if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
              MaterialTheme.colorScheme.errorContainer
            } else {
              Color.Transparent
            },
          label = "swipeBg",
        )
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.CenterEnd,
      ) {
        if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete reminder",
            tint = MaterialTheme.colorScheme.onErrorContainer,
          )
        }
      }
    },
  ) {
    ReminderCard(
      reminder = reminder,
      onClick = onClick,
      onToggleEnabled = onToggleEnabled,
    )
  }
}

@Composable
private fun ReminderCard(
  reminder: Reminder,
  onClick: () -> Unit,
  onToggleEnabled: (Boolean) -> Unit,
) {
  val timeText =
    Instant.ofEpochMilli(reminder.effectiveTriggerEpochMillis)
      .atZone(ZoneId.systemDefault())
      .toLocalTime()
      .format(TIME_FORMATTER)

  Surface(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().alpha(if (reminder.isEnabled) 1f else 0.6f),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = timeText,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (reminder.isSnoozed) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(50),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Snooze,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(12.dp),
                )
                Text(
                  text = "Snoozed",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
          text = reminder.title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(3.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (reminder.repeatMode != com.example.todoreminder.model.RepeatMode.ONE_TIME) {
            Icon(
              imageVector = Icons.Rounded.Repeat,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(13.dp),
            )
          }
          val metaParts = buildList {
            add(reminder.cadenceLabel())
            if (reminder.preAlertMinutes > 0) add("-${reminder.preAlertMinutes}m")
            reminder.activeWindowLabel()?.let { add(it) }
          }
          Text(
            text = metaParts.joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(modifier = Modifier.width(12.dp))

      Switch(
        checked = reminder.isEnabled,
        onCheckedChange = onToggleEnabled,
      )
    }
  }
}

@Composable
private fun EmptyRemindersState(
  showPermissionBanner: Boolean,
  onReviewPermissions: () -> Unit,
  onDismissBanner: () -> Unit,
  onCreateReminder: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(horizontal = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    AnimatedVisibility(
      visible = showPermissionBanner,
      enter = expandVertically(),
      exit = shrinkVertically(),
    ) {
      Box(modifier = Modifier.padding(top = 8.dp)) {
        PermissionBannerCard(
          onReview = onReviewPermissions,
          onDismiss = onDismissBanner,
        )
      }
    }

    Spacer(modifier = Modifier.weight(1f))

    Surface(
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
      shape = CircleShape,
      modifier = Modifier.size(80.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.NotificationsNone,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(38.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(20.dp))

    Text(
      text = "No reminders",
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onSurface,
    )

    Spacer(modifier = Modifier.height(24.dp))

    Button(
      onClick = onCreateReminder,
      shape = RoundedCornerShape(16.dp),
      contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Add,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "New reminder",
        style = MaterialTheme.typography.titleMedium,
      )
    }

    Spacer(modifier = Modifier.weight(1.25f))
  }
}

private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
