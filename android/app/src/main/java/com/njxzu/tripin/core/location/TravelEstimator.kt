package com.njxzu.tripin.core.location

import android.content.Context
import android.location.Geocoder
import android.location.Location
import com.njxzu.tripin.model.TimeSlot
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Estimates straight-line distance + rough travel time between consecutive
 * itinerary stops. Uses each slot's coordinate when present, otherwise geocodes
 * the slot's location/title (results cached in-memory).
 */
class TravelEstimator(private val context: Context) {
    private val cache = ConcurrentHashMap<String, Pair<Double, Double>>()

    /** One estimate string per consecutive pair (size == slots.size - 1). "" = no estimate. */
    suspend fun legEstimates(slots: List<TimeSlot>): List<String> {
        if (slots.size < 2) return emptyList()
        val coords = slots.map { slot ->
            if (slot.latitude != null && slot.longitude != null) slot.latitude to slot.longitude
            else coordinate(slot)
        }
        return (0 until slots.size - 1).map { i ->
            val a = coords[i]
            val b = coords[i + 1]
            if (a == null || b == null) "" else {
                val out = FloatArray(1)
                Location.distanceBetween(a.first, a.second, b.first, b.second, out)
                estimateString(out[0].toDouble())
            }
        }
    }

    private suspend fun coordinate(slot: TimeSlot): Pair<Double, Double>? {
        val key = (if (slot.location.isEmpty()) slot.title else "${slot.title}, ${slot.location}").trim()
        if (key.isEmpty()) return null
        cache[key]?.let { return it }
        if (!Geocoder.isPresent()) return null
        val address = Geocoder(context, Locale.getDefault()).forward(key).firstOrNull() ?: return null
        return (address.latitude to address.longitude).also { cache[key] = it }
    }

    companion object {
        fun estimateString(meters: Double): String {
            if (meters < 50) return ""     // essentially the same spot
            val km = meters / 1000
            // Assume ~25 km/h average urban travel.
            val minutes = maxOf(1, ((km / 25.0) * 60).toInt())
            if (km < 1) return "🚶 ${meters.toInt()} m · ~$minutes min"
            return String.format(Locale.US, "🚗 ~%.1f km · ~%d min", km, minutes)
        }
    }
}
