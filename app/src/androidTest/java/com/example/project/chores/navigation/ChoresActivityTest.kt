package com.example.project.chores.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.test.espresso.Espresso.pressBack
import com.example.project.MainActivity
import com.example.project.chores.data.currentEpochDay
import kotlinx.coroutines.flow.first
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
        assertChoreDueLabel(title, "Сегодня")

        val scenario = compose.activityRule.scenario
        scenario.moveToState(Lifecycle.State.CREATED)
        today.incrementAndGet()
        scenario.moveToState(Lifecycle.State.RESUMED)

        assertChoreDueLabel(title, "Просрочено на 1 дн.")
    }

    @Test
    fun editedChoreRecalculatesItsDueDateWhenTheLocalDateMovesBack() {
        val originalTitle = "Сменить фильтр"
        val editedTitle = "Сменить фильтр на кухне"
        val application = compose.activity.application as TestApplication
        val repository = application.choresRepository
        runBlocking { repository.add(originalTitle) }
        assertChoreDueLabel(originalTitle, "Сегодня")

        today.incrementAndGet()
        runBlocking {
            val chore = repository.chores.first().single { it.title == originalTitle }
            repository.update(chore.id, editedTitle, chore.icon, chore.participantIds, chore.repeatDays)
        }
        assertChoreDueLabel(editedTitle, "Просрочено на 1 дн.")

        val scenario = compose.activityRule.scenario
        scenario.moveToState(Lifecycle.State.CREATED)
        today.decrementAndGet()
        scenario.moveToState(Lifecycle.State.RESUMED)

        assertChoreDueLabel(editedTitle, "Сегодня")
    }

    private fun assertChoreDueLabel(title: String, label: String) {
        val card = hasText(title) and hasText(label)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(card).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(card).assertIsDisplayed()
    }
}
