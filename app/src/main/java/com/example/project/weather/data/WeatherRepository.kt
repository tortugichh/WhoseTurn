package com.example.project.weather.data

import com.example.project.weather.DayForecast
import com.example.project.weather.ChoreTip
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.text.SimpleDateFormat
import java.text.ParsePosition
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

fun interface ForecastRepository {
    suspend fun loadForecast(): List<DayForecast>
}

class WeatherRepository(private val api: WeatherApi) : ForecastRepository {
    override suspend fun loadForecast(): List<DayForecast> {
        val daily = api.getForecast().daily ?: return emptyList()
        val dates = daily.dates.orEmpty()
        val codes = daily.weatherCodes.orEmpty()
        val highs = daily.maxTemperatures.orEmpty()
        val lows = daily.minTemperatures.orEmpty()
        val rain = daily.rainChances.orEmpty()
        val count = listOf(dates.size, codes.size, highs.size, lows.size, rain.size).minOrNull() ?: 0

        val seenDates = mutableSetOf<String>()
        return (0 until count).mapNotNull { index ->
            val date = dates[index]?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val weekday = dayName(date) ?: return@mapNotNull null
            if (!seenDates.add(date)) return@mapNotNull null

            val code = codes[index]
            DayForecast(
                date = date,
                dayName = weekday,
                label = weatherLabel(code),
                iconUrl = "https://openweathermap.org/img/wn/${iconCode(code)}@2x.png",
                minTemp = lows[index].roundToInt(),
                maxTemp = highs[index].roundToInt(),
                rainChance = rain[index],
                weatherCode = code,
                choreTip = choreTip(code, rain[index], highs[index]),
            )
        }
    }

    private fun dayName(date: String): String? {
        if (!DATE_PATTERN.matches(date)) return null

        val parser = SimpleDateFormat(DATE_FORMAT, Locale.ROOT).apply {
            isLenient = false
            timeZone = UTC
        }
        val position = ParsePosition(0)
        val parsed = parser.parse(date, position) ?: return null
        if (position.index != date.length) return null

        return SimpleDateFormat("EEEE", Locale.forLanguageTag("ru"))
            .apply { timeZone = UTC }
            .format(parsed)
    }

    private fun weatherLabel(code: Int): String = when (code) {
        0 -> "Ясно"
        1, 2 -> "Переменная облачность"
        3 -> "Облачно"
        45, 48 -> "Туман"
        in 51..57 -> "Морось"
        in 61..67, in 80..82 -> "Дождь"
        in 71..77, 85, 86 -> "Снег"
        in 95..99 -> "Гроза"
        else -> "Облачно"
    }

    private fun iconCode(code: Int): String = when (code) {
        0 -> "01d"
        1, 2 -> "02d"
        3 -> "04d"
        45, 48 -> "50d"
        in 51..57 -> "09d"
        in 61..67, in 80..82 -> "10d"
        in 71..77, 85, 86 -> "13d"
        in 95..99 -> "11d"
        else -> "03d"
    }

    private fun choreTip(code: Int, rainChance: Int, maxTemperature: Double): ChoreTip? = when {
        code in 71..77 || code == 85 || code == 86 -> ChoreTip.ClearEntrance
        rainChance >= 60 -> ChoreTip.SkipWatering
        rainChance < 20 && maxTemperature >= 10 -> ChoreTip.DoLaundry
        else -> null
    }

    companion object {
        private const val BASE_URL = "https://api.open-meteo.com/"
        private const val DATE_FORMAT = "yyyy-MM-dd"
        private val DATE_PATTERN = Regex("\\d{4}-\\d{2}-\\d{2}")
        private val UTC = TimeZone.getTimeZone("UTC")

        fun create(): WeatherRepository {
            val api = Retrofit.Builder()
                .baseUrl(BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(WeatherApi::class.java)
            return WeatherRepository(api)
        }
    }
}
