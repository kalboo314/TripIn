package com.njxzu.tripin.core.ml

import android.util.Log
import com.njxzu.tripin.TripInApp
import com.njxzu.tripin.model.Attraction
import com.njxzu.tripin.model.SlotType
import com.njxzu.tripin.model.Trip
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

enum class AttractionSize(val raw: String) { SMALL("small"), MEDIUM("medium"), LARGE("large") }

data class PredictionResult(val hours: Double) {
    val minutes: Int get() = (hours * 60).toInt()

    val display: String
        get() = when {
            hours < 1.0 -> "~${(hours * 60).toInt()} min"
            hours < 1.5 -> "~1 hr"
            hours < 2.0 -> "1.5 – 2 hrs"
            hours < 3.0 -> "2 – 3 hrs"
            hours < 4.0 -> "3 – 4 hrs"
            hours < 5.0 -> "4 – 5 hrs"
            else -> "Half day"
        }
}

/** Visit-duration predictions (port of the DurationEstimator CoreML model). */
object DurationEstimatorService {
    /** Overridable for JVM unit tests (no Android assets there). */
    internal var modelLoader: () -> GlmRegressor? = {
        runCatching {
            val json = TripInApp.instance.assets.open("ml/duration_estimator.json").bufferedReader().use { it.readText() }
            GlmRegressor.fromJson(json)
        }.onFailure { Log.e("DurationEstimator", "Failed to load model", it) }.getOrNull()
    }
    private val model: GlmRegressor? by lazy { modelLoader() }

    fun predictDuration(
        category: String,
        rating: Double,
        crowdLevel: Int,
        userPace: UserPace,
        isWeekend: Boolean,
        season: String,
        attractionSize: AttractionSize,
    ): PredictionResult {
        val m = model ?: return fallback(category)
        return runCatching {
            val hours = m.predict(
                mapOf(
                    "attraction_category" to category,
                    "attraction_rating" to rating,
                    "crowd_level" to crowdLevel.toDouble(),
                    "user_pace" to userPace.raw,
                    "is_weekend" to if (isWeekend) 1.0 else 0.0,
                    "season" to season,
                    "attraction_size" to attractionSize.raw,
                ),
            )
            PredictionResult(hours.coerceIn(0.5, 6.0))
        }.getOrElse { fallback(category) }
    }

    /** Convenience — takes an Attraction directly. */
    fun predictDuration(attraction: Attraction, userPace: UserPace, date: LocalDate): PredictionResult {
        val weekend = isWeekend(date)
        return predictDuration(
            category = attraction.category,
            rating = attraction.rating,
            crowdLevel = estimateCrowd(attraction.rating, weekend),
            userPace = userPace,
            isWeekend = weekend,
            season = season(date),
            attractionSize = attractionSize(attraction.category),
        )
    }

    /**
     * Returns a copy of [trip] where every attraction slot has an ML-predicted
     * duration (durationMinutes + durationDisplay + mlPredictedMinutes) and a
     * recalculated endTime. Non-attraction slots are left untouched.
     */
    fun enrich(trip: Trip, pace: UserPace = PacePreferences.current): Trip {
        val days = trip.days.map { day ->
            val date = runCatching { LocalDate.parse(day.date) }.getOrElse { LocalDate.now() }
            val weekend = isWeekend(date)
            val seasonStr = season(date)
            val category = day.weather.recommendation.ifEmpty { "outdoor" }

            val slots = day.slots.map { slot ->
                if (slot.type != SlotType.ATTRACTION) return@map slot
                val result = predictDuration(
                    category = category, rating = 4.0,
                    crowdLevel = crowdLevel(slot.time), userPace = pace,
                    isWeekend = weekend, season = seasonStr, attractionSize = AttractionSize.MEDIUM,
                )
                slot.copy(
                    mlPredictedMinutes = result.minutes,
                    durationDisplay = result.display,
                    durationMinutes = result.minutes,
                    endTime = addMinutes(slot.time, result.minutes),
                )
            }
            day.copy(slots = slots)
        }
        return trip.copy(days = days)
    }

    // region Helpers

    fun season(date: LocalDate): String = when (date.monthValue) {
        12, 1, 2 -> "Winter"
        3, 4, 5 -> "Spring"
        6, 7, 8 -> "Summer"
        else -> "Autumn"
    }

    private fun isWeekend(date: LocalDate) = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY

    private val hhmm = DateTimeFormatter.ofPattern("HH:mm")

    fun addMinutes(time: String, minutes: Int): String =
        runCatching { LocalTime.parse(time, hhmm).plusMinutes(minutes.toLong()).format(hhmm) }.getOrDefault(time)

    private fun crowdLevel(time: String): Int = when (time.take(2).toIntOrNull()) {
        null -> 50
        in 7..9 -> 25
        in 10..12 -> 55
        in 13..15 -> 75
        in 16..18 -> 60
        else -> 35
    }

    private fun estimateCrowd(rating: Double, isWeekend: Boolean): Int {
        val base = if (isWeekend) 65 else 40
        val boost = ((rating - 3.0) * 10).toInt()
        return (base + boost).coerceIn(10, 100)
    }

    private fun attractionSize(category: String) = when (category) {
        "beach", "nature", "outdoor" -> AttractionSize.LARGE
        "cultural" -> AttractionSize.MEDIUM
        else -> AttractionSize.SMALL
    }

    private fun fallback(category: String): PredictionResult {
        val hours = mapOf("beach" to 3.0, "nature" to 2.5, "cultural" to 1.5, "outdoor" to 2.0, "indoor" to 1.5)
        return PredictionResult(hours[category] ?: 2.0)
    }

    // endregion
}
