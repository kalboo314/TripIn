package com.njxzu.tripin.ui.screens

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.maps.model.LatLng
import com.njxzu.tripin.model.Trip
import com.njxzu.tripin.ui.components.MapPin
import com.njxzu.tripin.ui.components.MapPreview
import com.njxzu.tripin.ui.components.PrimaryButton
import com.njxzu.tripin.ui.components.SecondaryButton
import com.njxzu.tripin.ui.components.TimeSlotCard
import com.njxzu.tripin.ui.components.weatherIcon
import com.njxzu.tripin.ui.navigation.LocalAuthViewModel
import com.njxzu.tripin.ui.theme.TripTheme
import com.njxzu.tripin.viewmodel.ItineraryViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItineraryScreen(trip: Trip, isReadOnly: Boolean, onBack: () -> Unit, onEdit: () -> Unit) {
    val auth = LocalAuthViewModel.current
    val vm: ItineraryViewModel = viewModel()
    val context = LocalContext.current

    var selectedDay by rememberSaveable { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val day = trip.days[selectedDay.coerceIn(0, trip.days.size - 1)]
    // Cached (baked-in) legs if available, else the live free-estimator fallback.
    val legs = day.legEstimates ?: vm.liveLegs
    val pins = day.slots.mapNotNull { s ->
        if (s.latitude != null && s.longitude != null) MapPin(s.id, LatLng(s.latitude, s.longitude), s.title) else null
    }

    LaunchedEffect(day.id) { vm.loadLegs(day) }

    val calendarPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) vm.addToCalendar(trip) else vm.calendarMessage = "Calendar access denied. Enable it in Settings to add trips."
    }

    TopBarScaffold(
        title = trip.city,
        onBack = onBack,
        actions = {
            if (isReadOnly) {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, "More", tint = TripTheme.coral) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    // Editing is single-day only for now.
                    if (!trip.isMultiDay) {
                        DropdownMenuItem(
                            text = { Text("Edit") }, leadingIcon = { Icon(Icons.Filled.Edit, null) },
                            onClick = { menuOpen = false; onEdit() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Delete", color = Color.Red) }, leadingIcon = { Icon(Icons.Filled.Delete, null, tint = Color.Red) },
                        onClick = { menuOpen = false; showDeleteConfirm = true },
                    )
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(TripTheme.padding).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            MapPreview(pins, height = 200.dp)

            // Trip header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(trip.city, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy)
                    Text(
                        if (trip.isMultiDay) "${trip.startDate} · ${trip.numberOfDays} days" else trip.startDate,
                        fontSize = 15.sp, color = TripTheme.textSecondary,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Trip total", fontSize = 11.sp, color = TripTheme.textSecondary)
                    Text(trip.totalTripCost, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy)
                }
            }

            if (trip.isMultiDay) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    trip.days.indices.forEach { i ->
                        FilterChip(
                            selected = selectedDay == i,
                            onClick = { selectedDay = i },
                            label = { Text("Day ${i + 1}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TripTheme.coral, selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
            }

            // Day header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(day.date, fontSize = 15.sp, color = TripTheme.textSecondary, modifier = Modifier.weight(1f))
                Row(
                    Modifier.clip(RoundedCornerShape(TripTheme.buttonRadius)).background(TripTheme.coral).padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(weatherIcon(day.weather.condition), null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("${day.weather.temperature.toInt()}°C", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }

            // Timeline
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                day.slots.forEachIndexed { index, slot ->
                    TimeSlotCard(slot)
                    val leg = legs.getOrNull(index)
                    if (index < day.slots.size - 1 && !leg.isNullOrEmpty()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            Text(
                                leg, fontSize = 11.sp, color = TripTheme.textSecondary,
                                modifier = Modifier.clip(CircleShape).background(TripTheme.gray5).padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Packing list
            if (day.packingList.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.ShoppingBag, null, tint = TripTheme.navy, modifier = Modifier.size(18.dp))
                        Text("Packing List", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = TripTheme.navy)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        day.packingList.forEach { item ->
                            Text(
                                item, fontSize = 12.sp, color = TripTheme.coral,
                                modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(TripTheme.coral.copy(alpha = 0.12f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // Cost footer
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(TripTheme.cardRadius)).background(TripTheme.card).padding(TripTheme.padding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (trip.isMultiDay) "Day total" else "Total estimated cost", fontSize = 15.sp, color = TripTheme.textSecondary, modifier = Modifier.weight(1f))
                Text(day.totalEstimatedCost, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TripTheme.navy)
            }

            vm.errorMessage?.let { Text(it, color = Color.Red, fontSize = 13.sp) }

            // Actions
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!isReadOnly) {
                    PrimaryButton(
                        text = if (vm.didSave) "Saved" else "Save Trip",
                        icon = if (vm.didSave) Icons.Filled.CheckCircle else Icons.Filled.Bookmark,
                        enabled = !vm.didSave,
                        loading = vm.isSaving,
                        onClick = { auth.currentUser?.id?.let { vm.save(trip, it) } },
                        modifier = Modifier.weight(1f),
                    )
                }
                PrimaryButton(
                    text = "Share", icon = Icons.Filled.Share, modifier = Modifier.weight(1f),
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, vm.shareSummary(trip))
                        context.startActivity(Intent.createChooser(send, "Share trip"))
                    },
                )
            }

            SecondaryButton(
                text = "Add to Calendar", icon = Icons.Filled.CalendarMonth, loading = vm.isAddingToCalendar,
                onClick = {
                    if (vm.hasCalendarPermission()) vm.addToCalendar(trip)
                    else calendarPermission.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                },
            )
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this trip?") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    auth.currentUser?.id?.let { vm.delete(trip, it, onDeleted = onBack) }
                }) { Text("Delete", color = Color.Red) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } },
        )
    }

    vm.calendarMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { vm.calendarMessage = null },
            title = { Text("Calendar") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { vm.calendarMessage = null }) { Text("OK") } },
        )
    }
}
