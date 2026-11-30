package com.example.project.reminders

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.project.data.DueChoreReminder
import com.example.project.settings.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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

    private val check by lazy {
        ReminderCheck(
            settings = settings,
            dueReminders = { reads++; due },
            notifications = notifications,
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
}

class RecordingNotifications : ReminderNotifications {
    var allowed = true
    val shown = mutableListOf<List<DueChoreReminder>>()

    override fun canNotify(): Boolean = allowed

    override fun show(reminders: List<DueChoreReminder>) {
        shown += reminders
    }
}
