package com.example.todoreminder.ui.settings

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.todoreminder.alarm.PermissionStatusHelper
import com.example.todoreminder.alarm.PhonePermissionStatus
import com.example.todoreminder.data.AppSettings
import com.example.todoreminder.data.ThemeMode
import com.example.todoreminder.ui.theme.AccentPreset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppearanceAndPermissionsSheet(
  settings: AppSettings,
  permissionStatus: PhonePermissionStatus,
  onRefreshPermissions: () -> Unit,
  onSelectAccent: (String) -> Unit,
  onSelectThemeMode: (ThemeMode) -> Unit,
  onToggleDynamicColor: (Boolean) -> Unit,
  onSelectDefaultPreAlert: (Int) -> Unit,
  onSelectDefaultSnooze: (Int) -> Unit,
  onTestAlarm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        onRefreshPermissions()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  fun launchSafely(intent: Intent) {
    runCatching { context.startActivity(intent) }.onFailure {
      runCatching { context.startActivity(PermissionStatusHelper.appDetailsIntent(context)) }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Text(
        text = "Settings",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )

      // Accent Color Swatches
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "COLOR",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        val rows = AccentPreset.entries.chunked(4)
        rows.forEach { rowPresets ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            rowPresets.forEach { preset ->
              val selected = !settings.useDynamicColor && settings.accentId == preset.id
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                      onToggleDynamicColor(false)
                      onSelectAccent(preset.id)
                    }
                    .padding(6.dp),
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(44.dp)
                      .then(
                        if (selected) {
                          Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape).padding(3.dp)
                        } else {
                          Modifier
                        },
                      )
                      .clip(CircleShape)
                      .background(preset.swatchColor),
                  contentAlignment = Alignment.Center,
                ) {
                  if (selected) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Selected",
                      tint = Color.White,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = preset.label,
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    if (selected) {
                      MaterialTheme.colorScheme.onSurface
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
              }
            }
          }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Dynamic color",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = settings.useDynamicColor,
              onCheckedChange = onToggleDynamicColor,
            )
          }
        }
      }

      // Theme Mode
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "THEME",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          val options = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")
          options.forEachIndexed { index, (mode, label) ->
            SegmentedButton(
              selected = settings.themeMode == mode,
              onClick = { onSelectThemeMode(mode) },
              shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
            ) {
              Text(label)
            }
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Defaults
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "DEFAULTS",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "Pre-alert",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(0, 5, 10, 15, 30).forEach { minutes ->
            FilterChip(
              selected = settings.defaultPreAlertMinutes == minutes,
              onClick = { onSelectDefaultPreAlert(minutes) },
              label = { Text(if (minutes == 0) "Off" else "${minutes}m") },
            )
          }
        }
        Text(
          text = "Snooze",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(5, 10, 15, 30).forEach { minutes ->
            FilterChip(
              selected = settings.defaultSnoozeMinutes == minutes,
              onClick = { onSelectDefaultSnooze(minutes) },
              label = { Text("${minutes}m") },
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Phone / OPPO Setup
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "PERMISSIONS",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            PermissionRow(
              title = "Notifications",
              granted = permissionStatus.notificationsGranted,
              onAction = { launchSafely(PermissionStatusHelper.notificationSettingsIntent(context)) },
            )
            PermissionRow(
              title = "Lock-screen alarm",
              granted = permissionStatus.fullScreenIntentGranted,
              onAction = { launchSafely(PermissionStatusHelper.fullScreenIntentSettingsIntent(context)) },
            )
            PermissionRow(
              title = "Exact alarms",
              granted = permissionStatus.exactAlarmsGranted,
              onAction = { launchSafely(PermissionStatusHelper.exactAlarmSettingsIntent(context)) },
            )
            PermissionRow(
              title = "Unrestricted battery",
              granted = permissionStatus.batteryUnrestricted,
              onAction = { launchSafely(PermissionStatusHelper.batteryOptimizationIntent(context)) },
            )
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        FilledTonalButton(
          onClick = onTestAlarm,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.AlarmOn,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Test alarm (5s)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    }
  }
}

@Composable
private fun PermissionRow(
  title: String,
  granted: Boolean,
  onAction: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
      contentDescription = null,
      tint = if (granted) Color(0xFF2B8A3E) else Color(0xFFD97706),
      modifier = Modifier.size(20.dp),
    )
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
    if (!granted) {
      TextButton(onClick = onAction) {
        Text("Enable")
      }
    } else {
      Text(
        text = "On",
        style = MaterialTheme.typography.labelMedium,
        color = Color(0xFF2B8A3E),
        modifier = Modifier.padding(end = 10.dp),
      )
    }
  }
}
