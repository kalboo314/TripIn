package com.njxzu.tripin.config

import com.njxzu.tripin.BuildConfig

/** API keys, injected from android/local.properties at build time (see local.properties.example). */
object Config {
    val weatherKey: String get() = BuildConfig.OPENWEATHER_API_KEY
    val placesKey: String get() = BuildConfig.GOOGLE_PLACES_API_KEY
    val deepSeekKey: String get() = BuildConfig.DEEPSEEK_API_KEY
    val mapsKey: String get() = BuildConfig.MAPS_API_KEY

    val hasMapsKey: Boolean get() = mapsKey.isNotBlank()
}
