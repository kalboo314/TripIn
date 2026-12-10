package com.njxzu.tripin.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.njxzu.tripin.ui.components.AuthTextField
import com.njxzu.tripin.ui.components.GradientBackground
import com.njxzu.tripin.ui.components.PrimaryButton
import com.njxzu.tripin.ui.navigation.LocalAuthViewModel
import com.njxzu.tripin.ui.theme.TripTheme

@Composable
fun LoginScreen(onRegister: () -> Unit) {
    val auth = LocalAuthViewModel.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { auth.errorMessage = null }

    GradientBackground {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(Modifier.padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.FlightTakeoff, null, tint = TripTheme.coral, modifier = Modifier.size(56.dp))
                Text("TripIn", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy)
                Text("Plan your perfect day, rain or shine.", fontSize = 15.sp, color = TripTheme.textSecondary)
            }

            FormCard {
                AuthTextField(email, { email = it }, "Email", Icons.Outlined.Email, keyboardType = KeyboardType.Email)
                AuthTextField(password, { password = it }, "Password", Icons.Outlined.Lock, isSecure = true)
                ErrorText(auth.errorMessage)
                PrimaryButton(
                    text = "Sign In",
                    onClick = { auth.signIn(email, password) },
                    enabled = email.isNotEmpty() && password.isNotEmpty(),
                    loading = auth.isLoading,
                )
            }

            SwitchAuthLink("Don't have an account?", "Register", onRegister)
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun RegisterScreen(onBack: () -> Unit) {
    val auth = LocalAuthViewModel.current
    var displayName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { auth.errorMessage = null }

    GradientBackground {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(Modifier.padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Create Account", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy)
                Text("Start planning smarter trips.", fontSize = 15.sp, color = TripTheme.textSecondary)
            }

            FormCard {
                AuthTextField(displayName, { displayName = it }, "Name", Icons.Outlined.Person)
                AuthTextField(email, { email = it }, "Email", Icons.Outlined.Email, keyboardType = KeyboardType.Email)
                AuthTextField(password, { password = it }, "Password", Icons.Outlined.Lock, isSecure = true)
                ErrorText(auth.errorMessage)
                PrimaryButton(
                    text = "Register",
                    onClick = { auth.signUp(email, password, displayName) },
                    enabled = displayName.isNotEmpty() && email.isNotEmpty() && password.isNotEmpty(),
                    loading = auth.isLoading,
                )
            }

            SwitchAuthLink("Already have an account?", "Sign In", onBack)
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun FormCard(content: @Composable () -> Unit) {
    Column(
        Modifier.padding(horizontal = TripTheme.padding).fillMaxWidth()
            .clip(RoundedCornerShape(TripTheme.cardRadius)).background(TripTheme.card).padding(TripTheme.padding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) { content() }
}

@Composable
private fun ErrorText(message: String?) {
    if (message != null) {
        Text(message, color = TripTheme.coral, fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SwitchAuthLink(prompt: String, action: String, onClick: () -> Unit) {
    Row(Modifier.clickable(onClick = onClick).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(prompt, color = TripTheme.textSecondary, fontSize = 15.sp)
        Text(action, color = TripTheme.coral, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

/** Shown when app/google-services.json hasn't been added yet. */
@Composable
fun FirebaseSetupScreen() {
    GradientBackground {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Icon(Icons.Filled.Settings, null, tint = TripTheme.coral, modifier = Modifier.size(52.dp))
            Text("Firebase isn't configured", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TripTheme.navy)
            Text(
                "Add your google-services.json to android/app/ (Firebase Console → Project settings → " +
                    "Your apps → Android app with package com.njxzu.tripin), then rebuild.",
                textAlign = TextAlign.Center, color = TripTheme.textSecondary,
            )
            Text("android/app/google-services.json", fontFamily = FontFamily.Monospace, color = TripTheme.navy)
        }
    }
}
