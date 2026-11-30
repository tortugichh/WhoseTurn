package com.example.project.chores.navigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.example.project.chores.ChoresViewModel
import com.example.project.ui.theme.ProjectTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ChoresNavigationTest {
    @get:Rule(order = 0)
    val database = FreshChoresDatabase()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController

    @Before
    fun openApp() {
        compose.setContent {
            val choresViewModel: ChoresViewModel = viewModel(factory = ChoresViewModel.Factory)
            navController = rememberNavController()
            ProjectTheme {
                ChoresApp(viewModel = choresViewModel, navController = navController)
            }
        }
    }

    @Test
    fun completingDishesUpdatesOnlyItsCardAfterGoingBack() {
        compose.onNodeWithText("Помыть посуду").performClick()
        compose.onNodeWithText("Сейчас очередь: Данияр").assertIsDisplayed()
        compose.onNodeWithText("Ход 1 из 3").assertIsDisplayed()

        completeChore()

        compose.onNodeWithText("Сейчас очередь: Нурмек").assertIsDisplayed()
        compose.onNodeWithText("Ход 2 из 3").assertIsDisplayed()
        compose.onNodeWithText("Последний исполнитель: Данияр").assertIsDisplayed()
        compose.onNodeWithContentDescription("Назад").performClick()

        assertCard("Помыть посуду", "Нурмек")
        assertCard("Вынести мусор", "Асхат")
        assertCard("Полить растения", "Нурмек")
    }

    @Test
    fun completingTrashThreeTimesReturnsToFirstParticipant() {
        compose.onNodeWithText("Вынести мусор").performClick()

        completeChore()
        assertDetailText("Сейчас очередь: Данияр")
        completeChore()
        assertDetailText("Сейчас очередь: Нурмек")
        completeChore()

        assertDetailText("Сейчас очередь: Асхат")
        assertDetailText("Ход 1 из 3")
        assertDetailText("Последний исполнитель: Нурмек")
    }

    @Test
    fun twoQuickCardClicksNeedOnlyOneBack() {
        val card = compose.onNode(hasText("Вынести мусор") and hasClickAction())
        val click = card.fetchSemanticsNode().config[SemanticsActions.OnClick].action!!

        // Both events reach the list before it has time to recompose.
        compose.runOnIdle {
            click()
            click()
        }

        compose.onNodeWithText("Выполнено").assertExists()
        compose.runOnIdle {
            assertEquals(ChoreRoutes.LIST, navController.previousBackStackEntry?.destination?.route)
        }
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.onNodeWithText("Выберите дело, чтобы посмотреть очередь").assertIsDisplayed()
    }

    @Test
    fun missingChoreCanReturnToList() {
        compose.runOnIdle { navController.navigate(ChoreRoutes.detail("missing")) }

        compose.onNodeWithText("Дело не найдено").assertIsDisplayed()
        compose.onNodeWithText("Выполнено").assertDoesNotExist()
        compose.onNodeWithText("К списку").performClick()

        assertCard("Вынести мусор", "Асхат")
        compose.runOnIdle { assertEquals(ChoreRoutes.LIST, navController.currentDestination?.route) }
    }

    @Test
    fun taskIdWithSpecialCharactersIsPassedWithoutChanges() {
        val taskId = "missing/id ?#% имя"
        compose.runOnIdle { navController.navigate(ChoreRoutes.detail(taskId)) }

        compose.onNodeWithText("Дело не найдено").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(taskId, navController.currentBackStackEntry?.arguments?.getString(ChoreRoutes.TASK_ID))
        }
    }

    @Test
    fun unassignedChoreHasNoCompletionOrSkipActions() {
        val title = "Полить кактус"
        val application = compose.activity.application as TestApplication
        runBlocking { application.choresRepository.add(title, memberIds = emptyList()) }
        waitForText(title)

        compose.onNode(hasText(title) and hasText("Сначала добавьте участников"))
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        compose.onNodeWithText("Сначала добавьте участников").assertIsDisplayed()
        compose.onNodeWithText("Выполнено").assertIsNotEnabled()
        compose.onNodeWithText("Пропустить").assertIsNotEnabled()
    }

    @Test
    fun creatingAndEditingAChoreUpdatesItsDetailsAndListEntry() {
        val originalTitle = "Подмести балкон"
        val editedTitle = "Подмести кухню"
        compose.onNodeWithContentDescription("Добавить дело").performClick()
        compose.onNode(hasSetTextAction()).performTextInput(originalTitle)
        compose.onNodeWithText("Добавить").performClick()
        waitForText(originalTitle)

        compose.onNodeWithText(originalTitle).performScrollTo().performClick()
        compose.onNodeWithText("Изменить").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement(editedTitle)
        compose.onNodeWithText("Раз в 2 недели").performScrollTo().performClick()
        compose.onNodeWithText("Сохранить").performClick()

        assertDetailText("Сегодня · Раз в 2 недели")
        compose.onNodeWithText(editedTitle).assertIsDisplayed()
        compose.onNodeWithContentDescription("Назад").performClick()

        waitForText(editedTitle)
        compose.onNodeWithText(editedTitle).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(originalTitle).assertDoesNotExist()
    }

    @Test
    fun cancellingDeletionKeepsTheChoreAndConfirmingReturnsToTheList() {
        val title = "Вынести мусор"
        compose.onNodeWithText(title).performClick()

        openDeleteConfirmation()
        compose.onNodeWithText("Отмена").performClick()
        assertDetailText(title)
        compose.runOnIdle {
            assertEquals(ChoreRoutes.DETAIL, navController.currentDestination?.route)
        }

        openDeleteConfirmation()
        compose.onNode(hasText("Удалить") and hasAnyAncestor(isDialog())).performClick()
        waitForText("Выберите дело, чтобы посмотреть очередь")

        compose.onNodeWithText(title).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(ChoreRoutes.LIST, navController.currentDestination?.route)
        }
    }

    private fun openDeleteConfirmation() {
        compose.onNodeWithText("Удалить").performScrollTo().performClick()
        compose.onNodeWithText("Удалить дело?").assertIsDisplayed()
    }

    private fun assertDetailText(text: String) {
        waitForText(text)
        compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun completeChore() {
        compose.onNodeWithText("Выполнено")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun assertCard(title: String, participant: String) {
        compose.onNode(hasText(title) and hasText("Сейчас очередь: $participant"))
            .performScrollTo()
            .assertIsDisplayed()
    }
}
