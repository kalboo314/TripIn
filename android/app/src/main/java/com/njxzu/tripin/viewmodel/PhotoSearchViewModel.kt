package com.njxzu.tripin.viewmodel

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.njxzu.tripin.core.ml.SceneClassifierService
import com.njxzu.tripin.core.network.PlacesService
import com.njxzu.tripin.model.CitySuggestion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class PhotoSearchViewModel : ViewModel() {
    var selectedImage by mutableStateOf<Bitmap?>(null)
        private set
    var detectedScene by mutableStateOf("")
        private set
    var cityQuery by mutableStateOf("")
        private set
    var citySuggestions by mutableStateOf<List<CitySuggestion>>(emptyList())
        private set
    var selectedCity by mutableStateOf("")
        private set
    var isClassifying by mutableStateOf(false)
        private set
    var isSearchingSuggestions by mutableStateOf(false)
        private set

    private var suggestionJob: Job? = null

    /** Classifies the photo; per the iOS rules a failure silently falls back to "outdoor". */
    fun classify(image: Bitmap, onDone: () -> Unit) {
        selectedImage = image
        isClassifying = true
        viewModelScope.launch {
            detectedScene = runCatching { SceneClassifierService.classify(image) }.getOrDefault("outdoor")
            isClassifying = false
            onDone()
        }
    }

    /** City autocomplete: debounced 400 ms, skips < 2 chars, no error UI. */
    fun onCityQueryChanged(query: String) {
        cityQuery = query
        selectedCity = ""
        suggestionJob?.cancel()

        val trimmed = query.trim()
        if (trimmed.length < 2) {
            citySuggestions = emptyList()
            return
        }
        suggestionJob = viewModelScope.launch {
            delay(400)
            isSearchingSuggestions = true
            citySuggestions = runCatching { PlacesService.fetchCitySuggestions(trimmed) }.getOrDefault(emptyList())
            isSearchingSuggestions = false
        }
    }

    fun selectCity(suggestion: CitySuggestion) {
        suggestionJob?.cancel()
        isSearchingSuggestions = false
        cityQuery = suggestion.cityName
        selectedCity = suggestion.cityName
        citySuggestions = emptyList()
    }

    fun clearCity() {
        suggestionJob?.cancel()
        cityQuery = ""
        selectedCity = ""
        citySuggestions = emptyList()
    }

    /** Final trigger: reuses the existing search flow with the detected scene as category. */
    fun searchWithPhotoAndCity(searchViewModel: SearchViewModel) {
        searchViewModel.searchAttractions(detectedScene.ifEmpty { "outdoor" }, selectedCity)
    }
}
