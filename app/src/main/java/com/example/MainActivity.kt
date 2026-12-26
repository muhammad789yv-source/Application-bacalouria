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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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
 * بيسأل GitHub عن آخر إصدار أول ما التطبيق يفتح، ولو فيه أحدث بيعرض مربع
 * فيه زرار تنزيل. التنزيل بيتم جوه التطبيق، وبعد ما يخلص بيتبعت للمثبّت
 * بتاع أندرويد اللي بيعرض تأكيد التثبيت بنفسه. إحنا مش بنحاول نتخطى التأكيد ده.
 *
 * بيسأل في كل فتحة جديدة من غير أي كتم، لأن ده المكان الوحيد اللي بيقوله فيه
 * إصدار أحدث.
 */
@Composable
private fun UpdateCheckHost(activity: Activity) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        update = AppUpdater.checkForUpdate(context, force = true)
    }

    val info = update ?: return

    fun openInBrowser() {
        SafeUrl.openExternalUrl(activity, info.downloadUrl, requireHttps = true)
    }

    fun startDownload() {
        if (busy) return
        note = null
        if (!AppUpdater.hasRoomFor(context, info)) {
            note = "المساحة على الجهاز مش كافية لتنزيل التحديث. فضّي شوية مساحة وجرّب تاني."
            return
        }
        busy = true
        progress = 0f
        downloadJob = scope.launch {
            try {
                val apk = AppUpdater.downloadApk(context, info) { fraction -> progress = fraction }
                if (apk == null) {
                    note = "التنزيل ما كمّلش. اتأكد من الإنترنت وجرّب تاني."
                    return@launch
                }
                if (!AppUpdater.isLikelyApk(apk)) {
                    apk.delete()
                    note = "الملف اللي نزل مش ملف تثبيت صالح. جرّب تنزّله من المتصفح."
                    return@launch
                }
                if (!AppUpdater.canInstall(activity)) {
                    note = "محتاج تسمح للتطبيق إنه يثبّت من نفسه: من الإعدادات فعّل «تثبيت تطبيقات غير معروفة» للتطبيق ده، وبعدين جرّب تاني."
                    return@launch
                }
                AppUpdater.installApk(activity, apk)
                update = null
            } finally {
                busy = false
                progress = null
            }
        }
    }

    val noteText = note
    AlertDialog(
        onDismissRequest = { if (!busy) update = null },
        title = { Text(if (busy) "جاري تنزيل التحديث" else "تحديث جديد متاح") },
        text = {
            Column {
                when {
                    busy -> {
                        Text(
                            text = "الإصدار #${info.versionCode} — ${(((progress ?: 0f) * 100f).toInt())}%",
                        )
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { progress ?: 0f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    noteText != null -> Text(noteText)

                    else -> Text(
                        "توجد نسخة أحدث من التطبيق (إصدار #${info.versionCode}). " +
                            "التنزيل بيتم جوه التطبيق، وبعدها أندرويد نفسه هو اللي هيسألك تأكيد التثبيت.",
                    )
                }
            }
        },
        confirmButton = {
            when {
                busy -> TextButton(onClick = { downloadJob?.cancel() }) { Text("إلغاء") }

                noteText != null -> Row {
                    TextButton(onClick = { startDownload() }) { Text("حاول تاني") }
                    TextButton(
                        onClick = {
                            openInBrowser()
                            update = null
                        },
                    ) { Text("افتح رابط التنزيل") }
                }

                else -> TextButton(onClick = { startDownload() }) { Text("تنزيل التحديث") }
            }
        },
        dismissButton = {
            if (!busy) {
                TextButton(onClick = { update = null }) { Text("لاحقاً") }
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
