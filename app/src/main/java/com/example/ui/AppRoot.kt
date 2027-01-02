package com.example.ui

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.BuildConfig
import com.example.R
import com.example.data.AiHistoryRepository
import com.example.data.AiRepository
import com.example.data.AnnouncementsRepository
import com.example.data.AppRepository
import com.example.data.BookSource
import com.example.data.CommunityRepository
import com.example.data.ChallengeRepository
import com.example.data.CompetitionRepository
import com.example.data.ExamRepository
import com.example.data.FileBlobRepository
import com.example.data.LessonPriority
import com.example.data.LessonStatus
import com.example.data.LibraryRepository
import com.example.data.LiveAppConfig
import com.example.data.ScheduleStatus
import com.example.data.SocialRepository
import com.example.data.StudyStats
import com.example.data.SupportRepository
import com.example.data.UiState
import com.example.data.UserRole
import com.example.data.LiveMatchRepository
import com.example.data.VideoRepository
import com.example.ui.auth.signOutFromGoogle
import com.example.ui.components.FloatingNavItem
import com.example.ui.components.FloatingPillNavBar
import com.example.ui.components.QuickToolEntry
import com.example.ui.components.QuickToolsLauncherSheet
import com.example.ui.screens.AiTutorScreen
import com.example.ui.screens.AnnouncementsChannelScreen
import com.example.ui.screens.BacklogScreen
import com.example.ui.screens.CompetitionsScreen
import com.example.ui.screens.ControlPanelScreen
import com.example.ui.screens.ExamsScreen
import com.example.ui.screens.HonorRollScreen
import com.example.ui.screens.FocusTimerScreen
import com.example.ui.screens.ChallengesScreen
import com.example.ui.screens.ForceUpdateScreen
import com.example.ui.screens.ForumScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LegalInfoScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LiveArenaScreen
import com.example.ui.screens.MyResultsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.SavedItemsScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SocialHubTab
import com.example.ui.screens.GlobalSpamBotChatOverlay
import com.example.ui.screens.SupportCenterScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.whiteboard.WhiteboardScreen
import com.example.ui.viewmodel.AiViewModel
import com.example.ui.viewmodel.AnnouncementsViewModel
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.ChallengeViewModel
import com.example.ui.viewmodel.CompetitionViewModel
import com.example.ui.viewmodel.ExamViewModel
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.LiveMatchViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SocialViewModel
import com.example.ui.viewmodel.SupportViewModel
import com.example.ui.viewmodel.VideoViewModel
import com.example.update.AppUpdater
import com.example.update.UpdateInfo
import com.example.utils.AppPreferences
import com.example.utils.FocusTimerService
import com.example.utils.FocusTimerStore
import com.example.utils.SafeUrl
import com.example.utils.SavedItemsStore
import com.example.utils.VideoSubjectsStore
import com.example.utils.StudyDigestSnapshot
import com.example.utils.StudyNotificationManager
import com.example.utils.currentEpochDay
import com.example.utils.shareStudyReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlin.math.max

enum class AppTab(
    val route: String,
    val labelAr: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BACKLOG("backlog", "المتراكم", Icons.Filled.Book, Icons.Outlined.Book, "nav_backlog"),
    LIBRARY("library", "المكتبة", Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_library"),
    VIDEOS("videos", "الفيديوهات", Icons.Filled.PlayCircle, Icons.Outlined.PlayCircleOutline, "nav_videos"),
    SCHEDULE("schedule", "الجدول", Icons.Filled.Schedule, Icons.Outlined.Schedule, "nav_schedule"),
    GROUPS("groups", "الجروبات", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_groups"),
    FORUM("forum", "المنتدى", Icons.Filled.Forum, Icons.Outlined.Forum, "nav_forum"),
    COMPETITIONS("competitions", "المسابقات", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_competitions"),
    AI("ai", "الذكي", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai"),
    FOCUS("focus", "التركيز", Icons.Filled.Timer, Icons.Outlined.Timer, "nav_focus"),
    CAMP("camp", "المعسكر", Icons.Filled.LocalFireDepartment, Icons.Outlined.LocalFireDepartment, "nav_camp"),
    USER("user", "مستخدم", Icons.Filled.Person, Icons.Outlined.Person, "nav_user"),
    CONTROL("control", "التحكم", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_control"),
    SETTINGS("settings", "الإعدادات", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
}

@Composable
fun AppRoot(
    currentUserId: String,
    defaultDisplayName: String,
    isDarkMode: Boolean,
    onDarkModeChanged: (Boolean) -> Unit,
    onMandatoryUpdateFound: (UpdateInfo) -> Unit = {},
    initialTabName: String? = null,
    initialJoinCode: String? = null,
    onConsumeJoinCode: () -> Unit = {},
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val appPreferences = remember(context) { AppPreferences.get(context) }
    val appSettings by appPreferences.state.collectAsStateWithLifecycle()
    val firestoreDatabaseId = stringResource(R.string.firestore_database_id)
    val fileBlobRepository = remember(firestoreDatabaseId, currentUserId) {
        FileBlobRepository(FirebaseFirestore.getInstance(firestoreDatabaseId))
    }

    val mainViewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val repo = AppRepository(FirebaseFirestore.getInstance(databaseId))
                MainViewModel(repo, currentUserId, defaultDisplayName)
            }
        },
    )

    val communityViewModel: CommunityViewModel = viewModel(
        key = "comm_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val fs = FirebaseFirestore.getInstance(databaseId)
                val repo = CommunityRepository(fs, blobRepository = FileBlobRepository(fs))
                CommunityViewModel(repo, currentUserId) { msg ->
                    mainViewModel.showMessage(msg)
                }
            }
        },
    )

    val socialViewModel: SocialViewModel = viewModel(
        key = "social_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val repo = SocialRepository(FirebaseFirestore.getInstance(databaseId))
                SocialViewModel(repo, currentUserId) { msg ->
                    mainViewModel.showMessage(msg)
                }
            }
        },
    )
    val myDirectory by socialViewModel.myDirectory.collectAsStateWithLifecycle()
    val directoryState by socialViewModel.directoryState.collectAsStateWithLifecycle()
    val blockedUsersState by socialViewModel.blockedUsersState.collectAsStateWithLifecycle()
    val friendRequestsState by socialViewModel.friendRequestsState.collectAsStateWithLifecycle()
    val directChatsState by socialViewModel.directChatsState.collectAsStateWithLifecycle()
    val mySpacesState by socialViewModel.mySpacesState.collectAsStateWithLifecycle()
    val publicChannelsState by socialViewModel.publicChannelsState.collectAsStateWithLifecycle()
    val allSpacesAdminState by socialViewModel.allSpacesAdminState.collectAsStateWithLifecycle()
    val activeDirectChat by socialViewModel.activeDirectChat.collectAsStateWithLifecycle()
    val activeDirectMessagesState by socialViewModel.activeDirectMessagesState.collectAsStateWithLifecycle()
    val activeSpaceId by socialViewModel.activeSpaceId.collectAsStateWithLifecycle()
    val activeSpaceMessagesState by socialViewModel.activeSpaceMessagesState.collectAsStateWithLifecycle()
    val inviteLookupState by socialViewModel.inviteLookupState.collectAsStateWithLifecycle()
    val friendLookupState by socialViewModel.friendLookupState.collectAsStateWithLifecycle()
    val usernameLookupState by socialViewModel.usernameLookupState.collectAsStateWithLifecycle()
    val myVerificationRequestsState by socialViewModel.myVerificationRequestsState.collectAsStateWithLifecycle()
    val allVerificationRequestsState by socialViewModel.allVerificationRequestsState.collectAsStateWithLifecycle()
    val activeSpaceAppealsState by socialViewModel.activeSpaceAppealsState.collectAsStateWithLifecycle()
    val incomingFriendRequestsCount = remember(friendRequestsState, currentUserId) {
        (friendRequestsState as? UiState.Success)?.data
            ?.count { it.isPending && it.toUserId == currentUserId } ?: 0
    }

    val aiRepository = remember { AiRepository() }

    val competitionViewModel: CompetitionViewModel = viewModel(
        key = "comp_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val repo = CompetitionRepository(FirebaseFirestore.getInstance(databaseId))
                CompetitionViewModel(repo, aiRepository, currentUserId) { msg ->
                    mainViewModel.showMessage(msg)
                }
            }
        },
    )

    val liveMatchViewModel: LiveMatchViewModel = viewModel(
        key = "live_arena_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val repo = LiveMatchRepository(FirebaseFirestore.getInstance(databaseId))
                LiveMatchViewModel(repo, currentUserId) { msg ->
                    mainViewModel.showMessage(msg)
                }
            }
        },
    )

    val challengeViewModel: ChallengeViewModel = viewModel(
        key = "challenge_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val repo = ChallengeRepository(FirebaseFirestore.getInstance(databaseId))
                ChallengeViewModel(repo, aiRepository, currentUserId) { msg ->
                    mainViewModel.showMessage(msg)
                }
            }
        },
    )

    val libraryViewModel: LibraryViewModel = viewModel(
        key = "lib_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val repo = LibraryRepository(FirebaseFirestore.getInstance(databaseId))
                val blobRepo = FileBlobRepository(FirebaseFirestore.getInstance(databaseId))
                LibraryViewModel(
                    repository = repo,
                    currentUserId = currentUserId,
                    onNotify = { msg -> mainViewModel.showMessage(msg) },
                    blobRepository = blobRepo,
                )
            }
        },
    )

    val videoViewModel: VideoViewModel = viewModel(
        key = "vid_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                VideoViewModel(
                    repository = VideoRepository(db),
                    blobRepository = FileBlobRepository(db),
                    currentUserId = currentUserId,
                    onNotify = { msg -> mainViewModel.showMessage(msg) },
                    db = db,
                )
            }
        },
    )
    val videosState by videoViewModel.videosState.collectAsStateWithLifecycle()
    val catalogCovers by videoViewModel.catalogCovers.collectAsStateWithLifecycle()
    val videoUnits by videoViewModel.units.collectAsStateWithLifecycle()
    val videoCourses by videoViewModel.courses.collectAsStateWithLifecycle()
    // مواد الكورسات = مواد البكالوريا + أي مادة ضافها المستخدم.
    val videoSubjectOptions = remember(context) { VideoSubjectsStore.subjects(context) }
    val videoUploading by videoViewModel.isUploading.collectAsStateWithLifecycle()
    val videoUploadProgress by videoViewModel.uploadProgress.collectAsStateWithLifecycle()
    val videoUploadStatus by videoViewModel.uploadStatusLabel.collectAsStateWithLifecycle()
    val enrolledCourseIds by videoViewModel.enrolledCourseIds.collectAsStateWithLifecycle()
    val selectedCourseCodes by videoViewModel.selectedCourseCodes.collectAsStateWithLifecycle()
    val videoCodesError by videoViewModel.codesError.collectAsStateWithLifecycle()
    val allCoupons by videoViewModel.allCoupons.collectAsStateWithLifecycle()
    val couponsError by videoViewModel.couponsError.collectAsStateWithLifecycle()
    val selectedCourseGrants by videoViewModel.selectedCourseGrants.collectAsStateWithLifecycle()
    val grantsError by videoViewModel.grantsError.collectAsStateWithLifecycle()

    val supportViewModel: SupportViewModel = viewModel(
        key = "sup_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SupportViewModel(
                    aiRepository = aiRepository,
                    supportRepository = SupportRepository.create(db),
                    currentUserId = currentUserId,
                    currentUserName = defaultDisplayName,
                    currentUserEmail = Firebase.auth.currentUser?.email.orEmpty(),
                    onNotify = { msg -> mainViewModel.showMessage(msg) },
                )
            }
        },
    )
    val supportAdminTickets by supportViewModel.allTickets.collectAsStateWithLifecycle()
    val supportSelectedMessages by supportViewModel.selectedTicketMessages.collectAsStateWithLifecycle()
    val supportTicketsError by supportViewModel.ticketsError.collectAsStateWithLifecycle()
    val activeSupportConv by supportViewModel.activeUserConversation.collectAsStateWithLifecycle()
    val unreadSupportForUser = if (activeSupportConv?.unreadByUser == true) 1 else 0

    val announcementsViewModel: AnnouncementsViewModel = viewModel(
        key = "ann_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AnnouncementsViewModel(
                    repository = AnnouncementsRepository(db),
                    onNotify = { msg -> mainViewModel.showMessage(msg) },
                )
            }
        },
    )
    LaunchedEffect(currentUserId) {
        announcementsViewModel.start(context)
    }
    val announcementsPostsState by announcementsViewModel.postsState.collectAsStateWithLifecycle()
    val unreadAnnouncementsCount by announcementsViewModel.unreadCount.collectAsStateWithLifecycle()
    val latestAnnouncementPreview = remember(announcementsPostsState) {
        val latest = (announcementsPostsState as? UiState.Success)?.data?.firstOrNull()
        latest?.text?.ifBlank { latest.attachmentName.orEmpty().ifBlank { "مرفق جديد" } }
    }

    val aiViewModel: AiViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer { AiViewModel(aiRepository) }
        },
    )

    LaunchedEffect(currentUserId, firestoreDatabaseId) {
        val historyRepo = AiHistoryRepository(FirebaseFirestore.getInstance(firestoreDatabaseId))
        aiViewModel.attachHistory(historyRepo, currentUserId)
    }

    val profileState by mainViewModel.profileState.collectAsStateWithLifecycle()
    val lessonsState by mainViewModel.lessonsState.collectAsStateWithLifecycle()
    val schedulesState by mainViewModel.schedulesState.collectAsStateWithLifecycle()
    val sessionsState by mainViewModel.sessionsState.collectAsStateWithLifecycle()
    val liveConfigState by mainViewModel.liveConfigState.collectAsStateWithLifecycle()
    val resourcesState by mainViewModel.resourcesState.collectAsStateWithLifecycle()
    val allUsersState by mainViewModel.allUsersState.collectAsStateWithLifecycle()
    val isAdmin by mainViewModel.isAdmin.collectAsStateWithLifecycle()
    val examViewModel: ExamViewModel = viewModel(
        key = "exam_${currentUserId}_$isAdmin",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val repo = ExamRepository(FirebaseFirestore.getInstance(databaseId))
                ExamViewModel(
                    examRepository = repo,
                    aiRepository = aiRepository,
                    currentUserId = currentUserId,
                    isAdmin = isAdmin,
                    onNotify = { msg -> mainViewModel.showMessage(msg) },
                )
            }
        },
    )
    val examsState by examViewModel.examsState.collectAsStateWithLifecycle()
    val myExamResultsState by examViewModel.myResultsState.collectAsStateWithLifecycle()
    val allExamsList = (examsState as? UiState.Success)?.data.orEmpty()
    val myExamResultsList = (myExamResultsState as? UiState.Success)?.data.orEmpty()
    // آخر رسالة من شاشة الفيديوهات — بتتعرض جوه شيت الإدارة كمان.
    val videoMessage by videoViewModel.lastMessage.collectAsStateWithLifecycle()
    val videoCoursesError by videoViewModel.coursesError.collectAsStateWithLifecycle()
    val videoUnitsError by videoViewModel.unitsError.collectAsStateWithLifecycle()
    val videoDataLoadError = videoCoursesError ?: videoUnitsError
    val isPrimaryOwner by mainViewModel.isPrimaryOwner.collectAsStateWithLifecycle()
    val snackbarMessage by mainViewModel.snackbarMessage.collectAsStateWithLifecycle()
    val dailyPlan by mainViewModel.dailyPlan.collectAsStateWithLifecycle()
    val planLoading by mainViewModel.planLoading.collectAsStateWithLifecycle()
    val planGenerating by mainViewModel.planGenerating.collectAsStateWithLifecycle()
    val planError by mainViewModel.planError.collectAsStateWithLifecycle()

    LaunchedEffect(isAdmin) {
        communityViewModel.setAdminAccess(isAdmin)
        socialViewModel.setAdminAccess(isAdmin)
        competitionViewModel.setAdminAccess(isAdmin)
        liveMatchViewModel.setAdminAccess(isAdmin)
        libraryViewModel.setAdminAccess(isAdmin)
        videoViewModel.updateAdminStatus(isAdmin)
        supportViewModel.updateAdminStatus(isAdmin)
    }

    val activeRoomId by communityViewModel.activeRoomId.collectAsStateWithLifecycle()
    val chatMessagesState by communityViewModel.chatMessagesState.collectAsStateWithLifecycle()
    val forumPostsState by communityViewModel.forumPostsState.collectAsStateWithLifecycle()
    val activeRepliesState by communityViewModel.activeRepliesState.collectAsStateWithLifecycle()
    val selectedPostId by communityViewModel.selectedPostId.collectAsStateWithLifecycle()
    val reportsState by communityViewModel.reportsState.collectAsStateWithLifecycle()

    val competitionsState by competitionViewModel.competitionsState.collectAsStateWithLifecycle()
    val liveMatchesState by liveMatchViewModel.matchesState.collectAsStateWithLifecycle()
    val activeLiveMatch by liveMatchViewModel.activeMatch.collectAsStateWithLifecycle()
    val activeLiveMatchId by liveMatchViewModel.activeMatchId.collectAsStateWithLifecycle()
    val isLoadingActiveLiveMatch by liveMatchViewModel.isLoadingActiveMatch.collectAsStateWithLifecycle()
    val activeLiveMatchError by liveMatchViewModel.activeMatchError.collectAsStateWithLifecycle()
    val liveMatchQuestions by liveMatchViewModel.questions.collectAsStateWithLifecycle()
    val liveMatchMessages by liveMatchViewModel.messages.collectAsStateWithLifecycle()
    val liveVoicePackets by liveMatchViewModel.voicePackets.collectAsStateWithLifecycle()
    val liveMatchExtraTeams by liveMatchViewModel.extraTeams.collectAsStateWithLifecycle()
    val liveMatchAudience by liveMatchViewModel.audience.collectAsStateWithLifecycle()
    val liveMatchAnalytics by liveMatchViewModel.analytics.collectAsStateWithLifecycle()
    val isCreatingLiveMatch by liveMatchViewModel.isCreating.collectAsStateWithLifecycle()
    val isJudgingLiveMatch by liveMatchViewModel.isJudging.collectAsStateWithLifecycle()
    val selectedCompetitionId by competitionViewModel.selectedCompetitionId.collectAsStateWithLifecycle()
    val competitionQuestionsState by competitionViewModel.selectedQuestionsState.collectAsStateWithLifecycle()
    val competitionLeaderboardState by competitionViewModel.selectedLeaderboardState.collectAsStateWithLifecycle()
    val isGeneratingAiQuestions by competitionViewModel.isGeneratingAiQuestions.collectAsStateWithLifecycle()
    val challengesState by challengeViewModel.challengesState.collectAsStateWithLifecycle()
    val isGeneratingChallenge by challengeViewModel.isGenerating.collectAsStateWithLifecycle()
    val isSubmittingChallenge by challengeViewModel.isSubmitting.collectAsStateWithLifecycle()
    val challengeLastError by challengeViewModel.lastError.collectAsStateWithLifecycle()
    val challengeGenerationProgress by challengeViewModel.generationProgress.collectAsStateWithLifecycle()

    val libraryBooksState by libraryViewModel.booksState.collectAsStateWithLifecycle()
    val savedBooksState by libraryViewModel.savedBooksState.collectAsStateWithLifecycle()
    val localPdfs by libraryViewModel.localPdfs.collectAsStateWithLifecycle()

    val aiMessages by aiViewModel.messages.collectAsStateWithLifecycle()
    val isChatLoading by aiViewModel.isChatLoading.collectAsStateWithLifecycle()
    val chatError by aiViewModel.chatError.collectAsStateWithLifecycle()
    val hasUsedAi by aiViewModel.hasUsedAi.collectAsStateWithLifecycle()
    val studyMode by aiViewModel.studyMode.collectAsStateWithLifecycle()
    val fastMode by aiViewModel.fastMode.collectAsStateWithLifecycle()
    val conversationsState by aiViewModel.conversationsState.collectAsStateWithLifecycle()
    val activeConversationId by aiViewModel.activeConversationId.collectAsStateWithLifecycle()
    val isHistoryLoading by aiViewModel.isHistoryLoading.collectAsStateWithLifecycle()
    val quizState by aiViewModel.quizState.collectAsStateWithLifecycle()
    val flashcardsState by aiViewModel.flashcardsState.collectAsStateWithLifecycle()
    val gradeState by aiViewModel.gradeState.collectAsStateWithLifecycle()
    val summaryState by aiViewModel.summaryState.collectAsStateWithLifecycle()
    val schedulePlanState by aiViewModel.schedulePlanState.collectAsStateWithLifecycle()
    val dailyAdviceState by aiViewModel.dailyAdviceState.collectAsStateWithLifecycle()
    val websiteAiMessages by aiViewModel.websiteAiMessages.collectAsStateWithLifecycle()
    val isWebsiteAiLoading by aiViewModel.isWebsiteAiLoading.collectAsStateWithLifecycle()
    val websiteAiError by aiViewModel.websiteAiError.collectAsStateWithLifecycle()
    val websiteAiTaskMode by aiViewModel.websiteAiTaskMode.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val lessons = (lessonsState as? UiState.Success)?.data.orEmpty()
    val schedules = (schedulesState as? UiState.Success)?.data.orEmpty()
    val liveConfig = (liveConfigState as? UiState.Success)?.data ?: LiveAppConfig()
    val openReportsCount = (reportsState as? UiState.Success)?.data?.count { it.status == "OPEN" } ?: 0

    val callerRole = when {
        isPrimaryOwner -> UserRole.OWNER
        isAdmin -> UserRole.MODERATOR
        else -> UserRole.STUDENT
    }

    LaunchedEffect(currentUserId, profile?.displayName, profile?.studentTrack, callerRole) {
        if (currentUserId.isNotBlank()) {
            socialViewModel.syncDirectoryProfile(
                displayName = profile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName,
                studentTrack = profile?.studentTrack?.ifBlank { "علمي علوم" } ?: "علمي علوم",
                role = callerRole,
            )
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearSnackbar()
        }
    }

    val isUpdateMandatory = liveConfig.forceUpdateEnabled &&
        BuildConfig.VERSION_CODE.toLong() < liveConfig.minRequiredVersionCode

    // Block all non-owner users completely until they download & install the required update inside the app.
    if (isUpdateMandatory && !isPrimaryOwner) {
        ForceUpdateScreen(
            liveConfig = liveConfig,
            statusMessage = snackbarMessage,
            onUpdateResolved = { resolved ->
                AppUpdater.saveRequiredUpdate(context, resolved)
                onMandatoryUpdateFound(resolved)
            },
            onRetryCheck = {
                mainViewModel.checkForUpdateNow(BuildConfig.VERSION_CODE)
            },
        )
        return
    }

    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val notifInbox by StudyNotificationManager.inbox.collectAsStateWithLifecycle()
    val unreadNotifCount = notifInbox.count { !it.isRead }

    // Persist Firestore mandatory update state immediately so next launch/offline/AuthScreen stays locked too.
    LaunchedEffect(liveConfigState) {
        val loaded = (liveConfigState as? UiState.Success)?.data ?: return@LaunchedEffect
        AppUpdater.saveRemoteMandatoryConfig(context, loaded)
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            StudyNotificationManager.schedulePeriodicReminders(context, forceReschedule = true)
        }
    }

    LaunchedEffect(context, currentUserId) {
        StudyNotificationManager.ensureInitialized(context)
        StudyNotificationManager.schedulePeriodicReminders(context)
        FocusTimerService.syncOnAppForeground(context)
        FocusTimerStore.consumePendingSessionLog(context)?.let { (subj, mins, title) ->
            mainViewModel.logStudySession(subj, mins, title)
        }
        // Ask once for notification permission on Android 13+ so background reminders & timer alerts actually arrive.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !StudyNotificationManager.hasNotificationPermission(context)
        ) {
            val sp = context.getSharedPreferences("app_onboarding_prefs", Context.MODE_PRIVATE)
            if (!sp.getBoolean("asked_notif_perm_once", false)) {
                sp.edit().putBoolean("asked_notif_perm_once", true).apply()
                runCatching { notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
        }
    }

    LaunchedEffect(profile, lessons, schedules, sessions) {
        val todayEpoch = currentEpochDay()
        val examDaysLeft = if ((profile?.examDateEpochDays ?: 0L) > 0L) {
            max(0L, (profile?.examDateEpochDays ?: todayEpoch) - todayEpoch)
        } else {
            150L
        }
        val pending = lessons.filter { it.statusEnum != LessonStatus.COMPLETED }
        val highPending = pending.count { it.priorityEnum == LessonPriority.HIGH }
        val nextTask = pending.minByOrNull {
            when (it.priorityEnum) {
                LessonPriority.HIGH -> 0
                LessonPriority.MEDIUM -> 1
                LessonPriority.LOW -> 2
            }
        }?.title.orEmpty()
        StudyNotificationManager.syncLiveDigest(
            context = context,
            snapshot = StudyDigestSnapshot(
                displayName = profile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName,
                pendingCount = pending.size,
                highPriorityCount = highPending,
                todaySessionsCount = schedules.count { it.statusEnum != ScheduleStatus.DONE },
                doneTodaySessionsCount = schedules.count { it.statusEnum == ScheduleStatus.DONE },
                todayFocusMinutes = StudyStats.minutesOnDay(sessions, todayEpoch),
                dailyGoalMinutes = max(30L, profile?.dailyGoalMinutes ?: 180L),
                streakDays = profile?.streakDays ?: 0L,
                examDaysLeft = examDaysLeft,
                nextTaskTitle = nextTask,
            ),
        )
    }

    var currentTab by remember(initialTabName) {
        val initial = AppTab.entries.firstOrNull { it.name.equals(initialTabName, ignoreCase = true) }
            ?: AppTab.HOME
        mutableStateOf(initial)
    }
    LaunchedEffect(initialJoinCode) {
        if (!initialJoinCode.isNullOrBlank()) {
            currentTab = AppTab.GROUPS
        }
    }
    var showChallenges by remember { mutableStateOf(false) }
    var showLiveArena by remember { mutableStateOf(false) }
    var showWhiteboard by remember { mutableStateOf(false) }
    var showSavedItems by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var showSupportCenter by remember { mutableStateOf(false) }
    var showAnnouncements by remember { mutableStateOf(false) }
    var showExams by remember { mutableStateOf(false) }
    var showHonorRoll by remember { mutableStateOf(false) }
    var showQuickToolsMenu by remember { mutableStateOf(false) }
    var showGlobalSpamBot by remember { mutableStateOf(false) }
    var examsCourseFilterId by remember { mutableStateOf<String?>(null) }
    var showMyResults by remember { mutableStateOf(false) }
    var showLegalInfo by remember { mutableStateOf(false) }
    var legalInitialTab by remember { mutableIntStateOf(0) }
    var supportInitialTab by remember { mutableIntStateOf(0) }
    val openDirectSupport: () -> Unit = {
        supportInitialTab = if (unreadSupportForUser > 0) 1 else 0
        showSupportCenter = true
    }
    val saveToLocalVault: (title: String, body: String, subject: String) -> Unit = { title, body, subject ->
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    SavedItemsStore.addTextNote(
                        context = context,
                        title = title,
                        body = body,
                        subject = subject,
                    )
                }
            }.onSuccess {
                mainViewModel.showMessage("تم حفظ الملاحظة في «محفوظاتي».")
            }.onFailure {
                mainViewModel.showMessage("تعذر حفظ الملاحظة حالياً.")
            }
        }
    }
    var prefilledSubject by remember { mutableStateOf<String?>(null) }
    var prefilledTopic by remember { mutableStateOf<String?>(null) }
    var prefilledChatPrompt by remember { mutableStateOf<String?>(null) }
    // كتاب بوتي اللي الطالب عايز يمتحن فيه: بنفتح شاشة التحديات وهي بتسأله ٢٠ ولا ٤٠ سؤال.
    var pendingBookQuiz by remember { mutableStateOf<BookSource?>(null) }
    // لو التطبيق فتح قبل نص الليل وفضل مفتوح بعده، الخطة تتبع اليوم الجديد.
    LaunchedEffect(currentTab) {
        if (currentTab == AppTab.SCHEDULE) mainViewModel.refreshPlanDay()
    }

    // حلبة العباقرة المباشرة (منافسة طرفين + مؤقت + بازر + صوت مباشر + حضور المالك + تحليل فوري).
    if (showLiveArena) {
        LiveArenaScreen(
            viewModel = liveMatchViewModel,
            matchesState = liveMatchesState,
            activeMatch = activeLiveMatch,
            questions = liveMatchQuestions,
            messages = liveMatchMessages,
            voicePackets = liveVoicePackets,
            extraTeams = liveMatchExtraTeams,
            audience = liveMatchAudience,
            analytics = liveMatchAnalytics,
            isCreating = isCreatingLiveMatch,
            isJudging = isJudgingLiveMatch,
            classicCompetitions = (competitionsState as? UiState.Success)?.data.orEmpty().filter { it.questionCount > 0L },
            onLoadClassicQuestions = { compId -> competitionViewModel.loadCompetitionQuestionsOnce(compId) },
            currentUserId = currentUserId,
            displayName = profile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName,
            isAdmin = isAdmin,
            activeMatchId = activeLiveMatchId,
            isLoadingActiveMatch = isLoadingActiveLiveMatch,
            activeMatchError = activeLiveMatchError,
            snackbarMessage = snackbarMessage,
            onClearSnackbar = { mainViewModel.clearSnackbar() },
            onClose = { showLiveArena = false },
            onNotify = { msg -> mainViewModel.showMessage(msg) },
        )
        return
    }

    // قناة الإعلامات الرسمية الموثقة (بث إعلانات الإدارة مع التفاعل والتعليقات).
    if (showAnnouncements) {
        OverlayWithSnackbar(snackbarHostState) {
            AnnouncementsChannelScreen(
                viewModel = announcementsViewModel,
                currentUserId = currentUserId,
                currentUserName = profile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName,
                currentUserTrack = profile?.studentTrack ?: "علمي علوم",
                currentUserRole = callerRole,
                isAdmin = isAdmin,
                blobRepository = fileBlobRepository,
                onNotify = { mainViewModel.showMessage(it) },
                onClose = { showAnnouncements = false },
            )
        }
        return
    }

    // مركز الدعم الفني المباشر (المساعد الذكي + رسائل مباشرة مع الفريق البشري) — شاشة كاملة فوق التطبيق.
    if (showSupportCenter) {
        OverlayWithSnackbar(snackbarHostState) {
            SupportCenterScreen(
                viewModel = supportViewModel,
                initialTab = supportInitialTab,
                onClose = { showSupportCenter = false },
            )
        }
        return
    }

    // السبورة التفاعلية للمدرس — شاشة كاملة فوق التطبيق.
    if (showWhiteboard) {
        OverlayWithSnackbar(snackbarHostState) {
            WhiteboardScreen(
                onBack = { showWhiteboard = false },
                onNotify = { msg ->
                    mainViewModel.showMessage(msg)
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                },
                aiRepository = aiRepository,
            )
        }
        return
    }

    // قسم الامتحانات (اختياري ومقالي وتصحيح AI) — شاشة كاملة فوق التطبيق.
    if (showExams) {
        OverlayWithSnackbar(snackbarHostState) {
            ExamsScreen(
                viewModel = examViewModel,
                courses = videoCourses,
                currentUserName = profile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName,
                currentUserTrack = profile?.studentTrack ?: "علمي علوم",
                isAdmin = isAdmin,
                initialCourseFilterId = examsCourseFilterId,
                onClose = {
                    showExams = false
                    examsCourseFilterId = null
                },
                onNotify = { msg ->
                    mainViewModel.showMessage(msg)
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                },
            )
        }
        return
    }

    // لوحة شرف الأبطال — شاشة كاملة فوق التطبيق.
    if (showHonorRoll) {
        OverlayWithSnackbar(snackbarHostState) {
            HonorRollScreen(
                viewModel = examViewModel,
                isAdmin = isAdmin,
                initialExamId = "ALL",
                onClose = { showHonorRoll = false },
                onNotify = { msg ->
                    mainViewModel.showMessage(msg)
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                },
            )
        }
        return
    }

    // شاشة نتائجي داخل حسابي — شاشة كاملة فوق التطبيق.
    if (showMyResults) {
        OverlayWithSnackbar(snackbarHostState) {
            MyResultsScreen(
                resultsState = myExamResultsState,
                onOpenExams = {
                    showMyResults = false
                    examsCourseFilterId = null
                    showExams = true
                },
                onClose = { showMyResults = false },
            )
        }
        return
    }

    // شاشة سياسة الاستخدام ومن نحن والخصوصية — شاشة كاملة فوق التطبيق.
    if (showLegalInfo) {
        OverlayWithSnackbar(snackbarHostState) {
            LegalInfoScreen(
                initialTab = legalInitialTab,
                onClose = { showLegalInfo = false },
            )
        }
        return
    }

    // «محفوظاتي»: ملاحظات وصور وتسجيلات على الجهاز — شاشة كاملة فوق التطبيق.
    if (showSavedItems) {
        OverlayWithSnackbar(snackbarHostState) {
            SavedItemsScreen(
                onBack = { showSavedItems = false },
                onNotify = { msg ->
                    mainViewModel.showMessage(msg)
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                },
            )
        }
        return
    }

    // مركز الإشعارات وتذكيرات المهام اليومية — شاشة كاملة فوق التطبيق.
    if (showNotifications) {
        OverlayWithSnackbar(snackbarHostState) {
            NotificationsScreen(
                onBack = { showNotifications = false },
                onNavigateToTabName = { targetName ->
                    showNotifications = false
                    AppTab.entries.firstOrNull { it.name.equals(targetName, ignoreCase = true) }?.let {
                        currentTab = it
                    }
                },
                onNotify = { msg ->
                    mainViewModel.showMessage(msg)
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                },
            )
        }
        return
    }

    // تحديات الطلبة شاشة كاملة فوق التطبيق.
    if (showChallenges) {
        OverlayWithSnackbar(snackbarHostState) {
            ChallengesScreen(
                challengesState = challengesState,
                currentUserId = currentUserId,
                displayName = profile?.displayName ?: defaultDisplayName,
                isAdmin = isAdmin,
                isGenerating = isGeneratingChallenge,
                isSubmitting = isSubmittingChallenge,
                lastError = challengeLastError,
                onClearError = { challengeViewModel.clearError() },
                onGenerateQuestions = { subject, topic, count, difficulty, onReady ->
                    challengeViewModel.generateQuestions(subject, topic, count, difficulty, onReady)
                },
                onPublishChallenge = { subject, topic, challengerName, opponentName, visibility, timeLimit, questions, score, points, seconds, onPublished ->
                    challengeViewModel.publishChallenge(
                        subject = subject,
                        topic = topic,
                        challengerName = challengerName,
                        opponentName = opponentName,
                        visibility = visibility,
                        timeLimitMinutes = timeLimit,
                        pointsPerQuestion = 10L,
                        questions = questions,
                        score = score,
                        points = points,
                        elapsedSeconds = seconds,
                        onPublished = onPublished,
                    )
                },
                onAcceptChallenge = { challenge, score, points, seconds, onFinished ->
                    challengeViewModel.acceptChallenge(
                        challenge = challenge,
                        displayName = profile?.displayName ?: defaultDisplayName,
                        score = score,
                        points = points,
                        elapsedSeconds = seconds,
                        onFinished = onFinished,
                    )
                },
                onSaveDraft = { subject, topic, challengerName, opponentName, visibility, timeLimit, pointsPerQuestion, questions, onSaved ->
                    challengeViewModel.saveDraft(
                        subject = subject,
                        topic = topic,
                        challengerName = challengerName,
                        opponentName = opponentName,
                        visibility = visibility,
                        timeLimitMinutes = timeLimit,
                        pointsPerQuestion = pointsPerQuestion,
                        questions = questions,
                        onSaved = onSaved,
                    )
                },
                onFinishDraft = { challengeId, score, points, seconds, visibility, onFinished ->
                    challengeViewModel.finishDraft(
                        challengeId = challengeId,
                        score = score,
                        points = points,
                        elapsedSeconds = seconds,
                        visibility = visibility,
                        onFinished = onFinished,
                    )
                },
                onJoinByCode = { code, onFound -> challengeViewModel.joinByCode(code, onFound) },
                onDeleteChallenge = { challengeViewModel.deleteChallenge(it) },
                onGenerateBookQuestions = { book, count, difficulty, onReady ->
                    challengeViewModel.generateBookQuestions(context, book, count, difficulty, onReady)
                },
                onGenerateBookQuestionsFromDescription = { book, count, difficulty, onReady ->
                    challengeViewModel.generateBookQuestionsFromDescription(book, count, difficulty, onReady)
                },
                onGradeEssay = { question, answer, onGraded ->
                    challengeViewModel.gradeEssay(question, answer, onGraded)
                },
                pendingBookQuiz = pendingBookQuiz,
                onConsumePendingBookQuiz = { pendingBookQuiz = null },
                generationProgress = challengeGenerationProgress,
                onNotify = { mainViewModel.showMessage(it) },
                onClose = { showChallenges = false },
            )
        }
        return
    }

    BackHandler(enabled = currentTab != AppTab.HOME) {
        currentTab = AppTab.HOME
    }

    val allTabs = remember {
        listOf(
            AppTab.HOME,
            AppTab.BACKLOG,
            AppTab.LIBRARY,
            AppTab.VIDEOS,
            AppTab.SCHEDULE,
            AppTab.GROUPS,
            AppTab.FORUM,
            AppTab.COMPETITIONS,
            AppTab.AI,
            AppTab.FOCUS,
            AppTab.CAMP,
            AppTab.USER,
            AppTab.CONTROL,
            AppTab.SETTINGS,
        )
    }

    // فحص التحديث: لو وُجد إصدار أحدث يقفل التطبيق فوراً على صفحة التحديث الداخلية (بدون فتح متصفح خارجي).
    val checkForUpdatesNow: () -> Unit = {
        scope.launch {
            val (reachable, update) = AppUpdater.checkForUpdateDetailed(context, force = true)
            if (update != null) {
                onMandatoryUpdateFound(update)
            } else if (!reachable) {
                mainViewModel.showMessage("تعذر الاتصال بخادم التحديثات. تحقق من الإنترنت وحاول مجدداً.")
            } else {
                mainViewModel.showMessage("أنت تستخدم أحدث إصدار من التطبيق.")
            }
        }
    }

    val screenContent: @Composable () -> Unit = {
        AnimatedContent(
            targetState = currentTab,
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                (fadeIn(animationSpec = tween(190)) + slideInHorizontally(animationSpec = tween(210)) { width ->
                    if (forward) width / 18 else -width / 18
                }) togetherWith (fadeOut(animationSpec = tween(150)) + slideOutHorizontally(animationSpec = tween(180)) { width ->
                    if (forward) -width / 22 else width / 22
                })
            },
            label = "app_tab_transition",
        ) { activeTab ->
            when (activeTab) {
            AppTab.HOME -> HomeDashboardScreen(
                profileState = profileState,
                lessonsState = lessonsState,
                schedulesState = schedulesState,
                liveConfigState = liveConfigState,
                sessionsState = sessionsState,
                hasUsedAi = hasUsedAi,
                dailyAdviceState = dailyAdviceState,
                isPrimaryOwner = isPrimaryOwner,
                onRefreshDailyAdvice = {
                    val todayEpoch = currentEpochDay()
                    val examDays = if ((profile?.examDateEpochDays ?: 0L) > 0L) {
                        max(0L, (profile?.examDateEpochDays ?: todayEpoch) - todayEpoch)
                    } else {
                        150L
                    }
                    val pending = lessons.filter { it.statusEnum.name != "COMPLETED" }
                    val high = pending.count { it.priorityEnum == LessonPriority.HIGH }
                    aiViewModel.refreshDailyAdvice(
                        pendingCount = pending.size,
                        highPriorityCount = high,
                        examDaysLeft = examDays,
                        track = profile?.studentTrack ?: "علمي علوم",
                    )
                },
                onGoToBacklog = { currentTab = AppTab.BACKLOG },
                onGoToSchedule = { currentTab = AppTab.SCHEDULE },
                onGoToForum = { currentTab = AppTab.FORUM },
                onGoToCompetitions = { currentTab = AppTab.COMPETITIONS },
                onOpenLiveArena = { showLiveArena = true },
                onGoToLibrary = { currentTab = AppTab.LIBRARY },
                onGoToVideos = { currentTab = AppTab.VIDEOS },
                onOpenExams = {
                    examsCourseFilterId = null
                    showExams = true
                },
                onGoToWhiteboard = { showWhiteboard = true },
                onGoToSavedItems = { showSavedItems = true },
                onGoToAiTutor = { currentTab = AppTab.AI },
                onGoToFocus = { currentTab = AppTab.FOCUS },
                onGoToControlPanel = { currentTab = AppTab.CONTROL },
                onGoToSettings = { currentTab = AppTab.SETTINGS },
                onGoToNotifications = { showNotifications = true },
                unreadNotificationsCount = unreadNotifCount,
                onGoToSupport = openDirectSupport,
                unreadSupportCount = unreadSupportForUser,
                onGoToAnnouncements = { showAnnouncements = true },
                unreadAnnouncementsCount = unreadAnnouncementsCount,
                latestAnnouncementPreview = latestAnnouncementPreview,
                onGoToUser = { currentTab = AppTab.USER },
                onStartFocusForLesson = { lesson ->
                    prefilledSubject = lesson.subject
                    prefilledTopic = lesson.title
                    currentTab = AppTab.FOCUS
                },
                onAskAiAboutLesson = { lesson ->
                    prefilledSubject = lesson.subject
                    prefilledTopic = lesson.title
                    prefilledChatPrompt = "اشرح لي درس «${lesson.title}» في مادة ${lesson.subject} بأسلوب مبسط مع أهم القوانين والنقاط المتوقعة في الامتحان."
                    currentTab = AppTab.AI
                },
            )

            AppTab.LIBRARY -> LibraryScreen(
                booksState = libraryBooksState,
                savedBooksState = savedBooksState,
                localPdfs = localPdfs,
                onAddLocalPdf = { uri, title -> libraryViewModel.addLocalPdf(uri, title) },
                onRemoveLocalPdf = { uri -> libraryViewModel.removeLocalPdf(uri) },
                onToggleBookmark = { bookId, saved -> libraryViewModel.toggleBookmark(bookId, saved) },
                onRecordDownload = { book -> libraryViewModel.recordDownload(book) },
                onAskAiAboutBook = { book ->
                    prefilledSubject = book.subject
                    prefilledTopic = book.title
                    prefilledChatPrompt = "اشرح لي أهم موضوعات وقوانين «${book.title}» (${book.subject} - ${book.grade} - ${book.term}) وأهم نقاط الامتحان فيه."
                    currentTab = AppTab.AI
                },
                onQuizBotBook = { title, description, category, section, uriString ->
                    pendingBookQuiz = BookSource(
                        title = title,
                        description = description,
                        category = category,
                        section = section,
                        localUri = uriString,
                    )
                    showChallenges = true
                },
                onAddBookToBacklog = { book ->
                    mainViewModel.addLesson(
                        subject = book.subject,
                        title = book.title,
                        unitName = "${book.academicYear} • ${book.term}",
                        priority = LessonPriority.MEDIUM,
                        estimatedMinutes = 60L,
                        notes = book.description.ifBlank { "ملزمة من مكتبة PDF" },
                        resourceUrl = book.pdfUrl,
                    )
                },
                onNotify = { mainViewModel.showMessage(it) },
                blobRepository = fileBlobRepository,
                aiRepository = aiRepository,
                onOpenAiPrompt = { subj, topic, prompt ->
                    prefilledSubject = subj
                    prefilledTopic = topic
                    prefilledChatPrompt = prompt
                    currentTab = AppTab.AI
                },
                onSaveAiToVault = saveToLocalVault,
                onOpenVideos = { currentTab = AppTab.VIDEOS },
                onRetryBooks = { libraryViewModel.retryBooks() },
            )

            AppTab.VIDEOS -> {
                LaunchedEffect(isAdmin) {
                    videoViewModel.updateAdminStatus(isAdmin)
                }
                VideosScreen(
                    videosState = videosState,
                    currentUserId = currentUserId,
                    currentUserName = profile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName,
                    isAdmin = isAdmin,
                    isUploading = videoUploading,
                    uploadProgress = videoUploadProgress,
                    uploadStatusLabel = videoUploadStatus,
                    blobRepository = fileBlobRepository,
                    onRetryVideos = { videoViewModel.retryVideos() },
                    onAddYouTubeOrDirect = { title, subject, grade, term, desc, sourceType, url, duration, authorName, onDone ->
                        videoViewModel.addYouTubeOrDirectVideo(
                            title = title,
                            subject = subject,
                            grade = grade,
                            term = term,
                            description = desc,
                            sourceType = sourceType,
                            rawUrl = url,
                            durationLabel = duration,
                            createdByName = authorName,
                            onComplete = onDone,
                        )
                    },
                    onUploadLocalVideo = { ctx, uri, fileName, mime, title, subject, grade, term, desc, duration, authorName, onDone ->
                        videoViewModel.uploadLocalVideo(
                            context = ctx,
                            uri = uri,
                            displayName = fileName,
                            mimeType = mime,
                            title = title,
                            subject = subject,
                            grade = grade,
                            term = term,
                            description = desc,
                            durationLabel = duration,
                            createdByName = authorName,
                            onComplete = onDone,
                        )
                    },
                    onToggleLike = { videoViewModel.toggleLike(it) },
                    onRecordView = { videoViewModel.recordView(it) },
                    onTogglePublished = { videoViewModel.togglePublished(it) },
                    onDeleteVideo = { videoViewModel.deleteVideo(it) },
                    catalogCovers = catalogCovers,
                    units = videoUnits,
                    courses = videoCourses,
                    onAddCourse = { title, subject, cover, description, teacher, teacherBio ->
                        videoViewModel.addCourse(title, subject, cover, description, teacher, teacherBio)
                    },
                    onRenameCourse = { course, title, description, teacher, teacherBio ->
                        videoViewModel.renameCourse(course, title, description, teacher, teacherBio)
                    },
                    onDeleteCourse = { course -> videoViewModel.deleteCourse(course) },
                    onMoveCourse = { course, up -> videoViewModel.moveCourse(course, up) },
                    onSetCourseCover = { course, data -> videoViewModel.setCourseCover(course, data) },
                    onAddUnitToCourse = { course, title -> videoViewModel.addUnitToCourse(course, title) },
                    onAddUnit = { subject, title -> videoViewModel.addUnit(subject, title) },
                    onRenameUnit = { unit, title -> videoViewModel.renameUnit(unit, title) },
                    onDeleteUnit = { unit -> videoViewModel.deleteUnit(unit) },
                    onMoveUnit = { unit, up -> videoViewModel.moveUnit(unit, up) },
                    onMoveLesson = { video, up -> videoViewModel.moveLesson(video, up) },
                    onMoveLessonToUnit = { video, unitId -> videoViewModel.moveLessonToUnit(video, unitId) },
                    onAddLessonToUnit = { course, unit, title, url, duration ->
                        videoViewModel.addLessonToUnit(course, unit, title, url, duration)
                    },
                    onAddUploadedLessonToUnit = { course, unit, title, ctx, uri, name, mime, duration ->
                        videoViewModel.addUploadedLessonToUnit(ctx, course, unit, title, uri, name, mime, duration)
                    },
                    onAddCourseAttachmentUrl = { course, title, url ->
                        videoViewModel.addCourseAttachmentUrl(course, title, url)
                    },
                    onUploadCourseAttachmentFile = { ctx, course, uri, title, fileName, mime ->
                        videoViewModel.uploadCourseAttachmentFile(ctx, course, uri, title, fileName, mime)
                    },
                    onDeleteCourseAttachment = { course, attachment ->
                        videoViewModel.deleteCourseAttachment(course, attachment)
                    },
                    onImportBac2027Pack = { videoViewModel.importBaccalaureate2027Pack() },
                    onUpdateVideo = { video, edit, cover, removeCover, onComplete ->
                        videoViewModel.updateVideoDetails(video, edit, cover, removeCover, onComplete)
                    },
                    onNotify = { mainViewModel.showMessage(it) },
                    sheetMessage = videoMessage,
                    coursesLoadError = videoDataLoadError,
                    onReloadCourses = { videoViewModel.reloadCoursesAndUnits() },
                    enrolledCourseIds = enrolledCourseIds,
                    courseCodes = selectedCourseCodes,
                    codesError = videoCodesError,
                    onAddCourseWithPricing = { title, subject, cover, description, teacher, teacherBio, paid, price, contact ->
                        videoViewModel.addCourse(title, subject, cover, description, teacher, teacherBio, paid, price, contact)
                    },
                    onUpdateCoursePricing = { course, paid, price, contact ->
                        videoViewModel.updateCoursePricing(course, paid, price, contact)
                    },
                    onObserveCourseCodes = { courseId -> videoViewModel.observeCodesForCourse(courseId) },
                    onGenerateCourseCodes = { courseId, count, maxUses, note, customCode ->
                        videoViewModel.generateCourseCodes(courseId, count, maxUses, note, customCode)
                    },
                    onToggleCodeActive = { code -> videoViewModel.toggleCourseCodeActive(code) },
                    onDeleteCourseCode = { code -> videoViewModel.deleteCourseCode(code) },
                    onRedeemCourseCode = { courseId, rawCode, cb ->
                        videoViewModel.redeemCourseCode(courseId, rawCode, cb)
                    },
                    onLookupCoupon = { rawCode, courseId, cb ->
                        videoViewModel.lookupCoupon(rawCode, courseId, cb)
                    },
                    onRedeemFreeCoupon = { courseId, rawCode, cb ->
                        videoViewModel.redeemFreeCoupon(courseId, rawCode, cb)
                    },
                    exams = allExamsList,
                    myExamResults = myExamResultsList,
                    onOpenExamsForCourse = { courseId ->
                        examsCourseFilterId = courseId
                        showExams = true
                    },
                    aiRepository = aiRepository,
                    onOpenAiPrompt = { subj, topic, prompt ->
                        prefilledSubject = subj
                        prefilledTopic = topic
                        prefilledChatPrompt = prompt
                        currentTab = AppTab.AI
                    },
                    onSaveAiToVault = saveToLocalVault,
                    onOpenSupport = openDirectSupport,
                )
            }

            AppTab.BACKLOG -> BacklogScreen(
                lessonsState = lessonsState,
                onAddLesson = { subj, title, unit, priority, mins, notes, url ->
                    mainViewModel.addLesson(subj, title, unit, priority, mins, notes, url)
                },
                onUpdateLesson = { id, subj, title, unit, priority, status, mins, notes, url ->
                    mainViewModel.updateLesson(id, subj, title, unit, priority, status, mins, notes, url)
                },
                onStatusChange = { id, status -> mainViewModel.updateLessonStatus(id, status) },
                onDeleteLesson = { id -> mainViewModel.deleteLesson(id) },
                onAskAiAboutLesson = { lesson ->
                    prefilledSubject = lesson.subject
                    prefilledTopic = lesson.title
                    currentTab = AppTab.AI
                },
                onStartFocusForLesson = { lesson ->
                    prefilledSubject = lesson.subject
                    prefilledTopic = lesson.title
                    currentTab = AppTab.FOCUS
                },
                dailyGoalMinutes = profile?.dailyGoalMinutes ?: 180L,
                examDateEpochDays = profile?.examDateEpochDays ?: 0L,
            )

            AppTab.SCHEDULE -> ScheduleScreen(
                schedulesState = schedulesState,
                lessonsState = lessonsState,
                dailyGoalMinutes = profile?.dailyGoalMinutes ?: 180L,
                aiEnabled = liveConfig.aiTutorEnabled,
                aiPlanState = schedulePlanState,
                onAddSchedule = { day, start, dur, subj, title, notes ->
                    mainViewModel.addScheduleItem(day, start, dur, subj, title, notes = notes)
                },
                onToggleScheduleDone = { id, done -> mainViewModel.toggleScheduleStatus(id, done) },
                onDeleteSchedule = { id -> mainViewModel.deleteScheduleItem(id) },
                onGenerateAiPlan = { pending, goal -> aiViewModel.generateRecoverySchedule(pending, goal) },
                onImportAiPlan = { suggestions -> mainViewModel.importAiSchedule(suggestions) },
                onClearAiPlan = { aiViewModel.clearSchedulePlan() },
                dailyPlan = dailyPlan,
                planLoading = planLoading,
                planGenerating = planGenerating,
                planError = planError,
                examDateEpochDays = profile?.examDateEpochDays ?: 0L,
                onGenerateDailyPlan = { mainViewModel.generateTodayPlan() },
                onTogglePlanTask = { index -> mainViewModel.togglePlanTask(index) },
                onSetExamDate = { epochDays -> mainViewModel.setExamDate(epochDays) },
            )

            AppTab.FORUM -> ForumScreen(
                profile = profile,
                liveConfig = liveConfig,
                activeRoomId = activeRoomId,
                messagesState = chatMessagesState,
                postsState = forumPostsState,
                repliesState = activeRepliesState,
                resourcesState = resourcesState,
                selectedPostId = selectedPostId,
                currentUserId = currentUserId,
                isAdmin = isAdmin,
                onSelectRoom = { communityViewModel.selectRoom(it) },
                onSelectPost = { communityViewModel.selectPost(it) },
                onSendMessage = { roomId, text, replyTo, attachment ->
                    communityViewModel.sendChatMessage(
                        roomId = roomId,
                        authorName = profile?.displayName ?: defaultDisplayName,
                        authorTrack = profile?.studentTrack ?: "علمي علوم",
                        authorRole = callerRole,
                        text = text,
                        replyTo = replyTo,
                        attachment = attachment,
                    )
                },
                onToggleChatLike = { communityViewModel.toggleChatLike(it) },
                onToggleChatPin = { communityViewModel.toggleChatPin(it) },
                onDeleteChatMessage = { msgId ->
                    val blobId = (chatMessagesState as? UiState.Success)?.data
                        ?.firstOrNull { it.id == msgId }?.attachmentBlobId
                    communityViewModel.deleteChatMessage(msgId, blobId)
                },
                onDeleteChatMessagesBatch = { communityViewModel.deleteChatMessagesBatch(it) },
                onCreatePost = { subj, title, body, attachment ->
                    communityViewModel.createForumPost(
                        authorName = profile?.displayName ?: defaultDisplayName,
                        authorTrack = profile?.studentTrack ?: "علمي علوم",
                        authorRole = callerRole,
                        subject = subj,
                        title = title,
                        body = body,
                        attachment = attachment,
                    )
                },
                onUpdatePost = { postId, subj, title, body ->
                    communityViewModel.updateForumPost(postId, subj, title, body)
                },
                onTogglePostUpvote = { communityViewModel.togglePostUpvote(it) },
                onTogglePostSolved = { communityViewModel.togglePostSolved(it) },
                onTogglePostPinned = { communityViewModel.togglePostPinned(it) },
                onDeletePost = { postId ->
                    val blobId = (forumPostsState as? UiState.Success)?.data
                        ?.firstOrNull { it.id == postId }?.attachmentBlobId
                    communityViewModel.deleteForumPost(postId, blobId)
                },
                onAddReply = { postId, text, attachment ->
                    communityViewModel.addForumReply(
                        postId = postId,
                        authorName = profile?.displayName ?: defaultDisplayName,
                        authorTrack = profile?.studentTrack ?: "علمي علوم",
                        authorRole = callerRole,
                        text = text,
                        attachment = attachment,
                    )
                },
                onDeleteReply = { postId, replyId ->
                    val blobId = (activeRepliesState as? UiState.Success)?.data
                        ?.firstOrNull { it.id == replyId }?.attachmentBlobId
                    communityViewModel.deleteForumReply(postId, replyId, blobId)
                },
                onSubmitReport = { type, id, parentPostId, authorId, authorName, snippet, reason ->
                    communityViewModel.submitReport(
                        reporterName = profile?.displayName ?: defaultDisplayName,
                        targetType = type,
                        targetId = id,
                        parentPostId = parentPostId,
                        targetAuthorId = authorId,
                        targetAuthorName = authorName,
                        targetSnippet = snippet,
                        reason = reason,
                    )
                },
                onModerateAuthor = { authorId, status ->
                    mainViewModel.updateUserAccountStatus(authorId, status)
                },
                onOpenCompetitions = { currentTab = AppTab.COMPETITIONS },
                onAskAiAboutPost = { post ->
                    prefilledSubject = post.subject
                    prefilledTopic = post.title
                    prefilledChatPrompt = "اشرح لي هذا السؤال من منتدى الطلاب خطوة بخطوة (${post.subject}): ${post.title}\n${post.body}"
                    currentTab = AppTab.AI
                },
                onRetryChat = { communityViewModel.retryChat() },
                onRetryPosts = { communityViewModel.retryPosts() },
                onRetryReplies = { communityViewModel.retryReplies() },
                onNotify = { mainViewModel.showMessage(it) },
                blobRepository = fileBlobRepository,
                autoDownloadMedia = appSettings.autoDownloadForumMedia,
                onOpenSettings = { currentTab = AppTab.SETTINGS },
                onOpenAnnouncements = { showAnnouncements = true },
                unreadAnnouncementsCount = unreadAnnouncementsCount,
                pendingFriendRequestsCount = incomingFriendRequestsCount,
                openSocialInitially = false,
                onStartDirectChat = { uid, name, track ->
                    socialViewModel.startDirectChat(
                        myName = profile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName,
                        myTrack = profile?.studentTrack?.ifBlank { "علمي علوم" } ?: "علمي علوم",
                        otherUserId = uid,
                        otherName = name,
                        otherTrack = track,
                    )
                    currentTab = AppTab.GROUPS
                },
                onAddFriend = { uid, name, track ->
                    socialViewModel.sendFriendRequest(
                        myName = profile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName,
                        myTrack = profile?.studentTrack?.ifBlank { "علمي علوم" } ?: "علمي علوم",
                        toUserId = uid,
                        toName = name,
                        toTrack = track,
                    )
                },
                socialContent = null,
            )

            AppTab.GROUPS -> {
                val myName = profile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName
                val myTrack = profile?.studentTrack?.ifBlank { "علمي علوم" } ?: "علمي علوم"
                GroupsTabHost(
                    currentUserId = currentUserId,
                    myName = myName,
                    myTrack = myTrack,
                    callerRole = callerRole,
                    isAdmin = isAdmin,
                    fileBlobRepository = fileBlobRepository,
                    autoDownloadForumMedia = appSettings.autoDownloadForumMedia,
                    initialJoinCode = initialJoinCode,
                    paymentInstructions = liveConfig.bannerMessage,
                    socialViewModel = socialViewModel,
                    communityViewModel = communityViewModel,
                    mainViewModel = mainViewModel,
                    onConsumeJoinCode = onConsumeJoinCode,
                    onOpenSettings = { currentTab = AppTab.SETTINGS },
                    onOpenGlobalSpamBot = { showGlobalSpamBot = true },
                )
            }

            AppTab.COMPETITIONS -> CompetitionsScreen(
                competitionsState = competitionsState,
                selectedCompetitionId = selectedCompetitionId,
                questionsState = competitionQuestionsState,
                leaderboardState = competitionLeaderboardState,
                currentUserId = currentUserId,
                isAdmin = isAdmin,
                onSelectCompetition = { competitionViewModel.selectCompetition(it) },
                onSubmitEntry = { compId, score, total, points, elapsed ->
                    competitionViewModel.submitEntry(
                        competitionId = compId,
                        displayName = profile?.displayName ?: defaultDisplayName,
                        studentTrack = profile?.studentTrack ?: "علمي علوم",
                        score = score,
                        totalQuestions = total,
                        pointsEarned = points,
                        elapsedSeconds = elapsed,
                    )
                },
                onNotify = { mainViewModel.showMessage(it) },
                onOpenChallenges = { showChallenges = true },
                onOpenLiveArena = { showLiveArena = true },
                onRetry = { competitionViewModel.retryCompetitions() },
            )

            AppTab.AI -> AiTutorScreen(
                messages = aiMessages,
                isChatLoading = isChatLoading,
                chatError = chatError,
                studyMode = studyMode,
                fastMode = fastMode,
                conversationsState = conversationsState,
                activeConversationId = activeConversationId,
                isHistoryLoading = isHistoryLoading,
                quizState = quizState,
                flashcardsState = flashcardsState,
                summaryState = summaryState,
                gradeState = gradeState,
                prefilledSubject = prefilledSubject,
                prefilledTopic = prefilledTopic,
                prefilledChatPrompt = prefilledChatPrompt,
                onConsumePrefilledChatPrompt = { prefilledChatPrompt = null },
                aiEnabled = liveConfig.aiTutorEnabled,
                onSelectStudyMode = { aiViewModel.selectStudyMode(it) },
                onToggleFastMode = { aiViewModel.toggleFastMode(it) },
                onSendMessage = { text, bitmap -> aiViewModel.sendMessage(text, bitmap) },
                onCancelStreaming = { aiViewModel.cancelStreaming() },
                onRetryLastMessage = { aiViewModel.retryLastMessage() },
                onNewChat = { aiViewModel.startNewConversation() },
                onLoadConversation = { aiViewModel.loadConversation(it) },
                onTogglePinConversation = { aiViewModel.togglePinConversation(it) },
                onRenameConversation = { id, newTitle -> aiViewModel.renameConversation(id, newTitle) },
                onDeleteConversation = { id -> aiViewModel.deleteConversation(id) },
                onRetryHistory = { aiViewModel.retryHistory() },
                onGenerateQuiz = { subj, topic, count, diff -> aiViewModel.generateQuiz(subj, topic, count, diff) },
                onGenerateFlashcards = { subj, topic, count -> aiViewModel.generateFlashcards(subj, topic, count) },
                onSummarizeLesson = { subj, title, notes -> aiViewModel.summarizeLesson(subj, title, notes) },
                onGradeAnswer = { question, points, modelAnswer, answer ->
                    aiViewModel.gradeAnswer(question, points, modelAnswer, answer)
                },
                onAddWeakLessonToBacklog = { subj, topic ->
                    mainViewModel.addLesson(
                        subject = subj,
                        title = topic,
                        unitName = "مراجعة بعد اختبار AI",
                        priority = LessonPriority.HIGH,
                        estimatedMinutes = 45L,
                        notes = "يحتاج مراجعة إضافية بعد الاختبار السريع.",
                        resourceUrl = null,
                    )
                },
                onSaveToVault = saveToLocalVault,
                onNotify = { msg -> mainViewModel.showMessage(msg) },
                websiteAiMessages = websiteAiMessages,
                isWebsiteAiLoading = isWebsiteAiLoading,
                websiteAiError = websiteAiError,
                websiteAiTaskMode = websiteAiTaskMode,
                onSelectWebsiteTaskMode = { aiViewModel.selectWebsiteTaskMode(it) },
                onSendWebsiteAiHelp = { prompt, pageText, detectedQuestions, screenshots, host, mode, lang ->
                    aiViewModel.sendWebsiteAiHelp(prompt, pageText, detectedQuestions, screenshots, host, mode, lang)
                },
                onRetryWebsiteAiHelp = { aiViewModel.retryLastWebsiteAiHelp() },
                onCancelWebsiteAiStreaming = { aiViewModel.cancelWebsiteAiStreaming() },
                onResetWebsiteAiChat = { aiViewModel.resetWebsiteAiChat() },
            )

            AppTab.FOCUS -> FocusTimerScreen(
                sessionsState = sessionsState,
                pomodoroEnabled = liveConfig.pomodoroEnabled,
                initialSubject = prefilledSubject,
                initialLessonTitle = prefilledTopic,
                dailyGoalMinutes = profile?.dailyGoalMinutes ?: 180L,
                onCompleteSession = { subj, mins, title ->
                    mainViewModel.logStudySession(subj, mins, title)
                },
            )

            AppTab.CAMP -> com.example.ui.screens.CampScreen(
                currentUserId = currentUserId,
                userTrack = profile?.studentTrack.orEmpty(),
                backlogLessons = (lessonsState as? UiState.Success)?.data.orEmpty(),
                sessions = (sessionsState as? UiState.Success)?.data.orEmpty(),
                latestVideo = (videosState as? UiState.Success)?.data?.firstOrNull(),
                onOpenExams = {
                    examsCourseFilterId = null
                    showExams = true
                },
                onOpenFocus = { subj, title ->
                    if (subj.isNotBlank()) prefilledSubject = subj
                    prefilledTopic = title
                    currentTab = AppTab.FOCUS
                },
                onOpenBacklog = { currentTab = AppTab.BACKLOG },
                onOpenVideos = { currentTab = AppTab.VIDEOS },
                onOpenLibrary = { currentTab = AppTab.LIBRARY },
                onNotify = { msg -> mainViewModel.showMessage(msg) },
            )

            AppTab.CONTROL -> ControlPanelScreen(
                profileState = profileState,
                videoUnits = videoUnits,
                courses = videoCourses,
                onAddCourse = { title, subject, cover, description, teacher, teacherBio ->
                        videoViewModel.addCourse(title, subject, cover, description, teacher, teacherBio)
                    },
                onRenameCourse = { course, title, description, teacher, teacherBio ->
                        videoViewModel.renameCourse(course, title, description, teacher, teacherBio)
                    },
                onDeleteCourse = { course -> videoViewModel.deleteCourse(course) },
                onMoveCourse = { course, up -> videoViewModel.moveCourse(course, up) },
                onSetCourseCover = { course, data -> videoViewModel.setCourseCover(course, data) },
                onAddUnitToCourse = { course, title -> videoViewModel.addUnitToCourse(course, title) },
                videos = (videosState as? UiState.Success)?.data.orEmpty(),
                videoSubjects = videoSubjectOptions,
                onAddUnit = { subject, title -> videoViewModel.addUnit(subject, title) },
                onRenameUnit = { unit, title -> videoViewModel.renameUnit(unit, title) },
                onDeleteUnit = { unit -> videoViewModel.deleteUnit(unit) },
                onMoveUnit = { unit, up -> videoViewModel.moveUnit(unit, up) },
                onMoveLesson = { video, up -> videoViewModel.moveLesson(video, up) },
                onMoveLessonToUnit = { video, unitId -> videoViewModel.moveLessonToUnit(video, unitId) },
                onDeleteVideo = { video -> videoViewModel.deleteVideo(video) },
                onAddLessonToUnit = { course, unit, title, url, duration ->
                    videoViewModel.addLessonToUnit(course, unit, title, url, duration)
                },
                onUploadLessonToUnit = { course, unit, title, ctx, uri, name, mime, duration ->
                    videoViewModel.addUploadedLessonToUnit(ctx, course, unit, title, uri, name, mime, duration)
                },
                onAddCourseAttachmentUrl = { course, title, url ->
                    videoViewModel.addCourseAttachmentUrl(course, title, url)
                },
                onUploadCourseAttachmentFile = { ctx, course, uri, title, fileName, mime ->
                    videoViewModel.uploadCourseAttachmentFile(ctx, course, uri, title, fileName, mime)
                },
                onDeleteCourseAttachment = { course, attachment ->
                    videoViewModel.deleteCourseAttachment(course, attachment)
                },
                onImportBac2027Pack = { videoViewModel.importBaccalaureate2027Pack() },
                isUploadingVideo = videoUploading,
                videoUploadProgress = videoUploadProgress,
                videoUploadStatusLabel = videoUploadStatus,
                coursesLoadError = videoDataLoadError,
                onReloadCourses = { videoViewModel.reloadCoursesAndUnits() },
                onAddCourseWithPricing = { title, subject, cover, description, teacher, teacherBio, paid, price, contact ->
                    videoViewModel.addCourse(title, subject, cover, description, teacher, teacherBio, paid, price, contact)
                },
                onUpdateCoursePricing = { course, paid, price, contact ->
                    videoViewModel.updateCoursePricing(course, paid, price, contact)
                },
                onToggleSequentialLock = { course, locked ->
                    videoViewModel.setCourseSequentialLock(course, locked)
                },
                courseCodes = selectedCourseCodes,
                codesError = videoCodesError,
                onObserveCourseCodes = { courseId -> videoViewModel.observeCodesForCourse(courseId) },
                onGenerateCourseCodes = { courseId, count, maxUses, note, customCode ->
                    videoViewModel.generateCourseCodes(courseId, count, maxUses, note, customCode)
                },
                onToggleCodeActive = { code -> videoViewModel.toggleCourseCodeActive(code) },
                onDeleteCourseCode = { code -> videoViewModel.deleteCourseCode(code) },
                coupons = allCoupons,
                couponsError = couponsError,
                onObserveCoupons = { videoViewModel.observeAllCoupons() },
                onCreateCoupon = { code, courseId, type, value, maxUses, note ->
                    videoViewModel.createCoupon(code, courseId, type, value, maxUses, note)
                },
                onToggleCouponActive = { coupon -> videoViewModel.toggleCouponActive(coupon) },
                onDeleteCoupon = { coupon -> videoViewModel.deleteCoupon(coupon) },
                manualGrants = selectedCourseGrants,
                grantsError = grantsError,
                onObserveManualGrants = { courseId -> videoViewModel.observeGrantsForCourse(courseId) },
                onGrantCourseWithoutCode = { courseId, uid, name, email, note ->
                    videoViewModel.grantCourseWithoutCode(courseId, uid, name, email, note)
                },
                onRevokeManualGrant = { grant -> videoViewModel.revokeManualGrant(grant) },
                supportTickets = supportAdminTickets,
                selectedSupportMessages = supportSelectedMessages,
                supportTicketsError = supportTicketsError,
                onOpenSupportTicket = { ticketId -> supportViewModel.openTicket(ticketId, asAdmin = true) },
                onSendAdminSupportReply = { ticket, text, cb ->
                    supportViewModel.sendTicketReply(ticket, text, asAdmin = true, onDone = cb)
                },
                onUpdateSupportStatus = { id, status -> supportViewModel.updateTicketStatus(id, status) },
                onDeleteSupportTicket = { id -> supportViewModel.deleteTicket(id) },
                onReloadSupportTickets = { supportViewModel.reloadTickets() },
                onOpenSupport = openDirectSupport,
                onOpenWhiteboard = { showWhiteboard = true },
                onOpenExams = {
                    examsCourseFilterId = null
                    showExams = true
                },
                liveConfigState = liveConfigState,
                resourcesState = resourcesState,
                allUsersState = allUsersState,
                reportsState = reportsState,
                isAdmin = isAdmin,
                isPrimaryOwner = isPrimaryOwner,
                isDarkMode = isDarkMode,
                onToggleDarkMode = { dark ->
                    onDarkModeChanged(dark)
                    mainViewModel.toggleDarkMode(dark)
                },
                onSaveProfile = { name, track, goal, examEpoch, school, dark ->
                    onDarkModeChanged(dark)
                    mainViewModel.updateProfile(
                        displayName = name,
                        studentTrack = track,
                        dailyGoalMinutes = goal,
                        examDateEpochDays = examEpoch,
                        schoolName = school,
                        preferredDarkMode = dark,
                        governorate = profile?.governorate,
                        academicYear = profile?.academicYear,
                        address = profile?.address,
                        phoneNumber = profile?.phoneNumber,
                    )
                },
                onPublishLiveConfig = { title, msg, quote, log, ai, pomo, forum, chatLock, welcome, maint, forceUpd, minCode, latestName, updUrl, updMsg, ver ->
                    mainViewModel.publishLiveConfig(
                        title, msg, quote, log, ai, pomo, forum, chatLock, welcome, maint,
                        forceUpd, minCode, latestName, updUrl, updMsg, ver,
                    )
                },
                onCheckForUpdate = checkForUpdatesNow,
                onPublishResource = { subj, title, summary, url, pub ->
                    mainViewModel.publishResource(subj, title, summary, url, pub)
                },
                onDeleteResource = { id -> mainViewModel.deletePublicResource(id) },
                onUpdateUserStatus = { uid, status -> mainViewModel.updateUserAccountStatus(uid, status) },
                onUpdateUserNote = { uid, note -> mainViewModel.updateUserAdminNote(uid, note) },
                onSetUserModerator = { uid, email, name, makeMod ->
                    mainViewModel.setUserModeratorRole(uid, email, name, makeMod)
                },
                onDeleteUserRecord = { uid -> mainViewModel.deleteUserAccountRecord(uid) },
                onResetUserTwoStep = { uid -> mainViewModel.resetUserTwoStepSecurity(uid) },
                onSetUserTwoStepPin = { uid, salt, hash, len, updatedAt ->
                    mainViewModel.setUserTwoStepPinByOwner(uid, salt, hash, len, updatedAt)
                },
                onUpdateUserAvatar = { uid, b64, useAdmin ->
                    mainViewModel.updateStudentAvatarByAdmin(uid, b64, useAdmin)
                },
                onUpdateReportStatus = { id, status -> communityViewModel.updateReportStatus(id, status) },
                onDeleteReport = { id -> communityViewModel.deleteReport(id) },
                onDeleteReportedContent = { report ->
                    when (report.targetType) {
                        "MESSAGE" -> communityViewModel.deleteChatMessage(report.targetId)
                        "REPLY" -> report.parentPostId?.let { parentId ->
                            communityViewModel.deleteForumReply(parentId, report.targetId)
                        }
                        "SPACE" -> socialViewModel.deleteSpaceById(report.targetId)
                        "SPACE_MESSAGE" -> report.parentPostId?.let { spaceId ->
                            socialViewModel.deleteSpaceMessage(spaceId, report.targetId)
                        }
                        "USER" -> mainViewModel.updateUserAccountStatus(report.targetAuthorId, com.example.data.AccountStatus.BANNED)
                        else -> communityViewModel.deleteForumPost(report.targetId)
                    }
                },
                competitionsState = competitionsState,
                selectedCompetitionId = selectedCompetitionId,
                competitionQuestionsState = competitionQuestionsState,
                competitionLeaderboardState = competitionLeaderboardState,
                isGeneratingAiQuestions = isGeneratingAiQuestions,
                onSelectCompetition = { competitionViewModel.selectCompetition(it) },
                onCreateCompetition = { title, subj, desc, track, mins ->
                    competitionViewModel.createCompetition(title, subj, desc, track, mins)
                },
                onToggleCompetitionActive = { id, active ->
                    competitionViewModel.toggleCompetitionActive(id, active)
                },
                onDeleteCompetition = { id -> competitionViewModel.deleteCompetition(id) },
                onAddCompetitionQuestion = { compId, q, opts, correctIdx, exp, pts, orderIdx, imgB64, imgUrl ->
                    competitionViewModel.addQuestion(compId, q, opts, correctIdx, exp, pts, orderIdx, imgB64, imgUrl)
                },
                onUploadCompetitionQuestionsBatch = { compId, qs, pts, orderIdx ->
                    competitionViewModel.uploadQuestionsBatch(compId, qs, pts, orderIdx)
                },
                onGenerateCompetitionAiQuestions = { compId, subj, topic, count, diff, pts, orderIdx ->
                    competitionViewModel.generateAndUploadAiQuestions(compId, subj, topic, count, diff, pts, orderIdx)
                },
                onDeleteCompetitionQuestion = { compId, qId ->
                    competitionViewModel.deleteQuestion(compId, qId)
                },
                onResetCompetitionEntry = { compId, uid ->
                    competitionViewModel.resetStudentEntry(compId, uid)
                },
                libraryBooksState = libraryBooksState,
                onSaveLibraryBook = { id, title, subj, year, grade, term, track, cat, desc, pdfUrl, pdfBlobId, coverUrl, coverBlobId, theme, sizeLbl, pages, pub, onDone ->
                    libraryViewModel.saveBook(
                        existingBookId = id,
                        title = title,
                        subject = subj,
                        academicYear = year,
                        grade = grade,
                        term = term,
                        track = track,
                        category = cat,
                        description = desc,
                        pdfUrl = pdfUrl,
                        pdfBlobId = pdfBlobId,
                        coverUrl = coverUrl,
                        coverBlobId = coverBlobId,
                        coverTheme = theme,
                        fileSizeLabel = sizeLbl,
                        pagesCount = pages,
                        published = pub,
                        onDone = onDone,
                    )
                },
                onToggleLibraryBookPublished = { book -> libraryViewModel.toggleBookPublished(book) },
                onDeleteLibraryBook = { id -> libraryViewModel.deleteBook(id) },
                blobRepository = fileBlobRepository,
                onNotify = { mainViewModel.showMessage(it) },
                sheetMessage = videoMessage,
                onOpenSettings = { currentTab = AppTab.SETTINGS },
                onShareReport = {
                    shareStudyReport(
                        context = context,
                        displayName = profile?.displayName ?: defaultDisplayName,
                        track = profile?.studentTrack ?: "علمي علوم",
                        lessons = lessons,
                        schedules = schedules,
                    )
                },
                onSignOut = {
                    signOutFromGoogle(credentialManager, scope) {
                        onSignedOut()
                    }
                },
            )

            AppTab.USER -> UserProfileScreen(
                profileState = profileState,
                lessonsState = lessonsState,
                schedulesState = schedulesState,
                sessionsState = sessionsState,
                liveConfig = liveConfig,
                userEmail = Firebase.auth.currentUser?.email,
                isAdmin = isAdmin,
                isPrimaryOwner = isPrimaryOwner,
                openReportsCount = openReportsCount,
                isDarkMode = isDarkMode,
                onToggleDarkMode = { dark ->
                    onDarkModeChanged(dark)
                    mainViewModel.toggleDarkMode(dark)
                },
                onSaveProfile = { name, track, goal, examEpoch, school, dark, gov, year, addr, phone ->
                    onDarkModeChanged(dark)
                    mainViewModel.updateProfile(
                        displayName = name,
                        studentTrack = track,
                        dailyGoalMinutes = goal,
                        examDateEpochDays = examEpoch,
                        schoolName = school,
                        preferredDarkMode = dark,
                        governorate = gov,
                        academicYear = year,
                        address = addr,
                        phoneNumber = phone,
                    )
                },
                onOpenControlPanel = { currentTab = AppTab.CONTROL },
                onOpenSettings = { currentTab = AppTab.SETTINGS },
                onOpenLibrary = { currentTab = AppTab.LIBRARY },
                onOpenVideos = { currentTab = AppTab.VIDEOS },
                onOpenWhiteboard = { showWhiteboard = true },
                onOpenMyResults = { showMyResults = true },
                onOpenLegalInfo = { tab ->
                    legalInitialTab = tab
                    showLegalInfo = true
                },
                onOpenNotifications = { showNotifications = true },
                unreadNotificationsCount = unreadNotifCount,
                onOpenCompetitions = { currentTab = AppTab.COMPETITIONS },
                onOpenSchedule = { currentTab = AppTab.SCHEDULE },
                onOpenFocus = { currentTab = AppTab.FOCUS },
                onShareReport = {
                    shareStudyReport(
                        context = context,
                        displayName = profile?.displayName ?: defaultDisplayName,
                        track = profile?.studentTrack ?: "علمي علوم",
                        lessons = lessons,
                        schedules = schedules,
                    )
                },
                onCheckForUpdate = checkForUpdatesNow,
                myDirectory = myDirectory,
                ownedSpaces = (mySpacesState as? UiState.Success)?.data.orEmpty().filter { it.isOwner(currentUserId) },
                paymentInstructions = liveConfig.bannerMessage.ifBlank { com.example.data.SocialConstants.DEFAULT_PAYMENT_INFO },
                onSavePremiumStyle = { themeKey, statusEmoji ->
                    socialViewModel.updateMyPremiumStyle(themeKey, statusEmoji)
                },
                onClaimUsername = { handle, onDone ->
                    val myName = profile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName
                    val myTrack = profile?.studentTrack?.ifBlank { "علمي علوم" } ?: "علمي علوم"
                    socialViewModel.claimUsername(handle, myName, myTrack, onDone)
                },
                onSavePrivacy = socialViewModel::updatePrivacy,
                onSubmitVerification = { targetType, targetId, targetName, plan, method, ref, receipt, notes ->
                    val myName = profile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName
                    socialViewModel.submitVerificationRequest(myName, targetType, targetId, targetName, plan, method, ref, receipt, notes)
                },
                onSignOut = {
                    signOutFromGoogle(credentialManager, scope) {
                        onSignedOut()
                    }
                },
            )

            AppTab.SETTINGS -> SettingsScreen(
                profile = profile,
                userEmail = Firebase.auth.currentUser?.email,
                isAdmin = isAdmin,
                isPrimaryOwner = isPrimaryOwner,
                onBack = { currentTab = AppTab.HOME },
                onOpenControlPanel = { currentTab = AppTab.CONTROL },
                onCheckForUpdate = checkForUpdatesNow,
                onSignOut = {
                    signOutFromGoogle(credentialManager, scope) {
                        onSignedOut()
                    }
                },
                onNotify = { mainViewModel.showMessage(it) },
                onOpenSupport = openDirectSupport,
                onSyncDarkModeToProfile = { dark ->
                    mainViewModel.toggleDarkMode(dark)
                },
            )
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 1300.dp

        if (useRail) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        allTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                icon = {
                                    NavTabIcon(
                                        tab = tab,
                                        selected = selected,
                                        showBadge = tab == AppTab.CONTROL && isAdmin && openReportsCount > 0,
                                    )
                                },
                                label = { Text(tab.labelAr, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                        screenContent()
                    }
                }
            }
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    val compactTabs = listOf(AppTab.HOME, AppTab.GROUPS, AppTab.FORUM, AppTab.AI, AppTab.USER)
                    val navItems = compactTabs.map { tab ->
                        val selected = currentTab == tab ||
                            ((currentTab == AppTab.BACKLOG || currentTab == AppTab.FOCUS || currentTab == AppTab.CAMP || currentTab == AppTab.SCHEDULE || currentTab == AppTab.LIBRARY || currentTab == AppTab.VIDEOS) && tab == AppTab.HOME) ||
                            (currentTab == AppTab.COMPETITIONS && tab == AppTab.FORUM) ||
                            ((currentTab == AppTab.CONTROL || currentTab == AppTab.SETTINGS) && tab == AppTab.USER)
                        FloatingNavItem(
                            id = tab.route,
                            label = tab.labelAr,
                            selectedIcon = tab.selectedIcon,
                            unselectedIcon = tab.unselectedIcon,
                            selected = selected,
                            showBadge = (tab == AppTab.USER && isAdmin && openReportsCount > 0) ||
                                (tab == AppTab.GROUPS && incomingFriendRequestsCount > 0),
                            testTag = tab.testTag,
                            onClick = { currentTab = tab },
                        )
                    }
                    FloatingPillNavBar(
                        items = navItems,
                        onOpenQuickMenu = { showQuickToolsMenu = true },
                        quickMenuBadge = unreadNotifCount > 0 || unreadAnnouncementsCount > 0 || unreadSupportForUser > 0,
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                ) {
                    screenContent()
                }
            }
        }
    }

    if (showQuickToolsMenu) {
        val scheme = MaterialTheme.colorScheme
        val quickEntries = buildList {
            add(QuickToolEntry("camp", "المعسكر", "جولات وسلسلة", Icons.Filled.LocalFireDepartment, androidx.compose.ui.graphics.Color(0xFF0D9488), testTag = "quick_camp") { currentTab = AppTab.CAMP })
            add(QuickToolEntry("spambot", "بوت سبام 🤖", "أمان واسترجاع", Icons.Filled.SmartToy, androidx.compose.ui.graphics.Color(0xFF0284C7), testTag = "quick_spambot") { showGlobalSpamBot = true })
            add(QuickToolEntry("backlog", "المتراكم", "مهام ودروس", Icons.Filled.Book, androidx.compose.ui.graphics.Color(0xFF6366F1), testTag = "quick_backlog") { currentTab = AppTab.BACKLOG })
            add(QuickToolEntry("videos", "الفيديوهات", "كورسات وشرح", Icons.Filled.PlayCircle, androidx.compose.ui.graphics.Color(0xFF3B82F6), testTag = "quick_videos") { currentTab = AppTab.VIDEOS })
            add(QuickToolEntry("library", "المكتبة", "كتب وملفات PDF", Icons.Filled.MenuBook, androidx.compose.ui.graphics.Color(0xFF8B5CF6), testTag = "quick_library") { currentTab = AppTab.LIBRARY })
            add(QuickToolEntry("exams", "الامتحانات", "اختياري ومقالي", Icons.Filled.Quiz, androidx.compose.ui.graphics.Color(0xFFEF4444), testTag = "quick_exams") { examsCourseFilterId = null; showExams = true })
            add(QuickToolEntry("honor_roll", "لوحة الشرف", "تكريم الأبطال", Icons.Filled.EmojiEvents, androidx.compose.ui.graphics.Color(0xFFF59E0B), testTag = "quick_honor_roll") { showHonorRoll = true })
            add(QuickToolEntry("groups", "الجروبات", "قنوات ومحادثات", Icons.Filled.Groups, scheme.secondary, badgeCount = incomingFriendRequestsCount, testTag = "quick_groups") { currentTab = AppTab.GROUPS })
            add(QuickToolEntry("schedule", "الجدول", "مواعيد المذاكرة", Icons.Filled.Schedule, androidx.compose.ui.graphics.Color(0xFFF59E0B), testTag = "quick_schedule") { currentTab = AppTab.SCHEDULE })
            add(QuickToolEntry("focus", "التركيز", "مؤقت بومودورو", Icons.Filled.Timer, androidx.compose.ui.graphics.Color(0xFF06B6D4), testTag = "quick_focus") { currentTab = AppTab.FOCUS })
            add(QuickToolEntry("whiteboard", "السبورة", "رسم وشرح حر", Icons.Filled.Draw, androidx.compose.ui.graphics.Color(0xFFEC4899), testTag = "quick_whiteboard") { showWhiteboard = true })
            add(QuickToolEntry("saved", "المحفوظات", "ملاحظاتك الخاصة", Icons.Filled.Bookmark, androidx.compose.ui.graphics.Color(0xFF059669), testTag = "quick_saved") { showSavedItems = true })
            add(QuickToolEntry("arena", "الساحة", "تحديات مباشرة", Icons.Filled.LiveTv, androidx.compose.ui.graphics.Color(0xFFF97316), testTag = "quick_arena") { showLiveArena = true })
            add(QuickToolEntry("announcements", "الإعلانات", "أخبار المنصة", Icons.Filled.Campaign, scheme.primary, badgeCount = unreadAnnouncementsCount, testTag = "quick_announcements") { showAnnouncements = true })
            add(QuickToolEntry("notifications", "الإشعارات", "تنبيهاتك", Icons.Filled.Notifications, androidx.compose.ui.graphics.Color(0xFF0284C7), badgeCount = unreadNotifCount, testTag = "quick_notifications") { showNotifications = true })
            add(QuickToolEntry("support", "الدعم الفني", "تواصل مباشر", Icons.Filled.SupportAgent, androidx.compose.ui.graphics.Color(0xFF10B981), badgeCount = unreadSupportForUser, testTag = "quick_support") { openDirectSupport() })
            add(QuickToolEntry("settings", "الإعدادات", "المظهر والحساب", Icons.Filled.Settings, androidx.compose.ui.graphics.Color(0xFF64748B), testTag = "quick_settings") { currentTab = AppTab.SETTINGS })
            if (isAdmin) {
                add(QuickToolEntry("control", "لوحة التحكم", "إدارة المالك", Icons.Filled.Dashboard, androidx.compose.ui.graphics.Color(0xFF7C3AED), badgeCount = openReportsCount, testTag = "quick_control") { currentTab = AppTab.CONTROL })
            }
        }
        QuickToolsLauncherSheet(
            entries = quickEntries,
            onDismiss = { showQuickToolsMenu = false },
        )
    }

    if (showGlobalSpamBot) {
        val myName = profile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName
        val myTrack = profile?.studentTrack?.ifBlank { "علمي علوم" } ?: "علمي علوم"
        val myCode = myDirectory?.friendCode?.ifBlank {
            com.example.data.SocialConstants.generateFriendCode(currentUserId)
        } ?: com.example.data.SocialConstants.generateFriendCode(currentUserId)
        val blockedCount = (blockedUsersState as? UiState.Success)?.data?.size ?: 0
        val mySpaces = (mySpacesState as? UiState.Success)?.data.orEmpty()
        val allAdminSpaces = (allSpacesAdminState as? UiState.Success)?.data.orEmpty()
        GlobalSpamBotChatOverlay(
            currentUserId = currentUserId,
            myName = myName,
            myUsername = myDirectory?.username.orEmpty(),
            myFriendCode = myCode,
            myDirectory = myDirectory,
            isOwnerOrAdmin = isAdmin,
            blockedCount = blockedCount,
            mySpaces = mySpaces,
            allAdminSpaces = allAdminSpaces,
            onBack = { showGlobalSpamBot = false },
            onSubmitAppeal = { space, reason ->
                val appealType = when {
                    space.isBanned(currentUserId) -> "UNBAN"
                    space.suspended -> "UNSUSPEND"
                    else -> "ACCOUNT_RESTORE"
                }
                socialViewModel.submitSpamBotAppeal(space, myName, appealType, reason)
            },
            onSubmitGeneralReport = { reason ->
                communityViewModel.submitReport(
                    reporterName = myName,
                    targetType = "SPAM_BOT_REPORT",
                    targetId = currentUserId,
                    parentPostId = null,
                    targetAuthorId = currentUserId,
                    targetAuthorName = myName,
                    targetSnippet = reason.take(120),
                    reason = reason,
                )
            },
            onRestoreAllBannedInSpace = { space ->
                val appeals = (activeSpaceAppealsState as? UiState.Success)?.data.orEmpty()
                socialViewModel.restoreAllBannedAccounts(space, appeals, myName, myTrack, callerRole)
            },
            onNotify = { mainViewModel.showMessage(it) },
        )
    }
}

@Composable
private fun OverlayWithSnackbar(
    snackbarHostState: SnackbarHostState,
    content: @Composable () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        content()
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun NavTabIcon(
    tab: AppTab,
    selected: Boolean,
    showBadge: Boolean,
) {
    if (showBadge) {
        BadgedBox(badge = { Badge() }) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = tab.labelAr,
            )
        }
    } else {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tab.labelAr,
        )
    }
}
