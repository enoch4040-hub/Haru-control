package com.tnw.harucontrol

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

/**
 * Hosts the bundled 하루 통제실 page (app/src/main/assets/index.html) in a WebView and
 * exposes window.HaruNative. A floating button at the bottom-right opens Placelock settings
 * (🔒 red while locked, ⚙ blue otherwise).
 */
class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var lockButton: TextView
    private val handler = Handler(Looper.getMainLooper())

    private val statusTicker = object : Runnable {
        override fun run() {
            updateFab()
            handler.postDelayed(this, 2000)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this)
        root.setBackgroundColor(C.BG)

        webView = WebView(this)
        webView.setBackgroundColor(C.BG)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            builtInZoomControls = false
            displayZoomControls = false
        }
        webView.addJavascriptInterface(HaruBridge(this), "HaruNative")
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("file:///android_asset/")) return false
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } catch (e: Exception) {
                    }
                    return true
                }
                return false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                view?.evaluateJavascript(SYNC_JS, null)
            }
        }
        root.addView(
            webView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        lockButton = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 21f
            setTextColor(Color.WHITE)
            elevation = dp(8).toFloat()
            contentDescription = "Placelock 설정 열기"
            setOnClickListener { openSettings() }
        }
        val size = dp(56)
        val lp = FrameLayout.LayoutParams(size, size).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            setMargins(0, 0, dp(16), dp(22))
        }
        root.addView(lockButton, lp)
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })

        webView.loadUrl("file:///android_asset/index.html")
        updateFab()
    }

    override fun onResume() {
        super.onResume()
        if (Prefs.isPlacelockEnabled(this) && Prefs.getPlaces(this).isNotEmpty()) {
            LockMonitorService.start(this)
        }
        handler.removeCallbacks(statusTicker)
        handler.post(statusTicker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(statusTicker)
    }

    fun openSettings() {
        startActivity(Intent(this, LockSettingsActivity::class.java))
    }

    fun updateFab() {
        val locked = LockState.isLocked(this)
        lockButton.text = if (locked) "🔒" else "⚙"
        lockButton.background = roundBg(if (locked) C.BAD else C.ACCENT, 28f)
        lockButton.contentDescription = if (locked) "잠금 중 · Placelock 설정 열기" else "Placelock 설정 열기"
    }

    companion object {
        /**
         * Injected after the page loads (the HTML file itself is never modified).
         * The page's classic script exposes hwStats()/today() globally, so we can mirror the
         * "🔒 오늘의 강제 숙제" completion into the native lock every 2 seconds.
         */
        private val SYNC_JS = """
            (function(){
              function push(){
                try{
                  var H = window.HaruNative; if(!H) return;
                  if(typeof window.hwStats === 'function' && typeof window.today === 'function'){
                    var st = window.hwStats(window.today());
                    var left = st.left + st.odCount;
                    H.setAutoSync(true);
                    try { H.setHomeworkInfo(left, st.odCount, st.done, st.tasks.length); } catch(e){}
                    var done = !!st.closed || left === 0;
                    if (done !== H.getHomeworkComplete()) H.setHomeworkComplete(done);
                  } else {
                    H.setAutoSync(false);
                  }
                }catch(e){}
              }
              window.__haruNativePush = push;
              push();
              if (!window.__haruNativeTimer) { window.__haruNativeTimer = setInterval(push, 2000); }
              document.addEventListener('visibilitychange', function(){ if(!document.hidden) push(); });
            })();
        """.trimIndent()
    }
}
