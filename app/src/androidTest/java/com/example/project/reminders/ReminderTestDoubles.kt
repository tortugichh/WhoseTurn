package com.example.project.reminders

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.example.project.data.DueChoreReminder
import com.example.project.settings.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.rules.ExternalResource
import java.io.File
import java.util.UUID

class TestSettings(private val context: Context) : ExternalResource() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val file = File(context.cacheDir, "settings-${UUID.randomUUID()}.preferences_pb")

    val repository by lazy {
        SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { file })
    }

    override fun after() {
        scope.cancel()
        file.delete()
    }
}

class RecordingNotifications : ReminderNotifications {
    @Volatile var cancels = 0
    @Volatile var allowed = true
    val shown: MutableList<List<DueChoreReminder>> = java.util.Collections.synchronizedList(mutableListOf())

    override fun canNotify(): Boolean = allowed

    override fun show(reminders: List<DueChoreReminder>) {
        shown += reminders
    }

    override fun cancel() {
        cancels++
    }
}

class ReminderWorkerFactory(private val check: () -> ReminderCheck) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? = when (workerClassName) {
        ChoreReminderWorker::class.java.name -> ChoreReminderWorker(appContext, workerParameters, check())
        else -> null
    }
}
