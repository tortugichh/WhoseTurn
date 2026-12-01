package com.example.project.chores.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.example.project.chores.ChoresViewModel
import com.example.project.ui.theme.ProjectTheme
import com.example.project.weather.ChoreTip
import com.example.project.weather.DayForecast
import com.example.project.weather.WeatherViewModel
import com.example.project.weather.data.ForecastRepository
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class WeatherNavigationTest {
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
            val weatherViewModel = remember {
                WeatherViewModel(ForecastRepository { listOf(sampleForecast) })
            }
            ProjectTheme {
                ChoresApp(
                    viewModel = choresViewModel,
                    navController = navController,
                    weatherViewModel = weatherViewModel,
                )
            }
        }
    }

    @Test
    fun switchesAcrossTabsAndReturnsToChoresWithoutDuplicateRoutes() {
        compose.onNode(hasText("Люди") and hasClickAction()).performClick()
        waitForText("Все дела идут по очереди в этом порядке")
        compose.runOnIdle { assertEquals(ChoreRoutes.PEOPLE, navController.currentDestination?.route) }

        compose.onNode(hasText("Погода") and hasClickAction()).performClick()
        waitForText("Ясно")
        compose.runOnIdle { assertEquals(ChoreRoutes.WEATHER, navController.currentDestination?.route) }

        compose.onNode(hasText("Дела") and hasClickAction()).performClick()
        waitForText("Выберите дело, чтобы посмотреть очередь")
        compose.runOnIdle {
            assertEquals(ChoreRoutes.LIST, navController.currentDestination?.route)
            assertEquals(null, navController.previousBackStackEntry)
        }
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText(text)).assertIsDisplayed()
    }

    private companion object {
        val sampleForecast = DayForecast(
            date = "2026-12-03",
            dayName = "четверг",
            label = "Ясно",
            iconUrl = "",
            minTemp = 2,
            maxTemp = 10,
            rainChance = 0,
            weatherCode = 0,
            choreTip = ChoreTip.DoLaundry,
        )
    }
}
