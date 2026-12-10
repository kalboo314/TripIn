package com.njxzu.tripin.core.agent

import android.util.Log
import com.njxzu.tripin.config.Config
import com.njxzu.tripin.core.AgentErrors
import com.njxzu.tripin.core.UserFacingException
import com.njxzu.tripin.core.firebase.FirestoreService
import com.njxzu.tripin.core.ml.DurationEstimatorService
import com.njxzu.tripin.core.ml.MLRecommender
import com.njxzu.tripin.core.network.AppJson
import com.njxzu.tripin.core.network.DistanceService
import com.njxzu.tripin.core.network.Http
import com.njxzu.tripin.core.network.PlacesService
import com.njxzu.tripin.core.network.WeatherService
import com.njxzu.tripin.core.network.arr
import com.njxzu.tripin.core.network.asObject
import com.njxzu.tripin.core.network.number
import com.njxzu.tripin.core.network.obj
import com.njxzu.tripin.core.network.str
import com.njxzu.tripin.model.Attraction
import com.njxzu.tripin.model.AttractionTips
import com.njxzu.tripin.model.ItineraryDay
import com.njxzu.tripin.model.TimeSlot
import com.njxzu.tripin.model.Trip
import com.njxzu.tripin.model.WeatherData
import com.njxzu.tripin.model.WeatherSummary
import com.njxzu.tripin.model.newId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.time.LocalDate

data class DeepSeekToolCall(val id: String, val name: String, val arguments: JsonObject)

data class DeepSeekResponse(
    val finishReason: String,          // "stop" | "tool_calls"
    val content: String,
    val toolCalls: List<DeepSeekToolCall>,
)

/** DeepSeek (`deepseek-chat`) travel agent with tool calling. Port of the iOS AgentService. */
object AgentService {
    private const val TAG = "Agent"
    private const val BASE_URL = "https://api.deepseek.com/v1/chat/completions"
    private const val MODEL = "deepseek-chat"

    // The model often issues one tool call per round-trip, so a strict 8 isn't
    // enough even for compliant behaviour (≈9 needed). 12 keeps the loop bounded
    // while tolerating the model's pacing; redundant calls are curbed via the prompt.
    private const val MAX_ITERATIONS = 12
    private const val MAX_DETAIL_CALLS = 4
    private const val TARGET_DETAIL_SLOTS = 3

    private val _status = MutableStateFlow("")
    /** Human-readable progress shown in the chat UI. */
    val status: StateFlow<String> = _status.asStateFlow()

    private var detailCallCount = 0
    /** Detail-call cap for the current run (4 for chat, up to 8 for multi-day trips). */
    private var detailCap = MAX_DETAIL_CALLS
    /**
     * Basic attraction info seen via search_attractions, used to reuse data
     * once the detail cap is hit (Strategy 3) instead of more API calls.
     */
    private val seenAttractions = mutableMapOf<String, Attraction>()

    private val systemPrompt = """
        You are a travel planning assistant. You MUST call tools in this exact order before responding:
        1. get_weather_forecast
        2. run_ml_recommendation
        3. search_attractions
        4. get_attraction_detail (call this up to 4 times for different places)
        5. get_packing_tips
        Never skip any tool. Never answer without calling all tools first.
        Call each tool the minimum number of times: call search_attractions EXACTLY ONCE, and never repeat get_weather_forecast, run_ml_recommendation or search_attractions. Immediately after get_packing_tips, output the final JSON — do not call any more tools.
        Return the final result as a single JSON object only, no extra text, no markdown backticks. The JSON must match this shape:
        {"date":"yyyy-MM-dd","city":"...","weather":{"condition":"...","temperature":0.0,"uvIndex":0,"recommendation":"..."},"slots":[{"time":"08:00","endTime":"10:00","type":"attraction|meal|travel|rest","title":"...","description":"...","location":"...","estimatedCost":"...","tip":"...","durationMinutes":0}],"packingList":["..."],"totalEstimatedCost":"..."}
    """.trimIndent()

    /**
     * Runs the agent loop and returns the assembled itinerary.
     *
     * The tool order is driven deterministically via a forced `tool_choice` for
     * each step (deepseek-chat doesn't reliably self-sequence with "auto" — it
     * issues redundant calls). Once all tools have run we force `tool_choice:
     * "none"` so the model must emit the final JSON.
     */
    suspend fun planTrip(userMessage: String): ItineraryDay {
        detailCallCount = 0
        detailCap = MAX_DETAIL_CALLS
        seenAttractions.clear()
        var weatherDone = false
        var mlDone = false
        var searchDone = false
        var packingDone = false
        var detailsDone = 0

        val messages = mutableListOf(message("system", systemPrompt), message("user", userMessage))
        var didRetryJSON = false
        var iterations = 0

        while (iterations < MAX_ITERATIONS) {
            iterations++

            val choice = nextToolChoice(weatherDone, mlDone, searchDone, detailsDone, packingDone)
            val forcingFinal = (choice as? JsonPrimitive)?.content == "none"
            val response = callDeepSeek(messages, choice, AgentTools.definitions)

            if (!forcingFinal && response.toolCalls.isNotEmpty()) {
                messages += assistantMessage(response)
                for (toolCall in response.toolCalls) {
                    val result = executeTool(toolCall.name, toolCall.arguments)
                    messages += toolResultMessage(toolCall.id, result)
                    when (AgentTools.Name.fromRaw(toolCall.name)) {
                        AgentTools.Name.GET_WEATHER_FORECAST -> weatherDone = true
                        AgentTools.Name.RUN_ML_RECOMMENDATION -> mlDone = true
                        AgentTools.Name.SEARCH_ATTRACTIONS -> searchDone = true
                        AgentTools.Name.GET_ATTRACTION_DETAIL -> detailsDone++
                        AgentTools.Name.GET_PACKING_TIPS -> packingDone = true
                        null -> Unit
                    }
                }
                continue
            }

            _status.value = "Building your itinerary..."
            try {
                return parseItinerary(response.content)
            } catch (e: Exception) {
                if (!didRetryJSON) {
                    didRetryJSON = true
                    messages += message("user", "Return valid JSON only, no markdown, no explanation.")
                    continue
                }
                throw AgentErrors.malformedJSON
            }
        }
        throw AgentErrors.maxIterationsExceeded
    }

    /** Forces the next required tool in order; returns "none" to force the final answer. */
    private fun nextToolChoice(
        weatherDone: Boolean, mlDone: Boolean, searchDone: Boolean, detailsDone: Int, packingDone: Boolean,
    ): JsonElement {
        fun force(name: AgentTools.Name) = buildJsonObject {
            put("type", "function")
            putJsonObject("function") { put("name", name.raw) }
        }
        return when {
            !weatherDone -> force(AgentTools.Name.GET_WEATHER_FORECAST)
            !mlDone -> force(AgentTools.Name.RUN_ML_RECOMMENDATION)
            !searchDone -> force(AgentTools.Name.SEARCH_ATTRACTIONS)
            detailsDone < TARGET_DETAIL_SLOTS -> force(AgentTools.Name.GET_ATTRACTION_DETAIL)
            !packingDone -> force(AgentTools.Name.GET_PACKING_TIPS)
            else -> JsonPrimitive("none")
        }
    }

    // region Multi-day trip generator

    private val tripSystemPrompt = """
        You are a travel planning assistant for TripIn. You build complete multi-day itineraries using PRE-FETCHED weather data and a LIMITED set of tool calls.

        You will receive in the user message: city, startDate, numberOfDays, dailyBudget, currency, and weatherByDay (an array of weather, one entry per day, ALREADY FETCHED — never request weather).

        For EACH day, using its weatherByDay entry:
        1. Call run_ml_recommendation with that day's weather to get a category.
        2. Call search_attractions(category, city, limit=8). If you already searched that exact category+city earlier, reuse those results — do not call it again.
        3. Select 3 to 4 attractions for that day, and you may add one meal stop (type "meal") between them — aim for a full, varied day.
        4. Call get_attraction_detail ONLY for attractions not yet detailed, AND only while you are under the detail-call limit you have been given. Once the limit is reached, use the basic info already returned by search_attractions for the remaining places.
        5. Call get_packing_tips for that day's weather.

        Budget rules: the sum of estimatedCost in a day must not exceed dailyBudget (in the given currency); reserve ~30% of dailyBudget for meals; if over budget, swap to a cheaper or free attraction; prioritize free/low-cost attractions when the daily budget is tight.
        Variety rules: never repeat the same attraction title on consecutive days; rotate categories across days (beach, outdoor, nature, cultural, indoor).
        Preference rules: STRICTLY respect the user's stated preferences/restrictions — e.g. dietary (only suggest halal / vegetarian / kosher / etc. food when requested), pace (avoid strenuous or tiring activities for a relaxed trip), accessibility, or interests. If the budget is "no strict limit", keep costs sensible without forcing the cheapest options.

        Output ONLY valid JSON (no markdown, no explanation) matching:
        {"trip":{"city":"","startDate":"YYYY-MM-DD","numberOfDays":0,"dailyBudget":0,"currency":"IDR","totalTripCost":""},"days":[{"dayNumber":0,"date":"YYYY-MM-DD","weather":{"condition":"","temperature":0,"uvIndex":0,"recommendation":""},"slots":[{"time":"08:00","endTime":"10:00","type":"attraction","title":"","description":"","location":"","estimatedCost":"","tip":"","durationMinutes":0}],"packingList":[""],"dayTotalCost":""}]}

        Before responding verify: days.length == numberOfDays; each dayTotalCost <= dailyBudget; totalTripCost == sum of dayTotalCost; no consecutive-day attraction repeats; valid JSON with no trailing commas.
    """.trimIndent()

    /**
     * Generates a multi-day Trip. Strategy 4: returns a <24h cached trip if one exists
     * (zero API calls). Otherwise pre-fetches all weather (Strategy 1), runs the loop
     * with the reduced tool set, auto-saves the result, and returns it.
     */
    suspend fun generateTrip(
        city: String, startDate: String, numberOfDays: Int,
        dailyBudget: Double, currency: String,
        preferences: String = "", userId: String,
    ): Trip {
        val days = numberOfDays.coerceIn(1, 7)
        val prefs = preferences.trim()

        // Strategy 4 — local cache (skip when preferences are set, since those
        // aren't part of the cache key and would otherwise collide).
        if (prefs.isEmpty()) {
            val cached = runCatching {
                FirestoreService.fetchCachedTrip(city, startDate, days, dailyBudget, currency, userId)
            }.getOrNull()
            if (cached != null) {
                Log.d(TAG, "cache hit — 0 API calls for $days-day $city trip")
                // Re-apply ML durations so a changed travel pace is reflected.
                return DurationEstimatorService.enrich(cached)
            }
        }

        detailCallCount = 0
        detailCap = (days * 2).coerceIn(4, 8)   // detail a few per day; rest reuse search info
        seenAttractions.clear()

        // Strategy 1 — one weather call for all days.
        _status.value = "Checking weather forecast..."
        val weatherByDay = WeatherService.fetchMultiDayForecast(city, days)

        val budgetLine = if (dailyBudget > 0) "$dailyBudget $currency per day" else "no strict limit"
        val userMessage = """
            Plan a $days-day trip.
            city: $city
            startDate: $startDate
            numberOfDays: $days
            dailyBudget: $budgetLine
            currency: $currency
            preferences/restrictions (MUST respect): ${prefs.ifEmpty { "none" }}
            weatherByDay (already fetched, do not request weather): ${weatherContext(weatherByDay, startDate)}
            All costs are in $currency; use $currency in every estimatedCost, dayTotalCost, and totalTripCost.
        """.trimIndent()

        val messages = mutableListOf(message("system", tripSystemPrompt), message("user", userMessage))
        val maxIter = minOf(days * 4 + 4, 20)
        var iterations = 0
        var toolCalls = 0
        var didRetryJSON = false

        while (iterations < maxIter) {
            iterations++
            val response = callDeepSeek(messages, JsonPrimitive("auto"), AgentTools.tripToolDefinitions)

            if (response.finishReason == "tool_calls" && response.toolCalls.isNotEmpty()) {
                messages += assistantMessage(response)
                for (toolCall in response.toolCalls) {
                    toolCalls++
                    val result = executeTool(toolCall.name, toolCall.arguments)
                    messages += toolResultMessage(toolCall.id, result)
                }
                continue
            }

            _status.value = "Building your itinerary..."
            val trip = try {
                parseTrip(response.content)
            } catch (e: Exception) {
                if (!didRetryJSON) {
                    didRetryJSON = true
                    messages += message("user", "Return valid JSON only, no markdown, matching the required shape.")
                    continue
                }
                throw AgentErrors.malformedJSON
            }
            var enriched = DurationEstimatorService.enrich(trip)   // ML-predicted durations
            enriched = DistanceService.enrich(enriched)            // bake in travel legs
            Log.d(TAG, "$days-day trip built — $toolCalls tool calls, $iterations iterations, $detailCallCount detail calls")
            runCatching { FirestoreService.saveTrip(enriched, userId) }   // populate cache
            return enriched
        }

        Log.d(TAG, "hit maxIterations ($maxIter) with $toolCalls tool calls")
        throw AgentErrors.maxIterationsExceeded
    }

    private fun weatherContext(weatherByDay: List<WeatherData>, startDate: String): String {
        val start = runCatching { LocalDate.parse(startDate) }.getOrNull()
        return buildJsonArray {
            weatherByDay.forEachIndexed { index, w ->
                addJsonObject {
                    put("dayNumber", index + 1)
                    put("date", start?.plusDays(index.toLong())?.toString() ?: startDate)
                    put("condition", w.condition)
                    put("temperature", w.temperature)
                    put("uvIndex", w.uvIndex)
                    put("humidity", w.humidity)
                    put("windSpeed", w.windSpeed)
                    put("precipitation", w.precipitation)
                    put("season", w.season)
                    put("location", w.location)
                }
            }
        }.toString()
    }

    // endregion

    // region Single-shot AI tips (no tools)

    /** One DeepSeek call returning what to wear / bring / best time to visit. */
    suspend fun attractionTips(attraction: Attraction): AttractionTips {
        val prompt = """
            Give concise travel tips for visiting "${attraction.name}" (${attraction.category}) at ${attraction.address}.
            Return ONLY a JSON object, no markdown:
            {"wear":"...","bring":"...","bestTime":"..."}
            Each value is one short, practical sentence.
        """.trimIndent()
        val content = simpleCompletion(listOf(message("user", prompt)))
        return try {
            AppJson.decodeFromString<StrictTips>(extractJsonObject(content)).let {
                AttractionTips(wear = it.wear, bring = it.bring, bestTime = it.bestTime)
            }
        } catch (e: Exception) {
            throw AgentErrors.malformedJSON
        }
    }

    @Serializable
    private data class StrictTips(val wear: String, val bring: String, val bestTime: String)

    private suspend fun simpleCompletion(messages: List<JsonObject>): String {
        val body = buildJsonObject {
            put("model", MODEL)
            put("messages", JsonArray(messages))
        }
        val json = post(body)
        return json.arr("choices")?.firstOrNull()?.asObject()?.obj("message")?.str("content")
            ?: throw AgentErrors.malformedJSON
    }

    // endregion

    // region Multi-agent support

    /** One role-scoped completion (no tools) — used by the collaborating agents. */
    suspend fun runRole(system: String, user: String): String =
        simpleCompletion(listOf(message("system", system), message("user", user)))

    /** Parses a final {trip,days} JSON string into a Trip (reuses the agent parser). */
    fun parseTripJson(raw: String): Trip = parseTrip(raw)

    // endregion

    // region DeepSeek request

    private suspend fun post(body: JsonObject): JsonObject {
        val result = try {
            Http.postJson(
                BASE_URL, body.toString(),
                mapOf("Authorization" to "Bearer ${Config.deepSeekKey}"),
            )
        } catch (e: IOException) {
            throw AgentErrors.network
        }
        if (!result.isSuccess) throw AgentErrors.network
        return try {
            AppJson.parseToJsonElement(result.body) as JsonObject
        } catch (e: Exception) {
            throw AgentErrors.malformedJSON
        }
    }

    private suspend fun callDeepSeek(messages: List<JsonObject>, toolChoice: JsonElement, tools: JsonArray): DeepSeekResponse {
        val body = buildJsonObject {
            put("model", MODEL)
            put("messages", JsonArray(messages))
            put("tools", tools)
            put("tool_choice", toolChoice)
        }
        val json = post(body)
        val choice = json.arr("choices")?.firstOrNull()?.asObject() ?: throw AgentErrors.malformedJSON
        val msg = choice.obj("message") ?: throw AgentErrors.malformedJSON

        val toolCalls = msg.arr("tool_calls").orEmpty().mapNotNull { raw ->
            val o = raw.asObject() ?: return@mapNotNull null
            val id = o.str("id") ?: return@mapNotNull null
            val fn = o.obj("function") ?: return@mapNotNull null
            val name = fn.str("name") ?: return@mapNotNull null
            val args = runCatching { AppJson.parseToJsonElement(fn.str("arguments") ?: "{}") as JsonObject }
                .getOrDefault(JsonObject(emptyMap()))
            DeepSeekToolCall(id, name, args)
        }
        return DeepSeekResponse(
            finishReason = choice.str("finish_reason") ?: "stop",
            content = msg.str("content").orEmpty(),
            toolCalls = toolCalls,
        )
    }

    private fun message(role: String, content: String) = buildJsonObject {
        put("role", role)
        put("content", content)
    }

    private fun assistantMessage(response: DeepSeekResponse) = buildJsonObject {
        put("role", "assistant")
        put("content", response.content)
        putJsonArray("tool_calls") {
            response.toolCalls.forEach { tc ->
                addJsonObject {
                    put("id", tc.id)
                    put("type", "function")
                    putJsonObject("function") {
                        put("name", tc.name)
                        put("arguments", tc.arguments.toString())
                    }
                }
            }
        }
    }

    private fun toolResultMessage(id: String, content: String) = buildJsonObject {
        put("role", "tool")
        put("tool_call_id", id)
        put("content", content)
    }

    // endregion

    // region Tool execution

    private suspend fun executeTool(name: String, args: JsonObject): String =
        when (AgentTools.Name.fromRaw(name)) {
            AgentTools.Name.GET_WEATHER_FORECAST -> {
                _status.value = "Checking weather forecast..."
                runWeather(args)
            }
            AgentTools.Name.RUN_ML_RECOMMENDATION -> {
                _status.value = "Running ML recommendation..."
                runML(args)
            }
            AgentTools.Name.SEARCH_ATTRACTIONS -> {
                _status.value = "Searching attractions..."
                runSearch(args)
            }
            AgentTools.Name.GET_ATTRACTION_DETAIL -> {
                _status.value = "Getting attraction details..."
                runDetail(args)
            }
            AgentTools.Name.GET_PACKING_TIPS -> {
                _status.value = "Building your itinerary..."
                runPackingTips(args)
            }
            null -> errorJson("unknown tool $name")
        }

    private fun errorJson(message: String) = buildJsonObject { put("error", message) }.toString()

    private suspend fun runWeather(args: JsonObject): String = try {
        val w = WeatherService.fetchForecast(args.str("city").orEmpty(), args.str("date").orEmpty())
        buildJsonObject {
            put("city", w.city); put("temperature", w.temperature); put("humidity", w.humidity)
            put("windSpeed", w.windSpeed); put("precipitation", w.precipitation); put("uvIndex", w.uvIndex)
            put("condition", w.condition); put("season", w.season); put("location", w.location)
        }.toString()
    } catch (e: Exception) {
        errorJson((e as? UserFacingException)?.message ?: "weather unavailable")
    }

    private fun runML(args: JsonObject): String {
        val weather = WeatherData(
            city = args.str("city").orEmpty(),
            temperature = args.number("temperature"),
            humidity = args.number("humidity"),
            windSpeed = args.number("windSpeed"),
            precipitation = args.number("precipitation"),
            uvIndex = args.number("uvIndex").toInt(),
            condition = args.str("condition") ?: "Cloudy",
            season = args.str("season") ?: "Summer",
            location = args.str("location") ?: "inland",
        )
        return buildJsonObject { put("category", MLRecommender.predict(weather)) }.toString()
    }

    private suspend fun runSearch(args: JsonObject): String {
        val category = args.str("category") ?: "outdoor"
        val city = args.str("city").orEmpty()
        val limit = args.number("limit").toInt().let { if (it == 0) 5 else it }
        return try {
            val results = PlacesService.searchAttractions(category, city, limit)
            results.forEach { seenAttractions[it.id] = it }   // for detail-cap reuse
            buildJsonObject {
                putJsonArray("results") {
                    results.forEach { a ->
                        addJsonObject {
                            put("placeId", a.id); put("name", a.name); put("category", a.category)
                            put("address", a.address); put("rating", a.rating); put("estimatedCost", a.estimatedCost)
                        }
                    }
                }
            }.toString()
        } catch (e: Exception) {
            errorJson((e as? UserFacingException)?.message ?: "search failed")
        }
    }

    private suspend fun runDetail(args: JsonObject): String {
        val placeId = args.str("placeId").orEmpty()

        // Strategy 3: once the global cap is hit, reuse basic search info — no API call.
        if (detailCallCount >= detailCap) {
            val a = seenAttractions[placeId]
                ?: return errorJson("detail limit ($detailCap) reached; use search info")
            return buildJsonObject {
                put("name", a.name); put("category", a.category); put("description", a.description)
                put("address", a.address); put("estimatedCost", a.estimatedCost); put("rating", a.rating)
                put("latitude", a.latitude); put("longitude", a.longitude)
                put("note", "detail limit ($detailCap) reached; using search info")
            }.toString()
        }
        detailCallCount++
        return try {
            val a = PlacesService.attractionDetail(placeId)
            buildJsonObject {
                put("name", a.name); put("category", a.category); put("description", a.description)
                put("address", a.address); put("estimatedCost", a.estimatedCost)
                put("openingHours", a.openingHours); put("rating", a.rating)
                put("latitude", a.latitude); put("longitude", a.longitude)
            }.toString()
        } catch (e: Exception) {
            errorJson((e as? UserFacingException)?.message ?: "detail failed")
        }
    }

    internal fun runPackingTips(args: JsonObject): String {
        val condition = args.str("condition") ?: "Cloudy"
        val temp = args.number("temperature")

        val list = mutableListOf("comfortable walking shoes", "phone & charger", "reusable water bottle")
        list += when (condition) {
            "Rainy" -> listOf("umbrella", "light raincoat", "waterproof bag")
            "Sunny" -> listOf("sunscreen", "sunglasses", "hat")
            "Snowy" -> listOf("warm jacket", "gloves", "beanie")
            else -> listOf("light jacket")
        }
        if (temp >= 28) list += listOf("light breathable clothing", "stay hydrated")
        if (temp <= 10) list += "thermal layers"

        val tip = when {
            condition == "Rainy" -> "Plan indoor backups in case of heavy rain."
            temp >= 28 -> "Start early to avoid midday heat."
            temp <= 10 -> "Dress in layers you can remove indoors."
            else -> "Great weather for exploring on foot."
        }
        return buildJsonObject {
            putJsonArray("packingList") { list.forEach { add(it) } }
            put("tip", tip)
        }.toString()
    }

    // endregion

    // region Parsing

    @Serializable
    private data class AgentItinerary(
        val date: String,
        val city: String,
        val weather: WeatherSummary = WeatherSummary(),
        val slots: List<TimeSlot>,
        val packingList: List<String> = emptyList(),
        val totalEstimatedCost: String = "",
    )

    @Serializable
    private data class AgentTrip(val trip: Meta, val days: List<Day>) {
        @Serializable
        data class Meta(
            val city: String,
            val startDate: String,
            val numberOfDays: Int = 1,
            val dailyBudget: Double = 0.0,
            val currency: String = "IDR",
            val totalTripCost: String = "",
        )

        @Serializable
        data class Day(
            val dayNumber: Int = 0,
            val date: String,
            val weather: WeatherSummary = WeatherSummary(),
            val slots: List<TimeSlot>,
            val packingList: List<String> = emptyList(),
            val dayTotalCost: String = "",
        )
    }

    internal fun parseItinerary(raw: String): ItineraryDay {
        val decoded = try {
            AppJson.decodeFromString<AgentItinerary>(extractJsonObject(raw))
        } catch (e: Exception) {
            throw AgentErrors.malformedJSON
        }
        return ItineraryDay(
            id = newId(), date = decoded.date, city = decoded.city, weather = decoded.weather,
            slots = decoded.slots.map { it.copy(id = newId()) }, packingList = decoded.packingList,
            totalEstimatedCost = decoded.totalEstimatedCost, createdAt = System.currentTimeMillis(),
        )
    }

    internal fun parseTrip(raw: String): Trip {
        val decoded = try {
            AppJson.decodeFromString<AgentTrip>(extractJsonObject(raw))
        } catch (e: Exception) {
            throw AgentErrors.malformedJSON
        }
        val now = System.currentTimeMillis()
        val days = decoded.days.map { day ->
            ItineraryDay(
                id = newId(), date = day.date, city = decoded.trip.city, weather = day.weather,
                slots = day.slots.map { it.copy(id = newId()) }, packingList = day.packingList,
                totalEstimatedCost = day.dayTotalCost, createdAt = now,
            )
        }
        return Trip(
            id = newId(), city = decoded.trip.city, startDate = decoded.trip.startDate,
            numberOfDays = decoded.trip.numberOfDays, dailyBudget = decoded.trip.dailyBudget,
            currency = decoded.trip.currency, totalTripCost = decoded.trip.totalTripCost,
            days = days, createdAt = now,
        )
    }

    // endregion
}
