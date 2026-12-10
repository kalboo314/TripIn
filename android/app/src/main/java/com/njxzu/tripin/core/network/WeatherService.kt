package com.njxzu.tripin.core.network

import com.njxzu.tripin.config.Config
import com.njxzu.tripin.core.WeatherErrors
import com.njxzu.tripin.model.WeatherData
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

object WeatherService {
    private const val BASE_URL = "https://api.openweathermap.org/data/2.5/forecast"

    /** In-memory cache keyed by "city|date". */
    private val cache = ConcurrentHashMap<String, WeatherData>()

    /** In-memory cache for multi-day forecasts keyed by "city_days". */
    private val multiDayCache = ConcurrentHashMap<String, List<WeatherData>>()

    /** `date` is expected as "yyyy-MM-dd". */
    suspend fun fetchForecast(city: String, date: String): WeatherData {
        val key = "${city.lowercase()}|$date"
        cache[key]?.let { return it }

        val decoded = fetchRaw(city)
        val list = decoded.list
        val entry = selectEntry(list, date) ?: throw WeatherErrors.decoding
        val cityName = decoded.cityName.ifEmpty { city }
        val weather = makeWeatherData(entry, cityName, date, lookupCity = city)
        cache[key] = weather
        return weather
    }

    /**
     * Strategy 1: ONE API call returns up to 5 days of forecast; we parse it
     * into one WeatherData per day (midday reading). Cached per "city_days".
     * If the API covers fewer days than requested, the last day is repeated.
     */
    suspend fun fetchMultiDayForecast(city: String, days: Int): List<WeatherData> {
        val clampedDays = days.coerceIn(1, 7)
        val key = "${city.lowercase()}_$clampedDays"
        multiDayCache[key]?.let { return it }

        val decoded = fetchRaw(city)

        // Group 3-hour entries by calendar day, preserving order.
        val byDate = LinkedHashMap<String, MutableList<OwmEntry>>()
        for (entry in decoded.list) {
            byDate.getOrPut(entry.dtTxt.take(10)) { mutableListOf() }.add(entry)
        }

        val cityName = decoded.cityName.ifEmpty { city }
        val result = mutableListOf<WeatherData>()
        for ((day, entries) in byDate.entries.take(clampedDays)) {
            val entry = entries.minByOrNull { distanceToNoon(it.dtTxt) } ?: entries.first()
            result += makeWeatherData(entry, cityName, day, lookupCity = cityName)
        }

        // Pad out to the requested number of days (free API only covers ~5).
        result.lastOrNull()?.let { last -> while (result.size < clampedDays) result += last }
        if (result.isEmpty()) throw WeatherErrors.decoding

        multiDayCache[key] = result
        return result
    }

    // region Networking + decoding

    private class OwmEntry(
        val dtTxt: String, val temp: Double, val humidity: Double,
        val windSpeed: Double, val main: String, val pop: Double,
    )

    private class OwmResponse(val list: List<OwmEntry>, val cityName: String)

    private suspend fun fetchRaw(city: String): OwmResponse {
        val url: HttpUrl = BASE_URL.toHttpUrl().newBuilder()
            .addQueryParameter("q", city)
            .addQueryParameter("appid", Config.weatherKey)
            .addQueryParameter("units", "metric")
            .build()

        val result = try {
            Http.get(url)
        } catch (e: IOException) {
            throw WeatherErrors.network
        }
        if (result.code == 404) throw WeatherErrors.cityNotFound
        if (!result.isSuccess) throw WeatherErrors.network

        return try {
            val root = AppJson.parseToJsonElement(result.body) as JsonObject
            val entries = root.arr("list")!!.map { el ->
                val o = el as JsonObject
                OwmEntry(
                    dtTxt = o.str("dt_txt")!!,
                    temp = o.obj("main")!!.dbl("temp")!!,
                    humidity = o.obj("main")!!.dbl("humidity")!!,
                    windSpeed = o.obj("wind")!!.dbl("speed")!!,
                    main = o.arr("weather")?.firstOrNull()?.asObject()?.str("main").orEmpty(),
                    pop = o.dbl("pop") ?: 0.0,
                )
            }
            OwmResponse(entries, root.obj("city")?.str("name").orEmpty())
        } catch (e: Exception) {
            throw WeatherErrors.decoding
        }
    }

    // endregion

    private fun makeWeatherData(entry: OwmEntry, city: String, dateString: String, lookupCity: String): WeatherData {
        val condition = mapCondition(entry.main)
        val month = monthIndex(dateString)
        return WeatherData(
            city = city,
            temperature = entry.temp,
            humidity = entry.humidity,
            windSpeed = entry.windSpeed,
            precipitation = entry.pop * 100,   // pop is a 0...1 probability -> percent
            uvIndex = estimateUVIndex(condition, month),
            condition = condition,
            season = season(month),
            location = locationType(lookupCity),
        )
    }

    /**
     * Picks the forecast slot on the requested day closest to midday;
     * falls back to the nearest available slot if the date is out of range.
     */
    private fun selectEntry(list: List<OwmEntry>, date: String): OwmEntry? {
        val sameDay = list.filter { it.dtTxt.startsWith(date) }
        val pool = sameDay.ifEmpty { list }
        return pool.minByOrNull { distanceToNoon(it.dtTxt) }
    }

    /** dtTxt format: "2025-07-15 12:00:00". */
    private fun distanceToNoon(dtTxt: String): Int = abs((dtTxt.drop(11).take(2).toIntOrNull() ?: 0) - 12)

    internal fun mapCondition(rawMain: String): String = when (rawMain.lowercase()) {
        "clear" -> "Sunny"
        "rain", "drizzle", "thunderstorm" -> "Rainy"
        "snow" -> "Snowy"
        else -> "Cloudy"
    }

    private fun monthIndex(date: String): Int =
        if (date.length >= 7) date.substring(5, 7).toIntOrNull() ?: LocalDate.now().monthValue
        else LocalDate.now().monthValue

    internal fun season(month: Int): String = when (month) {
        in 3..5 -> "Spring"
        in 6..8 -> "Summer"
        in 9..11 -> "Autumn"
        else -> "Winter"
    }

    /** The /forecast endpoint doesn't return UV, so we estimate from season + sky. */
    private fun estimateUVIndex(condition: String, month: Int): Int {
        val summer = month in 5..9
        return when (condition) {
            "Sunny" -> if (summer) 9 else 5
            "Cloudy" -> if (summer) 5 else 3
            "Rainy" -> 2
            "Snowy" -> 1
            else -> 3
        }
    }

    private val coastal = setOf(
        "bali", "sydney", "miami", "barcelona", "rio de janeiro", "cape town",
        "mumbai", "penang", "da nang", "phuket", "nice", "honolulu",
        "lisbon", "dubai", "singapore",
    )
    private val mountain = setOf(
        "denver", "zurich", "kathmandu", "cusco", "interlaken", "aspen",
        "banff", "queenstown", "chamonix", "innsbruck", "bandung", "genting",
    )

    internal fun locationType(city: String): String {
        val key = city.lowercase()
        return when {
            key in coastal -> "coastal"
            key in mountain -> "mountain"
            else -> "inland"
        }
    }
}
