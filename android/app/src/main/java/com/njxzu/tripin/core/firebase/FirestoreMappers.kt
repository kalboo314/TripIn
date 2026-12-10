package com.njxzu.tripin.core.firebase

import com.google.firebase.Timestamp
import com.njxzu.tripin.model.DiaryEntry
import com.njxzu.tripin.model.ItineraryDay
import com.njxzu.tripin.model.SlotType
import com.njxzu.tripin.model.TimeSlot
import com.njxzu.tripin.model.Trip
import com.njxzu.tripin.model.WeatherSummary
import com.njxzu.tripin.model.newId
import java.util.Date

/**
 * Firestore <-> model mapping. Field names and shapes match what the iOS app writes
 * with FirebaseFirestoreSwift (Codable), so both apps can share one Firebase project:
 * dates are Timestamps, slot coordinates are flattened to latitude/longitude, and
 * optional fields are omitted when absent.
 */
object FirestoreMappers {
    /** Pluggable so JVM unit tests can map without Firebase's Timestamp. */
    var encodeDate: (Long) -> Any = { millis -> Timestamp(Date(millis)) }

    // region Encode

    fun tripToMap(trip: Trip): Map<String, Any?> = mapOf(
        "id" to trip.id,
        "city" to trip.city,
        "startDate" to trip.startDate,
        "numberOfDays" to trip.numberOfDays,
        "dailyBudget" to trip.dailyBudget,
        "currency" to trip.currency,
        "totalTripCost" to trip.totalTripCost,
        "days" to trip.days.map(::dayToMap),
        "createdAt" to encodeDate(trip.createdAt),
    )

    fun dayToMap(day: ItineraryDay): Map<String, Any?> = buildMap {
        put("id", day.id)
        put("date", day.date)
        put("city", day.city)
        put("weather", mapOf(
            "condition" to day.weather.condition,
            "temperature" to day.weather.temperature,
            "uvIndex" to day.weather.uvIndex,
            "recommendation" to day.weather.recommendation,
        ))
        put("slots", day.slots.map(::slotToMap))
        put("packingList", day.packingList)
        put("totalEstimatedCost", day.totalEstimatedCost)
        put("createdAt", encodeDate(day.createdAt))
        day.legEstimates?.let { put("legEstimates", it) }
    }

    fun slotToMap(slot: TimeSlot): Map<String, Any?> = buildMap {
        put("id", slot.id)
        put("time", slot.time)
        put("endTime", slot.endTime)
        put("type", slot.type.raw)
        put("title", slot.title)
        put("description", slot.description)
        put("location", slot.location)
        put("estimatedCost", slot.estimatedCost)
        put("tip", slot.tip)
        put("durationMinutes", slot.durationMinutes)
        slot.latitude?.let { put("latitude", it) }
        slot.longitude?.let { put("longitude", it) }
        slot.durationDisplay?.let { put("durationDisplay", it) }
        slot.mlPredictedMinutes?.let { put("mlPredictedMinutes", it) }
    }

    fun diaryToMap(entry: DiaryEntry): Map<String, Any?> = mapOf(
        "id" to entry.id,
        "imageData" to entry.imageData,
        "caption" to entry.caption,
        "place" to entry.place,
        "sceneTag" to entry.sceneTag,
        "createdAt" to encodeDate(entry.createdAt),
    )

    // endregion

    // region Decode (returns null for documents that don't fit the schema)

    fun tripFromMap(m: Map<String, Any?>): Trip? = runCatching {
        Trip(
            id = m.string("id")!!,
            city = m.string("city")!!,
            startDate = m.string("startDate")!!,
            numberOfDays = m.number("numberOfDays")!!.toInt(),
            dailyBudget = m.number("dailyBudget")!!.toDouble(),
            currency = m.string("currency")!!,
            totalTripCost = m.string("totalTripCost")!!,
            days = m.list("days")!!.map { dayFromMap(it.asMap()!!)!! },
            createdAt = m.date("createdAt")!!,
        )
    }.getOrNull()

    fun dayFromMap(m: Map<String, Any?>): ItineraryDay? = runCatching {
        val w = m.map("weather")!!
        ItineraryDay(
            id = m.string("id")!!,
            date = m.string("date")!!,
            city = m.string("city")!!,
            weather = WeatherSummary(
                condition = w.string("condition")!!,
                temperature = w.number("temperature")!!.toDouble(),
                uvIndex = w.number("uvIndex")!!.toInt(),
                recommendation = w.string("recommendation")!!,
            ),
            slots = m.list("slots")!!.map { slotFromMap(it.asMap()!!)!! },
            packingList = m.list("packingList")!!.map { it as String },
            totalEstimatedCost = m.string("totalEstimatedCost")!!,
            createdAt = m.date("createdAt")!!,
            legEstimates = m.list("legEstimates")?.map { it as String },
        )
    }.getOrNull()

    fun slotFromMap(m: Map<String, Any?>): TimeSlot? = runCatching {
        val lat = m.number("latitude")?.toDouble()
        val lng = m.number("longitude")?.toDouble()
        TimeSlot(
            id = m.string("id") ?: newId(),
            time = m.string("time")!!,
            endTime = m.string("endTime")!!,
            type = SlotType.fromRaw(m.string("type")),
            title = m.string("title")!!,
            description = m.string("description")!!,
            location = m.string("location")!!,
            estimatedCost = m.string("estimatedCost")!!,
            tip = m.string("tip")!!,
            durationMinutes = m.number("durationMinutes")!!.toInt(),
            latitude = if (lat != null && lng != null) lat else null,
            longitude = if (lat != null && lng != null) lng else null,
            durationDisplay = m.string("durationDisplay"),
            mlPredictedMinutes = m.number("mlPredictedMinutes")?.toInt(),
        )
    }.getOrNull()

    fun diaryFromMap(m: Map<String, Any?>): DiaryEntry? = runCatching {
        DiaryEntry(
            id = m.string("id")!!,
            imageData = m.string("imageData")!!,
            caption = m.string("caption")!!,
            place = m.string("place")!!,
            sceneTag = m.string("sceneTag")!!,
            createdAt = m.date("createdAt")!!,
        )
    }.getOrNull()

    // endregion

    private fun Map<String, Any?>.string(key: String): String? = this[key] as? String
    private fun Map<String, Any?>.number(key: String): Number? = this[key] as? Number
    private fun Map<String, Any?>.list(key: String): List<Any?>? = this[key] as? List<Any?>
    private fun Map<String, Any?>.map(key: String): Map<String, Any?>? = this[key].asMap()

    @Suppress("UNCHECKED_CAST")
    private fun Any?.asMap(): Map<String, Any?>? = this as? Map<String, Any?>

    private fun Map<String, Any?>.date(key: String): Long? = when (val v = this[key]) {
        is Timestamp -> v.toDate().time
        is Date -> v.time
        is Number -> v.toLong()
        else -> null
    }
}
