package com.njxzu.tripin.core.network

import com.njxzu.tripin.config.Config
import com.njxzu.tripin.model.TimeSlot
import com.njxzu.tripin.model.Trip
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * Real road distance/time between consecutive itinerary stops via Google's
 * Distance Matrix API. Bills only consecutive legs (N-1 elements per day), and
 * results are baked into the saved Trip so each trip is computed only once.
 */
object DistanceService {
    private const val BASE_URL = "https://maps.googleapis.com/maps/api/distancematrix/json"
    private val cache = ConcurrentHashMap<String, String>()

    /** Returns a copy of [trip] with each day's `legEstimates` filled in. */
    suspend fun enrich(trip: Trip): Trip =
        trip.copy(days = trip.days.map { it.copy(legEstimates = legEstimates(it.slots)) })

    /** One estimate string per consecutive pair (size == slots.size - 1). */
    suspend fun legEstimates(slots: List<TimeSlot>): List<String> {
        if (slots.size < 2) return emptyList()
        return (0 until slots.size - 1).map { leg(slots[it], slots[it + 1]) }
    }

    // Single leg (1 origin × 1 destination = 1 billed element)
    private suspend fun leg(a: TimeSlot, b: TimeSlot): String {
        val origin = point(a)
        val destination = point(b)
        if (origin.isEmpty() || destination.isEmpty()) return ""

        val key = "$origin|$destination"
        cache[key]?.let { return it }

        val url = BASE_URL.toHttpUrl().newBuilder()
            .addQueryParameter("origins", origin)
            .addQueryParameter("destinations", destination)
            .addQueryParameter("mode", "driving")
            .addQueryParameter("key", Config.placesKey)
            .build()

        return try {
            val res = Http.get(url)
            if (!res.isSuccess) return ""
            val root = AppJson.parseToJsonElement(res.body) as JsonObject
            val element = root.arr("rows")?.firstOrNull()?.asObject()
                ?.arr("elements")?.firstOrNull()?.asObject() ?: return ""
            if (element.str("status") != "OK") return ""
            val distanceText = element.obj("distance")?.str("text") ?: return ""
            val durationText = element.obj("duration")?.str("text") ?: return ""
            "🚗 $distanceText · $durationText".also { cache[key] = it }
        } catch (e: Exception) {
            ""
        }
    }

    /**
     * Prefer exact coordinates ("lat,lng"); otherwise the place name + location
     * (Distance Matrix geocodes text origins/destinations itself).
     */
    private fun point(slot: TimeSlot): String {
        if (slot.latitude != null && slot.longitude != null) return "${slot.latitude},${slot.longitude}"
        val query = if (slot.location.isEmpty()) slot.title else "${slot.title}, ${slot.location}"
        return query.trim()
    }
}
