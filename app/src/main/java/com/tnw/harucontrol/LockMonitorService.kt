package com.tnw.harucontrol

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

/**
 * Foreground service that checks Wi-Fi / location every 10 seconds, updates the lock
 * state stored in Prefs, keeps the notification current, and runs a UsageStats-based
 * fallback blocker when the accessibility service is not connected.
 */
class LockMonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var tickCount = 0
    private var lastNotifText: String? = null
    private var lastFallbackAt = 0L
    private var foregroundOk = false

    private val ticker = object : Runnable {
        override fun run() {
            val keep = tick()
            if (keep) handler.postDelayed(this, TICK_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()
        if (!foregroundOk) return START_NOT_STICKY
        handler.removeCallbacks(ticker)
        handler.post(ticker)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        val notif = buildNotification("Placelock 감시 중", "등록한 장소와 Wi-Fi를 확인하고 있습니다.")
        try {
            val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
            ServiceCompat.startForeground(this, NOTIF_ID, notif, type)
            foregroundOk = true
        } catch (e: Exception) {
            try {
                @Suppress("DEPRECATION")
                startForeground(NOTIF_ID, notif)
                foregroundOk = true
            } catch (e2: Exception) {
                foregroundOk = false
                stopSelf()
            }
        }
    }

    /** Returns false when the service is stopping. */
    private fun tick(): Boolean {
        if (!foregroundOk) {
            stopSelf()
            return false
        }
        tickCount++
        val enabled = Prefs.isPlacelockEnabled(this)
        val places = Prefs.getPlaces(this)
        if (!enabled || places.isEmpty()) {
            Prefs.setInPlace(this, false)
            stopSelf()
            return false
        }

        val inPlace = PlaceDetector.checkInPlace(this, places, refreshLocation = tickCount % 3 == 0)
        Prefs.setInPlace(this, inPlace)
        val locked = LockState.isLocked(this)
        val remaining = maxOf(0, LockState.MAX_EMERGENCY_PER_DAY - Prefs.emergencyUsedToday(this))

        val hw = when {
            Prefs.isHomeworkDone(this) -> "오늘 강제 숙제 완료"
            Prefs.isAutoSync(this) && Prefs.hasHomeworkInfo(this) -> {
                val left = Prefs.getHomeworkLeft(this)
                val od = Prefs.getHomeworkOverdue(this)
                "남은 강제 숙제 " + left + "건" + if (od > 0) " (밀린 " + od + "건 포함)" else ""
            }
            else -> "오늘 강제 숙제 미완료"
        }
        val title = when {
            locked -> "🔒 잠금 중 — " + hw
            inPlace -> "📍 장소 안 — 잠금 해제됨"
            else -> "📍 장소 밖 — 대기 중"
        }
        val sub = if (locked) {
            "차단 앱을 쓰려면 하루 통제실에서 숙제를 끝내거나 15분 긴급 해제를 쓰세요."
        } else {
            "등록 장소(" + places.size + "곳)에 들어가면 자동으로 잠깁니다. 긴급 해제 " + remaining + "회 남음."
        }
        updateNotification(title, sub)

        // UsageStatsManager fallback: only when the accessibility service is not connected.
        if (locked && !AppBlockerService.connected) {
            val now = System.currentTimeMillis()
            if (now - lastFallbackAt >= 3000) {
                lastFallbackAt = now
                val fg = AppGuard.foregroundPackage(this)
                if (fg != null && AppGuard.shouldBlock(this, fg)) {
                    BlockActivity.launch(this, fg, AppGuard.appLabel(this, fg))
                }
            }
        }
        return true
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Placelock 감시",
                    NotificationManager.IMPORTANCE_LOW
                )
                ch.description = "장소 잠금 상태 표시"
                ch.setShowBadge(false)
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(title: String, text: String) {
        val key = title + "\n" + text
        if (key == lastNotifText) return
        lastNotifText = key
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_ID, buildNotification(title, text))
        } catch (e: Exception) {
            // Notification permission missing: the FGS still runs.
        }
    }

    companion object {
        private const val CHANNEL_ID = "haru_lock_monitor"
        private const val NOTIF_ID = 1001
        private const val TICK_MS = 10_000L

        fun start(ctx: Context) {
            try {
                val i = Intent(ctx, LockMonitorService::class.java)
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
            } catch (e: Exception) {
                // Background start restrictions: monitoring resumes next time the app opens.
            }
        }

        fun stop(ctx: Context) {
            try {
                ctx.stopService(Intent(ctx, LockMonitorService::class.java))
            } catch (e: Exception) {
            }
        }
    }
}
