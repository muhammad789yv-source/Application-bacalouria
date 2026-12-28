package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.LiveAppConfig
import com.example.update.AppUpdater
import com.example.update.DownloadProgress
import com.example.update.UpdateInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

private enum class UpdatePhase {
    IDLE,
    FETCHING_INFO,
    DOWNLOADING,
    VERIFYING,
    PERMISSION_NEEDED,
    READY_TO_INSTALL,
    ERROR,
}

private fun Context.findHostActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/**
 * Fully locked, full-screen in-app mandatory update gate.
 *
 * - Cannot be dismissed via Back button, tapping outside, or skipping.
 * - Downloads the APK directly inside the app over HTTPS with live progress & speed.
 * - Verifies ZIP integrity + package identity before invoking Android's system installer.
 * - Never opens external browser links.
 * - Keeps the screen locked even if the user cancels the system installer prompt, so nobody
 *   can continue using an outdated version.
 */
@Composable
fun ForceUpdateScreen(
    updateInfo: UpdateInfo? = null,
    liveConfig: LiveAppConfig? = null,
    statusMessage: String? = null,
    onUpdateResolved: (UpdateInfo) -> Unit = {},
    onUpdateCleared: () -> Unit = {},
    onRetryCheck: () -> Unit = {},
) {
    // Hard lock: swallow Back presses unconditionally.
    BackHandler(enabled = true) {}

    val context = LocalContext.current
    val activity = remember(context) { context.findHostActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var activeInfo by remember(updateInfo) { mutableStateOf(updateInfo) }
    var phase by remember { mutableStateOf(UpdatePhase.IDLE) }
    var progress by remember { mutableStateOf(DownloadProgress(0f, 0L, -1L, 0L)) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var installerHint by remember { mutableStateOf<String?>(null) }
    var readyApk by remember { mutableStateOf<File?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var pendingAutoInstallAfterPermission by remember { mutableStateOf(false) }

    // Resolve cached APK or fallback metadata on entry.
    LaunchedEffect(updateInfo, liveConfig?.updateUrl, liveConfig?.minRequiredVersionCode) {
        if (phase == UpdatePhase.DOWNLOADING || phase == UpdatePhase.VERIFYING) return@LaunchedEffect

        val current = updateInfo ?: activeInfo
        if (current != null) {
            activeInfo = current
            val cached = withContext(Dispatchers.IO) {
                AppUpdater.getVerifiedCachedApk(context, current)
            }
            if (cached != null) {
                readyApk = cached
                phase = if (activity == null || AppUpdater.canInstall(activity)) {
                    UpdatePhase.READY_TO_INSTALL
                } else {
                    UpdatePhase.PERMISSION_NEEDED
                }
            }
            return@LaunchedEffect
        }

        // Firestore force-update without pre-fetched GitHub release metadata:
        // prefer GitHub release APK metadata, fallback to a direct HTTPS APK URL if configured.
        if (liveConfig != null) {
            val directUrl = liveConfig.updateUrl.trim()
            val canUseDirectApk = AppUpdater.isValidHttpsUrl(directUrl) &&
                directUrl.substringBefore("?").endsWith(".apk", ignoreCase = true)
            if (canUseDirectApk) {
                val info = UpdateInfo(
                    versionCode = liveConfig.minRequiredVersionCode.toInt().coerceAtLeast(BuildConfig.VERSION_CODE + 1),
                    downloadUrl = directUrl,
                    sizeBytes = 0L,
                    versionName = liveConfig.latestVersionName,
                    releaseNotes = liveConfig.changelogNote.ifBlank { liveConfig.updateMessage },
                )
                activeInfo = info
                onUpdateResolved(info)
                val cached = withContext(Dispatchers.IO) {
                    AppUpdater.getVerifiedCachedApk(context, info)
                }
                if (cached != null) {
                    readyApk = cached
                    phase = if (activity == null || AppUpdater.canInstall(activity)) {
                        UpdatePhase.READY_TO_INSTALL
                    } else {
                        UpdatePhase.PERMISSION_NEEDED
                    }
                }
            } else {
                phase = UpdatePhase.FETCHING_INFO
                val (_, fetched) = AppUpdater.checkForUpdateDetailed(context, force = true)
                if (fetched != null) {
                    activeInfo = fetched
                    onUpdateResolved(fetched)
                    val cached = withContext(Dispatchers.IO) {
                        AppUpdater.getVerifiedCachedApk(context, fetched)
                    }
                    if (cached != null) {
                        readyApk = cached
                        phase = if (activity == null || AppUpdater.canInstall(activity)) {
                            UpdatePhase.READY_TO_INSTALL
                        } else {
                            UpdatePhase.PERMISSION_NEEDED
                        }
                    } else {
                        phase = UpdatePhase.IDLE
                    }
                } else {
                    phase = UpdatePhase.IDLE
                }
            }
        }
    }

    // Keep screen awake while actively downloading/verifying the APK inside the app.
    DisposableEffect(phase, activity) {
        val window = activity?.window
        val keepAwake = phase == UpdatePhase.DOWNLOADING || phase == UpdatePhase.VERIFYING
        if (keepAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (keepAwake) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    fun triggerInstaller(file: File) {
        val host = activity
        if (host == null) {
            errorMessage = "تعذر فتح مثبّت أندرويد حالياً. يرجى المحاولة مرة أخرى."
            phase = UpdatePhase.ERROR
            return
        }
        if (!AppUpdater.canInstall(host)) {
            phase = UpdatePhase.PERMISSION_NEEDED
            return
        }
        val launched = AppUpdater.launchInstaller(host, file)
        if (launched.isSuccess) {
            // Stay locked on READY_TO_INSTALL so canceling Android's installer cannot bypass the lock.
            installerHint = "تم فتح شاشة تثبيت أندرويد. اضغط «تثبيت» لإكمال التحديث، أو اضغط الزر أدناه لإعادة فتحها."
            phase = UpdatePhase.READY_TO_INSTALL
        } else {
            errorMessage = "تعذر تشغيل مثبّت التحديث على الجهاز. تأكد من المساحة وحاول مجدداً."
            phase = UpdatePhase.ERROR
        }
    }

    // Auto-detect when the user returns from "Install unknown apps" Settings screen.
    DisposableEffect(lifecycleOwner, readyApk, phase, pendingAutoInstallAfterPermission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val apk = readyApk
                val host = activity
                if (apk != null && host != null && phase == UpdatePhase.PERMISSION_NEEDED && AppUpdater.canInstall(host)) {
                    phase = UpdatePhase.READY_TO_INSTALL
                    if (pendingAutoInstallAfterPermission) {
                        pendingAutoInstallAfterPermission = false
                        triggerInstaller(apk)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun startInAppDownload() {
        if (phase == UpdatePhase.DOWNLOADING || phase == UpdatePhase.VERIFYING || phase == UpdatePhase.FETCHING_INFO) return
        errorMessage = null
        installerHint = null

        downloadJob = scope.launch {
            try {
                // Ensure we have a valid HTTPS APK download URL.
                var targetInfo = activeInfo
                if (targetInfo == null || !AppUpdater.isValidHttpsUrl(targetInfo.downloadUrl)) {
                    phase = UpdatePhase.FETCHING_INFO
                    val (reachable, fetched) = AppUpdater.checkForUpdateDetailed(context, force = true)
                    if (fetched != null) {
                        targetInfo = fetched
                        activeInfo = fetched
                        onUpdateResolved(fetched)
                    } else {
                        val fallbackUrl = liveConfig?.updateUrl?.trim().orEmpty()
                        val directApk = AppUpdater.isValidHttpsUrl(fallbackUrl) &&
                            fallbackUrl.substringBefore("?").endsWith(".apk", ignoreCase = true)
                        if (directApk && liveConfig != null) {
                            targetInfo = UpdateInfo(
                                versionCode = liveConfig.minRequiredVersionCode.toInt().coerceAtLeast(BuildConfig.VERSION_CODE + 1),
                                downloadUrl = fallbackUrl,
                                sizeBytes = 0L,
                                versionName = liveConfig.latestVersionName,
                                releaseNotes = liveConfig.changelogNote.ifBlank { liveConfig.updateMessage },
                            )
                            activeInfo = targetInfo
                            onUpdateResolved(targetInfo)
                        } else {
                            errorMessage = if (!reachable) {
                                "النت مش شغال دلوقتي. اتأكد و جرّب تاني."
                            } else {
                                "التحديث لسه بيتجهّز. جرّب تاني بعد شوية."
                            }
                            phase = UpdatePhase.ERROR
                            return@launch
                        }
                    }
                }

                // Check cached verified APK first to avoid wasting student data.
                val cached = withContext(Dispatchers.IO) {
                    AppUpdater.getVerifiedCachedApk(context, targetInfo)
                }
                if (cached != null) {
                    readyApk = cached
                    if (activity != null && !AppUpdater.canInstall(activity)) {
                        phase = UpdatePhase.PERMISSION_NEEDED
                    } else {
                        phase = UpdatePhase.READY_TO_INSTALL
                        triggerInstaller(cached)
                    }
                    return@launch
                }

                if (!AppUpdater.hasRoomFor(context, targetInfo)) {
                    errorMessage = "المساحة التخزينية غير كافية لتنزيل التحديث. فرّغ بعض المساحة وحاول مجدداً."
                    phase = UpdatePhase.ERROR
                    return@launch
                }

                phase = UpdatePhase.DOWNLOADING
                progress = DownloadProgress(0f, 0L, targetInfo.sizeBytes, 0L)

                val downloaded = AppUpdater.downloadApkWithProgress(context, targetInfo) { p ->
                    progress = p
                }
                if (downloaded == null) {
                    errorMessage = "التنزيل وقف في النص. اتأكد إن النت شغال و جرّب تاني."
                    phase = UpdatePhase.ERROR
                    return@launch
                }

                phase = UpdatePhase.VERIFYING
                // مهلة واضحة: لو التحقق علّق، الشاشة ما تفضلش واقفة على نفس الخطوة.
                val verified = withTimeoutOrNull(30_000) {
                    withContext(Dispatchers.IO) {
                        AppUpdater.isVerifiedApk(context, downloaded)
                    }
                } ?: run {
                    errorMessage = "التأكيد خد وقت طويل. جرّب تاني."
                    phase = UpdatePhase.ERROR
                    return@launch
                }
                if (!verified) {
                    withContext(Dispatchers.IO) { AppUpdater.clearCachedApk(context) }
                    errorMessage = "التحديث نزل ناقص واتشال. جرّب تاني."
                    phase = UpdatePhase.ERROR
                    return@launch
                }

                readyApk = downloaded
                if (activity != null && !AppUpdater.canInstall(activity)) {
                    phase = UpdatePhase.PERMISSION_NEEDED
                } else {
                    phase = UpdatePhase.READY_TO_INSTALL
                    triggerInstaller(downloaded)
                }
            } catch (_: CancellationException) {
                errorMessage = "تم إيقاف التنزيل. يلزم إكمال التحديث لفتح التطبيق."
                phase = UpdatePhase.IDLE
            }
        }
    }

    // When the student enabled Auto-Update, automatically start downloading or launch installer once per entry.
    var autoTriggeredOnce by remember(activeInfo?.versionCode) { mutableStateOf(false) }
    LaunchedEffect(phase, activeInfo?.versionCode, readyApk) {
        if (autoTriggeredOnce || !AppUpdater.isAutoUpdateEnabled(context)) return@LaunchedEffect
        val info = activeInfo ?: return@LaunchedEffect
        when (phase) {
            UpdatePhase.READY_TO_INSTALL -> {
                val apk = readyApk
                if (apk != null && activity != null && AppUpdater.canInstall(activity)) {
                    autoTriggeredOnce = true
                    triggerInstaller(apk)
                }
            }
            UpdatePhase.IDLE -> {
                if (AppUpdater.isValidHttpsUrl(info.downloadUrl)) {
                    autoTriggeredOnce = true
                    startInAppDownload()
                }
            }
            else -> Unit
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "update_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_scale",
    )

    val scheme = MaterialTheme.colorScheme

    val targetVersionCode = activeInfo?.versionCode
        ?: liveConfig?.minRequiredVersionCode?.toInt()
        ?: (BuildConfig.VERSION_CODE + 1)
    val targetVersionName = activeInfo?.versionName?.ifBlank { null }
        ?: liveConfig?.latestVersionName?.ifBlank { null }
        ?: "$targetVersionCode"
    val notesText = activeInfo?.releaseNotes?.ifBlank { null }
        ?: liveConfig?.changelogNote?.ifBlank { null }
        ?: liveConfig?.updateMessage?.ifBlank { null }
        ?: ""
    val sizeBytes = activeInfo?.sizeBytes ?: 0L

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        scheme.background,
                        scheme.surfaceVariant.copy(alpha = 0.55f),
                        scheme.background,
                    ),
                ),
            )
            .drawBehind {
                // لمسة واحدة هادية بدل الدواير النيون: هالة خفيفة من لون التطبيق فوق.
                drawCircle(
                    color = scheme.primary.copy(alpha = 0.10f),
                    radius = size.width * 0.55f,
                    center = Offset(size.width * 0.5f, size.height * 0.02f),
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // ---------- الهوية: شعار + عنوان + سطر القفل ----------
            Surface(
                shape = CircleShape,
                color = scheme.primary.copy(alpha = 0.12f),
                modifier = Modifier.size(88.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when (phase) {
                            UpdatePhase.READY_TO_INSTALL -> Icons.Filled.CheckCircle
                            UpdatePhase.PERMISSION_NEEDED -> Icons.Filled.Settings
                            UpdatePhase.ERROR -> Icons.Filled.ErrorOutline
                            else -> Icons.Filled.SystemUpdate
                        },
                        contentDescription = "تحديث التطبيق",
                        tint = when (phase) {
                            UpdatePhase.READY_TO_INSTALL -> scheme.primary
                            UpdatePhase.ERROR -> scheme.error
                            else -> scheme.primary
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .scale(
                                if (phase == UpdatePhase.DOWNLOADING || phase == UpdatePhase.FETCHING_INFO) {
                                    pulseScale
                                } else {
                                    1f
                                },
                            ),
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = when (phase) {
                        UpdatePhase.DOWNLOADING -> "بننزّل التحديث"
                        UpdatePhase.VERIFYING -> "بنتأكد من الملف"
                        UpdatePhase.PERMISSION_NEEDED -> "خطوة أخيرة للتثبيت"
                        UpdatePhase.READY_TO_INSTALL -> "التحديث جاهز"
                        UpdatePhase.ERROR -> "التحديث محتاج محاولة تانية"
                        else -> "تحديث جديد مطلوب"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "لازم تحدّث التطبيق قبل ما تكمّل. التحديث بيتنزّل ويتثبّت من جوه التطبيق.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = scheme.surfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "التطبيق مقفول لحد ما التحديث يخلص",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // ---------- مقارنة الإصدارين ----------
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = scheme.surface,
                border = BorderStroke(1.dp, scheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                        Text(
                            text = "عندك دلوقتي",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            text = "النسخة الجديدة",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Text(
                            text = "v$targetVersionName",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = scheme.primary,
                        )
                    }
                }
            }

            // ---------- خطوات التحديث ----------
            UpdateStepsBar(phase = phase)

            // ---------- جسم الحالة ----------
            when (phase) {
                UpdatePhase.FETCHING_INFO -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(
                            color = scheme.primary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "بنجهّز بيانات التحديث…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurface,
                        )
                    }
                }

                UpdatePhase.DOWNLOADING -> {
                    val determinate = progress.fraction >= 0f
                    val percent = if (determinate) (progress.fraction * 100f).toInt().coerceIn(0, 100) else 0
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = scheme.surface,
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (determinate) "$percent%" else "…",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                                if (progress.bytesPerSecond > 0L) {
                                    Text(
                                        text = "${AppUpdater.formatBytes(progress.bytesPerSecond)}/ث",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (determinate) {
                                LinearProgressIndicator(
                                    progress = { progress.fraction.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = scheme.primary,
                                    trackColor = scheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round,
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = scheme.primary,
                                    trackColor = scheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "اتنزّل ${AppUpdater.formatBytes(progress.downloadedBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (progress.totalBytes > 0L) {
                                        "من ${AppUpdater.formatBytes(progress.totalBytes)}"
                                    } else {
                                        "جوه التطبيق"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "سيب الشاشة دي مفتوحة لحد ما التنزيل يخلص.",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                UpdatePhase.VERIFYING -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = scheme.surface,
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                color = scheme.primary,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp),
                            )
                            Column {
                                Text(
                                    text = "بنتأكد من سلامة الملف",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = "بنتأكد إن التحديث سليم قبل التثبيت.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                UpdatePhase.PERMISSION_NEEDED -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = scheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "السماح بالتثبيت من داخل التطبيق",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSecondaryContainer,
                            )
                            Text(
                                text = "التحديث اتنزّل خلاص. أندرويد بيطلب إذن مرة واحدة «تثبيت تطبيقات غير معروفة» للتطبيق ده. فعّله وارجع، والتثبيت هيكمل لوحده.",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                UpdatePhase.READY_TO_INSTALL -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = scheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = scheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = installerHint
                                    ?: "التحديث اتنزّل واتفحص. اضغط «تثبيت التحديث» وخلاص.",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onPrimaryContainer,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                UpdatePhase.ERROR, UpdatePhase.IDLE -> {
                    if (notesText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = scheme.surface,
                            border = BorderStroke(1.dp, scheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "الجديد في النسخة $targetVersionName",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = notesText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 12,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (sizeBytes > 0L) {
                        Text(
                            text = "حجم التحديث ${AppUpdater.formatBytes(sizeBytes)} • بيتنزّل من جوه التطبيق",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // ---------- رسالة الخطأ أو الحالة ----------
            val feedback = errorMessage ?: statusMessage
            if (!feedback.isNullOrBlank() && phase != UpdatePhase.READY_TO_INSTALL) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (errorMessage != null) scheme.errorContainer else scheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = feedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (errorMessage != null) scheme.onErrorContainer else scheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // ---------- الأزرار ----------
            when (phase) {
                UpdatePhase.DOWNLOADING -> {
                    OutlinedButton(
                        onClick = { downloadJob?.cancel() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("force_update_cancel_download_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, scheme.outline),
                    ) {
                        Text("إيقاف التنزيل مؤقتاً")
                    }
                }

                UpdatePhase.FETCHING_INFO, UpdatePhase.VERIFYING -> {
                    Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text("استنى لحظة…")
                    }
                }

                UpdatePhase.PERMISSION_NEEDED -> {
                    Button(
                        onClick = {
                            pendingAutoInstallAfterPermission = true
                            activity?.let { AppUpdater.openInstallPermissionSettings(it) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("force_update_permission_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("افتح الإعدادات واسمح بالتثبيت", fontWeight = FontWeight.Bold)
                    }
                }

                UpdatePhase.READY_TO_INSTALL -> {
                    Button(
                        onClick = {
                            readyApk?.let { triggerInstaller(it) } ?: startInAppDownload()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("force_update_install_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.InstallMobile,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "تثبيت التحديث",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    TextButton(
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { AppUpdater.clearCachedApk(context) }
                                readyApk = null
                                startInAppDownload()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("نزّل الملف تاني")
                    }
                }

                UpdatePhase.ERROR, UpdatePhase.IDLE -> {
                    Button(
                        onClick = { startInAppDownload() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("force_update_now_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(
                            imageVector = if (phase == UpdatePhase.ERROR) Icons.Filled.Refresh else Icons.Filled.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(21.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (phase == UpdatePhase.ERROR) "جرّب تاني" else "نزّل وثبّت التحديث",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            errorMessage = null
                            onRetryCheck()
                            scope.launch {
                                phase = UpdatePhase.FETCHING_INFO
                                val (reachable, found) = AppUpdater.checkForUpdateDetailed(context, force = true)
                                if (found != null) {
                                    activeInfo = found
                                    onUpdateResolved(found)
                                    phase = UpdatePhase.IDLE
                                } else if (reachable) {
                                    onUpdateCleared()
                                    errorMessage = "إنت على أحدث نسخة."
                                    phase = UpdatePhase.IDLE
                                } else {
                                    errorMessage = "النت مش شغال دلوقتي. اتأكد و جرّب تاني."
                                    phase = UpdatePhase.IDLE
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("force_update_recheck_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, scheme.outline),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("اتأكد من التحديث تاني")
                    }
                }
            }

            // ---------- طمأنة على البيانات ----------
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "حسابك ودروسك وجداولك زي ما هي، مفيش حاجة بتتمسح مع التحديث.",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun UpdateStepsBar(phase: UpdatePhase) {
    val activeStep = when (phase) {
        UpdatePhase.IDLE, UpdatePhase.FETCHING_INFO, UpdatePhase.ERROR -> 0
        UpdatePhase.DOWNLOADING -> 1
        UpdatePhase.VERIFYING -> 2
        UpdatePhase.PERMISSION_NEEDED, UpdatePhase.READY_TO_INSTALL -> 3
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepChip(label = "1. التنزيل", completed = activeStep >= 2, current = activeStep == 1, modifier = Modifier.weight(1f))
        StepChip(label = "2. التأكيد", completed = activeStep >= 3, current = activeStep == 2, modifier = Modifier.weight(1f))
        StepChip(label = "3. التثبيت", completed = false, current = activeStep == 3, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun StepChip(
    label: String,
    completed: Boolean,
    current: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = when {
        completed -> Color(0xFF10B981).copy(alpha = 0.28f)
        current -> Color(0xFF38BDF8).copy(alpha = 0.30f)
        else -> Color.White.copy(alpha = 0.08f)
    }
    val border = when {
        completed -> Color(0xFF34D399).copy(alpha = 0.60f)
        current -> Color(0xFF7DD3FC).copy(alpha = 0.70f)
        else -> Color.White.copy(alpha = 0.14f)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(0.8.dp, border),
    ) {
        Text(
            text = if (completed) "✓ $label" else label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (current || completed) FontWeight.Bold else FontWeight.Normal,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
        )
    }
}
