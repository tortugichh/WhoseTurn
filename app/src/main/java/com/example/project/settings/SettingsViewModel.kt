package com.example.project.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.project.WhoseTurnApplication
import com.example.project.settings.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

enum class ReminderCheckStatus { Queued, Failed }

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val startReminderCheck: suspend () -> Unit,
) : ViewModel() {
    val theme: StateFlow<ThemeMode?> = repository.theme
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    val remindersEnabled: StateFlow<Boolean?> = repository.remindersEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch {
            try {
                repository.setTheme(mode)
            } catch (error: IOException) {
                Log.e(TAG, "Could not save theme", error)
            }
        }
    }

    private val _checkStatus = MutableStateFlow<ReminderCheckStatus?>(null)
    val checkStatus: StateFlow<ReminderCheckStatus?> = _checkStatus.asStateFlow()

    fun checkRemindersNow() {
        viewModelScope.launch {
            _checkStatus.value = try {
                startReminderCheck()
                ReminderCheckStatus.Queued
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e(TAG, "Could not start reminder check", error)
                ReminderCheckStatus.Failed
            }
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (!enabled) _checkStatus.value = null
            try {
                repository.setRemindersEnabled(enabled)
            } catch (error: IOException) {
                Log.e(TAG, "Could not save reminders", error)
            }
        }
    }

    companion object {
        private const val TAG = "SettingsViewModel"

        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as WhoseTurnApplication
                SettingsViewModel(app.settingsRepository, app.reminderScheduler::checkNow)
            }
        }
    }
}
