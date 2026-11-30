package com.example.project.reminders

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker.Result
import androidx.work.testing.TestListenableWorkerBuilder
import com.example.project.data.DueChoreReminder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

@RunWith(AndroidJUnit4::class)
class ChoreReminderWorkerTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule
    val settings = TestSettings(context)

    private val notifications = RecordingNotifications()
    private val dishes = DueChoreReminder("dishes", "Вымыть посуду", "Асхат", 20_000L)
    private var dueReminders: suspend () -> List<DueChoreReminder> = { listOf(dishes) }

    private fun worker(runAttemptCount: Int = 0) = TestListenableWorkerBuilder<ChoreReminderWorker>(context)
        .setRunAttemptCount(runAttemptCount)
        .setWorkerFactory(
            ReminderWorkerFactory {
                ReminderCheck(settings.repository, { dueReminders() }, notifications)
            },
        )
        .build()

    @Test
    fun disabledRemindersFinishWithoutNotification() = runBlocking {
        assertEquals(Result.success(), worker().doWork())
        assertTrue(notifications.shown.isEmpty())
    }

    @Test
    fun blockedNotificationsFinishWithoutReadingChores() = runBlocking {
        settings.repository.setRemindersEnabled(true)
        notifications.allowed = false
        dueReminders = { fail("Chores should not be read"); emptyList() }

        assertEquals(Result.success(), worker().doWork())
        assertTrue(notifications.shown.isEmpty())
    }

    @Test
    fun dueChoreIsSentToNotifications() = runBlocking {
        settings.repository.setRemindersEnabled(true)

        assertEquals(Result.success(), worker().doWork())
        assertEquals(listOf(listOf(dishes)), notifications.shown)
    }

    @Test
    fun temporaryReadErrorIsRetried() = runBlocking {
        settings.repository.setRemindersEnabled(true)
        dueReminders = { throw SQLiteException("database is locked") }
        assertEquals(Result.retry(), worker().doWork())

        dueReminders = { throw IOException("disk busy") }
        assertEquals(Result.retry(), worker().doWork())
        assertEquals(Result.failure(), worker(runAttemptCount = 3).doWork())
        assertTrue(notifications.shown.isEmpty())
    }

    @Test
    fun cancellationIsNotTurnedIntoRetry() = runBlocking {
        settings.repository.setRemindersEnabled(true)
        dueReminders = { throw CancellationException("work stopped") }

        try {
            worker().doWork()
            fail("Cancellation should reach WorkManager")
        } catch (expected: CancellationException) {
            assertEquals("work stopped", expected.message)
        }
        assertTrue(notifications.shown.isEmpty())
    }
}
