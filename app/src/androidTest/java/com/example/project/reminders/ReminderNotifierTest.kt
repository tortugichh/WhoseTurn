package com.example.project.reminders

import android.app.Notification
import android.content.Context
import android.content.res.Configuration
import androidx.core.app.NotificationCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.project.data.DueChoreReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class ReminderNotifierTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext.let { base ->
        val russian = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag("ru")) }
        base.createConfigurationContext(russian)
    }
    private val notifier = ReminderNotifier(context)

    private fun reminder(id: String, title: String, name: String) =
        DueChoreReminder(id = id, title = title, assigneeName = name, dueDay = 20_000L)

    @Test
    fun singleChoreShowsTitleAndAssignee() {
        val notification = notifier.build(listOf(reminder("dishes", "Вымыть посуду", "Асхат")))

        assertEquals("1 дело ждёт", notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Вымыть посуду · Асхат", notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertEquals(ReminderNotifier.CHANNEL_ID, NotificationCompat.getChannelId(notification))
        assertTrue(notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
    }

    @Test
    fun severalChoresAreListedInOneSummary() {
        val notification = notifier.build(
            listOf(
                reminder("floor", "Протереть пол", "Данияр"),
                reminder("dishes", "Вымыть посуду", "Асхат"),
            ),
        )

        assertEquals("2 дела ждут", notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(
            "Протереть пол · Данияр, Вымыть посуду · Асхат",
            notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString(),
        )
        assertEquals(
            listOf("Протереть пол · Данияр", "Вымыть посуду · Асхат"),
            notification.extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.map(CharSequence::toString),
        )
    }

    @Test
    fun longListIsShortenedWithACount() {
        val reminders = (1..7).map { reminder("$it", "Дело $it", "Асхат") }

        val notification = notifier.build(reminders)

        assertEquals("7 дел ждут", notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(5, notification.extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.size)
        assertEquals("и ещё 2", notification.extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT).toString())
    }
}
