package com.njxzu.tripin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.njxzu.tripin.ui.theme.TripTheme

/** Bottom space each tab reserves so content clears the floating tab bar. */
val TabBarClearance = 96.dp

private data class TabItem(val tag: Int, val icon: ImageVector, val label: String)

private val tabs = listOf(
    TabItem(0, Icons.Filled.Home, "Home"),
    TabItem(1, Icons.Filled.Search, "Search"),
    TabItem(2, Icons.AutoMirrored.Filled.MenuBook, "Diary"),
    TabItem(3, Icons.Filled.NearMe, "Near Me"),
    TabItem(4, Icons.Filled.Bookmark, "Saved"),
)

/** Root container with a floating coral pill tab bar. */
@Composable
fun MainTabsScreen(nav: NavHostController) {
    var selection by rememberSaveable { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
        when (selection) {
            0 -> HomeScreen(nav, selectTab = { selection = it })
            1 -> SearchScreen(nav)
            2 -> DiaryScreen(nav)
            3 -> NearMeScreen(nav)
            else -> SavedTripsScreen(nav)
        }
        FloatingTabBar(selection, onSelect = { selection = it }, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/** Floating coral capsule with white icons; the selected icon sits on a white circle. */
@Composable
private fun FloatingTabBar(selection: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .navigationBarsPadding()
            .padding(start = 22.dp, end = 22.dp, bottom = 6.dp)
            .fillMaxWidth()
            .shadow(14.dp, CircleShape, spotColor = TripTheme.coral.copy(alpha = 0.6f), ambientColor = TripTheme.coral.copy(alpha = 0.4f))
            .clip(CircleShape)
            .background(TripTheme.coralGradient)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        tabs.forEach { item ->
            val selected = selection == item.tag
            Box(
                Modifier.weight(1f).height(44.dp).clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onSelect(item.tag) },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White))
                Icon(item.icon, contentDescription = item.label, tint = if (selected) TripTheme.coral else Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }
}
