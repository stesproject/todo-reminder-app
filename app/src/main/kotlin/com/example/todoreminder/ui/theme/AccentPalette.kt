package com.example.todoreminder.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

private fun minimalistLight(
  primary: Color,
  onPrimary: Color,
  primaryContainer: Color,
  onPrimaryContainer: Color,
  secondary: Color,
): ColorScheme =
  lightColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = Color.White,
    secondaryContainer = primaryContainer.copy(alpha = 0.7f),
    onSecondaryContainer = onPrimaryContainer,
    tertiary = secondary,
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

private fun minimalistDark(
  primary: Color,
  onPrimary: Color,
  primaryContainer: Color,
  onPrimaryContainer: Color,
  secondary: Color,
): ColorScheme =
  darkColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = Color(0xFF111317),
    secondaryContainer = primaryContainer.copy(alpha = 0.8f),
    onSecondaryContainer = onPrimaryContainer,
    tertiary = secondary,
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

enum class AccentPreset(
  val id: String,
  val label: String,
  val swatchColor: Color,
  val lightScheme: ColorScheme,
  val darkScheme: ColorScheme,
) {
  SLATE_INDIGO(
    id = "slate_indigo",
    label = "Indigo",
    swatchColor = Color(0xFF3B5BDB),
    lightScheme =
      minimalistLight(
        primary = Color(0xFF3B5BDB),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDFE6FF),
        onPrimaryContainer = Color(0xFF162768),
        secondary = Color(0xFF5368A6),
      ),
    darkScheme =
      minimalistDark(
        primary = Color(0xFF91A7FF),
        onPrimary = Color(0xFF10205E),
        primaryContainer = Color(0xFF233682),
        onPrimaryContainer = Color(0xFFDFE6FF),
        secondary = Color(0xFFBAC8FF),
      ),
  ),
  OCEAN_TEAL(
    id = "ocean_teal",
    label = "Teal",
    swatchColor = Color(0xFF0B7285),
    lightScheme =
      minimalistLight(
        primary = Color(0xFF0B7285),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD0F0F5),
        onPrimaryContainer = Color(0xFF063842),
        secondary = Color(0xFF3C7E8A),
      ),
    darkScheme =
      minimalistDark(
        primary = Color(0xFF66D9E8),
        onPrimary = Color(0xFF003640),
        primaryContainer = Color(0xFF0C4F5C),
        onPrimaryContainer = Color(0xFFC5F6FA),
        secondary = Color(0xFF99E9F2),
      ),
  ),
  SAGE_GREEN(
    id = "sage_green",
    label = "Sage",
    swatchColor = Color(0xFF2B8A3E),
    lightScheme =
      minimalistLight(
        primary = Color(0xFF2B8A3E),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD7F3DC),
        onPrimaryContainer = Color(0xFF0C3E18),
        secondary = Color(0xFF4F875B),
      ),
    darkScheme =
      minimalistDark(
        primary = Color(0xFF8CE99A),
        onPrimary = Color(0xFF0B3A16),
        primaryContainer = Color(0xFF1E5629),
        onPrimaryContainer = Color(0xFFD3F9D8),
        secondary = Color(0xFFB2F2BB),
      ),
  ),
  WARM_TERRACOTTA(
    id = "warm_terracotta",
    label = "Terracotta",
    swatchColor = Color(0xFFC25E3B),
    lightScheme =
      minimalistLight(
        primary = Color(0xFFC25E3B),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFBE1D6),
        onPrimaryContainer = Color(0xFF4D1E0D),
        secondary = Color(0xFF9E614C),
      ),
    darkScheme =
      minimalistDark(
        primary = Color(0xFFFFA987),
        onPrimary = Color(0xFF53200D),
        primaryContainer = Color(0xFF7D341A),
        onPrimaryContainer = Color(0xFFFFE0D3),
        secondary = Color(0xFFFFC1A8),
      ),
  ),
  CORAL_ROSE(
    id = "coral_rose",
    label = "Rose",
    swatchColor = Color(0xFFC2255C),
    lightScheme =
      minimalistLight(
        primary = Color(0xFFC2255C),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFCD9E5),
        onPrimaryContainer = Color(0xFF4C0821),
        secondary = Color(0xFF9D4B67),
      ),
    darkScheme =
      minimalistDark(
        primary = Color(0xFFFAA2C1),
        onPrimary = Color(0xFF520824),
        primaryContainer = Color(0xFF7E153B),
        onPrimaryContainer = Color(0xFFFFDEEB),
        secondary = Color(0xFFFCC2D7),
      ),
  ),
  AMBER_GOLD(
    id = "amber_gold",
    label = "Amber",
    swatchColor = Color(0xFFB4690E),
    lightScheme =
      minimalistLight(
        primary = Color(0xFFB4690E),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFCEBC7),
        onPrimaryContainer = Color(0xFF452400),
        secondary = Color(0xFF8F6B36),
      ),
    darkScheme =
      minimalistDark(
        primary = Color(0xFFFFD43B),
        onPrimary = Color(0xFF422C00),
        primaryContainer = Color(0xFF6B4700),
        onPrimaryContainer = Color(0xFFFFF3BF),
        secondary = Color(0xFFFFE066),
      ),
  ),
  SOFT_LAVENDER(
    id = "soft_lavender",
    label = "Lavender",
    swatchColor = Color(0xFF6741D9),
    lightScheme =
      minimalistLight(
        primary = Color(0xFF6741D9),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE7DEFF),
        onPrimaryContainer = Color(0xFF281263),
        secondary = Color(0xFF6D58AB),
      ),
    darkScheme =
      minimalistDark(
        primary = Color(0xFFB197FC),
        onPrimary = Color(0xFF2A126B),
        primaryContainer = Color(0xFF422399),
        onPrimaryContainer = Color(0xFFE5DBFF),
        secondary = Color(0xFFD0BFFF),
      ),
  ),
  GRAPHITE_MONO(
    id = "graphite_mono",
    label = "Graphite",
    swatchColor = Color(0xFF2C323B),
    lightScheme =
      minimalistLight(
        primary = Color(0xFF1F2429),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE3E6EA),
        onPrimaryContainer = Color(0xFF15181C),
        secondary = Color(0xFF4E5661),
      ),
    darkScheme =
      minimalistDark(
        primary = Color(0xFFE9ECEF),
        onPrimary = Color(0xFF12151A),
        primaryContainer = Color(0xFF31363E),
        onPrimaryContainer = Color(0xFFF1F3F5),
        secondary = Color(0xFFC1C7D0),
      ),
  );

  companion object {
    fun fromId(id: String): AccentPreset = entries.firstOrNull { it.id == id } ?: SLATE_INDIGO
  }
}
