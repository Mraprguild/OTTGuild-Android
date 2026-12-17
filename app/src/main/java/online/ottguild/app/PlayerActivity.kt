package online.ottguild.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView

/** Native video player. HDR, Dolby Vision and Atmos depend on the stream and the device. */
@OptIn(UnstableApi::class)
class PlayerActivity : AppCompatActivity() {
    private lateinit var view: PlayerView
    private var player: ExoPlayer? = null
    private var testButton: View? = null
    private var atmosShown = false
    private var position = 0L
    private var shownFormat = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Block screenshots and screen recording
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        position = savedInstanceState?.getLong("position") ?: 0L

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()

        view = PlayerView(this)
        view.setShowSubtitleButton(true)
        view.keepScreenOn = true
        if (isTv()) {
            setContentView(view)
        } else {
            val gestures = PlayerGestureLayout(this)
            gestures.addView(view, FrameLayout.LayoutParams(-1, -1))
            setContentView(gestures)
        }

        // Not offered while the test itself is playing
        if (intent.getStringExtra(URL)?.startsWith("asset:") != true) {
            val button = dolbyTestButton(this) {
                finish()
                openSpeakerTest(this)
            }
            if (button != null) {
                addContentView(button, dolbyTestButtonPosition(this))
                testButton = button
            }
        } else {
            showDolbyDigitalBadge()
        }
    }

    override fun onStart() {
        super.onStart()
        val address = intent.getStringExtra(URL) ?: return finish()

        // Lightweight network engine: short, explicit timeouts so a dead or slow
        // server is detected quickly instead of hanging, and redirects across
        // http/https (common on CDNs) are followed automatically.
        val web = DefaultHttpDataSource.Factory()
            .setUserAgent(WebSettings.getDefaultUserAgent(this))
            .setDefaultRequestProperties(mapOf("Referer" to "https://ottguild.online/"))
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(12_000)
            .setAllowCrossProtocolRedirects(true)
        // Send each server only its own cookies, so signed-in links keep working
        val withCookies = ResolvingDataSource.Factory(web) { spec ->
            val cookie = CookieManager.getInstance().getCookie(spec.uri.toString())
            if (cookie == null) spec else spec.withAdditionalHeaders(mapOf("Cookie" to cookie))
        }

        // Buffering tuned for mobile networks: starts playback quickly (2.5s buffered)
        // and resumes quickly after a stall (5s), while still allowing up to 50s to be
        // buffered ahead so playback stays smooth once the network is good again.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 50_000,
                /* bufferForPlaybackMs = */ 2_500,
                /* bufferForPlaybackAfterRebufferMs = */ 5_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(DefaultDataSource.Factory(this, withCookies)))
            .setLoadControl(loadControl)
            .setSeekBackIncrementMs(10000)
            .setSeekForwardIncrementMs(10000)
            .build()
        exo.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true)
        exo.setHandleAudioBecomingNoisy(true)
        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Toast.makeText(this@PlayerActivity,
                    "Cannot play this video (${error.errorCodeName})",
                    Toast.LENGTH_LONG).show()
            }

            override fun onTracksChanged(tracks: Tracks) = showFormat(tracks)

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && address.startsWith("asset:")) finish()
            }
        })

        val item = MediaItem.Builder()
            .setUri(address)
            .setMimeType(mimeType(Uri.parse(address), intent.getStringExtra(TYPE)))
            .setMediaMetadata(
                MediaMetadata.Builder().setTitle(intent.getStringExtra(TITLE)).build())
            .build()
        view.player = exo
        exo.setMediaItem(item, position)
        exo.prepare()
        exo.play()
        player = exo
    }

    override fun onStop() {
        super.onStop()
        player?.let {
            position = it.currentPosition
            it.release()
        }
        player = null
        view.player = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong("position", player?.currentPosition ?: position)
    }

    // TV remote keys control the player
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
        // TV remote: press Up to select the test button, then OK
        testButton?.takeIf { it.isAttachedToWindow }?.let {
            if (it.hasFocus()) return super.dispatchKeyEvent(event)
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                if (event.action == KeyEvent.ACTION_DOWN) it.requestFocus()
                return true
            }
        }
        return view.dispatchKeyEvent(event) || super.dispatchKeyEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    /** Shows what the selected video and audio tracks contain. */
    private fun showFormat(tracks: Tracks) {
        val atmos = tracks.groups.any { group ->
            (0 until group.length).any {
                group.isTrackSelected(it) &&
                    group.getTrackFormat(it).sampleMimeType == MimeTypes.AUDIO_E_AC3_JOC
            }
        }
        if (atmos && !atmosShown) showAtmosBadge()
        val found = mutableListOf<String>()
        for (group in tracks.groups) {
            for (i in 0 until group.length) {
                if (group.isTrackSelected(i)) {
                    describe(group.getTrackFormat(i))?.let { found.add(it) }
                }
            }
        }
        val text = found.joinToString(" | ")
        if (text.isNotEmpty() && text != shownFormat) {
            shownFormat = text
            Toast.makeText(this, "Stream: $text", Toast.LENGTH_LONG).show()
        }
    }

    /** Plain text label, shown for 20 seconds when the audio track is Dolby Atmos. */
    private fun showAtmosBadge() {
        atmosShown = true
        val density = resources.displayMetrics.density
        val badge = TextView(this)
        badge.text = "Dolby Atmos"
        badge.textSize = 20f
        badge.setTextColor(Color.WHITE)
        badge.setBackgroundColor(0xB0000000.toInt())
        val pad = (12 * density).toInt()
        badge.setPadding(pad, pad / 2, pad, pad / 2)
        val params = FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START)
        val margin = (48 * density).toInt()
        params.setMargins(margin, margin, margin, margin)
        addContentView(badge, params)
        badge.postDelayed({ (badge.parent as? ViewGroup)?.removeView(badge) }, 20_000L)
    }

    /** Plain text label shown while the bundled 5.1 test plays; gone when it ends. */
    private fun showDolbyDigitalBadge() {
        val density = resources.displayMetrics.density
        val badge = TextView(this)
        badge.text = "Dolby Digital"
        badge.textSize = 20f
        badge.setTextColor(Color.WHITE)
        badge.setBackgroundColor(0xB0000000.toInt())
        val pad = (12 * density).toInt()
        badge.setPadding(pad, pad / 2, pad, pad / 2)
        val params = FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END)
        val margin = (48 * density).toInt()
        params.setMargins(margin, margin, margin, margin)
        addContentView(badge, params)
    }

    private fun describe(format: Format): String? {
        val transfer = format.colorInfo?.colorTransfer
        return when {
            format.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION ||
                format.codecs?.startsWith("dv") == true -> "Dolby Vision"
            transfer == C.COLOR_TRANSFER_ST2084 -> "HDR (PQ)"
            transfer == C.COLOR_TRANSFER_HLG -> "HDR (HLG)"
            format.sampleMimeType == MimeTypes.AUDIO_E_AC3_JOC -> "Dolby Atmos audio"
            format.sampleMimeType == MimeTypes.AUDIO_E_AC3 -> "Dolby Digital Plus audio"
            format.sampleMimeType == MimeTypes.AUDIO_AC3 -> "Dolby Digital audio"
            else -> null
        }
    }

    private fun mimeType(uri: Uri, type: String?): String? {
        val path = uri.path?.lowercase() ?: ""
        return when {
            type == "hls" || path.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
            type == "dash" || path.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
            else -> null
        }
    }

    companion object {
        private const val URL = "url"
        private const val TITLE = "title"
        private const val TYPE = "type"
        private val EXTENSIONS =
            listOf(".mp4", ".mkv", ".webm", ".m4v", ".m3u8", ".mpd")

        fun isVideoLink(uri: Uri): Boolean {
            val path = uri.path?.lowercase() ?: return false
            return uri.scheme == "https" && EXTENSIONS.any { path.endsWith(it) }
        }

        /** Plays the 5.1 test video bundled inside the app. */
        fun openSpeakerTest(context: Context) {
            context.startActivity(Intent(context, PlayerActivity::class.java)
                .putExtra(URL, "asset:///speaker_test.mp4")
                .putExtra(TITLE, "5.1 speaker test"))
        }

        /** Only secure https videos are played. */
        fun open(context: Context, url: String, title: String? = null, type: String? = null) {
            if (Uri.parse(url).scheme != "https") return
            context.startActivity(Intent(context, PlayerActivity::class.java)
                .putExtra(URL, url)
                .putExtra(TITLE, title)
                .putExtra(TYPE, type))
        }
    }
}
