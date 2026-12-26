package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.utils.LocalAvatarStore
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.BuildConfig
import com.example.data.AccountStatus
import com.example.data.BaccalaureateDefaults
import com.example.data.BacklogLesson
import com.example.data.LessonStatus
import com.example.data.LiveAppConfig
import com.example.data.ScheduleItem
import com.example.data.StudySession
import com.example.data.StudyStats
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.DeveloperSponsorCard
import com.example.ui.components.ProgressRing
import com.example.ui.theme.HeroAccentGlow
import com.example.ui.theme.HeroGoldRing
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.ui.theme.PriorityLow
import com.example.ui.theme.PriorityLowBg
import com.example.ui.theme.PriorityMedium
import com.example.ui.theme.PriorityMediumBg
import com.example.utils.currentEpochDay
import kotlin.math.max

@Composable
fun UserProfileScreen(
    profileState: UiState<UserProfile?>,
    lessonsState: UiState<List<BacklogLesson>>,
    schedulesState: UiState<List<ScheduleItem>>,
    sessionsState: UiState<List<StudySession>> = UiState.Loading,
    liveConfig: LiveAppConfig,
    userEmail: String?,
    isAdmin: Boolean,
    isPrimaryOwner: Boolean,
    openReportsCount: Int,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onSaveProfile: (name: String, track: String, goalMinutes: Long, examEpochDays: Long, school: String?, darkMode: Boolean) -> Unit,
    onOpenControlPanel: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenVideos: () -> Unit = {},
    onOpenWhiteboard: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    unreadNotificationsCount: Int = 0,
    onOpenCompetitions: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenFocus: () -> Unit,
    onShareReport: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onSignOut: () -> Unit,
) {
    val profile = (profileState as? UiState.Success)?.data
    val lessons = (lessonsState as? UiState.Success)?.data.orEmpty()
    val schedules = (schedulesState as? UiState.Success)?.data.orEmpty()
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()

    val totalLessons = lessons.size
    val completedLessons = lessons.count { it.statusEnum == LessonStatus.COMPLETED }
    val completionFraction = if (totalLessons == 0) 0f else completedLessons.toFloat() / totalLessons.toFloat()

    val todayEpoch = remember { currentEpochDay() }
    val examDaysLeft = if ((profile?.examDateEpochDays ?: 0L) > 0L) {
        max(0L, (profile?.examDateEpochDays ?: todayEpoch) - todayEpoch)
    } else {
        150L
    }

    val dailyGoalMinutes = max(30L, profile?.dailyGoalMinutes ?: 180L)
    val totalFocusMinutes = profile?.totalStudyMinutes ?: 0L
    // شريط الهدف اليومي بيتقاس بدقايق النهاردة، مش برصيد العمر كله.
    val todayFocusMinutes = StudyStats.minutesOnDay(sessions, todayEpoch)
    val goalProgress = (todayFocusMinutes.toFloat() / dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "طالب بكالوريا") }
    var track by remember(profile?.studentTrack) { mutableStateOf(profile?.studentTrack ?: BaccalaureateDefaults.tracks.first()) }
    var dailyGoalText by remember(profile?.dailyGoalMinutes) { mutableStateOf((profile?.dailyGoalMinutes ?: 180L).toString()) }
    var schoolName by remember(profile?.schoolName) { mutableStateOf(profile?.schoolName ?: "") }
    val initialDaysLeft = remember(profile?.examDateEpochDays) {
        if ((profile?.examDateEpochDays ?: 0L) > 0L) {
            max(1L, (profile?.examDateEpochDays ?: todayEpoch) - todayEpoch)
        } else {
            150L
        }
    }
    var daysUntilExamText by remember(initialDaysLeft) { mutableStateOf(initialDaysLeft.toString()) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val roleEnum = when {
        isPrimaryOwner -> UserRole.OWNER
        isAdmin -> UserRole.MODERATOR
        else -> profile?.roleEnum ?: UserRole.STUDENT
    }
    val statusEnum = profile?.accountStatusEnum ?: AccountStatus.ACTIVE

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val avatarKey = profile?.userId?.takeIf { it.isNotBlank() } ?: userEmail ?: "default_user"
    val avatarRevision by LocalAvatarStore.revision.collectAsStateWithLifecycle()
    var avatarBitmap by remember(avatarKey) { mutableStateOf<Bitmap?>(null) }
    var showAvatarDialog by remember { mutableStateOf(false) }

    LaunchedEffect(avatarKey, avatarRevision) {
        avatarBitmap = withContext(Dispatchers.IO) {
            LocalAvatarStore.loadAvatarBitmap(context, avatarKey)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = LocalAvatarStore.saveAvatarFromUri(context, avatarKey, uri)
                result.onFailure {
                    Toast.makeText(context, it.message ?: "تعذر حفظ الصورة", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val glassSurfaceColor = if (isDarkMode) {
        Color(0xFF0F2038).copy(alpha = 0.62f)
    } else {
        Color.White.copy(alpha = 0.68f)
    }
    val glassBorderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDarkMode) 0.28f else 0.78f),
            Color(0xFF38BDF8).copy(alpha = if (isDarkMode) 0.20f else 0.30f),
            Color.White.copy(alpha = if (isDarkMode) 0.08f else 0.36f),
        ),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (isDarkMode) {
                        listOf(Color(0xFF061529), Color(0xFF0B2542), Color(0xFF071A2F))
                    } else {
                        listOf(Color(0xFFE0F2FE), Color(0xFFEDF6FF), Color(0xFFF0FDFA))
                    },
                ),
            )
            .drawBehind {
                // Liquid glass floating aqua orbs behind translucent cards
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = if (isDarkMode) 0.16f else 0.26f),
                    radius = size.width * 0.48f,
                    center = Offset(size.width * 0.15f, size.height * 0.14f),
                )
                drawCircle(
                    color = Color(0xFF14B8A6).copy(alpha = if (isDarkMode) 0.14f else 0.22f),
                    radius = size.width * 0.44f,
                    center = Offset(size.width * 0.90f, size.height * 0.42f),
                )
                drawCircle(
                    color = Color(0xFF6366F1).copy(alpha = if (isDarkMode) 0.14f else 0.16f),
                    radius = size.width * 0.42f,
                    center = Offset(size.width * 0.20f, size.height * 0.78f),
                )
            },
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 740.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Liquid Glass Water Hero + Overlapping Frosted Stats Dock
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF0C4A6E).copy(alpha = 0.88f),
                                        Color(0xFF0369A1).copy(alpha = 0.82f),
                                        Color(0xFF0F766E).copy(alpha = 0.80f),
                                    ),
                                ),
                            )
                            .drawBehind {
                                drawCircle(
                                    color = Color(0xFF7DD3FC).copy(alpha = 0.28f),
                                    radius = size.width * 0.40f,
                                    center = Offset(size.width * 0.14f, size.height * 0.20f),
                                )
                                drawCircle(
                                    color = Color(0xFF99F6E4).copy(alpha = 0.18f),
                                    radius = size.width * 0.30f,
                                    center = Offset(size.width * 0.88f, size.height * 0.80f),
                                )
                            }
                            .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 48.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                // Interactive Glass Avatar with Camera Badge (48dp touch target)
                                Box(
                                    modifier = Modifier
                                        .size(82.dp)
                                        .clickable { showAvatarDialog = true }
                                        .testTag("profile_avatar_picker"),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.24f),
                                        border = BorderStroke(
                                            2.5.dp,
                                            Brush.linearGradient(
                                                listOf(Color.White.copy(alpha = 0.9f), HeroGoldRing, Color(0xFF7DD3FC)),
                                            ),
                                        ),
                                        modifier = Modifier
                                            .size(76.dp)
                                            .align(Alignment.Center),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (avatarBitmap != null) {
                                                Image(
                                                    bitmap = avatarBitmap!!.asImageBitmap(),
                                                    contentDescription = "صورة حسابك",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(CircleShape),
                                                )
                                            } else {
                                                AuthorAvatarCircle(
                                                    name = profile?.displayName ?: "طالب",
                                                    size = 66.dp,
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFF0284C7),
                                        border = BorderStroke(1.5.dp, Color.White),
                                        modifier = Modifier
                                            .size(28.dp)
                                            .align(Alignment.BottomEnd),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.CameraAlt,
                                                contentDescription = "تغيير صورة الحساب",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = profile?.displayName ?: "طالب بكالوريا",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!userEmail.isNullOrBlank()) {
                                        Text(
                                            text = userEmail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.86f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (!profile?.schoolName.isNullOrBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.School,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = profile?.schoolName.orEmpty(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.88f),
                                            )
                                        }
                                    }
                                }
                            }

                            // Status Pills Row
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ProfileHeroPill(
                                    icon = when (roleEnum) {
                                        UserRole.OWNER -> Icons.Filled.WorkspacePremium
                                        UserRole.MODERATOR -> Icons.Filled.Shield
                                        UserRole.STUDENT -> Icons.Filled.School
                                    },
                                    text = roleEnum.labelAr,
                                    bg = if (roleEnum == UserRole.OWNER) {
                                        Color(0xFFF59E0B).copy(alpha = 0.35f)
                                    } else {
                                        Color.White.copy(alpha = 0.18f)
                                    },
                                )
                                ProfileHeroPill(
                                    icon = Icons.Filled.MenuBook,
                                    text = profile?.studentTrack ?: "علمي علوم",
                                    bg = Color.White.copy(alpha = 0.16f),
                                )
                                ProfileHeroPill(
                                    icon = Icons.Filled.CheckCircle,
                                    text = statusEnum.labelAr,
                                    bg = when (statusEnum) {
                                        AccountStatus.ACTIVE -> Color(0xFF10B981).copy(alpha = 0.28f)
                                        AccountStatus.MUTED -> Color(0xFFF59E0B).copy(alpha = 0.35f)
                                        AccountStatus.BANNED -> Color(0xFFEF4444).copy(alpha = 0.38f)
                                    },
                                )
                            }
                        }
                    }

                    // Overlapping Frosted Liquid-Glass 3-metric Floating Dock
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .offset(y = (-26).dp),
                        shape = RoundedCornerShape(26.dp),
                        color = glassSurfaceColor,
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, glassBorderBrush),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            UserMiniMetric(
                                value = "$totalFocusMinutes د",
                                label = "تركيزك",
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            UserMiniMetric(
                                value = "$completedLessons/$totalLessons",
                                label = "دروس منجزة",
                                accent = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f),
                            )
                            UserMiniMetric(
                                value = "${profile?.streakDays ?: 0} يوم",
                                label = "سلسلة المذاكرة",
                                accent = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Prominent Control Panel Entry for Owner / Moderators
            if (isAdmin) {
                item {
                    Surface(
                        onClick = onOpenControlPanel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("user_open_control_panel"),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(46.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPrimaryOwner) Icons.Filled.WorkspacePremium else Icons.Filled.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isPrimaryOwner) "مركز تحكم المالك" else "لوحة تحكم المشرف",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Text(
                                    text = if (openReportsCount > 0) {
                                        "لديك $openReportsCount بلاغ يحتاج مراجعة • إدارة المنتدى والكتب والمستخدمين"
                                    } else {
                                        "إدارة المنتدى وحذف الرسائل والكتب والمسابقات والتحديثات"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.86f),
                                )
                            }
                            if (openReportsCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.error,
                                ) {
                                    Text(
                                        text = openReportsCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }

            // Account Security Status Banner
            item {
                Surface(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("user_security_banner"),
                    shape = RoundedCornerShape(18.dp),
                    color = PriorityLowBg.copy(alpha = 0.72f),
                    border = BorderStroke(0.8.dp, PriorityLow.copy(alpha = 0.35f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = PriorityLow,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "حسابك محمي وموثّق عبر Google",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = PriorityLow,
                            )
                            Text(
                                text = "اضغط لإدارة الأذونات أو تفعيل منع لقطات الشاشة",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = null,
                            tint = PriorityLow,
                        )
                    }
                }
            }

            // Progress & Exam Countdown Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = glassSurfaceColor),
                    border = BorderStroke(1.dp, glassBorderBrush),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ProgressRing(
                            progress = completionFraction,
                            size = 76.dp,
                            strokeWidth = 7.dp,
                            trackColor = MaterialTheme.colorScheme.primaryContainer,
                            progressColor = MaterialTheme.colorScheme.primary,
                        ) {
                            Text(
                                text = "${(completionFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "ملخص تقدمك الدراسي",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (examDaysLeft <= 30) PriorityMediumBg else PriorityLowBg,
                                ) {
                                    Text(
                                        text = "$examDaysLeft يوم",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (examDaysLeft <= 30) PriorityMedium else PriorityLow,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = "أنجزت $completedLessons من $totalLessons درس • ${schedules.size} حصة مجدولة",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LinearProgressIndicator(
                                progress = { goalProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = MaterialTheme.colorScheme.secondary,
                                trackColor = MaterialTheme.colorScheme.secondaryContainer,
                                strokeCap = StrokeCap.Round,
                            )
                            Text(
                                text = "الهدف اليومي: $todayFocusMinutes / $dailyGoalMinutes دقيقة",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Quick Shortcuts Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = glassSurfaceColor),
                    border = BorderStroke(1.dp, glassBorderBrush),
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = "اختصاراتي والأدوات",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                        UserShortcutRow(
                            icon = Icons.Filled.MenuBook,
                            title = "مكتبة PDF والملخصات",
                            subtitle = "كتب وملازم بالأغلفة وقارئ مدمج",
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = onOpenLibrary,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        UserShortcutRow(
                            icon = Icons.Filled.PlayCircle,
                            title = "فيديوهات الشرح والدروس",
                            subtitle = "يوتيوب، رفع فيديو، ومشغل بسرعة متغيرة وملء الشاشة",
                            accent = Color(0xFFE11D48),
                            onClick = onOpenVideos,
                            testTag = "user_open_videos_row",
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        UserShortcutRow(
                            icon = Icons.Filled.Draw,
                            title = "السبورة التفاعلية للمدرس",
                            subtitle = "ارسم واشرح وسجّل فيديو MP4 بالصوت مباشرة على هاتفك",
                            accent = Color(0xFF0F766E),
                            onClick = onOpenWhiteboard,
                            testTag = "user_open_whiteboard_row",
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        UserShortcutRow(
                            icon = Icons.Filled.EmojiEvents,
                            title = "المسابقات والتحديات",
                            subtitle = "اختبر نفسك وتصدّر لوحة الشرف",
                            accent = MaterialTheme.colorScheme.tertiary,
                            onClick = onOpenCompetitions,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        UserShortcutRow(
                            icon = Icons.Filled.Schedule,
                            title = "جدول المذاكرة",
                            subtitle = "خطط أسبوعك بمساعدة المعلم الذكي",
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = onOpenSchedule,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        UserShortcutRow(
                            icon = Icons.Filled.Timer,
                            title = "مؤقت التركيز (بومودورو)",
                            subtitle = "سجّل جلسات تركيزك وارفع رصيدك",
                            accent = Color(0xFF7C3AED),
                            onClick = onOpenFocus,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        UserShortcutRow(
                            icon = Icons.Filled.Notifications,
                            title = if (unreadNotificationsCount > 0) "إشعارات المهام ($unreadNotificationsCount جديد)" else "الإشعارات وتذكيرات المذاكرة",
                            subtitle = "تذكير الصباح والمساء، الجدول، الامتحان ومؤقت التركيز",
                            accent = Color(0xFFEA580C),
                            onClick = onOpenNotifications,
                            testTag = "user_open_notifications_row",
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        UserShortcutRow(
                            icon = Icons.Filled.Settings,
                            title = "إعدادات التطبيق والأذونات",
                            subtitle = "الميكروفون، الإشعارات، المظهر، الخط، الذاكرة المؤقتة",
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = onOpenSettings,
                            testTag = "user_open_settings_row",
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        UserShortcutRow(
                            icon = Icons.Filled.Share,
                            title = "مشاركة تقرير المذاكرة",
                            subtitle = "أرسل ملخص إنجازك والمتراكم كرسالة",
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = onShareReport,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        UserShortcutRow(
                            icon = Icons.Filled.SystemUpdate,
                            title = "التحقق من التحديثات",
                            subtitle = "الإصدار ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) • سحابة v${liveConfig.configVersion}",
                            accent = MaterialTheme.colorScheme.tertiary,
                            onClick = onCheckForUpdate,
                        )
                    }
                }
            }

            // Editable Profile & Goals Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = glassSurfaceColor),
                    border = BorderStroke(1.dp, glassBorderBrush),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("تعديل بياناتي وأهدافي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("الاسم الظاهر") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = dailyGoalText,
                                onValueChange = { dailyGoalText = it.filter(Char::isDigit).take(3) },
                                label = { Text("الهدف اليومي (د)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            )
                            OutlinedTextField(
                                value = daysUntilExamText,
                                onValueChange = { daysUntilExamText = it.filter(Char::isDigit).take(3) },
                                label = { Text("أيام للامتحان") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            )
                        }

                        OutlinedTextField(
                            value = schoolName,
                            onValueChange = { schoolName = it },
                            label = { Text("المدرسة / الأكاديمية (اختياري)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Text("الوضع الليلي", style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(
                                checked = isDarkMode,
                                onCheckedChange = onToggleDarkMode,
                                modifier = Modifier.testTag("user_dark_mode_switch"),
                            )
                        }

                        Button(
                            onClick = {
                                val goal = dailyGoalText.toLongOrNull()?.coerceIn(15L, 720L) ?: 180L
                                val days = daysUntilExamText.toLongOrNull()?.coerceIn(1L, 730L) ?: 150L
                                onSaveProfile(
                                    displayName,
                                    track,
                                    goal,
                                    todayEpoch + days,
                                    schoolName.ifBlank { null },
                                    isDarkMode,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("user_save_profile_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("حفظ التعديلات")
                        }
                    }
                }
            }

            // Sponsor Banner + Sign Out
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DeveloperSponsorCard()
                    OutlinedButton(
                        onClick = { showSignOutConfirm = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("user_sign_out_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تسجيل الخروج من الحساب", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showAvatarDialog) {
        AlertDialog(
            onDismissRequest = { showAvatarDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text("صورة الحساب") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "اختر صورة شخصية من معرض صورك لتظهر داخل حسابك (تُحفظ بأمان على جهازك فقط بدون أذونات إضافية).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {
                            showAvatarDialog = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_pick_photo_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("اختيار صورة من المعرض")
                    }
                    if (avatarBitmap != null) {
                        OutlinedButton(
                            onClick = {
                                showAvatarDialog = false
                                LocalAvatarStore.clearAvatar(context, avatarKey)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("profile_remove_photo_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("إزالة الصورة الحالية", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAvatarDialog = false }) {
                    Text("إلغاء")
                }
            },
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("تأكيد تسجيل الخروج") },
            text = { Text("هل أنت متأكد من تسجيل الخروج؟ بياناتك ودروسك محفوظة بأمان على حسابك في Google.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("user_confirm_sign_out_button"),
                ) {
                    Text("خروج")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("إلغاء")
                }
            },
        )
    }
}

@Composable
private fun ProfileHeroPill(
    icon: ImageVector,
    text: String,
    bg: Color,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun UserMiniMetric(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun UserShortcutRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = accent.copy(alpha = 0.14f),
            modifier = Modifier.size(42.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
