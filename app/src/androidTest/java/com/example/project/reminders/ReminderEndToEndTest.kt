package com.example.project.reminders

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestDriver
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.project.chores.data.ChoresRepository
import com.example.project.data.AppDatabase
import com.example.project.data.ChoreEntity
import com.example.project.data.DueChoreReminder
import com.example.project.data.PersonEntity
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReminderEndToEndTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule
    val settings = TestSettings(context)

    private var day = 20_000L
    private val notifications = RecordingNotifications()
    private val finishedRuns = Channel<ListenableWorker.Result>(Channel.UNLIMITED)
    private lateinit var database: AppDatabase
    private lateinit var workManager: WorkManager
    private lateinit var driver: TestDriver
    private lateinit var scheduler: ReminderScheduler

    @Before
    fun start() {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val chores = ChoresRepository(database, today = { day })
        val check = ReminderCheck(settings.repository, chores::dueReminders, notifications, today = { day })

        val configuration = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setWorkerFactory(ObservedReminderWorkerFactory(check, finishedRuns))
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
        workManager = WorkManager.getInstance(context)
        driver = checkNotNull(WorkManagerTestInitHelper.getTestDriver(context))
        scheduler = ReminderScheduler(workManager, notifications, check)
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    private fun periodicWork(): WorkInfo = workManager
        .getWorkInfosForUniqueWork(ReminderScheduler.PERIODIC_WORK).get()
        .single { !it.state.isFinished }

    private suspend fun awaitRun(work: WorkInfo) {
        assertEquals(ListenableWorker.Result.success(), withTimeout(10_000) { finishedRuns.receive() })
        withTimeout(10_000) {
            workManager.getWorkInfoByIdFlow(work.id).filterNotNull().first { it.state == WorkInfo.State.ENQUEUED }
        }
    }

    @Test
    fun hourlyChecksDeliverOneSummaryPerDayAndStopWhenDisabled() = runBlocking {
        val askhat = database.personDao().insert(PersonEntity(name = "Асхат"))
        database.choreDao().insert(
            ChoreEntity(id = "dishes", title = "Вымыть посуду", currentPersonId = askhat, dueDay = day),
        )
        val dishesToday = DueChoreReminder("dishes", "Вымыть посуду", "Асхат", day)

        settings.repository.setRemindersEnabled(true)
        scheduler.sync(true)
        val work = periodicWork()

        driver.setInitialDelayMet(work.id)
        awaitRun(work)
        assertEquals(listOf(listOf(dishesToday)), notifications.shown)

        driver.setPeriodDelayMet(work.id)
        awaitRun(work)
        assertEquals(1, notifications.shown.size)

        day += 1
        driver.setPeriodDelayMet(work.id)
        awaitRun(work)
        assertEquals(listOf(dishesToday), notifications.shown.last())
        assertEquals(2, notifications.shown.size)

        settings.repository.setRemindersEnabled(false)
        scheduler.sync(false)
        assertEquals(
            WorkInfo.State.CANCELLED,
            workManager.getWorkInfoById(work.id).get()?.state,
        )
        assertEquals(1, notifications.cancels)

        settings.repository.setRemindersEnabled(true)
        scheduler.sync(true)
        val restarted = periodicWork()
        assertNotEquals(work.id, restarted.id)

        driver.setInitialDelayMet(restarted.id)
        awaitRun(restarted)
        assertEquals(2, notifications.shown.size)
    }

    @Test
    fun completedChoreIsNotRemindedTheNextDay() = runBlocking {
        val askhat = database.personDao().insert(PersonEntity(name = "Асхат"))
        val daniyar = database.personDao().insert(PersonEntity(name = "Данияр"))
        val chores = ChoresRepository(database, today = { day })
        chores.add(title = "Вынести мусор", memberIds = listOf(askhat, daniyar), repeatDays = 7)
        val choreId = chores.dueReminders().single().id

        settings.repository.setRemindersEnabled(true)
        scheduler.sync(true)
        val work = periodicWork()
        driver.setInitialDelayMet(work.id)
        awaitRun(work)
        assertEquals(1, notifications.shown.size)

        chores.complete(choreId)
        day += 1
        driver.setPeriodDelayMet(work.id)
        awaitRun(work)

        assertEquals(1, notifications.shown.size)
    }
}

private class ObservedReminderWorkerFactory(
    private val check: ReminderCheck,
    private val finishedRuns: Channel<ListenableWorker.Result>,
) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? = when (workerClassName) {
        ChoreReminderWorker::class.java.name -> ObservedWorker(appContext, workerParameters, check, finishedRuns)
        else -> null
    }
}

private class ObservedWorker(
    context: Context,
    params: WorkerParameters,
    check: ReminderCheck,
    private val finishedRuns: Channel<ListenableWorker.Result>,
) : CoroutineWorker(context, params) {
    private val reminderWorker = ChoreReminderWorker(context, params, check)

    override suspend fun doWork(): Result = reminderWorker.doWork().also { finishedRuns.send(it) }
}
