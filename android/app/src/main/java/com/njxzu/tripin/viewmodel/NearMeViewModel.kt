package com.njxzu.tripin.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.njxzu.tripin.TripInApp
import com.njxzu.tripin.core.LocationException
import com.njxzu.tripin.core.friendlyMessage
import com.njxzu.tripin.core.location.LocationService
import com.njxzu.tripin.core.location.LocationStatus
import com.njxzu.tripin.core.ml.MLRecommender
import com.njxzu.tripin.core.network.PlacesService
import com.njxzu.tripin.core.network.WeatherService
import com.njxzu.tripin.model.Attraction
import kotlinx.coroutines.launch
import java.time.LocalDate

class NearMeViewModel : ViewModel() {
    var detectedCity by mutableStateOf("")
        private set
    var status by mutableStateOf(LocationStatus.IDLE)
        private set
    var attractions by mutableStateOf<List<Attraction>>(emptyList())
        private set
    var errorMessage by mutableStateOf("")
        private set
    var isLoading by mutableStateOf(false)
        private set

    private val locationService = LocationService(TripInApp.instance)

    fun markDenied() {
        status = LocationStatus.DENIED
        errorMessage = LocationException.PermissionDenied().message.orEmpty()
    }

    /** Full auto pipeline: location → reverse geocode → weather → ML category → places. */
    fun loadNearbyRecommendations() {
        if (isLoading) return
        isLoading = true
        status = LocationStatus.LOCATING
        errorMessage = ""
        viewModelScope.launch {
            try {
                val city = locationService.requestCurrentCity()
                detectedCity = city
                val weather = WeatherService.fetchForecast(city, LocalDate.now().toString())
                val category = MLRecommender.predict(weather)
                attractions = PlacesService.searchAttractions(category, city, 5)
                status = LocationStatus.DONE
            } catch (e: LocationException) {
                status = if (e is LocationException.PermissionDenied) LocationStatus.DENIED else LocationStatus.ERROR
                errorMessage = e.message.orEmpty()
            } catch (e: Exception) {
                status = LocationStatus.ERROR
                errorMessage = friendlyMessage(e, "Could not load nearby places. Please try again.")
            } finally {
                isLoading = false
            }
        }
    }
}
