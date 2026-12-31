package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import com.example.data.CourseAttachment
import com.example.data.FileBlobRepository
import com.example.data.ForumReport
import com.example.data.LibraryBook
import com.example.data.LiveAppConfig
import com.example.data.PublicResource
import com.example.data.QuizDifficulty
import com.example.data.QuizQuestion
import com.example.data.StudyVideo
import com.example.data.SupportMessage
import com.example.data.SupportStatus
import com.example.data.SupportTicket
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.VideoCourse
import com.example.data.VideoUnit
import com.example.ui.components.DeveloperSponsorCard
import com.example.ui.components.LiveCloudBadge
import com.example.ui.components.SubjectChipBadge
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientStart
import com.example.utils.currentEpochDay
import kotlin.math.max

@Composable
fun ControlPanelScreen(
    profileState: UiState<UserProfile?>,
    liveConfigState: UiState<LiveAppConfig>,
    resourcesState: UiState<List<PublicResource>>,
    allUsersState: UiState<List<UserProfile>>,
    reportsState: UiState<List<ForumReport>>,
    isAdmin: Boolean,
    isPrimaryOwner: Boolean,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onSaveProfile: (name: String, track: String, goalMinutes: Long, examEpochDays: Long, school: String?, darkMode: Boolean) -> Unit,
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
    onCheckForUpdate: () -> Unit = {},
    onPublishResource: (subject: String, title: String, summary: String, url: String?, published: Boolean) -> Unit,
    onDeleteResource: (String) -> Unit,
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
    onNotify: (String) -> Unit = {},
    sheetMessage: String? = null,
    onOpenSettings: () -> Unit = {},
    onOpenWhiteboard: () -> Unit = {},
    onOpenExams: () -> Unit = {},
    // كورسات الفيديوهات: الوحدات والدروس والملفات والرفع.
    videoUnits: List<VideoUnit> = emptyList(),
    videos: List<StudyVideo> = emptyList(),
    videoSubjects: List<String> = emptyList(),
    courses: List<VideoCourse> = emptyList(),
    onAddCourse: (String, String, String?, String?, String?, String?) -> Unit = { _, _, _, _, _, _ -> },
    onRenameCourse: (VideoCourse, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onDeleteCourse: (VideoCourse) -> Unit = {},
    onMoveCourse: (VideoCourse, Boolean) -> Unit = { _, _ -> },
    onSetCourseCover: (VideoCourse, String?) -> Unit = { _, _ -> },
    onAddSubject: (String) -> Unit = {},
    onAddUnitToCourse: (VideoCourse, String) -> Unit = { _, _ -> },
    onAddUnit: (subject: String, title: String) -> Unit = { _, _ -> },
    onRenameUnit: (VideoUnit, String) -> Unit = { _, _ -> },
    onDeleteUnit: (VideoUnit) -> Unit = {},
    onMoveUnit: (VideoUnit, Boolean) -> Unit = { _, _ -> },
    onMoveLesson: (StudyVideo, Boolean) -> Unit = { _, _ -> },
    onMoveLessonToUnit: (StudyVideo, String?) -> Unit = { _, _ -> },
    onDeleteVideo: (StudyVideo) -> Unit = {},
    onAddLessonToUnit: (VideoCourse, VideoUnit, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onUploadLessonToUnit: (VideoCourse, VideoUnit, String, Context, Uri, String, String, String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onAddCourseAttachmentUrl: (VideoCourse, String, String) -> Unit = { _, _, _ -> },
    onUploadCourseAttachmentFile: (Context, VideoCourse, Uri, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteCourseAttachment: (VideoCourse, CourseAttachment) -> Unit = { _, _ -> },
    onImportBac2027Pack: () -> Unit = {},
    isUploadingVideo: Boolean = false,
    videoUploadProgress: Float? = null,
    videoUploadStatusLabel: String = "",
    coursesLoadError: String? = null,
    onReloadCourses: () -> Unit = {},
    onAddCourseWithPricing: (String, String, String?, String?, String?, String?, Boolean, String, String) -> Unit = { t, s, c, d, tn, tb, _, _, _ -> onAddCourse(t, s, c, d, tn, tb) },
    onUpdateCoursePricing: (VideoCourse, Boolean, String, String) -> Unit = { _, _, _, _ -> },
    onToggleSequentialLock: (VideoCourse, Boolean) -> Unit = { _, _ -> },
    courseCodes: List<CourseAccessCode> = emptyList(),
    codesError: String? = null,
    onObserveCourseCodes: (String) -> Unit = {},
    onGenerateCourseCodes: (String, Int, Int, String, String) -> Unit = { _, _, _, _, _ -> },
    onToggleCodeActive: (CourseAccessCode) -> Unit = {},
    onDeleteCourseCode: (CourseAccessCode) -> Unit = {},
    supportTickets: List<SupportTicket> = emptyList(),
    selectedSupportMessages: List<SupportMessage> = emptyList(),
    supportTicketsError: String? = null,
    onOpenSupportTicket: (String) -> Unit = {},
    onSendAdminSupportReply: (SupportTicket, String, (Boolean) -> Unit) -> Unit = { _, _, cb -> cb(false) },
    onUpdateSupportStatus: (String, SupportStatus) -> Unit = { _, _ -> },
    onDeleteSupportTicket: (String) -> Unit = {},
    onReloadSupportTickets: () -> Unit = {},
    onOpenSupport: () -> Unit = {},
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
    onShareReport: () -> Unit = {},
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    val liveConfig = (liveConfigState as? UiState.Success)?.data ?: LiveAppConfig()
    val resources = (resourcesState as? UiState.Success)?.data.orEmpty()
    val usersCount = (allUsersState as? UiState.Success)?.data?.size ?: 0
    val openReportsCount = (reportsState as? UiState.Success)?.data?.count { it.status == "OPEN" } ?: 0
    val booksCount = (libraryBooksState as? UiState.Success)?.data?.size ?: 0
    val compsCount = (competitionsState as? UiState.Success)?.data?.size ?: 0
    val hasNewerVersion = liveConfig.minRequiredVersionCode > BuildConfig.VERSION_CODE.toLong()

    var showVideoUnitsAdmin by remember { mutableStateOf(false) }
    var activeTab by remember(isAdmin) { mutableIntStateOf(0) }
    var ownerJumpToken by remember { mutableIntStateOf(0) }
    var ownerJumpRequest by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    fun jumpToOwnerSection(section: Int) {
        activeTab = 0
        ownerJumpToken++
        ownerJumpRequest = section to ownerJumpToken
    }

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "طالب بكالوريا") }
    var track by remember(profile?.studentTrack) { mutableStateOf(profile?.studentTrack ?: BaccalaureateDefaults.tracks.first()) }
    var dailyGoalText by remember(profile?.dailyGoalMinutes) { mutableStateOf((profile?.dailyGoalMinutes ?: 180L).toString()) }
    var schoolName by remember(profile?.schoolName) { mutableStateOf(profile?.schoolName ?: "") }
    val todayEpoch = remember { currentEpochDay() }
    val initialDaysLeft = remember(profile?.examDateEpochDays) {
        if ((profile?.examDateEpochDays ?: 0L) > 0L) {
            max(1L, (profile?.examDateEpochDays ?: todayEpoch) - todayEpoch)
        } else {
            150L
        }
    }
    var daysUntilExamText by remember(initialDaysLeft) { mutableStateOf(initialDaysLeft.toString()) }

    if (showVideoUnitsAdmin) {
        VideoUnitsAdminSheet(
            subjects = videoSubjects,
            initialSubject = videoSubjects.firstOrNull().orEmpty(),
            courses = courses,
            onAddCourse = onAddCourse,
            onAddCourseWithPricing = onAddCourseWithPricing,
            onUpdateCoursePricing = onUpdateCoursePricing,
            courseCodes = courseCodes,
            codesError = codesError,
            onObserveCourseCodes = onObserveCourseCodes,
            onGenerateCourseCodes = onGenerateCourseCodes,
            onToggleCodeActive = onToggleCodeActive,
            onDeleteCourseCode = onDeleteCourseCode,
            onRenameCourse = onRenameCourse,
            onDeleteCourse = onDeleteCourse,
            onMoveCourse = onMoveCourse,
            onSetCourseCover = onSetCourseCover,
            onAddSubject = onAddSubject,
            onAddUnit = onAddUnitToCourse,
            units = videoUnits,
            videos = videos,
            onRenameUnit = onRenameUnit,
            onDeleteUnit = onDeleteUnit,
            onMoveUnit = onMoveUnit,
            onMoveLesson = onMoveLesson,
            onMoveLessonToUnit = onMoveLessonToUnit,
            onDeleteLesson = onDeleteVideo,
            onAddLessonToUnit = onAddLessonToUnit,
            onUploadLessonToUnit = { course, unit, title, uri, name, mime, duration ->
                onUploadLessonToUnit(course, unit, title, context, uri, name, mime, duration)
            },
            onAddCourseAttachmentUrl = onAddCourseAttachmentUrl,
            onUploadCourseAttachmentFile = { course, uri, title, fileName, mime ->
                onUploadCourseAttachmentFile(context, course, uri, title, fileName, mime)
            },
            onDeleteCourseAttachment = onDeleteCourseAttachment,
            onImportBac2027Pack = onImportBac2027Pack,
            isUploading = isUploadingVideo,
            uploadProgress = videoUploadProgress,
            uploadStatusLabel = videoUploadStatusLabel,
            loadError = coursesLoadError,
            onRetryLoad = onReloadCourses,
            onDismiss = { showVideoUnitsAdmin = false },
            message = sheetMessage,
        )
        return
    }

    val tabLabels = if (isAdmin) {
        listOf("الإدارة", "حسابي وأهدافي", "التطبيق والتحديثات")
    } else {
        listOf("حسابي وأهدافي", "التحديثات والنصائح")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Unified Executive Hero Command Banner with Live KPI Row
            item(key = "hero_banner") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.linearGradient(
                                colors = if (isPrimaryOwner) {
                                    listOf(Color(0xFF92400E), Color(0xFFB45309), HeroGradientStart)
                                } else {
                                    listOf(HeroGradientStart, HeroGradientEnd)
                                },
                            ),
                        )
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = when {
                                            isPrimaryOwner -> Icons.Filled.WorkspacePremium
                                            isAdmin -> Icons.Filled.AdminPanelSettings
                                            else -> Icons.Filled.Person
                                        },
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        isPrimaryOwner -> "مركز تحكم المالك"
                                        isAdmin -> "لوحة تحكم المشرف"
                                        else -> "لوحة الطالب وحسابي"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (isAdmin) {
                                        "إدارة الكورسات، المستخدمين، التحديثات والمكتبة في مكان واحد"
                                    } else {
                                        "تابع أهدافك اليومية وتحديثات التطبيق السحابية"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                    maxLines = 2,
                                )
                            }
                            LiveCloudBadge(configVersion = liveConfig.configVersion)
                        }

                        if (isAdmin) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HeroStatChip(
                                    value = "${courses.size}",
                                    label = "الكورسات",
                                    modifier = Modifier.weight(1f),
                                    onClick = { showVideoUnitsAdmin = true },
                                )
                                HeroStatChip(
                                    value = "${videos.size}",
                                    label = "الدروس",
                                    modifier = Modifier.weight(1f),
                                    onClick = { showVideoUnitsAdmin = true },
                                )
                                HeroStatChip(
                                    value = "$usersCount",
                                    label = "المستخدمون",
                                    modifier = Modifier.weight(1f),
                                    onClick = { jumpToOwnerSection(1) },
                                )
                                HeroStatChip(
                                    value = "$openReportsCount",
                                    label = "البلاغات",
                                    highlightAlert = openReportsCount > 0,
                                    modifier = Modifier.weight(1f),
                                    onClick = { jumpToOwnerSection(2) },
                                )
                            }
                        }
                    }
                }
            }

            // 2. Clean Segmented Navigation Tabs
            item(key = "segmented_tabs") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        tabLabels.forEachIndexed { idx, label ->
                            val selected = activeTab == idx
                            Surface(
                                onClick = { activeTab = idx },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (selected) 2.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("control_tab_$idx"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Organized Tab Content
            if (isAdmin && activeTab == 0) {
                // 2x2 Quick Management Hub Grid
                item(key = "quick_hub_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            QuickHubCard(
                                title = "كورسات الفيديوهات",
                                subtitle = "${courses.size} كورس • مدفوعة: ${courses.count { it.paid }}",
                                icon = Icons.Filled.PlayCircle,
                                accentColor = Color(0xFF0284C7),
                                onClick = { jumpToOwnerSection(7) },
                                modifier = Modifier.weight(1f).testTag("control_video_units_card"),
                            )
                            QuickHubCard(
                                title = "مكتبة PDF",
                                subtitle = "$booksCount كتاب وملزمة",
                                icon = Icons.Filled.PictureAsPdf,
                                accentColor = Color(0xFF059669),
                                onClick = { jumpToOwnerSection(5) },
                                modifier = Modifier.weight(1f).testTag("control_quick_library"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            QuickHubCard(
                                title = "المسابقات والأسئلة",
                                subtitle = "$compsCount مسابقة نشطة",
                                icon = Icons.Filled.EmojiEvents,
                                accentColor = Color(0xFFD97706),
                                onClick = { jumpToOwnerSection(4) },
                                modifier = Modifier.weight(1f).testTag("control_quick_competitions"),
                            )
                            QuickHubCard(
                                title = "إدارة المستخدمين",
                                subtitle = "$usersCount حساب مسجّل",
                                icon = Icons.Filled.People,
                                accentColor = Color(0xFF7C3AED),
                                onClick = { jumpToOwnerSection(1) },
                                modifier = Modifier.weight(1f).testTag("control_quick_users"),
                            )
                        }
                        // Quick Studio & Settings Action Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onOpenWhiteboard,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("control_open_whiteboard"),
                            ) {
                                Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("السبورة الذكية", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenSettings,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_app_settings_button"),
                            ) {
                                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("الإعدادات", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Button(
                            onClick = onOpenExams,
                            shape = RoundedCornerShape(14.dp),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF4F46E5),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("control_quick_exams"),
                        ) {
                            Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("إدارة الامتحانات (اختياري • مقالي • تصحيح AI)", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                        }
                        val unreadSupport = supportTickets.count { it.unreadByAdmin }
                        val openSupport = supportTickets.count { it.statusEnum != SupportStatus.RESOLVED }
                        OutlinedButton(
                            onClick = { jumpToOwnerSection(6) },
                            shape = RoundedCornerShape(14.dp),
                            border = if (unreadSupport > 0) BorderStroke(1.5.dp, Color(0xFFD97706)) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("control_quick_support"),
                        ) {
                            Icon(
                                Icons.Filled.SupportAgent,
                                contentDescription = null,
                                tint = if (unreadSupport > 0) Color(0xFFD97706) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (openSupport > 0 || unreadSupport > 0) {
                                    "رسائل الدعم المباشرة (بانتظار رد: $openSupport • جديد: $unreadSupport)"
                                } else {
                                    "رسائل الدعم المباشرة — المحادثات"
                                },
                                fontWeight = if (unreadSupport > 0) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Owner / Admin Full Control Section
                item(key = "owner_panel_section") {
                    OwnerPanelSection(
                        isPrimaryOwner = isPrimaryOwner,
                        liveConfig = liveConfig,
                        allUsersState = allUsersState,
                        reportsState = reportsState,
                        onPublishLiveConfig = onPublishLiveConfig,
                        onPublishResource = onPublishResource,
                        onUpdateUserStatus = onUpdateUserStatus,
                        onUpdateUserNote = onUpdateUserNote,
                        onSetUserModerator = onSetUserModerator,
                        onDeleteUserRecord = onDeleteUserRecord,
                        onResetUserTwoStep = onResetUserTwoStep,
                        onSetUserTwoStepPin = onSetUserTwoStepPin,
                        onUpdateUserAvatar = onUpdateUserAvatar,
                        onUpdateReportStatus = onUpdateReportStatus,
                        onDeleteReport = onDeleteReport,
                        onDeleteReportedContent = onDeleteReportedContent,
                        competitionsState = competitionsState,
                        selectedCompetitionId = selectedCompetitionId,
                        competitionQuestionsState = competitionQuestionsState,
                        competitionLeaderboardState = competitionLeaderboardState,
                        isGeneratingAiQuestions = isGeneratingAiQuestions,
                        onSelectCompetition = onSelectCompetition,
                        onCreateCompetition = onCreateCompetition,
                        onToggleCompetitionActive = onToggleCompetitionActive,
                        onDeleteCompetition = onDeleteCompetition,
                        onAddCompetitionQuestion = onAddCompetitionQuestion,
                        onUploadCompetitionQuestionsBatch = onUploadCompetitionQuestionsBatch,
                        onGenerateCompetitionAiQuestions = onGenerateCompetitionAiQuestions,
                        onDeleteCompetitionQuestion = onDeleteCompetitionQuestion,
                        onResetCompetitionEntry = onResetCompetitionEntry,
                        libraryBooksState = libraryBooksState,
                        onSaveLibraryBook = onSaveLibraryBook,
                        onToggleLibraryBookPublished = onToggleLibraryBookPublished,
                        onDeleteLibraryBook = onDeleteLibraryBook,
                        blobRepository = blobRepository,
                        externalSectionRequest = ownerJumpRequest,
                        supportTickets = supportTickets,
                        selectedSupportMessages = selectedSupportMessages,
                        supportTicketsError = supportTicketsError,
                        onOpenSupportTicket = onOpenSupportTicket,
                        onSendAdminSupportReply = onSendAdminSupportReply,
                        onUpdateSupportStatus = onUpdateSupportStatus,
                        onDeleteSupportTicket = onDeleteSupportTicket,
                        onReloadSupportTickets = onReloadSupportTickets,
                        courses = courses,
                        videoUnits = videoUnits,
                        videos = videos,
                        videoSubjects = videoSubjects,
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
                        onOpenUnitsManager = { showVideoUnitsAdmin = true },
                        onNotify = onNotify,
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

            // Profile & Study Goals Tab
            val isProfileTab = (!isAdmin && activeTab == 0) || (isAdmin && activeTab == 1)
            if (isProfileTab) {
                item(key = "profile_goals_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "بيانات الطالب وأهداف المذاكرة",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text("الاسم") },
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onToggleDarkMode(!isDarkMode) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Filled.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Text("الوضع الليلي", style = MaterialTheme.typography.bodyMedium)
                                Spacer(modifier = Modifier.weight(1f))
                                Switch(
                                    checked = isDarkMode,
                                    onCheckedChange = onToggleDarkMode,
                                    modifier = Modifier.testTag("dark_mode_switch"),
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
                                    .testTag("save_profile_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("حفظ الإعدادات", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                item(key = "profile_actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenWhiteboard,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("فتح السبورة التفاعلية")
                        }
                        OutlinedButton(
                            onClick = onShareReport,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("share_report_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("مشاركة تقرير المذاكرة والمتراكم")
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تسجيل الخروج من الحساب")
                        }
                    }
                }
            }

            // App, Updates & Curated Resources Tab
            val isAppTab = (!isAdmin && activeTab == 1) || (isAdmin && activeTab == 2)
            if (isAppTab) {
                item(key = "app_settings_entry") {
                    PanelActionCard(
                        title = "إعدادات التطبيق والأذونات",
                        subtitle = "الميكروفون، الإشعارات، المظهر وحجم الخط",
                        icon = Icons.Filled.Settings,
                        onClick = onOpenSettings,
                        testTag = "open_app_settings_button",
                    )
                }

                item(key = "support_center_entry") {
                    PanelActionCard(
                        title = "الدعم الفني المباشر",
                        subtitle = "رسائل مباشرة فورية مع المساعد الذكي أو فريق الدعم",
                        icon = Icons.Filled.SupportAgent,
                        onClick = onOpenSupport,
                        testTag = "open_support_center_button",
                    )
                }

                item(key = "ota_update_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        ),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "نسخة التطبيق ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) • السحابة v${liveConfig.configVersion}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = liveConfig.changelogNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            if (hasNewerVersion && isPrimaryOwner && liveConfig.forceUpdateEnabled) {
                                Text(
                                    text = "تنبيه المالك: وضع التحديث الإجباري مفعّل الآن للطلاب (أنت تتخطاه كمالك أساسي).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onCheckForUpdate,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("check_update_button"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("التحقق من التحديث", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (hasNewerVersion) {
                                    Button(
                                        onClick = onCheckForUpdate,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Text("تحديث", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "resources_header") {
                    PanelSectionHeader(
                        title = "مكتبة النصائح والتحديثات السحابية",
                        subtitle = "ملخصات ونصائح منشورة من اللوحة، بتظهر لكل الطلبة",
                        icon = Icons.Filled.LibraryBooks,
                    )
                }

                if (resources.isEmpty()) {
                    item(key = "resources_empty") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "ستظهر هنا الملخصات والنصائح المنشورة مباشرة من لوحة التحكم السحابية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                } else {
                    items(resources, key = { it.id }) { resource ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    SubjectChipBadge(subject = resource.subject)
                                    Text(resource.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        resource.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (!resource.url.isNullOrBlank()) {
                                        Text(
                                            resource.url,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                if (isAdmin) {
                                    IconButton(onClick = { onDeleteResource(resource.id) }) {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            contentDescription = "حذف المصدر",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "sponsor_card") {
                    DeveloperSponsorCard()
                }
            }
        }
    }
}

@Composable
private fun HeroStatChip(
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlightAlert: Boolean = false,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (highlightAlert) Color(0xFFDC2626).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (highlightAlert) 0.55f else 0.22f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuickHubCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentColor.copy(alpha = 0.12f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp),
                    )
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
