package online.ottguild.app

import android.app.Application
import com.onesignal.OneSignal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class OTTGuildApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // The App ID is public. Never put the OneSignal REST API key in the app.
        OneSignal.initWithContext(this, "bbb8dcf7-9139-4cf1-a76c-b90660a08706")
        // No notification prompt on TV
        if (!isTv()) CoroutineScope(Dispatchers.Main).launch {
            OneSignal.Notifications.requestPermission(false)
        }
    }
}
