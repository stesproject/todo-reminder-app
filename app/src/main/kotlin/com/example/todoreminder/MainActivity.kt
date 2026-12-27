package com.example.todoreminder

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.todoreminder.data.AppSettings
import com.example.todoreminder.data.ThemeMode
import com.example.todoreminder.ui.theme.AccentPreset
import com.example.todoreminder.ui.theme.TodoReminderTheme

class MainActivity : ComponentActivity() {

  private val notificationPermissionLauncher =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* Handled on resume */ }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    requestNotificationPermissionIfNeeded()
    val container = (application as TodoReminderApp).container

    setContent {
      val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(AppSettings())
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

      TodoReminderTheme(
        themeMode = settings.themeMode,
        accentPreset = AccentPreset.fromId(settings.accentId),
        dynamicColor = settings.useDynamicColor,
      ) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          MainNavigation(container = container)
        }
      }
    }
  }

  private fun requestNotificationPermissionIfNeeded() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }
}
