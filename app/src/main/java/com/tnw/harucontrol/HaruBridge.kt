package com.tnw.harucontrol

import android.webkit.JavascriptInterface

/**
 * window.HaruNative — the JavaScript bridge exposed to app/src/main/assets/index.html.
 *
 * All methods are invoked on a WebView bridge thread; anything that touches UI is posted
 * to the main thread.
 */
class HaruBridge(private val activity: MainActivity) {

    /** Saves today's forced-homework completion. Completing it releases the lock immediately. */
    @JavascriptInterface
    fun setHomeworkComplete(done: Boolean): String {
        val ctx = activity.applicationContext
        Prefs.setHomeworkDone(ctx, done)
        activity.runOnUiThread { activity.updateFab() }
        return LockState.statusJson(ctx)
    }

    @JavascriptInterface
    fun getHomeworkComplete(): Boolean = Prefs.isHomeworkDone(activity.applicationContext)

    /** Called by the bundled page's auto-sync script when forced-homework stats are present. */
    @JavascriptInterface
    fun setAutoSync(available: Boolean) {
        Prefs.setAutoSync(activity.applicationContext, available)
    }

    /** Stores the page's remaining forced-homework counts for the native lock screens. */
    @JavascriptInterface
    fun setHomeworkInfo(left: Double, overdue: Double, done: Double, total: Double) {
        Prefs.setHomeworkInfo(
            activity.applicationContext,
            left.toInt(),
            overdue.toInt(),
            total.toInt()
        )
    }

    /** Opens the Placelock settings / permissions / whitelist screen. */
    @JavascriptInterface
    fun openLockSettings() {
        activity.runOnUiThread { activity.openSettings() }
    }

    /** Returns current lock status as a JSON string. */
    @JavascriptInterface
    fun getLockStatus(): String = LockState.statusJson(activity.applicationContext)
}
