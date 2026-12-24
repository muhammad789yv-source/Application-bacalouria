package com.example

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.ui.AppRoot
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.BaccalaureateTheme
import com.example.utils.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModel creation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val hostActivity: Activity = this

        setContent {
            val systemDark = isSystemInDarkTheme()
            var isDarkMode by remember { mutableStateOf(systemDark) }

            BaccalaureateTheme(darkTheme = isDarkMode) {
                UpdateCheckHost(hostActivity)
                AppContent(
                    isDarkMode = isDarkMode,
                    onDarkModeChanged = { isDarkMode = it },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Finishes an install the student already asked for, without asking again.
        AppUpdater.resumePendingInstall(this)
    }
}

/** A newer release published on GitHub. */
private data class UpdateInfo(val versionCode: Int, val downloadUrl: String)

/**
 * Looks for a newer build on the app's own GitHub releases and installs it through
 * DownloadManager and the system package installer. Every call fails quietly.
 */
private object AppUpdater {

    private const val RELEASE_API =
        "https://api.github.com/repos/muhammad789yv-source/Application-bacalouria/releases/latest"
    private const val USER_AGENT = "BaccalaureateTracker"
    private const val APK_FILE_NAME = "baccalaureate-update.apk"
    private const val PREFS = "updater"
    private const val KEY_PENDING_ID = "pending_download_id"
    private const val KEY_PENDING_CODE = "pending_version_code"

    private val VERSION_CODE_REGEX = Regex("versionCode\\s*:\\s*(\\d+)")

    /** Returns the newer release, or null when this build is current or the check failed. */
    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        var found: UpdateInfo? = null
        try {
            connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (connection.responseCode in 200..299) {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val remoteCode = VERSION_CODE_REGEX
                    .find(json.optString("body"))
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toIntOrNull()
                if (remoteCode != null && remoteCode > BuildConfig.VERSION_CODE) {
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        var index = 0
                        while (index < assets.length() && found == null) {
                            val asset = assets.optJSONObject(index)
                            if (asset != null) {
                                val name = asset.optString("name")
                                val url = asset.optString("browser_download_url")
                                if (name.endsWith(".apk", true) && url.isNotBlank()) {
                                    found = UpdateInfo(remoteCode, url)
                                }
                            }
                            index++
                        }
                    }
                }
            }
        } catch (_: Exception) {
            found = null
        } finally {
            connection?.disconnect()
        }
        found
    }

    /** Starts the download and returns its id, or null if it could not be started. */
    fun startDownload(context: Context, url: String): Long? = try {
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setTitle("تحديث متراكم البكالوريا")
            setDescription("جاري تنزيل النسخة الجديدة…")
            setMimeType("application/vnd.android.package-archive")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, APK_FILE_NAME)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
        }
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        manager.enqueue(request)
    } catch (_: Exception) {
        null
    }

    /** Waits for the download to finish. False on failure or after about four minutes. */
    suspend fun awaitDownload(context: Context, downloadId: Long): Boolean =
        withContext(Dispatchers.IO) {
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            var finished = false
            var attempts = 0
            while (attempts < 240) {
                attempts++
                delay(1000)
                val cursor = try {
                    manager.query(DownloadManager.Query().setFilterById(downloadId))
                } catch (_: Exception) {
                    null
                }
                if (cursor == null) break
                var status = -1
                if (cursor.moveToFirst()) {
                    val statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                    if (statusIndex >= 0) status = cursor.getInt(statusIndex)
                }
                cursor.close()
                if (status == DownloadManager.STATUS_SUCCESSFUL) {
                    finished = true
                    break
                }
                if (status == DownloadManager.STATUS_FAILED || status == -1) break
            }
            finished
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
            // The user can still allow it from system settings.
        }
    }

    /** Remembers an update the student already agreed to, so it can finish after a permission trip. */
    fun rememberPending(context: Context, downloadId: Long, versionCode: Int) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(KEY_PENDING_ID, downloadId)
                .putInt(KEY_PENDING_CODE, versionCode)
                .apply()
        } catch (_: Exception) {
            // Ignored on purpose.
        }
    }

    fun clearPending(context: Context) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove(KEY_PENDING_ID)
                .remove(KEY_PENDING_CODE)
                .apply()
        } catch (_: Exception) {
            // Ignored on purpose.
        }
    }

    /**
     * Called on every resume. If the student tapped تحديث and the download is waiting,
     * open the installer as soon as the permission allows it, without another tap.
     */
    fun resumePendingInstall(activity: Activity) {
        try {
            val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val downloadId = prefs.getLong(KEY_PENDING_ID, -1L)
            val pendingCode = prefs.getInt(KEY_PENDING_CODE, 0)
            if (downloadId <= 0L || pendingCode <= 0) return
            if (pendingCode <= BuildConfig.VERSION_CODE) {
                clearPending(activity)
                return
            }
            if (!canInstall(activity)) return
            clearPending(activity)
            install(activity, downloadId)
        } catch (_: Exception) {
            // Ignored on purpose.
        }
    }

    /** Hands the downloaded APK to the system installer. */
    fun install(context: Context, downloadId: Long) {
        try {
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val uri = manager.getUriForDownloadedFile(downloadId) ?: return
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // Nothing to do; the user can open the downloaded file from the notification.
        }
    }
}

@Composable
private fun UpdateCheckHost(activity: Activity) {
    var available by remember { mutableStateOf<UpdateInfo?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        available = AppUpdater.check()
    }

    val update = available
    if (update == null || dismissed) return

    AlertDialog(
        onDismissRequest = { if (!busy) dismissed = true },
        title = { Text("تحديث جديد متاح") },
        text = {
            Text(
                message.ifBlank {
                    "فيه نسخة أحدث من التطبيق. التحديث بينزل فوق النسخة الحالية وبيمسحش بياناتك."
                },
            )
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        message = "جاري تنزيل التحديث…"
                        val downloadId = AppUpdater.startDownload(activity, update.downloadUrl)
                        if (downloadId == null) {
                            busy = false
                            message = "تعذر بدء التنزيل. جرّب تاني."
                            return@launch
                        }
                        val ok = AppUpdater.awaitDownload(activity, downloadId)
                        busy = false
                        if (!ok) {
                            message = "تعذر تنزيل التحديث. اتأكد من الاتصال وجرّب تاني."
                            return@launch
                        }
                        if (!AppUpdater.canInstall(activity)) {
                            AppUpdater.rememberPending(activity, downloadId, update.versionCode)
                            message = "افتح الإعدادات واسمح للتطبيق بتثبيت التطبيقات، وهنكمّل لوحدنا أول ما ترجع."
                            AppUpdater.openInstallPermissionSettings(activity)
                            return@launch
                        }
                        AppUpdater.clearPending(activity)
                        dismissed = true
                        AppUpdater.install(activity, downloadId)
                    }
                },
            ) {
                Text("تحديث")
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = { dismissed = true }) {
                Text("لاحقاً")
            }
        },
    )
}

@Composable
private fun AppContent(
    isDarkMode: Boolean,
    onDarkModeChanged: (Boolean) -> Unit,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            },
        )
    } else {
        key(user.uid) {
            AppRoot(
                currentUserId = user.uid,
                defaultDisplayName = user.displayName ?: "طالب بكالوريا",
                isDarkMode = isDarkMode,
                onDarkModeChanged = onDarkModeChanged,
                onSignedOut = { currentUser = null },
            )
        }
    }
}
