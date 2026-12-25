package com.example

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppRoot
import com.example.update.AppUpdater
import com.example.update.UpdateInfo
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.BaccalaureateTheme
import com.example.utils.AppPreferences
import com.example.utils.CrashReporter
import com.example.utils.ThemeModePreference
import com.example.utils.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // أول حاجة: نسجّل آخر خطأ لو التطبيق وقف، عشان يظهر في شاشة نقدر نبعت منها التفاصيل.
        CrashReporter.install(this)

        // Configure Firebase App Check with launch intent before UI or ViewModel creation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val hostActivity: Activity = this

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

            CompositionLocalProvider(LocalDensity provides effectiveDensity) {
                BaccalaureateTheme(darkTheme = effectiveDarkTheme) {
                    UpdateCheckHost(hostActivity)
                    CrashReportHost()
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
 * يعرض آخر خطأ أوقف التطبيق، مع زرار نسخ، عشان صاحب التطبيق يصوره ويبعته.
 * يظهر مرة واحدة وبيتمسح بعد الإغلاق.
 */
@Composable
private fun CrashReportHost() {
    val context = LocalContext.current
    var trace by remember { mutableStateOf(CrashReporter.lastTrace(context)) }
    val text = trace ?: return
    AlertDialog(
        onDismissRequest = {
            CrashReporter.clear(context)
            trace = null
        },
        title = { Text("تقرير خطأ") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "التطبيق وقف آخر مرة. ده تفاصيل الخطأ — صوّر الشاشة دي وابعتها.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    try {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("crash", text))
                    } catch (_: Exception) {
                        // النسخ مش أساسي.
                    }
                },
            ) { Text("انسخ") }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    CrashReporter.clear(context)
                    trace = null
                },
            ) { Text("إغلاق") }
        },
    )
}

@Composable
private fun UpdateCheckHost(activity: Activity) {
    val scope = rememberCoroutineScope()
    var available by remember { mutableStateOf<UpdateInfo?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var waitingForPermission by remember { mutableStateOf(false) }

    // إذن الإشعارات كان بيتطلب من شاشة الإعدادات بس، فاللي مابيدخلش الإعدادات
    // عمره ما كان بيوصله تنبيه تحديث على أندرويد 13+. بنطلبه مرة واحدة بس.
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val prefs = activity.getSharedPreferences("app_updates_prefs", android.content.Context.MODE_PRIVATE)
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                activity,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted && !prefs.getBoolean("notif_permission_asked", false)) {
                prefs.edit().putBoolean("notif_permission_asked", true).apply()
                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        // الفحص الدوري بيتظبط مرة واحدة من هنا، وبيفضل شغال بعد كده لوحده.
        AppUpdater.schedulePeriodicCheck(activity)
        val found = AppUpdater.checkForUpdate(activity)
        available = found
        // تنبيه في شريط الإشعارات كمان، عشان يعرف إن فيه تحديث من غير ما يفتح التطبيق.
        found?.let { AppUpdater.notifyUpdateAvailable(activity, it) }
    }

    fun downloadAndInstall(info: UpdateInfo) {
        if (busy) return
        busy = true
        status = "بيتنزّل التحديث… استنى شوية."
        scope.launch {
            val apk = AppUpdater.downloadApk(activity, info)
            busy = false
            if (apk == null) {
                status = "التنزيل ما نجحش. اتأكد من النت وجرّب تاني."
                return@launch
            }
            status = null
            try {
                AppUpdater.installApk(activity, apk)
            } catch (_: Exception) {
                status = "تعذر فتح مثبّت التطبيق."
            }
        }
    }

    // بعد ما يرجع من شاشة السماح بالتثبيت، نكمّل لوحدنا من غير ما يدوس تاني.
    LaunchedEffect(waitingForPermission) {
        if (!waitingForPermission) return@LaunchedEffect
        while (waitingForPermission) {
            if (AppUpdater.canInstall(activity)) {
                waitingForPermission = false
                available?.let { downloadAndInstall(it) }
                break
            }
            delay(700L)
        }
    }

    val update = available
    if (update == null || dismissed) return

    AlertDialog(
        onDismissRequest = { if (!busy) dismissed = true },
        title = { Text("تحديث جديد متاح") },
        text = {
            Column {
                Text(
                    "نسخة أحدث من التطبيق (إصدار #${update.versionCode}). " +
                        "هتتنزّل وتتثبّت من جوه التطبيق، وبياناتك بتفضل زي ما هي.",
                )
                val message = status
                if (message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(message, style = MaterialTheme.typography.bodySmall)
                }
                if (busy) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    if (AppUpdater.canInstall(activity)) {
                        downloadAndInstall(update)
                    } else {
                        status = "اسمح للتطبيق بتثبيت التطبيقات، وهنكمّل لوحدنا أول ما ترجع."
                        waitingForPermission = true
                        AppUpdater.openInstallPermissionSettings(activity)
                    }
                },
            ) {
                Text(if (busy) "بيتنزّل…" else "تحديث الآن")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { if (!busy) dismissed = true },
            ) { Text("لاحقاً") }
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
