package com.example.project.weather.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.example.project.ui.theme.ProjectTheme
import com.example.project.weather.ChoreTip
import com.example.project.weather.DayForecast
import com.example.project.weather.WeatherUiState
import org.junit.Rule
import org.junit.Test

class WeatherScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun forecastDetailsRemainVisibleWhenImageRequestFails() {
        val day = DayForecast(
            date = "2026-12-03",
            dayName = "четверг",
            label = "Дождь",
            iconUrl = "http://127.0.0.1:1/unavailable.png",
            minTemp = 2,
            maxTemp = 8,
            rainChance = 75,
            weatherCode = 61,
            choreTip = ChoreTip.SkipWatering,
        )

        compose.setContent {
            ProjectTheme {
                WeatherScreen(state = WeatherUiState.Success(listOf(day)), onRetry = {})
            }
        }

        compose.onNodeWithContentDescription("Дождь").assertIsDisplayed()
        compose.onNodeWithText("Дождь").assertIsDisplayed()
        compose.onNodeWithText("2° / 8°").assertIsDisplayed()
        compose.onNodeWithText("Вероятность осадков: 75%").assertIsDisplayed()
        compose.onNodeWithText("Дождь: можно не поливать растения").assertIsDisplayed()
    }
}
