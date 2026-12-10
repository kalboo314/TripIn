package com.njxzu.tripin.core.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** OpenAI-compatible tool (function) schemas sent to DeepSeek. */
object AgentTools {

    /** Names used in both the schema and the executor switch. */
    enum class Name(val raw: String) {
        GET_WEATHER_FORECAST("get_weather_forecast"),
        SEARCH_ATTRACTIONS("search_attractions"),
        GET_ATTRACTION_DETAIL("get_attraction_detail"),
        RUN_ML_RECOMMENDATION("run_ml_recommendation"),
        GET_PACKING_TIPS("get_packing_tips");

        companion object {
            fun fromRaw(raw: String) = entries.firstOrNull { it.raw == raw }
        }
    }

    private fun prop(type: String, description: String? = null) = buildJsonObject {
        put("type", type)
        description?.let { put("description", it) }
    }

    private fun function(
        name: Name,
        description: String,
        properties: Map<String, JsonObject>,
        required: List<String>,
    ) = buildJsonObject {
        put("type", "function")
        putJsonObject("function") {
            put("name", name.raw)
            put("description", description)
            putJsonObject("parameters") {
                put("type", "object")
                put("properties", JsonObject(properties))
                putJsonArray("required") { required.forEach { add(it) } }
            }
        }
    }

    /** Full `tools` array for the chat completions request body. */
    val definitions: JsonArray = buildJsonArray {
        add(function(
            Name.GET_WEATHER_FORECAST,
            "Get the weather forecast for a city on a specific date. Call this first.",
            mapOf(
                "city" to prop("string", "City name, e.g. \"Bali\"."),
                "date" to prop("string", "Date in yyyy-MM-dd format."),
            ),
            listOf("city", "date"),
        ))
        add(function(
            Name.RUN_ML_RECOMMENDATION,
            "Run the on-device ML model to recommend an attraction category from the weather. " +
                "Pass the weather values returned by get_weather_forecast.",
            mapOf(
                "temperature" to prop("number"),
                "humidity" to prop("number"),
                "windSpeed" to prop("number"),
                "precipitation" to prop("number"),
                "uvIndex" to prop("integer"),
                "condition" to prop("string", "Sunny, Cloudy, Rainy or Snowy."),
                "season" to prop("string"),
                "location" to prop("string", "coastal, inland or mountain."),
            ),
            listOf("temperature", "condition", "season", "location"),
        ))
        add(function(
            Name.SEARCH_ATTRACTIONS,
            "Search for attractions of a given category in a city.",
            mapOf(
                "category" to prop("string", "Attraction category from the ML recommendation."),
                "city" to prop("string"),
                "limit" to prop("integer", "Max number of results (1-10)."),
            ),
            listOf("category", "city", "limit"),
        ))
        add(function(
            Name.GET_ATTRACTION_DETAIL,
            "Get detailed information about one attraction by its placeId. Call up to 4 times for different places.",
            mapOf("placeId" to prop("string", "The placeId returned by search_attractions.")),
            listOf("placeId"),
        ))
        add(function(
            Name.GET_PACKING_TIPS,
            "Get a packing list and travel tips for the given weather. Call this last.",
            mapOf("condition" to prop("string"), "temperature" to prop("number")),
            listOf("condition", "temperature"),
        ))
    }

    /** Tool set for the multi-day generator: weather is pre-fetched (Strategy 1), so it's excluded. */
    val tripToolDefinitions: JsonArray = JsonArray(
        definitions.filter {
            ((it as JsonObject)["function"] as JsonObject)["name"].toString().trim('"') != Name.GET_WEATHER_FORECAST.raw
        },
    )
}
