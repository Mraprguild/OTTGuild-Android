package online.ottguild.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

/** Neon rings that spread from the Wi-Fi platform and the red cross in the artwork. */
class PulseView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    /** Position in the animation, from 0 to 1. */
    var phase = 0f
        set(value) {
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        // Coordinates are measured on the 1199 pixel wide artwork
        val unit = width / 1199f
        paint.strokeWidth = 4 * unit
        for (i in 0..2) {
            val p = (phase + i / 3f) % 1f
            val rx = (230 + 190 * p) * unit
            val ry = (28 + 24 * p) * unit
            paint.color = if (i % 2 == 0) Color.rgb(255, 40, 80) else Color.rgb(150, 80, 255)
            paint.alpha = ((1 - p) * 170).toInt()
            canvas.drawOval(600 * unit - rx, 522 * unit - ry,
                600 * unit + rx, 522 * unit + ry, paint)
        }
        val p = (phase * 2) % 1f
        paint.color = Color.rgb(255, 50, 60)
        paint.alpha = ((1 - p) * 220).toInt()
        canvas.drawCircle(681 * unit, 466 * unit, (58 + 40 * p) * unit, paint)
    }
}
