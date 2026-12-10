package com.njxzu.tripin.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.njxzu.tripin.core.agent.AgentService
import com.njxzu.tripin.core.friendlyMessage
import com.njxzu.tripin.model.ItineraryDay
import com.njxzu.tripin.model.Trip
import com.njxzu.tripin.model.newId
import kotlinx.coroutines.launch

data class ChatMessage(val role: Role, val text: String, val id: String = newId()) {
    enum class Role { USER, ASSISTANT }
}

class AgentViewModel : ViewModel() {
    val messages = mutableStateListOf<ChatMessage>()
    var inputText by mutableStateOf("")
    var isThinking by mutableStateOf(false)
        private set
    var statusText by mutableStateOf("")
        private set
    var resultTrip by mutableStateOf<Trip?>(null)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    init {
        // Mirror the agent's live progress into the chat's typing indicator.
        viewModelScope.launch { AgentService.status.collect { statusText = it } }
    }

    fun seedGreetingIfNeeded(prefillCity: String?) {
        if (messages.isEmpty()) {
            messages += ChatMessage(
                ChatMessage.Role.ASSISTANT,
                "Hi! Tell me where and when you'd like to travel — e.g. \"Plan my day in Bali on 2026-07-15\".",
            )
            if (!prefillCity.isNullOrEmpty() && inputText.isEmpty()) inputText = "Plan my day in $prefillCity"
        }
    }

    fun send() {
        val text = inputText.trim()
        if (text.isEmpty() || isThinking) return

        messages += ChatMessage(ChatMessage.Role.USER, text)
        inputText = ""
        errorMessage = null
        resultTrip = null
        isThinking = true
        statusText = "Thinking…"

        viewModelScope.launch {
            try {
                val itinerary = AgentService.planTrip(text)
                resultTrip = Trip.singleDay(itinerary)
                messages += ChatMessage(ChatMessage.Role.ASSISTANT, summary(itinerary))
            } catch (e: Exception) {
                val message = friendlyMessage(e, "Could not build itinerary. Please try again.")
                messages += ChatMessage(ChatMessage.Role.ASSISTANT, message)
                errorMessage = message
            } finally {
                isThinking = false
                statusText = ""
            }
        }
    }

    private fun summary(itinerary: ItineraryDay) =
        "Here's your day in ${itinerary.city} on ${itinerary.date}! " +
            "I planned ${itinerary.slots.size} stops based on ${itinerary.weather.condition.lowercase()} weather. " +
            "Tap below to view the full itinerary."
}
