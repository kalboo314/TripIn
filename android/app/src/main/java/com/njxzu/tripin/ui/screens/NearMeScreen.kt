package com.njxzu.tripin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.njxzu.tripin.core.location.LocationStatus
import com.njxzu.tripin.ui.components.AttractionCard
import com.njxzu.tripin.ui.components.GradientBackground
import com.njxzu.tripin.ui.components.PrimaryButton
import com.njxzu.tripin.ui.components.ScreenTitle
import com.njxzu.tripin.ui.components.hasLocationPermission
import com.njxzu.tripin.ui.components.openAppSettings
import com.njxzu.tripin.ui.components.rememberLocationPermissionRequest
import com.njxzu.tripin.ui.navigation.Routes
import com.njxzu.tripin.ui.theme.TripTheme
import com.njxzu.tripin.viewmodel.NearMeViewModel

@Composable
fun NearMeScreen(nav: NavHostController) {
    val vm: NearMeViewModel = viewModel()
    val context = LocalContext.current
    val requestLocation = rememberLocationPermissionRequest { granted ->
        if (granted) vm.loadNearbyRecommendations() else vm.markDenied()
    }
    val start = { if (context.hasLocationPermission()) vm.loadNearbyRecommendations() else requestLocation() }

    LaunchedEffect(Unit) { if (vm.detectedCity.isEmpty() && !vm.isLoading) start() }

    GradientBackground {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle("Near Me")
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = TripTheme.padding).padding(bottom = TabBarClearance + 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when {
                    vm.isLoading -> StateBlock {
                        CircularProgressIndicator(color = TripTheme.coral)
                        Text("Detecting your location…", color = TripTheme.textSecondary)
                    }
                    vm.status == LocationStatus.DENIED -> StateBlock {
                        StateIcon(Icons.Filled.LocationOff)
                        StateText(vm.errorMessage.ifEmpty { "Location access denied." })
                        OutlinedButton(onClick = { context.openAppSettings() }, border = BorderStroke(1.dp, TripTheme.coral.copy(alpha = 0.5f))) {
                            Text("Open Settings", color = TripTheme.coral)
                        }
                        OutlinedButton(onClick = start, border = BorderStroke(1.dp, TripTheme.coral.copy(alpha = 0.5f))) {
                            Text("Try Again", color = TripTheme.coral)
                        }
                    }
                    vm.errorMessage.isNotEmpty() -> StateBlock {
                        StateIcon(Icons.Outlined.WarningAmber)
                        StateText(vm.errorMessage)
                        OutlinedButton(onClick = start, border = BorderStroke(1.dp, TripTheme.coral.copy(alpha = 0.5f))) {
                            Text("Try Again", color = TripTheme.coral)
                        }
                    }
                    else -> {
                        Text("✅ You're in: ${vm.detectedCity}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy)
                        Text("Recommended for you today", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TripTheme.textSecondary)
                        if (vm.attractions.isEmpty()) {
                            Text("No recommendations found nearby.", color = TripTheme.textSecondary)
                        } else {
                            vm.attractions.forEach { a ->
                                AttractionCard(a, Modifier.clickable { nav.navigate(Routes.attraction(a)) })
                            }
                        }
                        PrimaryButton(
                            text = "Plan a full day here",
                            icon = Icons.Filled.AutoAwesome,
                            enabled = vm.detectedCity.isNotEmpty(),
                            onClick = { nav.navigate(Routes.agent(vm.detectedCity)) },
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StateBlock(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun StateIcon(icon: ImageVector) = Icon(icon, null, tint = TripTheme.textSecondary, modifier = Modifier.size(36.dp))

@Composable
private fun StateText(text: String) = Text(text, color = TripTheme.textSecondary, textAlign = TextAlign.Center)
