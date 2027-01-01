package com.example.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiRepository
import com.example.data.EssayGrade
import com.example.data.Exam
import com.example.data.ExamAnswer
import com.example.data.ExamGradingStatus
import com.example.data.ExamQuestion
import com.example.data.ExamRepository
import com.example.data.ExamSubmission
import com.example.data.HonorRollEntry
import com.example.data.HonorRollMode
import com.example.data.QuizDifficulty
import com.example.data.StudentExamResult
import com.example.data.UiState
import com.example.data.friendlyAiError
import com.example.data.friendlyArabicFirestoreError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class ExamViewModel(
    private val examRepository: ExamRepository,
    private val aiRepository: AiRepository,
    private val currentUserId: String,
    private val isAdmin: Boolean,
    private val onNotify: (String) -> Unit,
) : ViewModel() {

    private val _examsState = MutableStateFlow<UiState<List<Exam>>>(UiState.Loading)
    val examsState: StateFlow<UiState<List<Exam>>> = _examsState.asStateFlow()

    private val _myResultsState = MutableStateFlow<UiState<List<StudentExamResult>>>(UiState.Loading)
    val myResultsState: StateFlow<UiState<List<StudentExamResult>>> = _myResultsState.asStateFlow()

    private val _submissionsState = MutableStateFlow<UiState<List<ExamSubmission>>>(UiState.Success(emptyList()))
    val submissionsState: StateFlow<UiState<List<ExamSubmission>>> = _submissionsState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _aiGenerationStatus = MutableStateFlow("")
    val aiGenerationStatus: StateFlow<String> = _aiGenerationStatus.asStateFlow()

    private val _aiGenerationProgress = MutableStateFlow(0 to 0)
    val aiGenerationProgress: StateFlow<Pair<Int, Int>> = _aiGenerationProgress.asStateFlow()

    private val _isGradingAi = MutableStateFlow(false)
    val isGradingAi: StateFlow<Boolean> = _isGradingAi.asStateFlow()

    private val _isSavingHonorRoll = MutableStateFlow(false)
    val isSavingHonorRoll: StateFlow<Boolean> = _isSavingHonorRoll.asStateFlow()

    private var examsJob: Job? = null
    private var resultsJob: Job? = null
    private var submissionsJob: Job? = null

    init {
        startObservers()
    }

    fun startObservers() {
        examsJob?.cancel()
        examsJob = viewModelScope.launch {
            examRepository.observeExams(isAdmin).collect { _examsState.value = it }
        }
        resultsJob?.cancel()
        resultsJob = viewModelScope.launch {
            examRepository.observeMyResults(currentUserId).collect { _myResultsState.value = it }
        }
    }

    fun observeSubmissions(examId: String) {
        submissionsJob?.cancel()
        _submissionsState.value = UiState.Loading
        submissionsJob = viewModelScope.launch {
            examRepository.observeExamSubmissions(examId).collect { _submissionsState.value = it }
        }
    }

    fun stopObservingSubmissions() {
        submissionsJob?.cancel()
        _submissionsState.value = UiState.Success(emptyList())
    }

    fun saveExam(
        examId: String? = null,
        title: String,
        subject: String,
        description: String,
        courseId: String,
        courseTitle: String,
        unitId: String = "",
        timeLimitMinutes: Int,
        passingPercent: Int,
        allowRetake: Boolean,
        maxAttempts: Int = if (allowRetake) 0 else 1,
        shuffleQuestions: Boolean = false,
        shuffleOptions: Boolean = false,
        showAnswersAfterSubmit: Boolean = true,
        published: Boolean,
        isClosed: Boolean = false,
        accessCode: String = "",
        startsAtMs: Long = 0L,
        endsAtMs: Long = 0L,
        coverBase64: String = "",
        questions: List<ExamQuestion>,
        authorName: String,
        onSaved: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            examRepository.saveExam(
                examId = examId,
                title = title,
                subject = subject,
                description = description,
                courseId = courseId,
                courseTitle = courseTitle,
                unitId = unitId,
                timeLimitMinutes = timeLimitMinutes,
                passingPercent = passingPercent,
                allowRetake = allowRetake,
                maxAttempts = maxAttempts,
                shuffleQuestions = shuffleQuestions,
                shuffleOptions = shuffleOptions,
                showAnswersAfterSubmit = showAnswersAfterSubmit,
                published = published,
                isClosed = isClosed,
                accessCode = accessCode,
                startsAtMs = startsAtMs,
                endsAtMs = endsAtMs,
                coverBase64 = coverBase64,
                questions = questions,
                authorName = authorName,
            ).onSuccess { id ->
                onNotify(if (examId.isNullOrBlank()) "تم إنشاء الامتحان ونشره بنجاح." else "تم حفظ تعديلات الامتحان.")
                onSaved(id)
            }.onFailure { err ->
                onNotify(err.localizedMessage?.takeIf { it.isNotBlank() && !it.contains("PERMISSION") } ?: friendlyArabicFirestoreError(err))
            }
            _isSaving.value = false
        }
    }

    fun deleteExam(examId: String) {
        viewModelScope.launch {
            examRepository.deleteExam(examId)
                .onSuccess { onNotify("تم حذف الامتحان.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun togglePublished(exam: Exam) {
        viewModelScope.launch {
            examRepository.togglePublished(exam.id, !exam.published)
                .onSuccess { onNotify(if (!exam.published) "تم نشر الامتحان للطلاب." else "تم إخفاء الامتحان مؤقتاً.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun toggleClosed(exam: Exam) {
        viewModelScope.launch {
            val nextClosed = !exam.isClosed
            examRepository.toggleClosed(exam.id, nextClosed)
                .onSuccess { onNotify(if (nextClosed) "تم إغلاق الامتحان أمام الطلاب." else "تم فتح الامتحان للطلاب.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun verifyCanStartExam(
        exam: Exam,
        localAttemptsCount: Int,
        onAllowed: () -> Unit,
    ) {
        if (isAdmin) {
            onAllowed()
            return
        }
        val limit = exam.effectiveMaxAttempts
        if (limit > 0 && localAttemptsCount >= limit) {
            onNotify(
                if (limit == 1) {
                    "لقد أدّيت هذا الامتحان بالفعل ولا يُسمح بالدخول مرة أخرى نهائياً (1/1)."
                } else {
                    "لقد استنفدت عدد المحاولات المسموحة لهذا الامتحان ($localAttemptsCount/$limit)."
                },
            )
            return
        }
        if (limit <= 0) {
            onAllowed()
            return
        }
        viewModelScope.launch {
            val serverCount = examRepository.getStudentAttemptsCount(exam.id, currentUserId)
            val totalUsed = maxOf(localAttemptsCount, serverCount)
            if (totalUsed >= limit) {
                onNotify(
                    if (limit == 1) {
                        "لقد أدّيت هذا الامتحان بالفعل ولا يُسمح بالدخول مرة أخرى نهائياً (1/1)."
                    } else {
                        "لقد استنفدت عدد المحاولات المسموحة لهذا الامتحان ($totalUsed/$limit)."
                    },
                )
            } else {
                onAllowed()
            }
        }
    }

    fun deleteSubmissionAndResetAttempt(submission: ExamSubmission) {
        viewModelScope.launch {
            examRepository.deleteSubmission(submission.examId, submission.id, submission.userId)
                .onSuccess { onNotify("تم حذف التسليم وإعادة إتاحة المحاولة للطالب (${submission.userName}).") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun resetStudentAttempts(examId: String, userId: String, studentName: String) {
        viewModelScope.launch {
            examRepository.resetStudentAttempts(examId, userId)
                .onSuccess { onNotify("تمت إعادة تعيين عدّاد المحاولات للطالب $studentName بنجاح.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun generateExamWithAi(
        subject: String,
        examTitle: String,
        mcqCount: Int,
        essayCount: Int,
        textContent: String = "",
        fileBytes: ByteArray? = null,
        mimeType: String = "",
        bitmap: Bitmap? = null,
        difficulty: QuizDifficulty = QuizDifficulty.MEDIUM,
        fastMode: Boolean = true,
        topicHint: String = "",
        onResult: (List<ExamQuestion>) -> Unit,
        onError: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isGenerating.value = true
            _aiGenerationProgress.value = 0 to (mcqCount + essayCount).coerceAtLeast(1)
            _aiGenerationStatus.value = if (fastMode) "جارٍ البدء بالوضع السريع ⚡…" else "جارٍ البدء بوضع الدقة 🎯…"
            try {
                aiRepository.generateExamFromFile(
                    subject = subject,
                    examTitle = examTitle,
                    mcqCount = mcqCount,
                    essayCount = essayCount,
                    textContent = textContent,
                    fileBytes = fileBytes,
                    mimeType = mimeType,
                    bitmap = bitmap,
                    difficulty = difficulty,
                    fastMode = fastMode,
                    topicHint = topicHint,
                    onProgress = { found, total, statusText ->
                        _aiGenerationProgress.value = found to total
                        _aiGenerationStatus.value = statusText
                    },
                ).onSuccess { questions ->
                    onNotify("تم تجهيز ${questions.size} سؤال بالذكاء الاصطناعي — راجعها ثم احفظ الامتحان.")
                    onResult(questions)
                }.onFailure { err ->
                    val msg = friendlyAiError(err)
                    onError(msg)
                    onNotify(msg)
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isGenerating.value = false
                _aiGenerationStatus.value = ""
                _aiGenerationProgress.value = 0 to 0
            }
        }
    }

    fun submitExam(
        exam: Exam,
        userName: String,
        studentTrack: String,
        selectedOptions: Map<String, Int>,
        essayTexts: Map<String, String>,
        elapsedSeconds: Int,
        autoGradeEssaysWithAi: Boolean = false,
        essayImages: Map<String, String> = emptyMap(),
        leaveCount: Int = 0,
        onSubmitted: (StudentExamResult) -> Unit,
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val aiGrades = mutableMapOf<String, EssayGrade>()
                if (autoGradeEssaysWithAi && exam.hasEssay) {
                    _isGradingAi.value = true
                    val essayTargets = exam.questions.mapIndexedNotNull { idx, q ->
                        if (!q.isEssay) return@mapIndexedNotNull null
                        val qId = q.id.ifBlank { "q_${idx + 1}" }
                        val ans = essayTexts[qId].orEmpty()
                        val img = essayImages[qId].orEmpty()
                        if (ans.isBlank() && img.isBlank()) null else arrayOf(qId, ans, img) to q
                    }
                    essayTargets.chunked(3).forEach { batch ->
                        val gradedBatch = coroutineScope {
                            batch.map { (arr, q) ->
                                async {
                                    arr[0] to aiRepository.gradeEssayAnswer(
                                        question = q.question,
                                        keyPoints = q.keyPoints,
                                        modelAnswer = q.modelAnswer,
                                        studentAnswer = arr[1],
                                        studentImageBase64 = arr[2],
                                    ).getOrNull()
                                }
                            }.awaitAll()
                        }
                        gradedBatch.forEach { (qId, grade) ->
                            if (grade != null) aiGrades[qId] = grade
                        }
                    }
                    _isGradingAi.value = false
                }
                examRepository.submitExam(
                    exam = exam,
                    userName = userName,
                    studentTrack = studentTrack,
                    selectedOptions = selectedOptions,
                    essayTexts = essayTexts,
                    elapsedSeconds = elapsedSeconds,
                    preGradedAiEssays = aiGrades,
                    essayImages = essayImages,
                    leaveCount = leaveCount,
                    isAdmin = isAdmin,
                ).onSuccess { result ->
                    val msg = when (result.statusEnum) {
                        ExamGradingStatus.PENDING_REVIEW -> "تم تسليم الامتحان! الاختياري اتصحّح والمقالي بانتظار المراجعة."
                        ExamGradingStatus.AI_GRADED -> "تم تسليم الامتحان وتصحيح المقالي بالذكاء الاصطناعي."
                        else -> "تم تسليم الامتحان وحساب درجتك: ${result.totalScore}/${result.maxScore}"
                    }
                    onNotify(msg)
                    onSubmitted(result)
                }.onFailure { err ->
                    onNotify(err.localizedMessage?.takeIf { it.isNotBlank() && !it.contains("PERMISSION") } ?: friendlyArabicFirestoreError(err))
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isGradingAi.value = false
                _isSaving.value = false
            }
        }
    }

    fun gradeSingleEssayWithAi(
        answer: ExamAnswer,
        onGraded: (Int, String) -> Unit,
    ) {
        viewModelScope.launch {
            _isGradingAi.value = true
            try {
                aiRepository.gradeEssayAnswer(
                    question = answer.questionText,
                    keyPoints = answer.keyPoints,
                    modelAnswer = answer.modelAnswer,
                    studentAnswer = answer.essayText,
                    studentImageBase64 = answer.essayImageBase64,
                ).onSuccess { grade ->
                    val scaled = ((grade.score / grade.maxScore.coerceAtLeast(1).toFloat()) * answer.maxPoints)
                        .roundToInt()
                        .coerceIn(0, answer.maxPoints)
                    val feedback = buildString {
                        if (grade.verdict.isNotBlank()) append(grade.verdict)
                        if (grade.missing.isNotEmpty()) {
                            if (isNotEmpty()) append(" • ")
                            append("ناقص: ${grade.missing.joinToString("، ")}")
                        }
                    }
                    onGraded(scaled, feedback)
                    onNotify("تم التصحيح بالذكاء الاصطناعي: $scaled/${answer.maxPoints}")
                }.onFailure { err ->
                    onNotify(friendlyAiError(err))
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isGradingAi.value = false
            }
        }
    }

    fun gradeAllEssaysWithAiAndSave(
        submission: ExamSubmission,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isGradingAi.value = true
            _isSaving.value = true
            try {
                val gradedMap = mutableMapOf<Int, ExamAnswer>()
                val essayIndexed = submission.answers.mapIndexedNotNull { idx, ans ->
                    if (ans.isEssay) idx to ans else null
                }
                essayIndexed.chunked(3).forEach { batch ->
                    val results = coroutineScope {
                        batch.map { (idx, ans) ->
                            async {
                                val grade = aiRepository.gradeEssayAnswer(
                                    question = ans.questionText,
                                    keyPoints = ans.keyPoints,
                                    modelAnswer = ans.modelAnswer,
                                    studentAnswer = ans.essayText,
                                    studentImageBase64 = ans.essayImageBase64,
                                ).getOrNull()
                                if (grade != null) {
                                    val scaled = ((grade.score / grade.maxScore.coerceAtLeast(1).toFloat()) * ans.maxPoints)
                                        .roundToInt()
                                        .coerceIn(0, ans.maxPoints)
                                    val fb = buildString {
                                        if (grade.verdict.isNotBlank()) append(grade.verdict)
                                        if (grade.missing.isNotEmpty()) {
                                            if (isNotEmpty()) append(" • ")
                                            append("ناقص: ${grade.missing.joinToString("، ")}")
                                        }
                                    }.take(800)
                                    idx to ans.copy(earnedPoints = scaled, feedback = fb, gradedBy = "AI")
                                } else {
                                    idx to ans
                                }
                            }
                        }.awaitAll()
                    }
                    results.forEach { (idx, updatedAns) -> gradedMap[idx] = updatedAns }
                }
                val updated = submission.answers.mapIndexed { idx, ans -> gradedMap[idx] ?: ans }
                val anyGraded = updated.any { it.isEssay && it.gradedBy == "AI" }
                if (!anyGraded && updated.any { it.isEssay }) {
                    onNotify("تعذر الاتصال بالذكاء الاصطناعي للتصحيح، جرّب التصحيح اليدوي أو أعد المحاولة.")
                    return@launch
                }
                examRepository.saveSubmissionGrades(
                    submission = submission,
                    updatedAnswers = updated,
                    overallFeedback = submission.overallFeedback.ifBlank { "تم تصحيح الأسئلة المقالية بالذكاء الاصطناعي." },
                    gradingStatus = ExamGradingStatus.AI_GRADED,
                ).onSuccess {
                    onNotify("تم تصحيح جميع الأسئلة المقالية بالذكاء الاصطناعي وحفظ النتيجة للطالب.")
                    autoSyncHonorRollIfEligible(submission.examId)
                    onDone()
                }.onFailure { err ->
                    onNotify(friendlyArabicFirestoreError(err))
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isGradingAi.value = false
                _isSaving.value = false
            }
        }
    }

    fun saveManualGrades(
        submission: ExamSubmission,
        updatedAnswers: List<ExamAnswer>,
        overallFeedback: String,
        status: ExamGradingStatus = ExamGradingStatus.MANUAL_GRADED,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            examRepository.saveSubmissionGrades(
                submission = submission,
                updatedAnswers = updatedAnswers,
                overallFeedback = overallFeedback,
                gradingStatus = status,
            ).onSuccess {
                onNotify("تم حفظ التصحيح وإرسال النتيجة إلى «نتائجي» للطالب.")
                autoSyncHonorRollIfEligible(submission.examId)
                onDone()
            }.onFailure { err ->
                onNotify(friendlyArabicFirestoreError(err))
            }
            _isSaving.value = false
        }
    }

    private fun autoSyncHonorRollIfEligible(examId: String) {
        if (!isAdmin) return
        val exam = (examsState.value as? UiState.Success)?.data?.firstOrNull { it.id == examId } ?: return
        if (exam.honorRollModeEnum == HonorRollMode.MANUAL) return
        viewModelScope.launch {
            examRepository.syncAutoHonorRollFromSubmissions(exam, preserveManual = true, maxCount = 10)
        }
    }

    fun saveHonorRoll(
        examId: String,
        enabled: Boolean,
        title: String,
        note: String,
        mode: HonorRollMode,
        entries: List<HonorRollEntry>,
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSavingHonorRoll.value = true
            examRepository.saveHonorRoll(
                examId = examId,
                enabled = enabled,
                title = title,
                note = note,
                mode = mode,
                entries = entries,
            ).onSuccess {
                onNotify("تم حفظ وتحديث لوحة الشرف ونشرها للطلاب 🏆")
                onSaved()
            }.onFailure { err ->
                onNotify(friendlyArabicFirestoreError(err))
            }
            _isSavingHonorRoll.value = false
        }
    }

    fun generateAndSaveAutoHonorRoll(
        exam: Exam,
        preserveManual: Boolean = true,
        silent: Boolean = false,
        onDone: (List<HonorRollEntry>) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSavingHonorRoll.value = true
            examRepository.syncAutoHonorRollFromSubmissions(
                exam = exam,
                preserveManual = preserveManual,
                maxCount = 10,
            ).onSuccess { list ->
                if (!silent) {
                    if (list.isEmpty()) {
                        onNotify("لا توجد تسليمات كافية حالياً لتوليد لوحة الشرف — يمكنك إضافة الأبطال يدوياً!")
                    } else {
                        onNotify("تم تحديث لوحة الشرف تلقائياً بـ ${list.size} طالب 🏆")
                    }
                }
                onDone(list)
            }.onFailure { err ->
                if (!silent) onNotify(friendlyArabicFirestoreError(err))
            }
            _isSavingHonorRoll.value = false
        }
    }
}
