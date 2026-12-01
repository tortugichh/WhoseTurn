package com.example.project.chores.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.example.project.chores.ChoresViewModel
import com.example.project.ui.theme.ProjectTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ReminderNavigationTest {
    @get:Rule(order = 0)
    val database = FreshChoresDatabase()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val showChoresRequest = mutableIntStateOf(0)
    private lateinit var navController: NavHostController

    @Before
    fun openApp() {
        compose.setContent {
            val choresViewModel: ChoresViewModel = viewModel(factory = ChoresViewModel.Factory)
            navController = rememberNavController()
            ProjectTheme {
                ChoresApp(
                    viewModel = choresViewModel,
                    navController = navController,
                    showChoresRequest = showChoresRequest.intValue,
                )
            }
        }
    }

    @Test
    fun reminderRequestReturnsFromChoreDetailsToTheChoresList() {
        compose.onNodeWithText("Вынести мусор").performClick()
        waitForText("Сейчас очередь: Асхат")

        compose.runOnIdle { showChoresRequest.intValue++ }

        waitForText("Выберите дело, чтобы посмотреть очередь")
        compose.onNodeWithText("Выберите дело, чтобы посмотреть очередь").assertIsDisplayed()
        compose.runOnIdle { assertEquals(ChoreRoutes.LIST, navController.currentDestination?.route) }
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
