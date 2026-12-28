package com.tnw.harucontrol

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.net.http.SslError
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

/**
 * Hosts the 하루 통제실 page in a WebView.
 *
 * Load order:
 *  1. The remote dashboard URL saved in Prefs (default: GitHub Pages haru-control.html),
 *     fetched with a cache-busting `?t=…` query and LOAD_NO_CACHE so updates appear as soon
 *     as they are pushed.
 *  2. If the remote URL is empty, unreachable (offline / DNS / SSL / HTTP >= 400) or does
 *     not finish within 12 seconds, the bundled app/src/main/assets/index.html is loaded.
 *
 * window.HaruNative and the forced-homework sync script (SYNC_JS) are attached only for
 * the bundled asset and for the trusted HTTPS host `enoch4040-hub.github.io`. Any other
 * remote URL is shown without the bridge.
 *
 * A floating button at the bottom-right opens Placelock settings
 * (🔒 red while locked, ⚙ blue otherwise).
 */
class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var lockButton: TextView
    private val handler = Handler(Looper.getMainLooper())

    // ---------- Remote dashboard loading state ----------
    private var bridgeAttached = false
    private var awaitingRemote = false
    private var remoteLoadFailed = false
    private var fallbackNoticeShown = false
    private var loadedUrl: String? = null

    private val remoteTimeout = Runnable {
        if (awaitingRemote) {
            remoteLoadFailed = true
            fallbackToBundled()
        }
    }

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
        // NOTE: window.HaruNative is attached per page (see setBridgeAttached) so that an
        // untrusted remote page never gets access to the native bridge.
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith(ASSET_URL)) return false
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
                if (awaitingRemote && url != null && !url.startsWith(ASSET_URL)) {
                    if (remoteLoadFailed) {
                        fallbackToBundled()
                        return
                    }
                    // The remote document finished loading.
                    awaitingRemote = false
                    handler.removeCallbacks(remoteTimeout)
                    webView.settings.cacheMode = WebSettings.LOAD_DEFAULT
                }
                val trustedPage = url != null && (
                    url.startsWith(ASSET_URL) ||
                        (isTrustedRemoteUrl(url) && !remoteLoadFailed)
                    )
                if (bridgeAttached && trustedPage) {
                    view?.evaluateJavascript(SYNC_JS, null)
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true && awaitingRemote) {
                    remoteLoadFailed = true
                    fallbackToBundled()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onReceivedError(
                view: WebView?,
                errorCode: Int,
                description: String?,
                failingUrl: String?
            ) {
                if (awaitingRemote) {
                    remoteLoadFailed = true
                    fallbackToBundled()
                }
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                super.onReceivedHttpError(view, request, errorResponse)
                if (request?.isForMainFrame == true && awaitingRemote &&
                    (errorResponse?.statusCode ?: 200) >= 400
                ) {
                    remoteLoadFailed = true
                    fallbackToBundled()
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                sslHandler: SslErrorHandler?,
                error: SslError?
            ) {
                sslHandler?.cancel()
                if (awaitingRemote) {
                    remoteLoadFailed = true
                    fallbackToBundled()
                }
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

        loadDashboard()
        updateFab()
    }

    override fun onResume() {
        super.onResume()
        val savedUrl = Prefs.getRemoteUrl(this).trim()
        val reloadRequested = Prefs.consumeReloadRequest(this)
        if (loadedUrl != null && (reloadRequested || loadedUrl != savedUrl)) {
            loadDashboard()
        }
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

    override fun onDestroy() {
        handler.removeCallbacks(remoteTimeout)
        handler.removeCallbacks(statusTicker)
        super.onDestroy()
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

    // ---------- Dashboard loading ----------

    /** Loads the remote dashboard when configured, otherwise the bundled asset. */
    private fun loadDashboard() {
        handler.removeCallbacks(remoteTimeout)
        fallbackNoticeShown = false
        remoteLoadFailed = false
        awaitingRemote = false

        val remote = Prefs.getRemoteUrl(this).trim()
        loadedUrl = remote

        if (!isLoadableRemoteUrl(remote)) {
            loadBundledPage()
            return
        }

        setBridgeAttached(isTrustedRemoteUrl(remote))
        awaitingRemote = true
        webView.settings.cacheMode = WebSettings.LOAD_NO_CACHE
        webView.loadUrl(withCacheBuster(remote))
        handler.postDelayed(remoteTimeout, REMOTE_TIMEOUT_MS)
    }

    private fun loadBundledPage() {
        handler.removeCallbacks(remoteTimeout)
        awaitingRemote = false
        remoteLoadFailed = false
        setBridgeAttached(true)
        webView.settings.cacheMode = WebSettings.LOAD_DEFAULT
        webView.loadUrl(ASSET_URL)
    }

    /** Offline / timeout / network error safety net: show the bundled page, never an error screen. */
    private fun fallbackToBundled() {
        if (isFinishing || isDestroyed) return
        handler.removeCallbacks(remoteTimeout)
        awaitingRemote = false
        setBridgeAttached(true)
        webView.settings.cacheMode = WebSettings.LOAD_DEFAULT
        webView.loadUrl(ASSET_URL)
        if (!fallbackNoticeShown) {
            fallbackNoticeShown = true
            Toast.makeText(
                this,
                "최신 페이지를 불러오지 못해 내장 페이지로 열었습니다",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun setBridgeAttached(enable: Boolean) {
        if (enable == bridgeAttached) return
        try {
            if (enable) {
                webView.addJavascriptInterface(HaruBridge(this), "HaruNative")
            } else {
                webView.removeJavascriptInterface("HaruNative")
            }
            bridgeAttached = enable
        } catch (e: Exception) {
        }
    }

    /** Only HTTPS URLs with a host are loaded remotely; anything else uses the bundled page. */
    private fun isLoadableRemoteUrl(url: String): Boolean {
        if (url.isEmpty()) return false
        val u = Uri.parse(url)
        return u.scheme?.equals("https", ignoreCase = true) == true && !u.host.isNullOrBlank()
    }

    /** The only remote host that is allowed to use window.HaruNative and SYNC_JS. */
    private fun isTrustedRemoteUrl(url: String): Boolean {
        val u = Uri.parse(url)
        return u.scheme?.equals("https", ignoreCase = true) == true &&
            u.host?.equals(TRUSTED_HOST, ignoreCase = true) == true
    }

    private fun withCacheBuster(url: String): String = try {
        Uri.parse(url).buildUpon()
            .appendQueryParameter("t", System.currentTimeMillis().toString())
            .build()
            .toString()
    } catch (e: Exception) {
        url
    }

    companion object {
        private const val TRUSTED_HOST = "enoch4040-hub.github.io"
        private const val ASSET_URL = "file:///android_asset/index.html"
        private const val REMOTE_TIMEOUT_MS = 12_000L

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
