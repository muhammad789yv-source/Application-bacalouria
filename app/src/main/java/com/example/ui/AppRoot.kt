package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.AppRepository
import com.example.data.LessonPriority
import com.example.data.LiveAppConfig
import com.example.data.UiState
import com.example.ui.auth.signOutFromGoogle
import com.example.ui.screens.AiTutorScreen
import com.example.ui.screens.BacklogScreen
import com.example.ui.screens.ControlPanelScreen
import com.example.ui.screens.FocusTimerScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.viewmodel.AiViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.utils.shareStudyReport
import com.google.firebase.firestore.FirebaseFirestore
import java.time.LocalDate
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
    SCHEDULE("schedule", "الجدول", Icons.Filled.Schedule, Icons.Outlined.Schedule, "nav_schedule"),
    AI("ai", "الذكي", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai"),
    FOCUS("focus", "التركيز", Icons.Filled.Timer, Icons.Outlined.Timer, "nav_focus"),
    CONTROL("control", "التحكم", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_control"),
}

@Composable
fun AppRoot(
    currentUserId: String,
    defaultDisplayName: String,
    isDarkMode: Boolean,
    isDemoMode: Boolean = false,
    onDarkModeChanged: (Boolean) -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainViewModel: MainViewModel = viewModel(
        key = "$currentUserId-$isDemoMode",
        factory = viewModelFactory {
            initializer {
                val repo = if (isDemoMode) {
                    null
                } else {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    val databaseId = app.getString(R.string.firestore_database_id)
                    AppRepository(FirebaseFirestore.getInstance(databaseId))
                }
                MainViewModel(repo, currentUserId, defaultDisplayName, isDemoMode = isDemoMode)
            }
        },
    )

    val aiViewModel: AiViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer { AiViewModel() }
        },
    )

    val profileState by mainViewModel.profileState.collectAsStateWithLifecycle()
    val lessonsState by mainViewModel.lessonsState.collectAsStateWithLifecycle()
    val schedulesState by mainViewModel.schedulesState.collectAsStateWithLifecycle()
    val sessionsState by mainViewModel.sessionsState.collectAsStateWithLifecycle()
    val liveConfigState by mainViewModel.liveConfigState.collectAsStateWithLifecycle()
    val resourcesState by mainViewModel.resourcesState.collectAsStateWithLifecycle()
    val isAdmin by mainViewModel.isAdmin.collectAsStateWithLifecycle()
    val snackbarMessage by mainViewModel.snackbarMessage.collectAsStateWithLifecycle()

    val aiMessages by aiViewModel.messages.collectAsStateWithLifecycle()
    val isChatLoading by aiViewModel.isChatLoading.collectAsStateWithLifecycle()
    val chatError by aiViewModel.chatError.collectAsStateWithLifecycle()
    val hasUsedAi by aiViewModel.hasUsedAi.collectAsStateWithLifecycle()
    val studyMode by aiViewModel.studyMode.collectAsStateWithLifecycle()
    val quizState by aiViewModel.quizState.collectAsStateWithLifecycle()
    val flashcardsState by aiViewModel.flashcardsState.collectAsStateWithLifecycle()
    val summaryState by aiViewModel.summaryState.collectAsStateWithLifecycle()
    val schedulePlanState by aiViewModel.schedulePlanState.collectAsStateWithLifecycle()
    val dailyAdviceState by aiViewModel.dailyAdviceState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val lessons = (lessonsState as? UiState.Success)?.data.orEmpty()
    val schedules = (schedulesState as? UiState.Success)?.data.orEmpty()
    val liveConfig = (liveConfigState as? UiState.Success)?.data ?: LiveAppConfig()

    LaunchedEffect(profile?.preferredDarkMode) {
        profile?.preferredDarkMode?.let { savedDark ->
            if (savedDark != isDarkMode) {
                onDarkModeChanged(savedDark)
            }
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

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var prefilledSubject by remember { mutableStateOf<String?>(null) }
    var prefilledTopic by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = currentTab != AppTab.HOME) {
        currentTab = AppTab.HOME
    }

    val visibleTabs = remember(liveConfig.aiTutorEnabled, liveConfig.pomodoroEnabled) {
        listOf(
            AppTab.HOME,
            AppTab.BACKLOG,
            AppTab.SCHEDULE,
            AppTab.AI,
            AppTab.FOCUS,
            AppTab.CONTROL,
        )
    }

    val screenContent: @Composable () -> Unit = {
        when (currentTab) {
            AppTab.HOME -> HomeDashboardScreen(
                profileState = profileState,
                lessonsState = lessonsState,
                schedulesState = schedulesState,
                liveConfigState = liveConfigState,
                isDemoMode = isDemoMode,
                hasUsedAi = hasUsedAi,
                dailyAdviceState = dailyAdviceState,
                onRefreshDailyAdvice = {
                    val todayEpoch = LocalDate.now().toEpochDay()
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
                onEnterSignInFromDemo = { onSignedOut() },
                onGoToBacklog = { currentTab = AppTab.BACKLOG },
                onGoToSchedule = { currentTab = AppTab.SCHEDULE },
                onGoToAiTutor = { currentTab = AppTab.AI },
                onGoToFocus = { currentTab = AppTab.FOCUS },
                onGoToControlPanel = { currentTab = AppTab.CONTROL },
            )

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
            )

            AppTab.AI -> AiTutorScreen(
                messages = aiMessages,
                isChatLoading = isChatLoading,
                chatError = chatError,
                studyMode = studyMode,
                quizState = quizState,
                flashcardsState = flashcardsState,
                summaryState = summaryState,
                prefilledSubject = prefilledSubject,
                prefilledTopic = prefilledTopic,
                aiEnabled = liveConfig.aiTutorEnabled,
                onSelectStudyMode = { aiViewModel.selectStudyMode(it) },
                onSendMessage = { text, bitmap -> aiViewModel.sendMessage(text, bitmap) },
                onClearChat = { aiViewModel.clearChat() },
                onGenerateQuiz = { subj, topic, count, diff -> aiViewModel.generateQuiz(subj, topic, count, diff) },
                onGenerateFlashcards = { subj, topic, count -> aiViewModel.generateFlashcards(subj, topic, count) },
                onSummarizeLesson = { subj, title, notes -> aiViewModel.summarizeLesson(subj, title, notes) },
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
                onNotify = { msg -> mainViewModel.showMessage(msg) },
            )

            AppTab.FOCUS -> FocusTimerScreen(
                sessionsState = sessionsState,
                pomodoroEnabled = liveConfig.pomodoroEnabled,
                initialSubject = prefilledSubject,
                initialLessonTitle = prefilledTopic,
                onCompleteSession = { subj, mins, title ->
                    mainViewModel.logStudySession(subj, mins, title)
                },
            )

            AppTab.CONTROL -> ControlPanelScreen(
                profileState = profileState,
                liveConfigState = liveConfigState,
                resourcesState = resourcesState,
                isAdmin = isAdmin,
                isDarkMode = isDarkMode,
                isDemoMode = isDemoMode,
                onToggleDarkMode = { dark ->
                    onDarkModeChanged(dark)
                    mainViewModel.toggleDarkMode(dark)
                },
                onSaveProfile = { name, track, goal, examEpoch, school, dark ->
                    onDarkModeChanged(dark)
                    mainViewModel.updateProfile(name, track, goal, examEpoch, school, dark)
                },
                onPublishLiveConfig = { title, msg, quote, log, ai, pomo, maint, ver ->
                    mainViewModel.publishLiveConfig(title, msg, quote, log, ai, pomo, maint, ver)
                },
                onPublishResource = { subj, title, summary, url, pub ->
                    mainViewModel.publishResource(subj, title, summary, url, pub)
                },
                onDeleteResource = { id -> mainViewModel.deletePublicResource(id) },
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
                    if (isDemoMode) {
                        onSignedOut()
                    } else {
                        signOutFromGoogle(credentialManager, scope) {
                            onSignedOut()
                        }
                    }
                },
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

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
                        visibleTabs.forEach { tab ->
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
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelAr,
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
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp,
                    ) {
                        Column {
                            HorizontalDivider(
                                thickness = 0.7.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                            ) {
                                // Show 5 primary items comfortably on phone bar; Focus accessible via Home & Backlog quick actions
                                val compactTabs = listOf(AppTab.HOME, AppTab.BACKLOG, AppTab.SCHEDULE, AppTab.AI, AppTab.CONTROL)
                                compactTabs.forEach { tab ->
                                    val selected = currentTab == tab || (currentTab == AppTab.FOCUS && tab == AppTab.HOME)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.labelAr,
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.labelAr,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        },
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                            }
                        }
                    }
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
}
