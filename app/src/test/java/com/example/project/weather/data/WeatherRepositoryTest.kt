package com.example.project.weather.data

import com.example.project.weather.ChoreTip
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class WeatherRepositoryTest {
    @Test
    fun requestsSevenDayForecastAndMapsJsonIntoDayForecasts() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "application/json")
                    .setBody(
                        """
                        {
                          "daily": {
                            "time": ["2026-12-03", "2026-12-04"],
                            "weather_code": [0, 61],
                            "temperature_2m_max": [12.8, 8.0],
                            "temperature_2m_min": [3.4, 2.0],
                            "precipitation_probability_max": [10, 75]
                          }
                        }
                        """.trimIndent(),
                    ),
            )
            val api = Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(WeatherApi::class.java)

            val days = WeatherRepository(api).loadForecast()
            val request = server.takeRequest()

            assertEquals("/v1/forecast", request.requestUrl?.encodedPath)
            assertEquals("43.24", request.requestUrl?.queryParameter("latitude"))
            assertEquals("76.89", request.requestUrl?.queryParameter("longitude"))
            assertEquals("auto", request.requestUrl?.queryParameter("timezone"))
            assertEquals("7", request.requestUrl?.queryParameter("forecast_days"))
            assertEquals(
                "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max",
                request.requestUrl?.queryParameter("daily"),
            )

            assertEquals(2, days.size)
            assertEquals("Ясно", days[0].label)
            assertEquals(3, days[0].minTemp)
            assertEquals(13, days[0].maxTemp)
            assertEquals(10, days[0].rainChance)
            assertEquals("https://openweathermap.org/img/wn/01d@2x.png", days[0].iconUrl)
            assertEquals(ChoreTip.DoLaundry, days[0].choreTip)
            assertEquals("Дождь", days[1].label)
            assertEquals(ChoreTip.SkipWatering, days[1].choreTip)
            assertTrue(days.all { it.dayName.isNotBlank() })
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun skipsInvalidDatesAndKeepsOnlyTheFirstForecastForEachDate() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "application/json")
                    .setBody(
                        """
                        {
                          "daily": {
                            "time": ["2026-12-03", "2026-02-30", "2026-12-03", "2026-12-04"],
                            "weather_code": [0, 61, 3, 71],
                            "temperature_2m_max": [10.0, 8.0, 12.0, 1.0],
                            "temperature_2m_min": [2.0, 2.0, 4.0, -4.0],
                            "precipitation_probability_max": [10, 75, 20, 0]
                          }
                        }
                        """.trimIndent(),
                    ),
            )
            val api = Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(WeatherApi::class.java)

            val days = WeatherRepository(api).loadForecast()

            assertEquals(listOf("2026-12-03", "2026-12-04"), days.map { it.date })
            assertEquals(listOf("Ясно", "Снег"), days.map { it.label })
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun skipsMissingDaysPrioritizesSnowAndRoundsTemperatures() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "application/json")
                    .setBody(
                        """
                        {
                          "daily": {
                            "time": ["2026-12-03", null, "", "2026-12-06"],
                            "weather_code": [71, 61, 0, 0],
                            "temperature_2m_max": [1.6, 8.0, 10.0, 9.7],
                            "temperature_2m_min": [-2.6, 2.0, 3.0, 1.4],
                            "precipitation_probability_max": [90, 70, 10, 10]
                          }
                        }
                        """.trimIndent(),
                    ),
            )
            val api = Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(WeatherApi::class.java)

            val days = WeatherRepository(api).loadForecast()

            assertEquals(listOf("2026-12-03", "2026-12-06"), days.map { it.date })
            assertEquals(ChoreTip.ClearEntrance, days.first().choreTip)
            assertEquals(-3, days.first().minTemp)
            assertEquals(2, days.first().maxTemp)
            assertEquals(10, days.last().maxTemp)
        } finally {
            server.shutdown()
        }
    }
}
