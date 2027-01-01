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
import androidx.compose.material.icons.filled.Bookmark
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
import androidx.compose.material3.ButtonDefaults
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
import com.example.data.DirectoryUser
import com.example.data.LessonStatus
import com.example.data.LiveAppConfig
import com.example.data.PremiumThemePreset
import com.example.data.ScheduleItem
import com.example.data.SocialConstants
import com.example.data.SocialSpace
import com.example.data.StudySession
import com.example.data.StudyStats
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.VerificationPlanOption
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.DeveloperSponsorCard
import com.example.ui.components.PremiumAnimatedGradientBox
import com.example.ui.components.PremiumNameRow
import com.example.ui.components.PremiumStylePickerDialog
import com.example.ui.components.ProgressRing
import com.example.ui.components.VerificationPaymentDialog
import com.example.ui.components.VerifiedStarBadge
import com.example.ui.theme.HeroAccentGlow
import com.example.ui.theme.HeroGoldRing
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.ui.theme.PriorityLow
import com.example.ui.theme.PriorityLowBg
import com.example.ui.theme.PriorityMedium
import com.example.ui.theme.PriorityMediumBg
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.ui.text.input.KeyboardType
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import coil.compose.AsyncImage
import com.example.utils.AppSecurityManager
import com.example.utils.SecureLocalVault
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
    onSaveProfile: (
        name: String,
        track: String,
        goalMinutes: Long,
        examEpochDays: Long,
        school: String?,
        darkMode: Boolean,
        governorate: String?,
        academicYear: String?,
        address: String?,
        phoneNumber: String?,
    ) -> Unit,
    onOpenControlPanel: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenVideos: () -> Unit = {},
    onOpenWhiteboard: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    onOpenMyResults: () -> Unit = {},
    onOpenLegalInfo: (Int) -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    unreadNotificationsCount: Int = 0,
    onOpenCompetitions: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenFocus: () -> Unit,
    onShareReport: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onSignOut: () -> Unit,
    myDirectory: DirectoryUser? = null,
    ownedSpaces: List<SocialSpace> = emptyList(),
    paymentInstructions: String = SocialConstants.DEFAULT_PAYMENT_INFO,
    onSavePremiumStyle: (themeKey: String, statusEmoji: String) -> Unit = { _, _ -> },
    onClaimUsername: (handle: String, onDone: (Boolean, String?) -> Unit) -> Unit = { _, _ -> },
    onSavePrivacy: (allowSearch: Boolean, allowDm: Boolean, bio: String) -> Unit = { _, _, _ -> },
    onSubmitVerification: (
        targetType: String,
        targetId: String,
        targetName: String,
        plan: VerificationPlanOption,
        paymentMethod: String,
        transferReference: String,
        receiptBase64: String?,
        notes: String,
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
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
    var governorate by remember(profile?.governorate) { mutableStateOf(profile?.governorate.orEmpty()) }
    var academicYear by remember(profile?.academicYear) { mutableStateOf(profile?.academicYear.orEmpty()) }
    var address by remember(profile?.address) { mutableStateOf(profile?.address.orEmpty()) }
    var phoneNumber by remember(profile?.phoneNumber) { mutableStateOf(profile?.phoneNumber.orEmpty()) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    val initialDaysLeft = remember(profile?.examDateEpochDays) {
        if ((profile?.examDateEpochDays ?: 0L) > 0L) {
            max(1L, (profile?.examDateEpochDays ?: todayEpoch) - todayEpoch)
        } else {
            150L
        }
    }
    var daysUntilExamText by remember(initialDaysLeft) { mutableStateOf(initialDaysLeft.toString()) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showPremiumStyleDialog by remember { mutableStateOf(false) }
    var showVerificationDialog by remember { mutableStateOf(false) }

    val roleEnum = when {
        isPrimaryOwner -> UserRole.OWNER
        isAdmin -> UserRole.MODERATOR
        else -> profile?.roleEnum ?: UserRole.STUDENT
    }
    val statusEnum = profile?.accountStatusEnum ?: AccountStatus.ACTIVE
    val isOwnerHero = isPrimaryOwner || roleEnum == UserRole.OWNER
    val isVerifiedHero = isOwnerHero || (myDirectory?.isVerifiedActive() == true)
    val activePremiumTheme = myDirectory?.effectiveTheme ?: PremiumThemePreset.ROYAL_GOLD
    val activeStatusEmoji = myDirectory?.effectiveStatusEmoji.orEmpty().ifBlank { if (isOwnerHero) "👑" else if (isVerifiedHero) "⭐" else "" }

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
    val adminAssignedBitmap = rememberDecodedBase64Bitmap(
        if (profile?.useAdminPhoto == true) profile.adminPhotoBase64 else null,
    )
    val accountPhotoUrl = profile?.accountPhotoUrl?.takeIf { it.isNotBlank() }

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

    val security = remember(context) { AppSecurityManager.get(context) }
    val secState by security.state.collectAsStateWithLifecycle()
    val twoStepActive = secState.enabled && (secState.hasPin || secState.deviceLockEnabled)

    val cardBg = MaterialTheme.colorScheme.surface
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 740.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Telegram Premium–Style Colorful Editorial Bento Hero Card
            item {
                val heroContent: @Composable () -> Unit = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (!isVerifiedHero) {
                                    Modifier.background(
                                        Brush.linearGradient(
                                            colors = if (isDarkMode) {
                                                listOf(Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFF0F172A))
                                            } else {
                                                listOf(Color(0xFF1E1B4B), Color(0xFF3730A3), Color(0xFF0F766E))
                                            },
                                        ),
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (isVerifiedHero) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, Color(activePremiumTheme.accentHex).copy(alpha = 0.7f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    VerifiedStarBadge(isOwner = isOwnerHero, size = 16.dp, statusEmoji = activeStatusEmoji)
                                    Text(
                                        text = when {
                                            isOwnerHero -> "حساب المالك الرسمي • مميز بريميوم"
                                            (myDirectory?.remainingVerificationDays() ?: 0) > 0 -> "حساب موثّق • متبقي ${myDirectory?.remainingVerificationDays()} يوم"
                                            else -> "حساب موثّق ومميز"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            // Interactive Avatar with crisp gold ring + camera badge
                            Box(
                                modifier = Modifier
                                    .size(80.dp)
                                    .clickable { showAvatarDialog = true }
                                    .testTag("profile_avatar_picker"),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.14f),
                                    border = BorderStroke(
                                        width = if (isVerifiedHero) 3.dp else 2.5.dp,
                                        color = if (isVerifiedHero) Color(activePremiumTheme.accentHex) else HeroGoldRing,
                                    ),
                                    modifier = Modifier
                                        .size(76.dp)
                                        .align(Alignment.Center),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        when {
                                            adminAssignedBitmap != null -> Image(
                                                bitmap = adminAssignedBitmap.asImageBitmap(),
                                                contentDescription = "صورة حسابك المعتمدة من الإدارة",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(CircleShape),
                                            )
                                            avatarBitmap != null -> Image(
                                                bitmap = avatarBitmap!!.asImageBitmap(),
                                                contentDescription = "صورة حسابك",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(CircleShape),
                                            )
                                            accountPhotoUrl != null -> AsyncImage(
                                                model = accountPhotoUrl,
                                                contentDescription = "صورة حساب Google",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(CircleShape),
                                            )
                                            else -> AuthorAvatarCircle(
                                                name = profile?.displayName ?: "طالب",
                                                size = 66.dp,
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (isOwnerHero) Color(0xFFD97706) else MaterialTheme.colorScheme.primary,
                                    border = BorderStroke(2.dp, Color(0xFF1E1B4B)),
                                    modifier = Modifier
                                        .size(28.dp)
                                        .align(Alignment.BottomEnd),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.CameraAlt,
                                            contentDescription = "تغيير صورة الحساب",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                PremiumNameRow(
                                    name = profile?.displayName ?: "طالب بكالوريا",
                                    isOwner = isOwnerHero,
                                    isVerified = isVerifiedHero,
                                    statusEmoji = activeStatusEmoji,
                                    textColor = Color.White,
                                    badgeSize = 20.dp,
                                )
                                if (!userEmail.isNullOrBlank()) {
                                    Text(
                                        text = userEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.84f),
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
                                            tint = HeroGoldRing,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = profile?.schoolName.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.90f),
                                        )
                                    }
                                }
                            }
                        }

                        // Crisp Role / Track / Status Pills
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            item {
                                ProfileHeroPill(
                                    icon = when (roleEnum) {
                                        UserRole.OWNER -> Icons.Filled.WorkspacePremium
                                        UserRole.MODERATOR -> Icons.Filled.Shield
                                        UserRole.STUDENT -> Icons.Filled.School
                                    },
                                    text = roleEnum.labelAr,
                                    bg = if (roleEnum == UserRole.OWNER) Color(0xFFD97706) else Color.White.copy(alpha = 0.16f),
                                )
                            }
                            item {
                                ProfileHeroPill(
                                    icon = Icons.Filled.MenuBook,
                                    text = profile?.studentTrack ?: "علمي علوم",
                                    bg = Color.White.copy(alpha = 0.16f),
                                )
                            }
                            item {
                                ProfileHeroPill(
                                    icon = Icons.Filled.CheckCircle,
                                    text = statusEnum.labelAr,
                                    bg = when (statusEnum) {
                                        AccountStatus.ACTIVE -> Color(0xFF059669)
                                        AccountStatus.MUTED -> Color(0xFFD97706)
                                        AccountStatus.BANNED -> Color(0xFFDC2626)
                                    },
                                )
                            }
                        }

                        // Premium Customization & Paid Verification quick buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                onClick = { showPremiumStyleDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("open_premium_style_btn"),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                ) {
                                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = Color(0xFFFDE047), modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("مظهر بريميوم", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                }
                            }
                            Surface(
                                onClick = { showVerificationDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF0284C7).copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("open_verification_payment_btn"),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                ) {
                                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("التوثيق والدفع", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                }
                            }
                        }

                        // Integrated High-Contrast 3-Metric Strip
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.Black.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserMiniMetric(
                                    value = "$totalFocusMinutes د",
                                    label = "إجمالي التركيز",
                                    accent = Color(0xFF7DD3FC),
                                    labelColor = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.weight(1f),
                                )
                                UserMiniMetric(
                                    value = "$completedLessons/$totalLessons",
                                    label = "دروس منجزة",
                                    accent = Color(0xFF6EE7B7),
                                    labelColor = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.weight(1f),
                                )
                                UserMiniMetric(
                                    value = "${profile?.streakDays ?: 0} ي",
                                    label = "سلسلة المذاكرة",
                                    accent = Color(0xFFFCD34D),
                                    labelColor = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                if (isVerifiedHero) {
                    PremiumAnimatedGradientBox(
                        theme = activePremiumTheme,
                        cornerRadius = 28.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        content = heroContent,
                    )
                } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(28.dp),
                        shadowElevation = 6.dp,
                        color = Color.Transparent,
                        content = heroContent,
                    )
                }

                if (showPremiumStyleDialog) {
                    PremiumStylePickerDialog(
                        currentThemeKey = activePremiumTheme.key,
                        currentEmoji = activeStatusEmoji,
                        canCustomize = isVerifiedHero,
                        onDismiss = { showPremiumStyleDialog = false },
                        onSave = { themeKey, emoji ->
                            onSavePremiumStyle(themeKey, emoji)
                            showPremiumStyleDialog = false
                        },
                        onOpenVerification = { showVerificationDialog = true },
                    )
                }
                if (showVerificationDialog) {
                    VerificationPaymentDialog(
                        currentUserId = profile?.userId.orEmpty(),
                        myName = profile?.displayName ?: "طالب بكالوريا",
                        ownedSpaces = ownedSpaces,
                        paymentInstructions = paymentInstructions,
                        onDismiss = { showVerificationDialog = false },
                        onSubmit = { targetType, targetId, targetName, plan, method, ref, receipt, notes ->
                            onSubmitVerification(targetType, targetId, targetName, plan, method, ref, receipt, notes)
                            showVerificationDialog = false
                        },
                    )
                }
            }

            // One-Time Immutable @username Card for Private Chats (Telegram / WhatsApp style)
            item(key = "username_once_card") {
                val lockedHandle = myDirectory?.username.orEmpty().trim()
                var handleDraft by remember { mutableStateOf("") }
                var handleError by remember { mutableStateOf<String?>(null) }
                var isClaiming by remember { mutableStateOf(false) }
                var showConfirmLock by remember { mutableStateOf(false) }

                val normalizedDraft = SocialConstants.normalizeUsername(handleDraft)
                val isValidDraft = SocialConstants.isValidUsername(normalizedDraft)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("profile_username_once_card"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(
                        width = if (lockedHandle.isNotBlank()) 1.2.dp else 1.dp,
                        color = if (lockedHandle.isNotBlank()) Color(0xFF0284C7).copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF0284C7).copy(alpha = 0.14f),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.AlternateEmail,
                                        contentDescription = null,
                                        tint = Color(0xFF0284C7),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "اسم المستخدم للمراسلة الخاصة",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (lockedHandle.isNotBlank()) {
                                        "مثبّت نهائياً — يمكن لأي صديق مراسلتك خاص عبره"
                                    } else {
                                        "يُعيَّن مرة واحدة فقط ولا يمكن تغييره لاحقاً"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (lockedHandle.isNotBlank()) Color(0xFF0284C7) else MaterialTheme.colorScheme.error,
                                )
                            }
                            if (lockedHandle.isNotBlank()) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "مثبّت نهائياً",
                                    tint = Color(0xFF0284C7),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        if (lockedHandle.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF0284C7).copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "@$lockedHandle",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF0284C7),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("profile_locked_username_text"),
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("username", "@$lockedHandle"))
                                            Toast.makeText(context, "تم نسخ @$lockedHandle", Toast.LENGTH_SHORT).show()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("profile_copy_username_button"),
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("نسخ", style = MaterialTheme.typography.labelSmall)
                                    }
                                    androidx.compose.material3.IconButton(
                                        onClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "ابحث عني وكلمني خاص على تطبيق بكالوريا باستخدام اسم المستخدم: @$lockedHandle",
                                                )
                                            }
                                            runCatching {
                                                context.startActivity(Intent.createChooser(shareIntent, "مشاركة اسم المستخدم"))
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = "مشاركة اسم المستخدم", tint = Color(0xFF0284C7))
                                    }
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = handleDraft,
                                onValueChange = { raw ->
                                    handleDraft = raw.take(25)
                                    handleError = null
                                },
                                label = { Text("مثال: ahmed_bac2027") },
                                prefix = { Text("@", fontWeight = FontWeight.Bold) },
                                singleLine = true,
                                isError = handleError != null || (normalizedDraft.isNotEmpty() && !isValidDraft),
                                supportingText = {
                                    Text(
                                        text = when {
                                            handleError != null -> handleError.orEmpty()
                                            normalizedDraft.isNotEmpty() && !isValidDraft -> "يجب أن يبدأ بحرف إنجليزي (4–24 حرف أو رقم أو _)."
                                            normalizedDraft.isNotEmpty() -> "سيُحفظ باسم: @$normalizedDraft"
                                            else -> "حروف إنجليزية صغيرة وأرقام و _ فقط (4–24 حرفاً)."
                                        },
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_username_input"),
                            )
                            Button(
                                enabled = !isClaiming && isValidDraft,
                                onClick = { showConfirmLock = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("profile_claim_username_button"),
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isClaiming) "جارٍ التثبيت..." else "تثبيت اسم المستخدم نهائياً")
                            }
                        }
                    }
                }

                if (showConfirmLock) {
                    AlertDialog(
                        onDismissRequest = { showConfirmLock = false },
                        icon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        title = { Text("تأكيد تعيين اسم المستخدم", fontWeight = FontWeight.Bold) },
                        text = {
                            Text(
                                text = "تنبيه هام: يمكنك تعيين اسم المستخدم (@$normalizedDraft) مرة واحدة فقط ولن تتمكن من تغييره أو حذفه لاحقاً.\nهل أنت متأكد من المتابعة؟",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showConfirmLock = false
                                    isClaiming = true
                                    handleError = null
                                    onClaimUsername(normalizedDraft) { ok, err ->
                                        isClaiming = false
                                        if (ok) {
                                            handleDraft = ""
                                        } else {
                                            handleError = err ?: "تعذر تثبيت اسم المستخدم، جرّب اسماً آخر."
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("profile_confirm_username_lock_button"),
                            ) {
                                Text("تأكيد نهائي")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showConfirmLock = false }) { Text("مراجعة") }
                        },
                    )
                }
            }

            // Account Privacy & Friends-Only Direct Messages Card
            item(key = "account_privacy_card") {
                var isPrivateAccount by remember(myDirectory?.allowDirectMessages) {
                    mutableStateOf(myDirectory?.allowDirectMessages == false)
                }
                var allowSearchByHandle by remember(myDirectory?.allowSearchByUsername) {
                    mutableStateOf(myDirectory?.allowSearchByUsername ?: true)
                }
                var bioDraft by remember(myDirectory?.bio) {
                    mutableStateOf(myDirectory?.bio.orEmpty())
                }
                val accent = if (isPrivateAccount) Color(0xFFD97706) else Color(0xFF059669)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("profile_privacy_card"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = accent.copy(alpha = 0.14f),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPrivateAccount) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "خصوصية الحساب والرسائل",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (isPrivateAccount) {
                                        "حساب خاص — الأصدقاء فقط يمكنهم مراسلتك خاص"
                                    } else {
                                        "حساب مفتوح — يمكن لأي طالب مراسلتك خاص"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "حساب خاص (الأصدقاء فقط)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "يمنع أي شخص من إرسال رسائل خاصة لك قبل قبول طلب الصداقة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = isPrivateAccount,
                                onCheckedChange = { isPrivateAccount = it },
                                modifier = Modifier.testTag("profile_private_account_switch"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "الظهور في البحث والاقتراحات",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "السماح للطلاب بإيجادك عبر @username ومقترحات الأصدقاء",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = allowSearchByHandle,
                                onCheckedChange = { allowSearchByHandle = it },
                                modifier = Modifier.testTag("profile_allow_search_switch"),
                            )
                        }

                        OutlinedTextField(
                            value = bioDraft,
                            onValueChange = { if (it.length <= 160) bioDraft = it },
                            label = { Text("نبذة قصيرة تظهر عند الضغط على حسابك") },
                            maxLines = 2,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("profile_bio_input"),
                        )

                        Button(
                            onClick = {
                                onSavePrivacy(allowSearchByHandle, !isPrivateAccount, bioDraft)
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("profile_save_privacy_button"),
                        ) {
                            Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("حفظ إعدادات الخصوصية", fontWeight = FontWeight.Bold)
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

            // Truthful Live Two-Step Security Status Card
            item {
                val secBg = if (twoStepActive) PriorityLowBg else PriorityMediumBg
                val secTint = if (twoStepActive) PriorityLow else PriorityMedium
                Surface(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("user_security_banner"),
                    shape = RoundedCornerShape(20.dp),
                    color = secBg,
                    border = BorderStroke(1.dp, secTint.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = secTint.copy(alpha = 0.16f),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (twoStepActive) Icons.Filled.VerifiedUser else Icons.Filled.LockOpen,
                                    contentDescription = null,
                                    tint = secTint,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (twoStepActive) "التحقق بخطوتين مفعّل فعلياً" else "التحقق بخطوتين غير مفعّل بعد",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = secTint,
                            )
                            Text(
                                text = if (twoStepActive) {
                                    "التطبيق مقفول بـ PIN / البصمة • اضغط للإدارة أو القفل الفوري"
                                } else {
                                    "حسابك مرتبط بـ Google فقط — اضغط لتفعيل رمز PIN أو البصمة"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = null,
                            tint = secTint,
                        )
                    }
                }
            }

            // 2x2 Bento Quick-Tools Grid
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ProfileBentoTile(
                            icon = Icons.Filled.MenuBook,
                            title = "المكتبة",
                            subtitle = "كتب وملازم PDF",
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = onOpenLibrary,
                            modifier = Modifier.weight(1f),
                        )
                        ProfileBentoTile(
                            icon = Icons.Filled.PlayCircle,
                            title = "الفيديوهات",
                            subtitle = "يوتيوب ومرفوعات",
                            accent = Color(0xFFE11D48),
                            onClick = onOpenVideos,
                            modifier = Modifier.weight(1f).testTag("user_open_videos_row"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ProfileBentoTile(
                            icon = Icons.Filled.Draw,
                            title = "السبورة",
                            subtitle = "شرح وتسجيل MP4",
                            accent = Color(0xFF0F766E),
                            onClick = onOpenWhiteboard,
                            modifier = Modifier.weight(1f).testTag("user_open_whiteboard_row"),
                        )
                        ProfileBentoTile(
                            icon = Icons.Filled.Notifications,
                            title = if (unreadNotificationsCount > 0) "الإشعارات ($unreadNotificationsCount)" else "الإشعارات",
                            subtitle = "تذكيرات يومية",
                            accent = Color(0xFFEA580C),
                            badgeCount = unreadNotificationsCount,
                            onClick = onOpenNotifications,
                            modifier = Modifier.weight(1f).testTag("user_open_notifications_row"),
                        )
                    }
                    Surface(
                        onClick = onOpenVault,
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, Color(0xFF4F46E5).copy(alpha = 0.28f)),
                        shadowElevation = 1.5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_open_vault_row"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF4F46E5).copy(alpha = 0.10f),
                                            Color.Transparent,
                                        ),
                                    ),
                                )
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF4F46E5).copy(alpha = 0.15f),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Bookmark,
                                        contentDescription = null,
                                        tint = Color(0xFF4F46E5),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "محفوظاتي وملاحظاتي",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "خزنة سحابية لحفظ النصوص والصور والتسجيلات الصوتية",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = null,
                                tint = Color(0xFF4F46E5),
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenMyResults,
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, Color(0xFF0F766E).copy(alpha = 0.28f)),
                        shadowElevation = 1.5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_open_my_results_row"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF0F766E).copy(alpha = 0.11f),
                                            Color.Transparent,
                                        ),
                                    ),
                                )
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF0F766E).copy(alpha = 0.15f),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Assessment,
                                        contentDescription = null,
                                        tint = Color(0xFF0F766E),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "نتائجي ودرجاتي",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "نتائج الامتحانات الاختياري والمقالي وملاحظات التصحيح",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = null,
                                tint = Color(0xFF0F766E),
                            )
                        }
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
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = cardBorder,
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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

            // More Tools & Actions Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = cardBorder,
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = "أدوات وإعدادات أخرى",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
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
                            icon = Icons.Filled.Settings,
                            title = "إعدادات التطبيق والأمان",
                            subtitle = "التحقق بخطوتين، الميكروفون، المظهر، الخصوصية",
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
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = cardBorder,
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Private Account Verification & Security Fields
                        val filledCount = listOf(governorate, academicYear, address, phoneNumber).count { it.isNotBlank() }
                        val allFilled = filledCount == 4
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (allFilled) PriorityLowBg else PriorityMediumBg,
                            border = BorderStroke(
                                1.dp,
                                if (allFilled) PriorityLow.copy(alpha = 0.4f) else PriorityMedium.copy(alpha = 0.4f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (allFilled) Icons.Filled.VerifiedUser else Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = if (allFilled) PriorityLow else PriorityMedium,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (allFilled) {
                                                "بيانات تأمين الحساب مكتملة ومشفرة ($filledCount/4)"
                                            } else {
                                                "أكمل بياناتك لتأمين حسابك ($filledCount/4)"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (allFilled) PriorityLow else PriorityMedium,
                                        )
                                        Text(
                                            text = "محمية ومشفرة ولا تظهر لأي طالب آخر — لإدارة التطبيق فقط.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { filledCount / 4f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = if (allFilled) PriorityLow else PriorityMedium,
                                    trackColor = Color.Black.copy(alpha = 0.08f),
                                )
                            }
                        }

                        Text(
                            text = "السنة الدراسية *",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BaccalaureateDefaults.academicYears) { year ->
                                FilterChip(
                                    selected = academicYear == year,
                                    onClick = { academicYear = year },
                                    label = { Text(year) },
                                )
                            }
                        }

                        Text(
                            text = if (governorate.isNotBlank()) "المحافظة * ($governorate)" else "المحافظة *",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BaccalaureateDefaults.egyptGovernorates) { gov ->
                                FilterChip(
                                    selected = governorate == gov,
                                    onClick = { governorate = gov },
                                    label = { Text(gov) },
                                )
                            }
                        }

                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { input ->
                                phoneNumber = input.filter { it.isDigit() || it in "+()- " }.take(24)
                                phoneError = null
                            },
                            label = { Text("رقم الهاتف *") },
                            placeholder = { Text("01XXXXXXXXX") },
                            leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            isError = phoneError != null,
                            supportingText = phoneError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("user_phone_input"),
                            shape = RoundedCornerShape(14.dp),
                        )

                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it.take(200) },
                            label = { Text("العنوان التفصيلي *") },
                            placeholder = { Text("المدينة / الحي / الشارع") },
                            leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null) },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("user_address_input"),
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
                                val cleanPhone = phoneNumber.trim()
                                val digits = cleanPhone.count(Char::isDigit)
                                if (cleanPhone.isNotEmpty() && digits !in 7..20) {
                                    phoneError = "أدخل رقم هاتف صحيح (من 7 إلى 20 رقماً)."
                                    return@Button
                                }
                                val goal = dailyGoalText.toLongOrNull()?.coerceIn(15L, 720L) ?: 180L
                                val days = daysUntilExamText.toLongOrNull()?.coerceIn(1L, 730L) ?: 150L
                                val uid = profile?.userId.orEmpty()
                                if (uid.isNotBlank()) {
                                    SecureLocalVault.saveContactCache(
                                        context = context,
                                        userId = uid,
                                        governorate = governorate,
                                        academicYear = academicYear,
                                        address = address,
                                        phoneNumber = cleanPhone,
                                    )
                                }
                                onSaveProfile(
                                    displayName,
                                    track,
                                    goal,
                                    todayEpoch + days,
                                    schoolName.ifBlank { null },
                                    isDarkMode,
                                    governorate.trim(),
                                    academicYear.trim(),
                                    address.trim(),
                                    cleanPhone,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("user_save_profile_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("حفظ وتأمين البيانات", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Legal & About Info Card + Sponsor Banner + Sign Out
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = cardBorder,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 6.dp),
                        ) {
                            Text(
                                text = "عن التطبيق والسياسات",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                            Surface(
                                onClick = { onOpenLegalInfo(0) },
                                color = Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("user_open_terms_row"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Text("سياسة الاستخدام", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Surface(
                                onClick = { onOpenLegalInfo(1) },
                                color = Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("user_open_about_row"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(Icons.Filled.Info, contentDescription = null, tint = Color(0xFF0F766E), modifier = Modifier.size(20.dp))
                                    Text("من نحن", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Surface(
                                onClick = { onOpenLegalInfo(2) },
                                color = Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("user_open_privacy_row"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = Color(0xFF4F46E5), modifier = Modifier.size(20.dp))
                                    Text("سياسة الخصوصية", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    DeveloperSponsorCard()
                    OutlinedButton(
                        onClick = {
                            SecureLocalVault.clearAll(context)
                            showSignOutConfirm = true
                        },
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
                    if (profile?.useAdminPhoto == true) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "الإدارة قامت بتعيين صورة معتمدة لحسابك وتظهر حالياً في ملفك الشخصي.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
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
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            color = labelColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun ProfileBentoTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.5.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                if (badgeCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                    ) {
                        Text(
                            text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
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
