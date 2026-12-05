package online.ottguild.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.provider.Settings
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** "Connection Lost" screen with retry, network settings and live status. */
class OfflineScreen(private val activity: Activity, private val onRetry: () -> Unit) {
    private val density = activity.resources.displayMetrics.density
    private val red = Color.rgb(240, 40, 60)
    private val amber = Color.rgb(255, 190, 40)
    private val green = Color.rgb(60, 210, 110)
    private val connectivity =
        activity.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val internet = pill()
    private val server = pill()
    private val retry = button("\u21BB  Retry Connection", Color.rgb(214, 16, 52), 18f)
    val view: View = build()

    val isShown: Boolean get() = view.visibility == View.VISIBLE

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        private var wasLost = false

        override fun onLost(network: Network) {
            wasLost = true
            view.post { if (isShown) refreshStatus() }
        }

        // Reload by itself when the internet comes back
        override fun onAvailable(network: Network) {
            val returned = wasLost
            wasLost = false
            view.postDelayed({
                if (isShown) {
                    refreshStatus()
                    if (returned) onRetry()
                }
            }, 1500)
        }
    }

    init {
        view.visibility = View.GONE
        connectivity.registerDefaultNetworkCallback(networkCallback)
    }

    fun show() {
        view.visibility = View.VISIBLE
        refreshStatus()
        retry.requestFocus()
    }

    fun hide() {
        view.visibility = View.GONE
    }

    fun release() {
        connectivity.unregisterNetworkCallback(networkCallback)
    }

    private fun isOnline(): Boolean {
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        return capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }

    private fun refreshStatus() {
        setStatus(internet, "Internet: ", if (isOnline()) "Online" else "Offline",
            if (isOnline()) green else red)
        setStatus(server, "Server: ", "Checking...", amber)
        thread {
            val reachable = try {
                val connection =
                    URL("https://ottguild.online/").openConnection() as HttpURLConnection
                connection.requestMethod = "HEAD"
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                val code = connection.responseCode
                connection.disconnect()
                // 403 or 503 can be bot protection; the server still answered
                code < 500 || code == 503
            } catch (_: Exception) {
                false
            }
            view.post {
                setStatus(server, "Server: ", if (reachable) "Reachable" else "Unreachable",
                    if (reachable) green else red)
            }
        }
    }

    private fun setStatus(target: TextView, label: String, value: String, color: Int) {
        val text = SpannableString(label + value)
        text.setSpan(ForegroundColorSpan(color), label.length, text.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        target.text = text
    }

    private fun openSettings() {
        try {
            activity.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            try {
                activity.startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: ActivityNotFoundException) {
            }
        }
    }

    private fun dp(value: Int) = (value * density).toInt()

    private fun shape(fill: Int, stroke: Int, width: Int) = GradientDrawable().apply {
        cornerRadius = 100 * density
        setColor(fill)
        setStroke(dp(width), stroke)
    }

    private fun button(label: String, fill: Int, size: Float) = Button(activity).apply {
        text = label
        isAllCaps = false
        textSize = size
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        stateListAnimator = null
        // A thick white edge shows which button a TV remote has selected
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), shape(fill, Color.WHITE, 3))
            addState(intArrayOf(), shape(fill, Color.argb(120, 255, 130, 170), 1))
        }
    }

    private fun pill() = TextView(activity).apply {
        textSize = 13f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(10), dp(8), dp(10))
        background = shape(Color.rgb(30, 20, 36), Color.rgb(80, 66, 92), 1)
    }

    private fun text(value: CharSequence, size: Float) = TextView(activity).apply {
        text = value
        textSize = size
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
    }

    private fun art(resource: Int) = ImageView(activity).apply {
        setImageResource(resource)
        adjustViewBounds = true
    }

    private fun build(): View {
        val metrics = activity.resources.displayMetrics
        // Narrower column on TVs and in landscape
        val width = minOf(metrics.widthPixels, (maxOf(metrics.heightPixels, dp(480)) * 0.7f).toInt(),
            dp(600))

        val title = SpannableString("Connection Lost")
        title.setSpan(ForegroundColorSpan(red), 11, title.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

        val column = LinearLayout(activity)
        column.orientation = LinearLayout.VERTICAL
        column.gravity = Gravity.CENTER_HORIZONTAL

        fun add(child: View, w: Int, top: Int) {
            val params = LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT)
            params.topMargin = dp(top)
            column.addView(child, params)
        }

        val header = art(R.drawable.offline_header)
        header.contentDescription = "OTTGuild"
        add(header, width, 0)
        add(text(title, 30f).apply { typeface = Typeface.DEFAULT_BOLD }, width, 4)
        add(text("Unable to connect to OTTGuild.\nPlease check your internet connection.", 15f),
            width, 6)

        retry.setOnClickListener {
            refreshStatus()
            onRetry()
        }
        add(retry, (width * 0.78f).toInt(), 18)

        val settings = button("\u2699  Network Settings", Color.rgb(36, 24, 42), 15f)
        settings.setOnClickListener { openSettings() }
        add(settings, (width * 0.64f).toInt(), 12)

        val row = LinearLayout(activity)
        row.addView(internet, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(server, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(10) })
        add(row, (width * 0.9f).toInt(), 14)
        add(art(R.drawable.offline_footer), width, 8)

        val scroll = ScrollView(activity)
        scroll.setBackgroundColor(Color.rgb(18, 6, 18))
        scroll.isFillViewport = true
        scroll.isClickable = true
        scroll.addView(column, FrameLayout.LayoutParams(-1, -2))
        return scroll
    }
}
