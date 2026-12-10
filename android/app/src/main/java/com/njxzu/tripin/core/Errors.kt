package com.njxzu.tripin.core

/** An error whose message is safe and friendly to show in the UI. */
open class UserFacingException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** The UI message for [error], or [fallback] when it isn't a user-facing error. */
fun friendlyMessage(error: Throwable, fallback: String = "Something went wrong. Please try again."): String =
    (error as? UserFacingException)?.message ?: fallback

object AuthErrors {
    val signUpFailed get() = UserFacingException("Could not create your account. Please try again.")
    val signInFailed get() = UserFacingException("Incorrect email or password.")
    val notAuthenticated get() = UserFacingException("You are not signed in.")
}

object FirestoreErrors {
    val write get() = UserFacingException("Could not save trip. Please try again.")
    val read get() = UserFacingException("Could not load your trips. Please try again.")
}

object PlacesErrors {
    val network get() = UserFacingException("Could not connect. Check your internet connection.")
    val decoding get() = UserFacingException("Something went wrong. Please try again.")
    val noResults get() = UserFacingException("No attractions found. Try a different search.")
}

object WeatherErrors {
    val network get() = UserFacingException("Could not connect. Check your internet connection.")
    val decoding get() = UserFacingException("Something went wrong. Please try again.")
    val cityNotFound get() = UserFacingException("We couldn't find that city. Check the spelling.")
}

object AgentErrors {
    val maxIterationsExceeded get() = UserFacingException("Could not build itinerary. Please try again.")
    val malformedJSON get() = UserFacingException("Could not build itinerary. Please try again.")
    val network get() = UserFacingException("Could not connect. Check your internet connection.")
}

object CalendarErrors {
    val accessDenied get() = UserFacingException("Calendar access denied. Enable it in Settings to add trips.")
    val noCalendar get() = UserFacingException("No calendar is available to add events to.")
    val saveFailed get() = UserFacingException("Could not add events to your calendar. Please try again.")
}

sealed class LocationException(message: String) : UserFacingException(message) {
    class PermissionDenied : LocationException("Location access denied. Enable it in Settings to use this feature.")
    class CityNotFound : LocationException("Could not determine your city. Please type it manually.")
}
