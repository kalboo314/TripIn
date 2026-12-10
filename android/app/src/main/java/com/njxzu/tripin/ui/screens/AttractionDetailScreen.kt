package com.njxzu.tripin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.maps.model.LatLng
import com.njxzu.tripin.config.Config
import com.njxzu.tripin.core.agent.AgentService
import com.njxzu.tripin.core.friendlyMessage
import com.njxzu.tripin.core.util.capitalizedWords
import com.njxzu.tripin.core.util.oneDecimal
import com.njxzu.tripin.model.Attraction
import com.njxzu.tripin.model.AttractionTips
import com.njxzu.tripin.ui.components.MapPin
import com.njxzu.tripin.ui.components.MapPreview
import com.njxzu.tripin.ui.components.Pill
import com.njxzu.tripin.ui.components.PrimaryButton
import com.njxzu.tripin.ui.components.RemotePhoto
import com.njxzu.tripin.ui.theme.TripTheme
import kotlinx.coroutines.launch

@Composable
fun AttractionDetailScreen(
    attraction: Attraction,
    onBack: () -> Unit,
    isInItinerary: Boolean = false,
    onAddToItinerary: ((Attraction) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var tips by remember { mutableStateOf<AttractionTips?>(null) }
    var isLoadingTips by remember { mutableStateOf(false) }
    var tipsError by remember { mutableStateOf<String?>(null) }
    var added by rememberSaveable { mutableStateOf(isInItinerary) }

    fun loadTips() {
        tipsError = null
        isLoadingTips = true
        scope.launch {
            try {
                tips = AgentService.attractionTips(attraction)
            } catch (e: Exception) {
                tipsError = friendlyMessage(e, "Couldn't load tips. Please try again.")
            } finally {
                isLoadingTips = false
            }
        }
    }

    Box(Modifier.fillMaxSize().background(TripTheme.grouped)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            RemotePhoto(attraction.photoUrl, Modifier.fillMaxWidth().height(280.dp))

            Column(
                Modifier.padding(TripTheme.padding).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Title + badges
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(attraction.name, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(attraction.category.capitalizedWords(), TripTheme.coral.copy(alpha = 0.15f), TripTheme.coral)
                        Icon(Icons.Filled.Star, null, tint = TripTheme.textSecondary, modifier = Modifier.size(14.dp))
                        Text(attraction.rating.oneDecimal(), fontSize = 12.sp, color = TripTheme.textSecondary)
                        Spacer(Modifier.weight(1f))
                        Text(attraction.estimatedCost, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TripTheme.textSecondary)
                    }
                }

                // Address / opening hours
                if (attraction.address.isNotEmpty() || attraction.openingHours.isNotEmpty()) {
                    Column(DetailCard, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (attraction.address.isNotEmpty()) InfoRow(Icons.Outlined.Place, attraction.address)
                        if (attraction.openingHours.isNotEmpty()) InfoRow(Icons.Outlined.Schedule, attraction.openingHours)
                    }
                }

                if (attraction.hasCoordinate && Config.hasMapsKey) {
                    MapPreview(
                        pins = listOf(MapPin(attraction.id, LatLng(attraction.latitude, attraction.longitude), attraction.name)),
                        height = 180.dp,
                        modifier = Modifier.clip(RoundedCornerShape(TripTheme.cardRadius)),
                    )
                }

                // AI tips
                val loadedTips = tips
                if (loadedTips != null) {
                    TipCard(Icons.Filled.Checkroom, "What to wear", loadedTips.wear)
                    TipCard(Icons.Filled.ShoppingBag, "What to bring", loadedTips.bring)
                    TipCard(Icons.Filled.EventAvailable, "Best time to visit", loadedTips.bestTime)
                } else {
                    PrimaryButton(
                        text = "Get AI Tips",
                        icon = Icons.Filled.AutoAwesome,
                        loading = isLoadingTips,
                        onClick = ::loadTips,
                    )
                    tipsError?.let { Text(it, fontSize = 13.sp, color = Color.Red) }
                }

                if (onAddToItinerary != null) {
                    PrimaryButton(
                        text = if (added) "Added to itinerary" else "Add to itinerary",
                        icon = if (added) Icons.Filled.CheckCircle else Icons.Filled.AddCircle,
                        onClick = {
                            onAddToItinerary(attraction)
                            added = !added
                        },
                    )
                }
            }
        }

        // Floating back button over the photo header
        IconButton(
            onClick = onBack,
            modifier = Modifier.statusBarsPadding().padding(8.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.35f)),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
        }
    }
}

private val DetailCard = Modifier
    .fillMaxWidth()
    .clip(RoundedCornerShape(TripTheme.cardRadius))
    .background(TripTheme.card)
    .padding(TripTheme.padding)

@Composable
private fun InfoRow(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = TripTheme.coral, modifier = Modifier.width(20.dp))
        Text(text, fontSize = 15.sp, color = TripTheme.navy)
    }
}

@Composable
private fun TipCard(icon: ImageVector, title: String, text: String) {
    Row(DetailCard, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = TripTheme.coral, modifier = Modifier.size(26.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy)
            Text(text, fontSize = 15.sp, color = TripTheme.textSecondary)
        }
    }
}
