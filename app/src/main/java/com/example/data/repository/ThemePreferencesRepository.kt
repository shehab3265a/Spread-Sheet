package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AppThemeMode {
  SYSTEM,
  LIGHT,
  DARK,
}

data class ThemePreferences(
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val dynamicColor: Boolean = true,
)

private val Context.dataStore by preferencesDataStore(name = "smart_sheets_prefs")

class ThemePreferencesRepository(private val context: Context) {
  private val keyThemeMode = stringPreferencesKey("theme_mode")
  private val keyDynamicColor = booleanPreferencesKey("dynamic_color")

  val preferencesFlow: Flow<ThemePreferences> =
    context.dataStore.data.map { prefs ->
      val modeName = prefs[keyThemeMode] ?: AppThemeMode.SYSTEM.name
      val mode =
        runCatching { AppThemeMode.valueOf(modeName) }.getOrDefault(AppThemeMode.SYSTEM)
      val dynamic = prefs[keyDynamicColor] ?: true
      ThemePreferences(themeMode = mode, dynamicColor = dynamic)
    }

  suspend fun setThemeMode(mode: AppThemeMode) {
    context.dataStore.edit { prefs -> prefs[keyThemeMode] = mode.name }
  }

  suspend fun setDynamicColor(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[keyDynamicColor] = enabled }
  }
}
