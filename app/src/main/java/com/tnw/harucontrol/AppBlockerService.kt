package com.tnw.harucontrol

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * Primary real-time blocker. When the lock is ON and a non-whitelisted app comes to the
 * foreground (TYPE_WINDOW_STATE_CHANGED), BlockActivity is brought up immediately.
 */
class AppBlockerService : AccessibilityService() {

    private var lastPkg: String? = null
    private var lastAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = true
        AppGuard.refreshCache(this)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        connected = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        connected = false
        super.onDestroy()
    }

    override fun onInterrupt() {
        // Nothing to interrupt.
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (!LockState.isLocked(this)) return
        if (!AppGuard.shouldBlock(this, pkg)) return
        val now = System.currentTimeMillis()
        if (pkg == lastPkg && now - lastAt < 1500) return
        lastPkg = pkg
        lastAt = now
        BlockActivity.launch(this, pkg, AppGuard.appLabel(this, pkg))
    }

    companion object {
        @Volatile
        var connected: Boolean = false
    }
}
