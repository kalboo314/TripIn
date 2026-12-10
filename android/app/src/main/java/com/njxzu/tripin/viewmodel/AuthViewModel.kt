package com.njxzu.tripin.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.njxzu.tripin.TripInApp
import com.njxzu.tripin.core.firebase.AuthService
import com.njxzu.tripin.core.friendlyMessage
import com.njxzu.tripin.model.AppUser
import kotlinx.coroutines.launch

class AuthViewModel : ViewModel() {
    var currentUser by mutableStateOf<AppUser?>(null)
        private set
    var isAuthenticated by mutableStateOf(false)
        private set
    /** False until Firebase reports the persisted session, so Login doesn't flash on launch. */
    var authResolved by mutableStateOf(false)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)

    init {
        if (TripInApp.instance.isFirebaseConfigured) {
            viewModelScope.launch {
                AuthService.authState().collect { user ->
                    // Keep the name set during sign-up; the listener can fire before the profile update lands.
                    val keep = user != null && user.displayName.isEmpty() && currentUser?.id == user.id
                    currentUser = if (keep) currentUser else user
                    isAuthenticated = user != null
                    authResolved = true
                }
            }
        } else {
            authResolved = true
        }
    }

    fun signIn(email: String, password: String) = run {
        val user = AuthService.signIn(email.trim(), password)
        currentUser = user
        isAuthenticated = true
    }

    fun signUp(email: String, password: String, displayName: String) = run {
        val user = AuthService.signUp(email.trim(), password, displayName.trim())
        currentUser = user
        isAuthenticated = true
    }

    fun signOut() {
        try {
            AuthService.signOut()
            currentUser = null
            isAuthenticated = false
        } catch (e: Exception) {
            errorMessage = "Could not sign out. Please try again."
        }
    }

    private fun run(block: suspend () -> Unit) {
        errorMessage = null
        isLoading = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                errorMessage = friendlyMessage(e)
            } finally {
                isLoading = false
            }
        }
    }
}
