package com.njxzu.tripin.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.njxzu.tripin.core.LocationException
import kotlinx.coroutines.tasks.await
import java.util.Locale

enum class LocationStatus { IDLE, REQUESTING, LOCATING, REVERSE_GEOCODING, DONE, DENIED, ERROR }

/**
 * Detects the user's current city. The runtime permission itself is requested by the
 * screen (Android requires an Activity for that); this throws [LocationException.PermissionDenied]
 * when it hasn't been granted.
 */
class LocationService(private val context: Context) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun requestCurrentCity(onStatus: (LocationStatus) -> Unit = {}): String {
        onStatus(LocationStatus.REQUESTING)
        if (!hasPermission()) {
            onStatus(LocationStatus.DENIED)
            throw LocationException.PermissionDenied()
        }

        onStatus(LocationStatus.LOCATING)
        val client = LocationServices.getFusedLocationProviderClient(context)
        // City-level accuracy is enough and uses less battery than high accuracy.
        val location = try {
            client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, CancellationTokenSource().token)
                .await() ?: client.lastLocation.await()
        } catch (e: Exception) {
            onStatus(LocationStatus.ERROR)
            throw LocationException.CityNotFound()
        } ?: run {
            onStatus(LocationStatus.ERROR)
            throw LocationException.CityNotFound()
        }

        onStatus(LocationStatus.REVERSE_GEOCODING)
        if (!Geocoder.isPresent()) throw LocationException.CityNotFound()
        val address = Geocoder(context, Locale.getDefault())
            .reverse(location.latitude, location.longitude).firstOrNull()
        val city = address?.locality ?: address?.subAdminArea ?: address?.adminArea
            ?: throw LocationException.CityNotFound()
        onStatus(LocationStatus.DONE)
        return city
    }
}
