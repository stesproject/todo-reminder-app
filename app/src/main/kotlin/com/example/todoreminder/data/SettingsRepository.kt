package com.example.todoreminder.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings_prefs")

@Serializable
enum class ThemeMode {
  SYSTEM,
  LIGHT,
  DARK,
}

data class AppSettings(
  val accentId: String = "slate_indigo",
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val useDynamicColor: Boolean = false,
  val defaultPreAlertMinutes: Int = 10,
  val defaultSnoozeMinutes: Int = 10,
)

interface SettingsRepository {
  val settings: Flow<AppSettings>

  suspend fun setAccentId(accentId: String)

  suspend fun setThemeMode(themeMode: ThemeMode)

  suspend fun setUseDynamicColor(enabled: Boolean)

  suspend fun setDefaultPreAlertMinutes(minutes: Int)

  suspend fun setDefaultSnoozeMinutes(minutes: Int)
}

class DefaultSettingsRepository(
  private val context: Context,
) : SettingsRepository {

  private object Keys {
    val ACCENT_ID = stringPreferencesKey("accent_id")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
    val DEFAULT_PRE_ALERT_MINUTES = intPreferencesKey("default_pre_alert_minutes")
    val DEFAULT_SNOOZE_MINUTES = intPreferencesKey("default_snooze_minutes")
  }

  override val settings: Flow<AppSettings> =
    context.settingsDataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { prefs ->
        val rawThemeMode = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val parsedThemeMode =
          ThemeMode.entries.firstOrNull { it.name == rawThemeMode } ?: ThemeMode.SYSTEM
        AppSettings(
          accentId = prefs[Keys.ACCENT_ID] ?: "slate_indigo",
          themeMode = parsedThemeMode,
          useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
          defaultPreAlertMinutes = prefs[Keys.DEFAULT_PRE_ALERT_MINUTES] ?: 10,
          defaultSnoozeMinutes = prefs[Keys.DEFAULT_SNOOZE_MINUTES] ?: 10,
        )
      }

  override suspend fun setAccentId(accentId: String) {
    context.settingsDataStore.edit { it[Keys.ACCENT_ID] = accentId }
  }

  override suspend fun setThemeMode(themeMode: ThemeMode) {
    context.settingsDataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
  }

  override suspend fun setUseDynamicColor(enabled: Boolean) {
    context.settingsDataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
  }

  override suspend fun setDefaultPreAlertMinutes(minutes: Int) {
    context.settingsDataStore.edit { it[Keys.DEFAULT_PRE_ALERT_MINUTES] = minutes.coerceAtLeast(0) }
  }

  override suspend fun setDefaultSnoozeMinutes(minutes: Int) {
    context.settingsDataStore.edit { it[Keys.DEFAULT_SNOOZE_MINUTES] = minutes.coerceAtLeast(1) }
  }
}
