package com.njxzu.tripin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.njxzu.tripin.ui.components.CenteredProgress
import com.njxzu.tripin.ui.components.InfoStateView
import com.njxzu.tripin.ui.components.SavedTripCard
import com.njxzu.tripin.ui.components.ScreenTitle
import com.njxzu.tripin.ui.navigation.LocalAuthViewModel
import com.njxzu.tripin.ui.navigation.Routes
import com.njxzu.tripin.ui.theme.TripTheme
import com.njxzu.tripin.viewmodel.HomeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedTripsScreen(nav: NavHostController) {
    val auth = LocalAuthViewModel.current
    val vm: HomeViewModel = viewModel(key = "saved")
    val uid = auth.currentUser?.id
    val load = { uid?.let(vm::loadSavedTrips); Unit }

    LaunchedEffect(Unit) { load() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { load() }

    Column(Modifier.fillMaxSize().background(TripTheme.grouped)) {
        ScreenTitle("Saved Trips")
        val error = vm.errorMessage
        when {
            vm.isLoading && vm.savedTrips.isEmpty() -> CenteredProgress(label = "Loading your trips…")
            error != null && vm.savedTrips.isEmpty() -> InfoStateView(
                icon = Icons.Filled.WifiOff, title = "Couldn't load trips", message = error,
                tint = TripTheme.coral, actionTitle = "Retry", action = load,
                modifier = Modifier.fillMaxSize().padding(bottom = TabBarClearance),
            )
            vm.savedTrips.isEmpty() -> InfoStateView(
                icon = Icons.Outlined.BookmarkBorder, title = "No saved trips yet",
                message = "Plan a day and tap Save Trip to keep it here.",
                modifier = Modifier.fillMaxSize().padding(bottom = TabBarClearance),
            )
            else -> PullToRefreshBox(isRefreshing = vm.isLoading, onRefresh = load, modifier = Modifier.fillMaxSize()) {
                LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = TabBarClearance + 24.dp)) {
                    items(vm.savedTrips, key = { it.id }) { trip ->
                        SwipeToDeleteRow(
                            onDelete = { uid?.let { vm.delete(trip, it) } },
                            modifier = Modifier.padding(vertical = 6.dp),
                        ) {
                            SavedTripCard(trip, Modifier.fillMaxWidth().clickable { nav.navigate(Routes.itinerary(trip, readOnly = true)) })
                        }
                    }
                }
            }
        }
    }

    // Delete failures surface as an alert while the list is showing.
    val deleteError = vm.errorMessage
    if (deleteError != null && vm.savedTrips.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { vm.errorMessage = null },
            title = { Text("Couldn't delete trip") },
            text = { Text(deleteError) },
            confirmButton = { TextButton(onClick = { vm.errorMessage = null }) { Text("OK") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteRow(onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        modifier = modifier,
        onDismiss = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onDelete()
            // Snap back; the row disappears when the list updates (or stays if the delete fails).
            scope.launch { state.reset() }
        },
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(TripTheme.cardRadius)).background(Color(0xFFFF3B30)).padding(end = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { Icon(Icons.Filled.Delete, "Delete", tint = Color.White) }
        },
    ) { content() }
}

