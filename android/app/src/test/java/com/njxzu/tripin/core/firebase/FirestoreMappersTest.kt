package com.njxzu.tripin.core.firebase

import com.njxzu.tripin.model.DiaryEntry
import com.njxzu.tripin.model.ItineraryDay
import com.njxzu.tripin.model.SlotType
import com.njxzu.tripin.model.TimeSlot
import com.njxzu.tripin.model.Trip
import com.njxzu.tripin.model.WeatherSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class FirestoreMappersTest {
    @Before
    fun plainDates() {
        FirestoreMappers.encodeDate = { it }
    }

    private val slot = TimeSlot(
        id = "S1", time = "09:00", endTime = "11:00", type = SlotType.ATTRACTION, title = "Museum",
        description = "Art", location = "Main St", estimatedCost = "$10", tip = "Free on Sundays",
        durationMinutes = 120, latitude = 1.5, longitude = 103.8, durationDisplay = "2 – 3 hrs", mlPredictedMinutes = 150,
    )
    private val day = ItineraryDay(
        id = "D1", date = "2026-07-15", city = "Singapore",
        weather = WeatherSummary("Sunny", 31.0, 8, "outdoor"),
        slots = listOf(slot, slot.copy(id = "S2", latitude = null, longitude = null, durationDisplay = null, mlPredictedMinutes = null)),
        packingList = listOf("hat"), totalEstimatedCost = "$50", createdAt = 1_700_000_000_000,
        legEstimates = listOf("🚗 2 km · 6 min"),
    )
    private val trip = Trip(
        id = "T1", city = "Singapore", startDate = "2026-07-15", numberOfDays = 1, dailyBudget = 100.0,
        currency = "SGD", totalTripCost = "$50", days = listOf(day), createdAt = 1_700_000_000_000,
    )

    @Test
    fun tripRoundTrips() {
        val map = FirestoreMappers.tripToMap(trip)
        assertEquals(trip, FirestoreMappers.tripFromMap(map))
    }

    @Test
    fun slotUsesIosFieldNamesAndOmitsNulls() {
        val bare = FirestoreMappers.slotToMap(day.slots[1])
        assertEquals("attraction", bare["type"])
        assertFalse(bare.containsKey("latitude"))
        assertFalse(bare.containsKey("durationDisplay"))
        assertEquals(1.5, FirestoreMappers.slotToMap(slot)["latitude"])
    }

    @Test
    fun diaryRoundTrips() {
        val entry = DiaryEntry(
            id = "E1", imageData = "abc", caption = "Nice", place = "Bali",
            sceneTag = "beach", createdAt = 1_700_000_000_000,
        )
        assertEquals(entry, FirestoreMappers.diaryFromMap(FirestoreMappers.diaryToMap(entry)))
    }

    @Test
    fun schemaMismatchReturnsNull() {
        assertNull(FirestoreMappers.tripFromMap(mapOf("city" to 42)))
    }
}
