package online.ottguild.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.media.AudioManager
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.roundToInt

/** Full-screen player wrapper: swipe left half for brightness, right half for volume. */
@SuppressLint("ViewConstructor")
class PlayerGestureLayout(private val activity: Activity) : FrameLayout(activity) {
    private val audio = activity.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val slop = ViewConfiguration.get(activity).scaledTouchSlop
    private val label = TextView(activity)
    private val hideLabel = Runnable { label.visibility = View.GONE }

    private var downX = 0f
    private var downY = 0f
    private var startLevel = 0f
    private var leftSide = false
    private var dragging = false

    init {
        setBackgroundColor(Color.BLACK)
        label.setTextColor(Color.WHITE)
        label.setBackgroundColor(0xB0000000.toInt())
        label.textSize = 18f
        label.setPadding(48, 24, 48, 24)
        label.visibility = View.GONE
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = abs(event.x - downX)
                val dy = abs(event.y - downY)
                // Only vertical drags are taken; taps and seek-bar drags reach the player
                if (event.pointerCount == 1 && dy > slop && dy > dx * 1.5f) {
                    dragging = true
                    leftSide = downX < width / 2f
                    downY = event.y
                    startLevel = if (leftSide) currentBrightness() else currentVolume()
                }
            }
        }
        return dragging
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_MOVE && dragging && height > 0) {
            val level = (startLevel + (downY - event.y) / (height * 0.8f)).coerceIn(0f, 1f)
            if (leftSide) setBrightness(level) else setVolume(level)
        }
        return true
    }

    private fun currentVolume(): Float =
        audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() /
            audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

    private fun setVolume(level: Float) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (level * max).roundToInt(), 0)
        show("Volume ${(level * 100).roundToInt()}%", Gravity.END)
    }

    private fun currentBrightness(): Float {
        val own = activity.window.attributes.screenBrightness
        if (own >= 0f) return own
        val system = Settings.System.getInt(
            activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        return (system / 255f).coerceIn(0f, 1f)
    }

    private fun setBrightness(level: Float) {
        activity.window.attributes = activity.window.attributes.apply {
            screenBrightness = level.coerceAtLeast(0.01f)
        }
        show("Brightness ${(level * 100).roundToInt()}%", Gravity.START)
    }

    private fun show(text: String, side: Int) {
        if (label.parent == null) addView(label, LayoutParams(-2, -2))
        label.layoutParams = LayoutParams(-2, -2, side or Gravity.CENTER_VERTICAL).apply {
            setMargins(64, 0, 64, 0)
        }
        label.text = text
        label.visibility = View.VISIBLE
        label.bringToFront()
        removeCallbacks(hideLabel)
        postDelayed(hideLabel, 800)
    }
}
