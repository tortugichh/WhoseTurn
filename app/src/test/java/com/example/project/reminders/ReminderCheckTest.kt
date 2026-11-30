package com.example.project.reminders

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.project.data.DueChoreReminder
import com.example.project.settings.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ReminderCheckTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settings by lazy {
        SettingsRepository(
            PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "settings.preferences_pb") },
        )
    }
    private val notifications = RecordingNotifications()
    private var due = listOf(DueChoreReminder("dishes", "Вымыть посуду", "Асхат", 20_000L))
    private var reads = 0
    private var day = 20_000L

    private val check by lazy {
        ReminderCheck(
            settings = settings,
            dueReminders = { reads++; due },
            notifications = notifications,
            today = { day },
        )
    }

    @After
    fun closeStore() {
        scope.cancel()
    }

    @Test
    fun disabledRemindersStopBeforeReadingChores() = runBlocking {
        assertEquals(ReminderCheckResult.Disabled, check.run())
        assertEquals(0, reads)
        assertTrue(notifications.shown.isEmpty())
    }

    @Test
    fun blockedNotificationsStopBeforeReadingChores() = runBlocking {
        settings.setRemindersEnabled(true)
        notifications.allowed = false

        assertEquals(ReminderCheckResult.NotAllowed, check.run())
        assertEquals(0, reads)
        assertTrue(notifications.shown.isEmpty())
    }

    @Test
    fun nothingIsShownWhenNoChoreIsDue() = runBlocking {
        settings.setRemindersEnabled(true)
        due = emptyList()

        assertEquals(ReminderCheckResult.NothingDue, check.run())
        assertTrue(notifications.shown.isEmpty())
    }

    @Test
    fun dueChoresAreShownInOneNotification() = runBlocking {
        settings.setRemindersEnabled(true)

        assertEquals(ReminderCheckResult.Sent, check.run())
        assertEquals(listOf(due), notifications.shown)
    }

    @Test
    fun secondCheckOnTheSameDayDoesNotNotifyAgain() = runBlocking {
        settings.setRemindersEnabled(true)

        assertEquals(ReminderCheckResult.Sent, check.run())
        assertEquals(ReminderCheckResult.AlreadySent, check.run())
        assertEquals(1, notifications.shown.size)
        assertEquals(day, settings.lastReminderDay.first())
    }

    @Test
    fun nextDayGetsANewNotification() = runBlocking {
        settings.setRemindersEnabled(true)
        check.run()

        day += 1

        assertEquals(ReminderCheckResult.Sent, check.run())
        assertEquals(2, notifications.shown.size)
        assertEquals(day, settings.lastReminderDay.first())
    }

    @Test
    fun emptyCheckDoesNotUseUpTheDay() = runBlocking {
        settings.setRemindersEnabled(true)
        val dueLater = due
        due = emptyList()

        assertEquals(ReminderCheckResult.NothingDue, check.run())
        assertEquals(null, settings.lastReminderDay.first())

        due = dueLater
        assertEquals(ReminderCheckResult.Sent, check.run())
    }

    @Test
    fun manualAndPeriodicChecksRunningTogetherNotifyOnce() = runBlocking {
        settings.setRemindersEnabled(true)
        val slowCheck = ReminderCheck(
            settings = settings,
            dueReminders = { delay(100); due },
            notifications = notifications,
            today = { day },
        )

        val results = List(2) { async(Dispatchers.Default) { slowCheck.run() } }.awaitAll()

        assertEquals(
            listOf(ReminderCheckResult.AlreadySent, ReminderCheckResult.Sent),
            results.sorted(),
        )
        assertEquals(1, notifications.shown.size)
    }

    @Test
    fun cancellingWaitsForACheckThatIsAlreadyPosting() = runBlocking {
        settings.setRemindersEnabled(true)
        val events = java.util.Collections.synchronizedList(mutableListOf<String>())
        val slowCheck = ReminderCheck(
            settings = settings,
            dueReminders = { events += "read"; delay(100); due },
            notifications = notifications,
            today = { day },
        )

        val running = async(Dispatchers.Default) { slowCheck.run() }
        while (events.isEmpty()) delay(5)
        slowCheck.whenIdle { events += "cancel shown=${notifications.shown.size}" }
        running.await()

        assertEquals(listOf("read", "cancel shown=1"), events)
    }
}

class RecordingNotifications : ReminderNotifications {
    @Volatile var cancels = 0
    var allowed = true
    val shown = mutableListOf<List<DueChoreReminder>>()

    override fun canNotify(): Boolean = allowed

    override fun show(reminders: List<DueChoreReminder>) {
        shown += reminders
    }

    override fun cancel() {
        cancels++
    }
}
