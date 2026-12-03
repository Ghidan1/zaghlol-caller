package com.ahmed.zaghlolcaller

import android.app.Application
import com.ahmed.zaghlolcaller.data.FirebaseConfig
import com.google.firebase.FirebaseApp

/**
 * Application class. Firebase is initialized from google-services.json.
 *
 * v1.0.0 ships with a PLACEHOLDER google-services.json (fake project id),
 * so Firebase never crashes here: [FirebaseConfig.isConfigured] is false
 * and every Firebase call short-circuits to a "server not connected yet"
 * state. Swapping in the real file from the Firebase console is a
 * one-file change + rebuild — no code change.
 */
class ZaghlolCallerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            FirebaseApp.initializeApp(this)
        } catch (_: Exception) {
            // No usable Firebase config yet — the app runs in local-only mode.
        }
        FirebaseConfig.refresh(this)
    }
}
