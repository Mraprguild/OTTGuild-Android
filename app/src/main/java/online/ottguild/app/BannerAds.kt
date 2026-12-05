package online.ottguild.app

import android.app.Activity
import android.view.View
import android.widget.FrameLayout
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlin.concurrent.thread

/** One banner at the bottom of the website screen. No ads on TV. */
class BannerAds(private val activity: Activity) {
    val container = FrameLayout(activity).apply { visibility = View.GONE }
    private var banner: AdView? = null
    private var started = false
    private var allowed = false

    /** Asks for consent where the law requires it, then loads the banner. */
    fun start() {
        if (activity.isTv()) return
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        consent.requestConsentInfoUpdate(
            activity, ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    if (consent.canRequestAds()) load()
                }
            },
            { if (consent.canRequestAds()) load() })
        // Consent already given at an earlier launch
        if (consent.canRequestAds()) load()
    }

    private fun load() {
        if (started || activity.isFinishing || activity.isDestroyed) return
        started = true
        thread {
            MobileAds.initialize(activity) {}
            activity.runOnUiThread {
                if (activity.isDestroyed) return@runOnUiThread
                val metrics = activity.resources.displayMetrics
                val width = (metrics.widthPixels / metrics.density).toInt()
                val view = AdView(activity)
                view.adUnitId = activity.getString(R.string.banner_ad_unit)
                view.setAdSize(
                    AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, width))
                container.addView(view)
                banner = view
                view.loadAd(AdRequest.Builder().build())
                update(allowed)
            }
        }
    }

    /** Hidden over the loading screen, the offline screen and full-screen video. */
    fun update(show: Boolean) {
        allowed = show
        val visible = show && banner != null
        container.visibility = if (visible) View.VISIBLE else View.GONE
        if (visible) banner?.resume() else banner?.pause()
    }

    fun release() {
        banner?.destroy()
        banner = null
    }
}
