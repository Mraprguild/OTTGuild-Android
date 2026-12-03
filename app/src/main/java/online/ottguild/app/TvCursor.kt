package online.ottguild.app

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup

/** On-screen pointer for TV remotes: arrows move it, OK clicks. */
class TvCursor(private val activity: Activity, private val onScroll: (Int, Int) -> Unit) {
    private val density = activity.resources.displayMetrics.density
    private val radius = 12 * density
    private var x = -1f
    private var y = -1f
    private val hide = Runnable { dot.visibility = View.INVISIBLE }

    private val dot = object : View(activity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(200, 229, 9, 20)
            canvas.drawCircle(radius, radius, radius * 0.8f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2 * density
            paint.color = Color.WHITE
            canvas.drawCircle(radius, radius, radius * 0.8f, paint)
        }
    }

    /** Returns true when the key was used by the pointer. */
    fun handle(event: KeyEvent): Boolean {
        val code = event.keyCode
        val isOk = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
        val isArrow = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN ||
            code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT
        if (!isOk && !isArrow) return false

        val screen = activity.window.decorView as ViewGroup
        if (screen.width == 0) return false
        if (x < 0) {
            x = screen.width / 2f
            y = screen.height / 2f
        }
        if (dot.parent == null) {
            screen.addView(dot, ViewGroup.LayoutParams((radius * 2).toInt(), (radius * 2).toInt()))
        }

        if (event.action == KeyEvent.ACTION_DOWN) {
            if (isArrow) move(code, event.repeatCount, screen)
            else if (event.repeatCount == 0) click(screen)
            show()
        }
        return true
    }

    private fun move(code: Int, repeat: Int, screen: View) {
        // Holding an arrow speeds the pointer up
        val step = (24 + minOf(repeat, 10) * 6) * density
        var dx = 0f
        var dy = 0f
        when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> dy = -step
            KeyEvent.KEYCODE_DPAD_DOWN -> dy = step
            KeyEvent.KEYCODE_DPAD_LEFT -> dx = -step
            KeyEvent.KEYCODE_DPAD_RIGHT -> dx = step
        }
        val nextX = x + dx
        val nextY = y + dy
        // Pushing against an edge scrolls the page
        if (nextX < 0 || nextX > screen.width - 1 || nextY < 0 || nextY > screen.height - 1) {
            onScroll((dx * 2).toInt(), (dy * 2).toInt())
        }
        x = nextX.coerceIn(0f, screen.width - 1f)
        y = nextY.coerceIn(0f, screen.height - 1f)
    }

    private fun click(screen: View) {
        val time = SystemClock.uptimeMillis()
        for (action in intArrayOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val touch = MotionEvent.obtain(time, SystemClock.uptimeMillis(), action, x, y, 0)
            touch.source = InputDevice.SOURCE_TOUCHSCREEN
            screen.dispatchTouchEvent(touch)
            touch.recycle()
        }
    }

    private fun show() {
        dot.translationX = x - radius
        dot.translationY = y - radius
        dot.visibility = View.VISIBLE
        dot.bringToFront()
        dot.removeCallbacks(hide)
        dot.postDelayed(hide, 6000)
    }
}
