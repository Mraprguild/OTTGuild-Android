package online.ottguild.app

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private var fullView: View? = null
    private var fullCallback: WebChromeClient.CustomViewCallback? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this)
        web = WebView(this)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        root.addView(web)
        root.addView(bar, FrameLayout.LayoutParams(-1, 12))
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val s = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(s.left, s.top, s.right, s.bottom)
            insets
        }

        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url
                val host = url.host ?: ""
                if (host == "ottguild.online" || host.endsWith(".ottguild.online")) return false
                if (request.hasGesture() && url.scheme in listOf("http", "https", "mailto", "tel")) {
                    try { startActivity(Intent(Intent.ACTION_VIEW, url)) }
                    catch (_: ActivityNotFoundException) {}
                }
                return true
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                bar.progress = newProgress
                bar.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
            }
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                fullView = view
                fullCallback = callback
                (window.decorView as ViewGroup).addView(view, ViewGroup.LayoutParams(-1, -1))
                WindowCompat.getInsetsController(window, view)
                    .hide(WindowInsetsCompat.Type.systemBars())
            }
            override fun onHideCustomView() {
                val shown = fullView ?: return
                fullView = null
                (window.decorView as ViewGroup).removeView(shown)
                fullCallback?.onCustomViewHidden()
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }

        onBackPressedDispatcher.addCallback(this) {
            when {
                fullView != null -> web.webChromeClient?.onHideCustomView()
                web.canGoBack() -> web.goBack()
                else -> finish()
            }
        }

        if (savedInstanceState == null) web.loadUrl("https://ottguild.online/")
        else web.restoreState(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }
}
