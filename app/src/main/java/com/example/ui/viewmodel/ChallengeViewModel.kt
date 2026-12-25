package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiRepository
import com.example.data.Challenge
import com.example.data.ChallengeQuestion
import com.example.data.ChallengeRepository
import com.example.data.QuizDifficulty
import com.example.data.UiState
import com.example.data.friendlyArabicFirestoreError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** ثواني كل سؤال. */
const val SECONDS_PER_QUESTION = 30

/** لما الوقت يخلص، بنسيب الطالب يشوف الإجابة الصح قبل ما ننقله لوحده. */
private const val TIMEOUT_PAUSE_MS = 1_600L

/** شاشات تحديات الطلبة. */
enum class ChallengeStage { LIST, CREATE, MANUAL, PLAY, DONE }

/**
 * محاولة لعب شغالة. عايشة في الـ ViewModel مش جوه الـ composable،
 * عشان أي recomposition أو رجوع للشاشة مبيضيّعش المحاولة.
 */
data class ChallengeQuizState(
    val challengeId: String,
    val questions: List<ChallengeQuestion>,
    val accepting: Challenge? = null,
    val playerName: String = "",
    val isCreator: Boolean = true,
    val index: Int = 0,
    val selected: Int? = null,
    val answered: Boolean = false,
    val timedOut: Boolean = false,
    val secondsLeft: Int = SECONDS_PER_QUESTION,
    val score: Long = 0L,
    val points: Long = 0L,
    val startedAt: Long = System.currentTimeMillis(),
) {
    val question: ChallengeQuestion? get() = questions.getOrNull(index)
    val total: Long get() = questions.size.toLong()
    val isLastQuestion: Boolean get() = index >= questions.lastIndex
}

/** نتيجة المحاولة اللي بتتعرض في شاشة النهاية. */
data class ChallengeOutcome(
    val score: Long,
    val points: Long,
    val total: Long,
    val seconds: Long,
    val won: Boolean?,
    val code: String?,
    val saved: Boolean,
)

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

    private val _stage = MutableStateFlow(ChallengeStage.LIST)
    val stage: StateFlow<ChallengeStage> = _stage.asStateFlow()

    private val _quiz = MutableStateFlow<ChallengeQuizState?>(null)
    val quiz: StateFlow<ChallengeQuizState?> = _quiz.asStateFlow()

    private val _outcome = MutableStateFlow<ChallengeOutcome?>(null)
    val outcome: StateFlow<ChallengeOutcome?> = _outcome.asStateFlow()

    private var tickerJob: Job? = null

    private data class PendingSave(
        val challengeId: String,
        val accepting: Challenge?,
        val playerName: String,
        val score: Long,
        val points: Long,
        val seconds: Long,
    )

    private var pendingSave: PendingSave? = null

    fun clearError() {
        _lastError.value = null
    }

    fun setStage(stage: ChallengeStage) {
        _stage.value = stage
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
                        val reason = err.localizedMessage ?: err.javaClass.simpleName
                        _lastError.value = "تعذر توليد الأسئلة: $reason"
                        onNotify("تعذر توليد الأسئلة.")
                    }
            } finally {
                _isGenerating.value = false
            }
        }
    }

    /**
     * بيكتب مستند التحدي الأول (بنتيجة صفر) وبعدين يبدأ اللعب.
     * لو المستند اتكتب واللعب اتقطع، الأسئلة بتفضل محفوظة والطالب يقدر يكمّل.
     */
    fun beginCreatorQuiz(
        subject: String,
        topic: String,
        challengerName: String,
        opponentName: String,
        visibility: String,
        timeLimitMinutes: Long,
        pointsPerQuestion: Long,
        questions: List<ChallengeQuestion>,
    ) {
        if (_isSubmitting.value) return
        if (questions.isEmpty()) {
            onNotify("مفيش أسئلة في التحدي ده.")
            return
        }
        _lastError.value = null
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                repository.startChallenge(
                    title = "",
                    subject = subject,
                    topic = topic,
                    challengerName = challengerName,
                    opponentName = opponentName,
                    visibility = visibility,
                    timeLimitMinutes = timeLimitMinutes,
                    pointsPerQuestion = pointsPerQuestion,
                    questions = questions,
                ).onSuccess { challengeId ->
                    _outcome.value = null
                    pendingSave = null
                    _quiz.value = ChallengeQuizState(
                        challengeId = challengeId,
                        questions = questions,
                        playerName = challengerName,
                        isCreator = true,
                    )
                    _stage.value = ChallengeStage.PLAY
                    startTicker()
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

    /** بيكمّل تحدّي صاحبه اللي بدأه واتقطع (المستند موجود والأسئلة متخزنة). */
    fun resumeCreatorQuiz(challenge: Challenge) {
        if (challenge.questions.isEmpty()) {
            onNotify("التحدي ده مافيهوش أسئلة، جرّب تحدّي تاني.")
            return
        }
        _lastError.value = null
        _outcome.value = null
        pendingSave = null
        _quiz.value = ChallengeQuizState(
            challengeId = challenge.id,
            questions = challenge.questions,
            playerName = challenge.createdByName,
            isCreator = true,
        )
        _stage.value = ChallengeStage.PLAY
        startTicker()
    }

    /** الطالب التاني بيبدأ يلعب تحدي صاحبه بالكود. */
    fun beginOpponentQuiz(challenge: Challenge, displayName: String) {
        if (challenge.questions.isEmpty()) {
            onNotify("التحدي ده مافيهوش أسئلة، جرّب تحدّي تاني.")
            return
        }
        if (challenge.createdBy == currentUserId) {
            onNotify("ده تحديك انت، ابعت الكود لصاحبك.")
            return
        }
        if (challenge.opponentId.isNotBlank()) {
            onNotify("التحدي ده اتقبل خلاص.")
            return
        }
        _lastError.value = null
        _outcome.value = null
        pendingSave = null
        _quiz.value = ChallengeQuizState(
            challengeId = challenge.id,
            questions = challenge.questions,
            accepting = challenge,
            playerName = displayName,
            isCreator = false,
        )
        _stage.value = ChallengeStage.PLAY
        startTicker()
    }

    fun selectAnswer(optionIndex: Int) {
        val quiz = _quiz.value ?: return
        if (quiz.answered) return
        _quiz.value = quiz.copy(selected = optionIndex)
    }

    /** تأكيد الإجابة، وبعدها الزرار بيبقى «السؤال اللي بعده» أو «خلّص التحدي». */
    fun confirmAnswer() {
        val quiz = _quiz.value ?: return
        if (quiz.answered) {
            advance(quiz)
            return
        }
        val chosen = quiz.selected
        if (chosen == null) {
            onNotify("اختار إجابة الأول.")
            return
        }
        val question = quiz.question ?: return
        val correct = chosen.toLong() == question.correctIndex
        _quiz.value = quiz.copy(
            answered = true,
            timedOut = false,
            score = quiz.score + if (correct) 1L else 0L,
            points = quiz.points + if (correct) question.points else 0L,
        )
    }

    /** إلغاء المحاولة الحالية. مستند صاحب التحدي بيفضل موجود فيقدر يكمّل بعدين. */
    fun cancelQuiz() {
        tickerJob?.cancel()
        tickerJob = null
        _quiz.value = null
        _stage.value = ChallengeStage.LIST
    }

    /** بيعيد محاولة حفظ النتيجة لو الحفظ فشل. */
    fun retrySave() {
        val pending = pendingSave ?: return
        if (_isSubmitting.value) return
        _lastError.value = null
        val target = pending.accepting
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                if (target == null) {
                    repository.finishChallengerRun(
                        challengeId = pending.challengeId,
                        score = pending.score,
                        points = pending.points,
                        elapsedSeconds = pending.seconds,
                    ).onSuccess {
                        pendingSave = null
                        _outcome.value = _outcome.value?.copy(saved = true)
                        onNotify("تم حفظ نتيجتك. ابعت الكود لصاحبك.")
                    }.onFailure { err ->
                        _lastError.value = err.localizedMessage ?: friendlyArabicFirestoreError(err)
                    }
                } else {
                    repository.acceptChallenge(
                        challenge = target,
                        displayName = pending.playerName,
                        score = pending.score,
                        points = pending.points,
                        elapsedSeconds = pending.seconds,
                    ).onSuccess { won ->
                        pendingSave = null
                        _outcome.value = _outcome.value?.copy(won = won, saved = true)
                        onNotify(if (won) "مبروك! كسبت التحدي 🎉" else "خلصت التحدي، شوف النتيجة.")
                    }.onFailure { err ->
                        _lastError.value = err.localizedMessage ?: friendlyArabicFirestoreError(err)
                    }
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

                        challenge.createdBy == currentUserId ->
                            onNotify("ده تحديك انت، ابعت الكود لصاحبك.")

                        challenge.opponentId.isNotBlank() ->
                            onNotify("التحدي ده اتقبل خلاص.")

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
                    // الشاشة دي بتغطي التطبيق كله، فالـ snackbar مش ظاهر فيها؛
                    // بنعرض السبب في البانر اللي فوق بدل ما الفشل يعدي من غير ما يبان.
                    val message = err.localizedMessage ?: friendlyArabicFirestoreError(err)
                    _lastError.value = message
                    onNotify(message)
                }
        }
    }

    // --- المحاولة والعداد ---

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val quiz = _quiz.value ?: return@launch
                if (quiz.answered) continue
                val left = quiz.secondsLeft - 1
                if (left > 0) {
                    _quiz.value = quiz.copy(secondsLeft = left)
                } else {
                    // الوقت خلص: السؤال بيتقفل، وبننقل لوحده للي بعده.
                    _quiz.value = quiz.copy(secondsLeft = 0, answered = true, timedOut = true)
                    launch { autoAdvanceAfterTimeout() }
                }
            }
        }
    }

    private suspend fun autoAdvanceAfterTimeout() {
        delay(TIMEOUT_PAUSE_MS)
        val quiz = _quiz.value ?: return
        if (!quiz.timedOut) return
        advance(quiz)
    }

    private fun advance(quiz: ChallengeQuizState) {
        if (quiz.isLastQuestion) {
            finishQuiz(quiz)
        } else {
            _quiz.value = quiz.copy(
                index = quiz.index + 1,
                selected = null,
                answered = false,
                timedOut = false,
                secondsLeft = SECONDS_PER_QUESTION,
            )
        }
    }

    private fun finishQuiz(quiz: ChallengeQuizState) {
        if (_isSubmitting.value) return
        tickerJob?.cancel()
        tickerJob = null
        val seconds = ((System.currentTimeMillis() - quiz.startedAt) / 1000L).coerceAtLeast(0L)
        val accepting = quiz.accepting
        pendingSave = PendingSave(
            challengeId = quiz.challengeId,
            accepting = accepting,
            playerName = quiz.playerName,
            score = quiz.score,
            points = quiz.points,
            seconds = seconds,
        )
        _isSubmitting.value = true
        viewModelScope.launch {
            try {
                if (accepting == null) {
                    repository.finishChallengerRun(
                        challengeId = quiz.challengeId,
                        score = quiz.score,
                        points = quiz.points,
                        elapsedSeconds = seconds,
                    ).onSuccess {
                        pendingSave = null
                        _outcome.value = ChallengeOutcome(
                            score = quiz.score,
                            points = quiz.points,
                            total = quiz.total,
                            seconds = seconds,
                            won = null,
                            code = quiz.challengeId,
                            saved = true,
                        )
                        onNotify("تم حفظ نتيجتك. ابعت الكود لصاحبك.")
                    }.onFailure { err ->
                        _lastError.value = err.localizedMessage ?: friendlyArabicFirestoreError(err)
                        _outcome.value = ChallengeOutcome(
                            score = quiz.score,
                            points = quiz.points,
                            total = quiz.total,
                            seconds = seconds,
                            won = null,
                            code = quiz.challengeId,
                            saved = false,
                        )
                    }
                } else {
                    repository.acceptChallenge(
                        challenge = accepting,
                        displayName = quiz.playerName,
                        score = quiz.score,
                        points = quiz.points,
                        elapsedSeconds = seconds,
                    ).onSuccess { won ->
                        pendingSave = null
                        _outcome.value = ChallengeOutcome(
                            score = quiz.score,
                            points = quiz.points,
                            total = quiz.total,
                            seconds = seconds,
                            won = won,
                            code = null,
                            saved = true,
                        )
                        onNotify(if (won) "مبروك! كسبت التحدي 🎉" else "خلصت التحدي، شوف النتيجة.")
                    }.onFailure { err ->
                        _lastError.value = err.localizedMessage ?: friendlyArabicFirestoreError(err)
                        _outcome.value = ChallengeOutcome(
                            score = quiz.score,
                            points = quiz.points,
                            total = quiz.total,
                            seconds = seconds,
                            won = null,
                            code = null,
                            saved = false,
                        )
                    }
                }
            } finally {
                _quiz.value = null
                _stage.value = ChallengeStage.DONE
                _isSubmitting.value = false
            }
        }
    }

    override fun onCleared() {
        tickerJob?.cancel()
        super.onCleared()
    }
}
