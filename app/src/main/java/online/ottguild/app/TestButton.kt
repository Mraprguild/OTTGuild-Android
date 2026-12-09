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
 * Round "DD" symbol shown once in full screen. It removes itself after 20 seconds,
 * and once tapped it never appears again on this device.
 */
fun dolbyTestButton(context: Context, onClick: () -> Unit): View? {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    if (prefs.getBoolean(KEY_DOLBY_TEST_USED, false)) return null

    val density = context.resources.displayMetrics.density
    val badge = TextView(context)
    badge.text = "DD"
    badge.textSize = 15f
    badge.typeface = Typeface.DEFAULT_BOLD
    badge.setTextColor(Color.WHITE)
    badge.gravity = Gravity.CENTER
    badge.isFocusable = true
    badge.isClickable = true
    badge.contentDescription = "Dolby Digital test"
    badge.background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.rgb(229, 9, 20))
        setStroke((2 * density).toInt(), Color.WHITE)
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
    val density = context.resources.displayMetrics.density
    val size = (52 * density).toInt()
    val margin = (48 * density).toInt()
    return FrameLayout.LayoutParams(size, size, Gravity.TOP or Gravity.END).apply {
        setMargins(margin, margin, margin, margin)
    }
}
