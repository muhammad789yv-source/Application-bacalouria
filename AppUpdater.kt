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
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import com.example.MainActivity
import com.example.R
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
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
    private const val UPDATES_DIR = "updates"
    private const val FILE_PROVIDER_SUFFIX = ".fileprovider"

    private val VERSION_CODE_REGEX = Regex("versionCode\\s*:\\s*(\\d+)")

    /**
     * نتيجة آخر فحص بتتخزن ساعة. الطالب اللي بيفتح التطبيق عشرين مرة في اليوم
     * ماكانش بيستنزف حد GitHub (60 طلب في الساعة للشبكة الواحدة).
     */
    private const val KEY_LAST_CHECK_AT = "last_check_at_ms"
    private const val KEY_LAST_CHECK_VERSION = "last_check_version"
    private const val CHECK_CACHE_MS = 60L * 60L * 1000L

    /**
     * Returns the newer release, or null when this build is up to date or the check failed.
     * One attempt only, and a result from the last hour is reused unless [force] is set.
     */
    suspend fun checkForUpdate(context: Context, force: Boolean = false): UpdateInfo? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force) {
            val lastCheck = prefs.getLong(KEY_LAST_CHECK_AT, 0L)
            val age = now - lastCheck
            if (lastCheck > 0L && age in 0 until CHECK_CACHE_MS) {
                // آخر فحص كان قريب ومفيش تحديث، فمفيش داعي نكلم الشبكة تاني.
                if (prefs.getInt(KEY_LAST_CHECK_VERSION, 0) <= BuildConfig.VERSION_CODE) return null
            }
        }
        // محاولتين قبل ما نستسلم: الشبكة بتقطع لحظة فتح التطبيق أكتر ما الناس فاكرة.
        var reachable = false
        var found: UpdateInfo? = null
        for (attempt in 0 until 2) {
            val result = checkOnce()
            reachable = result.first
            found = result.second
            if (reachable) break
            if (attempt == 0) delay(1500L)
        }
        // بنسجّل وقت الفحص بس لو السيرفر رد فعلاً. الفحص اللي فشل مايتخزّنش،
        // وإلا هيعدّي ساعة كاملة من غير محاولة تانية.
        if (reachable) {
            prefs.edit()
                .putLong(KEY_LAST_CHECK_AT, System.currentTimeMillis())
                .putInt(KEY_LAST_CHECK_VERSION, found?.versionCode ?: 0)
                .apply()
        }
        return found
    }

    private suspend fun checkOnce(): Pair<Boolean, UpdateInfo?> = withContext(Dispatchers.IO) {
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
            if (connection.responseCode !in 200..299) return@withContext false to null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)

            val remoteVersionCode = VERSION_CODE_REGEX
                .find(json.optString("body"))
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
                ?: return@withContext true to null

            if (remoteVersionCode <= BuildConfig.VERSION_CODE) return@withContext true to null

            val assets = json.optJSONArray("assets") ?: return@withContext true to null
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                val url = asset.optString("browser_download_url")
                if (url.isBlank()) continue
                return@withContext true to UpdateInfo(
                    versionCode = remoteVersionCode,
                    downloadUrl = url,
                    sizeBytes = asset.optLong("size"),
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
     * ينزّل الـ APK جوه كاش التطبيق، وبيبعت نسبة التنزيل لـ [onProgress].
     * لو التنزيل فشل أو اتلغى، الملف الناقص بيتمسح، فمفيش ملف نصّه نازل يفضل.
     */
    suspend fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: ((Float) -> Unit)? = null,
    ): File? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        val directory = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
        val target = File(directory, APK_FILE_NAME)
        var completed = false
        try {
            if (target.exists()) target.delete()

            connection = (URL(info.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (connection.responseCode !in 200..299) return@withContext null
            val total = connection.contentLengthLong
            var copied = 0L
            var lastPercent = -1
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        if (total > 0L && onProgress != null) {
                            val percent = ((copied * 100L) / total).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                val fraction = (copied.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                withContext(Dispatchers.Main) { onProgress(fraction) }
                            }
                        }
                    }
                    output.flush()
                }
            }
            if (target.length() <= 0L) return@withContext null
            completed = true
            target
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
            if (!completed) target.delete()
        }
    }

    /** هل فيه مساحة كفاية؟ بنسيب هامش 20 ميجا فوق حجم الملف. */
    fun hasRoomFor(context: Context, info: UpdateInfo): Boolean {
        val needed = if (info.sizeBytes > 0L) info.sizeBytes else 60L * 1024L * 1024L
        val free = context.cacheDir.usableSpace
        return free <= 0L || free > needed + 20L * 1024L * 1024L
    }

    /**
     * بيتأكد إن اللي نزل ملف تثبيت حقيقي: ZIP فيه AndroidManifest.xml وclasses.dex.
     * صفحة خطأ HTML أو تنزيل مقطوع بيترفض هنا قبل ما نوصل للمثبّت.
     */
    fun isLikelyApk(file: File): Boolean {
        if (!file.isFile || file.length() < 4096L) return false
        return try {
            java.util.zip.ZipFile(file).use { zip ->
                zip.getEntry("AndroidManifest.xml") != null && zip.getEntry("classes.dex") != null
            }
        } catch (_: Exception) {
            false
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

    private const val CHANNEL_ID = "app_updates"
    private const val NOTIFICATION_ID = 4311
    private const val PREFS_NAME = "app_updates_prefs"
    private const val KEY_LAST_NOTIFIED = "last_notified_version"

    /**
     * تنبيه في شريط الإشعارات إن فيه نسخة أحدث متاحة، مرة واحدة لكل إصدار.
     * مش بيعمل حاجة لو الإشعارات مقفولة، ولا لو نبهناه على نفس النسخة قبل كده.
     */
    fun notifyUpdateAvailable(context: Context, info: UpdateInfo) {
        runCatching {
            // لو الإشعارات مقفولة من إعدادات النظام، مفيش حاجة نعملها وخلاص.
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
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
                // أيقونة مونوكروم من النظام: الأيقونة اللي كانت بتستخدم كانطباع اللونشير
                // بتطلع مربع أبيض فاضي على أندرويد 8+.
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("تحديث جديد للتطبيق")
                .setContentText("الإصدار #${info.versionCode} نزل. اضغط عشان تنزّله وتثبّته.")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()

            manager.notify(NOTIFICATION_ID, notification)
            prefs.edit().putInt(KEY_LAST_NOTIFIED, info.versionCode).apply()
        }
    }

    private const val JOB_ID = 4312
    private const val CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L

    /**
     * فحص دوري كل 6 ساعات، بيفضل شغال بعد إعادة تشغيل الموبايل من غير أي كود زيادة.
     * النظام هو اللي بيحدد الميعاد بالظبط، فممكن يتأخر ساعات لو الموبايل في وضع التوفير.
     */
    fun schedulePeriodicCheck(context: Context) {
        runCatching {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                ?: return
            val component = ComponentName(context, UpdateCheckJobService::class.java)
            if (scheduler.getPendingJob(JOB_ID) != null) return
            val job = JobInfo.Builder(JOB_ID, component)
                .setPeriodic(CHECK_INTERVAL_MS)
                .setPersisted(true)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build()
            scheduler.schedule(job)
        }
    }

    /** الخدمة اللي النظام بينادي عليها في الفحص الدوري. */
    class UpdateCheckJobService : JobService() {
        override fun onStartJob(params: JobParameters?): Boolean {
            val appContext = applicationContext
            Thread {
                runCatching {
                    // نفس مسار الفحص بتاع فتح التطبيق، وبيشاركه نفس "آخر إصدار اتقال عليه"،
                    // فمستحيل الاتنين ينبهوا على نفس النسخة مرتين.
                    val found = runBlocking { checkForUpdate(appContext, force = true) }
                    if (found != null) notifyUpdateAvailable(appContext, found)
                }
                jobFinished(params, false)
            }.start()
            return true
        }

        override fun onStopJob(params: JobParameters?): Boolean = true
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
