package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BacklogLesson
import com.example.data.CampProgressSnapshot
import com.example.data.CampSchedule
import com.example.data.CampSlot
import com.example.data.CampStore
import com.example.data.LessonStatus
import com.example.data.StudySession
import com.example.data.StudyVideo
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Adaptive Study Camp ("المعسكر") screen matching the clean teal-accented layout:
 * - Two-column canonical tablet layout (>= 840.dp) and vertical stacked phone layout.
 * - Real live countdown ring tied to the actual Egyptian camp schedule.
 * - Real streak, weekly league, bookings, and round check-ins saved per user (no fake counts).
 */
@Composable
fun CampScreen(
    currentUserId: String,
    userTrack: String,
    backlogLessons: List<BacklogLesson>,
    sessions: List<StudySession>,
    latestVideo: StudyVideo?,
    onOpenExams: () -> Unit,
    onOpenFocus: (subject: String, title: String) -> Unit,
    onOpenBacklog: () -> Unit,
    onOpenVideos: () -> Unit,
    onOpenLibrary: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) { CampStore.get(context) }
    var progress by remember(currentUserId) { mutableStateOf(store.load(currentUserId)) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val live = remember(nowMillis / 1000L) { CampSchedule.computeLiveState(nowMillis) }
    val pendingLesson = remember(backlogLessons) {
        backlogLessons.firstOrNull { it.statusEnum != LessonStatus.COMPLETED }
    }
    val totalFocusMinsToday = remember(sessions, nowMillis / 60_000L) {
        val todayKey = CampSchedule.dateKey(nowMillis)
        sessions.filter { s ->
            val ts = s.createdAt?.toDate()?.time ?: return@filter false
            CampSchedule.dateKey(ts) == todayKey
        }.sumOf { it.durationMinutes }
    }

    val showCheckInPrompt = live.promptRoundCamp != null &&
        live.promptRoundKey.isNotBlank() &&
        live.promptRoundKey !in progress.completedRoundKeys &&
        live.promptRoundKey !in progress.dismissedRoundKeys

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val isWide = maxWidth >= 840.dp
        val maxContentWidth = if (isWide) 1180.dp else 680.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = maxContentWidth)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header row: المعسكر + زر الامتحانات
            item(key = "camp_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "المعسكر",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    OutlinedButton(
                        onClick = onOpenExams,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("camp_open_exams_button"),
                    ) {
                        Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("الامتحانات", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (isWide) {
                item(key = "camp_wide_layout") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        // Primary column: Active Camp Hero + Round Check-in + Plan
                        Column(
                            modifier = Modifier.weight(1.35f),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            CampHeroCard(
                                live = live,
                                todayRounds = progress.todayRounds,
                                totalFocusMinsToday = totalFocusMinsToday,
                                onContinue = {
                                    onOpenFocus(
                                        pendingLesson?.subject.orEmpty(),
                                        live.activeCamp?.title ?: "جولة معسكر",
                                    )
                                },
                            )
                            AnimatedVisibility(visible = showCheckInPrompt, enter = fadeIn(), exit = fadeOut()) {
                                CampRoundCheckInCard(
                                    campTitle = live.promptRoundCamp?.title.orEmpty(),
                                    roundIndex = live.promptRoundIndex,
                                    onDone = {
                                        progress = store.markRoundCompleted(currentUserId, live.promptRoundKey)
                                        onNotify("عاش يا بطل! اتسجّلت الجولة في سلسلتك ودوري الأسبوع 🔥")
                                    },
                                    onSkip = {
                                        progress = store.dismissRoundPrompt(currentUserId, live.promptRoundKey)
                                    },
                                )
                            }
                            CampPlanSection(
                                userTrack = userTrack,
                                pendingLesson = pendingLesson,
                                latestVideo = latestVideo,
                                onOpenBacklog = onOpenBacklog,
                                onOpenVideos = onOpenVideos,
                                onOpenExams = onOpenExams,
                                onOpenLibrary = onOpenLibrary,
                            )
                        }

                        // Secondary column: Latest Lecture + Upcoming Camps + Streak & League
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (latestVideo != null) {
                                CampNewLectureCard(
                                    video = latestVideo,
                                    onOpen = onOpenVideos,
                                )
                            }
                            CampUpcomingSection(
                                upcoming = live.upcomingCamps,
                                bookedIds = progress.bookedCampIds,
                                onToggleBook = { camp ->
                                    val wasBooked = camp.id in progress.bookedCampIds
                                    progress = store.toggleBooking(currentUserId, camp.id)
                                    onNotify(
                                        if (wasBooked) "تم إلغاء حجز ${camp.title}"
                                        else "تم حجز ${camp.title} ✓ بالتوفيق!",
                                    )
                                },
                            )
                            CampStreakLeagueCard(progress = progress)
                        }
                    }
                }
            } else {
                // Compact phone vertical stack
                item(key = "camp_hero") {
                    CampHeroCard(
                        live = live,
                        todayRounds = progress.todayRounds,
                        totalFocusMinsToday = totalFocusMinsToday,
                        onContinue = {
                            onOpenFocus(
                                pendingLesson?.subject.orEmpty(),
                                live.activeCamp?.title ?: "جولة معسكر",
                            )
                        },
                    )
                }
                if (showCheckInPrompt) {
                    item(key = "camp_checkin") {
                        CampRoundCheckInCard(
                            campTitle = live.promptRoundCamp?.title.orEmpty(),
                            roundIndex = live.promptRoundIndex,
                            onDone = {
                                progress = store.markRoundCompleted(currentUserId, live.promptRoundKey)
                                onNotify("عاش يا بطل! اتسجّلت الجولة في سلسلتك ودوري الأسبوع 🔥")
                            },
                            onSkip = {
                                progress = store.dismissRoundPrompt(currentUserId, live.promptRoundKey)
                            },
                        )
                    }
                }
                item(key = "camp_plan") {
                    CampPlanSection(
                        userTrack = userTrack,
                        pendingLesson = pendingLesson,
                        latestVideo = latestVideo,
                        onOpenBacklog = onOpenBacklog,
                        onOpenVideos = onOpenVideos,
                        onOpenExams = onOpenExams,
                        onOpenLibrary = onOpenLibrary,
                    )
                }
                if (latestVideo != null) {
                    item(key = "camp_latest_lecture") {
                        CampNewLectureCard(
                            video = latestVideo,
                            onOpen = onOpenVideos,
                        )
                    }
                }
                item(key = "camp_upcoming") {
                    CampUpcomingSection(
                        upcoming = live.upcomingCamps,
                        bookedIds = progress.bookedCampIds,
                        onToggleBook = { camp ->
                            val wasBooked = camp.id in progress.bookedCampIds
                            progress = store.toggleBooking(currentUserId, camp.id)
                            onNotify(
                                if (wasBooked) "تم إلغاء حجز ${camp.title}"
                                else "تم حجز ${camp.title} ✓ بالتوفيق!",
                            )
                        },
                    )
                }
                item(key = "camp_streak") {
                    CampStreakLeagueCard(progress = progress)
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun CampHeroCard(
    live: CampSchedule.LiveCampState,
    todayRounds: Int,
    totalFocusMinsToday: Long,
    onContinue: () -> Unit,
) {
    val active = live.activeCamp
    val primary = MaterialTheme.colorScheme.primary
    val containerTint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)

    val countdownText = remember(live.secondsLeftInRound, live.minutesUntilNextCamp, active != null) {
        if (active != null) {
            val m = live.secondsLeftInRound / 60
            val s = live.secondsLeftInRound % 60
            String.format(Locale.US, "%02d:%02d", m, s)
        } else {
            val h = live.minutesUntilNextCamp / 60
            val m = live.minutesUntilNextCamp % 60
            if (h > 0) String.format(Locale.US, "%d:%02d", h, m) else "${m}د"
        }
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerTint,
        border = BorderStroke(1.5.dp, primary.copy(alpha = 0.38f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (active != null) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                    ) {
                        Text(
                            text = if (active != null) "شغّال دلوقتي" else "استراحة بين المعسكرات",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (active != null) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                    Text(
                        text = active?.title ?: live.nextCampLabel.substringBefore(" •").ifBlank { "المعسكر القادم" },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (active != null) {
                            "الجولة ${live.currentRoundIndex} من ${active.roundCount}"
                        } else {
                            "يبدأ خلال ${live.minutesUntilNextCamp} دقيقة"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "أنجزت $todayRounds جولات • $totalFocusMinsToday دقيقة النهاردة",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Live circular countdown ring
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(104.dp),
                ) {
                    val trackColor = primary.copy(alpha = 0.16f)
                    val sweep = if (active != null) live.roundFractionDone * 360f else 45f
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 10.dp.toPx()
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = primary,
                            startAngle = -90f,
                            sweepAngle = sweep.coerceIn(8f, 360f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                    Text(
                        text = countdownText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 20.sp,
                    )
                }
            }

            // 4-slot round timeline
            if (active != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    active.roundLabelsAr.forEachIndexed { idx, label ->
                        val roundNum = idx + 1
                        val isPast = roundNum < live.currentRoundIndex
                        val isCurrent = roundNum == live.currentRoundIndex
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        when {
                                            isPast -> primary
                                            isCurrent -> primary.copy(alpha = 0.5f)
                                            else -> primary.copy(alpha = 0.16f)
                                        },
                                    ),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                color = if (isCurrent) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onContinue,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("camp_continue_button"),
            ) {
                Text(
                    text = if (active != null) "كمّل المعسكر" else "ابدأ جلسة تركيز دلوقتي",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun CampRoundCheckInCard(
    campTitle: String,
    roundIndex: Int,
    onDone: () -> Unit,
    onSkip: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "الجولة $roundIndex من $campTitle",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "ذاكرتها من كتابك أو برّه التطبيق؟",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onDone,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("camp_round_done_yes"),
                ) {
                    Text("أيوه، خلّصتها", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onSkip,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("camp_round_done_no"),
                ) {
                    Text("لأ")
                }
            }
        }
    }
}

@Composable
private fun CampPlanSection(
    userTrack: String,
    pendingLesson: BacklogLesson?,
    latestVideo: StudyVideo?,
    onOpenBacklog: () -> Unit,
    onOpenVideos: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenLibrary: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "خطة معسكرك",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
        )
        Text(
            text = if (userTrack.isNotBlank()) "اتجهّزت لوحدها على قد شعبتك ($userTrack)" else "اتجهّزت لوحدها من مهامك وموادك",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        CampPlanRow(
            index = 1,
            title = pendingLesson?.title ?: latestVideo?.title ?: "اختار درسك الجاي",
            subtitle = when {
                pendingLesson != null -> "${pendingLesson.subject} • ${pendingLesson.estimatedMinutes} دقيقة متبقية"
                latestVideo != null -> "${latestVideo.subject} • محاضرة جاهزة للمشاهدة"
                else -> "افتح المتراكم أو الفيديوهات لإضافة مهمة للمعسكر"
            },
            badgeText = if (pendingLesson == null && latestVideo != null) "كورس" else null,
            onClick = if (pendingLesson != null) onOpenBacklog else onOpenVideos,
            testTag = "camp_plan_step_1",
        )
        CampPlanRow(
            index = 2,
            title = "تسخين: 10 أسئلة",
            subtitle = "من امتحانات وموادك، بالإجابة والتصحيح الفوري",
            badgeText = null,
            onClick = onOpenExams,
            testTag = "camp_plan_step_2",
        )
        CampPlanRow(
            index = 3,
            title = "ذاكر من كتابك",
            subtitle = "افتح المكتبة أو راجع ملخصاتك بهدوء وتركيز",
            badgeText = null,
            onClick = onOpenLibrary,
            testTag = "camp_plan_step_3",
        )
    }
}

@Composable
private fun CampPlanRow(
    index: Int,
    title: String,
    subtitle: String,
    badgeText: String?,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$index",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CampNewLectureCard(
    video: StudyVideo,
    onOpen: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "محاضرة جديدة نزلت",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOf(video.subject, video.durationLabel).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onOpen,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("شاهد")
                }
            }
        }
    }
}

@Composable
private fun CampUpcomingSection(
    upcoming: List<Pair<CampSlot, String>>,
    bookedIds: Set<String>,
    onToggleBook: (CampSlot) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "المعسكرات الجاية، بتقوم لوحدها",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                upcoming.forEachIndexed { idx, (camp, timeLabel) ->
                    val isBooked = camp.id in bookedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = when {
                                camp.isNight -> Icons.Filled.DarkMode
                                camp.isDawn -> Icons.Filled.WbTwilight
                                else -> Icons.Filled.WbSunny
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = camp.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = timeLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isBooked) {
                            Button(
                                onClick = { onToggleBook(camp) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("camp_book_${camp.id}"),
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("محجوز", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onToggleBook(camp) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 18.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("camp_book_${camp.id}"),
                            ) {
                                Text("احجز", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (idx != upcoming.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .height(0.75.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CampStreakLeagueCard(progress: CampProgressSnapshot) {
    val (leagueName, target) = CampSchedule.leagueTitle(progress.weekRounds)
    val ratio = (progress.weekRounds.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "السلسلة ودوري الأسبوع",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (progress.streakDays > 0) "سلسلتك: ${progress.streakDays} أيام متتالية" else "سلسلتك",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (progress.streakDays > 0) {
                                "$leagueName • ${progress.weekRounds} جولات هذا الأسبوع"
                            } else {
                                "خلّص جولة واحدة النهاردة وابدأها"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = if (progress.weekRounds >= target) Icons.Filled.CheckCircle else Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                )
                Text(
                    text = "تقدمك نحو المستوى التالي: ${progress.weekRounds} / $target جولة",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
