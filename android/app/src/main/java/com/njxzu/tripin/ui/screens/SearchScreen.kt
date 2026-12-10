package com.njxzu.tripin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.njxzu.tripin.core.util.capitalizedWords
import com.njxzu.tripin.model.WeatherData
import com.njxzu.tripin.ui.components.AttractionCard
import com.njxzu.tripin.ui.components.AuthTextField
import com.njxzu.tripin.ui.components.CenteredProgress
import com.njxzu.tripin.ui.components.DateField
import com.njxzu.tripin.ui.components.GradientBackground
import com.njxzu.tripin.ui.components.PrimaryButton
import com.njxzu.tripin.ui.components.RoundedField
import com.njxzu.tripin.ui.components.ScreenTitle
import com.njxzu.tripin.ui.components.cardSurface
import com.njxzu.tripin.ui.components.weatherIcon
import com.njxzu.tripin.ui.navigation.LocalAuthViewModel
import com.njxzu.tripin.ui.navigation.Routes
import com.njxzu.tripin.ui.theme.TripTheme
import com.njxzu.tripin.viewmodel.SearchViewModel
import java.text.DecimalFormat

private enum class PlanMode { MANUAL, AUTO }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(nav: NavHostController) {
    val auth = LocalAuthViewModel.current
    val vm: SearchViewModel = viewModel()
    var planMode by rememberSaveable { mutableStateOf(PlanMode.AUTO) }

    // Present a finished trip (manual build or auto generation).
    LaunchedEffect(vm.generatedTrip) {
        vm.generatedTrip?.let { trip ->
            vm.generatedTrip = null
            nav.navigate(Routes.itinerary(trip))
        }
    }

    GradientBackground {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle("Plan a Trip")
            Column(
                Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                    .padding(horizontal = TripTheme.padding).padding(bottom = TabBarClearance + 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AiBanner { nav.navigate(Routes.agent()) }

                InputCard(vm, planMode, onModeChange = { planMode = it }) {
                    if (planMode == PlanMode.MANUAL) vm.planMyDay()
                    else auth.currentUser?.id?.let(vm::autoPlan)
                }

                if (planMode == PlanMode.MANUAL) {
                    vm.weather?.let { WeatherChip(it, vm.recommendedCategory) }
                    if (vm.draft.isNotEmpty()) {
                        // Prominent "build" action shown once places are picked (inline because
                        // the floating tab bar covers the bottom of the screen).
                        PrimaryButton(
                            text = if (vm.isGenerating) "Building…"
                            else "Review & Build ${vm.numberOfDays}-Day Itinerary (${vm.draft.size})",
                            onClick = vm::buildManual,
                            loading = vm.isGenerating,
                            icon = Icons.Filled.Checklist,
                        )
                    }
                    ManualResults(vm, onOpen = { nav.navigate(Routes.attraction(it, fromSearch = true)) })
                }
            }
        }
    }
}

@Composable
private fun AiBanner(onClick: () -> Unit) {
    val shape = RoundedCornerShape(TripTheme.cardRadius)
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp)
            .shadow(8.dp, shape, spotColor = TripTheme.coral).clip(shape)
            .background(TripTheme.coralGradient).clickable(onClick = onClick).padding(TripTheme.padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.AutoAwesome, null, tint = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text("Chat with AI", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("Plan conversationally instead", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color.White.copy(alpha = 0.9f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InputCard(vm: SearchViewModel, planMode: PlanMode, onModeChange: (PlanMode) -> Unit, onPrimary: () -> Unit) {
    Column(Modifier.fillMaxWidth().cardSurface().padding(TripTheme.padding), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AuthTextField(vm.city, vm::updateCity, "City", Icons.Outlined.Place)

        // Dates
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DateField("From", vm.startDate, vm::updateStartDate)
            DateField("To", vm.endDate, { vm.endDate = it }, minDate = vm.startDate)
            Text(
                "${vm.numberOfDays} day${if (vm.numberOfDays > 1) "s" else ""}",
                fontSize = 12.sp, color = TripTheme.textSecondary,
            )
        }

        // Budget
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Set a daily budget", color = TripTheme.navy, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = vm.budgetEnabled, onCheckedChange = { vm.budgetEnabled = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = TripTheme.coral),
                )
            }
            if (vm.budgetEnabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CurrencyMenu(vm.currency) { vm.currency = it }
                    Box(Modifier.weight(1f))
                    var text by remember { mutableStateOf(DecimalFormat("#.##").format(vm.dailyBudget)) }
                    RoundedField(
                        value = text,
                        onValueChange = { v ->
                            text = v.filter { it.isDigit() || it == '.' }
                            text.toDoubleOrNull()?.let { vm.dailyBudget = it }
                        },
                        placeholder = "200000",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.width(150.dp),
                    )
                }
            }
        }

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            PlanMode.entries.forEachIndexed { i, mode ->
                SegmentedButton(
                    selected = planMode == mode,
                    onClick = { onModeChange(mode) },
                    shape = SegmentedButtonDefaults.itemShape(i, PlanMode.entries.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = TripTheme.coral.copy(alpha = 0.15f),
                        activeContentColor = TripTheme.coral,
                    ),
                ) { Text(if (mode == PlanMode.MANUAL) "Manual" else "Auto") }
            }
        }

        if (planMode == PlanMode.AUTO) {
            RoundedField(
                value = vm.preferences, onValueChange = { vm.preferences = it },
                placeholder = "Preferences (optional) — e.g. halal food, relaxed pace",
                singleLine = false, maxLines = 3,
            )
        }

        val busy = vm.isLoading || (planMode == PlanMode.AUTO && vm.isGenerating)
        PrimaryButton(
            text = when {
                !busy && planMode == PlanMode.MANUAL -> "Find Places to Pick"
                !busy -> if (vm.numberOfDays > 1) "Auto-Plan ${vm.numberOfDays}-Day Trip" else "Auto-Plan My Trip"
                planMode == PlanMode.AUTO -> vm.generationStage.ifEmpty { "Planning…" }
                else -> "Searching…"
            },
            onClick = onPrimary,
            enabled = vm.city.isNotBlank() && !vm.isGenerating,
            loading = busy,
        )

        vm.generateError?.let { Text(it, color = Color.Red, fontSize = 13.sp) }
    }
}

@Composable
private fun CurrencyMenu(selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.clip(RoundedCornerShape(8.dp)).clickable { expanded = true }.padding(vertical = 6.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(selected, color = TripTheme.coral, fontWeight = FontWeight.SemiBold)
            Icon(Icons.Filled.ArrowDropDown, null, tint = TripTheme.coral)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SearchViewModel.currencies.forEach { code ->
                DropdownMenuItem(text = { Text(code) }, onClick = { onSelect(code); expanded = false })
            }
        }
    }
}

@Composable
private fun WeatherChip(weather: WeatherData, category: String?) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(TripTheme.cardRadius)).background(TripTheme.coralGradient).padding(TripTheme.padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(weatherIcon(weather.condition), null, tint = Color.White)
        Column {
            Text("${weather.condition} · ${weather.temperature.toInt()}°C", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            category?.let { Text("Recommended: ${it.capitalizedWords()}", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp) }
        }
    }
}

@Composable
private fun ManualResults(vm: SearchViewModel, onOpen: (com.njxzu.tripin.model.Attraction) -> Unit) {
    val error = vm.errorMessage
    when {
        error != null -> StateMessage(Icons.Outlined.WarningAmber, error)
        vm.isLoading -> CenteredProgress(Modifier.padding(top = 10.dp), "Finding the best spots…")
        vm.hasSearched && vm.results.isEmpty() -> StateMessage(Icons.Outlined.Search, "No attractions found.\nTry another city.")
        !vm.hasSearched -> StateMessage(Icons.Outlined.TouchApp, "Tap “Find Places to Pick”, then add the spots you like.")
        else -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            vm.results.forEach { attraction ->
                // The "Add" button keeps its own taps; tapping elsewhere on the card opens detail.
                AttractionCard(
                    attraction,
                    Modifier.clickable { onOpen(attraction) },
                    isAdded = vm.inDraft(attraction),
                    onAdd = { vm.toggleDraft(attraction) },
                )
            }
        }
    }
}

@Composable
private fun StateMessage(icon: ImageVector, title: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = TripTheme.textSecondary, modifier = Modifier.size(36.dp))
        Text(title, color = TripTheme.textSecondary, textAlign = TextAlign.Center)
    }
}
