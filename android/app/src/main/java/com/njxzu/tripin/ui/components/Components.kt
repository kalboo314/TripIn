package com.njxzu.tripin.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.njxzu.tripin.ui.theme.TripTheme

/** Full-screen soft pastel background. */
@Composable
fun GradientBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(TripTheme.backgroundGradient), content = content)
}

/** Standard white card surface with rounded corners + soft shadow. */
fun Modifier.cardSurface(radius: Dp = TripTheme.cardRadius, elevation: Dp = 6.dp): Modifier =
    this
        .shadow(elevation, RoundedCornerShape(radius), ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.12f))
        .clip(RoundedCornerShape(radius))
        .background(TripTheme.card)

/** Coral gradient, full-width primary action button. */
@Composable
fun PrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    val shape = RoundedCornerShape(TripTheme.buttonRadius)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .alpha(if (enabled) 1f else 0.5f)
            .shadow(if (pressed) 2.dp else 8.dp, shape, spotColor = TripTheme.coral.copy(alpha = 0.45f), ambientColor = TripTheme.coral.copy(alpha = 0.3f))
            .clip(shape)
            .background(TripTheme.coralGradient)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 15.dp, horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides Color.White,
            androidx.compose.material3.LocalTextStyle provides androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold, color = Color.White,
            ),
        ) { content() }
    }
}

/** Primary button with a label, optional leading icon, and a loading state. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
) {
    PrimaryButton(onClick = onClick, modifier = modifier, enabled = enabled && !loading) {
        if (loading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            if (text.isNotEmpty()) {
                Text(text, modifier = Modifier.padding(start = 8.dp), maxLines = 1)
            }
        } else {
            icon?.let { Icon(it, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(20.dp)) }
            Text(text, maxLines = 1)
        }
    }
}

/** Soft coral-tinted outline button for secondary actions on light backgrounds. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(TripTheme.buttonRadius),
        border = BorderStroke(1.dp, TripTheme.coral.copy(alpha = 0.35f)),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
            containerColor = TripTheme.coral.copy(alpha = 0.10f),
            contentColor = TripTheme.coral,
        ),
        contentPadding = PaddingValues(vertical = 13.dp, horizontal = 18.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(color = TripTheme.coral, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        } else {
            icon?.let { Icon(it, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(18.dp)) }
            Text(text, fontWeight = FontWeight.Bold)
        }
    }
}

/** Centered icon + title (+ optional message and retry action) for empty/error states. */
@Composable
fun InfoStateView(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    tint: Color = TripTheme.textSecondary,
    actionTitle: String? = null,
    action: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(46.dp))
        Text(title, color = TripTheme.navy, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, textAlign = TextAlign.Center)
        message?.let { Text(it, color = TripTheme.textSecondary, fontSize = 15.sp, textAlign = TextAlign.Center) }
        if (actionTitle != null && action != null) {
            OutlinedButton(onClick = action, border = BorderStroke(1.dp, TripTheme.coral.copy(alpha = 0.5f))) {
                Text(actionTitle, color = TripTheme.coral)
            }
        }
    }
}

/** Icon + text/secure field used on the auth and search screens. */
@Composable
fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    isSecure: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val shape = RoundedCornerShape(TripTheme.buttonRadius)
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = TripTheme.coral) },
        singleLine = true,
        visualTransformation = if (isSecure) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isSecure) KeyboardType.Password else keyboardType,
            autoCorrectEnabled = false,
        ),
        shape = shape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = TripTheme.gray6,
            unfocusedContainerColor = TripTheme.gray6,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = TripTheme.coral,
        ),
        modifier = modifier.fillMaxWidth().border(1.dp, TripTheme.gray4, shape),
    )
}

/** Small rounded pill label. */
@Composable
fun Pill(
    text: String,
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Row(
        modifier = modifier.clip(CircleShape).background(background).padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, null, tint = foreground, modifier = Modifier.size(11.dp).padding(end = 1.dp)) }
        if (icon != null) Box(Modifier.width(3.dp))
        Text(text, color = foreground, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Large left-aligned screen title used at the top of each tab. */
@Composable
fun ScreenTitle(title: String, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier = modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy, modifier = Modifier.weight(1f))
        actions()
    }
}

@Composable
fun CenteredProgress(modifier: Modifier = Modifier, label: String? = null) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(color = TripTheme.coral)
        label?.let { Text(it, color = TripTheme.textSecondary) }
    }
}

fun weatherIcon(condition: String): ImageVector = when (condition) {
    "Sunny" -> Icons.Filled.WbSunny
    "Rainy" -> Icons.Filled.Umbrella
    "Snowy" -> Icons.Filled.AcUnit
    else -> Icons.Filled.Cloud
}

/** A neutral filled text field matching the iOS rounded-border style. */
@Composable
fun RoundedField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardType: KeyboardType = KeyboardType.Text,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(12.dp)
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = TripTheme.textSecondary) },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        enabled = enabled,
        leadingIcon = leadingIcon?.let { { Icon(it, null, tint = TripTheme.coral) } },
        trailingIcon = trailing,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = shape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = TripTheme.card,
            unfocusedContainerColor = TripTheme.card,
            disabledContainerColor = TripTheme.card,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            cursorColor = TripTheme.coral,
        ),
        modifier = modifier.fillMaxWidth().border(1.dp, SolidColor(TripTheme.gray4), shape),
    )
}
