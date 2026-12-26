package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.ui.platform.LocalContext
import com.example.BuildConfig
import com.example.data.AccountStatus
import com.example.data.BaccalaureateDefaults
import com.example.data.Competition
import com.example.data.CompetitionEntry
import androidx.compose.material.icons.filled.Settings
import com.example.data.CompetitionQuestion
import com.example.data.FileBlobRepository
import com.example.data.ForumReport
import com.example.data.LibraryBook
import com.example.data.LiveAppConfig
import com.example.data.StudyVideo
import com.example.data.VideoCourse
import com.example.data.VideoUnit
import com.example.data.PublicResource
import com.example.data.QuizDifficulty
import com.example.data.QuizQuestion
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.DeveloperSponsorCard
import com.example.ui.components.LiveCloudBadge
import com.example.ui.components.SubjectChipBadge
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
    onAddCompetitionQuestion: (String, String, List<String>, Int, String, Long, Long) -> Unit = { _, _, _, _, _, _, _ -> },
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
    // كورسات الفيديوهات: الوحدات والدروس بتتدار من هنا.
    videoUnits: List<VideoUnit> = emptyList(),
    videos: List<StudyVideo> = emptyList(),
    videoSubjects: List<String> = emptyList(),
    courses: List<VideoCourse> = emptyList(),
    onAddCourse: (String, String, String?, String?, String?, String?) -> Unit = { _, _, _, _, _, _ -> },
    onRenameCourse: (VideoCourse, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onDeleteCourse: (VideoCourse) -> Unit = {},
    onMoveCourse: (VideoCourse, Boolean) -> Unit = { _, _ -> },
    onSetCourseCover: (VideoCourse, String?) -> Unit = { _, _ -> },
    onAddUnitToCourse: (VideoCourse, String) -> Unit = { _, _ -> },
    onAddUnit: (subject: String, title: String) -> Unit = { _, _ -> },
    onRenameUnit: (VideoUnit, String) -> Unit = { _, _ -> },
    onDeleteUnit: (VideoUnit) -> Unit = {},
    onMoveUnit: (VideoUnit, Boolean) -> Unit = { _, _ -> },
    onMoveLesson: (StudyVideo, Boolean) -> Unit = { _, _ -> },
    onMoveLessonToUnit: (StudyVideo, String?) -> Unit = { _, _ -> },
    onAddLessonToUnit: (VideoCourse, VideoUnit, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onShareReport: () -> Unit = {},
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    val liveConfig = (liveConfigState as? UiState.Success)?.data ?: LiveAppConfig()
    val resources = (resourcesState as? UiState.Success)?.data.orEmpty()
    val hasNewerVersion = liveConfig.minRequiredVersionCode > BuildConfig.VERSION_CODE.toLong()

    var showVideoUnitsAdmin by remember { mutableStateOf(false) }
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
            onRenameCourse = onRenameCourse,
            onDeleteCourse = onDeleteCourse,
            onMoveCourse = onMoveCourse,
            onSetCourseCover = onSetCourseCover,
            onAddUnit = onAddUnitToCourse,
            units = videoUnits,
            videos = videos,
            onRenameUnit = onRenameUnit,
            onDeleteUnit = onDeleteUnit,
            onMoveUnit = onMoveUnit,
            onMoveLesson = onMoveLesson,
            onMoveLessonToUnit = onMoveLessonToUnit,
            onAddLessonToUnit = onAddLessonToUnit,
            onDismiss = { showVideoUnitsAdmin = false },
            message = sheetMessage,
        )
        // صفحة كاملة: مفيش لوحة تحتها.
        return
    }

    // احترام مساحة النظام (شريط التنقل السفلي) عشان آخر عنصر مايتقطعش.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 740.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // مدخل إدارة كورسات الفيديوهات: للأدمن فقط.
            if (isAdmin) item {
                Surface(
                    onClick = { showVideoUnitsAdmin = true },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("control_video_units_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PlayCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "كورسات الفيديوهات",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${videoUnits.size} وحدة • ${videos.size} فيديو — إضافة وترتيب ونقل الدروس",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                PanelHeroHeader(
                    title = if (isPrimaryOwner) "مركز تحكم المالك" else "لوحة التحكم والإعدادات",
                    subtitle = "تحكم في حسابك والتحديثات السحابية المباشرة دون إعادة التثبيت",
                    icon = Icons.Filled.AdminPanelSettings,
                    trailing = { LiveCloudBadge(configVersion = liveConfig.configVersion) },
                )
            }

            // Owner / Admin panel first so it is the first thing an admin sees
            if (isAdmin) {
                item {
                    PanelSectionHeader(
                        title = "لوحة تحكم المالك والمشرف",
                        subtitle = "النشر السحابي، المستخدمون، البلاغات، المسابقات والمكتبة",
                        icon = Icons.Filled.AdminPanelSettings,
                    )
                }
            }
            // Show Primary Owner / Admin full panel right at the top when authorized
            if (isAdmin) {
                item {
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
                        onNotify = onNotify,
                    )
                }
            }

            item {
                PanelActionCard(
                    title = "إعدادات التطبيق والأذونات",
                    subtitle = "الميكروفون، الإشعارات، المظهر وحجم الخط",
                    icon = Icons.Filled.Settings,
                    onClick = onOpenSettings,
                    testTag = "open_app_settings_button",
                )
            }


            // Live Version & OTA Update Info Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "التحقق من التحديث",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (hasNewerVersion) {
                                Button(
                                    onClick = onCheckForUpdate,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                ) {
                                    Text("تحديث", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }

            // Student Profile & Preferences
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("بيانات الطالب وأهداف المذاكرة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                            Text("حفظ الإعدادات")
                        }
                    }
                }
            }

            // Live Curated Resources Feed (visible to all signed-in students)
            item {
                PanelSectionHeader(
                    title = "مكتبة النصائح والتحديثات السحابية",
                    subtitle = "ملخصات ونصائح منشورة من اللوحة، بتظهر لكل الطلبة",
                    icon = Icons.Filled.LibraryBooks,
                )
            }

            if (resources.isEmpty()) {
                item {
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
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف المصدر", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // Share Report, Sponsor Card & Sign Out
            item {
                OutlinedButton(
                    onClick = onShareReport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("share_report_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("مشاركة تقرير المذاكرة والمتراكم")
                }
                Spacer(modifier = Modifier.height(10.dp))
                DeveloperSponsorCard()
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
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
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
