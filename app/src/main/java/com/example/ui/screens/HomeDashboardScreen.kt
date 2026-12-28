package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AchievementBadge
import com.example.data.BaccalaureateDefaults
import com.example.data.BacklogLesson
import com.example.data.LessonPriority
import com.example.data.LessonStatus
import com.example.data.LiveAppConfig
import com.example.data.ScheduleItem
import com.example.data.ScheduleStatus
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.DeveloperSponsorCard
import com.example.ui.components.LiveCloudBadge
import com.example.ui.components.ProgressRing
import com.example.ui.theme.HeroAccentGlow
import com.example.ui.theme.HeroGoldRing
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.ui.theme.PriorityHigh
import com.example.ui.theme.PriorityHighBg
import com.example.ui.theme.PriorityLow
import com.example.ui.theme.PriorityLowBg
import com.example.ui.theme.PriorityMedium
import com.example.ui.theme.PriorityMediumBg
import com.example.utils.currentEpochDay
import kotlin.math.max

@Composable
fun HomeDashboardScreen(
    profileState: UiState<UserProfile?>,
    lessonsState: UiState<List<BacklogLesson>>,
    schedulesState: UiState<List<ScheduleItem>>,
    liveConfigState: UiState<LiveAppConfig>,
    hasUsedAi: Boolean = false,
    dailyAdviceState: UiState<String>? = null,
    isPrimaryOwner: Boolean = false,
    onRefreshDailyAdvice: () -> Unit = {},
    onGoToBacklog: () -> Unit,
    onGoToSchedule: () -> Unit,
    onGoToForum: () -> Unit = {},
    onGoToCompetitions: () -> Unit = {},
    onGoToLibrary: () -> Unit = {},
    onGoToVideos: () -> Unit = {},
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
    val profile = (profileState as? UiState.Success)?.data
    val lessons = (lessonsState as? UiState.Success)?.data.orEmpty()
    val schedules = (schedulesState as? UiState.Success)?.data.orEmpty()
    val liveConfig = (liveConfigState as? UiState.Success)?.data ?: LiveAppConfig()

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
    val totalFocusMinutes = profile?.totalStudyMinutes ?: 0L
    val goalProgress = (totalFocusMinutes.toFloat() / dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)
    val requiredPerDayMinutes = pendingMinutes.toDouble() / max(1L, examDaysLeft).toDouble()
    val pressureRatio = (requiredPerDayMinutes / dailyGoalMinutes.toDouble()).toFloat()

    val (pressureLabel, pressureTint, pressureBg, pressureAdvice) = when {
        pendingLessons == 0 -> Quad("ممتاز", PriorityLow, PriorityLowBg, "لا يوجد متراكم — واصل المراجعة الهادئة والاختبارات السريعة.")
        pressureRatio <= 0.45f && highPriorityPending <= 2 -> Quad("مريح", PriorityLow, PriorityLowBg, "تحتاج نحو ${max(1, requiredPerDayMinutes.toInt())} د/يوم لإنهاء المتراكم بأمان.")
        pressureRatio <= 0.85f && highPriorityPending <= 4 -> Quad("متوسط", PriorityMedium, PriorityMediumBg, "ركّز على الدروس ذات الأولوية القصوى في جدولك.")
        else -> Quad("ضغط عالٍ", PriorityHigh, PriorityHighBg, "جرّب توليد خطة إنقاذ فورية من المعلم الذكي.")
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

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Sleek Curved Indigo Gradient Hero + Overlapping Quick-Action Dock
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd),
                                ),
                            )
                            .drawBehind {
                                drawCircle(
                                    color = HeroAccentGlow.copy(alpha = 0.2f),
                                    radius = size.width * 0.34f,
                                    center = Offset(size.width * 0.1f, size.height * 0.18f),
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.08f),
                                    radius = size.width * 0.26f,
                                    center = Offset(size.width * 0.92f, size.height * 0.85f),
                                )
                            },
                    ) {

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 46.dp),
                        ) {
                            // Top bar: Greeting + Cloud Badge
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(onClick = onGoToUser)
                                        .padding(end = 6.dp, top = 2.dp, bottom = 2.dp)
                                        .testTag("home_user_avatar_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.2f),
                                        border = BorderStroke(1.5.dp, HeroGoldRing),
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            AuthorAvatarCircle(
                                                name = profile?.displayName ?: "طالب",
                                                size = 38.dp,
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "مرحباً، ${profile?.displayName ?: "طالب البكالوريا"}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (isPrimaryOwner) "المالك الأساسي • عرض ملفك" else (profile?.studentTrack ?: "علمي علوم"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.88f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    LiveCloudBadge(
                                        configVersion = liveConfig.configVersion,
                                        onDarkSurface = true,
                                        modifier = Modifier
                                            .clickable(onClick = onGoToControlPanel)
                                            .testTag("live_cloud_badge"),
                                    )
                                    IconButton(
                                        onClick = onGoToNotifications,
                                        modifier = Modifier.testTag("home_notifications_button"),
                                    ) {
                                        if (unreadNotificationsCount > 0) {
                                            BadgedBox(badge = { Badge { Text(unreadNotificationsCount.coerceAtMost(9).toString()) } }) {
                                                Icon(
                                                    imageVector = Icons.Filled.Notifications,
                                                    contentDescription = "إشعارات المهام اليومية",
                                                    tint = Color.White,
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.Notifications,
                                                contentDescription = "إشعارات المهام اليومية",
                                                tint = Color.White,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onGoToSettings,
                                        modifier = Modifier.testTag("home_settings_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Settings,
                                            contentDescription = "إعدادات التطبيق والأذونات",
                                            tint = Color.White,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(22.dp))

                            // Hero Metrics Row + Animated Progress Ring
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
                                        color = Color.White.copy(alpha = 0.16f),
                                    ) {
                                        Text(
                                            text = "⏳ متبقي $examDaysLeft يوم على الامتحانات",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                    Text(
                                        text = if (pendingLessons == 0 && totalLessons > 0) {
                                            "أتممت كل دروسك!"
                                        } else {
                                            "$pendingLessons دروس متراكمة"
                                        },
                                        style = MaterialTheme.typography.displayMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (pendingMinutes > 0) {
                                            "تحتاج تقريباً ${pendingMinutes / 60} س ${pendingMinutes % 60} د لإنهائها"
                                        } else {
                                            "أضف دروسك أو ابدأ اختباراً سريعاً بالذكاء الاصطناعي"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.86f),
                                    )
                                }

                                Spacer(modifier = Modifier.size(12.dp))

                                ProgressRing(
                                    progress = completionFraction,
                                    size = 94.dp,
                                    strokeWidth = 9.dp,
                                    trackColor = Color.White.copy(alpha = 0.18f),
                                    progressColor = HeroGoldRing,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${(completionFraction * 100).toInt()}%",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "منجز",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Overlapping Sleek Quick Action Dock
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .offset(y = (-28).dp),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            QuickDockButton(
                                icon = Icons.Filled.AddTask,
                                label = "المتراكم",
                                tint = MaterialTheme.colorScheme.primary,
                                bg = MaterialTheme.colorScheme.primaryContainer,
                                onClick = onGoToBacklog,
                                modifier = Modifier.weight(1f).testTag("quick_add_backlog"),
                            )
                            QuickDockButton(
                                icon = Icons.Filled.Schedule,
                                label = "الجدول",
                                tint = MaterialTheme.colorScheme.secondary,
                                bg = MaterialTheme.colorScheme.secondaryContainer,
                                onClick = onGoToSchedule,
                                modifier = Modifier.weight(1f).testTag("quick_schedule"),
                            )
                            if (liveConfig.aiTutorEnabled) {
                                QuickDockButton(
                                    icon = Icons.Filled.AutoAwesome,
                                    label = "المعلم AI",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    bg = MaterialTheme.colorScheme.tertiaryContainer,
                                    onClick = onGoToAiTutor,
                                    modifier = Modifier.weight(1f).testTag("quick_ai_tutor"),
                                )
                            }
                            if (liveConfig.pomodoroEnabled) {
                                QuickDockButton(
                                    icon = Icons.Filled.Timer,
                                    label = "التركيز",
                                    tint = Color(0xFF7C3AED),
                                    bg = Color(0xFFEDE9FE),
                                    onClick = onGoToFocus,
                                    modifier = Modifier.weight(1f).testTag("quick_focus_timer"),
                                )
                            }
                        }
                    }
                }
            }

            // Official Verified Broadcast Channel Card (WhatsApp-Channels style)
            item(key = "home_announcements_channel_banner") {
                val hasUnreadAnn = unreadAnnouncementsCount > 0
                Surface(
                    onClick = onGoToAnnouncements,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_announcements_channel_card"),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF0B3B36), Color(0xFF0F766E), Color(0xFF14B8A6)),
                                ),
                            )
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (hasUnreadAnn) {
                                    BadgedBox(
                                        badge = {
                                            Badge(containerColor = Color(0xFFEF4444), contentColor = Color.White) {
                                                Text(unreadAnnouncementsCount.coerceAtMost(99).toString())
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Campaign,
                                            contentDescription = "قناة الإعلامات الموثقة",
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Campaign,
                                        contentDescription = "قناة الإعلامات الموثقة",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = "قناة الإعلامات",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.Verified,
                                        contentDescription = "قناة رسمية موثقة",
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color.White.copy(alpha = 0.2f),
                                    ) {
                                        Text(
                                            text = if (hasUnreadAnn) "جديد" else "رسمية",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = latestAnnouncementPreview?.takeIf { it.isNotBlank() }
                                        ?: "أحدث التحديثات والأخبار المهمة — مشترك تلقائياً",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.22f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "افتح",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Prominent Direct Support Banner
            item(key = "home_direct_support_banner") {
                val hasUnreadSupport = unreadSupportCount > 0
                val bannerBorderColor = if (hasUnreadSupport) Color(0xFFD97706) else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                val bannerBg = if (hasUnreadSupport) {
                    Color(0xFFFEF3C7).copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                }
                val bannerAccent = if (hasUnreadSupport) Color(0xFFB45309) else MaterialTheme.colorScheme.primary
                Surface(
                    onClick = onGoToSupport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_direct_support_card"),
                    shape = RoundedCornerShape(22.dp),
                    color = bannerBg,
                    border = BorderStroke(if (hasUnreadSupport) 1.5.dp else 1.dp, bannerBorderColor),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bannerAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (hasUnreadSupport) {
                                BadgedBox(badge = { Badge { Text(unreadSupportCount.coerceAtMost(9).toString()) } }) {
                                    Icon(
                                        imageVector = Icons.Filled.SupportAgent,
                                        contentDescription = "الدعم الفني المباشر",
                                        tint = bannerAccent,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.SupportAgent,
                                    contentDescription = "الدعم الفني المباشر",
                                    tint = bannerAccent,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "الدعم الفني المباشر",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = bannerAccent,
                                ) {
                                    Text(
                                        text = if (hasUnreadSupport) "رد جديد" else "مباشر",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = if (hasUnreadSupport) {
                                    "لديك رد جديد من فريق الدعم — اضغط للمتابعة الآن"
                                } else {
                                    "رسائل فورية مع المساعد الذكي أو فريق الدعم"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = bannerAccent,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = if (hasUnreadSupport) "افتح" else "تواصل",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Smart Next Priority Lesson Card
            if (nextPriorityLesson != null) {
                item {
                    val accentColor = BaccalaureateDefaults.subjectColor(nextPriorityLesson.subject)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("home_next_priority_card"),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Surface(shape = RoundedCornerShape(50), color = accentColor.copy(alpha = 0.14f)) {
                                        Text(
                                            text = "أولويتك التالية • ${nextPriorityLesson.subject}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accentColor,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "${nextPriorityLesson.estimatedMinutes} د",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = nextPriorityLesson.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { onStartFocusForLesson(nextPriorityLesson) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("home_start_priority_focus"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("ابدأ التركيز", maxLines = 1)
                                }
                                if (liveConfig.aiTutorEnabled) {
                                    OutlinedButton(
                                        onClick = { onAskAiAboutLesson(nextPriorityLesson) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("home_ask_ai_priority"),
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("اشرح بالذكي", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Maintenance / Account Restriction Banner
            item {
                AnimatedVisibility(visible = liveConfig.maintenanceMode) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Text(
                                text = "وضع الصيانة مفعّل حالياً من لوحة التحكم.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            // Daily Quote Card synced from Control Panel
            if (liveConfig.dailyQuote.isNotBlank()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("home_daily_quote_card"),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "رسالة اليوم",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = liveConfig.dailyQuote,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Sleek Primary Owner Shortcut
            if (isPrimaryOwner) {
                item {
                    Surface(
                        onClick = onGoToControlPanel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("home_owner_panel_card"),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(42.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("مركز تحكم المالك الأساسي", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("إدارة المستخدمين وحذف رسائل المنتدى والكتب والتحديثات", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                    }
                }
            }

            // Unified Modern Bento Tools Hub
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "أدوات التعلم السريعة",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )

                    // Row 1: Library & Videos
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BentoHubTile(
                            title = "مكتبة PDF",
                            subtitle = "كتب وملازم بالأغلفة",
                            icon = Icons.Filled.MenuBook,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = onGoToLibrary,
                            testTag = "home_library_banner",
                            modifier = Modifier.weight(1f),
                        )
                        BentoHubTile(
                            title = "الفيديوهات",
                            subtitle = "يوتيوب ورفع ومشغل ذكي",
                            icon = Icons.Filled.PlayCircle,
                            accent = Color(0xFFE11D48),
                            onClick = onGoToVideos,
                            testTag = "home_videos_banner",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // محفوظاتي: ملاحظات وصور وتسجيلات صوتية محفوظة على الجهاز
                    SavedItemsHomeCard(onClick = onGoToSavedItems)

                    // Featured Interactive Teacher Whiteboard Card
                    Surface(
                        onClick = onGoToWhiteboard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_whiteboard_banner"),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, Color(0xFF0F766E).copy(alpha = 0.28f)),
                        shadowElevation = 2.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF0F766E).copy(alpha = 0.14f),
                                            Color.Transparent,
                                        ),
                                    ),
                                )
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(15.dp),
                                color = Color(0xFF0F766E),
                                modifier = Modifier.size(46.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Draw,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "السبورة التفاعلية للمدرس",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xFFDC2626),
                                    ) {
                                        Text(
                                            text = "REC",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "ارسم واشرح وسجّل فيديو MP4 بالصوت مباشرة لهاتفك",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = null,
                                tint = Color(0xFF0F766E),
                            )
                        }
                    }

                    // Row 2: Forum & Competitions
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BentoHubTile(
                            title = "المنتدى",
                            subtitle = "غرف، صور، ملفات وصوت",
                            icon = Icons.Filled.Groups,
                            accent = Color(0xFF0284C7),
                            onClick = onGoToForum,
                            testTag = "home_forum_banner",
                            modifier = Modifier.weight(1f),
                        )
                        BentoHubTile(
                            title = "المسابقات",
                            subtitle = "تحديات ولوحة الشرف",
                            icon = Icons.Filled.EmojiEvents,
                            accent = Color(0xFFD97706),
                            onClick = onGoToCompetitions,
                            testTag = "home_competitions_banner",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Compact Bento 2x2 Stats Grid (elevated borderless white tiles)
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BentoStatTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Filled.LocalFireDepartment,
                            value = "$totalFocusMinutes د",
                            label = "رصيد التركيز",
                            accent = MaterialTheme.colorScheme.tertiary,
                        )
                        BentoStatTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Filled.CheckCircle,
                            value = "$completedLessons / $totalLessons",
                            label = "دروس منجزة",
                            accent = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BentoStatTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Filled.WarningAmber,
                            value = "$highPriorityPending",
                            label = "أولوية قصوى",
                            accent = MaterialTheme.colorScheme.error,
                        )
                        BentoStatTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Filled.Schedule,
                            value = "$doneScheduleCount / ${schedules.size}",
                            label = "حصص الجدول",
                            accent = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Daily Goal Progress & Backlog Pressure Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.Speed, contentDescription = null, tint = pressureTint, modifier = Modifier.size(22.dp))
                                Text(
                                    text = "ضغط المتراكم والهدف اليومي",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Surface(shape = RoundedCornerShape(50), color = pressureBg) {
                                Text(
                                    text = pressureLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pressureTint,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Text(
                            text = pressureAdvice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LinearProgressIndicator(
                            progress = { goalProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(50)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primaryContainer,
                            strokeCap = StrokeCap.Round,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "إنجاز التركيز مقابل هدف اليوم",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "$totalFocusMinutes / $dailyGoalMinutes د (${(goalProgress * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Sleek AI Daily Coach Card (soft indigo gradient tint)
            if (liveConfig.aiTutorEnabled) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        tonalElevation = 1.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Psychology,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "مدرب اليوم الذكي (AI)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Text(
                                            text = "توجيه سريع مخصص لوضعك الدراسي",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onRefreshDailyAdvice,
                                    enabled = dailyAdviceState !is UiState.Loading,
                                    modifier = Modifier.testTag("refresh_daily_advice_button"),
                                ) {
                                    if (dailyAdviceState is UiState.Loading) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = "توليد نصيحة ذكية",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                            when (dailyAdviceState) {
                                is UiState.Success -> Text(
                                    text = dailyAdviceState.data,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                is UiState.Error -> Text(
                                    text = dailyAdviceState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                UiState.Loading -> Text(
                                    text = "جاري تحليل دروسك المتراكمة وتحضير أفضل خطوة لليوم...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                null -> Text(
                                    text = "اضغط زر التحديث للحصول على نصيحة عملية فورية تناسب متراكمك الحالي وأيام الامتحان.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.84f),
                                )
                            }
                        }
                    }
                }
            }

            // Subject Mastery Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "نسبة إنجاز المواد",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (lessonsState is UiState.Loading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                            }
                        } else if (subjectBreakdown.isEmpty()) {
                            Text(
                                text = "أضف أول درس متراكم لتظهر نسب الإنجاز لكل مادة تلقائياً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            subjectBreakdown.forEach { (subject, done, total) ->
                                val progress = if (total == 0) 0f else done.toFloat() / total.toFloat()
                                val barColor = BaccalaureateDefaults.subjectColor(subject)
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = subject,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "$done من $total (${(progress * 100).toInt()}%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = barColor,
                                        trackColor = barColor.copy(alpha = 0.14f),
                                        strokeCap = StrokeCap.Round,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sleek Horizontal Achievement Badges
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "أوسمة التفوق (${badges.count { it.unlocked }}/${badges.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(badges, key = { it.id }) { badge ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (badge.unlocked) {
                                    MaterialTheme.colorScheme.surface
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                },
                                shadowElevation = if (badge.unlocked) 2.dp else 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (badge.unlocked) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.EmojiEvents,
                                                contentDescription = badge.title,
                                                tint = if (badge.unlocked) {
                                                    MaterialTheme.colorScheme.tertiary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                                },
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = badge.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (badge.unlocked) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                        Text(
                                            text = badge.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Remote Live Announcement (clean tinted strip)
            if (liveConfig.bannerMessage.isNotBlank()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                modifier = Modifier.size(38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Campaign,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = liveConfig.bannerTitle.ifBlank { "إشعار مباشر" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = liveConfig.bannerMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }
                }
            }

            // Sleek Developer Gradient Banner
            item {
                DeveloperSponsorCard(modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun QuickDockButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = bg,
            modifier = Modifier.size(48.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BentoStatTile(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun BentoHubTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.11f), Color.Transparent),
                    ),
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

