package com.example.project.reminders

import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class ReminderScheduler(
    private val workManager: WorkManager,
    private val notifications: ReminderNotifications,
    private val check: ReminderCheck,
) {
    suspend fun sync(enabled: Boolean) {
        if (enabled) {
            workManager.enqueueUniquePeriodicWork(
                PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ChoreReminderWorker>(1, TimeUnit.HOURS)
                    .setInitialDelay(1, TimeUnit.HOURS)
                    .build(),
            )
        } else {
            workManager.cancelUniqueWork(PERIODIC_WORK)
            workManager.cancelUniqueWork(MANUAL_WORK)
            check.whenIdle(notifications::cancel)
        }
    }

    companion object {
        const val PERIODIC_WORK = "chore_reminders"
        const val MANUAL_WORK = "chore_reminders_now"
    }
}
