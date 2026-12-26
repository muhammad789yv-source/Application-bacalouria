package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppRoot
import com.example.ui.auth.AuthScreen
import com.example.ui.screens.ForceUpdateScreen
import com.example.ui.theme.BaccalaureateTheme
import com.example.update.AppUpdater
import com.example.update.UpdateInfo
import com.example.utils.AppPreferences
import com.example.utils.StudyNotificationManager
import com.example.utils.ThemeModePreference
import com.example.utils.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModel creation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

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

            val initialTabName = remember {
                intent?.getStringExtra(StudyNotificationManager.EXTRA_OPEN_TAB)
            }
            CompositionLocalProvider(LocalDensity provides effectiveDensity) {
                BaccalaureateTheme(darkTheme = effectiveDarkTheme) {
                    MandatoryUpdateGate(
                        isDarkMode = effectiveDarkTheme,
                        initialTabName = initialTabName,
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
 * Full-screen mandatory update gate that wraps the entire application.
 *
 * - Immediately restores any previously discovered mandatory update so turning off Wi-Fi
 *   or restarting the app cannot bypass it.
 * - Checks GitHub Releases on every launch; if a newer APK exists, the app content is NOT
 *   composed at all — only the locked in-app downloader/installer page is shown.
 * - Also accepts updates discovered manually from inside Profile/Settings or Control Panel.
 */
@Composable
private fun MandatoryUpdateGate(
    isDarkMode: Boolean,
    initialTabName: String?,
    onDarkModeChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var lockedUpdate by remember {
        mutableStateOf<UpdateInfo?>(AppUpdater.loadRequiredUpdate(context))
    }

    LaunchedEffect(Unit) {
        AppUpdater.schedulePeriodicCheck(context)
        val (reachable, found) = AppUpdater.checkForUpdateDetailed(context, force = true)
        if (found != null) {
            lockedUpdate = found
        } else if (reachable) {
            // Only unlock when GitHub explicitly confirms this build is up to date.
            lockedUpdate = null
        }
    }

    val required = lockedUpdate
    if (required != null) {
        ForceUpdateScreen(
            updateInfo = required,
            onUpdateResolved = { resolved ->
                AppUpdater.saveRequiredUpdate(context, resolved)
                lockedUpdate = resolved
            },
            onUpdateCleared = {
                AppUpdater.clearRequiredUpdate(context)
                lockedUpdate = null
            },
        )
    } else {
        AppContent(
            isDarkMode = isDarkMode,
            initialTabName = initialTabName,
            onDarkModeChanged = onDarkModeChanged,
            onMandatoryUpdateFound = { info ->
                AppUpdater.saveRequiredUpdate(context, info)
                lockedUpdate = info
            },
        )
    }
}

@Composable
private fun AppContent(
    isDarkMode: Boolean,
    initialTabName: String?,
    onDarkModeChanged: (Boolean) -> Unit,
    onMandatoryUpdateFound: (UpdateInfo) -> Unit,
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
                onMandatoryUpdateFound = onMandatoryUpdateFound,
                initialTabName = initialTabName,
                onSignedOut = { currentUser = null },
            )
        }
    }
}
