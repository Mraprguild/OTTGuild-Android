package online.ottguild.app

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread
import org.json.JSONObject

/** Checks GitHub releases and offers to download and install a newer APK. */
class Updater(private val activity: Activity) {
    private val repo = "Mraprguild/OTTGuild-Android"
    private var waitingForPermission: File? = null

    fun check() {
        val info = activity.packageManager.getApplicationInfo(
            activity.packageName, PackageManager.GET_META_DATA)
        if (info.metaData?.getBoolean("selfUpdate") != true) return

        thread {
            try {
                val connection = open("https://api.github.com/repos/$repo/releases/latest")
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val tag = JSONObject(body).getString("tag_name")
                val latest = tag.removePrefix("build-").toLong()
                if (latest > installedVersion()) activity.runOnUiThread { offer(tag) }
            } catch (_: Exception) {
                // Offline or GitHub unavailable: try again at the next launch
            }
        }
    }

    /** Continues the install after the user allows it in Settings. */
    fun resume() {
        val file = waitingForPermission ?: return
        if (canInstall()) {
            waitingForPermission = null
            install(file)
        }
    }

    @Suppress("DEPRECATION")
    private fun installedVersion(): Long {
        val info = activity.packageManager.getPackageInfo(activity.packageName, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
        else info.versionCode.toLong()
    }

    private fun open(address: String): HttpURLConnection {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 30000
        return connection
    }

    private fun gone() = activity.isFinishing || activity.isDestroyed

    private fun offer(tag: String) {
        if (gone()) return
        AlertDialog.Builder(activity)
            .setTitle("New update available")
            .setMessage("A new version of OTTGuild is ready.")
            .setPositiveButton("Update now") { _, _ -> download(tag) }
            .setNegativeButton("Later", null)
            .show()
    }

    private fun download(tag: String) {
        val progress = AlertDialog.Builder(activity)
            .setTitle("Downloading update")
            .setMessage("Please wait...")
            .setCancelable(false)
            .show()
        thread {
            try {
                val folder = File(activity.cacheDir, "updates").apply { mkdirs() }
                val file = File(folder, "OTTGuild.apk")
                val connection = open(
                    "https://github.com/$repo/releases/download/$tag/OTTGuild.apk")
                connection.inputStream.use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
                activity.runOnUiThread {
                    if (gone()) return@runOnUiThread
                    progress.dismiss()
                    if (canInstall()) install(file) else askPermission(file)
                }
            } catch (_: Exception) {
                activity.runOnUiThread {
                    if (gone()) return@runOnUiThread
                    progress.dismiss()
                    toast("Update download failed")
                }
            }
        }
    }

    private fun canInstall() = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
        activity.packageManager.canRequestPackageInstalls()

    private fun askPermission(file: File) {
        waitingForPermission = file
        toast("Allow OTTGuild to install updates, then go back")
        try {
            activity.startActivity(Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activity.packageName}")))
        } catch (_: ActivityNotFoundException) {
            toast("Open Settings and allow installs from OTTGuild")
        }
    }

    private fun install(file: File) {
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.files", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            activity.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            toast("This device cannot install the update")
        }
    }

    private fun toast(text: String) = Toast.makeText(activity, text, Toast.LENGTH_LONG).show()
}
