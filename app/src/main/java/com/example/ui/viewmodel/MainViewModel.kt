package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountStatus
import com.example.data.AiRepository
import com.example.data.AiScheduleSuggestion
import com.example.data.AppRepository
import com.example.data.BaccalaureateDefaults
import com.example.data.BacklogLesson
import com.example.data.DailyPlan
import com.example.data.LessonPriority
import com.example.data.LessonStatus
import com.example.data.LiveAppConfig
import com.example.data.PublicResource
import com.example.data.ScheduleItem
import com.example.data.StudySession
import com.example.data.StudyStats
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
    private val aiRepository: AiRepository = AiRepository(),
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

    // ===== خطة مذاكرة اليوم =====

    /** رقم اليوم المحلي اللي خطة النهاردة متخزنة عليه. */
    private val planEpochDay = MutableStateFlow(StudyStats.epochDayOf(System.currentTimeMillis()))

    private val _dailyPlan = MutableStateFlow<DailyPlan?>(null)
    val dailyPlan: StateFlow<DailyPlan?> = _dailyPlan.asStateFlow()

    private val _planLoading = MutableStateFlow(true)
    val planLoading: StateFlow<Boolean> = _planLoading.asStateFlow()

    private val _planGenerating = MutableStateFlow(false)
    val planGenerating: StateFlow<Boolean> = _planGenerating.asStateFlow()

    /**
     * رسالة عربية جاهزة لو قراءة الخطة اتقفلت (صلاحيات أو شبكة)، عشان الشاشة تعرض تنبيه
     * وزر إعادة محاولة بدل تحميل ما بيخلصش أبداً.
     */
    private val _planError = MutableStateFlow<String?>(null)
    val planError: StateFlow<String?> = _planError.asStateFlow()

    /** عدد كتابات الخطة الشغالة، عشان تحديث السيرفر القديم ما يمسحش التبديل اللي المستخدم لسه عمله. */
    private var planWritesInFlight = 0

    init {
        viewModelScope.launch {
            planEpochDay
                .flatMapLatest { day ->
                    repository.observeDailyPlan(currentUserId, day)
                        .catch { error ->
                            val root = error.unwrapFirestoreOrRethrow()
                            Log.w(TAG, "Error observing daily plan", root)
                            _planLoading.value = false
                            _planError.value = friendlyArabicFirestoreError(root)
                        }
                }
                .collect { incoming ->
                    _planLoading.value = false
                    _planError.value = null
                    if (planWritesInFlight > 0) return@collect
                    _dailyPlan.value = incoming
                }
        }
    }

    /** لو التطبيق فتح قبل نص الليل وفضل مفتوح بعده، بننقل الخطة ليوم جديد. */
    fun refreshPlanDay() {
        val today = StudyStats.epochDayOf(System.currentTimeMillis())
        if (today != planEpochDay.value) {
            _planLoading.value = true
            planEpochDay.value = today
        }
    }

    private fun subjectsForTrack(track: String): List<String> = when {
        track.contains("رياضة") -> listOf(
            "لغة عربية", "لغة إنجليزية", "رياضيات", "فيزياء", "كيمياء", "لغة ثانية", "تربية دينية",
        )
        track.contains("أدبي") -> listOf(
            "لغة عربية", "لغة إنجليزية", "تاريخ", "جغرافيا", "فلسفة", "لغة ثانية", "تربية دينية",
        )
        else -> listOf(
            "لغة عربية", "لغة إنجليزية", "فيزياء", "كيمياء", "أحياء", "جيولوجيا", "لغة ثانية", "تربية دينية",
        )
    }

    fun generateTodayPlan() {
        if (_planGenerating.value) return
        refreshPlanDay()
        viewModelScope.launch {
            _planGenerating.value = true
            try {
                val profile = (profileState.value as? UiState.Success)?.data
                val sessions = (sessionsState.value as? UiState.Success)?.data.orEmpty()
                val lessons = (lessonsState.value as? UiState.Success)?.data.orEmpty()
                val today = planEpochDay.value
                val track = profile?.studentTrack?.trim().orEmpty()
                    .ifBlank { BaccalaureateDefaults.tracks.first() }
                val examDaysLeft = profile?.examDateEpochDays?.takeIf { it > today }?.minus(today)
                val pending = lessons
                    .filter { it.statusEnum == LessonStatus.PENDING }
                    .sortedWith(
                        compareBy<BacklogLesson> { it.priorityEnum.ordinal }
                            .thenBy { it.createdAt?.seconds ?: Long.MAX_VALUE },
                    )
                val goal = profile?.dailyGoalMinutes?.takeIf { it in 30L..900L } ?: 180L
                aiRepository.generateDailyPlan(
                    track = track,
                    subjects = subjectsForTrack(track),
                    examDaysLeft = examDaysLeft,
                    pendingLessons = pending,
                    lastSevenDaysMinutes = StudyStats.lastDaysMinutes(sessions, 7, today),
                    dailyGoalMinutes = goal,
                )
                    .onSuccess { plan ->
                        persistPlan(
                            plan = plan.copy(epochDay = today),
                            restoreOnFailure = _dailyPlan.value,
                            failurePrefix = "مش قادر أحفظ خطة النهاردة: ",
                        )
                    }
                    .onFailure { err ->
                        _snackbarMessage.value = "مش قادر أجهّز الخطة: " + friendlyArabicFirestoreError(err)
                    }
            } finally {
                _planGenerating.value = false
            }
        }
    }

    /** تبديل المهمة بيتحسّ فوراً، والكتابة بعدها؛ ولو الكتابة اترفضت بنرجّع الشكل زي ما كان. */
    fun togglePlanTask(index: Int) {
        val current = _dailyPlan.value ?: return
        if (index !in current.tasks.indices) return
        val flipped = current.copy(
            tasks = current.tasks.mapIndexed { i, task ->
                if (i == index) task.copy(done = !task.done) else task
            },
        )
        viewModelScope.launch {
            persistPlan(
                plan = flipped,
                restoreOnFailure = current,
                failurePrefix = "مش قادر أحفظ التعديل: ",
            )
        }
    }

    private suspend fun persistPlan(plan: DailyPlan, restoreOnFailure: DailyPlan?, failurePrefix: String) {
        _dailyPlan.value = plan
        planWritesInFlight++
        try {
            val result = repository.saveDailyPlan(currentUserId, plan)
            if (result.isFailure) {
                _dailyPlan.value = restoreOnFailure
                _snackbarMessage.value = failurePrefix + friendlyArabicFirestoreError(
                    result.exceptionOrNull() ?: IllegalStateException("فشل الحفظ"),
                )
            }
        } finally {
            planWritesInFlight--
        }
    }

    /** لو الطالب مالوش تاريخ امتحان، بنسأله عنه ونحفظه من غير ما نغيّر باقي بياناته. */
    fun setExamDate(epochDays: Long) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        runMutation("تم حفظ تاريخ الامتحان") {
            repository.updateProfile(
                userId = currentUserId,
                displayName = profile.displayName,
                studentTrack = profile.studentTrack,
                dailyGoalMinutes = profile.dailyGoalMinutes,
                examDateEpochDays = epochDays,
                schoolName = profile.schoolName,
                preferredDarkMode = profile.preferredDarkMode,
                governorate = profile.governorate,
                academicYear = profile.academicYear,
                address = profile.address,
                phoneNumber = profile.phoneNumber,
            )
        }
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
                    .map<List<PublicResource>, UiState<List<PublicResource>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = error.unwrapFirestoreOrRethrow()
                        Log.w(TAG, "Error observing resources", root)
                        emit(UiState.Error(friendlyArabicFirestoreError(root)))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val allUsersState: StateFlow<UiState<List<UserProfile>>> =
        isAdmin
            .flatMapLatest { admin ->
                val src = if (admin) repository.observeAllUsers(currentUserId) else flowOf(emptyList())
                src.map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = error.unwrapFirestoreOrRethrow()
                        Log.w(TAG, "Error observing all users", root)
                        emit(UiState.Error(friendlyArabicFirestoreError(root)))
                    }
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
        governorate: String? = null,
        academicYear: String? = null,
        address: String? = null,
        phoneNumber: String? = null,
    ) {
        runMutation("تم حفظ وتأمين بيانات حسابك") {
            repository.updateProfile(
                userId = currentUserId,
                displayName = displayName,
                studentTrack = studentTrack,
                dailyGoalMinutes = dailyGoalMinutes,
                examDateEpochDays = examDateEpochDays,
                schoolName = schoolName,
                preferredDarkMode = preferredDarkMode,
                governorate = governorate,
                academicYear = academicYear,
                address = address,
                phoneNumber = phoneNumber,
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

    fun resetUserTwoStepSecurity(targetUserId: String) {
        runMutation("تم إرسال أمر إيقاف القفل وتصفير رمز الحماية للمستخدم") {
            repository.resetUserTwoStepSecurity(targetUserId)
        }
    }

    fun setUserTwoStepPinByOwner(
        targetUserId: String,
        saltB64: String,
        hashB64: String,
        pinLength: Int,
        updatedAtMs: Long,
    ) {
        runMutation("تم تعيين رمز حماية جديد ($pinLength أرقام) للمستخدم") {
            repository.setUserTwoStepPinByOwner(
                targetUserId = targetUserId,
                saltB64 = saltB64,
                hashB64 = hashB64,
                pinLength = pinLength,
                updatedAtMs = updatedAtMs,
            )
        }
    }

    fun updateStudentAvatarByAdmin(
        targetUserId: String,
        adminPhotoBase64: String?,
        useAdminPhoto: Boolean,
    ) {
        val msg = when {
            useAdminPhoto && !adminPhotoBase64.isNullOrBlank() -> "تم تحديث صورة الطالب بنجاح"
            adminPhotoBase64 == "" -> "تم حذف الصورة المخصصة والرجوع لصورة الحساب"
            else -> "تم التبديل إلى صورة حساب الطالب"
        }
        runMutation(msg) {
            repository.updateStudentAvatarByAdmin(
                targetUserId = targetUserId,
                adminPhotoBase64 = adminPhotoBase64,
                useAdminPhoto = useAdminPhoto,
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
