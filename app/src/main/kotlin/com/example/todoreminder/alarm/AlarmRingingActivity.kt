package com.example.todoreminder.alarm

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.todoreminder.TodoReminderApp
import com.example.todoreminder.data.AppSettings
import com.example.todoreminder.data.ThemeMode
import com.example.todoreminder.ui.theme.AccentPreset
import com.example.todoreminder.ui.theme.TodoReminderTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class AlarmRingingActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
    } else {
      @Suppress("DEPRECATION")
      window.addFlags(
        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
          WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
      )
    }
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

    val container = (application as TodoReminderApp).container

    setContent {
      val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(AppSettings())
      val activeAlarm by AlarmRingingService.activeAlarm.collectAsStateWithLifecycle()
      val systemDark = isSystemInDarkTheme()
      val resolvedDark =
        when (settings.themeMode) {
          ThemeMode.SYSTEM -> systemDark
          ThemeMode.LIGHT -> false
          ThemeMode.DARK -> true
        }

      LaunchedEffect(resolvedDark) {
        enableEdgeToEdge(
          statusBarStyle =
            if (resolvedDark) {
              SystemBarStyle.dark(Color.Transparent.toArgb())
            } else {
              SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
            },
          navigationBarStyle =
            if (resolvedDark) {
              SystemBarStyle.dark(Color.Transparent.toArgb())
            } else {
              SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
            },
        )
      }

      LaunchedEffect(activeAlarm) {
        if (activeAlarm == null) {
          finish()
        }
      }

      TodoReminderTheme(
        themeMode = settings.themeMode,
        accentPreset = AccentPreset.fromId(settings.accentId),
        dynamicColor = settings.useDynamicColor,
      ) {
        activeAlarm?.let { alarm ->
          AlarmRingingContent(
            alarm = alarm,
            onDismiss = {
              sendAlarmAction(AlarmActionReceiver.ACTION_DISMISS, alarm.reminderId, 0)
              finish()
            },
            onSnooze = { minutes ->
              sendAlarmAction(AlarmActionReceiver.ACTION_SNOOZE, alarm.reminderId, minutes)
              finish()
            },
          )
        }
      }
    }
  }

  private fun sendAlarmAction(action: String, reminderId: Int, snoozeMinutes: Int) {
    val intent =
      Intent(this, AlarmActionReceiver::class.java).apply {
        this.action = action
        putExtra(AlarmActionReceiver.EXTRA_REMINDER_ID, reminderId)
        if (snoozeMinutes > 0) {
          putExtra(AlarmActionReceiver.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        }
      }
    sendBroadcast(intent)
  }
}

@Composable
private fun AlarmRingingContent(
  alarm: ActiveAlarm,
  onDismiss: () -> Unit,
  onSnooze: (Int) -> Unit,
) {
  val formattedTime =
    Instant.ofEpochMilli(alarm.triggerEpochMillis)
      .atZone(ZoneId.systemDefault())
      .toLocalTime()
      .format(TIME_FORMATTER)

  val infiniteTransition = rememberInfiniteTransition(label = "alarmPulse")
  val outerScale by
    infiniteTransition.animateFloat(
      initialValue = 1.0f,
      targetValue = 1.28f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "outerScale",
    )
  val innerScale by
    infiniteTransition.animateFloat(
      initialValue = 1.0f,
      targetValue = 1.12f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "innerScale",
    )

  Surface(
    modifier = Modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .safeDrawingPadding()
          .padding(horizontal = 28.dp, vertical = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(modifier = Modifier.weight(0.7f))

      Box(contentAlignment = Alignment.Center, modifier = Modifier.size(164.dp)) {
        Box(
          modifier =
            Modifier
              .size(144.dp)
              .scale(outerScale)
              .background(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                shape = CircleShape,
              ),
        )
        Box(
          modifier =
            Modifier
              .size(104.dp)
              .scale(innerScale)
              .background(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
              ),
        )
        Box(
          modifier =
            Modifier
              .size(72.dp)
              .background(
                color = MaterialTheme.colorScheme.primary,
                shape = CircleShape,
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.NotificationsActive,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(34.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(32.dp))

      Text(
        text = formattedTime,
        style = MaterialTheme.typography.displayLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = alarm.title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )

      if (alarm.note.isNotBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = alarm.note,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }

      if (alarm.cadenceLabel.isNotBlank()) {
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(50),
        ) {
          Text(
            text = alarm.cadenceLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
          )
        }
      }

      Spacer(modifier = Modifier.weight(1f))

      Button(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth().height(58.dp),
        shape = RoundedCornerShape(18.dp),
      ) {
        Text(
          text = "Dismiss",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      FilledTonalButton(
        onClick = { onSnooze(alarm.defaultSnoozeMinutes) },
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(18.dp),
      ) {
        Text(
          text = "Snooze · ${alarm.defaultSnoozeMinutes}m",
          style = MaterialTheme.typography.titleMedium,
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(5, 10, 15, 30).filter { it != alarm.defaultSnoozeMinutes }.forEach { minutes ->
          Surface(
            onClick = { onSnooze(minutes) },
            modifier = Modifier.weight(1f).height(42.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(12.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = "+${minutes}m",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
