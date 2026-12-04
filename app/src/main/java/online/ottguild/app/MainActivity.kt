package online.ottguild.app

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private var fullView: View? = null
    private var fullCallback: WebChromeClient.CustomViewCallback? = null
    private var splash: View? = null
    private var pageLoaded = false
    private var minTimePassed = false
    private var cursor: TvCursor? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this)
        web = WebView(this)
        root.setBackgroundColor(Color.BLACK)
        web.setBackgroundColor(Color.BLACK)
        root.addView(web)
        setContentView(root)
        if (isTv()) cursor = TvCursor(this) { dx, dy ->
            if (fullView == null) web.scrollBy(
                if (web.canScrollHorizontally(dx)) dx else 0,
                if (web.canScrollVertically(dy)) dy else 0)
        }

        // Full screen: draw edge to edge and hide the status and navigation bars
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        hideSystemBars()

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val s = insets.getInsets(
                WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            v.setPadding(s.left, s.top, s.right, s.bottom)
            insets
        }

        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true

        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                pageLoaded = true
                hideSplashWhenReady()
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url
                val host = url.host ?: ""
                // "Play in app" button: ottguild://play?url=...&title=...&type=hls
                if (url.scheme == "ottguild") {
                    val video = if (url.host == "play" && url.isHierarchical)
                        url.getQueryParameter("url") else null
                    if (request.hasGesture() && isOurPage(view.url) && video != null) {
                        PlayerActivity.open(this@MainActivity, video,
                            url.getQueryParameter("title"), url.getQueryParameter("type"))
                    }
                    return true
                }
                // Direct video links open in the native player
                if (request.hasGesture() && PlayerActivity.isVideoLink(url)) {
                    PlayerActivity.open(this@MainActivity, url.toString())
                    return true
                }
                if (host == "ottguild.online" || host.endsWith(".ottguild.online")) return false
                if (request.hasGesture() && url.scheme in listOf("http", "https", "mailto", "tel")) {
                    try { startActivity(Intent(Intent.ACTION_VIEW, url)) }
                    catch (_: ActivityNotFoundException) {}
                }
                return true
            }
        }

        // Links that the server sends as a video file download
        web.setDownloadListener { url, _, _, mimeType, _ ->
            if (mimeType?.startsWith("video/") == true ||
                PlayerActivity.isVideoLink(Uri.parse(url))) {
                PlayerActivity.open(this, url)
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (fullView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                val player = PlayerGestureLayout(this@MainActivity)
                player.addView(view, FrameLayout.LayoutParams(-1, -1))
                fullView = player
                val test = dolbyTestButton(this@MainActivity) {
                    PlayerActivity.openSpeakerTest(this@MainActivity)
                }
                player.addView(test, dolbyTestButtonPosition(this@MainActivity))
                fullCallback = callback
                (window.decorView as ViewGroup).addView(player, ViewGroup.LayoutParams(-1, -1))
                hideSystemBars()
            }
            override fun onHideCustomView() {
                val shown = fullView ?: return
                fullView = null
                (window.decorView as ViewGroup).removeView(shown)
                // Give brightness control back to the system
                window.attributes = window.attributes.apply {
                    screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
                fullCallback?.onCustomViewHidden()
                hideSystemBars()
            }
        }

        onBackPressedDispatcher.addCallback(this) {
            when {
                fullView != null -> web.webChromeClient?.onHideCustomView()
                web.canGoBack() -> web.goBack()
                else -> finish()
            }
        }

        if (savedInstanceState == null) {
            showSplash(root)
        }

        if (savedInstanceState == null) web.loadUrl(siteLink(intent) ?: "https://ottguild.online/")
        else web.restoreState(savedInstanceState)
    }

    /** Returns the tapped link only if it is an https OTTGuild address. */
    private fun siteLink(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        val url = intent.data ?: return null
        val allowed = url.scheme == "https" &&
            (url.host == "ottguild.online" || url.host == "www.ottguild.online")
        return if (allowed) url.toString() else null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val link = siteLink(intent) ?: return
        if (fullView != null) web.webChromeClient?.onHideCustomView()
        web.loadUrl(link)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (splash == null && cursor?.handle(event) == true) return true
        return super.dispatchKeyEvent(event)
    }

    private fun isOurPage(address: String?): Boolean {
        val host = address?.let { Uri.parse(it).host } ?: return false
        return host == "ottguild.online" || host.endsWith(".ottguild.online")
    }

    /** Asks once, on the first launch, whether to play the speaker test. */
    private fun offerSpeakerTest() {
        val prefs = getPreferences(MODE_PRIVATE)
        if (prefs.getBoolean("speaker_test_offered", false) || isFinishing || isDestroyed) return
        AlertDialog.Builder(this)
            .setTitle("5.1 speaker test")
            .setMessage("Play a Dolby Digital 5.1 test sound? Connect your speakers first.")
            .setPositiveButton("Play test") { _, _ -> PlayerActivity.openSpeakerTest(this) }
            .setNegativeButton("Skip", null)
            .setOnDismissListener {
                prefs.edit().putBoolean("speaker_test_offered", true).apply()
            }
            .show()
    }

    override fun onPause() {
        web.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    /** Black loading screen: logo zooms in, red spinner runs until the page is ready. */
    private fun showSplash(root: FrameLayout) {
        val screen = FrameLayout(this)
        screen.setBackgroundColor(Color.BLACK)
        screen.isClickable = true

        val logo = ImageView(this)
        logo.setImageResource(R.drawable.splash_logo)
        logo.adjustViewBounds = true
        logo.contentDescription = "OTTGuild"
        val width = (resources.displayMetrics.widthPixels * if (isTv()) 0.4f else 0.7f).toInt()
        screen.addView(logo, FrameLayout.LayoutParams(width, -2, Gravity.CENTER))

        val density = resources.displayMetrics.density
        val spinner = ProgressBar(this)
        spinner.indeterminateTintList = ColorStateList.valueOf(Color.rgb(229, 9, 20))
        val size = (44 * density).toInt()
        val spinnerParams = FrameLayout.LayoutParams(
            size, size, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        spinnerParams.bottomMargin = (96 * density).toInt()
        screen.addView(spinner, spinnerParams)

        root.addView(screen)
        splash = screen

        logo.alpha = 0f
        logo.scaleX = 0.5f
        logo.scaleY = 0.5f
        logo.animate().alpha(1f).scaleX(1f).scaleY(1f)
            .setDuration(1200)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction { logo.animate().scaleX(1.08f).scaleY(1.08f).setDuration(2500).start() }
            .start()

        screen.postDelayed({
            minTimePassed = true
            hideSplashWhenReady()
        }, 2000)
        // Never stay on the loading screen forever (slow or no network)
        screen.postDelayed({ hideSplash() }, 10000)
    }

    private fun hideSplashWhenReady() {
        if (pageLoaded && minTimePassed) hideSplash()
    }

    private fun hideSplash() {
        val screen = splash ?: return
        splash = null
        offerSpeakerTest()
        screen.animate().alpha(0f).setDuration(400)
            .withEndAction { (screen.parent as? ViewGroup)?.removeView(screen) }
            .start()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }
}
