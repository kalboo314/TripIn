package com.njxzu.tripin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.njxzu.tripin.ui.navigation.AppRoot
import com.njxzu.tripin.ui.theme.TripInTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TripInTheme {
                AppRoot()
            }
        }
    }
}
