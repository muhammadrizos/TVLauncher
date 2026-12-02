package uz.tvlauncher

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent

/**
 * Optional "home guard": when a HOME-capable vendor launcher / Google TV window opens,
 * sends the user back via GLOBAL_ACTION_HOME. Event-driven (no polling), off by default.
 */
class ReturnHomeService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var homePackages: Set<String> = emptySet()
    private var homeCacheAt = 0L
    private var lastKick = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        try {
            Prefs.get(this).guardEnabled = true
        } catch (t: Throwable) {
            // ignore
        }
    }

    override fun onDestroy() {
        try {
            Prefs.get(this).guardEnabled = false
        } catch (t: Throwable) {
            // ignore
        }
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!Prefs.get(this).guardEnabled) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (pkg !in currentHomePackages()) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastKick < 1500) return
        lastKick = now
        handler.postDelayed({ bringBack() }, 400)
    }

    private fun bringBack() {
        try {
            val app = application as? TvApp
            if (app?.launcherVisible == true) return
            performGlobalAction(GLOBAL_ACTION_HOME)
        } catch (t: Throwable) {
            // ignore
        }
    }

    private fun currentHomePackages(): Set<String> {
        val now = SystemClock.elapsedRealtime()
        if (homePackages.isNotEmpty() && now - homeCacheAt < 30_000) return homePackages
        homePackages = try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            packageManager.queryIntentActivities(intent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .filter { it != packageName }
                .toSet()
        } catch (t: Throwable) {
            emptySet()
        }
        homeCacheAt = now
        return homePackages
    }

    override fun onInterrupt() {
        // no-op
    }
}