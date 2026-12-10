package com.njxzu.tripin.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.njxzu.tripin.config.Config
import com.njxzu.tripin.ui.theme.TripTheme

data class MapPin(val id: String, val position: LatLng, val title: String)

/**
 * Static (non-interactive) map with coral pins, framed to fit them all.
 * Hidden when no Maps API key is configured, since the Maps SDK requires one.
 */
@Composable
fun MapPreview(pins: List<MapPin>, height: Dp, modifier: Modifier = Modifier, singleZoom: Float = 15f) {
    if (!Config.hasMapsKey || pins.isEmpty()) return
    val cameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(pins.first().position, singleZoom)
    }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(pins, loaded) {
        if (!loaded) return@LaunchedEffect
        if (pins.size == 1) {
            cameraState.move(CameraUpdateFactory.newLatLngZoom(pins.first().position, singleZoom))
        } else {
            val bounds = LatLngBounds.builder().apply { pins.forEach { include(it.position) } }.build()
            runCatching { cameraState.move(CameraUpdateFactory.newLatLngBounds(bounds, 80)) }
        }
    }

    GoogleMap(
        modifier = modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(TripTheme.cardRadius)),
        cameraPositionState = cameraState,
        uiSettings = MapUiSettings(
            zoomControlsEnabled = false, scrollGesturesEnabled = false, zoomGesturesEnabled = false,
            tiltGesturesEnabled = false, rotationGesturesEnabled = false, mapToolbarEnabled = false,
            myLocationButtonEnabled = false, compassEnabled = false,
        ),
        onMapLoaded = { loaded = true },
    ) {
        pins.forEach { pin ->
            Marker(
                state = rememberUpdatedMarkerState(position = pin.position),
                title = pin.title,
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED),
            )
        }
    }
}
