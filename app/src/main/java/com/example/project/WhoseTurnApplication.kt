package com.example.project

import android.app.Application
import androidx.work.WorkManager
import com.example.project.chores.data.ChoresRepository
import com.example.project.data.AppDatabase
import com.example.project.people.data.PeopleRepository
import com.example.project.reminders.ReminderCheck
import com.example.project.reminders.ReminderNotifier
import com.example.project.reminders.ReminderScheduler
import com.example.project.settings.data.SettingsRepository
import com.example.project.settings.data.settingsDataStore
import com.example.project.weather.data.WeatherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

open class WhoseTurnApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val database by lazy { AppDatabase.create(this) }

    open val choresRepository by lazy { ChoresRepository(database) }
    open val peopleRepository by lazy { PeopleRepository(database) }
    val settingsRepository by lazy { SettingsRepository(settingsDataStore) }
    val weatherRepository by lazy { WeatherRepository.create() }
    val reminderNotifier by lazy { ReminderNotifier(this) }
    val reminderCheck by lazy {
        ReminderCheck(
            settings = settingsRepository,
            dueReminders = { choresRepository.dueReminders() },
            notifications = reminderNotifier,
        )
    }
    val reminderScheduler by lazy {
        ReminderScheduler(WorkManager.getInstance(this), reminderNotifier, reminderCheck)
    }

    protected open val syncRemindersOnStart = true

    override fun onCreate() {
        super.onCreate()
        if (syncRemindersOnStart) {
            appScope.launch {
                settingsRepository.remindersEnabled
                    .distinctUntilChanged()
                    .collect { enabled -> reminderScheduler.sync(enabled) }
            }
        }
    }
}
