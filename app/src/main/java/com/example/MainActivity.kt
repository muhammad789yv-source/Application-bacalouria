package com.example

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppRoot
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.BaccalaureateTheme
import com.example.utils.AppPreferences
import com.example.utils.SafeUrl
import com.example.utils.ThemeModePreference
import com.example.utils.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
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
            val appPreferences = remember { AppPreferences.get(this) }
            val appSettings by appPreferences.state.collectAsStateWithLifecycle()
            LaunchedEffect(appSettings.screenPrivacyEnabled) {
                if (appSettings.screenPrivacyEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            val effectiveDarkTheme = when (appSettings.themeMode) {
                ThemeModePreference.SYSTEM -> systemDark
                ThemeModePreference.LIGHT -> false
                ThemeModePreference.DARK -> true
            }
            val baseDensity = LocalDensity.current
            val effectiveDensity = remember(baseDensity, appSettings.largeTextComfort) {
                Density(
                    density = baseDensity.density,
                    fontScale = baseDensity.fontScale * if (appSettings.largeTextComfort) 1.12f else 1f,
                )
            }

            CompositionLocalProvider(LocalDensity provides effectiveDensity) {
                BaccalaureateTheme(darkTheme = effectiveDarkTheme) {
                    UpdateCheckHost(hostActivity)
                    AppContent(
                        isDarkMode = effectiveDarkTheme,
                        onDarkModeChanged = { dark ->
                            appPreferences.setThemeMode(
                                if (dark) ThemeModePreference.DARK else ThemeModePreference.LIGHT,
                            )
                        },
                    )
                }
            }
        }
    }
}

private data class UpdateInfo(val versionCode: Int, val downloadUrl: String)

private object AppUpdater {

    private const val RELEASE_API =
        "https://api.github.com/repos/muhammad789yv-source/Application-bacalouria/releases/latest"
    private const val USER_AGENT = "BaccalaureateTracker"
    private val VERSION_CODE_REGEX = Regex("versionCode\\s*:\\s*(\\d+)")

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
                                if (name.endsWith(".apk", true) && url.startsWith("https://")) {
                                    found = UpdateInfo(remoteCode, url)
                                }
                            }
                            index++
                        }
                    }
                    if (found == null) {
                        val htmlUrl = json.optString("html_url")
                        if (htmlUrl.startsWith("https://")) {
                            found = UpdateInfo(remoteCode, htmlUrl)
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

    fun openDownload(activity: Activity, url: String) {
        SafeUrl.openExternalUrl(activity, url, requireHttps = true)
    }
}

@Composable
private fun UpdateCheckHost(activity: Activity) {
    var available by remember { mutableStateOf<UpdateInfo?>(null) }
    var dismissed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        available = AppUpdater.check()
    }

    val update = available
    if (update == null || dismissed) return

    AlertDialog(
        onDismissRequest = { dismissed = true },
        title = { Text("تحديث جديد متاح") },
        text = {
            Text("توجد نسخة أحدث من التطبيق (إصدار #${update.versionCode}). يمكنك تنزيلها الآن دون فقدان بياناتك.")
        },
        confirmButton = {
            TextButton(
                onClick = {
                    dismissed = true
                    AppUpdater.openDownload(activity, update.downloadUrl)
                },
            ) {
                Text("تنزيل التحديث")
            }
        },
        dismissButton = {
            TextButton(onClick = { dismissed = true }) {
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
