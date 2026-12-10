package com.njxzu.tripin.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.njxzu.tripin.core.util.capitalizedWords
import com.njxzu.tripin.core.util.oneDecimal
import com.njxzu.tripin.model.Attraction
import com.njxzu.tripin.model.SlotType
import com.njxzu.tripin.model.TimeSlot
import com.njxzu.tripin.model.Trip
import com.njxzu.tripin.ui.theme.TripTheme

/** Remote photo with a loading spinner and a gray placeholder on failure. */
@Composable
fun RemotePhoto(url: String, modifier: Modifier = Modifier) {
    SubcomposeAsyncImage(
        model = url.ifEmpty { null },
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
        loading = {
            Box(Modifier.fillMaxSize().background(TripTheme.gray5), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TripTheme.textSecondary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            }
        },
        error = {
            Box(Modifier.fillMaxSize().background(TripTheme.gray5), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Image, null, tint = Color.Gray, modifier = Modifier.size(40.dp))
            }
        },
    )
}

@Composable
fun AttractionCard(
    attraction: Attraction,
    modifier: Modifier = Modifier,
    isAdded: Boolean = false,
    onAdd: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().cardSurface(elevation = 10.dp)) {
        Box(Modifier.fillMaxWidth().height(170.dp)) {
            RemotePhoto(attraction.photoUrl, Modifier.fillMaxSize())
            // subtle bottom scrim so the white card meets the photo softly
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.18f)),
                ),
            )
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                attraction.name, color = TripTheme.navy, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(attraction.category.capitalizedWords(), TripTheme.coral.copy(alpha = 0.15f), TripTheme.coral)
                if (attraction.rating > 0) {
                    Pill(attraction.rating.oneDecimal(), TripTheme.yellow.copy(alpha = 0.18f), TripTheme.orange, icon = Icons.Filled.Star)
                }
                Spacer(Modifier.weight(1f))
                Pill(attraction.estimatedCost, TripTheme.gray6, TripTheme.textSecondary)
            }
            if (onAdd != null) {
                Button(
                    onClick = onAdd,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (isAdded) TripTheme.success else TripTheme.coral),
                ) {
                    Icon(if (isAdded) Icons.Filled.CheckCircle else Icons.Filled.AddCircle, null, Modifier.size(18.dp))
                    Text(
                        if (isAdded) "Added to itinerary" else "Add to itinerary",
                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

/** Reusable saved-trip card (used on Saved Trips and in the Home carousel). */
@Composable
fun SavedTripCard(trip: Trip, modifier: Modifier = Modifier) {
    val stopCount = trip.days.sumOf { it.slots.size }
    val condition = trip.days.firstOrNull()?.weather?.condition.orEmpty()
    Row(
        modifier.cardSurface(elevation = 3.dp).padding(TripTheme.padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(TripTheme.coral.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) { Icon(weatherIcon(condition), null, tint = TripTheme.coral) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(trip.city, color = TripTheme.navy, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, maxLines = 1)
            Text(
                "${trip.startDate} · ${trip.numberOfDays} day${if (trip.numberOfDays > 1) "s" else ""}",
                color = TripTheme.textSecondary, fontSize = 12.sp,
            )
            Text("$stopCount stops · ${trip.totalTripCost}", color = TripTheme.textSecondary, fontSize = 12.sp, maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TripTheme.textSecondary)
    }
}

@Composable
fun TimeSlotCard(slot: TimeSlot, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Timeline rail
        Column(Modifier.width(48.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(slot.time, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy)
            Icon(slotIcon(slot.type), null, tint = TripTheme.coral, modifier = Modifier.padding(vertical = 4.dp).size(20.dp))
            Box(Modifier.width(2.dp).weight(1f).background(Color.Gray.copy(alpha = 0.25f)))
        }

        Column(
            Modifier.weight(1f).cardSurface(elevation = 2.dp).padding(TripTheme.padding),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Text(slot.title, color = TripTheme.navy, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Text(slot.estimatedCost, color = TripTheme.textSecondary, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
            }
            if (slot.description.isNotEmpty()) {
                Text(slot.description, color = TripTheme.textSecondary, fontSize = 15.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconLabel(Icons.Outlined.Schedule, "${slot.time}–${slot.endTime}")
                IconLabel(Icons.Outlined.HourglassEmpty, "${slot.durationMinutes} min")
            }
            // ML-predicted visit duration (attractions only).
            val durationText = slot.durationDisplay
            if (slot.type == SlotType.ATTRACTION && durationText != null) {
                Pill(durationText, TripTheme.coral.copy(alpha = 0.12f), TripTheme.coral)
            }
            if (slot.tip.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(TripTheme.yellow.copy(alpha = 0.12f)).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Filled.Lightbulb, null, tint = TripTheme.yellow, modifier = Modifier.size(16.dp))
                    Text(slot.tip, fontSize = 12.sp, color = TripTheme.navy.copy(alpha = 0.85f))
                }
            }
        }
    }
}

@Composable
private fun IconLabel(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, tint = TripTheme.textSecondary, modifier = Modifier.size(14.dp))
        Text(text, fontSize = 12.sp, color = TripTheme.textSecondary)
    }
}

private fun slotIcon(type: SlotType) = when (type) {
    SlotType.ATTRACTION -> Icons.Filled.Place
    SlotType.MEAL -> Icons.Filled.Restaurant
    SlotType.TRAVEL -> Icons.Filled.DirectionsCar
    SlotType.REST -> Icons.Filled.Hotel
}
