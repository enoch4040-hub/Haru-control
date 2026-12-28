package com.tnw.harucontrol

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build

/** Decides which foreground packages are blocked while the lock is ON. */
object AppGuard {
    /** Never blocked: our own UI, system UI, permission dialogs, keyboards, Play services internals. */
    private val HARD_EXEMPT: Set<String> = setOf(
        "com.tnw.harucontrol",
        "android",
        "com.android.systemui",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.google.android.gms",
        "com.google.android.inputmethod.latin",
        "com.samsung.android.honeyboard",
        "com.sec.android.inputmethod",
        "com.android.inputmethod.latin",
        "com.soomtalk.android"
    )

    @Volatile
    private var launchable: Set<String> = emptySet()

    @Volatile
    private var cacheAt = 0L

    fun refreshCache(c: Context) {
        val app = c.applicationContext
        val set = HashSet<String>()
        try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            val list = app.packageManager.queryIntentActivities(intent, 0)
            for (ri in list) {
                val pkg = ri.activityInfo?.packageName ?: continue
                set.add(pkg)
            }
        } catch (e: Exception) {
            // Keep the previous cache.
        }
        launchable = set
        cacheAt = System.currentTimeMillis()
    }

    private fun launchablePackages(c: Context): Set<String> {
        if (launchable.isEmpty() || System.currentTimeMillis() - cacheAt > 120_000) refreshCache(c)
        return launchable
    }

    fun shouldBlock(c: Context, pkg: String): Boolean {
        if (pkg.isBlank()) return false
        if (HARD_EXEMPT.contains(pkg)) return false
        if (pkg.startsWith("com.android.providers.")) return false
        if (Prefs.isWhitelisted(c, pkg)) return false
        return launchablePackages(c).contains(pkg)
    }

    fun appLabel(c: Context, pkg: String): String {
        return try {
            val pm = c.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg
        }
    }

    /** Current foreground package from UsageStatsManager (used when accessibility is off). */
    @Suppress("DEPRECATION")
    fun foregroundPackage(c: Context): String? {
        return try {
            val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
            val now = System.currentTimeMillis()
            val events = usm.queryEvents(now - 30_000, now) ?: return null
            val e = UsageEvents.Event()
            var pkg: String? = null
            var last = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                val resumed = if (Build.VERSION.SDK_INT >= 29) {
                    e.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (resumed && e.timeStamp >= last) {
                    last = e.timeStamp
                    pkg = e.packageName
                }
            }
            pkg
        } catch (e: Exception) {
            null
        }
    }
}
