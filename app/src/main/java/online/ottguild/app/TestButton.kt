package online.ottguild.app

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout

private const val VISIBLE_MS = 15_000L

/** "Dolby Digital test" button for full screen. It removes itself after 15 seconds. */
fun dolbyTestButton(context: Context, onClick: () -> Unit): Button {
    val button = Button(context)
    button.text = "Dolby Digital test"
    button.isAllCaps = false
    val remove = Runnable { (button.parent as? ViewGroup)?.removeView(button) }
    button.setOnClickListener {
        remove.run()
        onClick()
    }
    button.postDelayed(remove, VISIBLE_MS)
    return button
}

fun dolbyTestButtonPosition(context: Context): FrameLayout.LayoutParams {
    val margin = (48 * context.resources.displayMetrics.density).toInt()
    return FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
        setMargins(margin, margin, margin, margin)
    }
}
