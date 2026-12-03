package com.ahmed.zaghlolcaller.data

import android.content.Context
import com.google.firebase.FirebaseApp

/**
 * Detects whether a REAL Firebase project is wired in.
 *
 * v1.0.0 ships with a PLACEHOLDER google-services.json whose project id is
 * "zaghlol-caller-placeholder" and api key "PLACEHOLDER_API_KEY". When Ahmed
 * replaces that one file with the real file from the Firebase console and
 * rebuilds, [isConfigured] flips to true automatically — no code change.
 * Every repository call checks this first and returns a "not connected"
 * result instead of touching Firebase, so the app never crashes and the
 * screens can show a clear "server not connected yet" state.
 */
object FirebaseConfig {
    const val PLACEHOLDER_PROJECT_ID = "zaghlol-caller-placeholder"
    const val PLACEHOLDER_API_KEY = "PLACEHOLDER_API_KEY"

    @Volatile
    var isConfigured: Boolean = false
        private set

    fun refresh(context: Context) {
        isConfigured = try {
            val options = FirebaseApp.getInstance().options
            val projectId = options.projectId
            val apiKey = options.apiKey
            projectId != null && apiKey != null &&
                projectId != PLACEHOLDER_PROJECT_ID &&
                apiKey != PLACEHOLDER_API_KEY &&
                projectId.isNotBlank() &&
                apiKey.isNotBlank()
        } catch (_: Exception) {
            false
        }
    }
}
