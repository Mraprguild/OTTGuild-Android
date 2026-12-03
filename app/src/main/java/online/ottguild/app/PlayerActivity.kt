package online.ottguild.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

/**
 * Native player. HDR, Dolby Vision and Dolby Atmos play only when the video,
 * the device and the connected screen or speakers all support them.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class PlayerActivity : AppCompatActivity() {
    private var player: ExoPlayer? = null
    private lateinit var view: PlayerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.data
        if (url == null || url.scheme != "https") {
            finish()
            return
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        view = PlayerView(this)
        view.setShowSubtitleButton(true)
        val root = if (isTv()) FrameLayout(this) else PlayerGestureLayout(this)
        root.addView(view, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()

        val exo = ExoPlayer.Builder(this).build()
        val audio = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        exo.setAudioAttributes(audio, true)
        exo.setHandleAudioBecomingNoisy(true)
        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Toast.makeText(
                    this@PlayerActivity,
                    "Cannot play this video (${error.errorCodeName})",
                    Toast.LENGTH_LONG
                ).show()
            }
        })
        view.player = exo
        player = exo
        exo.setMediaItem(MediaItem.fromUri(url))
        exo.seekTo(savedInstanceState?.getLong("position") ?: 0L)
        exo.prepare()
        exo.playWhenReady = true
        view.requestFocus()
    }

    // Lets a TV remote drive the player controls
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        (event.keyCode != KeyEvent.KEYCODE_BACK && ::view.isInitialized &&
            view.dispatchKeyEvent(event)) || super.dispatchKeyEvent(event)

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

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong("position", player?.currentPosition ?: 0L)
    }

    override fun onStop() {
        super.onStop()
        player?.pause()
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }

    companion object {
        private val types = listOf(".m3u8", ".mpd", ".mp4", ".mkv")

        /** True for a direct https video link. */
        fun canPlay(url: Uri): Boolean {
            val path = url.path?.lowercase() ?: return false
            return url.scheme == "https" && types.any { path.endsWith(it) }
        }

        fun intent(context: Context, url: Uri): Intent =
            Intent(context, PlayerActivity::class.java).setData(url)
    }
}
