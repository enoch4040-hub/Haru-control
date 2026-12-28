package com.tnw.harucontrol

import android.content.Context
import org.json.JSONObject

/** The single source of truth for "is the lock ON right now". */
object LockState {
    const val MAX_EMERGENCY_PER_DAY = 2
    const val EMERGENCY_MINUTES = 15

    fun isLocked(c: Context): Boolean {
        if (!Prefs.isPlacelockEnabled(c)) return false
        if (!Prefs.isInPlace(c)) return false
        if (Prefs.isHomeworkDone(c)) return false
        if (Prefs.emergencyUntil(c) > System.currentTimeMillis()) return false
        return true
    }

    /** JSON handed to the web page via window.HaruNative.getLockStatus(). */
    fun statusJson(c: Context): String {
        val now = System.currentTimeMillis()
        val until = Prefs.emergencyUntil(c)
        val used = Prefs.emergencyUsedToday(c)
        val o = JSONObject()
        o.put("locked", isLocked(c))
        o.put("inPlace", Prefs.isInPlace(c))
        o.put("placelockEnabled", Prefs.isPlacelockEnabled(c))
        o.put("homeworkDone", Prefs.isHomeworkDone(c))
        o.put("homeworkAutoSync", Prefs.isAutoSync(c))
        o.put("homeworkLeft", Prefs.getHomeworkLeft(c))
        o.put("homeworkOverdue", Prefs.getHomeworkOverdue(c))
        o.put("homeworkTotal", Prefs.getHomeworkTotal(c))
        o.put("places", Prefs.getPlaces(c).size)
        o.put("currentSsid", PlaceDetector.currentSsid(c) ?: JSONObject.NULL)
        o.put("emergencyUsedToday", used)
        o.put("emergencyRemaining", maxOf(0, MAX_EMERGENCY_PER_DAY - used))
        o.put("emergencyUnlockActive", until > now)
        o.put("emergencyUnlockUntil", until)
        o.put("emergencyRemainingMs", if (until > now) until - now else 0L)
        o.put("today", Prefs.today())
        return o.toString()
    }
}
