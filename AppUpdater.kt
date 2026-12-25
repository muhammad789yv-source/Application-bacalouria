package com.example.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A newer release published on GitHub. */
data class UpdateInfo(
    val versionCode: Int,
    val downloadUrl: String,
    val sizeBytes: Long,
)

/**
 * Checks the app's own GitHub release for a newer build and installs it.
 * Everything here fails quietly: if GitHub is unreachable the app simply carries on.
 */
object AppUpdater {

    private const val RELEASE_API =
        "https://api.github.com/repos/muhammad789yv-source/Application-bacalouria/releases/latest"
    private const val USER_AGENT = "BaccalaureateTracker"
    private const val APK_FILE_NAME = "update.apk"
    private const val FILE_PROVIDER_SUFFIX = ".fileprovider"

    private val VERSION_CODE_REGEX = Regex("versionCode\\s*:\\s*(\\d+)")

    /**
     * Returns the newer release, or null when this build is up to date or the check failed.
     * GitHub allows 60 anonymous calls an hour per network, so a busy shared network can
     * answer 403; we try a few times before giving up quietly.
     */
    suspend fun checkForUpdate(): UpdateInfo? {
        repeat(3) { attempt ->
            val found = checkOnce()
            if (found != null) return found
            if (attempt < 2) delay(1500L * (attempt + 1))
        }
        return null
    }

    private suspend fun checkOnce(): UpdateInfo? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (connection.responseCode !in 200..299) return@withContext null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)

            val remoteVersionCode = VERSION_CODE_REGEX
                .find(json.optString("body"))
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
                ?: return@withContext null

            if (remoteVersionCode <= BuildConfig.VERSION_CODE) return@withContext null

            val assets = json.optJSONArray("assets") ?: return@withContext null
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                val url = asset.optString("browser_download_url")
                if (url.isBlank()) continue
                return@withContext UpdateInfo(
                    versionCode = remoteVersionCode,
                    downloadUrl = url,
                    sizeBytes = asset.optLong("size"),
                )
            }
            null
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** Downloads the APK into the cache folder. Returns null on any failure. */
    suspend fun downloadApk(context: Context, info: UpdateInfo): File? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val directory = File(context.cacheDir, "updates").apply { mkdirs() }
            val target = File(directory, APK_FILE_NAME)
            if (target.exists()) target.delete()

            connection = (URL(info.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (connection.responseCode !in 200..299) return@withContext null
            connection.inputStream.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            if (target.length() <= 0L) null else target
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** True when Android will let this app hand an APK to the system installer. */
    fun canInstall(activity: Activity): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            activity.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    /** Opens the system screen where the user allows this app to install packages. */
    fun openInstallPermissionSettings(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            activity.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${activity.packageName}"),
                ),
            )
        } catch (_: Exception) {
            // Nothing else to do; the user can allow it from system settings.
        }
    }

    /** Hands the downloaded APK to the system installer. */
    fun installApk(activity: Activity, apk: File) {
        val uri = FileProvider.getUriForFile(
            activity,
            activity.packageName + FILE_PROVIDER_SUFFIX,
            apk,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activity.startActivity(intent)
    }
}
