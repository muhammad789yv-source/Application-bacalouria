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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * التحديات بين الطلبة: الذكاء الاصطناعي بيكتب الأسئلة، والطالب بيجاوب،
 * وبعدين بيبعت التحدي لباقي الطلبة والنقاط بتحدد الفائز.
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
                            onNotify("الذكاء الاصطناعي مرجّعش أسئلة، جرّب تاني.")
                        } else {
                            onReady(questions)
                        }
                    }
                    .onFailure { err ->
                        onNotify(err.localizedMessage ?: "تعذر توليد الأسئلة، جرّب تاني.")
                    }
            } finally {
                _isGenerating.value = false
            }
        }
    }

    fun publishChallenge(
        title: String,
        subject: String,
        topic: String,
        displayName: String,
        timeLimitMinutes: Long,
        pointsPerQuestion: Long,
        questions: List<ChallengeQuestion>,
        score: Long,
        points: Long,
        elapsedSeconds: Long,
        onPublished: (String) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                repository.createChallenge(
                    title = title,
                    subject = subject,
                    topic = topic,
                    timeLimitMinutes = timeLimitMinutes,
                    pointsPerQuestion = pointsPerQuestion,
                    displayName = displayName,
                    questions = questions,
                    score = score,
                    points = points,
                    elapsedSeconds = elapsedSeconds,
                ).onSuccess { challengeId ->
                    onNotify("تم نشر التحدي! ابعت اللينك لصحابك عشان يقبلوه.")
                    onPublished(challengeId)
                }.onFailure { err ->
                    onNotify(err.localizedMessage ?: friendlyArabicFirestoreError(err))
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
                    onNotify(err.localizedMessage ?: friendlyArabicFirestoreError(err))
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun deleteChallenge(challengeId: String) {
        viewModelScope.launch {
            repository.deleteChallenge(challengeId)
                .onSuccess { onNotify("تم حذف التحدي.") }
                .onFailure { err -> onNotify(err.localizedMessage ?: friendlyArabicFirestoreError(err)) }
        }
    }
}
