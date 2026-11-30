package com.example.project.chores.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.test.espresso.Espresso.pressBack
import com.example.project.MainActivity
import com.example.project.chores.data.currentEpochDay
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicLong

class ChoresActivityTest {
    private val today = AtomicLong(currentEpochDay())

    @get:Rule(order = 0)
    val database = FreshChoresDatabase(today::get)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun detailsAndTurnSurviveActivityRecreationAndSystemBack() {
        compose.onNodeWithText("Вынести мусор").performClick()
        compose.onNodeWithText("Выполнено").performScrollTo().performClick()

        compose.activityRule.scenario.recreate()

        compose.onNodeWithText("Сейчас очередь: Данияр").assertIsDisplayed()
        compose.onNodeWithText("Последний исполнитель: Асхат").assertIsDisplayed()
        pressBack()

        compose.onNode(hasText("Вынести мусор") and hasText("Сейчас очередь: Данияр"))
            .assertIsDisplayed()
        compose.onNodeWithText("Помыть посуду").performClick()
        compose.onNodeWithText("Ход 1 из 3").assertIsDisplayed()
        compose.onNodeWithText("Сейчас очередь: Данияр").assertIsDisplayed()
    }

    @Test
    fun dueLabelBecomesOverdueWhenReturningOnTheNextDay() {
        val title = "Сменить фильтр"
        val application = compose.activity.application as TestApplication
        runBlocking { application.choresRepository.add(title) }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText(title) and hasText("Сегодня")).assertIsDisplayed()

        val scenario = compose.activityRule.scenario
        scenario.moveToState(Lifecycle.State.CREATED)
        today.incrementAndGet()
        scenario.moveToState(Lifecycle.State.RESUMED)

        val overdue = "Просрочено на 1 дн."
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(overdue).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText(title) and hasText(overdue)).assertIsDisplayed()
    }
}
