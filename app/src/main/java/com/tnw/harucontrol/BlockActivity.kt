package com.tnw.harucontrol

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

/** Full-screen block shown on top of a blocked app while the lock is ON. */
class BlockActivity : AppCompatActivity() {

    private lateinit var appText: TextView
    private lateinit var statusText: TextView
    private lateinit var pledgeBtn: MaterialButton
    private val handler = Handler(Looper.getMainLooper())
    private var blockedLabel: String = ""

    private val ticker = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = C.DARK_BG
        window.navigationBarColor = C.DARK_BG

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(C.DARK_BG)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(48), dp(22), dp(32))
        }
        scroll.addView(root)
        setContentView(scroll)

        val icon = textView("🔒", 56f, color = Color.WHITE)
        icon.gravity = Gravity.CENTER
        root.addView(icon)

        val title = textView("잠금 중", 28f, true, C.DARK_TEXT)
        title.gravity = Gravity.CENTER
        root.addView(title, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(4) })

        appText = textView("", 17f, true, Color.parseColor("#FFB4AE"))
        appText.gravity = Gravity.CENTER
        root.addView(appText, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) })

        val msg = textView(
            "지금은 Placelock 잠금이 켜져 있습니다.\n오늘의 강제 숙제를 모두 완료하면 자동으로 풀립니다.",
            15f, false, C.DARK_SUB, 1.4f
        )
        msg.gravity = Gravity.CENTER
        root.addView(msg, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(C.DARK_CARD, 14f, C.DARK_LINE)
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        statusText = textView("", 14f, false, C.DARK_TEXT, 1.4f)
        card.addView(statusText)
        root.addView(card, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(16) })

        val mainBtn = button("하루 통제실 열기", filled = true).apply {
            backgroundTintList = ColorStateList.valueOf(C.DARK_ACCENT)
            setTextColor(C.ACCENT_TEXT)
        }
        mainBtn.setOnClickListener { openMain() }
        root.addView(mainBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(18) })

        pledgeBtn = button("긴급 15분 해제 (서약문 입력)", filled = false).apply {
            backgroundTintList = ColorStateList.valueOf(C.DARK_CARD)
            setTextColor(C.DARK_ACCENT)
        }
        pledgeBtn.setOnClickListener {
            startActivity(Intent(this, PledgeActivity::class.java))
        }
        root.addView(pledgeBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) })

        val settingsBtn = button("Placelock 설정", filled = false).apply {
            backgroundTintList = ColorStateList.valueOf(C.DARK_BG)
            setTextColor(C.DARK_SUB)
        }
        settingsBtn.setOnClickListener {
            startActivity(Intent(this, LockSettingsActivity::class.java))
        }
        root.addView(settingsBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) })

        val note = textView(
            "긴급 해제는 하루 최대 2회, 1회 15분만 허용됩니다.",
            12f, false, C.DARK_SUB
        )
        note.gravity = Gravity.CENTER
        root.addView(note, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) })

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                openMain()
            }
        })

        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) {
            setIntent(intent)
            handleIntent(intent)
        }
    }

    private fun handleIntent(intent: Intent?) {
        val label = intent?.getStringExtra(EXTRA_LABEL)
        val pkg = intent?.getStringExtra(EXTRA_PKG)
        blockedLabel = when {
            !label.isNullOrBlank() -> label
            !pkg.isNullOrBlank() -> pkg
            else -> "허용되지 않은 앱"
        }
        appText.text = "차단된 앱: " + blockedLabel
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    private fun refresh() {
        if (!LockState.isLocked(this)) {
            finish()
            return
        }
        val used = Prefs.emergencyUsedToday(this)
        val remaining = maxOf(0, LockState.MAX_EMERGENCY_PER_DAY - used)
        val sb = StringBuilder()
        sb.append("오늘 긴급 해제 ").append(used).append("/").append(LockState.MAX_EMERGENCY_PER_DAY)
            .append("회 사용 · 남은 ").append(remaining).append("회")
        if (Prefs.isAutoSync(this) && Prefs.hasHomeworkInfo(this)) {
            sb.append("\n남은 강제 숙제 ").append(Prefs.getHomeworkLeft(this)).append("건")
            val od = Prefs.getHomeworkOverdue(this)
            if (od > 0) sb.append(" (밀린 숙제 ").append(od).append("건 포함)")
        }
        statusText.text = sb.toString()
        pledgeBtn.isEnabled = remaining > 0
        pledgeBtn.text = if (remaining > 0) {
            "긴급 15분 해제 (서약문 입력) · 오늘 " + remaining + "회 남음"
        } else {
            "오늘 긴급 해제 2회 모두 사용"
        }
    }

    private fun openMain() {
        val i = Intent(this, MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
        try {
            startActivity(i)
        } catch (e: Exception) {
        }
        finish()
    }

    companion object {
        const val EXTRA_PKG = "blocked_pkg"
        const val EXTRA_LABEL = "blocked_label"

        fun launch(ctx: Context, pkg: String, label: String) {
            try {
                val i = Intent(ctx, BlockActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                    )
                    putExtra(EXTRA_PKG, pkg)
                    putExtra(EXTRA_LABEL, label)
                }
                ctx.startActivity(i)
            } catch (e: Exception) {
                // Background activity start blocked by the OS: the next event retries.
            }
        }
    }
}
