package com.example.project.weather

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.project.weather.data.ForecastRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WeatherViewModelRetryTest {
    @Test
    fun retryCancelsOldRequestAndKeepsTheLatestResult() = runBlocking {
        val oldForecast = forecast("2026-12-03", "Старый прогноз")
        val latestForecast = forecast("2026-12-04", "Новый прогноз")
        val repository = SupersededRequestRepository(latestForecast)
        val viewModel = WeatherViewModel(repository)

        withTimeout(5_000) { repository.started.receive() }
        viewModel.retry()
        withTimeout(5_000) { repository.started.receive() }
        withTimeout(5_000) { viewModel.uiState.first { it is WeatherUiState.Success } }
        repository.releaseFirst.complete(listOf(oldForecast))
        withTimeout(5_000) { repository.firstRequestReturned.await() }

        assertEquals(WeatherUiState.Success(listOf(latestForecast)), viewModel.uiState.value)
    }
}

private class SupersededRequestRepository(
    private val secondForecast: DayForecast,
) : ForecastRepository {
    val started = Channel<Unit>(Channel.UNLIMITED)
    val releaseFirst = CompletableDeferred<List<DayForecast>>()
    val firstRequestReturned = CompletableDeferred<Unit>()
    private var calls = 0

    override suspend fun loadForecast(): List<DayForecast> {
        calls += 1
        started.send(Unit)
        return if (calls == 1) {
            try {
                withContext(NonCancellable) { releaseFirst.await() }
            } finally {
                firstRequestReturned.complete(Unit)
            }
        } else {
            listOf(secondForecast)
        }
    }
}

private fun forecast(date: String, label: String) = DayForecast(
    date = date,
    dayName = "среда",
    label = label,
    iconUrl = "",
    minTemp = 1,
    maxTemp = 5,
    rainChance = 0,
    weatherCode = 0,
    choreTip = null,
)
