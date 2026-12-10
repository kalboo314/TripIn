package com.njxzu.tripin

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp

class TripInApp : Application() {
    /** False when app/google-services.json is missing; the UI shows setup instructions instead. */
    var isFirebaseConfigured = false
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        isFirebaseConfigured = runCatching { FirebaseApp.initializeApp(this) != null }
            .onFailure { Log.e("TripInApp", "Firebase init failed", it) }
            .getOrDefault(false) || FirebaseApp.getApps(this).isNotEmpty()
    }

    companion object {
        lateinit var instance: TripInApp
            private set
    }
}
