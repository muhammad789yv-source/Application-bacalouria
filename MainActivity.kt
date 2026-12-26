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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppRoot
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.BaccalaureateTheme
import com.example.utils.AppPreferences
import com.example.update.AppUpdater
import com.example.update.UpdateInfo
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

/**
 * بيسأل GitHub عن آخر إصدار أول ما التطبيق يفتح، ولو فيه أحدث بيعرض مربع فيه
 * زرار تنزيل. بيسأل في كل فتحة جديدة من غير أي كتم: طالما فيه إصدار أحدث
 * على الجهاز مش هيعرف عنه غير من هنا.
 */
@Composable
private fun UpdateCheckHost(activity: Activity) {
    val context = LocalContext.current
    var available by remember { mutableStateOf<UpdateInfo?>(null) }

    LaunchedEffect(Unit) {
        available = AppUpdater.checkForUpdate(context, force = true)
    }

    val update = available ?: return

    AlertDialog(
        onDismissRequest = { available = null },
        title = { Text("تحديث جديد متاح") },
        text = {
            Text("توجد نسخة أحدث من التطبيق (إصدار #${update.versionCode}). يمكنك تنزيلها الآن دون فقدان بياناتك.")
        },
        confirmButton = {
            TextButton(
                onClick = {
                    available = null
                    SafeUrl.openExternalUrl(activity, update.downloadUrl, requireHttps = true)
                },
            ) {
                Text("تنزيل التحديث")
            }
        },
        dismissButton = {
            TextButton(onClick = { available = null }) {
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
