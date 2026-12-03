package com.ahmed.zaghlolcaller.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.telephony.TelephonyManager
import com.ahmed.zaghlolcaller.data.LocalStore

/**
 * Listens for incoming calls and hands them to [CallerIdService].
 *
 * The service is only started when the user enabled the popup AND granted
 * the overlay permission (SYSTEM_ALERT_WINDOW). Holding that permission is
 * also what lets the app start a foreground service from the background
 * on Android 12+, so the popup can appear while the phone rings.
 */
class CallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val store = LocalStore(context)
        if (!store.popupEnabled) return

        if (state == TelephonyManager.EXTRA_STATE_IDLE) {
            try {
                context.stopService(Intent(context, CallerIdService::class.java))
            } catch (_: Exception) {
            }
            return
        }
        if (state != TelephonyManager.EXTRA_STATE_RINGING) return
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
            ?.takeIf { it.isNotBlank() } ?: return
        if (!Settings.canDrawOverlays(context)) return

        val svc = Intent(context, CallerIdService::class.java).apply {
            putExtra(CallerIdService.EXTRA_NUMBER, number)
            putExtra(CallerIdService.EXTRA_STATE, state)
        }
        try {
            context.startForegroundService(svc)
        } catch (_: Exception) {
            // No popup this call — the in-app screens still work.
        }
    }
}
