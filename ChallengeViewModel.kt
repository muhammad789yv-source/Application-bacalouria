package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiRepository
import com.example.data.Challenge
import com.example.data.ChallengeQuestion
import com.example.data.ChallengeRepository
import com.example.data.QuizDifficulty
import com.example.data.UiState
import com.example.data.aiDiagnostic
import com.example.data.friendlyAiError
import com.example.data.friendlyArabicFirestoreError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * التحديات بين الطلبة: الذكاء الاصطناعي بيكتب الأسئلة، صاحب التحدي بيلعب الأول،
 * وبعدين صاحبه بيدخل بكود الدعوة ويلعب نفس الأسئلة والنقاط تحدد الفائز.
 */
class ChallengeViewModel(
    private val repository: ChallengeRepository,
    private val aiRepository: AiRepository,
    val currentUserId: String,
    private val onNotify: (String) -> Unit,
) : ViewModel() {

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun clearError() {
        _lastError.value = null
    }

    val challengesState: StateFlow<UiState<List<Challenge>>> =
        repository.observeChallenges()
            .map<List<Challenge>, UiState<List<Challenge>>> { UiState.Success(it) }
            .catch { error ->
                val cause = generateSequence(error as Throwable) { it.cause }
                    .filterIsInstance<Exception>()
                    .lastOrNull() ?: error
                if (cause is CancellationException) throw cause
                emit(UiState.Error(friendlyArabicFirestoreError(cause)))
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000L),
                UiState.Loading,
            )

    /** بيولّد أسئلة التحدي بالذكاء الاصطناعي. */
    fun generateQuestions(
        subject: String,
        topic: String,
        count: Int,
        difficulty: QuizDifficulty,
        onReady: (List<ChallengeQuestion>) -> Unit,
    ) {
        if (_isGenerating.value) return
        if (topic.trim().isEmpty()) {
            _lastError.value = "اكتب موضوع التحدي الأول عشان الذكاء الاصطناعي يكتب الأسئلة."
            onNotify("اكتب موضوع التحدي الأول عشان الذكاء الاصطناعي يكتب الأسئلة.")
            return
        }
        _lastError.value = null
        viewModelScope.launch {
            _isGenerating.value = true
            try {
                aiRepository.generateQuickQuiz(subject, topic, count, difficulty)
                    .onSuccess { generated ->
                        val questions = generated.map { q ->
                            ChallengeQuestion(
                                question = q.question,
                                options = q.options,
                                correctIndex = q.correctIndex.toLong(),
                                explanation = q.explanation,
                                points = 10L,
                            )
                        }
                        if (questions.isEmpty()) {
                            _lastError.value = "الذكاء الاصطناعي مرجّعش أسئلة. جرّب تاني أو اكتب الأسئلة بنفسك."
                            onNotify("الذكاء الاصطناعي مرجّعش أسئلة.")
                        } else {
                            onReady(questions)
                        }
                    }
                    .onFailure { err ->
                        val friendly = friendlyAiError(err)
                        val diagnostic = aiDiagnostic(err)
                        _lastError.value = "تعذر توليد الأسئلة: $friendly (تشخيص: $diagnostic)"
                        onNotify("تعذر توليد الأسئلة.")
                    }
            } finally {
                _isGenerating.value = false
            }
        }
    }

    fun publishChallenge(
        subject: String,
        topic: String,
        challengerName: String,
        opponentName: String,
        visibility: String,
        timeLimitMinutes: Long,
        pointsPerQuestion: Long,
        questions: List<ChallengeQuestion>,
        score: Long,
        points: Long,
        elapsedSeconds: Long,
        onPublished: (String) -> Unit,
    ) {
        if (_isSubmitting.value) return
        _lastError.value = null
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                repository.createChallenge(
                    title = "",
                    subject = subject,
                    topic = topic,
                    challengerName = challengerName,
                    opponentName = opponentName,
                    visibility = visibility,
                    timeLimitMinutes = timeLimitMinutes,
                    pointsPerQuestion = pointsPerQuestion,
                    questions = questions,
                    score = score,
                    points = points,
                    elapsedSeconds = elapsedSeconds,
                ).onSuccess { challengeId ->
                    onNotify("تم نشر التحدي! ابعت الكود لصاحبك.")
                    onPublished(challengeId)
                }.onFailure { err ->
                    val message = err.localizedMessage ?: friendlyArabicFirestoreError(err)
                    _lastError.value = message
                    onNotify(message)
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    /**
     * بتحفظ المسودة أول ما الأسئلة تتولد، عشان لو التطبيق قفل في نص التحدي
     * الأسئلة تفضل موجودة ويقدر يكمّل من القايمة.
     */
    fun saveDraft(
        subject: String,
        topic: String,
        challengerName: String,
        opponentName: String,
        visibility: String,
        timeLimitMinutes: Long,
        pointsPerQuestion: Long,
        questions: List<ChallengeQuestion>,
        onSaved: (String) -> Unit,
    ) {
        viewModelScope.launch {
            repository.createChallenge(
                title = "",
                subject = subject,
                topic = topic,
                challengerName = challengerName,
                opponentName = opponentName,
                visibility = visibility,
                timeLimitMinutes = timeLimitMinutes,
                pointsPerQuestion = pointsPerQuestion,
                questions = questions,
                score = 0L,
                points = 0L,
                elapsedSeconds = 0L,
                status = "DRAFT",
            ).onSuccess { draftId ->
                onSaved(draftId)
            }.onFailure { err ->
                // مش مشكلة كبيرة: لو المسودة اتحفظتش، النتيجة بتتحفظ في الآخر زي الأول.
                _lastError.value = null
            }
        }
    }

    /** بيكمّل المسودة بعد اللعب ويحوّلها لتحدي مفتوح بكود الدعوة. */
    fun finishDraft(
        challengeId: String,
        score: Long,
        points: Long,
        elapsedSeconds: Long,
        visibility: String,
        onFinished: (String) -> Unit,
    ) {
        if (_isSubmitting.value) return
        _lastError.value = null
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                repository.finishDraft(challengeId, score, points, elapsedSeconds, visibility)
                    .onSuccess {
                        onNotify("تم نشر التحدي! ابعت الكود لصاحبك.")
                        onFinished(challengeId)
                    }
                    .onFailure { err ->
                        val message = err.localizedMessage ?: friendlyArabicFirestoreError(err)
                        _lastError.value = message
                        onNotify(message)
                    }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun acceptChallenge(
        challenge: Challenge,
        displayName: String,
        score: Long,
        points: Long,
        elapsedSeconds: Long,
        onFinished: (Boolean) -> Unit,
    ) {
        if (_isSubmitting.value) return
        _lastError.value = null
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                repository.acceptChallenge(
                    challenge = challenge,
                    displayName = displayName,
                    score = score,
                    points = points,
                    elapsedSeconds = elapsedSeconds,
                ).onSuccess { won ->
                    onNotify(if (won) "مبروك! كسبت التحدي 🎉" else "خلصت التحدي، شوف النتيجة.")
                    onFinished(won)
                }.onFailure { err ->
                    val message = err.localizedMessage ?: friendlyArabicFirestoreError(err)
                    _lastError.value = message
                    onNotify(message)
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    /** بيفتح التحدي بكود الدعوة اللي صاحبه بعتهوله. */
    fun joinByCode(code: String, onFound: (Challenge) -> Unit) {
        val clean = code.trim()
            .substringAfterLast('/')
            .substringAfterLast('=')
            .substringAfterLast(':')
            .trim()
        if (clean.isEmpty()) {
            _lastError.value = "الصق كود الدعوة الأول."
            onNotify("الصق كود الدعوة الأول.")
            return
        }
        _lastError.value = null
        viewModelScope.launch {
            repository.findChallenge(clean)
                .onSuccess { challenge ->
                    when {
                        challenge == null -> {
                            _lastError.value = "مفيش تحدّي بالكود ده. اتأكد إن الكود كامل."
                            onNotify("مفيش تحدّي بالكود ده.")
                        }

                        challenge.createdBy == currentUserId -> {
                            _lastError.value = "ده تحديك انت، ابعت الكود لصاحبك."
                            onNotify("ده تحديك انت، ابعت الكود لصاحبك.")
                        }

                        challenge.opponentId.isNotBlank() -> {
                            _lastError.value = "التحدي ده اتقبل خلاص من طالب تاني."
                            onNotify("التحدي ده اتقبل خلاص.")
                        }

                        else -> onFound(challenge)
                    }
                }
                .onFailure { err ->
                    val message = err.localizedMessage ?: friendlyArabicFirestoreError(err)
                    _lastError.value = message
                    onNotify(message)
                }
        }
    }

    fun deleteChallenge(challengeId: String) {
        viewModelScope.launch {
            repository.deleteChallenge(challengeId)
                .onSuccess { onNotify("تم حذف التحدي.") }
                .onFailure { err ->
                    val message = err.localizedMessage ?: friendlyArabicFirestoreError(err)
                    _lastError.value = message
                    onNotify(message)
                }
        }
    }
}
