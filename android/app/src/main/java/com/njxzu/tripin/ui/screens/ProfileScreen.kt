package com.njxzu.tripin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.njxzu.tripin.core.ml.PacePreferences
import com.njxzu.tripin.core.ml.UserPace
import com.njxzu.tripin.ui.components.GradientBackground
import com.njxzu.tripin.ui.components.PrimaryButton
import com.njxzu.tripin.ui.components.cardSurface
import com.njxzu.tripin.ui.navigation.LocalAuthViewModel
import com.njxzu.tripin.ui.theme.TripTheme

@Composable
fun ProfileScreen(onDone: () -> Unit) {
    val auth = LocalAuthViewModel.current
    val pace by PacePreferences.pace.collectAsState()

    val name = auth.currentUser?.displayName.orEmpty().ifEmpty { "Traveler" }
    val email = auth.currentUser?.email.orEmpty()
    val initial = (name.firstOrNull() ?: email.firstOrNull() ?: 'U').uppercaseChar().toString()

    TopBarScaffold(
        title = "Profile",
        onBack = onDone,
        actions = { TextButton(onClick = onDone) { Text("Done", color = TripTheme.coral) } },
    ) { padding ->
        GradientBackground(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(TripTheme.padding).padding(top = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Box(
                    Modifier.size(96.dp)
                        .shadow(12.dp, CircleShape, spotColor = TripTheme.coral.copy(alpha = 0.4f))
                        .background(TripTheme.coralGradient, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(initial, fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy)
                    if (email.isNotEmpty()) Text(email, fontSize = 15.sp, color = TripTheme.textSecondary)
                }

                Column(Modifier.fillMaxWidth().cardSurface()) {
                    InfoLine(Icons.Filled.Person, "Name", name)
                    HorizontalDivider(Modifier.padding(start = 48.dp))
                    InfoLine(Icons.Filled.Email, "Email", email.ifEmpty { "—" })
                }

                Column(Modifier.fillMaxWidth().cardSurface()) {
                    Text(
                        "Travel Pace", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                    )
                    UserPace.entries.forEachIndexed { index, option ->
                        val selected = option == pace
                        Row(
                            Modifier.fillMaxWidth().clickable { PacePreferences.set(option) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(option.displayName, fontSize = 16.sp, color = TripTheme.navy)
                                Text(option.description, fontSize = 12.sp, color = TripTheme.textSecondary)
                            }
                            Icon(
                                if (selected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                                contentDescription = if (selected) "Selected" else null,
                                tint = if (selected) TripTheme.coral else TripTheme.gray4,
                            )
                        }
                        if (index < UserPace.entries.size - 1) HorizontalDivider(Modifier.padding(start = 16.dp))
                    }
                    Text(
                        "Affects how long the app estimates you'll spend at each attraction.",
                        fontSize = 12.sp, color = TripTheme.textSecondary,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
                    )
                }

                PrimaryButton(
                    text = "Sign Out",
                    icon = Icons.AutoMirrored.Filled.Logout,
                    onClick = {
                        auth.signOut()
                        onDone()
                    },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun InfoLine(icon: ImageVector, title: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = TripTheme.coral, modifier = Modifier.width(24.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, color = TripTheme.textSecondary)
        Spacer(Modifier.weight(1f))
        Text(value, color = TripTheme.navy, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
