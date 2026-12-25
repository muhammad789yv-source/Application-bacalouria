package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountStatus
import com.example.data.AiScheduleSuggestion
import com.example.data.AppRepository
import com.example.data.BacklogLesson
import com.example.data.LessonPriority
import com.example.data.LessonStatus
import com.example.data.LiveAppConfig
import com.example.data.PublicResource
import com.example.data.ScheduleItem
import com.example.data.StudySession
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.friendlyArabicFirestoreError
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: AppRepository,
    val currentUserId: String,
    private val defaultDisplayName: String,
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _isPrimaryOwner = MutableStateFlow(repository.isPrimaryOwnerSession())
    val isPrimaryOwner: StateFlow<Boolean> = _isPrimaryOwner.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            initializeSession()
        }
    }

    private suspend fun initializeSession() {
        repository.ensureProfileExists(currentUserId, defaultDisplayName)
            .onFailure { err ->
                Log.w(TAG, "ensureProfileExists failed", err)
                _snackbarMessage.value = friendlyArabicFirestoreError(err)
            }
        _isPrimaryOwner.value = repository.isPrimaryOwnerSession()
        _isAdmin.value = repository.checkIsAdmin(currentUserId)
    }

    private fun Throwable.unwrapFirestoreOrRethrow(): Throwable {
        val firestoreError = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && this is CancellationException) throw this
        return firestoreError ?: this
    }

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreOrRethrow()
                Log.w(TAG, "Error observing profile", root)
                emit(UiState.Error(friendlyArabicFirestoreError(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val lessonsState: StateFlow<UiState<List<BacklogLesson>>> =
        repository.observeLessons(currentUserId)
            .map<List<BacklogLesson>, UiState<List<BacklogLesson>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreOrRethrow()
                Log.w(TAG, "Error observing lessons", root)
                emit(UiState.Error(friendlyArabicFirestoreError(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val schedulesState: StateFlow<UiState<List<ScheduleItem>>> =
        repository.observeSchedules(currentUserId)
            .map<List<ScheduleItem>, UiState<List<ScheduleItem>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreOrRethrow()
                Log.w(TAG, "Error observing schedules", root)
                emit(UiState.Error(friendlyArabicFirestoreError(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val sessionsState: StateFlow<UiState<List<StudySession>>> =
        repository.observeStudySessions(currentUserId)
            .map<List<StudySession>, UiState<List<StudySession>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreOrRethrow()
                Log.w(TAG, "Error observing study sessions", root)
                emit(UiState.Error(friendlyArabicFirestoreError(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val liveConfigState: StateFlow<UiState<LiveAppConfig>> =
        repository.observeLiveConfig(currentUserId)
            .map<LiveAppConfig, UiState<LiveAppConfig>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreOrRethrow()
                Log.w(TAG, "Error observing live config", root)
                emit(UiState.Error(friendlyArabicFirestoreError(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val resourcesState: StateFlow<UiState<List<PublicResource>>> =
        isAdmin
            .flatMapLatest { admin ->
                repository.observePublicResources(currentUserId, includeUnpublished = admin)
            }
            .map<List<PublicResource>, UiState<List<PublicResource>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreOrRethrow()
                Log.w(TAG, "Error observing resources", root)
                emit(UiState.Error(friendlyArabicFirestoreError(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val allUsersState: StateFlow<UiState<List<UserProfile>>> =
        isAdmin
            .flatMapLatest { admin ->
                if (admin) repository.observeAllUsers(currentUserId)
                else flowOf(emptyList())
            }
            .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreOrRethrow()
                Log.w(TAG, "Error observing all users", root)
                emit(UiState.Error(friendlyArabicFirestoreError(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    private fun runMutation(successMessage: String? = null, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = block()
                res.onSuccess {
                    if (successMessage != null) _snackbarMessage.value = successMessage
                }.onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage?.takeIf { it.isNotBlank() && !it.contains("PERMISSION") }
                        ?: friendlyArabicFirestoreError(err)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun addLesson(
        subject: String,
        title: String,
        unitName: String,
        priority: LessonPriority,
        estimatedMinutes: Long,
        notes: String?,
        resourceUrl: String?,
    ) {
        runMutation("تمت إضافة الدرس إلى المتراكم بنجاح") {
            repository.addLesson(currentUserId, subject, title, unitName, priority, estimatedMinutes, notes, resourceUrl)
        }
    }

    fun updateLesson(
        lessonId: String,
        subject: String,
        title: String,
        unitName: String,
        priority: LessonPriority,
        status: LessonStatus,
        estimatedMinutes: Long,
        notes: String?,
        resourceUrl: String?,
    ) {
        runMutation("تم تحديث بيانات الدرس") {
            repository.updateLesson(
                currentUserId, lessonId, subject, title, unitName, priority, status, estimatedMinutes, notes, resourceUrl,
            )
        }
    }

    fun updateLessonStatus(lessonId: String, status: LessonStatus) {
        val msg = when (status) {
            LessonStatus.COMPLETED -> "أحسنت! تم إنجاز الدرس"
            LessonStatus.IN_PROGRESS -> "جاري مذاكرة الدرس الآن"
            LessonStatus.PENDING -> "أُعيد الدرس إلى المتراكم"
        }
        runMutation(msg) {
            repository.updateLessonStatus(currentUserId, lessonId, status)
        }
    }

    fun deleteLesson(lessonId: String) {
        runMutation("تم حذف الدرس") {
            repository.deleteLesson(currentUserId, lessonId)
        }
    }

    fun addScheduleItem(
        dayOfWeek: Int,
        startTime: String,
        durationMinutes: Long,
        subject: String,
        title: String,
        lessonId: String? = null,
        notes: String? = null,
    ) {
        runMutation("تمت إضافة الحصة إلى الجدول") {
            repository.addScheduleItem(currentUserId, dayOfWeek, startTime, durationMinutes, subject, title, lessonId, notes)
        }
    }

    fun importAiSchedule(suggestions: List<AiScheduleSuggestion>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.importAiSchedule(currentUserId, suggestions)
                    .onSuccess { count ->
                        _snackbarMessage.value = "تم استيراد $count جلسات إلى جدولك بنجاح"
                    }
                    .onFailure { err ->
                        _snackbarMessage.value = friendlyArabicFirestoreError(err)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun toggleScheduleStatus(scheduleId: String, done: Boolean) {
        runMutation {
            repository.toggleScheduleStatus(currentUserId, scheduleId, done)
        }
    }

    fun deleteScheduleItem(scheduleId: String) {
        runMutation("تم حذف الحصة من الجدول") {
            repository.deleteScheduleItem(currentUserId, scheduleId)
        }
    }

    fun logStudySession(subject: String, durationMinutes: Long, lessonTitle: String?) {
        runMutation("عاش! تم تسجيل $durationMinutes دقيقة تركيز") {
            repository.logStudySession(currentUserId, subject, durationMinutes, lessonTitle)
        }
    }

    fun updateProfile(
        displayName: String,
        studentTrack: String,
        dailyGoalMinutes: Long,
        examDateEpochDays: Long,
        schoolName: String?,
        preferredDarkMode: Boolean,
    ) {
        runMutation("تم حفظ إعدادات حسابك") {
            repository.updateProfile(
                currentUserId, displayName, studentTrack, dailyGoalMinutes, examDateEpochDays, schoolName, preferredDarkMode,
            )
        }
    }

    fun toggleDarkMode(darkMode: Boolean) {
        runMutation {
            repository.toggleDarkMode(currentUserId, darkMode)
        }
    }

    fun checkForUpdateNow(currentVersionCode: Int) {
        viewModelScope.launch {
            repository.refreshLiveConfig()
                .onSuccess { cfg ->
                    val needsUpdate = cfg.minRequiredVersionCode > currentVersionCode
                    _snackbarMessage.value = when {
                        cfg.forceUpdateEnabled && needsUpdate ->
                            "يتوفر تحديث إجباري جديد (v${cfg.latestVersionName}) — يرجى التحديث الآن."
                        needsUpdate ->
                            "يتوفر تحديث جديد اختياري (v${cfg.latestVersionName})."
                        else ->
                            "أنت تستخدم أحدث إصدار من التطبيق حالياً."
                    }
                }
                .onFailure { err ->
                    _snackbarMessage.value = friendlyArabicFirestoreError(err)
                }
        }
    }

    fun publishLiveConfig(
        bannerTitle: String,
        bannerMessage: String,
        dailyQuote: String,
        changelogNote: String,
        aiTutorEnabled: Boolean,
        pomodoroEnabled: Boolean,
        forumEnabled: Boolean,
        chatLocked: Boolean,
        forumWelcomeMessage: String,
        maintenanceMode: Boolean,
        forceUpdateEnabled: Boolean,
        minRequiredVersionCode: Long,
        latestVersionName: String,
        updateUrl: String,
        updateMessage: String,
        nextVersion: Long,
    ) {
        runMutation("تم نشر التحديث السحابي الفوري لجميع الطلاب!") {
            repository.publishLiveConfig(
                bannerTitle, bannerMessage, dailyQuote, changelogNote,
                aiTutorEnabled, pomodoroEnabled, forumEnabled, chatLocked,
                forumWelcomeMessage, maintenanceMode,
                forceUpdateEnabled, minRequiredVersionCode, latestVersionName,
                updateUrl, updateMessage, nextVersion,
            )
        }
    }

    fun updateUserAccountStatus(targetUserId: String, status: AccountStatus) {
        val msg = when (status) {
            AccountStatus.ACTIVE -> "تم تفعيل الحساب وفك القيود"
            AccountStatus.MUTED -> "تم كتم الحساب في المنتدى والمحادثة"
            AccountStatus.BANNED -> "تم حظر الحساب من المجتمع"
        }
        runMutation(msg) {
            repository.updateUserAccountStatus(targetUserId, status)
        }
    }

    fun updateUserAdminNote(targetUserId: String, note: String) {
        runMutation("تم حفظ الملاحظة الإدارية") {
            repository.updateUserAdminNote(targetUserId, note)
        }
    }

    fun setUserModeratorRole(
        targetUserId: String,
        targetEmail: String?,
        targetName: String,
        makeModerator: Boolean,
    ) {
        val msg = if (makeModerator) "تمت ترقية المستخدم إلى مشرف" else "تمت إعادة المستخدم إلى طالب"
        runMutation(msg) {
            repository.setUserModeratorRole(targetUserId, targetEmail, targetName, makeModerator)
        }
    }

    fun deleteUserAccountRecord(targetUserId: String) {
        runMutation("تم حذف سجل الحساب بنجاح") {
            repository.deleteUserAccountRecord(targetUserId)
        }
    }

    fun publishResource(
        subject: String,
        title: String,
        summary: String,
        url: String?,
        published: Boolean,
    ) {
        runMutation("تم نشر المصدر السحابي بنجاح") {
            repository.publishResource(subject, title, summary, url, published)
        }
    }

    fun deletePublicResource(resourceId: String) {
        runMutation("تم حذف المصدر") {
            repository.deletePublicResource(resourceId)
        }
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
