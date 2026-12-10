package com.njxzu.tripin.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.njxzu.tripin.TripInApp
import com.njxzu.tripin.core.calendar.CalendarService
import com.njxzu.tripin.core.firebase.FirestoreService
import com.njxzu.tripin.core.friendlyMessage
import com.njxzu.tripin.core.location.TravelEstimator
import com.njxzu.tripin.model.ItineraryDay
import com.njxzu.tripin.model.Trip
import kotlinx.coroutines.launch

class ItineraryViewModel : ViewModel() {
    var isSaving by mutableStateOf(false)
        private set
    var didSave by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)

    /** Live free-estimator legs, used when a day has no baked-in legEstimates. */
    var liveLegs by mutableStateOf<List<String>>(emptyList())
        private set

    var isAddingToCalendar by mutableStateOf(false)
        private set
    var calendarMessage by mutableStateOf<String?>(null)

    private val travelEstimator = TravelEstimator(TripInApp.instance)
    private val calendarService = CalendarService(TripInApp.instance)

    fun save(trip: Trip, userId: String) {
        errorMessage = null
        isSaving = true
        try {
            FirestoreService.saveTrip(trip, userId)
            didSave = true
        } catch (e: Exception) {
            errorMessage = friendlyMessage(e, "Could not save trip. Please try again.")
        } finally {
            isSaving = false
        }
    }

    fun delete(trip: Trip, userId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            try {
                FirestoreService.deleteTrip(trip.id, userId)
                onDeleted()
            } catch (e: Exception) {
                errorMessage = friendlyMessage(e, "Could not delete trip. Please try again.")
            }
        }
    }

    fun loadLegs(day: ItineraryDay) {
        // Use baked-in legs when present; otherwise compute the free estimate live.
        if (day.legEstimates != null) {
            liveLegs = emptyList()
            return
        }
        viewModelScope.launch { liveLegs = travelEstimator.legEstimates(day.slots) }
    }

    fun hasCalendarPermission() = calendarService.hasPermission()

    fun addToCalendar(trip: Trip) {
        isAddingToCalendar = true
        viewModelScope.launch {
            calendarMessage = try {
                val n = calendarService.addTrip(trip)
                "Added $n event${if (n == 1) "" else "s"} to your Calendar."
            } catch (e: Exception) {
                friendlyMessage(e, "Could not add to calendar.")
            } finally {
                isAddingToCalendar = false
            }
        }
    }

    /** Plain-text summary used by the Share button. */
    fun shareSummary(trip: Trip): String {
        val lines = mutableListOf(
            "TripIn — ${trip.city} (${trip.startDate}, ${trip.numberOfDays} day${if (trip.numberOfDays > 1) "s" else ""})",
            "",
        )
        trip.days.forEachIndexed { index, day ->
            if (trip.numberOfDays > 1) {
                lines += "Day ${index + 1} — ${day.date} (${day.weather.condition}, ${day.weather.temperature.toInt()}°C)"
            }
            day.slots.forEach { slot -> lines += "  ${slot.time}–${slot.endTime}  ${slot.title}  [${slot.estimatedCost}]" }
            lines += ""
        }
        lines += "Total: ${trip.totalTripCost}"
        return lines.joinToString("\n")
    }
}
