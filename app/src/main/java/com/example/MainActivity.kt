package com.example

import android.content.Intent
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppRoot
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.TwoStepLockScreen
import com.example.ui.screens.ForceUpdateScreen
import com.example.ui.theme.BaccalaureateTheme
import com.example.update.AppUpdater
import com.example.update.UpdateInfo
import com.example.utils.AppPreferences
import com.example.utils.AppSecurityManager
import com.example.utils.StudyNotificationManager
import com.example.utils.ThemeModePreference
import com.example.utils.configureAppCheck
import android.widget.Toast
import com.example.data.SocialConstants
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private val pendingJoinCodeState = mutableStateOf<String?>(null)

    private fun extractJoinCodeFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        val data = intent.data
        if (data != null) {
            val scheme = data.scheme.orEmpty().lowercase()
            val host = data.host.orEmpty().lowercase()
            val isCustom = scheme == SocialConstants.INVITE_SCHEME.lowercase() && host == SocialConstants.INVITE_HOST.lowercase()
            val isWeb = (scheme == "https" || scheme == "http") &&
                (host == "baccalaureate.app" || host == "www.baccalaureate.app") &&
                data.path.orEmpty().contains("/join", ignoreCase = true)
            if (isCustom || isWeb) {
                val code = SocialConstants.extractInviteCode(data.toString())
                if (code.length >= 5) return code
            }
        }
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            if (shared.contains("join/", ignoreCase = true) || shared.contains("كود الدعوة", ignoreCase = true)) {
                val code = SocialConstants.extractInviteCode(shared)
                if (code.length >= 5) return code
            }
        }
        return null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractJoinCodeFromIntent(intent)?.let { pendingJoinCodeState.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractJoinCodeFromIntent(intent)?.let { pendingJoinCodeState.value = it }

        // Configure Firebase App Check with launch intent before UI or ViewModel creation.
        configureAppCheck(this, intent)

        // Ensure always-on background notifications (dhikr, salawat, motivation & study reminders) are scheduled right away.
        StudyNotificationManager.ensureInitialized(this)
        StudyNotificationManager.schedulePeriodicReminders(this)

        enableEdgeToEdge()

        // حماية الشاشة إجبارية: بنمنع لقطات الشاشة وتسجيلها على كل نوافذ التطبيق طول
        // ما هو شغال، ومفيش مفتاح للمستخدم يطفّيها. ده بيمنع أدوات التصوير والمسجّل
        // النظامي، لكنه مايمنعش كاميرا مصوّبة على الشاشة من بره — مفيش تطبيق يقدر.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)

        setContent {
            val systemDark = isSystemInDarkTheme()
            val appPreferences = remember { AppPreferences.get(this) }
            val appSettings by appPreferences.state.collectAsStateWithLifecycle()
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
            val pendingJoinCode by pendingJoinCodeState
            CompositionLocalProvider(LocalDensity provides effectiveDensity) {
                BaccalaureateTheme(darkTheme = effectiveDarkTheme) {
                    MandatoryUpdateGate(
                        isDarkMode = effectiveDarkTheme,
                        initialTabName = initialTabName,
                        initialJoinCode = pendingJoinCode,
                        onConsumeJoinCode = { pendingJoinCodeState.value = null },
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
    initialJoinCode: String?,
    onConsumeJoinCode: () -> Unit,
    onDarkModeChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var lockedUpdate by remember {
        mutableStateOf<UpdateInfo?>(AppUpdater.loadRequiredUpdate(context))
    }
    var remoteMandatoryConfig by remember {
        mutableStateOf(AppUpdater.loadRemoteMandatoryConfig(context))
    }

    LaunchedEffect(Unit) {
        AppUpdater.schedulePeriodicCheck(context)
        val (reachable, found) = AppUpdater.checkForUpdateDetailed(context, force = true)
        if (found != null) {
            lockedUpdate = found
        } else if (reachable && AppUpdater.loadRemoteMandatoryConfig(context) == null) {
            // Only unlock when GitHub confirms up-to-date AND no remote Firestore mandatory gate is active.
            lockedUpdate = null
        }
        remoteMandatoryConfig = AppUpdater.loadRemoteMandatoryConfig(context)
    }

    val required = lockedUpdate
    val remoteConfig = remoteMandatoryConfig
    if (required != null || remoteConfig != null) {
        ForceUpdateScreen(
            updateInfo = required,
            liveConfig = remoteConfig,
            onUpdateResolved = { resolved ->
                AppUpdater.saveRequiredUpdate(context, resolved)
                lockedUpdate = resolved
            },
            onUpdateCleared = {
                AppUpdater.clearRequiredUpdate(context)
                lockedUpdate = null
                remoteMandatoryConfig = AppUpdater.loadRemoteMandatoryConfig(context)
            },
        )
    } else {
        AppContent(
            isDarkMode = isDarkMode,
            initialTabName = initialTabName,
            initialJoinCode = initialJoinCode,
            onConsumeJoinCode = onConsumeJoinCode,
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
    initialJoinCode: String?,
    onConsumeJoinCode: () -> Unit,
    onDarkModeChanged: (Boolean) -> Unit,
    onMandatoryUpdateFound: (UpdateInfo) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val security = remember(context) { AppSecurityManager.get(context) }
    val isLocked by security.isLocked.collectAsStateWithLifecycle()
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val next = auth.currentUser
            if (currentUser == null && next != null) {
                security.syncLockOnAuthSessionStart()
            }
            currentUser = next
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Listen to own profile doc so owner remote PIN reset/replacement works even on the lock screen
    val activeUid = currentUser?.uid
    val firestoreDatabaseId = stringResource(com.example.R.string.firestore_database_id)
    DisposableEffect(activeUid, firestoreDatabaseId) {
        if (activeUid.isNullOrBlank()) {
            return@DisposableEffect onDispose {}
        }
        // نفس قاعدة Firestore المسماة اللي باقي التطبيق بيستخدمها، مش (default).
        val profileDb = com.google.firebase.firestore.FirebaseFirestore
            .getInstance(firestoreDatabaseId)
        val reg = profileDb.collection("users").document(activeUid)
            .addSnapshotListener { snap, _ ->
                if (snap == null || !snap.exists()) return@addSnapshotListener
                val resetAt = snap.getLong("securityResetAtMs") ?: 0L
                val salt = snap.getString("ownerPinSalt")
                val hash = snap.getString("ownerPinHash")
                val len = snap.getLong("ownerPinLength") ?: 0L
                val updatedAt = snap.getLong("ownerPinUpdatedAtMs") ?: 0L
                val msg = security.applyOwnerSecuritySync(
                    securityResetAtMs = resetAt,
                    ownerPinSalt = salt,
                    ownerPinHash = hash,
                    ownerPinLength = len,
                    ownerPinUpdatedAtMs = updatedAt,
                )
                if (!msg.isNullOrBlank()) {
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            }
        onDispose { reg.remove() }
    }

    // Real lifecycle lock & notification evaluation on background / foreground transitions
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> security.noteEnteredBackground()
                Lifecycle.Event.ON_RESUME -> {
                    security.checkRelockOnResume()
                    StudyNotificationManager.schedulePeriodicReminders(context)
                    StudyNotificationManager.evaluateAndDispatchDueReminders(context)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val user = currentUser
    when {
        user == null -> {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    security.syncLockOnAuthSessionStart()
                },
            )
        }
        isLocked -> {
            TwoStepLockScreen(
                userEmail = user.email,
                onUnlocked = { /* AppSecurityManager already cleared isLocked state */ },
                onSignOut = {
                    Firebase.auth.signOut()
                    currentUser = null
                },
            )
        }
        else -> {
            key(user.uid) {
                AppRoot(
                    currentUserId = user.uid,
                    defaultDisplayName = user.displayName ?: "طالب بكالوريا",
                    isDarkMode = isDarkMode,
                    onDarkModeChanged = onDarkModeChanged,
                    onMandatoryUpdateFound = onMandatoryUpdateFound,
                    initialTabName = initialTabName,
                    initialJoinCode = initialJoinCode,
                    onConsumeJoinCode = onConsumeJoinCode,
                    onSignedOut = { currentUser = null },
                )
            }
        }
    }
}
