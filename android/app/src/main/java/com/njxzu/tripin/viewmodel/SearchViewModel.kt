package com.njxzu.tripin.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.njxzu.tripin.core.agent.AgentService
import com.njxzu.tripin.core.agent.TripAgentOrchestrator
import com.njxzu.tripin.core.firebase.FirestoreService
import com.njxzu.tripin.core.friendlyMessage
import com.njxzu.tripin.core.ml.DurationEstimatorService
import com.njxzu.tripin.core.ml.MLRecommender
import com.njxzu.tripin.core.network.DistanceService
import com.njxzu.tripin.core.network.PlacesService
import com.njxzu.tripin.core.network.WeatherService
import com.njxzu.tripin.core.util.clock
import com.njxzu.tripin.model.Attraction
import com.njxzu.tripin.model.ItineraryDay
import com.njxzu.tripin.model.SlotType
import com.njxzu.tripin.model.TimeSlot
import com.njxzu.tripin.model.Trip
import com.njxzu.tripin.model.WeatherData
import com.njxzu.tripin.model.WeatherSummary
import com.njxzu.tripin.model.newId
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class SearchViewModel : ViewModel() {
    var city by mutableStateOf("")
        private set
    var startDate by mutableStateOf(LocalDate.now())
        private set
    var endDate by mutableStateOf(LocalDate.now())

    var budgetEnabled by mutableStateOf(false)
    var dailyBudget by mutableDoubleStateOf(200000.0)
    var currency by mutableStateOf("IDR")
    var preferences by mutableStateOf("")

    var results by mutableStateOf<List<Attraction>>(emptyList())
        private set
    var weather by mutableStateOf<WeatherData?>(null)
        private set
    var recommendedCategory by mutableStateOf<String?>(null)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var hasSearched by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    // Trip output (manual build or auto generation both flow through here).
    var isGenerating by mutableStateOf(false)
        private set
    var generationStage by mutableStateOf("")
        private set
    var generatedTrip by mutableStateOf<Trip?>(null)
    var generateError by mutableStateOf<String?>(null)
        private set

    /** Places the user picked for a manual itinerary. */
    val draft = mutableStateListOf<Attraction>()

    /** Days in the selected date range, clamped to the 1–7 the forecast/agent support. */
    val numberOfDays: Int
        get() {
            val end = if (endDate.isBefore(startDate)) startDate else endDate
            return (ChronoUnit.DAYS.between(startDate, end).toInt() + 1).coerceIn(1, 7)
        }

    fun updateCity(value: String) {
        city = value
        autoDetectCurrency()
    }

    fun updateStartDate(value: LocalDate) {
        startDate = value
        if (endDate.isBefore(value)) endDate = value
    }

    // region Manual: recommend places to pick from

    /** Weather forecast -> ML category -> Places search (for the start day). */
    fun planMyDay() {
        val trimmed = city.trim()
        if (trimmed.isEmpty()) return
        errorMessage = null
        isLoading = true
        viewModelScope.launch {
            try {
                val forecast = WeatherService.fetchForecast(trimmed, startDate.toString())
                weather = forecast
                runSearch(MLRecommender.predict(forecast))
            } catch (e: Exception) {
                weather = null
                results = emptyList()
                hasSearched = true
                errorMessage = friendlyMessage(e)
            } finally {
                isLoading = false
            }
        }
    }

    /** Used by Photo Search: searches [category] in [cityName] and shows the results. */
    fun searchAttractions(category: String, cityName: String = city) {
        city = cityName
        isLoading = true
        viewModelScope.launch {
            try {
                runSearch(category)
            } finally {
                isLoading = false
            }
        }
    }

    private suspend fun runSearch(category: String) {
        val trimmed = city.trim()
        if (trimmed.isEmpty()) {
            errorMessage = "Enter a city first, then search."
            return
        }
        recommendedCategory = category
        hasSearched = true
        errorMessage = null
        try {
            results = PlacesService.searchAttractions(category, trimmed, 10)
        } catch (e: Exception) {
            results = emptyList()
            errorMessage = friendlyMessage(e)
        }
    }

    // endregion

    /** Infers the local currency from the typed city/country (the user can still override it). */
    fun autoDetectCurrency() {
        currencyForCity(city)?.let { currency = it }
    }

    fun toggleDraft(attraction: Attraction) {
        val index = draft.indexOfFirst { it.id == attraction.id }
        if (index >= 0) draft.removeAt(index) else draft += attraction
    }

    fun inDraft(attraction: Attraction): Boolean = draft.any { it.id == attraction.id }

    /**
     * Builds a Trip from the picked places, splitting them across the date range
     * (~even per day), enriches durations + travel legs, and presents it.
     */
    fun buildManual() {
        if (draft.isEmpty()) return
        generateError = null
        isGenerating = true
        viewModelScope.launch {
            try {
                val durationEnriched = DurationEstimatorService.enrich(makeManualTrip())
                val trip = DistanceService.enrich(durationEnriched)
                draft.clear()
                generatedTrip = trip
            } finally {
                isGenerating = false
            }
        }
    }

    // region Auto: agent generation

    fun autoPlan(userId: String) {
        val trimmed = city.trim()
        if (trimmed.isEmpty()) return
        generateError = null
        isGenerating = true
        generationStage = ""

        val start = startDate.toString()
        val budget = if (budgetEnabled) dailyBudget else 0.0

        viewModelScope.launch {
            try {
                generatedTrip = try {
                    // Primary: multi-agent pipeline (Planner → Budget → Critic).
                    var trip = TripAgentOrchestrator.generate(
                        city = trimmed, startDate = start, numberOfDays = numberOfDays,
                        dailyBudget = budget, currency = currency, preferences = preferences,
                        onStage = { generationStage = it },
                    )
                    trip = DurationEstimatorService.enrich(trip)
                    trip = DistanceService.enrich(trip)
                    runCatching { FirestoreService.saveTrip(trip, userId) }
                    trip
                } catch (e: Exception) {
                    // Fallback: the single-agent tool-calling generator.
                    AgentService.generateTrip(
                        city = trimmed, startDate = start, numberOfDays = numberOfDays,
                        dailyBudget = budget, currency = currency,
                        preferences = preferences, userId = userId,
                    )
                }
            } catch (e: Exception) {
                generateError = friendlyMessage(e, "Could not build your trip. Please try again.")
            } finally {
                isGenerating = false
                generationStage = ""
            }
        }
    }

    // endregion

    // region Manual trip assembly

    private fun makeManualTrip(): Trip {
        val days = numberOfDays
        val chunks = distribute(draft.toList(), days)
        val summary = weatherSummary()
        val itineraryDays = (0 until days).map { i ->
            ItineraryDay(
                id = newId(),
                date = startDate.plusDays(i.toLong()).toString(),
                city = city,
                weather = summary,
                slots = makeSlots(chunks[i]),
                packingList = emptyList(),
                totalEstimatedCost = "Varies",
                createdAt = System.currentTimeMillis(),
            )
        }
        return Trip(
            id = newId(), city = city, startDate = startDate.toString(), numberOfDays = days,
            dailyBudget = if (budgetEnabled) dailyBudget else 0.0, currency = currency,
            totalTripCost = "Varies", days = itineraryDays,
        )
    }

    private fun makeSlots(attractions: List<Attraction>): List<TimeSlot> {
        var minutes = 9 * 60
        return attractions.map { a ->
            TimeSlot(
                time = clock(minutes), endTime = clock(minutes + 120), type = SlotType.ATTRACTION,
                title = a.name, description = a.description, location = a.address,
                estimatedCost = a.estimatedCost, tip = "", durationMinutes = 120,
                latitude = a.latitude.takeIf { a.hasCoordinate }, longitude = a.longitude.takeIf { a.hasCoordinate },
            ).also { minutes += 120 }
        }
    }

    private fun distribute(items: List<Attraction>, n: Int): List<List<Attraction>> {
        val count = maxOf(1, n)
        val result = List(count) { mutableListOf<Attraction>() }
        items.forEachIndexed { i, item -> result[i % count] += item }
        return result
    }

    fun weatherSummary() = WeatherSummary(
        condition = weather?.condition.orEmpty(),
        temperature = weather?.temperature ?: 0.0,
        uvIndex = weather?.uvIndex ?: 0,
        recommendation = recommendedCategory.orEmpty(),
    )

    // endregion

    companion object {
        val currencies = listOf(
            "IDR", "USD", "EUR", "GBP", "SGD", "MYR", "THB", "JPY", "CNY",
            "AUD", "NZD", "KRW", "INR", "HKD", "AED", "VND", "PHP", "CAD", "CHF",
        )

        fun currencyForCity(raw: String): String? {
            val q = raw.lowercase()
            if (q.length < 2) return null
            return cityCurrencyTable.firstOrNull { (keywords, _) -> keywords.any { q.contains(it) } }?.second
        }

        private val cityCurrencyTable: List<Pair<List<String>, String>> = listOf(
            listOf("hong kong", "hongkong") to "HKD",
            listOf("indonesia", "jakarta", "bali", "bandung", "surabaya", "yogyakarta", "ubud") to "IDR",
            listOf("japan", "tokyo", "osaka", "kyoto", "nagoya", "sapporo", "hokkaido") to "JPY",
            listOf("china", "shanghai", "beijing", "shenzhen", "guangzhou", "chengdu", "xian") to "CNY",
            listOf("singapore") to "SGD",
            listOf("malaysia", "kuala lumpur", "penang", "johor", "langkawi") to "MYR",
            listOf("thailand", "bangkok", "phuket", "chiang mai", "pattaya") to "THB",
            listOf("vietnam", "hanoi", "ho chi minh", "saigon", "da nang") to "VND",
            listOf("philippines", "manila", "cebu", "boracay") to "PHP",
            listOf("south korea", "korea", "seoul", "busan") to "KRW",
            listOf("india", "delhi", "mumbai", "bangalore", "jaipur", "goa") to "INR",
            listOf("united arab emirates", "uae", "dubai", "abu dhabi") to "AED",
            listOf("australia", "sydney", "melbourne", "brisbane", "perth", "gold coast") to "AUD",
            listOf("new zealand", "auckland", "wellington", "queenstown") to "NZD",
            listOf("united kingdom", "england", "london", "manchester", "edinburgh", "scotland") to "GBP",
            listOf("canada", "toronto", "vancouver", "montreal", "banff") to "CAD",
            listOf("switzerland", "zurich", "geneva", "interlaken") to "CHF",
            listOf(
                "united states", "usa", "new york", "los angeles", "san francisco", "chicago",
                "miami", "las vegas", "seattle", "boston", "hawaii", "honolulu", "orlando",
            ) to "USD",
            listOf(
                "france", "paris", "nice", "lyon", "germany", "berlin", "munich", "spain", "madrid",
                "barcelona", "italy", "rome", "milan", "venice", "florence", "netherlands", "amsterdam",
                "portugal", "lisbon", "porto", "greece", "athens", "santorini", "ireland", "dublin",
                "austria", "vienna", "belgium", "brussels", "euro",
            ) to "EUR",
        )
    }
}
