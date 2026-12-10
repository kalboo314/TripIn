package com.njxzu.tripin.core.location

import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

// Geocoder got an async listener API in Android 13; older versions only have the blocking call.

suspend fun Geocoder.reverse(lat: Double, lng: Double): List<Address> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        suspendCancellableCoroutine { cont ->
            getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) { if (cont.isActive) cont.resume(addresses) }
                override fun onError(errorMessage: String?) { if (cont.isActive) cont.resume(emptyList()) }
            })
        }
    } else {
        withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            runCatching { getFromLocation(lat, lng, 1) }.getOrNull().orEmpty()
        }
    }

suspend fun Geocoder.forward(query: String): List<Address> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        suspendCancellableCoroutine { cont ->
            getFromLocationName(query, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) { if (cont.isActive) cont.resume(addresses) }
                override fun onError(errorMessage: String?) { if (cont.isActive) cont.resume(emptyList()) }
            })
        }
    } else {
        withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            runCatching { getFromLocationName(query, 1) }.getOrNull().orEmpty()
        }
    }
