package com.njxzu.tripin.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString().uppercase()

data class AppUser(
    val id: String,          // Firebase UID
    val email: String,
    val displayName: String,
)

data class Attraction(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val address: String,
    val photoUrl: String,
    val estimatedCost: String,
    val openingHours: String,
    val rating: Double,
    val latitude: Double,
    val longitude: Double,
) {
    val hasCoordinate: Boolean get() = latitude != 0.0 || longitude != 0.0
}

/** Full weather payload used by the ML recommender and agent tools. */
data class WeatherData(
    val city: String,
    val temperature: Double,
    val humidity: Double,
    val windSpeed: Double,
    val precipitation: Double,
    val uvIndex: Int,
    val condition: String,   // "Sunny", "Cloudy", "Rainy", "Snowy"
    val season: String,      // "Spring", "Summer", "Autumn", "Winter"
    val location: String,    // "coastal", "inland", "mountain"
)

/** Compact weather snapshot stored on an ItineraryDay. */
@Serializable
data class WeatherSummary(
    val condition: String = "",
    val temperature: Double = 0.0,
    val uvIndex: Int = 0,
    val recommendation: String = "",
)

@Serializable
enum class SlotType {
    @SerialName("attraction") ATTRACTION,
    @SerialName("meal") MEAL,
    @SerialName("travel") TRAVEL,
    @SerialName("rest") REST;

    val raw: String get() = name.lowercase()

    companion object {
        fun fromRaw(raw: String?): SlotType =
            entries.firstOrNull { it.raw == raw?.lowercase() } ?: ATTRACTION
    }
}

@Serializable
data class TimeSlot(
    val id: String = newId(),
    val time: String = "09:00",
    val endTime: String = "",
    val type: SlotType = SlotType.ATTRACTION,
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val estimatedCost: String = "",
    val tip: String = "",
    val durationMinutes: Int = 0,
    val latitude: Double? = null,
    val longitude: Double? = null,
    // ML duration enrichment (DurationEstimator).
    val durationDisplay: String? = null,     // e.g. "2 – 3 hrs"
    val mlPredictedMinutes: Int? = null,     // raw minutes from ML prediction
) {
    val hasCoordinate: Boolean get() = latitude != null && longitude != null
}

data class ItineraryDay(
    val id: String,
    val date: String,
    val city: String,
    val weather: WeatherSummary,
    val slots: List<TimeSlot>,
    val packingList: List<String>,
    val totalEstimatedCost: String,
    val createdAt: Long,
    /** Cached travel estimate between consecutive slots (size == slots.size - 1). */
    val legEstimates: List<String>? = null,
)

/**
 * A saved trip: one or more days plus trip-level metadata. The unit stored in
 * Firestore. A single-day plan is just a Trip with `numberOfDays == 1`.
 */
data class Trip(
    val id: String = newId(),
    val city: String,
    val startDate: String,          // "yyyy-MM-dd"
    val numberOfDays: Int,
    val dailyBudget: Double,
    val currency: String = "IDR",
    val totalTripCost: String,
    val days: List<ItineraryDay>,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val isMultiDay: Boolean get() = numberOfDays > 1 || days.size > 1

    companion object {
        /** Wraps a single day (manual builder / chat result) into a 1-day trip. */
        fun singleDay(day: ItineraryDay, dailyBudget: Double = 0.0, currency: String = "IDR") = Trip(
            id = day.id, city = day.city, startDate = day.date, numberOfDays = 1,
            dailyBudget = dailyBudget, currency = currency,
            totalTripCost = day.totalEstimatedCost, days = listOf(day), createdAt = day.createdAt,
        )
    }
}

/** A single travel-diary post: a photo plus caption/place and an ML-detected scene tag. */
data class DiaryEntry(
    val id: String,
    val imageData: String,   // base64 JPEG (kept small to fit Firestore's 1 MB doc limit)
    val caption: String,
    val place: String,
    val sceneTag: String,    // ML scene category: beach / nature / cultural / outdoor
    val createdAt: Long,
)

/** A city suggestion from Google Places Autocomplete. */
data class CitySuggestion(
    val id: String,          // Google Places prediction placeId
    val cityName: String,    // "Bali"
    val fullName: String,    // "Bali, Indonesia"
)

/** Result of the single-shot AI tips prompt. */
@Serializable
data class AttractionTips(
    val wear: String = "",
    val bring: String = "",
    val bestTime: String = "",
)
