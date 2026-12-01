package com.example.project.reminders

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.project.data.DueChoreReminder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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
    private var dueReminders: suspend () -> List<DueChoreReminder> = { emptyList() }
    private val check by lazy { ReminderCheck(settings.repository, { dueReminders() }, notifications) }
    private lateinit var workManager: WorkManager
    private lateinit var scheduler: ReminderScheduler

    @Before
    fun startWorkManager() {
        val configuration = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setWorkerFactory(ReminderWorkerFactory { check })
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
        workManager = WorkManager.getInstance(context)
        scheduler = ReminderScheduler(workManager, notifications, check)
    }

    private fun periodicWork(): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork(ReminderScheduler.PERIODIC_WORK).get()

    @Test
    fun enablingTwiceKeepsOneHourlyWork() = runBlocking {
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
    fun disablingCancelsWorkAndRemovesTheNotification() = runBlocking {
        scheduler.sync(true)

        scheduler.sync(false)

        assertEquals(WorkInfo.State.CANCELLED, periodicWork().single().state)
        assertEquals(1, notifications.cancels)
    }

    @Test
    fun enablingAgainSchedulesFreshWork() = runBlocking {
        scheduler.sync(true)
        val cancelled = periodicWork().single()
        scheduler.sync(false)

        scheduler.sync(true)

        val active = periodicWork().filter { it.state == WorkInfo.State.ENQUEUED }
        assertEquals(1, active.size)
        assertNotEquals(cancelled.id, active.single().id)
    }

    @Test
    fun restartWithSavedSettingKeepsTheSameWork() = runBlocking {
        scheduler.sync(true)
        val beforeRestart = periodicWork().single()

        ReminderScheduler(workManager, notifications, check).sync(true)

        assertEquals(beforeRestart.id, periodicWork().single().id)
    }

    @Test
    fun disablingDuringACheckCancelsWorkAndRemovesTheNotification() = runBlocking {
        settings.repository.setRemindersEnabled(true)
        val checkStarted = CompletableDeferred<Unit>()
        dueReminders = {
            checkStarted.complete(Unit)
            awaitCancellation()
        }
        val request = OneTimeWorkRequestBuilder<ChoreReminderWorker>().build()
        workManager.enqueueUniqueWork(ReminderScheduler.MANUAL_WORK, ExistingWorkPolicy.KEEP, request)
        withTimeout(10_000) { checkStarted.await() }

        settings.repository.setRemindersEnabled(false)
        scheduler.sync(false)

        val state = withTimeout(10_000) {
            workManager.getWorkInfoByIdFlow(request.id).filterNotNull().first { it.state.isFinished }.state
        }
        assertEquals(WorkInfo.State.CANCELLED, state)
        assertTrue(notifications.shown.isEmpty())
        assertEquals(1, notifications.cancels)
    }

    private suspend fun checkNowAndWait() {
        val earlier = workManager.getWorkInfosForUniqueWork(ReminderScheduler.MANUAL_WORK).get().map { it.id }
        scheduler.checkNow()
        withTimeout(10_000) {
            workManager.getWorkInfosForUniqueWorkFlow(ReminderScheduler.MANUAL_WORK)
                .first { infos -> infos.any { it.id !in earlier && it.state.isFinished } }
        }
    }

    @Test
    fun checkNowSendsDueChoresOnce() = runBlocking {
        settings.repository.setRemindersEnabled(true)
        val dishes = DueChoreReminder("dishes", "Вымыть посуду", "Асхат", 20_000L)
        dueReminders = { listOf(dishes) }

        checkNowAndWait()
        checkNowAndWait()

        assertEquals(listOf(listOf(dishes)), notifications.shown)
        assertTrue(
            workManager.getWorkInfosForUniqueWork(ReminderScheduler.MANUAL_WORK).get()
                .all { it.state == WorkInfo.State.SUCCEEDED },
        )
    }

    @Test
    fun checkNowWithRemindersOffShowsNothing() = runBlocking {
        dueReminders = { listOf(DueChoreReminder("dishes", "Вымыть посуду", "Асхат", 20_000L)) }

        checkNowAndWait()

        assertTrue(notifications.shown.isEmpty())
    }
}
