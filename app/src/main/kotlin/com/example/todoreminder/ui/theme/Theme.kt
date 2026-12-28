package com.example.todoreminder.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.todoreminder.data.ThemeMode

private val FallbackLightColorScheme =
  lightColorScheme(
    primary = Color(0xFF3B5BDB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDFE6FF),
    onPrimaryContainer = Color(0xFF162768),
    secondary = Color(0xFF5368A6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFE6FF).copy(alpha = 0.7f),
    onSecondaryContainer = Color(0xFF162768),
    tertiary = Color(0xFF5368A6),
    onTertiary = Color.White,
    background = Color(0xFFFAFAFB),
    onBackground = Color(0xFF12151A),
    surface = Color(0xFFFAFAFB),
    onSurface = Color(0xFF12151A),
    surfaceVariant = Color(0xFFECEEF2),
    onSurfaceVariant = Color(0xFF5C6470),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF3F4F6),
    surfaceContainerHigh = Color(0xFFEAEDF1),
    surfaceContainerHighest = Color(0xFFE1E5EB),
    outline = Color(0xFF8C94A0),
    outlineVariant = Color(0xFFE2E5EA),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
  )

private val FallbackDarkColorScheme =
  darkColorScheme(
    primary = Color(0xFF91A7FF),
    onPrimary = Color(0xFF10205E),
    primaryContainer = Color(0xFF233682),
    onPrimaryContainer = Color(0xFFDFE6FF),
    secondary = Color(0xFFBAC8FF),
    onSecondary = Color(0xFF111317),
    secondaryContainer = Color(0xFF233682).copy(alpha = 0.8f),
    onSecondaryContainer = Color(0xFFDFE6FF),
    tertiary = Color(0xFFBAC8FF),
    onTertiary = Color(0xFF111317),
    background = Color(0xFF0E1013),
    onBackground = Color(0xFFF1F3F5),
    surface = Color(0xFF0E1013),
    onSurface = Color(0xFFF1F3F5),
    surfaceVariant = Color(0xFF23272F),
    onSurfaceVariant = Color(0xFF9AA2AE),
    surfaceContainerLowest = Color(0xFF090B0E),
    surfaceContainerLow = Color(0xFF16191E),
    surfaceContainer = Color(0xFF1C2026),
    surfaceContainerHigh = Color(0xFF252A32),
    surfaceContainerHighest = Color(0xFF2E343E),
    outline = Color(0xFF6B7380),
    outlineVariant = Color(0xFF2B3038),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
  )

@Composable
fun TodoReminderTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  dynamicColor: Boolean = true,
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val darkTheme =
    when (themeMode) {
      ThemeMode.SYSTEM -> systemDark
      ThemeMode.LIGHT -> false
      ThemeMode.DARK -> true
    }

  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      darkTheme -> FallbackDarkColorScheme
      else -> FallbackLightColorScheme
    }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    content = content,
  )
}
