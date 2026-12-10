package com.njxzu.tripin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.njxzu.tripin.core.friendlyMessage
import com.njxzu.tripin.core.network.PlacesService
import com.njxzu.tripin.model.Attraction
import com.njxzu.tripin.model.Trip
import com.njxzu.tripin.ui.components.DateField
import com.njxzu.tripin.ui.components.InfoStateView
import com.njxzu.tripin.ui.components.PrimaryButton
import com.njxzu.tripin.ui.components.RemotePhoto
import com.njxzu.tripin.ui.components.RoundedField
import com.njxzu.tripin.ui.navigation.LocalAuthViewModel
import com.njxzu.tripin.ui.theme.TripTheme
import com.njxzu.tripin.viewmodel.TripBuilderViewModel
import kotlinx.coroutines.launch

private sealed interface PickerMode {
    data object Add : PickerMode
    data class Replace(val slotId: String) : PickerMode
}

@Composable
fun EditItineraryScreen(trip: Trip, onCancel: () -> Unit, onSaved: (Trip) -> Unit) {
    val auth = LocalAuthViewModel.current
    val vm: TripBuilderViewModel = viewModel(key = "edit-${trip.id}") { TripBuilderViewModel(trip) }
    var pickerMode by remember { mutableStateOf<PickerMode?>(null) }

    TopBarScaffold(title = "Edit Trip", onBack = onCancel, backLabel = "Cancel") { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { SectionLabel("Trip") }
            item {
                Column(FormSection, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    RoundedField(vm.city, { vm.city = it }, "City")
                    DateField("Date", vm.date, { vm.date = it })
                }
            }

            item { SectionLabel("Places") }
            items(vm.slots, key = { it.id }) { slot ->
                val index = vm.slots.indexOfFirst { it.id == slot.id }
                Row(FormSection, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(slot.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TripTheme.navy)
                        Text("${slot.time}–${slot.endTime}", fontSize = 12.sp, color = TripTheme.textSecondary)
                    }
                    IconButton(onClick = { vm.move(index, index - 1) }, enabled = index > 0) {
                        Icon(Icons.Filled.KeyboardArrowUp, "Move up")
                    }
                    IconButton(onClick = { vm.move(index, index + 1) }, enabled = index < vm.slots.size - 1) {
                        Icon(Icons.Filled.KeyboardArrowDown, "Move down")
                    }
                    IconButton(onClick = { pickerMode = PickerMode.Replace(slot.id) }) {
                        Icon(Icons.Filled.SwapHoriz, "Replace", tint = TripTheme.coral)
                    }
                    IconButton(onClick = { vm.remove(slot.id) }) {
                        Icon(Icons.Filled.Delete, "Remove", tint = Color(0xFFFF3B30))
                    }
                }
            }
            item {
                Row(
                    FormSection.clickable { pickerMode = PickerMode.Add },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Add, null, tint = TripTheme.coral)
                    Text("Add place", color = TripTheme.coral, fontWeight = FontWeight.Medium)
                }
            }

            vm.errorMessage?.let { msg -> item { Text(msg, color = Color.Red, fontSize = 13.sp) } }

            item {
                PrimaryButton(
                    text = "Save Changes",
                    loading = vm.isSaving,
                    enabled = vm.slots.isNotEmpty(),
                    onClick = { auth.currentUser?.id?.let { vm.save(it, onSaved) } },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }

    pickerMode?.let { mode ->
        PlacePickerDialog(
            city = vm.city,
            onDismiss = { pickerMode = null },
            onSelect = { attraction ->
                when (mode) {
                    PickerMode.Add -> vm.addAttraction(attraction)
                    is PickerMode.Replace -> vm.replace(mode.slotId, attraction)
                }
                pickerMode = null
            },
        )
    }
}

private val FormSection = Modifier
    .fillMaxWidth()
    .clip(RoundedCornerShape(12.dp))
    .background(TripTheme.card)
    .padding(horizontal = 14.dp, vertical = 10.dp)

@Composable
private fun SectionLabel(text: String) {
    Text(text.uppercase(), fontSize = 12.sp, color = TripTheme.textSecondary, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
}

/** A searchable place picker. Calls [onSelect] with the chosen attraction. */
@Composable
private fun PlacePickerDialog(city: String, onDismiss: () -> Unit, onSelect: (Attraction) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Attraction>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun search() {
        val trimmed = query.trim()
        error = null
        isLoading = true
        scope.launch {
            try {
                results = PlacesService.searchAttractions(trimmed.ifEmpty { "tourist attraction" }, city, 12)
            } catch (e: Exception) {
                error = friendlyMessage(e, "Search failed. Please try again.")
                results = emptyList()
            } finally {
                isLoading = false
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        TopBarScaffold(title = "Pick a place", onBack = onDismiss, backLabel = "Cancel") { padding ->
            Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        placeholder = { Text("Search places (e.g. cafe, museum)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { search() }),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = TripTheme.coral, cursorColor = TripTheme.coral),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = ::search) { Text("Search", color = TripTheme.coral) }
                }
                val err = error
                when {
                    isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = TripTheme.coral)
                    }
                    err != null -> InfoStateView(Icons.Outlined.WarningAmber, err, tint = TripTheme.coral)
                    results.isEmpty() -> InfoStateView(
                        Icons.Outlined.Search, "Search for a place to add",
                        message = "Try \"museum\", \"park\" or \"restaurant\" in $city.",
                    )
                    else -> LazyColumn {
                        items(results, key = { it.id }) { a ->
                            Row(
                                Modifier.fillMaxWidth().clickable { onSelect(a) }.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                RemotePhoto(a.photoUrl, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(a.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TripTheme.navy)
                                    Text(a.address, fontSize = 12.sp, color = TripTheme.textSecondary, maxLines = 1)
                                }
                                Text(a.estimatedCost, fontSize = 12.sp, color = TripTheme.textSecondary)
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}
