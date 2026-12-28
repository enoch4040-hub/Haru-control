package com.tnw.harucontrol

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.util.Locale

/** A lock place: either a Wi-Fi SSID or a latitude/longitude circle. */
data class Place(
    val id: String,
    val type: String,          // "wifi" or "geo"
    val ssid: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val radius: Float = 150f
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("type", type)
        .put("ssid", ssid)
        .put("lat", lat)
        .put("lng", lng)
        .put("radius", radius.toDouble())

    fun describe(): String = when (type) {
        "wifi" -> "📶 Wi-Fi: \"$ssid\""
        else -> String.format(Locale.US, "📍 위치: %.5f, %.5f · 반경 %dm", lat, lng, radius.toInt())
    }

    companion object {
        fun fromJson(o: JSONObject): Place = Place(
            id = o.optString("id", System.currentTimeMillis().toString(36)),
            type = o.optString("type", "wifi"),
            ssid = o.optString("ssid", ""),
            lat = o.optDouble("lat", 0.0),
            lng = o.optDouble("lng", 0.0),
            radius = o.optDouble("radius", 150.0).toFloat()
        )
    }
}

/** Detects whether the device is inside any registered place. Uses framework APIs only. */
object PlaceDetector {
    @Volatile
    private var freshFix: Location? = null

    @Suppress("DEPRECATION")
    fun currentSsid(c: Context): String? {
        if (!Permissions.hasLocation(c)) return null
        return try {
            val wm = c.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
            val info = wm.connectionInfo ?: return null
            val ssid = info.ssid ?: return null
            if (ssid.isBlank() || ssid == "<unknown ssid>") return null
            ssid.trim('"')
        } catch (e: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    fun bestLastLocation(c: Context): Location? {
        if (!Permissions.hasLocation(c)) return null
        val lm = c.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        var best: Location? = null
        for (provider in listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )) {
            val l = try { lm.getLastKnownLocation(provider) } catch (e: Exception) { null }
            val cur = best
            if (l != null && (cur == null || l.time > cur.time)) best = l
        }
        return best
    }

    private fun isProviderEnabled(lm: LocationManager, provider: String): Boolean =
        try { lm.isProviderEnabled(provider) } catch (e: Exception) { false }

    fun latestLocation(c: Context): Location? {
        val last = bestLastLocation(c)
        val fresh = freshFix
        return when {
            last == null -> fresh
            fresh == null -> last
            fresh.time > last.time -> fresh
            else -> last
        }
    }

    /**
     * Asks for one fresh fix (API 30+), falling back to the best last known fix.
     * The callback is always invoked once, on the main looper, within [timeoutMs].
     */
    fun requestFreshLocation(c: Context, timeoutMs: Long = 6000, callback: (Location?) -> Unit) {
        val app = c.applicationContext
        if (!Permissions.hasLocation(app)) {
            callback(null)
            return
        }
        val lm = app.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            callback(null)
            return
        }
        val main = Handler(Looper.getMainLooper())
        var called = false
        val done: (Location?) -> Unit = { loc ->
            if (!called) {
                called = true
                val result = loc ?: freshFix ?: bestLastLocation(app)
                if (result != null) freshFix = result
                callback(result)
            }
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { isProviderEnabled(lm, it) }
            if (providers.isEmpty()) {
                done(null)
                return
            }
            main.postDelayed({ done(null) }, timeoutMs)
            fun tryProvider(i: Int) {
                if (called) return
                if (i >= providers.size) {
                    done(null)
                    return
                }
                val provider = providers[i]
                try {
                    lm.getCurrentLocation(provider, null, ContextCompat.getMainExecutor(app)) { loc ->
                        if (loc != null) done(loc) else tryProvider(i + 1)
                    }
                } catch (e: Exception) {
                    tryProvider(i + 1)
                }
            }
            tryProvider(0)
        } else {
            done(null)
        }
    }

    fun checkInPlace(c: Context, places: List<Place>, refreshLocation: Boolean): Boolean {
        val wifiPlaces = places.filter { it.type == "wifi" }
        if (wifiPlaces.isNotEmpty()) {
            val ssid = currentSsid(c)
            if (ssid != null && wifiPlaces.any { it.ssid.equals(ssid, ignoreCase = true) }) return true
        }
        val geoPlaces = places.filter { it.type == "geo" }
        if (geoPlaces.isNotEmpty()) {
            if (refreshLocation) {
                requestFreshLocation(c, 5000) { loc -> if (loc != null) freshFix = loc }
            }
            val loc = latestLocation(c) ?: return false
            for (p in geoPlaces) {
                val results = FloatArray(1)
                Location.distanceBetween(loc.latitude, loc.longitude, p.lat, p.lng, results)
                if (results[0] <= p.radius) return true
            }
        }
        return false
    }
}
