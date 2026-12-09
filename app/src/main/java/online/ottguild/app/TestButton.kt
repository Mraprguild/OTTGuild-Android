package online.ottguild.app

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView

private const val VISIBLE_MS = 20_000L
private const val PREFS = "ottguild_prefs"
private const val KEY_DOLBY_TEST_USED = "dolby_test_used"

/**
 * "DIGITAL SURROUND" wordmark badge shown once in full screen. It removes itself
 * after 20 seconds, and once tapped it never appears again on this device.
 */
fun dolbyTestButton(context: Context, onClick: () -> Unit): View? {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    if (prefs.getBoolean(KEY_DOLBY_TEST_USED, false)) return null

    val density = context.resources.displayMetrics.density
    val badge = TextView(context)
    badge.text = "DIGITAL\nSURROUND"
    badge.textSize = 10f
    badge.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    badge.letterSpacing = 0.15f
    badge.setTextColor(Color.WHITE)
    badge.gravity = Gravity.CENTER
    badge.isFocusable = true
    badge.isClickable = true
    badge.contentDescription = "Surround sound test"
    val pad = (14 * density).toInt()
    badge.setPadding(pad, (pad * 0.7f).toInt(), pad, (pad * 0.7f).toInt())
    badge.background = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = 10 * density
        setColor(0x99000000.toInt())
        setStroke((1 * density).toInt(), 0x80FFFFFF.toInt())
    }

    val remove = Runnable { (badge.parent as? ViewGroup)?.removeView(badge) }
    badge.setOnClickListener {
        prefs.edit().putBoolean(KEY_DOLBY_TEST_USED, true).apply()
        remove.run()
        onClick()
    }
    badge.postDelayed(remove, VISIBLE_MS)
    return badge
}

fun dolbyTestButtonPosition(context: Context): FrameLayout.LayoutParams {
    val margin = (48 * context.resources.displayMetrics.density).toInt()
    return FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
        setMargins(margin, margin, margin, margin)
    }
}
