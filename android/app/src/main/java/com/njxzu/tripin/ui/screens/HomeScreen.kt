package com.njxzu.tripin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.njxzu.tripin.ui.components.AttractionCard
import com.njxzu.tripin.ui.components.CenteredProgress
import com.njxzu.tripin.ui.components.GradientBackground
import com.njxzu.tripin.ui.components.SavedTripCard
import com.njxzu.tripin.ui.components.hasLocationPermission
import com.njxzu.tripin.ui.components.rememberLocationPermissionRequest
import com.njxzu.tripin.ui.navigation.LocalAuthViewModel
import com.njxzu.tripin.ui.navigation.Routes
import com.njxzu.tripin.ui.theme.TripTheme
import com.njxzu.tripin.viewmodel.HomeViewModel
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(nav: NavHostController, selectTab: (Int) -> Unit) {
    val auth = LocalAuthViewModel.current
    val vm: HomeViewModel = viewModel(key = "home")
    val context = LocalContext.current
    val uid = auth.currentUser?.id

    var askedLocation by rememberSaveable { mutableStateOf(false) }
    val requestLocation = rememberLocationPermissionRequest { vm.loadRecommended() }

    LaunchedEffect(Unit) {
        uid?.let(vm::loadSavedTrips)
        // Try the user's current city; the VM falls back to a popular default when denied.
        if (context.hasLocationPermission() || askedLocation) {
            vm.loadRecommended()
        } else {
            askedLocation = true
            requestLocation()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { uid?.let(vm::loadSavedTrips) }

    GradientBackground {
        PullToRefreshBox(
            isRefreshing = vm.isLoading && vm.savedTrips.isNotEmpty(),
            onRefresh = { uid?.let(vm::loadSavedTrips) },
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                    .padding(horizontal = TripTheme.padding).padding(top = 8.dp, bottom = TabBarClearance + 24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Header(
                    name = auth.currentUser?.displayName.orEmpty(),
                    email = auth.currentUser?.email.orEmpty(),
                    onProfile = { nav.navigate(Routes.PROFILE) },
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Tile(Icons.Filled.Search, "Search") { selectTab(1) }
                    Tile(Icons.Filled.PhotoCamera, "Photo") { nav.navigate(Routes.PHOTO) }
                    Tile(Icons.Filled.NearMe, "Near Me") { selectTab(3) }
                    Tile(Icons.Filled.AutoAwesome, "AI Agent") { nav.navigate(Routes.agent()) }
                }

                // Recommendations
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (vm.recommendedCity.isEmpty()) "Recommendations" else "Recommended in ${vm.recommendedCity}",
                            fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy, modifier = Modifier.weight(1f),
                        )
                        Text(
                            "See all", color = TripTheme.coral, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                            modifier = Modifier.clickable { selectTab(1) }.padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
                        )
                    }
                    when {
                        vm.isLoadingRecommended && vm.recommendedPlaces.isEmpty() -> CenteredProgress()
                        vm.recommendedPlaces.isEmpty() -> Text(
                            "Couldn't load recommendations right now.", color = TripTheme.textSecondary, fontSize = 15.sp,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        )
                        else -> vm.recommendedPlaces.forEach { attraction ->
                            AttractionCard(attraction, Modifier.clickable { nav.navigate(Routes.attraction(attraction)) })
                        }
                    }
                }

                // Saved trips
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Saved Trips", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy)
                    when {
                        vm.isLoading && vm.savedTrips.isEmpty() -> CenteredProgress()
                        vm.savedTrips.isEmpty() -> Column(
                            Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                if (vm.errorMessage == null) Icons.Outlined.BookmarkBorder else Icons.Filled.WifiOff, null,
                                tint = TripTheme.textSecondary, modifier = Modifier.size(30.dp),
                            )
                            Text(
                                vm.errorMessage ?: "No saved trips yet.\nPlan a day to get started.",
                                color = TripTheme.textSecondary, fontSize = 15.sp, textAlign = TextAlign.Center,
                            )
                        }
                        else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 4.dp)) {
                            items(vm.savedTrips, key = { it.id }) { trip ->
                                SavedTripCard(
                                    trip,
                                    Modifier.width(280.dp).clickable { nav.navigate(Routes.itinerary(trip, readOnly = true)) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(name: String, email: String, onProfile: () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (name.isEmpty()) "Hi there" else "Hi, $name", color = TripTheme.textSecondary, fontSize = 15.sp)
            Text(timeGreeting(), fontSize = 32.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy)
        }
        val initial = (name.firstOrNull() ?: email.firstOrNull() ?: 'U').uppercaseChar().toString()
        Box(
            Modifier.size(44.dp).shadow(8.dp, CircleShape, spotColor = TripTheme.coral).clip(CircleShape)
                .background(TripTheme.coralGradient).clickable(onClick = onProfile),
            contentAlignment = Alignment.Center,
        ) { Text(initial, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp) }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Tile(icon: ImageVector, title: String, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val shape = RoundedCornerShape(16.dp)
        Box(
            Modifier.size(56.dp).shadow(3.dp, shape).clip(shape).background(TripTheme.card)
                .border(1.dp, TripTheme.coral.copy(alpha = 0.25f), shape),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = TripTheme.coral) }
        Text(title, fontSize = 12.sp, color = TripTheme.textSecondary)
    }
}

private fun timeGreeting(): String = when (LocalTime.now().hour) {
    in 5 until 12 -> "Good morning!"
    in 12 until 17 -> "Good afternoon!"
    in 17 until 21 -> "Good evening!"
    else -> "Good night!"
}
