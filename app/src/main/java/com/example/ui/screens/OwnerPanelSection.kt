package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.WorkspacePremium
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.AccountCircle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import coil.compose.AsyncImage
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.encodeCompactExamImage
import com.example.utils.AppSecurityManager
import kotlinx.coroutines.launch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AccountStatus
import com.example.data.BaccalaureateDefaults
import com.example.data.Competition
import com.example.data.CompetitionEntry
import com.example.data.CompetitionQuestion
import com.example.data.CourseAccessCode
import com.example.data.FileBlobRepository
import com.example.data.ForumReport
import com.example.data.LibraryBook
import com.example.data.LiveAppConfig
import com.example.data.QuizDifficulty
import com.example.data.QuizQuestion
import com.example.data.StudyVideo
import com.example.data.SupportMessage
import com.example.data.SupportStatus
import com.example.data.SupportTicket
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.VideoCourse
import com.example.data.VideoUnit
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientStart
import com.example.ui.theme.PriorityHigh
import com.example.ui.theme.PriorityHighBg
import com.example.ui.theme.PriorityLow
import com.example.ui.theme.PriorityLowBg
import com.example.ui.theme.PriorityMedium
import com.example.ui.theme.PriorityMediumBg

@Composable
fun OwnerPanelSection(
    isPrimaryOwner: Boolean,
    liveConfig: LiveAppConfig,
    allUsersState: UiState<List<UserProfile>>,
    reportsState: UiState<List<ForumReport>>,
    onPublishLiveConfig: (
        title: String,
        msg: String,
        quote: String,
        changelog: String,
        aiEnabled: Boolean,
        pomoEnabled: Boolean,
        forumEnabled: Boolean,
        chatLocked: Boolean,
        forumWelcome: String,
        maintenance: Boolean,
        forceUpdateEnabled: Boolean,
        minRequiredVersionCode: Long,
        latestVersionName: String,
        updateUrl: String,
        updateMessage: String,
        nextVersion: Long,
    ) -> Unit,
    onPublishResource: (subject: String, title: String, summary: String, url: String?, published: Boolean) -> Unit,
    onUpdateUserStatus: (userId: String, status: AccountStatus) -> Unit,
    onUpdateUserNote: (userId: String, note: String) -> Unit,
    onSetUserModerator: (userId: String, email: String?, name: String, makeModerator: Boolean) -> Unit,
    onDeleteUserRecord: (userId: String) -> Unit,
    onResetUserTwoStep: (userId: String) -> Unit = {},
    onSetUserTwoStepPin: (userId: String, saltB64: String, hashB64: String, pinLength: Int, updatedAtMs: Long) -> Unit = { _, _, _, _, _ -> },
    onUpdateUserAvatar: (userId: String, adminPhotoBase64: String?, useAdminPhoto: Boolean) -> Unit = { _, _, _ -> },
    onUpdateReportStatus: (reportId: String, status: String) -> Unit,
    onDeleteReport: (reportId: String) -> Unit,
    onDeleteReportedContent: (ForumReport) -> Unit,
    competitionsState: UiState<List<Competition>> = UiState.Success(emptyList()),
    selectedCompetitionId: String? = null,
    competitionQuestionsState: UiState<List<CompetitionQuestion>> = UiState.Success(emptyList()),
    competitionLeaderboardState: UiState<List<CompetitionEntry>> = UiState.Success(emptyList()),
    isGeneratingAiQuestions: Boolean = false,
    onSelectCompetition: (String?) -> Unit = {},
    onCreateCompetition: (title: String, subject: String, description: String, track: String, timeLimitMinutes: Long) -> Unit = { _, _, _, _, _ -> },
    onToggleCompetitionActive: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteCompetition: (String) -> Unit = {},
    onAddCompetitionQuestion: (String, String, List<String>, Int, String, Long, Long, String, String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onUploadCompetitionQuestionsBatch: (String, List<QuizQuestion>, Long, Long) -> Unit = { _, _, _, _ -> },
    onGenerateCompetitionAiQuestions: (String, String, String, Int, QuizDifficulty, Long, Long) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteCompetitionQuestion: (String, String) -> Unit = { _, _ -> },
    onResetCompetitionEntry: (String, String) -> Unit = { _, _ -> },
    libraryBooksState: UiState<List<LibraryBook>> = UiState.Success(emptyList()),
    onSaveLibraryBook: (
        existingBookId: String?,
        title: String,
        subject: String,
        academicYear: String,
        grade: String,
        term: String,
        track: String,
        category: String,
        description: String,
        pdfUrl: String,
        pdfBlobId: String?,
        coverUrl: String?,
        coverBlobId: String?,
        coverTheme: String,
        fileSizeLabel: String?,
        pagesCount: Long,
        published: Boolean,
        onDone: () -> Unit,
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onToggleLibraryBookPublished: (LibraryBook) -> Unit = {},
    onDeleteLibraryBook: (String) -> Unit = {},
    blobRepository: FileBlobRepository? = null,
    externalSectionRequest: Pair<Int, Int>? = null,
    supportTickets: List<SupportTicket> = emptyList(),
    selectedSupportMessages: List<SupportMessage> = emptyList(),
    supportTicketsError: String? = null,
    onOpenSupportTicket: (String) -> Unit = {},
    onSendAdminSupportReply: (SupportTicket, String, (Boolean) -> Unit) -> Unit = { _, _, cb -> cb(false) },
    onUpdateSupportStatus: (String, SupportStatus) -> Unit = { _, _ -> },
    onDeleteSupportTicket: (String) -> Unit = {},
    onReloadSupportTickets: () -> Unit = {},
    courses: List<VideoCourse> = emptyList(),
    videoUnits: List<VideoUnit> = emptyList(),
    videos: List<StudyVideo> = emptyList(),
    videoSubjects: List<String> = emptyList(),
    courseCodes: List<CourseAccessCode> = emptyList(),
    codesError: String? = null,
    coursesLoadError: String? = null,
    onReloadCourses: () -> Unit = {},
    onObserveCourseCodes: (String) -> Unit = {},
    onAddCourseWithPricing: (String, String, String?, String?, String?, String?, Boolean, String, String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onUpdateCoursePricing: (VideoCourse, Boolean, String, String) -> Unit = { _, _, _, _ -> },
    onToggleSequentialLock: (VideoCourse, Boolean) -> Unit = { _, _ -> },
    onGenerateCourseCodes: (String, Int, Int, String, String) -> Unit = { _, _, _, _, _ -> },
    onToggleCodeActive: (CourseAccessCode) -> Unit = {},
    onDeleteCourseCode: (CourseAccessCode) -> Unit = {},
    onDeleteCourse: (VideoCourse) -> Unit = {},
    onOpenUnitsManager: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    coupons: List<com.example.data.CourseCoupon> = emptyList(),
    couponsError: String? = null,
    onObserveCoupons: () -> Unit = {},
    onCreateCoupon: (String, String, String, Int, Int, String) -> Unit = { _, _, _, _, _, _ -> },
    onToggleCouponActive: (com.example.data.CourseCoupon) -> Unit = {},
    onDeleteCoupon: (com.example.data.CourseCoupon) -> Unit = {},
    manualGrants: List<com.example.data.CourseManualGrant> = emptyList(),
    grantsError: String? = null,
    onObserveManualGrants: (String) -> Unit = {},
    onGrantCourseWithoutCode: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onRevokeManualGrant: (com.example.data.CourseManualGrant) -> Unit = {},
) {
    var activeSection by remember { mutableIntStateOf(0) }
    LaunchedEffect(externalSectionRequest?.first, externalSectionRequest?.second) {
        externalSectionRequest?.let { (sec, _) ->
            if (sec in 0..7) activeSection = sec
        }
    }

    val users = (allUsersState as? UiState.Success)?.data.orEmpty()
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()
    val openReportsCount = reports.count { it.status == "OPEN" }

    var bannerTitle by remember(liveConfig.bannerTitle) { mutableStateOf(liveConfig.bannerTitle) }
    var bannerMessage by remember(liveConfig.bannerMessage) { mutableStateOf(liveConfig.bannerMessage) }
    var dailyQuote by remember(liveConfig.dailyQuote) { mutableStateOf(liveConfig.dailyQuote) }
    var changelogNote by remember(liveConfig.changelogNote) { mutableStateOf(liveConfig.changelogNote) }
    var aiTutorEnabled by remember(liveConfig.aiTutorEnabled) { mutableStateOf(liveConfig.aiTutorEnabled) }
    var pomodoroEnabled by remember(liveConfig.pomodoroEnabled) { mutableStateOf(liveConfig.pomodoroEnabled) }
    var forumEnabled by remember(liveConfig.forumEnabled) { mutableStateOf(liveConfig.forumEnabled) }
    var chatLocked by remember(liveConfig.chatLocked) { mutableStateOf(liveConfig.chatLocked) }
    var forumWelcome by remember(liveConfig.forumWelcomeMessage) { mutableStateOf(liveConfig.forumWelcomeMessage) }
    var maintenanceMode by remember(liveConfig.maintenanceMode) { mutableStateOf(liveConfig.maintenanceMode) }
    var forceUpdateEnabled by remember(liveConfig.forceUpdateEnabled) { mutableStateOf(liveConfig.forceUpdateEnabled) }
    var minVersionCodeText by remember(liveConfig.minRequiredVersionCode) { mutableStateOf(liveConfig.minRequiredVersionCode.toString()) }
    var latestVersionName by remember(liveConfig.latestVersionName) { mutableStateOf(liveConfig.latestVersionName) }
    var updateUrl by remember(liveConfig.updateUrl) { mutableStateOf(liveConfig.updateUrl) }
    var updateMessage by remember(liveConfig.updateMessage) { mutableStateOf(liveConfig.updateMessage) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (isPrimaryOwner) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column {
            // Premium Owner / Admin Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = if (isPrimaryOwner) {
                                listOf(Color(0xFFB45309), Color(0xFFD97706), HeroGradientStart)
                            } else {
                                listOf(HeroGradientStart, HeroGradientEnd)
                            },
                        ),
                    )
                    .padding(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.size(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPrimaryOwner) Icons.Filled.WorkspacePremium else Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPrimaryOwner) "لوحة المالك الأساسي الكاملة" else "لوحة تحكم المشرف",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isPrimaryOwner) {
                                BaccalaureateDefaults.PRIMARY_OWNER_EMAIL
                            } else {
                                "تحكم في التطبيق والمحتوى والمستخدمين"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Organized 2x3 Admin Module Grid (all tools visible at a glance)
                val compCount = (competitionsState as? UiState.Success)?.data?.size ?: 0
                val booksCount = (libraryBooksState as? UiState.Success)?.data?.size ?: 0
                data class OwnerNavModule(
                    val index: Int,
                    val label: String,
                    val icon: ImageVector,
                    val badge: String?,
                    val isAlert: Boolean,
                    val testTag: String,
                )
                val modules = listOf(
                    OwnerNavModule(0, "التحكم العام", Icons.Filled.Tune, null, false, "owner_tab_config"),
                    OwnerNavModule(1, "المستخدمون", Icons.Filled.People, "${users.size}", false, "owner_tab_users"),
                    OwnerNavModule(2, "البلاغات", Icons.Filled.Flag, if (openReportsCount > 0) "$openReportsCount" else null, openReportsCount > 0, "owner_tab_reports"),
                    OwnerNavModule(3, "المصادر", Icons.Filled.LibraryBooks, null, false, "owner_tab_resources"),
                    OwnerNavModule(4, "المسابقات", Icons.Filled.EmojiEvents, if (compCount > 0) "$compCount" else null, false, "owner_tab_competitions"),
                    OwnerNavModule(5, "مكتبة PDF", Icons.Filled.PictureAsPdf, if (booksCount > 0) "$booksCount" else null, false, "owner_tab_library"),
                )
                val openSupportCount = supportTickets.count { it.statusEnum != SupportStatus.RESOLVED }
                val unreadSupportCount = supportTickets.count { it.unreadByAdmin }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    modules.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowItems.forEach { mod ->
                                val selected = activeSection == mod.index
                                Surface(
                                    onClick = { activeSection = mod.index },
                                    shape = RoundedCornerShape(16.dp),
                                    color = when {
                                        selected -> MaterialTheme.colorScheme.primaryContainer
                                        mod.isAlert -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = when {
                                            selected -> MaterialTheme.colorScheme.primary
                                            mod.isAlert -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                        },
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag(mod.testTag),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 10.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                            mod.isAlert -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                                            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                                                        },
                                                    ),
                                            ) {
                                                Icon(
                                                    imageVector = mod.icon,
                                                    contentDescription = mod.label,
                                                    modifier = Modifier.size(18.dp),
                                                    tint = when {
                                                        selected -> MaterialTheme.colorScheme.primary
                                                        mod.isAlert -> MaterialTheme.colorScheme.error
                                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                )
                                            }
                                            Text(
                                                text = mod.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (!mod.badge.isNullOrBlank()) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (mod.isAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.align(Alignment.TopEnd),
                                            ) {
                                                Text(
                                                    text = mod.badge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (mod.isAlert) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Prominent embedded Courses, Pricing & Codes module card
                val coursesSelected = activeSection == 7
                val paidCoursesCount = courses.count { it.paid }
                Surface(
                    onClick = { activeSection = 7 },
                    shape = RoundedCornerShape(16.dp),
                    color = if (coursesSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color(0xFF0284C7).copy(alpha = 0.08f)
                    },
                    border = BorderStroke(
                        width = if (coursesSelected) 1.5.dp else 1.dp,
                        color = if (coursesSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color(0xFF0284C7).copy(alpha = 0.35f)
                        },
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("owner_tab_courses"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayCircle,
                            contentDescription = null,
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الكورسات والأسعار وأكواد التفعيل",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "الكل: ${courses.size} • مدفوعة: $paidCoursesCount • إنشاء وتوليد الأكواد",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0284C7),
                        ) {
                            Text(
                                text = "${courses.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                // Full-width Support Center Admin Inbox Button
                val supportSelected = activeSection == 6
                val supportAlert = unreadSupportCount > 0 || openSupportCount > 0
                Surface(
                    onClick = { activeSection = 6 },
                    shape = RoundedCornerShape(16.dp),
                    color = when {
                        supportSelected -> MaterialTheme.colorScheme.primaryContainer
                        unreadSupportCount > 0 -> Color(0xFFFEF3C7)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    border = BorderStroke(
                        width = if (supportSelected || unreadSupportCount > 0) 1.5.dp else 1.dp,
                        color = when {
                            supportSelected -> MaterialTheme.colorScheme.primary
                            unreadSupportCount > 0 -> Color(0xFFD97706)
                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        },
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("owner_tab_support"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SupportAgent,
                            contentDescription = null,
                            tint = if (unreadSupportCount > 0) Color(0xFFB45309) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الرسائل المباشرة — الدعم الفني",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (supportAlert) "بانتظار رد: $openSupportCount • غير مقروءة: $unreadSupportCount" else "لا توجد رسائل جديدة حالياً",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (unreadSupportCount > 0) Color(0xFFB45309) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (openSupportCount > 0 || unreadSupportCount > 0) {
                            Surface(
                                shape = CircleShape,
                                color = if (unreadSupportCount > 0) Color(0xFFD97706) else MaterialTheme.colorScheme.primary,
                            ) {
                                Text(
                                    text = "${if (unreadSupportCount > 0) unreadSupportCount else openSupportCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }

                when (activeSection) {
                    0 -> {
                        OutlinedTextField(
                            value = bannerTitle,
                            onValueChange = { bannerTitle = it },
                            label = { Text("عنوان الإعلان المباشر") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )
                        OutlinedTextField(
                            value = bannerMessage,
                            onValueChange = { bannerMessage = it },
                            label = { Text("نص الإعلان لجميع الطلاب") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )
                        OutlinedTextField(
                            value = forumWelcome,
                            onValueChange = { forumWelcome = it },
                            label = { Text("رسالة الترحيب في المنتدى") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )
                        OutlinedTextField(
                            value = dailyQuote,
                            onValueChange = { dailyQuote = it },
                            label = { Text("رسالة التحفيز اليومية") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )
                        OutlinedTextField(
                            value = changelogNote,
                            onValueChange = { changelogNote = it },
                            label = { Text("ملاحظات التحديث السحابي") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )

                        ToggleRow("تفعيل المعلم الذكي AI", aiTutorEnabled) { aiTutorEnabled = it }
                        ToggleRow("تفعيل مؤقت التركيز بومودورو", pomodoroEnabled) { pomodoroEnabled = it }
                        ToggleRow("تفعيل منتدى الطلاب والمحادثة", forumEnabled) { forumEnabled = it }
                        ToggleRow("قفل المحادثة الجماعية (قراءة فقط)", chatLocked) { chatLocked = it }
                        ToggleRow("إظهار تنبيه الصيانة", maintenanceMode) { maintenanceMode = it }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "إعدادات التحديث الإجباري (إغلاق التطبيق حتى التحديث)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                                Text(
                                    text = "النسخة المثبّتة حالياً: v${BuildConfig.VERSION_NAME} (رقم النسخة Build: ${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                ToggleRow("إجبار الطلاب على التحديث قبل الاستخدام", forceUpdateEnabled) { forceUpdateEnabled = it }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = minVersionCodeText,
                                        onValueChange = { minVersionCodeText = it.filter(Char::isDigit).take(5) },
                                        label = { Text("أقل رقم نسخة") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    OutlinedTextField(
                                        value = latestVersionName,
                                        onValueChange = { if (it.length <= 30) latestVersionName = it },
                                        label = { Text("اسم الإصدار الجديد") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                }
                                OutlinedTextField(
                                    value = updateUrl,
                                    onValueChange = { if (it.length <= 400) updateUrl = it },
                                    label = { Text("رابط تحميل التحديث (https://...)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                OutlinedTextField(
                                    value = updateMessage,
                                    onValueChange = { if (it.length <= 400) updateMessage = it },
                                    label = { Text("رسالة التحديث للطلاب") },
                                    minLines = 2,
                                    maxLines = 3,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                if (forceUpdateEnabled && updateUrl.trim().isEmpty()) {
                                    Text(
                                        text = "تنبيه: يرجى وضع رابط تحميل APK / GitHub Releases حتى يعمل زر التحديث لدى الطلاب.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val parsedMinCode = minVersionCodeText.toLongOrNull()?.coerceIn(1L, 100000L) ?: 1L
                                onPublishLiveConfig(
                                    bannerTitle, bannerMessage, dailyQuote, changelogNote,
                                    aiTutorEnabled, pomodoroEnabled, forumEnabled, chatLocked,
                                    forumWelcome, maintenanceMode,
                                    forceUpdateEnabled, parsedMinCode, latestVersionName,
                                    updateUrl, updateMessage, liveConfig.configVersion + 1L,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("publish_live_config_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("نشر التحديث المباشر (v${liveConfig.configVersion + 1})")
                        }
                    }

                    1 -> OwnerUsersManager(
                        isPrimaryOwner = isPrimaryOwner,
                        allUsersState = allUsersState,
                        onUpdateStatus = onUpdateUserStatus,
                        onUpdateNote = onUpdateUserNote,
                        onSetModerator = onSetUserModerator,
                        onDeleteUser = onDeleteUserRecord,
                        onResetUserTwoStep = onResetUserTwoStep,
                        onSetUserTwoStepPin = onSetUserTwoStepPin,
                        onUpdateUserAvatar = onUpdateUserAvatar,
                    )

                    2 -> OwnerReportsManager(
                        reportsState = reportsState,
                        onUpdateStatus = onUpdateReportStatus,
                        onDeleteReport = onDeleteReport,
                        onDeleteContent = onDeleteReportedContent,
                        onModerateAuthor = onUpdateUserStatus,
                    )

                    3 -> OwnerPublishResourceForm(onPublishResource = onPublishResource)

                    4 -> OwnerCompetitionsTab(
                        competitionsState = competitionsState,
                        selectedCompetitionId = selectedCompetitionId,
                        questionsState = competitionQuestionsState,
                        leaderboardState = competitionLeaderboardState,
                        isGeneratingAi = isGeneratingAiQuestions,
                        onSelectCompetition = onSelectCompetition,
                        onCreateCompetition = onCreateCompetition,
                        onToggleCompetitionActive = onToggleCompetitionActive,
                        onDeleteCompetition = onDeleteCompetition,
                        onAddQuestion = onAddCompetitionQuestion,
                        onUploadQuestionsBatch = onUploadCompetitionQuestionsBatch,
                        onGenerateAiQuestions = onGenerateCompetitionAiQuestions,
                        onDeleteQuestion = onDeleteCompetitionQuestion,
                        onResetStudentEntry = onResetCompetitionEntry,
                        onNotify = onNotify,
                    )

                    5 -> OwnerLibraryTab(
                        booksState = libraryBooksState,
                        onSaveBook = onSaveLibraryBook,
                        onTogglePublished = onToggleLibraryBookPublished,
                        onDeleteBook = onDeleteLibraryBook,
                        blobRepository = blobRepository,
                        onNotify = onNotify,
                    )

                    6 -> AdminSupportSection(
                        tickets = supportTickets,
                        selectedMessages = selectedSupportMessages,
                        ticketsError = supportTicketsError,
                        onOpenTicket = onOpenSupportTicket,
                        onSendAdminReply = onSendAdminSupportReply,
                        onUpdateStatus = onUpdateSupportStatus,
                        onDeleteTicket = onDeleteSupportTicket,
                        onReload = onReloadSupportTickets,
                    )

                    7 -> AdminCoursesSection(
                        courses = courses,
                        units = videoUnits,
                        videos = videos,
                        subjects = videoSubjects,
                        courseCodes = courseCodes,
                        codesError = codesError,
                        coursesLoadError = coursesLoadError,
                        onReloadCourses = onReloadCourses,
                        onObserveCourseCodes = onObserveCourseCodes,
                        onAddCourseWithPricing = onAddCourseWithPricing,
                        onUpdateCoursePricing = onUpdateCoursePricing,
                        onToggleSequentialLock = onToggleSequentialLock,
                        onGenerateCourseCodes = onGenerateCourseCodes,
                        onToggleCodeActive = onToggleCodeActive,
                        onDeleteCourseCode = onDeleteCourseCode,
                        onDeleteCourse = onDeleteCourse,
                        onOpenUnitsManager = onOpenUnitsManager,
                        onNotify = onNotify,
                        allUsers = users,
                        coupons = coupons,
                        couponsError = couponsError,
                        onObserveCoupons = onObserveCoupons,
                        onCreateCoupon = onCreateCoupon,
                        onToggleCouponActive = onToggleCouponActive,
                        onDeleteCoupon = onDeleteCoupon,
                        manualGrants = manualGrants,
                        grantsError = grantsError,
                        onObserveManualGrants = onObserveManualGrants,
                        onGrantCourseWithoutCode = onGrantCourseWithoutCode,
                        onRevokeManualGrant = onRevokeManualGrant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun OwnerUsersManager(
    isPrimaryOwner: Boolean,
    allUsersState: UiState<List<UserProfile>>,
    onUpdateStatus: (String, AccountStatus) -> Unit,
    onUpdateNote: (String, String) -> Unit,
    onSetModerator: (String, String?, String, Boolean) -> Unit,
    onDeleteUser: (String) -> Unit,
    onResetUserTwoStep: (String) -> Unit,
    onSetUserTwoStepPin: (String, String, String, Int, Long) -> Unit,
    onUpdateUserAvatar: (String, String?, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    var noteTarget by remember { mutableStateOf<UserProfile?>(null) }
    var deleteTarget by remember { mutableStateOf<UserProfile?>(null) }
    var securityTarget by remember { mutableStateOf<UserProfile?>(null) }
    var avatarTarget by remember { mutableStateOf<UserProfile?>(null) }
    var avatarBusyUserId by remember { mutableStateOf<String?>(null) }
    var pendingAvatarUserId by remember { mutableStateOf<String?>(null) }

    val studentPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        val targetUid = pendingAvatarUserId
        pendingAvatarUserId = null
        if (uri == null || targetUid.isNullOrBlank()) return@rememberLauncherForActivityResult
        avatarBusyUserId = targetUid
        scope.launch {
            encodeCompactExamImage(context, uri, maxDimension = 320, maxBytes = 40_000)
                .onSuccess { b64 ->
                    onUpdateUserAvatar(targetUid, b64, true)
                    avatarTarget = null
                }
                .onFailure { err ->
                    Toast.makeText(context, err.message ?: "تعذر تجهيز الصورة.", Toast.LENGTH_SHORT).show()
                }
            avatarBusyUserId = null
        }
    }

    when (allUsersState) {
        UiState.Loading -> Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(strokeWidth = 2.dp)
        }

        is UiState.Error -> Text(allUsersState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

        is UiState.Success -> {
            val all = allUsersState.data
            val filtered = remember(all, search, filter) {
                all.filter { user ->
                    val matchesFilter = when (filter) {
                        "ACTIVE" -> user.accountStatusEnum == AccountStatus.ACTIVE
                        "MUTED" -> user.accountStatusEnum == AccountStatus.MUTED
                        "BANNED" -> user.accountStatusEnum == AccountStatus.BANNED
                        "MOD" -> user.roleEnum != UserRole.STUDENT
                        "VERIFIED" -> user.isContactVerified
                        "INCOMPLETE" -> !user.isContactVerified
                        else -> true
                    }
                    val q = search.trim()
                    val matchesSearch = q.isEmpty() ||
                        user.displayName.contains(q, ignoreCase = true) ||
                        user.email.orEmpty().contains(q, ignoreCase = true) ||
                        user.studentTrack.contains(q, ignoreCase = true) ||
                        user.governorate.orEmpty().contains(q, ignoreCase = true) ||
                        user.academicYear.orEmpty().contains(q, ignoreCase = true) ||
                        user.address.orEmpty().contains(q, ignoreCase = true) ||
                        user.phoneNumber.orEmpty().contains(q, ignoreCase = true)
                    matchesFilter && matchesSearch
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Mini KPI bar
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniCountBadge("الكل", all.size.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    MiniCountBadge("موثّق", all.count { it.isContactVerified }.toString(), PriorityLow, Modifier.weight(1f))
                    MiniCountBadge("مكتوم", all.count { it.accountStatusEnum == AccountStatus.MUTED }.toString(), PriorityMedium, Modifier.weight(1f))
                    MiniCountBadge("محظور", all.count { it.accountStatusEnum == AccountStatus.BANNED }.toString(), PriorityHigh, Modifier.weight(1f))
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("ابحث بالاسم أو الهاتف أو المحافظة أو السنة...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val chips = listOf(
                        "ALL" to "الكل",
                        "VERIFIED" to "بيانات مكتملة",
                        "INCOMPLETE" to "ناقص بيانات",
                        "ACTIVE" to "نشط",
                        "MUTED" to "مكتوم",
                        "BANNED" to "محظور",
                        "MOD" to "إشراف",
                    )
                    items(chips) { (key, label) ->
                        FilterChip(selected = filter == key, onClick = { filter = key }, label = { Text(label) })
                    }
                }

                if (filtered.isEmpty()) {
                    Text(
                        text = "لا توجد حسابات مطابقة للبحث الحالي.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    filtered.forEach { user ->
                        val isTargetPrimaryOwner = user.email == BaccalaureateDefaults.PRIMARY_OWNER_EMAIL || user.roleEnum == UserRole.OWNER
                        val statusColors = when (user.accountStatusEnum) {
                            AccountStatus.ACTIVE -> PriorityLowBg to PriorityLow
                            AccountStatus.MUTED -> PriorityMediumBg to PriorityMedium
                            AccountStatus.BANNED -> PriorityHighBg to PriorityHigh
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    val studentAdminBmp = rememberDecodedBase64Bitmap(
                                        if (user.useAdminPhoto) user.adminPhotoBase64 else null,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        when {
                                            studentAdminBmp != null -> Image(
                                                bitmap = studentAdminBmp.asImageBitmap(),
                                                contentDescription = "صورة ${user.displayName} من الإدارة",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(48.dp).clip(CircleShape),
                                            )
                                            !user.accountPhotoUrl.isNullOrBlank() -> AsyncImage(
                                                model = user.accountPhotoUrl,
                                                contentDescription = "صورة حساب ${user.displayName}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(48.dp).clip(CircleShape),
                                            )
                                            else -> AuthorAvatarCircle(
                                                name = user.displayName,
                                                size = 44.dp,
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(user.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            AuthorRoleBadge(role = user.roleEnum)
                                        }
                                        if (!user.email.isNullOrBlank()) {
                                            Text(user.email, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(
                                            text = "${user.studentTrack} • ${user.totalStudyMinutes} د تركيز • هدف ${user.dailyGoalMinutes} د",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(50), color = statusColors.first) {
                                        Text(
                                            text = user.accountStatusEnum.labelAr,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusColors.second,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }

                                // Private student verification & contact details (visible only to admins/owner)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        0.8.dp,
                                        if (user.isContactVerified) PriorityLow.copy(alpha = 0.4f)
                                        else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.VerifiedUser,
                                                    contentDescription = null,
                                                    tint = if (user.isContactVerified) PriorityLow else PriorityMedium,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                                Text(
                                                    text = if (user.isContactVerified) "بيانات تأمين الحساب (مكتملة)"
                                                    else "بيانات تأمين الحساب (${user.completedContactCount}/4)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (user.isContactVerified) PriorityLow else PriorityMedium,
                                                )
                                            }
                                        }
                                        val gov = user.governorate?.takeIf { it.isNotBlank() } ?: "غير مسجل"
                                        val year = user.academicYear?.takeIf { it.isNotBlank() } ?: "غير مسجلة"
                                        val addr = user.address?.takeIf { it.isNotBlank() } ?: "غير مسجل"
                                        val phone = user.phoneNumber?.takeIf { it.isNotBlank() }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(Icons.Filled.School, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                            Text(
                                                text = "السنة: $year",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                                            Text(
                                                text = "المحافظة: $gov • العنوان: $addr",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = PriorityLow)
                                                Text(
                                                    text = "الهاتف: ${phone ?: "غير مسجل"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (phone != null) FontWeight.Bold else FontWeight.Normal,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                            if (phone != null) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = {
                                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                            cm?.setPrimaryClip(ClipData.newPlainText("phone", phone))
                                                            Toast.makeText(context, "تم نسخ رقم الهاتف", Toast.LENGTH_SHORT).show()
                                                        },
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.ContentCopy,
                                                            contentDescription = "نسخ رقم الهاتف",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            val dialDigits = phone.filter { it.isDigit() || it == '+' }
                                                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dialDigits"))
                                                            runCatching { context.startActivity(dialIntent) }
                                                        },
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.Call,
                                                            contentDescription = "الاتصال بالطالب",
                                                            tint = PriorityLow,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (!user.adminNote.isNullOrBlank()) {
                                    Text(
                                        text = "ملاحظة: ${user.adminNote}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }

                                if (!isTargetPrimaryOwner) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item {
                                            OutlinedButton(
                                                onClick = { avatarTarget = user },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("owner_user_avatar_${user.userId}"),
                                            ) {
                                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(if (user.useAdminPhoto) "صورة مخصصة" else "الصورة", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        item {
                                            val muted = user.accountStatusEnum == AccountStatus.MUTED
                                            OutlinedButton(
                                                onClick = {
                                                    onUpdateStatus(
                                                        user.userId,
                                                        if (muted) AccountStatus.ACTIVE else AccountStatus.MUTED,
                                                    )
                                                },
                                                modifier = Modifier.height(48.dp),
                                            ) {
                                                Icon(Icons.Filled.VolumeOff, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(if (muted) "فك الكتم" else "كتم", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        item {
                                            val banned = user.accountStatusEnum == AccountStatus.BANNED
                                            OutlinedButton(
                                                onClick = {
                                                    onUpdateStatus(
                                                        user.userId,
                                                        if (banned) AccountStatus.ACTIVE else AccountStatus.BANNED,
                                                    )
                                                },
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = if (banned) PriorityLow else MaterialTheme.colorScheme.error,
                                                ),
                                                modifier = Modifier.height(48.dp),
                                            ) {
                                                Icon(if (banned) Icons.Filled.CheckCircle else Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(if (banned) "فك الحظر" else "حظر", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        if (isPrimaryOwner) {
                                            item {
                                                val isMod = user.roleEnum == UserRole.MODERATOR
                                                OutlinedButton(
                                                    onClick = {
                                                        onSetModerator(user.userId, user.email, user.displayName, !isMod)
                                                    },
                                                    modifier = Modifier.height(48.dp),
                                                ) {
                                                    Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(if (isMod) "إزالة إشراف" else "ترقية مشرف", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                        item {
                                            IconButton(onClick = { noteTarget = user }) {
                                                Icon(Icons.Filled.EditNote, contentDescription = "ملاحظة إدارية")
                                            }
                                        }
                                        if (isPrimaryOwner) {
                                            item {
                                                OutlinedButton(
                                                    onClick = { securityTarget = user },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("owner_user_security_${user.userId}"),
                                                ) {
                                                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("رمز الحماية", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                            item {
                                                IconButton(onClick = { deleteTarget = user }) {
                                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف سجل الحساب", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    noteTarget?.let { user ->
        var noteText by remember(user.userId) { mutableStateOf(user.adminNote ?: "") }
        AlertDialog(
            onDismissRequest = { noteTarget = null },
            title = { Text("ملاحظة إدارية: ${user.displayName}", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { if (it.length <= 300) noteText = it },
                    label = { Text("ملاحظة خاصة بالإدارة") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateNote(user.userId, noteText)
                    noteTarget = null
                }) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { noteTarget = null }) { Text("إلغاء") }
            },
        )
    }

    deleteTarget?.let { user ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("حذف سجل المستخدم؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف بيانات الملف الشخصي للحساب «${user.displayName}» وصلاحيات الإشراف إن وجدت. هل أنت متأكد؟") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteUser(user.userId)
                        deleteTarget = null
                    },
                ) { Text("حذف نهائي") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("إلغاء") }
            },
        )
    }

    securityTarget?.let { user ->
        var selectedLen by remember(user.userId) { mutableIntStateOf(6) }
        var pinInput by remember(user.userId) { mutableStateOf("") }
        var pinConfirm by remember(user.userId) { mutableStateOf("") }
        var pinError by remember(user.userId) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { securityTarget = null },
            title = { Text("إدارة حماية: ${user.displayName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "تسجيل الدخول الأساسي يتم عبر حساب Google، ولا يمكن لأي تطبيق تغيير كلمة مرور Google نفسها. يمكنك هنا كمالك تصفير أو تعيين رمز الحماية بخطوتين (PIN) الخاص بالتطبيق لهذا المستخدم عن بُعد.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            onResetUserTwoStep(user.userId)
                            securityTarget = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("owner_reset_user_two_step_button"),
                    ) {
                        Icon(Icons.Filled.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إيقاف القفل وتصفير الرمز عن بُعد")
                    }

                    HorizontalDivider()

                    Text(
                        text = "أو تعيين رمز حماية جديد مشفّر:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(6 to "6 أرقام", 4 to "4 أرقام").forEach { (len, label) ->
                            FilterChip(
                                selected = selectedLen == len,
                                onClick = {
                                    selectedLen = len
                                    if (pinInput.length > len) pinInput = pinInput.take(len)
                                    if (pinConfirm.length > len) pinConfirm = pinConfirm.take(len)
                                    pinError = null
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            if (it.length <= selectedLen) {
                                pinInput = it.filter { c -> c.isDigit() }
                                pinError = null
                            }
                        },
                        label = { Text("الرمز الجديد ($selectedLen أرقام)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("owner_new_user_pin_input"),
                    )
                    OutlinedTextField(
                        value = pinConfirm,
                        onValueChange = {
                            if (it.length <= selectedLen) {
                                pinConfirm = it.filter { c -> c.isDigit() }
                                pinError = null
                            }
                        },
                        label = { Text("تأكيد الرمز ($selectedLen أرقام)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("owner_confirm_user_pin_input"),
                    )
                    pinError?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            pinInput.length != selectedLen -> pinError = "أدخل $selectedLen أرقام بالضبط."
                            pinInput != pinConfirm -> pinError = "الرمزان غير متطابقين."
                            else -> {
                                val payload = AppSecurityManager.get(context).createOwnerPinPayload(pinInput)
                                if (payload != null) {
                                    onSetUserTwoStepPin(
                                        user.userId,
                                        payload.saltB64,
                                        payload.hashB64,
                                        payload.pinLength,
                                        payload.updatedAtMs,
                                    )
                                    securityTarget = null
                                } else {
                                    pinError = "تعذر تشفير الرمز، حاول مرة أخرى."
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("owner_save_user_pin_button"),
                ) { Text("تعيين الرمز") }
            },
            dismissButton = {
                TextButton(onClick = { securityTarget = null }) { Text("إغلاق") }
            },
        )
    }
    avatarTarget?.let { user ->
        val adminBmp = rememberDecodedBase64Bitmap(user.adminPhotoBase64)
        val isBusy = avatarBusyUserId == user.userId
        AlertDialog(
            onDismissRequest = { if (!isBusy) avatarTarget = null },
            title = { Text("صورة الطالب: ${user.displayName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            user.useAdminPhoto && adminBmp != null -> Image(
                                bitmap = adminBmp.asImageBitmap(),
                                contentDescription = "الصورة المخصصة الحالية",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(92.dp).clip(CircleShape),
                            )
                            !user.accountPhotoUrl.isNullOrBlank() -> AsyncImage(
                                model = user.accountPhotoUrl,
                                contentDescription = "صورة حساب الطالب",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(92.dp).clip(CircleShape),
                            )
                            else -> AuthorAvatarCircle(name = user.displayName, size = 84.dp)
                        }
                    }
                    Text(
                        text = if (user.useAdminPhoto) "المصدر الحالي: صورة معيّنة من الإدارة" else if (!user.accountPhotoUrl.isNullOrBlank()) "المصدر الحالي: صورة حساب Google" else "المصدر الحالي: الأحرف الأولى (لا توجد صورة حساب)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        enabled = !isBusy,
                        onClick = {
                            pendingAvatarUserId = user.userId
                            studentPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("owner_pick_student_photo_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("جارٍ رفع الصورة...")
                        } else {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("رفع صورة من جهازي")
                        }
                    }
                    if (user.useAdminPhoto) {
                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = {
                                onUpdateUserAvatar(user.userId, user.adminPhotoBase64, false)
                                avatarTarget = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("owner_revert_student_photo_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("التبديل لصورة حساب الطالب")
                        }
                    }
                    if (!user.adminPhotoBase64.isNullOrBlank()) {
                        TextButton(
                            enabled = !isBusy,
                            onClick = {
                                onUpdateUserAvatar(user.userId, "", false)
                                avatarTarget = null
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("حذف الصورة المخصصة نهائياً")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(enabled = !isBusy, onClick = { avatarTarget = null }) { Text("إغلاق") }
            },
        )
    }
}

@Composable
private fun MiniCountBadge(label: String, count: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.1f),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(count, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
        }
    }
}

@Composable
private fun OwnerReportsManager(
    reportsState: UiState<List<ForumReport>>,
    onUpdateStatus: (String, String) -> Unit,
    onDeleteReport: (String) -> Unit,
    onDeleteContent: (ForumReport) -> Unit,
    onModerateAuthor: (String, AccountStatus) -> Unit,
) {
    when (reportsState) {
        UiState.Loading -> Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(strokeWidth = 2.dp)
        }

        is UiState.Error -> Text(reportsState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

        is UiState.Success -> {
            val reports = reportsState.data
            if (reports.isEmpty()) {
                Text(
                    text = "لا توجد بلاغات حالياً — مجتمع الطلاب آمن ومنظم!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    reports.forEach { report ->
                        val isOpen = report.status == "OPEN"
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isOpen) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, if (isOpen) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = when (report.targetType) {
                                            "MESSAGE" -> "بلاغ رسالة محادثة"
                                            "REPLY" -> "بلاغ رد في المنتدى"
                                            "SPACE" -> "بلاغ قناة أو جروب"
                                            "SPACE_MESSAGE" -> "بلاغ رسالة داخل قناة/جروب"
                                            "USER" -> "بلاغ مستخدم"
                                            else -> "بلاغ منشور"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isOpen) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(report.status, style = MaterialTheme.typography.labelSmall)
                                }
                                Text("المُبلَّغ عنه: ${report.targetAuthorName} • المُبلِّغ: ${report.reporterName}", style = MaterialTheme.typography.labelSmall)
                                Text("السبب: ${report.reason}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                if (report.targetSnippet.isNotBlank()) {
                                    Text("«${report.targetSnippet}»", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item {
                                        OutlinedButton(onClick = { onDeleteContent(report); onUpdateStatus(report.id, "RESOLVED") }, modifier = Modifier.height(48.dp)) {
                                            Text("حذف المحتوى", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    item {
                                        OutlinedButton(onClick = { onModerateAuthor(report.targetAuthorId, AccountStatus.MUTED); onUpdateStatus(report.id, "RESOLVED") }, modifier = Modifier.height(48.dp)) {
                                            Text("كتم الكاتب", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    item {
                                        OutlinedButton(onClick = { onUpdateStatus(report.id, "DISMISSED") }, modifier = Modifier.height(48.dp)) {
                                            Text("تجاهل", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    item {
                                        IconButton(onClick = { onDeleteReport(report.id) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف البلاغ")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerPublishResourceForm(
    onPublishResource: (subject: String, title: String, summary: String, url: String?, published: Boolean) -> Unit,
) {
    var resSubject by remember { mutableStateOf(BaccalaureateDefaults.subjects.first()) }
    var resTitle by remember { mutableStateOf("") }
    var resSummary by remember { mutableStateOf("") }
    var resUrl by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("نشر نصيحة / مصدر جديد للطلاب", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(BaccalaureateDefaults.subjects) { subj ->
                FilterChip(selected = resSubject == subj, onClick = { resSubject = subj }, label = { Text(subj) })
            }
        }
        OutlinedTextField(
            value = resTitle,
            onValueChange = { resTitle = it },
            label = { Text("عنوان المصدر أو الملخص") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )
        OutlinedTextField(
            value = resSummary,
            onValueChange = { resSummary = it },
            label = { Text("نص النصيحة أو الوصف") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )
        OutlinedTextField(
            value = resUrl,
            onValueChange = { resUrl = it },
            label = { Text("رابط خارجي (اختياري)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )
        Button(
            onClick = {
                if (resTitle.isNotBlank() && resSummary.isNotBlank()) {
                    onPublishResource(resSubject, resTitle, resSummary, resUrl.ifBlank { null }, true)
                    resTitle = ""
                    resSummary = ""
                    resUrl = ""
                }
            },
            enabled = resTitle.isNotBlank() && resSummary.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("publish_resource_button"),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("نشر المصدر للطلاب")
        }
    }
}
