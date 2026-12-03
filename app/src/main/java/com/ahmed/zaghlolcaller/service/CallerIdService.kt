package com.ahmed.zaghlolcaller.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.ahmed.zaghlolcaller.data.ContactsHelper
import com.ahmed.zaghlolcaller.data.FirebaseRepo
import com.ahmed.zaghlolcaller.data.LocalStore
import com.ahmed.zaghlolcaller.data.RepoResult
import com.ahmed.zaghlolcaller.data.displayNumber
import com.ahmed.zaghlolcaller.data.normalizeNumber
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Foreground service that shows the caller-name overlay while the phone rings.
 *
 * Flow: [CallReceiver] gets PHONE_STATE RINGING -> starts this service ->
 * the overlay appears with the local contact name (or the raw number), then
 * the shared spam/safe tags load in the background and the badge updates.
 * On IDLE the overlay is removed and the service stops itself.
 *
 * Everything here is defensive: a lookup failure never crashes the call
 * screen — the popup simply shows the number.
 */
class CallerIdService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val repo = FirebaseRepo()
    private var windowManager: WindowManager? = null
    private var overlay: View? = null
    private var badgeView: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var autoDismiss: Runnable? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val state = intent?.getStringExtra(EXTRA_STATE).orEmpty()
        if (state == STATE_IDLE) {
            removeOverlay()
            stopSelf()
            return START_NOT_STICKY
        }
        val number = intent?.getStringExtra(EXTRA_NUMBER).orEmpty()
        if (number.isEmpty()) return START_NOT_STICKY
        try {
            startForeground(NOTIF_ID, buildNotification())
        } catch (_: Exception) {
            return START_NOT_STICKY
        }
        showOverlay(number)
        return START_NOT_STICKY
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "معرّف المتصل",
                NotificationManager.IMPORTANCE_LOW,
            )
            manager.createNotificationChannel(channel)
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("زغلول كولر")
            .setContentText("بيعرض اسم المتصل أثناء الرنين")
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .build()
    }

    private fun showOverlay(rawNumber: String) {
        removeOverlay()
        val number = normalizeNumber(rawNumber)
        val store = LocalStore(this)
        val localName = try {
            ContactsHelper.lookupName(this, number)
        } catch (_: Exception) {
            null
        }
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A2233"))
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#14B8A6"))
            }
        }
        val title = TextView(this).apply {
            text = "مكالمة واردة"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        val nameView = TextView(this).apply {
            text = localName ?: displayNumber(number)
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val numberView = TextView(this).apply {
            text = displayNumber(number)
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        }
        val badge = TextView(this).apply {
            text = "جارٍ التحقق…"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(0, dp(6), 0, 0)
        }
        badgeView = badge
        val close = Button(this).apply {
            text = "إغلاق"
            setTextColor(Color.parseColor("#14B8A6"))
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { removeOverlay(); stopSelf() }
        }
        root.addView(title)
        root.addView(nameView)
        root.addView(numberView)
        root.addView(badge)
        root.addView(close)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            android.graphics.PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = dp(48)
        }
        try {
            wm.addView(root, params)
            overlay = root
        } catch (_: Exception) {
            return
        }

        // Local spam list answers instantly.
        if (store.localSpamNumbers().contains(number)) {
            setBadge(spam = true, local = true)
        }

        // Shared tags load in the background (short timeout — never block the popup).
        scope.launch {
            val tags = withTimeoutOrNull(4000) {
                when (val r = repo.getTags(number, repo.currentUid())) {
                    is RepoResult.Ok -> r.value
                    else -> null
                }
            } ?: return@launch
            if (tags.spamCount > 0 && tags.spamCount >= tags.safeCount) setBadge(spam = true)
            else if (tags.safeCount > 0) setBadge(spam = false)
            else setBadge(spam = null)
        }

        // Safety net: never leave a stale popup on screen.
        autoDismiss = Runnable { removeOverlay(); stopSelf() }
        handler.postDelayed(autoDismiss!!, 45_000L)
    }

    /** spam=true -> red-ish spam badge, false -> safe badge, null -> hide badge. */
    private fun setBadge(spam: Boolean?, local: Boolean = false) {
        val badge = badgeView ?: return
        when (spam) {
            true -> {
                badge.text = if (local) "رقم مزعج — من قايمتك" else "رقم مزعج — بلّغ عنه أعضاء الدايرة"
                badge.setTextColor(Color.parseColor("#F87171"))
            }
            false -> {
                badge.text = "رقم آمن"
                badge.setTextColor(Color.parseColor("#22C55E"))
            }
            null -> badge.visibility = View.GONE
        }
    }

    private fun removeOverlay() {
        autoDismiss?.let { handler.removeCallbacks(it) }
        autoDismiss = null
        try {
            overlay?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        }
        overlay = null
        badgeView = null
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics,
        ).toInt()

    override fun onDestroy() {
        removeOverlay()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_NUMBER = "number"
        const val EXTRA_STATE = "state"
        const val STATE_IDLE = "IDLE"
        private const val NOTIF_ID = 1001
        private const val CHANNEL_ID = "zaghlol_caller_id"
    }
}
