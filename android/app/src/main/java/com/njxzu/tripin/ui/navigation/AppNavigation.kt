package com.njxzu.tripin.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.njxzu.tripin.TripInApp
import com.njxzu.tripin.core.util.NavStash
import com.njxzu.tripin.model.Attraction
import com.njxzu.tripin.model.Trip
import com.njxzu.tripin.ui.components.GradientBackground
import com.njxzu.tripin.ui.screens.AddDiaryEntryScreen
import com.njxzu.tripin.ui.screens.AgentChatScreen
import com.njxzu.tripin.ui.screens.AttractionDetailScreen
import com.njxzu.tripin.ui.screens.EditItineraryScreen
import com.njxzu.tripin.ui.screens.FirebaseSetupScreen
import com.njxzu.tripin.ui.screens.ItineraryScreen
import com.njxzu.tripin.ui.screens.LoginScreen
import com.njxzu.tripin.ui.screens.MainTabsScreen
import com.njxzu.tripin.ui.screens.PhotoSearchScreen
import com.njxzu.tripin.ui.screens.ProfileScreen
import com.njxzu.tripin.ui.screens.RegisterScreen
import com.njxzu.tripin.ui.theme.TripTheme
import com.njxzu.tripin.viewmodel.AuthViewModel
import com.njxzu.tripin.viewmodel.DiaryViewModel
import com.njxzu.tripin.viewmodel.SearchViewModel

val LocalAuthViewModel = staticCompositionLocalOf<AuthViewModel> { error("AuthViewModel not provided") }

object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val MAIN = "main"
    const val PROFILE = "profile"
    const val DIARY_ADD = "diary/add"
    const val PHOTO = "photo"

    const val AGENT = "agent?city={city}"
    fun agent(city: String? = null) = "agent?city=${Uri.encode(city.orEmpty())}"

    const val ATTRACTION = "attraction/{key}?fromSearch={fromSearch}"
    fun attraction(a: Attraction, fromSearch: Boolean = false) = "attraction/${NavStash.put(a)}?fromSearch=$fromSearch"

    const val ITINERARY = "itinerary/{key}?readOnly={readOnly}"
    fun itinerary(t: Trip, readOnly: Boolean = false) = "itinerary/${NavStash.put(t)}?readOnly=$readOnly"

    const val EDIT = "edit/{key}"
    fun edit(t: Trip) = "edit/${NavStash.put(t)}"

    /** savedStateHandle key the edit screen uses to hand the updated trip back. */
    const val RESULT_UPDATED_TRIP = "updatedTripKey"
}

@Composable
fun AppRoot() {
    if (!TripInApp.instance.isFirebaseConfigured) {
        FirebaseSetupScreen()
        return
    }
    val authViewModel: AuthViewModel = viewModel()
    CompositionLocalProvider(LocalAuthViewModel provides authViewModel) {
        when {
            !authViewModel.authResolved -> GradientBackground {
                CircularProgressIndicator(color = TripTheme.coral, modifier = Modifier.align(Alignment.Center))
            }
            authViewModel.isAuthenticated -> MainNavHost()
            else -> AuthNavHost()
        }
    }
}

@Composable
private fun AuthNavHost() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = Routes.LOGIN) {
        composable(Routes.LOGIN) { LoginScreen(onRegister = { nav.navigate(Routes.REGISTER) }) }
        composable(Routes.REGISTER) { RegisterScreen(onBack = { nav.popBackStack() }) }
    }
}

@Composable
private fun MainNavHost() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = Routes.MAIN) {
        composable(Routes.MAIN) { MainTabsScreen(nav) }

        composable(Routes.PROFILE) { ProfileScreen(onDone = { nav.popBackStack() }) }

        composable(
            Routes.AGENT,
            arguments = listOf(navArgument("city") { type = NavType.StringType; defaultValue = "" }),
        ) { entry ->
            AgentChatScreen(
                prefillCity = entry.arguments?.getString("city"),
                onBack = { nav.popBackStack() },
                onViewItinerary = { trip -> nav.navigate(Routes.itinerary(trip)) },
            )
        }

        composable(
            Routes.ATTRACTION,
            arguments = listOf(
                navArgument("key") { type = NavType.StringType },
                navArgument("fromSearch") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            val mainEntry = remember(entry) { nav.getBackStackEntry(Routes.MAIN) }
            val attraction = NavStash.get<Attraction>(entry.arguments?.getString("key"))
            if (attraction == null) {
                PopWhenMissing(nav)
                return@composable
            }
            val fromSearch = entry.arguments?.getBoolean("fromSearch") == true
            // "Add to itinerary" toggles the Search tab's draft, so share its ViewModel.
            val searchVm: SearchViewModel? = if (fromSearch) {
                viewModel(viewModelStoreOwner = mainEntry)
            } else null
            AttractionDetailScreen(
                attraction = attraction,
                onBack = { nav.popBackStack() },
                isInItinerary = searchVm?.inDraft(attraction) ?: false,
                onAddToItinerary = searchVm?.let { vm -> { a: Attraction -> vm.toggleDraft(a) } },
            )
        }

        composable(
            Routes.ITINERARY,
            arguments = listOf(
                navArgument("key") { type = NavType.StringType },
                navArgument("readOnly") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            val original = NavStash.get<Trip>(entry.arguments?.getString("key"))
            if (original == null) {
                PopWhenMissing(nav)
                return@composable
            }
            val updatedKey = entry.savedStateHandle.get<String>(Routes.RESULT_UPDATED_TRIP)
            val trip = NavStash.get<Trip>(updatedKey) ?: original
            ItineraryScreen(
                trip = trip,
                isReadOnly = entry.arguments?.getBoolean("readOnly") == true,
                onBack = { nav.popBackStack() },
                onEdit = { nav.navigate(Routes.edit(trip)) },
            )
        }

        composable(Routes.EDIT, arguments = listOf(navArgument("key") { type = NavType.StringType })) { entry ->
            val trip = NavStash.get<Trip>(entry.arguments?.getString("key"))
            if (trip == null) {
                PopWhenMissing(nav)
                return@composable
            }
            EditItineraryScreen(
                trip = trip,
                onCancel = { nav.popBackStack() },
                onSaved = { updated ->
                    nav.previousBackStackEntry?.savedStateHandle?.set(Routes.RESULT_UPDATED_TRIP, NavStash.put(updated))
                    nav.popBackStack()
                },
            )
        }

        composable(Routes.DIARY_ADD) { entry ->
            val mainEntry = remember(entry) { nav.getBackStackEntry(Routes.MAIN) }
            val diaryVm: DiaryViewModel = viewModel(viewModelStoreOwner = mainEntry)
            AddDiaryEntryScreen(viewModel = diaryVm, onDone = { nav.popBackStack() })
        }

        composable(Routes.PHOTO) {
            PhotoSearchScreen(
                onBack = { nav.popBackStack() },
                onOpenAttraction = { nav.navigate(Routes.attraction(it)) },
            )
        }
    }
}

/** Stashed objects don't survive process death; just go back if one is missing. */
@Composable
private fun PopWhenMissing(nav: NavHostController) {
    LaunchedEffect(Unit) { nav.popBackStack() }
    Box(Modifier.fillMaxSize())
}
