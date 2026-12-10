package com.njxzu.tripin.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.njxzu.tripin.core.friendlyMessage
import com.njxzu.tripin.core.location.LocationService
import com.njxzu.tripin.core.util.capitalizedWords
import com.njxzu.tripin.core.util.sceneEmoji
import com.njxzu.tripin.model.Attraction
import com.njxzu.tripin.model.CitySuggestion
import com.njxzu.tripin.ui.components.AttractionCard
import com.njxzu.tripin.ui.components.GradientBackground
import com.njxzu.tripin.ui.components.PhotoSourceTile
import com.njxzu.tripin.ui.components.PrimaryButton
import com.njxzu.tripin.ui.components.RoundedField
import com.njxzu.tripin.ui.components.SecondaryButton
import com.njxzu.tripin.ui.components.hasLocationPermission
import com.njxzu.tripin.ui.components.rememberLocationPermissionRequest
import com.njxzu.tripin.ui.components.rememberPhotoInput
import com.njxzu.tripin.ui.theme.TripTheme
import com.njxzu.tripin.viewmodel.PhotoSearchViewModel
import com.njxzu.tripin.viewmodel.SearchViewModel
import kotlinx.coroutines.launch

private enum class PhotoStep { PICK, CITY, RESULTS }

/** Photo → scene classification → city → matching attractions (iOS PhotoSearchView). */
@Composable
fun PhotoSearchScreen(onBack: () -> Unit, onOpenAttraction: (Attraction) -> Unit) {
    val vm: PhotoSearchViewModel = viewModel()
    val searchVm: SearchViewModel = viewModel(key = "photoSearch")
    var step by rememberSaveable { mutableStateOf(PhotoStep.PICK) }

    // The classified image lives in the ViewModel; if it's gone (process death) restart at step 1.
    if (step != PhotoStep.PICK && vm.selectedImage == null) step = PhotoStep.PICK

    val goBack: () -> Unit = {
        when (step) {
            PhotoStep.PICK -> onBack()
            PhotoStep.CITY -> step = PhotoStep.PICK
            PhotoStep.RESULTS -> step = PhotoStep.CITY
        }
    }
    BackHandler(enabled = step != PhotoStep.PICK, onBack = goBack)

    val title = when (step) {
        PhotoStep.PICK -> "Photo Search"
        PhotoStep.CITY -> "Choose City"
        PhotoStep.RESULTS -> searchVm.city.ifEmpty { "Results" }
    }

    TopBarScaffold(title = title, onBack = goBack) { padding ->
        GradientBackground(Modifier.fillMaxSize().padding(padding)) {
            when (step) {
                PhotoStep.PICK -> PickStep(vm) { step = PhotoStep.CITY }
                PhotoStep.CITY -> CityStep(vm, searchVm) {
                    vm.searchWithPhotoAndCity(searchVm)
                    step = PhotoStep.RESULTS
                }
                PhotoStep.RESULTS -> ResultsStep(searchVm, onOpenAttraction)
            }
        }
    }
}

@Composable
private fun PickStep(vm: PhotoSearchViewModel, onClassified: () -> Unit) {
    val photoInput = rememberPhotoInput { bitmap -> vm.classify(bitmap, onClassified) }
    Column(
        Modifier.fillMaxSize().padding(TripTheme.padding),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (photoInput.cameraAvailable) {
            PhotoSourceTile("Take a Photo", camera = true, height = 150.dp, onClick = photoInput.takePhoto)
        }
        PhotoSourceTile("Choose from Gallery", camera = false, height = 150.dp, onClick = photoInput.pickFromGallery)
        if (vm.isClassifying) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(18.dp), color = TripTheme.coral, strokeWidth = 2.dp)
                Text("Analyzing photo…", color = TripTheme.navy)
            }
        }
    }
}

@Composable
private fun CityStep(vm: PhotoSearchViewModel, searchVm: SearchViewModel, onSearch: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var locating by rememberSaveable { mutableStateOf(false) }
    var locationError by rememberSaveable { mutableStateOf<String?>(null) }

    fun useCurrentCity() {
        locating = true
        locationError = null
        scope.launch {
            try {
                val city = LocationService(context).requestCurrentCity()
                vm.selectCity(CitySuggestion(id = "", cityName = city, fullName = city))
            } catch (e: Exception) {
                locationError = friendlyMessage(e, "Couldn't detect your city. Please type one instead.")
            } finally {
                locating = false
            }
        }
    }
    val requestPermission = rememberLocationPermissionRequest { granted ->
        if (granted) useCurrentCity()
        else locationError = "Location access is off. Type a city instead, or enable location in Settings."
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(TripTheme.padding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            vm.selectedImage?.let { bitmap ->
                Image(
                    bitmap.asImageBitmap(), null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(120.dp).clip(RoundedCornerShape(16.dp)),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Scene detected", fontSize = 12.sp, color = TripTheme.textSecondary)
                Text(
                    "${sceneEmoji(vm.detectedScene)} ${vm.detectedScene.capitalizedWords()}",
                    fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TripTheme.navy,
                )
            }
        }

        Text("Where do you want to go?", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TripTheme.navy)

        RoundedField(
            value = vm.cityQuery,
            onValueChange = vm::onCityQueryChanged,
            placeholder = "Type a city…",
            leadingIcon = Icons.Outlined.Search,
            trailing = if (vm.cityQuery.isNotEmpty()) {
                { IconButton(onClick = vm::clearCity) { Icon(Icons.Filled.Cancel, "Clear", tint = TripTheme.textSecondary) } }
            } else null,
        )

        if (vm.isSearchingSuggestions) {
            CircularProgressIndicator(Modifier.size(22.dp), color = TripTheme.coral, strokeWidth = 2.dp)
        }
        if (vm.citySuggestions.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(TripTheme.buttonRadius)).background(TripTheme.card)) {
                vm.citySuggestions.forEach { suggestion ->
                    Text(
                        "📍 ${suggestion.fullName}", color = TripTheme.navy,
                        modifier = Modifier.fillMaxWidth().clickable { vm.selectCity(suggestion) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                    HorizontalDivider()
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).height(1.dp).background(Color.Gray.copy(alpha = 0.3f)))
            Text("Or use my location", fontSize = 12.sp, color = TripTheme.textSecondary)
            Box(Modifier.weight(1f).height(1.dp).background(Color.Gray.copy(alpha = 0.3f)))
        }

        SecondaryButton(
            text = if (locating) "Detecting your city…" else "Use Current Location",
            icon = Icons.Filled.MyLocation,
            enabled = !locating,
            onClick = { if (context.hasLocationPermission()) useCurrentCity() else requestPermission() },
        )
        locationError?.let { Text(it, fontSize = 13.sp, color = Color.Red) }

        PrimaryButton(
            text = "Find Places Like This Photo",
            loading = searchVm.isLoading,
            enabled = vm.selectedCity.isNotEmpty(),
            onClick = onSearch,
        )
    }
}

@Composable
private fun ResultsStep(searchVm: SearchViewModel, onOpenAttraction: (Attraction) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(TripTheme.padding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val error = searchVm.errorMessage
        when {
            searchVm.isLoading -> Column(
                Modifier.padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(color = TripTheme.coral)
                Text("Finding places…", color = TripTheme.navy)
            }
            error != null -> Text(error, color = TripTheme.textSecondary, modifier = Modifier.padding(top = 40.dp))
            searchVm.results.isEmpty() -> Text(
                "No places found. Try another city.", color = TripTheme.textSecondary,
                modifier = Modifier.padding(top = 40.dp),
            )
            else -> searchVm.results.forEach { attraction ->
                AttractionCard(attraction, Modifier.clickable { onOpenAttraction(attraction) })
            }
        }
    }
}
