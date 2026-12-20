package dev.al.applock

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.biometrics.BiometricManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo

class LockService : AccessibilityService() {
    private val policy by lazy { LockPolicy(packageName) }
    private val apps by lazy { LockedApps(this) }
    private val handler = Handler(Looper.getMainLooper())
    private var shield: View? = null

    // If the lock screen never appears, go home rather than leave the screen blacked out.
    private val shieldTimeout = Runnable {
        performGlobalAction(GLOBAL_ACTION_HOME)
        cancelled()
    }

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // No shield here: it could draw over the keyguard and block PIN entry.
            policy.onScreenOff(locked())?.let { lock(it, shielded = false) }
        }
    }

    override fun onServiceConnected() {
        instance = this
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), RECEIVER_NOT_EXPORTED)
        // Lock an app already in front after a restart or reinstall.
        foregroundPackage(null)?.let { pkg -> policy.onForeground(pkg, locked())?.let(::lock) }
    }

    override fun onDestroy() {
        instance = null
        unregisterReceiver(screenOff)
        hideShield()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = foregroundPackage(event) ?: return
        policy.onForeground(pkg, locked())?.let(::lock)
    }

    override fun onInterrupt() = Unit

    // Without a usable fingerprint, leave Settings reachable so one can be enrolled again.
    private fun locked(): Set<String> {
        val all = apps.get()
        return if (Fingerprint.status(this) == BiometricManager.BIOMETRIC_SUCCESS) all else all - LockedApps.GUARD
    }

    fun unlocked(pkg: String) {
        policy.onUnlocked(pkg)
        hideShield()
    }

    /** User backed out of the lock screen and was sent home. */
    fun cancelled() {
        policy.onLockDismissed(null, locked())
        hideShield()
    }

    /** Lock screen left without a scan or a cancel, e.g. swiped away. */
    fun dismissed() {
        policy.onLockDismissed(foregroundPackage(null), locked())?.let(::lock)
    }

    fun hideShield() {
        handler.removeCallbacks(shieldTimeout)
        shield?.let { getSystemService(WindowManager::class.java).removeView(it) }
        shield = null
    }

    private fun lock(pkg: String, shielded: Boolean = true) {
        // Never shield over the keyguard: it would block PIN entry.
        val keyguardUp = getSystemService(KeyguardManager::class.java).isKeyguardLocked ||
            !getSystemService(PowerManager::class.java).isInteractive
        if (shielded && !keyguardUp) showShield()
        startActivity(
            Intent(this, LockActivity::class.java)
                .putExtra(LockActivity.EXTRA_PACKAGE, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    // Covers the locked app at once, before the lock screen finishes launching.
    private fun showShield() {
        handler.removeCallbacks(shieldTimeout)
        handler.postDelayed(shieldTimeout, SHIELD_TIMEOUT_MS)
        if (shield != null) return
        val view = View(this).apply { setBackgroundColor(Color.BLACK) }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE,
        ).apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
        }
        getSystemService(WindowManager::class.java).addView(view, params)
        shield = view
    }

    // The focused app window, so toasts, the IME and the notification shade are not mistaken for an app switch.
    private fun foregroundPackage(event: AccessibilityEvent?): String? {
        val window = windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isActive }
            ?: return null
        window.root?.packageName?.let { return it.toString() }
        return event?.takeIf { it.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED }?.packageName?.toString()
    }

    companion object {
        private const val SHIELD_TIMEOUT_MS = 3_000L

        var instance: LockService? = null
            private set
    }
}
