package com.example.project.reminders

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class ReminderSchedulerTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule
    val settings = TestSettings(context)

    private val notifications = RecordingNotifications()
    private lateinit var workManager: WorkManager
    private lateinit var scheduler: ReminderScheduler

    @Before
    fun startWorkManager() {
        val configuration = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setWorkerFactory(
                ReminderWorkerFactory { ReminderCheck(settings.repository, { emptyList() }, notifications) },
            )
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
        workManager = WorkManager.getInstance(context)
        scheduler = ReminderScheduler(workManager, notifications)
    }

    private fun periodicWork(): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork(ReminderScheduler.PERIODIC_WORK).get()

    @Test
    fun enablingTwiceKeepsOneHourlyWork() {
        scheduler.sync(true)
        val first = periodicWork().single()

        scheduler.sync(true)
        val second = periodicWork().single()

        assertEquals(first.id, second.id)
        assertEquals(WorkInfo.State.ENQUEUED, second.state)
        assertEquals(TimeUnit.HOURS.toMillis(1), second.periodicityInfo?.repeatIntervalMillis)
        assertEquals(TimeUnit.HOURS.toMillis(1), second.initialDelayMillis)
    }

    @Test
    fun disablingCancelsWorkAndRemovesTheNotification() {
        scheduler.sync(true)

        scheduler.sync(false)

        assertEquals(WorkInfo.State.CANCELLED, periodicWork().single().state)
        assertEquals(1, notifications.cancels)
    }

    @Test
    fun enablingAgainSchedulesFreshWork() {
        scheduler.sync(true)
        val cancelled = periodicWork().single()
        scheduler.sync(false)

        scheduler.sync(true)

        val active = periodicWork().filter { it.state == WorkInfo.State.ENQUEUED }
        assertEquals(1, active.size)
        assertNotEquals(cancelled.id, active.single().id)
    }
}
