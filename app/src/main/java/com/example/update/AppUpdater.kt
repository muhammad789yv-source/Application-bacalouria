package com.example.update

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.data.LiveAppConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipFile
import kotlin.math.max

/** A newer release published on GitHub (or configured via Force Update). */
data class UpdateInfo(
    val versionCode: Int,
    val downloadUrl: String,
    val sizeBytes: Long,
    val versionName: String = "",
    val releaseNotes: String = "",
)

/** Detailed live download progress for the in-app mandatory update screen. */
data class DownloadProgress(
    val fraction: Float,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val bytesPerSecond: Long,
)

/**
 * Checks the app's own GitHub release for a newer build, downloads the APK directly inside
 * the app over HTTPS, verifies its integrity and package identity, and hands it to the
 * standard Android system installer.
 */
object AppUpdater {

    private const val RELEASE_API =
        "https://api.github.com/repos/muhammad789yv-source/Application-bacalouria/releases/latest"
    private const val USER_AGENT = "BaccalaureateTracker"
    private const val APK_FILE_NAME = "update.apk"
    private const val UPDATES_DIR = "updates"
    private const val FILE_PROVIDER_SUFFIX = ".fileprovider"
    private const val MAX_REDIRECTS = 6

    private val VERSION_CODE_REGEX = Regex("versionCode\\s*[:=]\\s*(\\d+)", RegexOption.IGNORE_CASE)
    private val BUILD_NUMBER_REGEX = Regex("(?:build|ver|v|#)[\\s._-]*(\\d{2,6})", RegexOption.IGNORE_CASE)
    private val SEMVER_PATCH_REGEX = Regex("v?\\d+\\.\\d+\\.(\\d{2,6})")

    private const val KEY_LAST_CHECK_AT = "last_check_at_ms"
    private const val KEY_LAST_CHECK_VERSION = "last_check_version"
    private const val CHECK_CACHE_MS = 30L * 60L * 1000L

    // Persistent lock keys so offline/relaunch cannot bypass a discovered mandatory update.
    private const val KEY_REQUIRED_VERSION = "required_version_code"
    private const val KEY_REQUIRED_URL = "required_download_url"
    private const val KEY_REQUIRED_SIZE = "required_size_bytes"
    private const val KEY_REQUIRED_NAME = "required_version_name"
    private const val KEY_REQUIRED_NOTES = "required_release_notes"
    private const val KEY_DOWNLOADED_VERSION = "downloaded_apk_version_code"

    // Persistent remote Firestore force-update config (locks app even before login / offline / GitHub rate-limit).
    private const val KEY_REMOTE_FORCE_ENABLED = "remote_force_enabled"
    private const val KEY_REMOTE_MIN_VERSION = "remote_min_version_code"
    private const val KEY_REMOTE_LATEST_NAME = "remote_latest_version_name"
    private const val KEY_REMOTE_UPDATE_URL = "remote_update_url"
    private const val KEY_REMOTE_UPDATE_MSG = "remote_update_message"

    private const val CHANNEL_ID = "app_updates"
    private const val NOTIFICATION_ID = 4311
    private const val PREFS_NAME = "app_updates_prefs"
    private const val KEY_LAST_NOTIFIED = "last_notified_version"

    private const val JOB_ID = 4312
    private const val CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
    private const val AUTO_CHECK_INTERVAL_MS = 2L * 60L * 60L * 1000L

    private const val KEY_AUTO_UPDATE_ENABLED = "auto_update_enabled"
    private const val KEY_AUTO_UPDATE_WIFI_ONLY = "auto_update_wifi_only"
    private const val KEY_LAST_NOTIFIED_READY = "last_notified_ready_version"

    /** True when the student enabled automatic background checking & pre-downloading of updates. */
    fun isAutoUpdateEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_UPDATE_ENABLED, false)

    /** Persists the Auto-Update toggle and immediately re-arms the background JobScheduler job. */
    fun setAutoUpdateEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_AUTO_UPDATE_ENABLED, enabled)
            .apply()
        schedulePeriodicCheck(context, forceReschedule = true)
    }

    /** True when background auto-downloads should only run on Wi-Fi / unmetered networks. */
    fun isAutoUpdateWifiOnly(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_UPDATE_WIFI_ONLY, true)

    /** Persists the Wi-Fi-only toggle and immediately re-arms the background JobScheduler job. */
    fun setAutoUpdateWifiOnly(context: Context, wifiOnly: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_AUTO_UPDATE_WIFI_ONLY, wifiOnly)
            .apply()
        if (isAutoUpdateEnabled(context)) {
            schedulePeriodicCheck(context, forceReschedule = true)
        }
    }

    /** Returns true if a newer update APK is already downloaded and verified in cache. */
    fun hasVerifiedCachedUpdateReady(context: Context): Boolean {
        val info = loadRequiredUpdate(context) ?: return false
        return getVerifiedCachedApk(context, info) != null
    }

    /** Validates that a URL is HTTPS before downloading an APK inside the app. */
    fun isValidHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        return runCatching {
            val parsed = Uri.parse(trimmed)
            parsed.scheme.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    /** Formats a byte count nicely for Arabic UI display. */
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) {
            String.format(java.util.Locale.US, "%.1f م.ب", mb)
        } else {
            String.format(java.util.Locale.US, "%.0f ك.ب", max(1.0, kb))
        }
    }

    /**
     * Checks GitHub for a newer release and returns `(reachable, updateInfo)`.
     * Retries once when the network momentarily drops at launch.
     */
    suspend fun checkForUpdateDetailed(context: Context, force: Boolean = false): Pair<Boolean, UpdateInfo?> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force) {
            val lastCheck = prefs.getLong(KEY_LAST_CHECK_AT, 0L)
            val age = now - lastCheck
            if (lastCheck > 0L && age in 0 until CHECK_CACHE_MS) {
                if (prefs.getInt(KEY_LAST_CHECK_VERSION, 0) <= BuildConfig.VERSION_CODE) {
                    return true to null
                }
            }
        }
        var reachable = false
        var found: UpdateInfo? = null
        for (attempt in 0 until 2) {
            val result = checkOnce()
            reachable = result.first
            found = result.second
            if (reachable) break
            if (attempt == 0) delay(1500L)
        }
        if (reachable) {
            prefs.edit()
                .putLong(KEY_LAST_CHECK_AT, System.currentTimeMillis())
                .putInt(KEY_LAST_CHECK_VERSION, found?.versionCode ?: 0)
                .apply()
            if (found != null) {
                saveRequiredUpdate(context, found)
            } else if (loadRemoteMandatoryConfig(context) == null) {
                // Only clear cached GitHub lock when no remote Firestore mandatory gate is active.
                clearRequiredUpdate(context)
                clearCachedApk(context)
            }
        }
        return reachable to found
    }

    /** Convenience wrapper returning the newer release or null. */
    suspend fun checkForUpdate(context: Context, force: Boolean = false): UpdateInfo? =
        checkForUpdateDetailed(context, force).second

    /** Stores the latest Firestore `app_config/live` mandatory-update directive locally. */
    fun saveRemoteMandatoryConfig(context: Context, config: LiveAppConfig) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        val isMandatoryNow = config.forceUpdateEnabled &&
            config.minRequiredVersionCode > BuildConfig.VERSION_CODE.toLong()
        if (isMandatoryNow) {
            prefs
                .putBoolean(KEY_REMOTE_FORCE_ENABLED, true)
                .putLong(KEY_REMOTE_MIN_VERSION, config.minRequiredVersionCode)
                .putString(KEY_REMOTE_LATEST_NAME, config.latestVersionName)
                .putString(KEY_REMOTE_UPDATE_URL, config.updateUrl)
                .putString(KEY_REMOTE_UPDATE_MSG, config.updateMessage.ifBlank { config.changelogNote })
        } else {
            prefs
                .putBoolean(KEY_REMOTE_FORCE_ENABLED, false)
                .remove(KEY_REMOTE_MIN_VERSION)
                .remove(KEY_REMOTE_LATEST_NAME)
                .remove(KEY_REMOTE_UPDATE_URL)
                .remove(KEY_REMOTE_UPDATE_MSG)
        }
        prefs.apply()
    }

    /** Restores a locally persisted Firestore mandatory-update directive if this build is still older. */
    fun loadRemoteMandatoryConfig(context: Context): LiveAppConfig? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_REMOTE_FORCE_ENABLED, false)) return null
        val minVersion = prefs.getLong(KEY_REMOTE_MIN_VERSION, 0L)
        if (minVersion <= BuildConfig.VERSION_CODE.toLong()) {
            clearRemoteMandatoryConfig(context)
            return null
        }
        return LiveAppConfig(
            forceUpdateEnabled = true,
            minRequiredVersionCode = minVersion,
            latestVersionName = prefs.getString(KEY_REMOTE_LATEST_NAME, "").orEmpty(),
            updateUrl = prefs.getString(KEY_REMOTE_UPDATE_URL, "").orEmpty(),
            updateMessage = prefs.getString(KEY_REMOTE_UPDATE_MSG, "").orEmpty(),
        )
    }

    fun clearRemoteMandatoryConfig(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_REMOTE_FORCE_ENABLED, false)
            .remove(KEY_REMOTE_MIN_VERSION)
            .remove(KEY_REMOTE_LATEST_NAME)
            .remove(KEY_REMOTE_UPDATE_URL)
            .remove(KEY_REMOTE_UPDATE_MSG)
            .apply()
    }

    /** Stores a required update so closing/reopening offline cannot bypass it. */
    fun saveRequiredUpdate(context: Context, info: UpdateInfo) {
        if (info.versionCode <= BuildConfig.VERSION_CODE) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putInt(KEY_REQUIRED_VERSION, info.versionCode)
            .putString(KEY_REQUIRED_URL, info.downloadUrl)
            .putLong(KEY_REQUIRED_SIZE, info.sizeBytes)
            .putString(KEY_REQUIRED_NAME, info.versionName)
            .putString(KEY_REQUIRED_NOTES, info.releaseNotes)
            .apply()
    }

    /**
     * Loads a previously discovered mandatory update if this build is still older than it.
     * Automatically clears the stored lock and stale APK once the user updates.
     */
    fun loadRequiredUpdate(context: Context): UpdateInfo? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val requiredCode = prefs.getInt(KEY_REQUIRED_VERSION, 0)
        if (requiredCode <= 0) return null
        if (BuildConfig.VERSION_CODE >= requiredCode) {
            clearRequiredUpdate(context)
            clearCachedApk(context)
            return null
        }
        val url = prefs.getString(KEY_REQUIRED_URL, "").orEmpty()
        if (!isValidHttpsUrl(url)) return null
        return UpdateInfo(
            versionCode = requiredCode,
            downloadUrl = url,
            sizeBytes = prefs.getLong(KEY_REQUIRED_SIZE, 0L),
            versionName = prefs.getString(KEY_REQUIRED_NAME, "").orEmpty(),
            releaseNotes = sanitizeReleaseNotes(prefs.getString(KEY_REQUIRED_NOTES, "").orEmpty()),
        )
    }

    fun clearRequiredUpdate(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove(KEY_REQUIRED_VERSION)
            .remove(KEY_REQUIRED_URL)
            .remove(KEY_REQUIRED_SIZE)
            .remove(KEY_REQUIRED_NAME)
            .remove(KEY_REQUIRED_NOTES)
            .apply()
    }

    /** Returns an already-downloaded, verified APK for [info] if present in cache. */
    fun getVerifiedCachedApk(context: Context, info: UpdateInfo): File? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedVersion = prefs.getInt(KEY_DOWNLOADED_VERSION, 0)
        if (cachedVersion != info.versionCode) return null
        val file = File(File(context.cacheDir, UPDATES_DIR), APK_FILE_NAME)
        if (!isVerifiedApk(context, file)) {
            runCatching { file.delete() }
            prefs.edit().remove(KEY_DOWNLOADED_VERSION).apply()
            return null
        }
        return file
    }

    fun clearCachedApk(context: Context) {
        val file = File(File(context.cacheDir, UPDATES_DIR), APK_FILE_NAME)
        runCatching { if (file.exists()) file.delete() }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove(KEY_DOWNLOADED_VERSION)
            .apply()
    }

    private suspend fun checkOnce(): Pair<Boolean, UpdateInfo?> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 9000
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (connection.responseCode !in 200..299) return@withContext false to null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val rawBody = json.optString("body")
            val releaseName = json.optString("name").trim()
            val tagName = json.optString("tag_name").trim().ifBlank { releaseName }

            val remoteVersionCode = VERSION_CODE_REGEX.find(rawBody)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: VERSION_CODE_REGEX.find(releaseName)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: BUILD_NUMBER_REGEX.find(tagName)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: BUILD_NUMBER_REGEX.find(releaseName)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: SEMVER_PATCH_REGEX.find(tagName)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    ?.takeIf { it >= 100 }
                ?: return@withContext true to null

            if (remoteVersionCode <= BuildConfig.VERSION_CODE) return@withContext true to null

            val cleanNotes = sanitizeReleaseNotes(rawBody)

            val assets = json.optJSONArray("assets") ?: return@withContext true to null
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                val url = asset.optString("browser_download_url")
                if (!isValidHttpsUrl(url)) continue
                return@withContext true to UpdateInfo(
                    versionCode = remoteVersionCode,
                    downloadUrl = url,
                    sizeBytes = asset.optLong("size"),
                    versionName = tagName.removePrefix("v"),
                    releaseNotes = cleanNotes,
                )
            }
            true to null
        } catch (_: Exception) {
            false to null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Cleans raw GitHub markdown, HTML tags, URLs, backticks, and developer-only notes
     * so students see crisp, readable Arabic update highlights without raw code symbols.
     */
    fun sanitizeReleaseNotes(raw: String): String {
        if (raw.isBlank()) return ""
        val devNoiseMarkers = listOf(
            "versioncode",
            "debug_keystore",
            "github secret",
            "keystore",
            "sha1",
            "sha256",
            "action-gh-release",
            "workflow",
            "google_services_json",
        )
        val noComments = raw
            .replace(Regex("<!--[\\s\\S]*?-->"), " ")
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("<[^>]+>"), " ")
        return noComments
            .lineSequence()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    !VERSION_CODE_REGEX.containsMatchIn(line) &&
                    devNoiseMarkers.none { line.lowercase().contains(it) }
            }
            .map { line ->
                line
                    .replace(Regex("^#{1,6}\\s*"), "")
                    .replace(Regex("^[-*•+]\\s*(\\[[ xX]]\\s*)?"), "")
                    .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
                    .replace(Regex("https?://\\S+"), "")
                    .replace("**", "")
                    .replace("__", "")
                    .replace("`", "")
                    .replace("*", "")
                    .replace(Regex("\\s{2,}"), " ")
                    .trim()
            }
            .filter { it.length >= 2 }
            .take(8)
            .joinToString("\n")
            .take(650)
    }

    /**
     * Follows up to [MAX_REDIRECTS] HTTPS redirects manually so CDN redirects (GitHub →
     * objects.githubusercontent.com) work reliably while strictly disallowing HTTPS→HTTP downgrades.
     */
    private fun openHttpsDownloadConnection(startUrl: String): HttpURLConnection {
        var currentUrl = startUrl
        repeat(MAX_REDIRECTS) {
            if (!isValidHttpsUrl(currentUrl)) {
                throw SecurityException("رابط التحديث غير آمن (يجب أن يبدأ بـ HTTPS).")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                requestMethod = "GET"
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
            }
            val code = conn.responseCode
            if (code in 300..308 && code != 304) {
                val next = conn.getHeaderField("Location")
                conn.disconnect()
                if (next.isNullOrBlank()) throw IllegalStateException("فشل توجيه رابط التحديث.")
                currentUrl = URL(URL(currentUrl), next).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("عدد تحويلات رابط التحديث تجاوز الحد المسموح.")
    }

    /**
     * Downloads the APK directly inside app cache with live speed & byte progress.
     * Deletes any incomplete file automatically if canceled or failed.
     */
    suspend fun downloadApkWithProgress(
        context: Context,
        info: UpdateInfo,
        onProgress: ((DownloadProgress) -> Unit)? = null,
    ): File? = withContext(Dispatchers.IO) {
        if (!isValidHttpsUrl(info.downloadUrl)) return@withContext null
        var connection: HttpURLConnection? = null
        val directory = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
        val target = File(directory, APK_FILE_NAME)
        val tempFile = File(directory, "$APK_FILE_NAME.part")
        var completed = false
        try {
            if (tempFile.exists()) tempFile.delete()
            connection = openHttpsDownloadConnection(info.downloadUrl)
            if (connection.responseCode !in 200..299) return@withContext null

            val contentLength = connection.contentLengthLong
            val total = when {
                contentLength > 0L -> contentLength
                info.sizeBytes > 0L -> info.sizeBytes
                else -> -1L
            }

            var copied = 0L
            var lastEmitMs = 0L
            val startedMs = System.currentTimeMillis()
            var windowStartMs = startedMs
            var windowBytes = 0L
            var speedBps = 0L

            connection.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        windowBytes += read

                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 160L || (total > 0L && copied >= total)) {
                            val windowElapsed = max(1L, now - windowStartMs)
                            val instantBps = (windowBytes * 1000L) / windowElapsed
                            speedBps = if (speedBps == 0L) instantBps else (speedBps * 3 + instantBps) / 4
                            if (windowElapsed >= 1000L) {
                                windowStartMs = now
                                windowBytes = 0L
                            }
                            lastEmitMs = now
                            if (onProgress != null) {
                                val fraction = if (total > 0L) {
                                    (copied.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    -1f
                                }
                                withContext(Dispatchers.Main) {
                                    onProgress(
                                        DownloadProgress(
                                            fraction = fraction,
                                            downloadedBytes = copied,
                                            totalBytes = total,
                                            bytesPerSecond = speedBps,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (tempFile.length() <= 0L) return@withContext null
            if (target.exists()) target.delete()
            if (!tempFile.renameTo(target)) return@withContext null
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putInt(KEY_DOWNLOADED_VERSION, info.versionCode)
                .apply()
            completed = true
            target
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
            if (!completed) {
                runCatching { tempFile.delete() }
            }
        }
    }

    /** Backwards-compatible wrapper emitting only progress fraction. */
    suspend fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: ((Float) -> Unit)? = null,
    ): File? = downloadApkWithProgress(context, info) { progress ->
        if (progress.fraction >= 0f) onProgress?.invoke(progress.fraction)
    }

    /** Checks available device storage leaving a 25 MB safety margin. */
    fun hasRoomFor(context: Context, info: UpdateInfo): Boolean {
        val needed = if (info.sizeBytes > 0L) info.sizeBytes else 60L * 1024L * 1024L
        val free = context.cacheDir.usableSpace
        return free <= 0L || free > needed + 25L * 1024L * 1024L
    }

    /**
     * Checks whether the downloaded file is a structurally valid APK (ZIP containing
     * `AndroidManifest.xml` and `classes.dex`).
     */
    fun isLikelyApk(file: File): Boolean {
        if (!file.isFile || file.length() < 4096L) return false
        return try {
            ZipFile(file).use { zip ->
                zip.getEntry("AndroidManifest.xml") != null && zip.getEntry("classes.dex") != null
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Stronger verification used by the mandatory in-app updater: checks APK ZIP structure
     * and confirms the archive's `packageName` matches this app when readable by PackageManager.
     */
    fun isVerifiedApk(context: Context, file: File): Boolean {
        if (!isLikelyApk(file)) return false
        return runCatching {
            val pm = context.packageManager
            val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(file.absolutePath, 0)
            }
            if (archiveInfo != null) {
                archiveInfo.packageName == context.packageName
            } else {
                true
            }
        }.getOrDefault(false)
    }

    /** True when Android allows this app to hand an APK to the system installer. */
    fun canInstall(activity: Activity): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            activity.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    /** Opens the system screen where the user grants install-unknown-apps permission. */
    fun openInstallPermissionSettings(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            activity.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${activity.packageName}"),
                ),
            )
        }
    }

    /** Sends an in-app notification once per new version. */
    fun notifyUpdateAvailable(context: Context, info: UpdateInfo) {
        runCatching {
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (prefs.getInt(KEY_LAST_NOTIFIED, 0) >= info.versionCode) return

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "تحديثات التطبيق",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "تنبيه لما ينزل إصدار جديد من التطبيق"
                }
                manager.createNotificationChannel(channel)
            }

            val openApp = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                context,
                0,
                openApp,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_baccalaureate)
                .setColor(0xFF0284C7.toInt())
                .setContentTitle("تحديث إجباري متاح للتطبيق")
                .setContentText("الإصدار #${info.versionCode} متاح الآن. افتح التطبيق للتحديث من الداخل.")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()

            manager.notify(NOTIFICATION_ID, notification)
            prefs.edit().putInt(KEY_LAST_NOTIFIED, info.versionCode).apply()
        }
    }

    /** Notifies the student once that the new APK finished auto-downloading and is ready to install. */
    fun notifyUpdateReadyToInstall(context: Context, info: UpdateInfo) {
        runCatching {
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (prefs.getInt(KEY_LAST_NOTIFIED_READY, 0) >= info.versionCode) return

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "تحديثات التطبيق",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "تنبيه لما ينزل إصدار جديد من التطبيق"
                }
                manager.createNotificationChannel(channel)
            }

            val openApp = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                context,
                1,
                openApp,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val label = info.versionName.ifBlank { "#${info.versionCode}" }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_baccalaureate)
                .setColor(0xFF0F766E.toInt())
                .setContentTitle("التحديث جاهز للتثبيت الآن")
                .setContentText("تم تنزيل الإصدار $label تلقائياً والتحقق منه. اضغط لتأكيد التثبيت.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()

            manager.notify(NOTIFICATION_ID, notification)
            prefs.edit().putInt(KEY_LAST_NOTIFIED_READY, info.versionCode).apply()
        }
    }

    /** Schedules a periodic background update check (2h + auto-download when Auto-Update is ON, 6h otherwise). */
    fun schedulePeriodicCheck(context: Context, forceReschedule: Boolean = false) {
        runCatching {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                ?: return
            val autoEnabled = isAutoUpdateEnabled(context)
            val wifiOnly = isAutoUpdateWifiOnly(context)
            if (forceReschedule) {
                scheduler.cancel(JOB_ID)
            } else if (scheduler.getPendingJob(JOB_ID) != null) {
                return
            }
            val component = ComponentName(context, UpdateCheckJobService::class.java)
            val interval = if (autoEnabled) AUTO_CHECK_INTERVAL_MS else CHECK_INTERVAL_MS
            val networkType = if (autoEnabled && wifiOnly) {
                JobInfo.NETWORK_TYPE_UNMETERED
            } else {
                JobInfo.NETWORK_TYPE_ANY
            }
            val job = JobInfo.Builder(JOB_ID, component)
                .setPeriodic(interval)
                .setPersisted(true)
                .setRequiredNetworkType(networkType)
                .build()
            scheduler.schedule(job)
        }
    }

    /** JobService executed periodically by the OS. */
    class UpdateCheckJobService : JobService() {
        override fun onStartJob(params: JobParameters?): Boolean {
            val appContext = applicationContext
            Thread {
                runCatching {
                    val found = runBlocking { checkForUpdate(appContext, force = true) }
                    if (found != null) {
                        if (isAutoUpdateEnabled(appContext)) {
                            val existing = getVerifiedCachedApk(appContext, found)
                            if (existing != null) {
                                notifyUpdateReadyToInstall(appContext, found)
                            } else if (hasRoomFor(appContext, found)) {
                                val downloaded = runBlocking { downloadApkWithProgress(appContext, found) }
                                if (downloaded != null && isVerifiedApk(appContext, downloaded)) {
                                    notifyUpdateReadyToInstall(appContext, found)
                                } else {
                                    clearCachedApk(appContext)
                                    notifyUpdateAvailable(appContext, found)
                                }
                            } else {
                                notifyUpdateAvailable(appContext, found)
                            }
                        } else {
                            notifyUpdateAvailable(appContext, found)
                        }
                    }
                }
                jobFinished(params, false)
            }.start()
            return true
        }

        override fun onStopJob(params: JobParameters?): Boolean = true
    }

    /** Safely hands the verified APK to the system installer. */
    fun launchInstaller(activity: Activity, apk: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            activity,
            activity.packageName + FILE_PROVIDER_SUFFIX,
            apk,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        activity.startActivity(intent)
    }

    fun installApk(activity: Activity, apk: File) {
        launchInstaller(activity, apk)
    }
}
