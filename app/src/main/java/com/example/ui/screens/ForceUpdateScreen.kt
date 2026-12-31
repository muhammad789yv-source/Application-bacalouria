package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
    val noteLines = remember(notesText) {
        notesText.lines()
            .map { it.trim().removePrefix("-").removePrefix("•").removePrefix("*").trim() }
            .filter { it.isNotBlank() }
            .take(8)
    }
    val sizeBytes = activeInfo?.sizeBytes ?: 0L

    // Dedicated executive dark gate palette so contrast is flawless in both Light & Dark OS modes.
    val gateBgTop = Color(0xFF070C1A)
    val gateBgMid = Color(0xFF0F1930)
    val gateBgBot = Color(0xFF070D1B)
    val cardGlass = Color(0xFF131E38).copy(alpha = 0.88f)
    val cardBorder = Color.White.copy(alpha = 0.11f)
    val accentCyan = Color(0xFF38BDF8)
    val accentIndigo = Color(0xFF6366F1)
    val accentEmerald = Color(0xFF10B981)
    val accentAmber = Color(0xFFF59E0B)
    val accentError = Color(0xFFF87171)
    val textPrimary = Color(0xFFF8FAFC)
    val textSecondary = Color(0xFF94A3B8)

    val phaseAccent = when (phase) {
        UpdatePhase.READY_TO_INSTALL -> accentEmerald
        UpdatePhase.PERMISSION_NEEDED -> accentAmber
        UpdatePhase.ERROR -> accentError
        else -> accentCyan
    }

    val animatedProgress by animateFloatAsState(
        targetValue = if (phase == UpdatePhase.DOWNLOADING && progress.fraction >= 0f) {
            progress.fraction.coerceIn(0f, 1f)
        } else if (phase == UpdatePhase.READY_TO_INSTALL || phase == UpdatePhase.PERMISSION_NEEDED) {
            1f
        } else if (phase == UpdatePhase.VERIFYING) {
            0.96f
        } else {
            0f
        },
        animationSpec = tween(durationMillis = 320),
        label = "gate_arc_progress",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(gateBgTop, gateBgMid, gateBgBot),
                ),
            )
            .drawBehind {
                // Soft ambient aurora orbs — refined, never noisy.
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentIndigo.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.12f),
                        radius = size.width * 0.8f,
                    ),
                    radius = size.width * 0.8f,
                    center = Offset(size.width * 0.18f, size.height * 0.12f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(phaseAccent.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.30f),
                        radius = size.width * 0.72f,
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.85f, size.height * 0.30f),
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ---------- Top Mandatory Lock Badge ----------
            Surface(
                shape = RoundedCornerShape(50),
                color = phaseAccent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, phaseAccent.copy(alpha = 0.42f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = phaseAccent,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "بوابة تحديث إلزامية • آمنة من داخل التطبيق",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                    )
                }
            }

            // ---------- Hero Radial Ring + App Emblem ----------
            Box(
                modifier = Modifier.size(124.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 6.dp.toPx()
                    val inset = strokePx / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    // Subtle outer track ring
                    drawArc(
                        color = Color.White.copy(alpha = 0.10f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                    // Active progress / glow arc
                    val sweep = when {
                        phase == UpdatePhase.IDLE || phase == UpdatePhase.ERROR -> 90f
                        phase == UpdatePhase.FETCHING_INFO -> 140f
                        else -> (animatedProgress * 360f).coerceAtLeast(18f)
                    }
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(accentIndigo, phaseAccent, accentEmerald, accentIndigo),
                        ),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF15223E),
                    border = BorderStroke(1.dp, phaseAccent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .size(92.dp)
                        .scale(
                            if (phase == UpdatePhase.DOWNLOADING || phase == UpdatePhase.FETCHING_INFO) {
                                0.98f + (pulseScale - 1f) * 0.55f
                            } else {
                                1f
                            },
                        ),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (phase == UpdatePhase.DOWNLOADING && progress.fraction >= 0f) {
                            Text(
                                text = "${(progress.fraction * 100f).toInt().coerceIn(0, 100)}%",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = when (phase) {
                                    UpdatePhase.READY_TO_INSTALL -> Icons.Filled.CheckCircle
                                    UpdatePhase.PERMISSION_NEEDED -> Icons.Filled.Settings
                                    UpdatePhase.ERROR -> Icons.Filled.ErrorOutline
                                    UpdatePhase.VERIFYING -> Icons.Filled.VerifiedUser
                                    else -> Icons.Filled.SystemUpdate
                                },
                                contentDescription = "تحديث التطبيق",
                                tint = phaseAccent,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }
                }
            }

            // ---------- Headline & Description ----------
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AnimatedContent(
                    targetState = when (phase) {
                        UpdatePhase.FETCHING_INFO -> "بنجهّز تفاصيل الإصدار الجديد"
                        UpdatePhase.DOWNLOADING -> "جاري تنزيل التحديث الآن"
                        UpdatePhase.VERIFYING -> "بنتحقق من سلامة وأمان الملف"
                        UpdatePhase.PERMISSION_NEEDED -> "خطوة أخيرة لتفعيل التثبيت"
                        UpdatePhase.READY_TO_INSTALL -> "التحديث جاهز للتثبيت فوراً"
                        UpdatePhase.ERROR -> "تعذر إكمال التحديث"
                        UpdatePhase.IDLE -> "يتوفر تحديث ضروري للتطبيق"
                    },
                    label = "update_title",
                ) { heading ->
                    Text(
                        text = heading,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        textAlign = TextAlign.Center,
                    )
                }
                Text(
                    text = "تم تطوير تحسينات أساسية في السرعة والأمان والمزايا. أكمل التحديث من داخل التطبيق للاستمرار.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = textSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = MaterialTheme.typography.bodyMedium.lineHeight,
                )
            }

            // ---------- Executive Main Glass Card ----------
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = cardGlass,
                border = BorderStroke(1.dp, cardBorder),
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Version Transition Strip
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.045f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                                Text(
                                    text = "الإصدار الحالي",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textSecondary,
                                )
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary,
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = phaseAccent.copy(alpha = 0.18f),
                                modifier = Modifier.size(34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = phaseAccent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "الإصدار الجديد",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textSecondary,
                                )
                                Text(
                                    text = "v$targetVersionName",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = phaseAccent,
                                )
                            }
                        }
                    }

                    // Connected 3-Stage Stepper
                    UpdateStepsBar(phase = phase, accentColor = phaseAccent, emeraldColor = accentEmerald)

                    // State Body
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
                                    color = accentCyan,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "جاري الاتصال بخادم التحديثات…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = textPrimary,
                                )
                            }
                        }

                        UpdatePhase.DOWNLOADING -> {
                            val determinate = progress.fraction >= 0f
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (determinate) {
                                    LinearProgressIndicator(
                                        progress = { progress.fraction.coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = accentCyan,
                                        trackColor = Color.White.copy(alpha = 0.10f),
                                        strokeCap = StrokeCap.Round,
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = accentCyan,
                                        trackColor = Color.White.copy(alpha = 0.10f),
                                        strokeCap = StrokeCap.Round,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TelemetryTile(
                                        label = "تم تنزيل",
                                        value = AppUpdater.formatBytes(progress.downloadedBytes),
                                        modifier = Modifier.weight(1f),
                                    )
                                    TelemetryTile(
                                        label = "السرعة",
                                        value = if (progress.bytesPerSecond > 0L) "${AppUpdater.formatBytes(progress.bytesPerSecond)}/ث" else "…",
                                        modifier = Modifier.weight(1f),
                                    )
                                    TelemetryTile(
                                        label = "الحجم",
                                        value = if (progress.totalBytes > 0L) AppUpdater.formatBytes(progress.totalBytes) else "تلقائي",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Text(
                                    text = "اترك الشاشة مفتوحة لحظات حتى يكتمل التنزيل والتحقق الآمن.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        UpdatePhase.VERIFYING -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = accentCyan.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, accentCyan.copy(alpha = 0.30f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = accentCyan,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Column {
                                        Text(
                                            text = "فحص التوقيع وسلامة الحزمة",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary,
                                        )
                                        Text(
                                            text = "نتأكد من مطابقة الحزمة قبل تشغيل مثبّت أندرويد.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = textSecondary,
                                        )
                                    }
                                }
                            }
                        }

                        UpdatePhase.PERMISSION_NEEDED -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = accentAmber.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, accentAmber.copy(alpha = 0.38f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "تفعيل إذن التثبيت لمرة واحدة",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFDE68A),
                                    )
                                    Text(
                                        text = "اكتمل التنزيل بنجاح! فعّل خيار «تثبيت تطبيقات غير معروفة» لهذا التطبيق ثم ارجع، وسيبدأ التثبيت تلقائياً.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textPrimary.copy(alpha = 0.90f),
                                    )
                                }
                            }
                        }

                        UpdatePhase.READY_TO_INSTALL -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = accentEmerald.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, accentEmerald.copy(alpha = 0.40f)),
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
                                        tint = accentEmerald,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = installerHint ?: "تم تنزيل التحديث والتحقق منه بالكامل. اضغط «تثبيت التحديث» لإنهاء العملية.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textPrimary,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }

                        UpdatePhase.ERROR, UpdatePhase.IDLE -> {
                            if (noteLines.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = accentCyan,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "الجديد في النسخة v$targetVersionName",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary,
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.White.copy(alpha = 0.04f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            noteLines.forEach { line ->
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.Top,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Check,
                                                        contentDescription = null,
                                                        tint = accentEmerald,
                                                        modifier = Modifier
                                                            .padding(top = 2.dp)
                                                            .size(14.dp),
                                                    )
                                                    Text(
                                                        text = line,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = textPrimary.copy(alpha = 0.88f),
                                                        maxLines = 3,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (sizeBytes > 0L) {
                                Text(
                                    text = "حجم الحزمة: ${AppUpdater.formatBytes(sizeBytes)} • اتصال HTTPS مشفّر",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // Feedback / Error banner
                    val feedback = errorMessage ?: statusMessage
                    if (!feedback.isNullOrBlank() && phase != UpdatePhase.READY_TO_INSTALL) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (errorMessage != null) accentError.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.07f),
                            border = BorderStroke(
                                1.dp,
                                if (errorMessage != null) accentError.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.12f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = feedback,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (errorMessage != null) Color(0xFFFECACA) else textPrimary,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    // Primary & Secondary CTAs
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (phase) {
                            UpdatePhase.DOWNLOADING -> {
                                OutlinedButton(
                                    onClick = { downloadJob?.cancel() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("force_update_cancel_download_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = textPrimary),
                                ) {
                                    Text("إيقاف التنزيل مؤقتاً", fontWeight = FontWeight.Bold)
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
                                    colors = ButtonDefaults.buttonColors(
                                        disabledContainerColor = Color.White.copy(alpha = 0.10f),
                                        disabledContentColor = textSecondary,
                                    ),
                                ) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = textSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("يرجى الانتظار لحظة…", fontWeight = FontWeight.Bold)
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
                                        .height(56.dp)
                                        .testTag("force_update_permission_button"),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accentAmber,
                                        contentColor = Color(0xFF0F172A),
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("فتح الإعدادات والسماح بالتثبيت", fontWeight = FontWeight.ExtraBold)
                                }
                            }

                            UpdatePhase.READY_TO_INSTALL -> {
                                Button(
                                    onClick = {
                                        readyApk?.let { triggerInstaller(it) } ?: startInAppDownload()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .testTag("force_update_install_button"),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accentEmerald,
                                        contentColor = Color(0xFF052E16),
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
                                        fontWeight = FontWeight.ExtraBold,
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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    colors = ButtonDefaults.textButtonColors(contentColor = textSecondary),
                                ) {
                                    Text("إعادة تنزيل الملف من جديد")
                                }
                            }

                            UpdatePhase.ERROR, UpdatePhase.IDLE -> {
                                Button(
                                    onClick = { startInAppDownload() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .testTag("force_update_now_button"),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accentIndigo,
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
                                        text = if (phase == UpdatePhase.ERROR) "إعادة المحاولة" else "تنزيل وتثبيت التحديث",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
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
                                                errorMessage = "أنت على أحدث إصدار."
                                                phase = UpdatePhase.IDLE
                                            } else {
                                                errorMessage = "الإنترنت غير متصل الآن. تحقق من الشبكة وحاول مجدداً."
                                                phase = UpdatePhase.IDLE
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("force_update_recheck_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = textPrimary),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("تحقق من التحديث مجدداً", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            // ---------- Data Safety Footer ----------
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.045f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = accentEmerald,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "بياناتك، حسابك، دروسك، ودرجاتك محفوظة بأمان تام ولن يُحذف أي شيء مع التحديث.",
                        style = MaterialTheme.typography.labelSmall,
                        color = textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.055f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF94A3B8),
                maxLines = 1,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF8FAFC),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun UpdateStepsBar(
    phase: UpdatePhase,
    accentColor: Color,
    emeraldColor: Color,
) {
    val activeStep = when (phase) {
        UpdatePhase.IDLE, UpdatePhase.FETCHING_INFO, UpdatePhase.ERROR -> 0
        UpdatePhase.DOWNLOADING -> 1
        UpdatePhase.VERIFYING -> 2
        UpdatePhase.PERMISSION_NEEDED, UpdatePhase.READY_TO_INSTALL -> 3
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepNode(
            number = "1",
            label = "تنزيل",
            completed = activeStep >= 2,
            current = activeStep == 1,
            accentColor = accentColor,
            emeraldColor = emeraldColor,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
                .height(2.dp)
                .clip(RoundedCornerShape(50))
                .background(if (activeStep >= 2) emeraldColor else Color.White.copy(alpha = 0.14f)),
        )
        StepNode(
            number = "2",
            label = "تحقق",
            completed = activeStep >= 3,
            current = activeStep == 2,
            accentColor = accentColor,
            emeraldColor = emeraldColor,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
                .height(2.dp)
                .clip(RoundedCornerShape(50))
                .background(if (activeStep >= 3) emeraldColor else Color.White.copy(alpha = 0.14f)),
        )
        StepNode(
            number = "3",
            label = "تثبيت",
            completed = false,
            current = activeStep == 3,
            accentColor = accentColor,
            emeraldColor = emeraldColor,
        )
    }
}

@Composable
private fun StepNode(
    number: String,
    label: String,
    completed: Boolean,
    current: Boolean,
    accentColor: Color,
    emeraldColor: Color,
) {
    val circleColor = when {
        completed -> emeraldColor
        current -> accentColor
        else -> Color.White.copy(alpha = 0.10f)
    }
    val textColor = when {
        completed || current -> Color(0xFFF8FAFC)
        else -> Color(0xFF94A3B8)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = circleColor,
            border = BorderStroke(
                1.dp,
                when {
                    completed -> emeraldColor
                    current -> accentColor
                    else -> Color.White.copy(alpha = 0.18f)
                },
            ),
            modifier = Modifier.size(26.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (completed) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color(0xFF052E16),
                        modifier = Modifier.size(14.dp),
                    )
                } else {
                    Text(
                        text = number,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (current) Color(0xFF0F172A) else textColor,
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (current || completed) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
        )
    }
}
