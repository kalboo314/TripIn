package com.njxzu.tripin.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.njxzu.tripin.TripInApp
import com.njxzu.tripin.core.firebase.FirestoreService
import com.njxzu.tripin.core.friendlyMessage
import com.njxzu.tripin.core.location.LocationService
import com.njxzu.tripin.core.ml.MLRecommender
import com.njxzu.tripin.core.network.PlacesService
import com.njxzu.tripin.core.network.WeatherService
import com.njxzu.tripin.model.Attraction
import com.njxzu.tripin.model.Trip
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Backs Home (saved trips + recommendations) and the Saved Trips tab. */
class HomeViewModel : ViewModel() {
    var savedTrips by mutableStateOf<List<Trip>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)

    // Location-based recommendations for the Home feed.
    var recommendedPlaces by mutableStateOf<List<Attraction>>(emptyList())
        private set
    var recommendedCity by mutableStateOf("")
        private set
    var isLoadingRecommended by mutableStateOf(false)
        private set

    private val locationService = LocationService(TripInApp.instance)

    fun loadSavedTrips(userId: String) {
        errorMessage = null
        isLoading = true
        viewModelScope.launch {
            try {
                savedTrips = FirestoreService.fetchTrips(userId)
            } catch (e: Exception) {
                errorMessage = friendlyMessage(e, "Could not load your trips. Please try again.")
            } finally {
                isLoading = false
            }
        }
    }

    fun delete(trip: Trip, userId: String) {
        viewModelScope.launch {
            try {
                FirestoreService.deleteTrip(trip.id, userId)
                savedTrips = savedTrips.filterNot { it.id == trip.id }
            } catch (e: Exception) {
                errorMessage = friendlyMessage(e, "Could not delete trip. Please try again.")
            }
        }
    }

    /** Current location → weather → ML → places. Falls back to a popular default city. */
    fun loadRecommended() {
        if (recommendedPlaces.isNotEmpty() || isLoadingRecommended) return
        isLoadingRecommended = true
        viewModelScope.launch {
            try {
                var city = DEFAULT_CITY
                runCatching { locationService.requestCurrentCity() }.getOrNull()
                    ?.takeIf { it.isNotBlank() }?.let { city = it }

                val places = runCatching { places(city) }.getOrNull()
                if (!places.isNullOrEmpty()) {
                    recommendedCity = city
                    recommendedPlaces = places
                } else if (city != DEFAULT_CITY) {
                    runCatching { places(DEFAULT_CITY) }.getOrNull()?.let {
                        recommendedCity = DEFAULT_CITY
                        recommendedPlaces = it
                    }
                }
            } finally {
                isLoadingRecommended = false
            }
        }
    }

    private suspend fun places(city: String): List<Attraction> {
        val weather = WeatherService.fetchForecast(city, LocalDate.now().toString())
        val category = MLRecommender.predict(weather)
        return PlacesService.searchAttractions(category, city, 6)
    }

    private companion object {
        const val DEFAULT_CITY = "Bali"
    }
}
