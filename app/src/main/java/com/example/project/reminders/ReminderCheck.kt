package com.example.project.reminders

import com.example.project.chores.data.currentEpochDay
import com.example.project.data.DueChoreReminder
import com.example.project.settings.data.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface ReminderNotifications {
    fun canNotify(): Boolean
    fun show(reminders: List<DueChoreReminder>)
    fun cancel()
}

enum class ReminderCheckResult { Disabled, NotAllowed, NothingDue, AlreadySent, Sent }

class ReminderCheck(
    private val settings: SettingsRepository,
    private val dueReminders: suspend () -> List<DueChoreReminder>,
    private val notifications: ReminderNotifications,
    private val today: () -> Long = { currentEpochDay() },
) {
    private val lock = Mutex()

    suspend fun run(): ReminderCheckResult = lock.withLock {
        if (!settings.remindersEnabled.first()) return ReminderCheckResult.Disabled
        if (!notifications.canNotify()) return ReminderCheckResult.NotAllowed

        val day = today()
        if (settings.lastReminderDay.first() == day) return ReminderCheckResult.AlreadySent

        val reminders = dueReminders()
        if (reminders.isEmpty()) return ReminderCheckResult.NothingDue

        notifications.show(reminders)
        settings.setLastReminderDay(day)
        ReminderCheckResult.Sent
    }

    suspend fun whenIdle(action: () -> Unit) {
        lock.withLock { action() }
    }
}
