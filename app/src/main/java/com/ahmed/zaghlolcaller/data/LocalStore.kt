package com.ahmed.zaghlolcaller.data

import android.content.Context
import android.content.SharedPreferences

/**
 * On-device settings + identity, kept in SharedPreferences (no server).
 * The server only ever sees what the consent screen lists.
 */
class LocalStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("zaghlol_caller", Context.MODE_PRIVATE)

    var myNumber: String
        get() = prefs.getString(KEY_MY_NUMBER, "") ?: ""
        set(v) = prefs.edit().putString(KEY_MY_NUMBER, normalizeNumber(v)).apply()

    var displayName: String
        get() = prefs.getString(KEY_DISPLAY_NAME, "") ?: ""
        set(v) = prefs.edit().putString(KEY_DISPLAY_NAME, v).apply()

    /** True once the user accepted the consent screen. */
    var consentGiven: Boolean
        get() = prefs.getBoolean(KEY_CONSENT, false)
        set(v) = prefs.edit().putBoolean(KEY_CONSENT, v).apply()

    /** True once the first contacts upload succeeded. */
    var contactsUploaded: Boolean
        get() = prefs.getBoolean(KEY_UPLOADED, false)
        set(v) = prefs.edit().putBoolean(KEY_UPLOADED, v).apply()

    var lastUploadAt: Long
        get() = prefs.getLong(KEY_LAST_UPLOAD, 0L)
        set(v) = prefs.edit().putLong(KEY_LAST_UPLOAD, v).apply()

    /** E.164 numbers from my last successful upload (for savedBy cleanup). */
    var lastUploadedNumbers: Set<String>
        get() = prefs.getStringSet(KEY_LAST_UPLOADED, emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet(KEY_LAST_UPLOADED, v).apply()

    /** Who saved my number at the last refresh, as "uid|displayName" entries
     *  (for "who deleted my number" — previous savers minus current savers). */
    var lastSavers: Set<String>
        get() = prefs.getStringSet(KEY_LAST_SAVERS, emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet(KEY_LAST_SAVERS, v).apply()

    /** Caller-ID popup on/off. */
    var popupEnabled: Boolean
        get() = prefs.getBoolean(KEY_POPUP, true)
        set(v) = prefs.edit().putBoolean(KEY_POPUP, v).apply()

    /** Contacts sync on/off (off = never upload, delete server copy on opt-out). */
    var syncEnabled: Boolean
        get() = prefs.getBoolean(KEY_SYNC, true)
        set(v) = prefs.edit().putBoolean(KEY_SYNC, v).apply()

    /** True once the first-run onboarding was finished or skipped. */
    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING, false)
        set(v) = prefs.edit().putBoolean(KEY_ONBOARDING, v).apply()

    /** My own votes, kept locally too so the UI works offline. */
    fun myVote(number: String): String? =
        prefs.getString(KEY_VOTE_PREFIX + normalizeNumber(number), null)

    fun setMyVote(number: String, vote: String?) {
        val e = prefs.edit()
        val key = KEY_VOTE_PREFIX + normalizeNumber(number)
        if (vote == null) e.remove(key) else e.putString(key, vote)
        e.apply()
    }

    /** Local-only spam list (numbers I tagged while the server was offline). */
    fun localSpamNumbers(): Set<String> =
        prefs.getStringSet(KEY_LOCAL_SPAM, emptySet()) ?: emptySet()

    fun setLocalSpam(number: String, spam: Boolean) {
        val set = localSpamNumbers().toMutableSet()
        val n = normalizeNumber(number)
        if (spam) set.add(n) else set.remove(n)
        prefs.edit().putStringSet(KEY_LOCAL_SPAM, set).apply()
    }

    fun clearIdentity() {
        prefs.edit()
            .remove(KEY_MY_NUMBER)
            .remove(KEY_DISPLAY_NAME)
            .remove(KEY_CONSENT)
            .remove(KEY_UPLOADED)
            .remove(KEY_LAST_UPLOAD)
            .remove(KEY_LAST_UPLOADED)
            .remove(KEY_LAST_SAVERS)
            .apply()
    }

    companion object {
        private const val KEY_MY_NUMBER = "my_number"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_CONSENT = "consent_given"
        private const val KEY_UPLOADED = "contacts_uploaded"
        private const val KEY_LAST_UPLOAD = "last_upload_at"
        private const val KEY_LAST_UPLOADED = "last_uploaded_numbers"
        private const val KEY_LAST_SAVERS = "last_savers"
        private const val KEY_POPUP = "popup_enabled"
        private const val KEY_SYNC = "sync_enabled"
        private const val KEY_ONBOARDING = "onboarding_done"
        private const val KEY_VOTE_PREFIX = "vote_"
        private const val KEY_LOCAL_SPAM = "local_spam"
    }
}
