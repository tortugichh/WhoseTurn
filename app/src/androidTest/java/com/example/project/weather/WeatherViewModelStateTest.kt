package com.example.project.weather

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.project.weather.data.ForecastRepository
import com.example.project.weather.data.ForecastResponse
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class WeatherViewModelStateTest {
    @Test
    fun keepsLoadingUntilTheForecastRequestFinishes() = runBlocking {
        val reply = CompletableDeferred<List<DayForecast>>()
        val started = Channel<Unit>(Channel.UNLIMITED)
        val viewModel = WeatherViewModel(
            ForecastRepository {
                started.send(Unit)
                reply.await()
            },
        )

        withTimeout(5_000) { started.receive() }
        assertEquals(WeatherUiState.Loading, viewModel.uiState.value)

        reply.complete(listOf(forecast("2026-12-03")))
        assertEquals(
            WeatherUiState.Success(listOf(forecast("2026-12-03"))),
            withTimeout(5_000) { viewModel.uiState.first { it is WeatherUiState.Success } },
        )
    }

    @Test
    fun exposesNetworkHttpEmptyAndSuccessfulRetryStates() = runBlocking {
        val repository = ScriptedForecastRepository(
            { throw IOException("offline") },
            { throw HttpException(Response.error<ForecastResponse>(503, "unavailable".toResponseBody())) },
            { emptyList() },
            { listOf(forecast("2026-12-03")) },
        )
        val viewModel = WeatherViewModel(repository)

        assertEquals(
            WeatherUiState.Error("Не удалось загрузить прогноз"),
            withTimeout(5_000) { viewModel.uiState.first { it is WeatherUiState.Error } },
        )
        viewModel.retry()
        assertEquals(
            WeatherUiState.Error("Сервис погоды временно недоступен"),
            withTimeout(5_000) {
                viewModel.uiState.first {
                    it is WeatherUiState.Error && it.message == "Сервис погоды временно недоступен"
                }
            },
        )
        viewModel.retry()
        assertEquals(
            WeatherUiState.Empty,
            withTimeout(5_000) { viewModel.uiState.first { it == WeatherUiState.Empty } },
        )
        viewModel.retry()
        assertEquals(
            WeatherUiState.Success(listOf(forecast("2026-12-03"))),
            withTimeout(5_000) { viewModel.uiState.first { it is WeatherUiState.Success } },
        )
    }
}

private class ScriptedForecastRepository(
    vararg private val responses: suspend () -> List<DayForecast>,
) : ForecastRepository {
    private var nextResponse = 0

    override suspend fun loadForecast(): List<DayForecast> = responses[nextResponse++]()
}

private fun forecast(date: String) = DayForecast(
    date = date,
    dayName = "четверг",
    label = "Ясно",
    iconUrl = "",
    minTemp = 2,
    maxTemp = 10,
    rainChance = 0,
    weatherCode = 0,
    choreTip = ChoreTip.DoLaundry,
)
