package com.example.project.settings.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.project.settings.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val dataStore: DataStore<Preferences>) {
    private val preferences: Flow<Preferences> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }

    val theme: Flow<ThemeMode> = preferences.map { preferences -> ThemeMode.fromKey(preferences[THEME_KEY]) }

    val remindersEnabled: Flow<Boolean> = preferences.map { preferences -> preferences[REMINDERS_KEY] ?: false }

    val lastReminderDay: Flow<Long?> = preferences.map { preferences -> preferences[LAST_REMINDER_DAY_KEY] }

    suspend fun setTheme(mode: ThemeMode) {
        dataStore.edit { preferences -> preferences[THEME_KEY] = mode.key }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[REMINDERS_KEY] = enabled }
    }

    suspend fun setLastReminderDay(day: Long) {
        dataStore.edit { preferences -> preferences[LAST_REMINDER_DAY_KEY] = day }
    }

    private companion object {
        val THEME_KEY = stringPreferencesKey("theme")
        val REMINDERS_KEY = booleanPreferencesKey("reminders_enabled")
        val LAST_REMINDER_DAY_KEY = longPreferencesKey("last_reminder_day")
    }
}
