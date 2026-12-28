package com.tnw.harucontrol

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Native storage for Placelock state. All values are device-local.
 * The "day" rolls over at 04:00, the same boundary the 하루 통제실 web page uses.
 */
object Prefs {
    private const val NAME = "haru_control_prefs"

    private const val K_PLACELOCK = "placelock_enabled"
    private const val K_PLACES = "places_json"
    private const val K_HW_DATE = "homework_date"
    private const val K_HW_DONE = "homework_done"
    private const val K_HW_AUTO = "homework_auto_sync"
    private const val K_HW_INFO_DATE = "homework_info_date"
    private const val K_HW_LEFT = "homework_left"
    private const val K_HW_OVERDUE = "homework_overdue"
    private const val K_HW_TOTAL = "homework_total"
    private const val K_EM_DATE = "emergency_date"
    private const val K_EM_USED = "emergency_used"
    private const val K_EM_UNTIL = "emergency_until"
    private const val K_IN_PLACE = "in_place"
    private const val K_WHITELIST = "whitelist"
    private const val K_REMOTE_URL = "remote_url"
    private const val K_RELOAD = "reload_requested"

    /**
     * Default address of the hosted 하루 통제실 page. The app loads this URL first on launch
     * (with a cache-busting query) so webpage updates ship without reinstalling the APK.
     */
    const val DEFAULT_REMOTE_URL = "https://enoch4040-hub.github.io/CTA-study/haru-control.html"

    /** Always-allowed default apps. Editable from the settings screen. */
    val DEFAULT_WHITELIST: Set<String> = setOf(
        "com.tnw.harucontrol",
        "com.android.settings",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.server.telecom",
        "com.samsung.android.incallui",
        "com.android.mms",
        "com.samsung.android.messaging",
        "com.google.android.apps.messaging",
        "com.android.calculator2",
        "com.google.android.calculator",
        "com.sec.android.app.popupcalculator",
        "com.nhn.android.naverdic",
        "com.daum.android.dictionary",
        "com.sec.android.app.dictionary"
    )

    fun sp(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** YYYY-MM-DD with a 04:00 day boundary (matches the web page's 'today'). */
    fun today(now: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(Date(now - 4L * 60 * 60 * 1000))

    // ---------- Remote dashboard (auto-update) ----------
    /** Saved remote dashboard URL. Empty string means "use the bundled asset only". */
    fun getRemoteUrl(c: Context): String {
        val p = sp(c)
        return if (p.contains(K_REMOTE_URL)) p.getString(K_REMOTE_URL, "") ?: "" else DEFAULT_REMOTE_URL
    }

    fun setRemoteUrl(c: Context, url: String) {
        sp(c).edit().putString(K_REMOTE_URL, url.trim()).apply()
    }

    fun resetRemoteUrl(c: Context) {
        sp(c).edit().putString(K_REMOTE_URL, DEFAULT_REMOTE_URL).apply()
    }

    fun requestReload(c: Context) {
        sp(c).edit().putBoolean(K_RELOAD, true).apply()
    }

    fun consumeReloadRequest(c: Context): Boolean {
        val p = sp(c)
        if (!p.getBoolean(K_RELOAD, false)) return false
        p.edit().putBoolean(K_RELOAD, false).apply()
        return true
    }

    // ---------- Placelock ----------
    fun isPlacelockEnabled(c: Context): Boolean = sp(c).getBoolean(K_PLACELOCK, false)

    fun setPlacelockEnabled(c: Context, v: Boolean) {
        sp(c).edit().putBoolean(K_PLACELOCK, v).apply()
    }

    fun getPlaces(c: Context): List<Place> {
        val raw = sp(c).getString(K_PLACES, null) ?: return emptyList()
        val out = ArrayList<Place>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(Place.fromJson(o))
            }
        } catch (e: Exception) {
            // Corrupt JSON is treated as "no places".
        }
        return out
    }

    fun savePlaces(c: Context, list: List<Place>) {
        val arr = JSONArray()
        for (p in list) arr.put(p.toJson())
        sp(c).edit().putString(K_PLACES, arr.toString()).apply()
    }

    fun isInPlace(c: Context): Boolean = sp(c).getBoolean(K_IN_PLACE, false)

    fun setInPlace(c: Context, v: Boolean) {
        val p = sp(c)
        if (p.getBoolean(K_IN_PLACE, false) != v) p.edit().putBoolean(K_IN_PLACE, v).apply()
    }

    // ---------- Tonight's forced homework ----------
    fun isHomeworkDone(c: Context): Boolean {
        val p = sp(c)
        return p.getString(K_HW_DATE, "") == today() && p.getBoolean(K_HW_DONE, false)
    }

    fun setHomeworkDone(c: Context, done: Boolean) {
        val t = today()
        sp(c).edit().putString(K_HW_DATE, t).putBoolean(K_HW_DONE, done).apply()
    }

    /** True when the bundled web page exposed its forced-homework stats to the bridge. */
    fun isAutoSync(c: Context): Boolean = sp(c).getBoolean(K_HW_AUTO, false)

    fun setAutoSync(c: Context, v: Boolean) {
        val p = sp(c)
        if (p.getBoolean(K_HW_AUTO, false) != v) p.edit().putBoolean(K_HW_AUTO, v).apply()
    }

    fun setHomeworkInfo(c: Context, left: Int, overdue: Int, total: Int) {
        val p = sp(c)
        val t = today()
        if (p.getString(K_HW_INFO_DATE, "") == t &&
            p.getInt(K_HW_LEFT, -1) == left &&
            p.getInt(K_HW_OVERDUE, -1) == overdue &&
            p.getInt(K_HW_TOTAL, -1) == total
        ) return
        p.edit()
            .putString(K_HW_INFO_DATE, t)
            .putInt(K_HW_LEFT, left)
            .putInt(K_HW_OVERDUE, overdue)
            .putInt(K_HW_TOTAL, total)
            .apply()
    }

    fun hasHomeworkInfo(c: Context): Boolean = sp(c).getString(K_HW_INFO_DATE, "") == today()

    fun getHomeworkLeft(c: Context): Int =
        if (hasHomeworkInfo(c)) sp(c).getInt(K_HW_LEFT, 0) else 0

    fun getHomeworkOverdue(c: Context): Int =
        if (hasHomeworkInfo(c)) sp(c).getInt(K_HW_OVERDUE, 0) else 0

    fun getHomeworkTotal(c: Context): Int =
        if (hasHomeworkInfo(c)) sp(c).getInt(K_HW_TOTAL, 0) else 0

    // ---------- Emergency 15-minute unlock ----------
    fun emergencyUsedToday(c: Context): Int {
        val p = sp(c)
        return if (p.getString(K_EM_DATE, "") == today()) p.getInt(K_EM_USED, 0) else 0
    }

    fun emergencyUntil(c: Context): Long {
        val p = sp(c)
        return if (p.getString(K_EM_DATE, "") == today()) p.getLong(K_EM_UNTIL, 0L) else 0L
    }

    fun emergencyRemaining(c: Context, now: Long = System.currentTimeMillis()): Int {
        val until = emergencyUntil(c)
        return if (until > now) (until - now).toInt() else 0
    }

    /** Uses one of today's two 15-minute unlocks. Returns false if none remain or already unlocked. */
    fun useEmergency(c: Context, minutes: Int = 15): Boolean {
        val now = System.currentTimeMillis()
        val used = emergencyUsedToday(c)
        if (used >= LockState.MAX_EMERGENCY_PER_DAY) return false
        if (emergencyUntil(c) > now) return false
        sp(c).edit()
            .putString(K_EM_DATE, today())
            .putInt(K_EM_USED, used + 1)
            .putLong(K_EM_UNTIL, now + minutes * 60_000L)
            .apply()
        return true
    }

    // ---------- Allowed apps ----------
    fun getWhitelist(c: Context): Set<String> {
        val stored = sp(c).getStringSet(K_WHITELIST, null)
        return stored?.toSet() ?: DEFAULT_WHITELIST
    }

    fun setWhitelist(c: Context, set: Set<String>) {
        sp(c).edit().putStringSet(K_WHITELIST, HashSet(set)).apply()
    }

    fun setWhitelisted(c: Context, pkg: String, allowed: Boolean) {
        val s = getWhitelist(c).toMutableSet()
        if (allowed) s.add(pkg) else s.remove(pkg)
        setWhitelist(c, s)
    }

    fun isWhitelisted(c: Context, pkg: String): Boolean = getWhitelist(c).contains(pkg)
}
