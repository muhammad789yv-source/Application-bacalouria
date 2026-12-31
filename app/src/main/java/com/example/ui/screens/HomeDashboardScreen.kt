package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AchievementBadge
import com.example.data.BaccalaureateDefaults
import com.example.data.BacklogLesson
import com.example.data.LessonPriority
import com.example.data.LessonStatus
import com.example.data.LiveAppConfig
import com.example.data.ScheduleItem
import com.example.data.ScheduleStatus
import com.example.data.StudySession
import com.example.data.StudyStats
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AquaAmbientBackdrop
import com.example.ui.components.AquaGlassCard
import com.example.ui.components.AquaGlassIconBox
import com.example.ui.components.AquaHeroWaveOverlay
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.DeveloperSponsorCard
import com.example.ui.components.HomeTasbeehQuickCard
import com.example.ui.components.LiveCloudBadge
import com.example.ui.components.rememberAquaGlassColors
import androidx.compose.ui.text.style.TextAlign
import com.example.utils.SavedItemsStore
import com.example.utils.currentEpochDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max

@Composable
fun HomeDashboardScreen(
    profileState: UiState<UserProfile?>,
    lessonsState: UiState<List<BacklogLesson>>,
    schedulesState: UiState<List<ScheduleItem>>,
    liveConfigState: UiState<LiveAppConfig>,
    sessionsState: UiState<List<StudySession>> = UiState.Success(emptyList()),
    hasUsedAi: Boolean = false,
    dailyAdviceState: UiState<String>? = null,
    isPrimaryOwner: Boolean = false,
    onRefreshDailyAdvice: () -> Unit = {},
    onGoToBacklog: () -> Unit,
    onGoToSchedule: () -> Unit,
    onGoToForum: () -> Unit = {},
    onGoToCompetitions: () -> Unit = {},
    onOpenLiveArena: () -> Unit = {},
    onGoToLibrary: () -> Unit = {},
    onGoToVideos: () -> Unit = {},
    onOpenExams: () -> Unit = {},
    onGoToWhiteboard: () -> Unit = {},
    onGoToSavedItems: () -> Unit = {},
    onGoToAiTutor: () -> Unit,
    onGoToFocus: () -> Unit,
    onGoToControlPanel: () -> Unit,
    onGoToSettings: () -> Unit = {},
    onGoToNotifications: () -> Unit = {},
    unreadNotificationsCount: Int = 0,
    onGoToSupport: () -> Unit = {},
    unreadSupportCount: Int = 0,
    onGoToAnnouncements: () -> Unit = {},
    unreadAnnouncementsCount: Int = 0,
    latestAnnouncementPreview: String? = null,
    onGoToUser: () -> Unit = {},
    onStartFocusForLesson: (BacklogLesson) -> Unit = {},
    onAskAiAboutLesson: (BacklogLesson) -> Unit = {},
) {
    val aqua = rememberAquaGlassColors()
    val context = LocalContext.current

    val profile = (profileState as? UiState.Success)?.data
    val lessons = (lessonsState as? UiState.Success)?.data.orEmpty()
    val schedules = (schedulesState as? UiState.Success)?.data.orEmpty()
    val liveConfig = (liveConfigState as? UiState.Success)?.data ?: LiveAppConfig()

    var savedItemsCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        savedItemsCount = withContext(Dispatchers.IO) { SavedItemsStore.load(context).size }
    }

    val totalLessons = lessons.size
    val completedLessons = lessons.count { it.statusEnum == LessonStatus.COMPLETED }
    val pendingLessons = lessons.count { it.statusEnum != LessonStatus.COMPLETED }
    val highPriorityPending = lessons.count { it.statusEnum != LessonStatus.COMPLETED && it.priorityEnum == LessonPriority.HIGH }
    val pendingMinutes = lessons.filter { it.statusEnum != LessonStatus.COMPLETED }.sumOf { it.estimatedMinutes }
    val completionFraction = if (totalLessons == 0) 0f else completedLessons.toFloat() / totalLessons.toFloat()

    val todayEpoch = currentEpochDay()
    val examDaysLeft = if ((profile?.examDateEpochDays ?: 0L) > 0L) {
        max(0L, (profile?.examDateEpochDays ?: todayEpoch) - todayEpoch)
    } else {
        150L
    }

    val dailyGoalMinutes = max(30L, profile?.dailyGoalMinutes ?: 180L)
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val hasSessionsData = sessions.isNotEmpty()
    val todayFocusMinutes = remember(sessions, todayEpoch) {
        StudyStats.minutesOnDay(sessions, todayEpoch)
    }
    val weeklyFocusDays = remember(sessions, todayEpoch) {
        StudyStats.lastDaysMinutes(sessions, days = 7, todayEpoch = todayEpoch)
    }
    val totalFocusMinutes = profile?.totalStudyMinutes ?: sessions.sumOf { it.durationMinutes }
    val goalProgress = (todayFocusMinutes.toFloat() / dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)
    val requiredPerDayMinutes = pendingMinutes.toDouble() / max(1L, examDaysLeft).toDouble()
    val pressureRatio = (requiredPerDayMinutes / dailyGoalMinutes.toDouble()).toFloat()

    val (pressureLabel, pressureColor, pressureAdvice) = when {
        pendingLessons == 0 -> Triple("ممتاز", aqua.accentMint, "صفّرت المتراكم — استمر في المراجعة الهادئة والاختبارات السريعة.")
        pressureRatio <= 0.45f && highPriorityPending <= 2 -> Triple("مريح", aqua.accentMint, "تحتاج نحو ${max(1, requiredPerDayMinutes.toInt())} د/يوم لإنهاء المتراكم بأمان.")
        pressureRatio <= 0.85f && highPriorityPending <= 4 -> Triple("متوسط", aqua.accentGold, "ركّز اليوم على الدروس ذات الأولوية القصوى في جدولك.")
        else -> Triple("ضغط عالٍ", aqua.accentCoral, "جرّب توليد خطة إنقاذ فورية من المعلم الذكي.")
    }

    val doneScheduleCount = schedules.count { it.statusEnum == ScheduleStatus.DONE }

    val badges = listOf(
        AchievementBadge("first_step", "بداية قوية", "أول درس", completedLessons >= 1),
        AchievementBadge("focus_hero", "بطل التركيز", "60 دقيقة", totalFocusMinutes >= 60L),
        AchievementBadge("planner", "منظم الوقت", "3 حصص", schedules.size >= 3),
        AchievementBadge("ai_scholar", "باحث ذكي", "جرّب AI", hasUsedAi),
        AchievementBadge("conqueror", "قاهر المتراكم", "إنجاز 50%", totalLessons > 0 && completionFraction >= 0.5f),
    )

    val subjectBreakdown = lessons
        .groupBy { it.subject }
        .map { (subject, list) ->
            val done = list.count { it.statusEnum == LessonStatus.COMPLETED }
            Triple(subject, done, list.size)
        }
        .sortedByDescending { it.third - it.second }
        .take(5)

    val nextPriorityLesson = lessons
        .filter { it.statusEnum != LessonStatus.COMPLETED }
        .minWithOrNull(
            compareBy<BacklogLesson>(
                {
                    when (it.priorityEnum) {
                        LessonPriority.HIGH -> 0
                        LessonPriority.MEDIUM -> 1
                        LessonPriority.LOW -> 2
                    }
                },
                { it.estimatedMinutes },
            ),
        )

    AquaAmbientBackdrop(
        colors = aqua,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Showpiece Aquatic Liquid-Ocean Hero Deck + Overlapping Frosted Glass Quick Dock
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .shadow(
                                elevation = 18.dp,
                                shape = RoundedCornerShape(32.dp),
                                ambientColor = Color(0xFF0284C7).copy(alpha = 0.28f),
                                spotColor = Color(0xFF0C4A6E).copy(alpha = 0.32f),
                            )
                            .clip(RoundedCornerShape(32.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = if (aqua.isDark) {
                                        listOf(Color(0xFF05243A), Color(0xFF073B57), Color(0xFF0A4D5A))
                                    } else {
                                        listOf(Color(0xFF063759), Color(0xFF026AA2), Color(0xFF0D9488))
                                    },
                                ),
                            )
                            .border(
                                width = 1.2.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.48f),
                                        Color(0xFF7DD3FC).copy(alpha = 0.14f),
                                        Color.White.copy(alpha = 0.24f),
                                    ),
                                ),
                                shape = RoundedCornerShape(32.dp),
                            ),
                    ) {
                        // Animated caustic waves inside the hero ocean deck
                        AquaHeroWaveOverlay(modifier = Modifier.matchParentSize())

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 50.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            // Top Bar: Profile + Cloud Badge + Frosted Actions
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(onClick = onGoToUser)
                                        .padding(end = 6.dp, top = 2.dp, bottom = 2.dp)
                                        .testTag("home_user_avatar_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.18f))
                                            .border(1.8.dp, Color(0xFF7DD3FC), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AuthorAvatarCircle(
                                            name = profile?.displayName ?: "طالب",
                                            size = 38.dp,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "أهلاً، ${profile?.displayName ?: "طالب البكالوريا"}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = if (isPrimaryOwner) "المالك الأساسي" else (profile?.studentTrack ?: "علمي علوم"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFBAE6FD),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            LiveCloudBadge(
                                                configVersion = liveConfig.configVersion,
                                                onDarkSurface = true,
                                                modifier = Modifier
                                                    .clickable(onClick = onGoToControlPanel)
                                                    .testTag("live_cloud_badge"),
                                            )
                                        }
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AquaTopIconButton(
                                        icon = Icons.Filled.Notifications,
                                        contentDescription = "إشعارات المهام اليومية",
                                        badgeCount = unreadNotificationsCount,
                                        onClick = onGoToNotifications,
                                        testTag = "home_notifications_button",
                                    )
                                    AquaTopIconButton(
                                        icon = Icons.Filled.Settings,
                                        contentDescription = "إعدادات التطبيق والأذونات",
                                        onClick = onGoToSettings,
                                        testTag = "home_settings_button",
                                    )
                                }
                            }

                            // Centerpiece Metrics + Glowing Mastery Gauge
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Color.White.copy(alpha = 0.16f),
                                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f)),
                                        ) {
                                            Text(
                                                text = "متبقي $examDaysLeft يوم",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = pressureColor.copy(alpha = 0.26f),
                                            border = BorderStroke(0.8.dp, pressureColor.copy(alpha = 0.55f)),
                                        ) {
                                            Text(
                                                text = pressureLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            )
                                        }
                                    }

                                    Text(
                                        text = if (pendingLessons == 0 && totalLessons > 0) {
                                            "أتممت كل دروسك"
                                        } else {
                                            "$pendingLessons دروس متبقية"
                                        },
                                        style = MaterialTheme.typography.headlineLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                    )

                                    Text(
                                        text = if (pendingMinutes > 0) {
                                            "نحو ${pendingMinutes / 60} س ${pendingMinutes % 60} د لإنهائها بتركيز"
                                        } else {
                                            "أضف دروسك المتراكمة أو ابدأ جلسة تركيز الآن"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.86f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Spacer(Modifier.width(10.dp))

                                AquaMasteryGauge(
                                    progress = completionFraction,
                                    size = 112.dp,
                                )
                            }
                        }
                    }

                    // Overlapping Frosted Liquid-Glass Quick Dock
                    AquaGlassCard(
                        colors = aqua,
                        strong = true,
                        shape = RoundedCornerShape(26.dp),
                        elevation = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .offset(y = (-36).dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            AquaDockPod(
                                icon = Icons.Filled.AddTask,
                                label = "المتراكم",
                                accent = aqua.accentOcean,
                                aqua = aqua,
                                onClick = onGoToBacklog,
                                modifier = Modifier.weight(1f).testTag("quick_add_backlog"),
                            )
                            AquaDockPod(
                                icon = Icons.Filled.Schedule,
                                label = "الجدول",
                                accent = aqua.accentAqua,
                                aqua = aqua,
                                onClick = onGoToSchedule,
                                modifier = Modifier.weight(1f).testTag("quick_schedule"),
                            )
                            if (liveConfig.aiTutorEnabled) {
                                AquaDockPod(
                                    icon = Icons.Filled.AutoAwesome,
                                    label = "المعلم AI",
                                    accent = aqua.accentViolet,
                                    aqua = aqua,
                                    onClick = onGoToAiTutor,
                                    modifier = Modifier.weight(1f).testTag("quick_ai_tutor"),
                                )
                            }
                            if (liveConfig.pomodoroEnabled) {
                                AquaDockPod(
                                    icon = Icons.Filled.Timer,
                                    label = "التركيز",
                                    accent = aqua.accentDeep,
                                    aqua = aqua,
                                    onClick = onGoToFocus,
                                    modifier = Modifier.weight(1f).testTag("quick_focus_timer"),
                                )
                            }
                        }
                    }
                }
            }

            // Dual Spotlight Pulse Row: Announcements Channel + Direct Support
            item(key = "home_spotlight_pulse") {
                AquaSpotlightPulseRow(
                    aqua = aqua,
                    unreadAnnouncementsCount = unreadAnnouncementsCount,
                    latestAnnouncementPreview = latestAnnouncementPreview,
                    unreadSupportCount = unreadSupportCount,
                    onGoToAnnouncements = onGoToAnnouncements,
                    onGoToSupport = onGoToSupport,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .offset(y = (-20).dp),
                )
            }

            // Maintenance Banner
            item {
                AnimatedVisibility(visible = liveConfig.maintenanceMode) {
                    AquaGlassCard(
                        colors = aqua,
                        tintColor = aqua.accentCoral.copy(alpha = if (aqua.isDark) 0.25f else 0.14f),
                        rimColorOverride = aqua.accentCoral,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = aqua.accentCoral)
                            Text(
                                text = "وضع الصيانة مفعّل حالياً من لوحة التحكم.",
                                style = MaterialTheme.typography.bodySmall,
                                color = aqua.inkPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Smart Next Priority Focus Card
            if (nextPriorityLesson != null) {
                item {
                    val accentColor = BaccalaureateDefaults.subjectColor(nextPriorityLesson.subject)
                    AquaGlassCard(
                        colors = aqua,
                        strong = true,
                        shape = RoundedCornerShape(26.dp),
                        rimColorOverride = accentColor.copy(alpha = 0.55f),
                        elevation = 10.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("home_next_priority_card"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            accentColor.copy(alpha = if (aqua.isDark) 0.16f else 0.08f),
                                            Color.Transparent,
                                        ),
                                    ),
                                )
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = accentColor.copy(alpha = if (aqua.isDark) 0.28f else 0.14f),
                                ) {
                                    Text(
                                        text = "خطوتك الآن • ${nextPriorityLesson.subject}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentColor,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = aqua.glassFillSubtle,
                                    border = BorderStroke(0.8.dp, aqua.hairline),
                                ) {
                                    Text(
                                        text = "${nextPriorityLesson.estimatedMinutes} دقيقة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = aqua.inkSecondary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            Text(
                                text = nextPriorityLesson.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = aqua.inkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    onClick = { onStartFocusForLesson(nextPriorityLesson) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.horizontalGradient(listOf(aqua.accentOcean, aqua.accentAqua)),
                                        )
                                        .testTag("home_start_priority_focus"),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "ابدأ التركيز",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                    }
                                }

                                if (liveConfig.aiTutorEnabled) {
                                    Surface(
                                        onClick = { onAskAiAboutLesson(nextPriorityLesson) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = aqua.glassFillSubtle,
                                        border = BorderStroke(1.dp, aqua.accentOcean.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("home_ask_ai_priority"),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = aqua.accentOcean, modifier = Modifier.size(17.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = "اشرح بالذكي",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = aqua.accentOcean,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bento Stats Mosaic
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AquaMetricGlassTile(
                            aqua = aqua,
                            icon = Icons.Filled.LocalFireDepartment,
                            value = "$todayFocusMinutes د",
                            label = "تركيز اليوم",
                            accent = aqua.accentOcean,
                            progress = goalProgress,
                            subtext = "الهدف: $dailyGoalMinutes د (${(goalProgress * 100).toInt()}%) • الكلي $totalFocusMinutes د",
                            modifier = Modifier.weight(1f),
                        )
                        AquaMetricGlassTile(
                            aqua = aqua,
                            icon = Icons.Filled.CheckCircle,
                            value = "$completedLessons / $totalLessons",
                            label = "دروس منجزة",
                            accent = aqua.accentAqua,
                            progress = completionFraction,
                            subtext = pressureLabel,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AquaMetricGlassTile(
                            aqua = aqua,
                            icon = Icons.Filled.WarningAmber,
                            value = "$highPriorityPending",
                            label = "أولوية قصوى",
                            accent = aqua.accentCoral,
                            modifier = Modifier.weight(1f),
                        )
                        AquaMetricGlassTile(
                            aqua = aqua,
                            icon = Icons.Filled.Schedule,
                            value = "$doneScheduleCount / ${schedules.size}",
                            label = "حصص الجدول",
                            accent = aqua.accentViolet,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    // Compact pressure whisper pill
                    AquaGlassCard(
                        colors = aqua,
                        shape = RoundedCornerShape(18.dp),
                        elevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = pressureColor, modifier = Modifier.size(19.dp))
                            Text(
                                text = pressureAdvice,
                                style = MaterialTheme.typography.labelMedium,
                                color = aqua.inkSecondary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 7-Day Real Study Activity Bar Chart
            item(key = "home_weekly_activity_chart") {
                val weekTotal = weeklyFocusDays.sumOf { it.second }
                val weekAvg = weekTotal / 7L
                val maxDayMinutes = (weeklyFocusDays.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(dailyGoalMinutes / 2L).coerceAtLeast(30L)
                val dayFmt = remember { SimpleDateFormat("EEE", Locale("ar")) }
                AquaGlassCard(
                    colors = aqua,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_weekly_chart_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "نشاط آخر 7 أيام",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = aqua.inkPrimary,
                                )
                                Text(
                                    text = if (hasSessionsData) {
                                        "الإجمالي $weekTotal د • المتوسط $weekAvg د/يوم"
                                    } else {
                                        "ابدأ جلسة تركيز ليظهر رسم نشاطك الأسبوعي"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = aqua.inkMuted,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = aqua.accentOcean.copy(alpha = 0.14f),
                            ) {
                                Text(
                                    text = if (todayFocusMinutes >= dailyGoalMinutes) "تم الهدف 🎉" else "${(goalProgress * 100).toInt()}% اليوم",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (todayFocusMinutes >= dailyGoalMinutes) aqua.accentMint else aqua.accentOcean,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            weeklyFocusDays.forEach { (epochDay, mins) ->
                                val isToday = epochDay == todayEpoch
                                val frac = (mins.toFloat() / maxDayMinutes.toFloat()).coerceIn(0f, 1f)
                                val dayLabel = remember(epochDay) {
                                    dayFmt.format(Date(TimeUnit.DAYS.toMillis(epochDay)))
                                        .replace("ال", "")
                                        .take(4)
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                ) {
                                    Text(
                                        text = if (mins > 0L) "$mins" else "·",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isToday) aqua.accentOcean else aqua.inkMuted,
                                        fontWeight = if (isToday || mins > 0L) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.7f)
                                            .height(62.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(aqua.inkMuted.copy(alpha = 0.10f)),
                                        contentAlignment = Alignment.BottomCenter,
                                    ) {
                                        if (mins > 0L) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height((62.dp * frac).coerceAtLeast(8.dp))
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        if (isToday) {
                                                            Brush.verticalGradient(listOf(aqua.accentAqua, aqua.accentOcean))
                                                        } else {
                                                            Brush.verticalGradient(
                                                                listOf(
                                                                    aqua.accentSky.copy(alpha = 0.75f),
                                                                    aqua.accentOcean.copy(alpha = 0.55f),
                                                                ),
                                                            )
                                                        },
                                                    ),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (isToday) "اليوم" else dayLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isToday) aqua.inkPrimary else aqua.inkMuted,
                                        fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Normal,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Primary Owner Shortcut (Clean sapphire glass pill)
            if (isPrimaryOwner) {
                item {
                    AquaGlassCard(
                        colors = aqua,
                        strong = true,
                        shape = RoundedCornerShape(24.dp),
                        rimColorOverride = aqua.accentGold.copy(alpha = 0.65f),
                        onClick = onGoToControlPanel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("home_owner_panel_card"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(aqua.accentGold.copy(alpha = 0.14f), Color.Transparent),
                                    ),
                                )
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AquaGlassIconBox(
                                icon = Icons.Filled.WorkspacePremium,
                                accent = aqua.accentGold,
                                size = 44.dp,
                                shape = CircleShape,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "مركز تحكم المالك الأساسي",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = aqua.inkPrimary,
                                )
                                Text(
                                    text = "إدارة الطلاب والكورسات والمحتوى والتحديثات",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = aqua.inkMuted,
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = null,
                                tint = aqua.accentGold,
                            )
                        }
                    }
                }
            }

            // Unified Aquatic Glass Learning Hub
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "مركز التعلم الذكي",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = aqua.inkPrimary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AquaHubGlassTile(
                            aqua = aqua,
                            title = "مكتبة PDF",
                            subtitle = "كتب وملازم بالأغلفة",
                            icon = Icons.Filled.MenuBook,
                            accent = aqua.accentOcean,
                            onClick = onGoToLibrary,
                            testTag = "home_library_banner",
                            modifier = Modifier.weight(1f),
                        )
                        AquaHubGlassTile(
                            aqua = aqua,
                            title = "الفيديوهات",
                            subtitle = "كورسات ومشغل مدمج",
                            icon = Icons.Filled.PlayCircle,
                            accent = aqua.accentCoral,
                            onClick = onGoToVideos,
                            testTag = "home_videos_banner",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Featured Interactive Teacher Whiteboard Glass Strip
                    AquaGlassCard(
                        colors = aqua,
                        strong = true,
                        shape = RoundedCornerShape(24.dp),
                        rimColorOverride = aqua.accentAqua.copy(alpha = 0.45f),
                        onClick = onGoToWhiteboard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_whiteboard_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            aqua.accentAqua.copy(alpha = if (aqua.isDark) 0.16f else 0.10f),
                                            Color.Transparent,
                                        ),
                                    ),
                                )
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AquaGlassIconBox(
                                icon = Icons.Filled.Draw,
                                accent = aqua.accentAqua,
                                size = 46.dp,
                                iconSize = 23.dp,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "السبورة التفاعلية",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = aqua.inkPrimary,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = aqua.accentCoral.copy(alpha = 0.18f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(aqua.accentCoral),
                                            )
                                            Text(
                                                text = "REC",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = aqua.accentCoral,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "اشرح وارسم وسجّل فيديو بالصوت مباشرة لهاتفك",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = aqua.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = null,
                                tint = aqua.accentAqua,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AquaHubGlassTile(
                            aqua = aqua,
                            title = "المنتدى",
                            subtitle = "غرف ونقاشات وملفات",
                            icon = Icons.Filled.Groups,
                            accent = aqua.accentDeep,
                            onClick = onGoToForum,
                            testTag = "home_forum_banner",
                            modifier = Modifier.weight(1f),
                        )
                        AquaHubGlassTile(
                            aqua = aqua,
                            title = "المسابقات",
                            subtitle = "تحديات ولوحة الشرف",
                            icon = Icons.Filled.EmojiEvents,
                            accent = aqua.accentGold,
                            onClick = onGoToCompetitions,
                            testTag = "home_competitions_banner",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Frosted Saved Items Card
                    AquaGlassCard(
                        colors = aqua,
                        shape = RoundedCornerShape(22.dp),
                        elevation = 4.dp,
                        onClick = onGoToSavedItems,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_saved_items_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AquaGlassIconBox(
                                icon = Icons.Filled.Bookmark,
                                accent = aqua.accentViolet,
                                size = 42.dp,
                                iconSize = 20.dp,
                                solidGradient = false,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "محفوظاتي",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = aqua.inkPrimary,
                                )
                                Text(
                                    text = if (savedItemsCount == 0) {
                                        "احفظ ملاحظة أو صورة أو تسجيل صوتي"
                                    } else {
                                        "$savedItemsCount عنصر محفوظ على جهازك"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = aqua.inkMuted,
                                )
                            }
                            Text(
                                text = "افتح",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = aqua.accentViolet,
                            )
                        }
                    }
                }
            }

            // AI Daily Coach Frosted Glass Panel
            if (liveConfig.aiTutorEnabled) {
                item {
                    AquaGlassCard(
                        colors = aqua,
                        strong = true,
                        shape = RoundedCornerShape(26.dp),
                        rimColorOverride = aqua.accentSky.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            aqua.accentOcean.copy(alpha = if (aqua.isDark) 0.20f else 0.10f),
                                            aqua.accentAqua.copy(alpha = if (aqua.isDark) 0.10f else 0.05f),
                                        ),
                                    ),
                                )
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AquaGlassIconBox(
                                        icon = Icons.Filled.Psychology,
                                        accent = aqua.accentOcean,
                                        size = 38.dp,
                                        iconSize = 20.dp,
                                        shape = CircleShape,
                                    )
                                    Column {
                                        Text(
                                            text = "مدرب اليوم الذكي",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = aqua.inkPrimary,
                                        )
                                        Text(
                                            text = "توجيه فوري مخصص لمستواك الحالي",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = aqua.inkMuted,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onRefreshDailyAdvice,
                                    enabled = dailyAdviceState !is UiState.Loading,
                                    modifier = Modifier.testTag("refresh_daily_advice_button"),
                                ) {
                                    if (dailyAdviceState is UiState.Loading) {
                                        CircularProgressIndicator(
                                            color = aqua.accentOcean,
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = "توليد نصيحة ذكية",
                                            tint = aqua.accentOcean,
                                        )
                                    }
                                }
                            }
                            when (dailyAdviceState) {
                                is UiState.Success -> Text(
                                    text = dailyAdviceState.data,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = aqua.inkPrimary,
                                )
                                is UiState.Error -> Text(
                                    text = dailyAdviceState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = aqua.accentCoral,
                                )
                                UiState.Loading -> Text(
                                    text = "جاري تحليل دروسك المتراكمة وتحضير أفضل خطوة لليوم...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = aqua.inkSecondary,
                                )
                                null -> Text(
                                    text = "اضغط زر التحديث للحصول على نصيحة عملية فورية تناسب متراكمك وأيام الامتحان.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = aqua.inkSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // Subject Mastery Glass Visualization
            item {
                AquaGlassCard(
                    colors = aqua,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "نسبة إنجاز المواد",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = aqua.inkPrimary,
                        )
                        if (lessonsState is UiState.Loading) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = aqua.accentOcean,
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 2.dp,
                                )
                            }
                        } else if (subjectBreakdown.isEmpty()) {
                            Text(
                                text = "أضف أول درس متراكم لتظهر نسب الإنجاز لكل مادة تلقائياً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = aqua.inkMuted,
                            )
                        } else {
                            subjectBreakdown.forEach { (subject, done, total) ->
                                val progress = if (total == 0) 0f else done.toFloat() / total.toFloat()
                                val barColor = BaccalaureateDefaults.subjectColor(subject)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = subject,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = aqua.inkPrimary,
                                        )
                                        Text(
                                            text = "$done / $total (${(progress * 100).toInt()}%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = barColor,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    AquaProgressCapsule(
                                        progress = progress,
                                        startColor = barColor,
                                        endColor = aqua.accentSky,
                                        trackColor = barColor.copy(alpha = 0.14f),
                                        height = 8.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Frosted Achievement Badges Shelf
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = aqua.accentGold,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "أوسمة التفوق (${badges.count { it.unlocked }}/${badges.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = aqua.inkPrimary,
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(badges, key = { it.id }) { badge ->
                            AquaGlassCard(
                                colors = aqua,
                                shape = RoundedCornerShape(20.dp),
                                strong = badge.unlocked,
                                rimColorOverride = if (badge.unlocked) aqua.accentGold.copy(alpha = 0.6f) else null,
                                elevation = if (badge.unlocked) 6.dp else 1.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (badge.unlocked) {
                                                    aqua.accentGold.copy(alpha = 0.20f)
                                                } else {
                                                    aqua.inkMuted.copy(alpha = 0.12f)
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.EmojiEvents,
                                            contentDescription = badge.title,
                                            tint = if (badge.unlocked) aqua.accentGold else aqua.inkMuted.copy(alpha = 0.45f),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = badge.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (badge.unlocked) aqua.inkPrimary else aqua.inkMuted,
                                        )
                                        Text(
                                            text = badge.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = aqua.inkMuted,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Exams (MCQ & Essay) Entry Glass Card (replaces daily quote)
            item(key = "home_exams_section") {
                AquaGlassCard(
                    colors = aqua,
                    shape = RoundedCornerShape(24.dp),
                    elevation = 5.dp,
                    rimColorOverride = Color(0xFF6366F1).copy(alpha = 0.42f),
                    onClick = onOpenExams,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_exams_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF4F46E5).copy(alpha = 0.14f),
                                        Color(0xFF0EA5E9).copy(alpha = 0.08f),
                                        Color.Transparent,
                                    ),
                                ),
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AquaGlassIconBox(
                            icon = Icons.Filled.Quiz,
                            accent = Color(0xFF4F46E5),
                            size = 46.dp,
                            iconSize = 23.dp,
                            shape = RoundedCornerShape(15.dp),
                            solidGradient = true,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "الامتحانات • اختياري ومقالي",
                                style = MaterialTheme.typography.titleSmall,
                                color = aqua.inkPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "امتحانات شاملة ومربوطة بالكورسات مع تصحيح يدوي وبالذكاء الاصطناعي",
                                style = MaterialTheme.typography.labelSmall,
                                color = aqua.inkMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF4F46E5).copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = "ابدأ",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF4F46E5),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // Remote Live Banner
            if (liveConfig.bannerMessage.isNotBlank()) {
                item {
                    AquaGlassCard(
                        colors = aqua,
                        shape = RoundedCornerShape(22.dp),
                        rimColorOverride = aqua.accentAqua.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AquaGlassIconBox(
                                icon = Icons.Filled.Campaign,
                                accent = aqua.accentAqua,
                                size = 38.dp,
                                iconSize = 19.dp,
                                shape = CircleShape,
                                solidGradient = false,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = liveConfig.bannerTitle.ifBlank { "إشعار مباشر" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = aqua.inkPrimary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = liveConfig.bannerMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = aqua.inkSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // Featured Al-Abaqira Live Voice Arena Banner
            item(key = "home_live_arena_banner") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(92.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenLiveArena)
                        .testTag("home_open_live_arena_card"),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.2.dp, Color(0xFFFBBF24).copy(alpha = 0.7f)),
                    shadowElevation = 4.dp,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.bg_abaqira_arena_1798540499448),
                            contentDescription = "حلبة العباقرة المباشرة",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xDD060C1D), Color(0xAA0C1A3B), Color(0x55060C1D)),
                                    ),
                                ),
                        )
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFFBBF24),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = Color(0xFF061021), modifier = Modifier.size(23.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("حلبة العباقرة المباشرة", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Black)
                                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFEF4444)) {
                                        Text("LIVE", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                }
                                Text(
                                    "تحدي طرفين بالصوت المباشر والمؤقت والتحليل",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFDE68A),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = Color(0xFFFDE68A))
                        }
                    }
                }
            }

            // Interactive Digital Tasbeeh & Daily Adhkar
            item(key = "home_tasbeeh_quick_card") {
                HomeTasbeehQuickCard(
                    colors = aqua,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // Developer Sponsor Card
            item {
                DeveloperSponsorCard(modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}
