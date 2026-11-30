package com.example.project.reminders

import com.example.project.data.DueChoreReminder
import com.example.project.settings.data.SettingsRepository
import kotlinx.coroutines.flow.first

interface ReminderNotifications {
    fun canNotify(): Boolean
    fun show(reminders: List<DueChoreReminder>)
}

enum class ReminderCheckResult { Disabled, NotAllowed, NothingDue, Sent }

class ReminderCheck(
    private val settings: SettingsRepository,
    private val dueReminders: suspend () -> List<DueChoreReminder>,
    private val notifications: ReminderNotifications,
) {
    suspend fun run(): ReminderCheckResult {
        if (!settings.remindersEnabled.first()) return ReminderCheckResult.Disabled
        if (!notifications.canNotify()) return ReminderCheckResult.NotAllowed

        val reminders = dueReminders()
        if (reminders.isEmpty()) return ReminderCheckResult.NothingDue

        notifications.show(reminders)
        return ReminderCheckResult.Sent
    }
}
