package com.njxzu.tripin.core.ml

import android.util.Log
import com.njxzu.tripin.TripInApp
import com.njxzu.tripin.model.WeatherData

/** Predicts the best attraction category for the weather (port of the TravelRecommender CoreML model). */
object MLRecommender {
    private val model: TreeEnsembleClassifier? by lazy {
        runCatching {
            val json = TripInApp.instance.assets.open("ml/travel_recommender.json").bufferedReader().use { it.readText() }
            TreeEnsembleClassifier.fromJson(json)
        }.onFailure { Log.e("MLRecommender", "Failed to load model", it) }.getOrNull()
    }

    /** Returns "outdoor" if the model is unavailable or prediction fails. */
    fun predict(weather: WeatherData): String {
        val m = model ?: return "outdoor"
        return runCatching { m.predict(inputs(weather)).label }.getOrDefault("outdoor")
    }

    fun inputs(weather: WeatherData): Map<String, Any> = mapOf(
        "Temperature" to weather.temperature,
        "Humidity" to weather.humidity,
        "WindSpeed" to weather.windSpeed,
        "Precipitation" to weather.precipitation,
        "UVIndex" to weather.uvIndex.toDouble(),
        "WeatherType" to weather.condition,
        "Season" to weather.season,
        "Location" to weather.location,
    )
}
