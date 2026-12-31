package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BaccalaureateDefaults
import com.example.data.StudySession
import com.example.data.StudyStats
import com.example.data.UiState
import com.example.ui.components.SubjectChipBadge
import com.example.utils.FocusTimerMode
import com.example.utils.FocusTimerService
import com.example.utils.FocusTimerStore
import com.example.utils.StudyNotificationManager
import com.example.utils.currentEpochDay
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FocusTimerScreen(
    sessionsState: UiState<List<StudySession>>,
    pomodoroEnabled: Boolean,
    initialSubject: String?,
    initialLessonTitle: String?,
    dailyGoalMinutes: Long = 180L,
    onCompleteSession: (subject: String, minutes: Long, lessonTitle: String?) -> Unit,
) {
    val context = LocalContext.current
    val timerState by FocusTimerStore.liveState.collectAsState()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var notifGranted by remember {
        mutableStateOf(StudyNotificationManager.hasNotificationPermission(context))
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifGranted = granted || StudyNotificationManager.hasNotificationPermission(context)
    }

    // Hydrate persisted wall-clock state and consume any session finished while outside the app.
    LaunchedEffect(Unit) {
        val loaded = FocusTimerStore.hydrate(context)
        FocusTimerService.syncOnAppForeground(context)
        FocusTimerStore.consumePendingSessionLog(context)?.let { (subj, mins, lesson) ->
            onCompleteSession(subj, mins, lesson)
        }
        val effectiveSubject = loaded.subject.ifBlank {
            initialSubject?.takeIf { it.isNotBlank() } ?: BaccalaureateDefaults.subjects.first()
        }
        if (loaded.subject.isBlank() && !loaded.running) {
            FocusTimerStore.save(
                context,
                loaded.copy(
                    subject = effectiveSubject,
                    lesson = loaded.lesson.ifBlank { initialLessonTitle.orEmpty() },
                ),
            )
        }
    }

    // Apply newly selected lesson/subject from Backlog/Home when timer is idle.
    LaunchedEffect(initialSubject, initialLessonTitle) {
        if (!initialSubject.isNullOrBlank() || !initialLessonTitle.isNullOrBlank()) {
            val cur = FocusTimerStore.load(context)
            if (!cur.running) {
                FocusTimerStore.save(
                    context,
                    cur.copy(
                        subject = initialSubject?.takeIf { it.isNotBlank() } ?: cur.subject.ifBlank {
                            BaccalaureateDefaults.subjects.first()
                        },
                        lesson = initialLessonTitle.orEmpty(),
                    ),
                )
            }
        }
    }

    // Wall-clock UI ticker: always accurate even after leaving/returning to the app.
    LaunchedEffect(timerState.running, timerState.endAtMs) {
        while (timerState.running) {
            val now = System.currentTimeMillis()
            nowMs = now
            if (timerState.endAtMs in 1..now) {
                FocusTimerService.handleTimerFinished(context)
                FocusTimerStore.consumePendingSessionLog(context)?.let { (subj, mins, lesson) ->
                    onCompleteSession(subj, mins, lesson)
                }
                break
            }
            delay(250L)
        }
        nowMs = System.currentTimeMillis()
        // Also flush pending log if the FinishReceiver ran just before returning.
        FocusTimerStore.consumePendingSessionLog(context)?.let { (subj, mins, lesson) ->
            onCompleteSession(subj, mins, lesson)
        }
    }

    if (!pomodoroEnabled) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Filled.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "مؤقت التركيز متوقف مؤقتاً من لوحة التحكم السحابية.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        return
    }

    val isRunning = timerState.running
    val currentMode = timerState.mode
    val activeSubject = timerState.subject.ifBlank { BaccalaureateDefaults.subjects.first() }
    val activeLesson = timerState.lesson
    val remainingMs = timerState.effectiveRemainingMs(nowMs)
    val totalSeconds = (remainingMs / 1000L).toInt().coerceAtLeast(0)
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    val progress = timerState.progress(nowMs)
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()

    val focusPresets = listOf(15, 25, 45, 60, 90)
    val techniquePresets = remember {
        listOf(
            Triple("بومودورو", 25, 5),
            Triple("عمل عميق", 50, 10),
            Triple("سباق سريع", 15, 3),
            Triple("محاكاة امتحان", 90, 15),
        )
    }
    var selectedFocusPreset by remember { mutableStateOf(25) }
    var selectedBreakPreset by remember { mutableStateOf(5) }
    val todayEpoch = currentEpochDay()
    val todayStats = remember(sessions, todayEpoch) {
        val todayCount = sessions.count { StudyStats.epochDayOf(it) == todayEpoch }
        val todayMins = StudyStats.minutesOnDay(sessions, todayEpoch)
        Pair(todayCount, todayMins)
    }
    val weeklySubjectMinutes = remember(sessions, todayEpoch) {
        sessions
            .filter { s ->
                val d = StudyStats.epochDayOf(s) ?: return@filter false
                d in (todayEpoch - 6L)..todayEpoch && s.durationMinutes > 0L
            }
            .groupBy { it.subject.ifBlank { "عام" } }
            .mapValues { (_, list) -> list.sumOf { it.durationMinutes } }
            .entries
            .sortedByDescending { it.value }
            .take(5)
    }
    val safeGoal = dailyGoalMinutes.coerceAtLeast(30L)
    val goalProgress = (todayStats.second.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)

    val heroBrush = when (currentMode) {
        FocusTimerMode.FOCUS -> Brush.linearGradient(
            listOf(Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFF0F766E)),
        )
        FocusTimerMode.SHORT_BREAK -> Brush.linearGradient(
            listOf(Color(0xFF064E3B), Color(0xFF0F766E), Color(0xFF14B8A6)),
        )
        FocusTimerMode.LONG_BREAK -> Brush.linearGradient(
            listOf(Color(0xFF0C4A6E), Color(0xFF0369A1), Color(0xFF0D9488)),
        )
    }
    val ringAccent = when (currentMode) {
        FocusTimerMode.FOCUS -> Color(0xFF38BDF8)
        FocusTimerMode.SHORT_BREAK -> Color(0xFF5EEAD4)
        FocusTimerMode.LONG_BREAK -> Color(0xFF7DD3FC)
    }

    val pulseTransition = rememberInfiniteTransition(label = "timer_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header
            item(key = "focus_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "استوديو التركيز",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "يعمل في الخلفية ويحفظ جلساتك تلقائياً حتى عند الخروج من التطبيق",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isRunning) Color(0xFF10B981).copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isRunning) Color(0xFF10B981).copy(alpha = pulseAlpha)
                                        else MaterialTheme.colorScheme.primary,
                                    ),
                            )
                            Text(
                                text = if (isRunning) "يعمل بالخلفية" else "جاهز",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isRunning) Color(0xFF059669)
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }

            // Notification permission gentle banner (Android 13+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifGranted) {
                item(key = "notif_banner") {
                    Surface(
                        onClick = {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "فعّل إشعارات المؤقت المباشر",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "ليظهر العد التنازلي والتنبيه عند الانتهاء وأنت خارج التطبيق",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                )
                            }
                            Text(
                                text = "تفعيل",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Main Atmospheric Timer Card
            item(key = "timer_hero_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(30.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(heroBrush)
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            // Mode segmented pill bar
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    FocusTimerMode.entries.forEach { mode ->
                                        val selected = currentMode == mode
                                        Surface(
                                            onClick = {
                                                val targetMinutes = when (mode) {
                                                    FocusTimerMode.FOCUS -> selectedFocusPreset
                                                    FocusTimerMode.SHORT_BREAK -> selectedBreakPreset
                                                    FocusTimerMode.LONG_BREAK -> (selectedBreakPreset * 3).coerceIn(15, 30)
                                                }
                                                FocusTimerService.stopAndReset(
                                                    context = context,
                                                    mode = mode,
                                                    minutes = targetMinutes,
                                                )
                                            },
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (selected) Color.White else Color.Transparent,
                                            modifier = Modifier.testTag("timer_mode_${mode.name.lowercase()}"),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = if (mode == FocusTimerMode.FOCUS) Icons.Filled.Bolt
                                                    else Icons.Filled.Coffee,
                                                    contentDescription = null,
                                                    tint = if (selected) Color(0xFF1E1B4B) else Color.White.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(
                                                    text = mode.labelAr,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    color = if (selected) Color(0xFF1E1B4B) else Color.White.copy(alpha = 0.9f),
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Linked Lesson chip
                            AnimatedVisibility(visible = activeLesson.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color(0xFFFDE68A),
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = activeLesson,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 220.dp),
                                        )
                                        IconButton(
                                            onClick = {
                                                FocusTimerStore.save(
                                                    context,
                                                    FocusTimerStore.load(context).copy(lesson = ""),
                                                )
                                            },
                                        ) {
                                            Icon(
                                                Icons.Filled.Close,
                                                contentDescription = "إزالة الدرس المرتبط",
                                                tint = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            // Gorgeous custom Canvas Timer Dial
                            FocusStudioDial(
                                progress = progress,
                                mins = mins,
                                secs = secs,
                                isRunning = isRunning,
                                accentColor = ringAccent,
                                pulseAlpha = pulseAlpha,
                                modeLabel = when {
                                    isRunning && currentMode == FocusTimerMode.FOCUS -> "ركّز الآن • $activeSubject"
                                    isRunning -> "${currentMode.labelAr} جارية..."
                                    remainingMs < timerState.totalMs && remainingMs > 0L -> "متوقف مؤقتاً"
                                    else -> "جاهز للانطلاق"
                                },
                                totalMinutes = timerState.minutes,
                            )

                            // Quick -5 / +5 minute adjusters
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    onClick = {
                                        val cur = FocusTimerStore.load(context)
                                        val nextMins = (cur.minutes - 5).coerceAtLeast(5)
                                        if (cur.running) {
                                            val newEnd = (cur.endAtMs - 5L * 60_000L)
                                                .coerceAtLeast(System.currentTimeMillis() + 10_000L)
                                            FocusTimerService.start(
                                                context,
                                                cur.copy(minutes = nextMins, endAtMs = newEnd),
                                            )
                                        } else {
                                            FocusTimerStore.save(
                                                context,
                                                cur.copy(
                                                    minutes = nextMins,
                                                    remainingMsPaused = nextMins * 60_000L,
                                                ),
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Remove,
                                            contentDescription = "إنقاص 5 دقائق",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            "5 د",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.Black.copy(alpha = 0.22f),
                                ) {
                                    Text(
                                        text = "${timerState.minutes} دقيقة",
                                        color = Color.White.copy(alpha = 0.92f),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }

                                Surface(
                                    onClick = {
                                        val cur = FocusTimerStore.load(context)
                                        val nextMins = (cur.minutes + 5).coerceAtMost(180)
                                        if (cur.running) {
                                            FocusTimerService.start(
                                                context,
                                                cur.copy(
                                                    minutes = nextMins,
                                                    endAtMs = cur.endAtMs + 5L * 60_000L,
                                                ),
                                            )
                                        } else {
                                            FocusTimerStore.save(
                                                context,
                                                cur.copy(
                                                    minutes = nextMins,
                                                    remainingMsPaused = nextMins * 60_000L,
                                                ),
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Add,
                                            contentDescription = "إضافة 5 دقائق",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            "5 د",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }

                            // Main Action Controls
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Reset
                                Surface(
                                    onClick = {
                                        FocusTimerService.stopAndReset(context, currentMode, timerState.minutes)
                                    },
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .size(54.dp)
                                        .testTag("timer_reset_button"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.Refresh,
                                            contentDescription = "إعادة تعيين",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }

                                // Primary Play / Pause
                                Button(
                                    onClick = {
                                        if (isRunning) {
                                            FocusTimerService.pause(context)
                                        } else {
                                            val cur = FocusTimerStore.load(context)
                                            val rem = cur.effectiveRemainingMs()
                                                .takeIf { it > 1_000L } ?: cur.totalMs
                                            FocusTimerService.start(
                                                context,
                                                cur.copy(
                                                    running = true,
                                                    endAtMs = System.currentTimeMillis() + rem,
                                                    remainingMsPaused = rem,
                                                    subject = activeSubject,
                                                ),
                                            )
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF1E1B4B),
                                    ),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(58.dp)
                                        .testTag("timer_play_pause_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(26.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = when {
                                            isRunning -> "إيقاف مؤقت"
                                            remainingMs < timerState.totalMs && remainingMs > 0L -> "استئناف"
                                            else -> "ابدأ الآن"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }

                                // Complete & save early
                                Surface(
                                    onClick = {
                                        val elapsedMins = (timerState.effectiveElapsedMs(nowMs) / 60_000L)
                                            .coerceAtLeast(1L)
                                        FocusTimerService.stopAndReset(context, currentMode, timerState.minutes)
                                        if (currentMode == FocusTimerMode.FOCUS) {
                                            StudyNotificationManager.notifyFocusComplete(context, activeSubject, elapsedMins)
                                            onCompleteSession(
                                                activeSubject,
                                                elapsedMins,
                                                activeLesson.ifBlank { null },
                                            )
                                        }
                                    },
                                    shape = CircleShape,
                                    color = Color(0xFF10B981),
                                    modifier = Modifier
                                        .size(54.dp)
                                        .testTag("log_focus_session_button"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = "إنهاء وحفظ الجلسة الآن",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Duration Presets + Subject Selector Card
            item(key = "presets_and_subject") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (currentMode == FocusTimerMode.FOCUS) {
                            Text(
                                text = "تقنيات المذاكرة الذكية",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(techniquePresets) { (name, focusMins, breakMins) ->
                                    val selected = timerState.minutes == focusMins && !isRunning
                                    Surface(
                                        onClick = {
                                            if (!isRunning) {
                                                selectedFocusPreset = focusMins
                                                selectedBreakPreset = breakMins
                                                FocusTimerService.stopAndReset(
                                                    context = context,
                                                    mode = FocusTimerMode.FOCUS,
                                                    minutes = focusMins,
                                                )
                                            }
                                        },
                                        enabled = !isRunning,
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                        modifier = Modifier.testTag("focus_technique_${focusMins}"),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Text(
                                                text = name,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "$focusMins / $breakMins د",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "مدة الجلسة السريعة",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(focusPresets) { preset ->
                                    FilterChip(
                                        selected = timerState.minutes == preset && !isRunning,
                                        onClick = {
                                            FocusTimerService.stopAndReset(
                                                context = context,
                                                mode = FocusTimerMode.FOCUS,
                                                minutes = preset,
                                            )
                                        },
                                        label = { Text("$preset دقيقة", fontWeight = FontWeight.SemiBold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        ),
                                    )
                                }
                            }
                        }

                        Text(
                            text = "المادة المرتبطة",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BaccalaureateDefaults.subjects) { subj ->
                                FilterChip(
                                    selected = activeSubject == subj,
                                    onClick = {
                                        FocusTimerStore.save(
                                            context,
                                            FocusTimerStore.load(context).copy(subject = subj),
                                        )
                                    },
                                    label = { Text(subj) },
                                )
                            }
                        }
                    }
                }
            }

            // Today's Live KPI Strip
            item(key = "today_focus_stats") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FocusStatMiniCard(
                        title = "تركيز اليوم",
                        value = "${todayStats.second} د",
                        icon = Icons.Filled.Schedule,
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    FocusStatMiniCard(
                        title = "جلسات اليوم",
                        value = "${todayStats.first}",
                        icon = Icons.Filled.LocalFireDepartment,
                        accent = Color(0xFFF59E0B),
                        modifier = Modifier.weight(1f),
                    )
                    FocusStatMiniCard(
                        title = "إجمالي الجلسات",
                        value = "${sessions.size}",
                        icon = Icons.Filled.Check,
                        accent = Color(0xFF10B981),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Daily Focus Goal Progress Card
            item(key = "daily_focus_goal_card") {
                val remainingGoal = (safeGoal - todayStats.second).coerceAtLeast(0L)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "هدف التركيز اليومي",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "${todayStats.second} / $safeGoal د (${(goalProgress * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (remainingGoal == 0L) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { goalProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (remainingGoal == 0L) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        )
                        Text(
                            text = if (remainingGoal == 0L) {
                                "أنجزت هدفك اليومي بالكامل! أحسنت يا بطل."
                            } else {
                                "متبقي لك $remainingGoal دقيقة لتحقيق هدف اليوم."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Weekly Subject Focus Breakdown
            if (weeklySubjectMinutes.isNotEmpty()) {
                item(key = "weekly_subject_breakdown") {
                    val topMinutes = weeklySubjectMinutes.first().value.coerceAtLeast(1L)
                    val weekTotal = weeklySubjectMinutes.sumOf { it.value }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                    text = "توزيع مذاكرتك (آخر 7 أيام)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = "$weekTotal دقيقة",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            weeklySubjectMinutes.forEach { (subject, mins) ->
                                val frac = (mins.toFloat() / topMinutes.toFloat()).coerceIn(0.05f, 1f)
                                val color = BaccalaureateDefaults.subjectColor(subject)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = subject,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "$mins د",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = color,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(color.copy(alpha = 0.14f)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(frac)
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(color),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Sessions Header
            item(key = "recent_sessions_header") {
                Text(
                    text = "سجل جلسات التركيز الأخيرة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (sessions.isEmpty()) {
                item(key = "recent_sessions_empty") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Filled.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(30.dp),
                            )
                            Text(
                                text = "لم تسجّل جلسات تركيز بعد — ابدأ أول جلسة الآن!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(sessions.take(12), key = { it.id }) { session ->
                    val subjColor = BaccalaureateDefaults.subjectColor(session.subject)
                    val dateLabel = remember(session.createdAt) {
                        session.createdAt?.toDate()?.let { d ->
                            SimpleDateFormat("d MMM • h:mm a", Locale("ar")).format(d)
                        }.orEmpty()
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(subjColor),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SubjectChipBadge(subject = session.subject)
                                    if (dateLabel.isNotBlank()) {
                                        Text(
                                            text = dateLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (!session.lessonTitle.isNullOrBlank()) {
                                    Text(
                                        text = session.lessonTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            ) {
                                Text(
                                    text = "+${session.durationMinutes} د",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusStudioDial(
    progress: Float,
    mins: Int,
    secs: Int,
    isRunning: Boolean,
    accentColor: Color,
    pulseAlpha: Float,
    modeLabel: String,
    totalMinutes: Int,
) {
    Box(
        modifier = Modifier.size(248.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 15.dp.toPx()
            val inset = strokePx + 10.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = arcSize.width / 2f

            // Subtle outer glow ring when running
            if (isRunning) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.14f * pulseAlpha),
                    radius = radius + 20.dp.toPx(),
                    center = center,
                )
            }

            // Dial tick marks (60 ticks)
            for (i in 0 until 60) {
                val angleRad = (i * 6.0 - 90.0) * PI / 180.0
                val isMajor = i % 5 == 0
                val innerR = radius + (if (isMajor) 12.dp.toPx() else 14.dp.toPx())
                val outerR = radius + 19.dp.toPx()
                drawLine(
                    color = Color.White.copy(alpha = if (isMajor) 0.48f else 0.18f),
                    start = Offset(
                        center.x + (innerR * cos(angleRad)).toFloat(),
                        center.y + (innerR * sin(angleRad)).toFloat(),
                    ),
                    end = Offset(
                        center.x + (outerR * cos(angleRad)).toFloat(),
                        center.y + (outerR * sin(angleRad)).toFloat(),
                    ),
                    strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Track
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Active progress arc
            val sweep = (progress.coerceIn(0f, 1f) * 360f)
            if (sweep > 0.5f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(accentColor.copy(alpha = 0.7f), accentColor, Color.White),
                        center = center,
                    ),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }

            // Active tip orb
            val tipAngle = (-90.0 + sweep) * PI / 180.0
            val tipCenter = Offset(
                center.x + (radius * cos(tipAngle)).toFloat(),
                center.y + (radius * sin(tipAngle)).toFloat(),
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.45f),
                radius = 12.dp.toPx(),
                center = tipCenter,
            )
            drawCircle(
                color = Color.White,
                radius = 6.dp.toPx(),
                center = tipCenter,
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 36.dp),
        ) {
            Text(
                text = "%02d:%02d".format(mins, secs),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 52.sp,
                    letterSpacing = 2.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = modeLabel,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.88f),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "من $totalMinutes د • ${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = accentColor.copy(alpha = 0.95f),
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun FocusStatMiniCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
