package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiScheduleSuggestion
import com.example.data.AppRepository
import com.example.data.BaccalaureateDefaults
import com.example.data.BacklogLesson
import com.example.data.DemoData
import com.example.data.LessonPriority
import com.example.data.LessonStatus
import com.example.data.LiveAppConfig
import com.example.data.PublicResource
import com.example.data.ScheduleItem
import com.example.data.ScheduleStatus
import com.example.data.StudySession
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.friendlyArabicFirestoreError
import com.google.firebase.Timestamp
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
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: AppRepository?,
    val currentUserId: String,
    private val defaultDisplayName: String,
    val isDemoMode: Boolean = false,
) : ViewModel() {

    // In-memory backing stores used ONLY in Trial / Demo Mode (zero Firestore calls!)
    private val demoProfile = MutableStateFlow<UserProfile?>(if (isDemoMode) DemoData.sampleProfile() else null)
    private val demoLessons = MutableStateFlow(if (isDemoMode) DemoData.sampleLessons() else emptyList())
    private val demoSchedules = MutableStateFlow(if (isDemoMode) DemoData.sampleSchedules() else emptyList())
    private val demoSessions = MutableStateFlow(if (isDemoMode) DemoData.sampleSessions() else emptyList())
    private val demoLiveConfig = MutableStateFlow(if (isDemoMode) DemoData.sampleLiveConfig() else LiveAppConfig())
    private val demoResources = MutableStateFlow(if (isDemoMode) DemoData.sampleResources() else emptyList())

    private val _isAdmin = MutableStateFlow(isDemoMode)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        if (!isDemoMode && repository != null) {
            viewModelScope.launch {
                repository.ensureProfileExists(currentUserId, defaultDisplayName)
                _isAdmin.value = repository.checkIsAdmin(currentUserId)
            }
        }
    }

    private fun Throwable.unwrapFirestoreOrRethrow(): Throwable {
        val firestoreError = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && this is CancellationException) throw this
        return firestoreError ?: this
    }

    val profileState: StateFlow<UiState<UserProfile?>> = if (isDemoMode || repository == null) {
        demoProfile.map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(demoProfile.value))
    } else {
        repository.observeProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreOrRethrow()
                Log.w(TAG, "Error observing profile", root)
                emit(UiState.Error(friendlyArabicFirestoreError(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    val lessonsState: StateFlow<UiState<List<BacklogLesson>>> = if (isDemoMode || repository == null) {
        demoLessons.map<List<BacklogLesson>, UiState<List<BacklogLesson>>> { UiState.Success(sortLessons(it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(sortLessons(demoLessons.value)))
    } else {
        repository.observeLessons(currentUserId)
            .map<List<BacklogLesson>, UiState<List<BacklogLesson>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreOrRethrow()
                Log.w(TAG, "Error observing lessons", root)
                emit(UiState.Error(friendlyArabicFirestoreError(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    val schedulesState: StateFlow<UiState<List<ScheduleItem>>> = if (isDemoMode || repository == null) {
        demoSchedules.map<List<ScheduleItem>, UiState<List<ScheduleItem>>> { list ->
            UiState.Success(list.sortedWith(compareBy({ it.dayOfWeek }, { it.startTime })))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(demoSchedules.value))
    } else {
        repository.observeSchedules(currentUserId)
            .map<List<ScheduleItem>, UiState<List<ScheduleItem>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreOrRethrow()
                Log.w(TAG, "Error observing schedules", root)
                emit(UiState.Error(friendlyArabicFirestoreError(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    val sessionsState: StateFlow<UiState<List<StudySession>>> = if (isDemoMode || repository == null) {
        demoSessions.map<List<StudySession>, UiState<List<StudySession>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(demoSessions.value))
    } else {
        repository.observeStudySessions(currentUserId)
            .map<List<StudySession>, UiState<List<StudySession>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreOrRethrow()
                Log.w(TAG, "Error observing study sessions", root)
                emit(UiState.Error(friendlyArabicFirestoreError(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    val liveConfigState: StateFlow<UiState<LiveAppConfig>> = if (isDemoMode || repository == null) {
        demoLiveConfig.map<LiveAppConfig, UiState<LiveAppConfig>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(demoLiveConfig.value))
    } else {
        repository.observeLiveConfig(currentUserId)
            .map<LiveAppConfig, UiState<LiveAppConfig>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreOrRethrow()
                Log.w(TAG, "Error observing live config", root)
                emit(UiState.Error(friendlyArabicFirestoreError(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    val resourcesState: StateFlow<UiState<List<PublicResource>>> = if (isDemoMode || repository == null) {
        demoResources.map<List<PublicResource>, UiState<List<PublicResource>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(demoResources.value))
    } else {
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
    }

    private fun sortLessons(list: List<BacklogLesson>): List<BacklogLesson> =
        list.sortedWith(
            compareBy<BacklogLesson> {
                when (it.statusEnum) {
                    LessonStatus.PENDING -> 0
                    LessonStatus.IN_PROGRESS -> 1
                    LessonStatus.COMPLETED -> 2
                }
            }.thenBy {
                when (it.priorityEnum) {
                    LessonPriority.HIGH -> 0
                    LessonPriority.MEDIUM -> 1
                    LessonPriority.LOW -> 2
                }
            }.thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) },
        )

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
        if (isDemoMode || repository == null) {
            val newItem = BacklogLesson(
                id = "demo_${UUID.randomUUID().toString().take(8)}",
                userId = currentUserId,
                subject = subject,
                title = title.trim(),
                unitName = unitName.trim(),
                priority = priority.name,
                status = LessonStatus.PENDING.name,
                estimatedMinutes = estimatedMinutes.coerceIn(5L, 600L),
                notes = notes?.trim()?.ifEmpty { null },
                resourceUrl = resourceUrl?.trim()?.ifEmpty { null },
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now(),
            )
            demoLessons.value = listOf(newItem) + demoLessons.value
            _snackbarMessage.value = "تمت إضافة الدرس (وضع التجربة المحلي)"
            return
        }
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
        if (isDemoMode || repository == null) {
            demoLessons.value = demoLessons.value.map {
                if (it.id == lessonId) {
                    it.copy(
                        subject = subject,
                        title = title.trim(),
                        unitName = unitName.trim(),
                        priority = priority.name,
                        status = status.name,
                        estimatedMinutes = estimatedMinutes.coerceIn(5L, 600L),
                        notes = notes?.trim()?.ifEmpty { null },
                        resourceUrl = resourceUrl?.trim()?.ifEmpty { null },
                        updatedAt = Timestamp.now(),
                    )
                } else it
            }
            _snackbarMessage.value = "تم تحديث الدرس (وضع التجربة)"
            return
        }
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
        if (isDemoMode || repository == null) {
            demoLessons.value = demoLessons.value.map {
                if (it.id == lessonId) it.copy(status = status.name, updatedAt = Timestamp.now()) else it
            }
            _snackbarMessage.value = msg
            return
        }
        runMutation(msg) {
            repository.updateLessonStatus(currentUserId, lessonId, status)
        }
    }

    fun deleteLesson(lessonId: String) {
        if (isDemoMode || repository == null) {
            demoLessons.value = demoLessons.value.filterNot { it.id == lessonId }
            _snackbarMessage.value = "تم حذف الدرس"
            return
        }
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
        if (isDemoMode || repository == null) {
            val newItem = ScheduleItem(
                id = "demo_s_${UUID.randomUUID().toString().take(8)}",
                userId = currentUserId,
                dayOfWeek = dayOfWeek.coerceIn(1, 7).toLong(),
                startTime = startTime.ifBlank { "16:00" },
                durationMinutes = durationMinutes.coerceIn(10L, 360L),
                subject = subject,
                title = title.trim(),
                status = ScheduleStatus.PLANNED.name,
                lessonId = lessonId,
                notes = notes?.trim()?.ifEmpty { null },
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now(),
            )
            demoSchedules.value = demoSchedules.value + newItem
            _snackbarMessage.value = "تمت إضافة الحصة إلى الجدول (معاينة محلية)"
            return
        }
        runMutation("تمت إضافة الحصة إلى الجدول") {
            repository.addScheduleItem(currentUserId, dayOfWeek, startTime, durationMinutes, subject, title, lessonId, notes)
        }
    }

    fun importAiSchedule(suggestions: List<AiScheduleSuggestion>) {
        if (isDemoMode || repository == null) {
            val added = suggestions.take(14).map { s ->
                ScheduleItem(
                    id = "demo_ai_${UUID.randomUUID().toString().take(8)}",
                    userId = currentUserId,
                    dayOfWeek = s.dayOfWeek.coerceIn(1, 7).toLong(),
                    startTime = s.startTime.ifBlank { "16:00" },
                    durationMinutes = s.durationMinutes.toLong().coerceIn(10L, 360L),
                    subject = s.subject,
                    title = s.title,
                    status = ScheduleStatus.PLANNED.name,
                    notes = s.tip.ifBlank { null },
                    createdAt = Timestamp.now(),
                    updatedAt = Timestamp.now(),
                )
            }
            demoSchedules.value = demoSchedules.value + added
            _snackbarMessage.value = "تم استيراد ${added.size} جلسات ذكية إلى جدولك!"
            return
        }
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
        if (isDemoMode || repository == null) {
            demoSchedules.value = demoSchedules.value.map {
                if (it.id == scheduleId) {
                    it.copy(status = if (done) ScheduleStatus.DONE.name else ScheduleStatus.PLANNED.name, updatedAt = Timestamp.now())
                } else it
            }
            return
        }
        runMutation {
            repository.toggleScheduleStatus(currentUserId, scheduleId, done)
        }
    }

    fun deleteScheduleItem(scheduleId: String) {
        if (isDemoMode || repository == null) {
            demoSchedules.value = demoSchedules.value.filterNot { it.id == scheduleId }
            _snackbarMessage.value = "تم حذف الحصة من الجدول"
            return
        }
        runMutation("تم حذف الحصة من الجدول") {
            repository.deleteScheduleItem(currentUserId, scheduleId)
        }
    }

    fun logStudySession(subject: String, durationMinutes: Long, lessonTitle: String?) {
        if (isDemoMode || repository == null) {
            val mins = durationMinutes.coerceIn(1L, 300L)
            val newSession = StudySession(
                id = "demo_ses_${UUID.randomUUID().toString().take(8)}",
                userId = currentUserId,
                subject = subject,
                durationMinutes = mins,
                lessonTitle = lessonTitle,
                createdAt = Timestamp.now(),
            )
            demoSessions.value = listOf(newSession) + demoSessions.value
            demoProfile.value = demoProfile.value?.let {
                it.copy(totalStudyMinutes = it.totalStudyMinutes + mins, updatedAt = Timestamp.now())
            }
            _snackbarMessage.value = "عاش! تم تسجيل $mins دقيقة تركيز"
            return
        }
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
        if (isDemoMode || repository == null) {
            demoProfile.value = demoProfile.value?.copy(
                displayName = displayName.trim().ifBlank { "محمد (حساب تجريبي)" },
                studentTrack = studentTrack,
                dailyGoalMinutes = dailyGoalMinutes.coerceIn(15L, 720L),
                examDateEpochDays = examDateEpochDays,
                schoolName = schoolName,
                preferredDarkMode = preferredDarkMode,
                updatedAt = Timestamp.now(),
            )
            _snackbarMessage.value = "تم حفظ الإعدادات (وضع التجربة المحلي)"
            return
        }
        runMutation("تم حفظ إعدادات حسابك") {
            repository.updateProfile(
                currentUserId, displayName, studentTrack, dailyGoalMinutes, examDateEpochDays, schoolName, preferredDarkMode,
            )
        }
    }

    fun toggleDarkMode(darkMode: Boolean) {
        if (isDemoMode || repository == null) {
            demoProfile.value = demoProfile.value?.copy(preferredDarkMode = darkMode)
            return
        }
        runMutation {
            repository.toggleDarkMode(currentUserId, darkMode)
        }
    }

    fun publishLiveConfig(
        bannerTitle: String,
        bannerMessage: String,
        dailyQuote: String,
        changelogNote: String,
        aiTutorEnabled: Boolean,
        pomodoroEnabled: Boolean,
        maintenanceMode: Boolean,
        nextVersion: Long,
    ) {
        if (isDemoMode || repository == null) {
            demoLiveConfig.value = demoLiveConfig.value.copy(
                configVersion = nextVersion,
                bannerTitle = bannerTitle.trim(),
                bannerMessage = bannerMessage.trim(),
                dailyQuote = dailyQuote.trim(),
                changelogNote = changelogNote.trim(),
                aiTutorEnabled = aiTutorEnabled,
                pomodoroEnabled = pomodoroEnabled,
                maintenanceMode = maintenanceMode,
                updatedBy = BaccalaureateDefaults.DEVELOPER_CREDIT,
                updatedAt = Timestamp.now(),
            )
            _snackbarMessage.value = "تمت معاينة التحديث السحابي v$nextVersion محلياً! سجّل بحساب المشرف لنشره لجميع الطلاب."
            return
        }
        runMutation("تم نشر التحديث السحابي الفوري لجميع الطلاب!") {
            repository.publishLiveConfig(
                bannerTitle, bannerMessage, dailyQuote, changelogNote,
                aiTutorEnabled, pomodoroEnabled, maintenanceMode, nextVersion,
            )
        }
    }

    fun publishResource(
        subject: String,
        title: String,
        summary: String,
        url: String?,
        published: Boolean,
    ) {
        if (isDemoMode || repository == null) {
            val res = PublicResource(
                id = "demo_r_${UUID.randomUUID().toString().take(8)}",
                subject = subject,
                title = title.trim(),
                summary = summary.trim(),
                url = url?.trim()?.ifEmpty { null },
                published = published,
                createdBy = currentUserId,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now(),
            )
            demoResources.value = listOf(res) + demoResources.value
            _snackbarMessage.value = "تمت إضافة المصدر للمعاينة المحلية"
            return
        }
        runMutation("تم نشر المصدر السحابي بنجاح") {
            repository.publishResource(subject, title, summary, url, published)
        }
    }

    fun deletePublicResource(resourceId: String) {
        if (isDemoMode || repository == null) {
            demoResources.value = demoResources.value.filterNot { it.id == resourceId }
            _snackbarMessage.value = "تم حذف المصدر"
            return
        }
        runMutation("تم حذف المصدر") {
            repository.deletePublicResource(resourceId)
        }
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
