package com.njxzu.tripin.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Central design tokens — light/pastel travel-app palette (same as the iOS Theme). */
object TripTheme {
    val coral = Color(0xFFFF6B6B)
    val coralDeep = Color(0xFFFF476B)
    val card = Color.White
    val navy = Color(0xFF2A2E43)
    val textPrimary = navy
    val textSecondary = Color(0xFF8A8FA3)
    val grouped = Color(0xFFF2F2F7)      // iOS systemGroupedBackground
    val gray6 = Color(0xFFF2F2F7)
    val gray5 = Color(0xFFE5E5EA)
    val gray4 = Color(0xFFD1D1D6)
    val success = Color(0xFF34C759)
    val yellow = Color(0xFFFFCC00)
    val orange = Color(0xFFFF9500)

    val cardRadius = 20.dp
    val buttonRadius = 16.dp
    val padding = 16.dp

    /** Soft pastel full-screen background. */
    val backgroundGradient = Brush.linearGradient(listOf(Color(0xFFFCF2F5), Color(0xFFF5F7FC)))

    /** Coral fill used on primary buttons, the tab bar, and accents. */
    val coralGradient = Brush.linearGradient(listOf(coral, coralDeep))
}

private val colors = lightColorScheme(
    primary = TripTheme.coral,
    onPrimary = Color.White,
    secondary = TripTheme.coralDeep,
    background = Color(0xFFFCF2F5),
    surface = Color.White,
    onSurface = TripTheme.navy,
    onBackground = TripTheme.navy,
    surfaceVariant = TripTheme.gray6,
    onSurfaceVariant = TripTheme.textSecondary,
    error = Color(0xFFFF3B30),
)

@Composable
fun TripInTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
