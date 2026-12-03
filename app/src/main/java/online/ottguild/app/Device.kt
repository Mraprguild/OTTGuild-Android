package online.ottguild.app

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration

fun Context.isTv(): Boolean {
    val manager = getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
    return manager.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}
