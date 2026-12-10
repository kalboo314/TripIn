package com.njxzu.tripin.core.ml

import android.content.Context
import androidx.core.content.edit
import com.njxzu.tripin.TripInApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class UserPace(val raw: String, val displayName: String, val description: String) {
    RELAXED("relaxed", "Relaxed 🧘", "Enjoy every spot, no rushing"),
    MODERATE("moderate", "Moderate 🚶", "Balanced — see the highlights"),
    FAST("fast", "Fast ⚡", "Cover more ground, less time each");

    companion object {
        fun fromRaw(raw: String?) = entries.firstOrNull { it.raw == raw } ?: MODERATE
    }
}

/** Persisted travel pace (the iOS `@AppStorage("tripIn_userPace")`). */
object PacePreferences {
    private const val KEY = "tripIn_userPace"
    private val prefs by lazy { TripInApp.instance.getSharedPreferences("tripin", Context.MODE_PRIVATE) }

    private val _pace by lazy { MutableStateFlow(UserPace.fromRaw(prefs.getString(KEY, null))) }
    val pace: StateFlow<UserPace> get() = _pace.asStateFlow()

    val current: UserPace get() = _pace.value

    fun set(pace: UserPace) {
        prefs.edit { putString(KEY, pace.raw) }
        _pace.value = pace
    }
}
