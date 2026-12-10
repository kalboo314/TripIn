package com.njxzu.tripin.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.njxzu.tripin.core.firebase.FirestoreService
import com.njxzu.tripin.core.friendlyMessage
import com.njxzu.tripin.core.network.DistanceService
import com.njxzu.tripin.core.util.clock
import com.njxzu.tripin.model.Attraction
import com.njxzu.tripin.model.ItineraryDay
import com.njxzu.tripin.model.SlotType
import com.njxzu.tripin.model.TimeSlot
import com.njxzu.tripin.model.Trip
import com.njxzu.tripin.model.WeatherSummary
import com.njxzu.tripin.model.newId
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Backs "edit an existing trip" (single-day trips only, like iOS). */
class TripBuilderViewModel(trip: Trip) : ViewModel() {
    var city by mutableStateOf(trip.city)
    var date by mutableStateOf(runCatching { LocalDate.parse(trip.startDate) }.getOrElse { LocalDate.now() })
    var slots by mutableStateOf(trip.days.firstOrNull()?.slots.orEmpty())
        private set
    var isSaving by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    private val existingTripId: String = trip.id
    private val createdAt: Long = trip.createdAt
    private val weather: WeatherSummary = trip.days.firstOrNull()?.weather ?: WeatherSummary()
    private val packingList: List<String> = trip.days.firstOrNull()?.packingList.orEmpty()
    private val dailyBudget: Double = trip.dailyBudget
    private val currency: String = trip.currency
    private val totalCost: String = trip.totalTripCost

    // region Editing

    fun addAttraction(attraction: Attraction) {
        slots = slots + makeSlot(attraction)
        recomputeTimes()
    }

    fun replace(slotId: String, attraction: Attraction) {
        slots = slots.map { if (it.id == slotId) makeSlot(attraction) else it }
        recomputeTimes()
    }

    fun remove(slotId: String) {
        slots = slots.filterNot { it.id == slotId }
        recomputeTimes()
    }

    fun move(from: Int, to: Int) {
        if (from !in slots.indices || to !in slots.indices) return
        slots = slots.toMutableList().apply { add(to, removeAt(from)) }
        recomputeTimes()
    }

    // endregion

    fun save(userId: String, onSaved: (Trip) -> Unit) {
        if (slots.isEmpty()) {
            errorMessage = "Add at least one place to your itinerary."
            return
        }
        errorMessage = null
        isSaving = true
        viewModelScope.launch {
            try {
                val trip = DistanceService.enrich(buildTrip())
                FirestoreService.saveTrip(trip, userId)
                onSaved(trip)
            } catch (e: Exception) {
                errorMessage = friendlyMessage(e, "Could not save trip. Please try again.")
            } finally {
                isSaving = false
            }
        }
    }

    fun buildTrip(): Trip {
        val dateString = date.toString()
        val day = ItineraryDay(
            id = newId(), date = dateString, city = city, weather = weather, slots = slots,
            packingList = packingList, totalEstimatedCost = totalCost, createdAt = createdAt,
        )
        return Trip(
            id = existingTripId, city = city, startDate = dateString, numberOfDays = 1,
            dailyBudget = dailyBudget, currency = currency, totalTripCost = totalCost,
            days = listOf(day), createdAt = createdAt,
        )
    }

    private fun makeSlot(a: Attraction) = TimeSlot(
        time = "09:00", endTime = "11:00", type = SlotType.ATTRACTION,
        title = a.name, description = a.description, location = a.address,
        estimatedCost = a.estimatedCost, tip = "", durationMinutes = 120,
        latitude = a.latitude.takeIf { a.hasCoordinate }, longitude = a.longitude.takeIf { a.hasCoordinate },
    )

    /** Lays slots back-to-back from 09:00, preserving each slot's duration. */
    private fun recomputeTimes() {
        var minutes = 9 * 60
        slots = slots.map { slot ->
            slot.copy(time = clock(minutes), endTime = clock(minutes + slot.durationMinutes)).also {
                minutes += slot.durationMinutes
            }
        }
    }
}
