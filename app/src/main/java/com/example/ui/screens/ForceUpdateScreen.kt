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
                                "تعذر الاتصال بخادم التحديثات. تحقق من الإنترنت وحاول مجدداً."
                            } else {
                                "جاري تجهيز ملف التحديث الجديد على الخادم. يرجى المحاولة بعد قليل."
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
                    errorMessage = "انقطع تنزيل التحديث أو تعذر الوصول للملف. تأكد من استقرار الإنترنت وحاول مجدداً."
                    phase = UpdatePhase.ERROR
                    return@launch
                }

                phase = UpdatePhase.VERIFYING
                val verified = withContext(Dispatchers.IO) {
                    AppUpdater.isVerifiedApk(context, downloaded)
                }
                if (!verified) {
                    withContext(Dispatchers.IO) { AppUpdater.clearCachedApk(context) }
                    errorMessage = "ملف التحديث تالف أو غير مطابق للتطبيق وتم حذفه لحمايتك. أعد المحاولة."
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

    val glassSurface = Color(0xFF0A223D).copy(alpha = 0.78f)
    val glassBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.34f),
            Color(0xFF38BDF8).copy(alpha = 0.36f),
            Color.White.copy(alpha = 0.14f),
        ),
    )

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
                    colors = listOf(Color(0xFF041428), Color(0xFF0A2E52), Color(0xFF0D5960)),
                ),
            )
            .drawBehind {
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = 0.22f),
                    radius = size.width * 0.52f,
                    center = Offset(size.width * 0.16f, size.height * 0.10f),
                )
                drawCircle(
                    color = Color(0xFF14B8A6).copy(alpha = 0.20f),
                    radius = size.width * 0.45f,
                    center = Offset(size.width * 0.88f, size.height * 0.76f),
                )
                drawCircle(
                    color = Color(0xFF6366F1).copy(alpha = 0.14f),
                    radius = size.width * 0.34f,
                    center = Offset(size.width * 0.12f, size.height * 0.84f),
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Locked Badge Pill
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFFF59E0B).copy(alpha = 0.20f),
                border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.55f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = Color(0xFFFCD34D),
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "التطبيق مقفل لحين التحديث",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFEF3C7),
                    )
                }
            }

            // Animated Shield/Update Emblem
            Box(contentAlignment = Alignment.Center) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF38BDF8).copy(alpha = 0.14f),
                    modifier = Modifier
                        .size(106.dp)
                        .scale(if (phase == UpdatePhase.DOWNLOADING || phase == UpdatePhase.FETCHING_INFO) pulseScale else 1f),
                ) {}
                Surface(
                    shape = CircleShape,
                    color = when (phase) {
                        UpdatePhase.READY_TO_INSTALL -> Color(0xFF10B981).copy(alpha = 0.26f)
                        UpdatePhase.ERROR -> Color(0xFFEF4444).copy(alpha = 0.24f)
                        else -> Color.White.copy(alpha = 0.18f)
                    },
                    border = BorderStroke(
                        2.dp,
                        when (phase) {
                            UpdatePhase.READY_TO_INSTALL -> Color(0xFF34D399)
                            UpdatePhase.ERROR -> Color(0xFFFCA5A5)
                            else -> Color(0xFF7DD3FC)
                        },
                    ),
                    modifier = Modifier.size(86.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when (phase) {
                                UpdatePhase.READY_TO_INSTALL -> Icons.Filled.CheckCircle
                                UpdatePhase.PERMISSION_NEEDED -> Icons.Filled.Settings
                                UpdatePhase.ERROR -> Icons.Filled.ErrorOutline
                                else -> Icons.Filled.SystemUpdate
                            },
                            contentDescription = "تحديث التطبيق الإجباري",
                            tint = Color.White,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = when (phase) {
                        UpdatePhase.DOWNLOADING -> "جاري تنزيل التحديث"
                        UpdatePhase.VERIFYING -> "جاري فحص ملف التحديث"
                        UpdatePhase.PERMISSION_NEEDED -> "خطوة أخيرة للتثبيت"
                        UpdatePhase.READY_TO_INSTALL -> "التحديث جاهز للتثبيت"
                        else -> "تحديث إجباري مطلوب"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "لا يمكن استخدام التطبيق قبل تنزيل وتثبيت أحدث إصدار من داخل التطبيق مباشرة.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )
            }

            // Glass Main Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = glassSurface,
                border = BorderStroke(1.2.dp, glassBorder),
                shadowElevation = 10.dp,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Version Comparison Dock
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "إصدارك الحالي",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.68f),
                                )
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFCA5A5),
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = Color(0xFF7DD3FC),
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "الإصدار الجديد",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.68f),
                                )
                                Text(
                                    text = "v$targetVersionName (#$targetVersionCode)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF6EE7B7),
                                )
                            }
                        }
                    }

                    // 3-Step Pipeline Indicator
                    UpdateStepsBar(phase = phase)

                    // Dynamic Body Section
                    when (phase) {
                        UpdatePhase.FETCHING_INFO -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = Color(0xFF38BDF8),
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "جاري تجهيز بيانات التحديث من الخادم...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                )
                            }
                        }

                        UpdatePhase.DOWNLOADING -> {
                            val determinate = progress.fraction >= 0f
                            val percent = if (determinate) (progress.fraction * 100f).toInt().coerceIn(0, 100) else 0
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF0284C7).copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = if (determinate) "$percent%" else "جاري التنزيل...",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                        if (progress.bytesPerSecond > 0L) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = Color.White.copy(alpha = 0.14f),
                                            ) {
                                                Text(
                                                    text = "${AppUpdater.formatBytes(progress.bytesPerSecond)}/ث",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFFBAE6FD),
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }

                                    if (determinate) {
                                        LinearProgressIndicator(
                                            progress = { progress.fraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(50)),
                                            color = Color(0xFF38BDF8),
                                            trackColor = Color.White.copy(alpha = 0.18f),
                                            strokeCap = StrokeCap.Round,
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(50)),
                                            color = Color(0xFF38BDF8),
                                            trackColor = Color.White.copy(alpha = 0.18f),
                                            strokeCap = StrokeCap.Round,
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "تم تنزيل: ${AppUpdater.formatBytes(progress.downloadedBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f),
                                        )
                                        Text(
                                            text = if (progress.totalBytes > 0L) {
                                                "الإجمالي: ${AppUpdater.formatBytes(progress.totalBytes)}"
                                            } else {
                                                "التنزيل داخل التطبيق"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f),
                                        )
                                    }
                                    Text(
                                        text = "يرجى إبقاء هذه الشاشة مفتوحة حتى يكتمل التنزيل.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFBAE6FD),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }

                        UpdatePhase.VERIFYING -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF0F766E).copy(alpha = 0.25f),
                                border = BorderStroke(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = Color(0xFF5EEAD4),
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(26.dp),
                                    )
                                    Column {
                                        Text(
                                            text = "جاري التحقق من سلامة الملف...",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                        Text(
                                            text = "نتأكد من مطابقة التحديث لهوية التطبيق قبل التثبيت.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.82f),
                                        )
                                    }
                                }
                            }
                        }

                        UpdatePhase.PERMISSION_NEEDED -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFFF59E0B).copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.50f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "السماح بالتثبيت من داخل التطبيق",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFEF3C7),
                                    )
                                    Text(
                                        text = "تم تنزيل التحديث بنجاح على جهازك! يطلب أندرويد السماح مرة واحدة بخيار «تثبيت تطبيقات غير معروفة» لهذا التطبيق. بعد التفعيل والرجوع سيتم فتح التثبيت تلقائياً.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.90f),
                                    )
                                }
                            }
                        }

                        UpdatePhase.READY_TO_INSTALL -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF10B981).copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = Color(0xFF6EE7B7),
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Text(
                                        text = installerHint ?: "تم تنزيل التحديث وفحصه بنجاح. اضغط «تثبيت التحديث الآن» لإكمال الترقية وفتح التطبيق.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }

                        UpdatePhase.ERROR, UpdatePhase.IDLE -> {
                            if (notesText.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White.copy(alpha = 0.08f),
                                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "الجديد في هذا الإصدار:",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF7DD3FC),
                                        )
                                        Text(
                                            text = notesText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.88f),
                                        )
                                    }
                                }
                            }

                            if (sizeBytes > 0L) {
                                Text(
                                    text = "حجم التحديث: ${AppUpdater.formatBytes(sizeBytes)} • يُحمّل مباشرة داخل التطبيق",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFBAE6FD),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // Error / Status Banner
                    val feedback = errorMessage ?: statusMessage
                    if (!feedback.isNullOrBlank() && phase != UpdatePhase.READY_TO_INSTALL) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (errorMessage != null) Color(0xFFEF4444).copy(alpha = 0.22f) else Color(0xFF0284C7).copy(alpha = 0.22f),
                            border = BorderStroke(
                                1.dp,
                                if (errorMessage != null) Color(0xFFFCA5A5).copy(alpha = 0.55f) else Color(0xFF7DD3FC).copy(alpha = 0.45f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = feedback,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    // Primary Action Buttons (NO skip, NO later, NO external browser link!)
                    when (phase) {
                        UpdatePhase.DOWNLOADING -> {
                            OutlinedButton(
                                onClick = { downloadJob?.cancel() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("force_update_cancel_download_button"),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.40f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            ) {
                                Text("إيقاف التنزيل مؤقتاً")
                            }
                        }

                        UpdatePhase.FETCHING_INFO, UpdatePhase.VERIFYING -> {
                            // Busy state: keep button disabled to prevent duplicate downloads.
                            Button(
                                onClick = {},
                                enabled = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text("يرجى الانتظار...")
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
                                    .height(52.dp)
                                    .testTag("force_update_permission_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFF59E0B),
                                    contentColor = Color(0xFF1F2937),
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "فتح الإعدادات ومنح إذن التثبيت",
                                    fontWeight = FontWeight.Bold,
                                )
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
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF10B981),
                                    contentColor = Color.White,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.InstallMobile,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "تثبيت التحديث الآن",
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
                                Text("إعادة تنزيل ملف التحديث", color = Color(0xFFBAE6FD))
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
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0EA5E9),
                                    contentColor = Color.White,
                                ),
                            ) {
                                Icon(
                                    imageVector = if (phase == UpdatePhase.ERROR) Icons.Filled.Refresh else Icons.Filled.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(21.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (phase == UpdatePhase.ERROR) "إعادة المحاولة الآن" else "تنزيل وتثبيت التحديث الآن",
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
                                            errorMessage = "تم التحقق من الخادم بنجاح."
                                            phase = UpdatePhase.IDLE
                                        } else {
                                            errorMessage = "لا يوجد اتصال بالإنترنت حالياً."
                                            phase = UpdatePhase.IDLE
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("force_update_recheck_button"),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("إعادة فحص التحديث")
                            }
                        }
                    }

                    // Data safety reassurance
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = Color(0xFF5EEAD4),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "حسابك ودروسك وجداولك محفوظة بالكامل ولن يُحذف أي شيء عند التحديث.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.80f),
                        )
                    }
                }
            }

            // Footer notice confirming the lock
            Text(
                text = "صفحة التحديث الإجباري • لا يمكن الدخول للتطبيق إلا بعد إتمام الترقية",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.62f),
                textAlign = TextAlign.Center,
            )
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
        StepChip(label = "2. التحقق", completed = activeStep >= 3, current = activeStep == 2, modifier = Modifier.weight(1f))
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
