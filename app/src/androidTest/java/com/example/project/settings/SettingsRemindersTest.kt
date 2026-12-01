package com.example.project.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.project.settings.ui.SettingsScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsRemindersTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val switchLabel = "Напоминания о делах"
    private val blockedNotice = "Уведомления выключены. Разрешите их в настройках телефона, иначе напоминания не придут."

    private var remindersEnabled by mutableStateOf(false)
    private var notificationsBlocked by mutableStateOf(false)
    private val changes = mutableListOf<Boolean>()
    private var settingsOpened = 0
    private var checkStatus by mutableStateOf<ReminderCheckStatus?>(null)
    private var checks = 0

    private fun showSettings() {
        composeRule.setContent {
            SettingsScreen(
                theme = ThemeMode.System,
                onThemeChange = {},
                remindersEnabled = remindersEnabled,
                notificationsBlocked = notificationsBlocked,
                onRemindersChange = { enabled ->
                    changes += enabled
                    remindersEnabled = enabled
                },
                onOpenNotificationSettings = { settingsOpened++ },
                checkStatus = checkStatus,
                onCheckNow = { checks++ },
            )
        }
    }

    @Test
    fun switchTurnsRemindersOnAndOff() {
        showSettings()

        composeRule.onNodeWithText(switchLabel).performScrollTo().assertIsOff().performClick()
        composeRule.onNodeWithText(switchLabel).assertIsOn().performClick()

        assertEquals(listOf(true, false), changes)
    }

    @Test
    fun blockedNotificationsAreExplainedOnlyWhenRemindersAreOn() {
        notificationsBlocked = true
        showSettings()

        composeRule.onNodeWithText(blockedNotice).assertDoesNotExist()

        composeRule.onNodeWithText(switchLabel).performScrollTo().performClick()
        composeRule.onNodeWithText(blockedNotice).performScrollTo()
        composeRule.onNodeWithText("Открыть настройки").performClick()

        assertEquals(1, settingsOpened)
    }

    @Test
    fun noticeDisappearsAfterNotificationsAreAllowed() {
        remindersEnabled = true
        notificationsBlocked = true
        showSettings()
        composeRule.onNodeWithText(blockedNotice).performScrollTo()

        notificationsBlocked = false

        composeRule.onNodeWithText(blockedNotice).assertDoesNotExist()
    }

    @Test
    fun checkNowIsDisabledWhileRemindersAreOff() {
        showSettings()

        composeRule.onNodeWithText("Проверить сейчас").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun checkNowShowsThatTheCheckWasQueued() {
        remindersEnabled = true
        showSettings()

        composeRule.onNodeWithText("Проверить сейчас").performScrollTo().assertIsEnabled().performClick()
        checkStatus = ReminderCheckStatus.Queued

        composeRule.onNodeWithText(
            "Проверка запущена. Если сегодня сводки ещё не было, придёт уведомление.",
        ).performScrollTo()
        assertEquals(1, checks)
    }
}
