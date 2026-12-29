package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiRepository
import com.example.data.Competition
import com.example.data.CompetitionEntry
import com.example.data.CompetitionQuestion
import com.example.data.CompetitionRepository
import com.example.data.QuizDifficulty
import com.example.data.QuizQuestion
import com.example.data.UiState
import com.example.data.friendlyArabicFirestoreError
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class CompetitionViewModel(
    private val repository: CompetitionRepository,
    private val aiRepository: AiRepository,
    val currentUserId: String,
    private val onNotify: (String) -> Unit,
) : ViewModel() {

    private val _isAdminAccess = MutableStateFlow(false)
    private val _retryTrigger = MutableStateFlow(0)
    private val _selectedCompetitionId = MutableStateFlow<String?>(null)
    val selectedCompetitionId: StateFlow<String?> = _selectedCompetitionId.asStateFlow()

    private val _isGeneratingAiQuestions = MutableStateFlow(false)
    val isGeneratingAiQuestions: StateFlow<Boolean> = _isGeneratingAiQuestions.asStateFlow()

    fun setAdminAccess(isAdmin: Boolean) {
        _isAdminAccess.value = isAdmin
    }

    fun retryCompetitions() {
        _retryTrigger.value += 1
    }

    suspend fun loadCompetitionQuestionsOnce(competitionId: String): List<CompetitionQuestion> {
        return repository.getQuestionsOnce(competitionId).getOrDefault(emptyList())
    }

    fun selectCompetition(competitionId: String?) {
        _selectedCompetitionId.value = competitionId
    }

    private fun Throwable.unwrapFirestoreOrRethrow(): Throwable {
        val firestoreError = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && this is CancellationException) throw this
        return firestoreError ?: this
    }

    val competitionsState: StateFlow<UiState<List<Competition>>> =
        combine(_isAdminAccess, _retryTrigger) { isAdmin, _ -> isAdmin }
            .flatMapLatest { isAdmin ->
                repository.observeCompetitions(currentUserId, includeInactive = isAdmin)
                    .map<List<Competition>, UiState<List<Competition>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = error.unwrapFirestoreOrRethrow()
                        Log.w(TAG, "Error observing competitions", root)
                        emit(UiState.Error(friendlyArabicFirestoreError(root)))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val selectedQuestionsState: StateFlow<UiState<List<CompetitionQuestion>>> =
        _selectedCompetitionId
            .flatMapLatest { compId ->
                if (compId.isNullOrBlank()) {
                    flowOf<UiState<List<CompetitionQuestion>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeQuestions(currentUserId, compId)
                        .map<List<CompetitionQuestion>, UiState<List<CompetitionQuestion>>> { UiState.Success(it) }
                        .catch { error ->
                            val root = error.unwrapFirestoreOrRethrow()
                            Log.w(TAG, "Error observing competition questions", root)
                            emit(UiState.Error(friendlyArabicFirestoreError(root)))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val selectedLeaderboardState: StateFlow<UiState<List<CompetitionEntry>>> =
        _selectedCompetitionId
            .flatMapLatest { compId ->
                if (compId.isNullOrBlank()) {
                    flowOf<UiState<List<CompetitionEntry>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeLeaderboard(currentUserId, compId)
                        .map<List<CompetitionEntry>, UiState<List<CompetitionEntry>>> { UiState.Success(it) }
                        .catch { error ->
                            val root = error.unwrapFirestoreOrRethrow()
                            Log.w(TAG, "Error observing leaderboard", root)
                            emit(UiState.Error(friendlyArabicFirestoreError(root)))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private fun runMutation(successMessage: String? = null, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            block()
                .onSuccess { if (successMessage != null) onNotify(successMessage) }
                .onFailure { err ->
                    onNotify(
                        err.localizedMessage?.takeIf { it.isNotBlank() && !it.contains("PERMISSION") }
                            ?: friendlyArabicFirestoreError(err),
                    )
                }
        }
    }

    fun createCompetition(
        title: String,
        subject: String,
        description: String,
        track: String,
        timeLimitMinutes: Long,
        active: Boolean = true,
    ) {
        viewModelScope.launch {
            repository.createCompetition(title, subject, description, track, timeLimitMinutes, active)
                .onSuccess { newId ->
                    _selectedCompetitionId.value = newId
                    onNotify("تم إنشاء المسابقة بنجاح! يمكنك الآن رفع الأسئلة إليها.")
                }
                .onFailure { err ->
                    onNotify(err.localizedMessage ?: friendlyArabicFirestoreError(err))
                }
        }
    }

    fun toggleCompetitionActive(competitionId: String, active: Boolean) {
        runMutation(if (active) "تم تفعيل المسابقة للطلاب" else "تم إخفاء المسابقة مؤقتاً") {
            repository.toggleCompetitionActive(competitionId, active)
        }
    }

    fun deleteCompetition(competitionId: String) {
        if (_selectedCompetitionId.value == competitionId) {
            _selectedCompetitionId.value = null
        }
        runMutation("تم حذف المسابقة وأسئلتها") {
            repository.deleteCompetition(competitionId)
        }
    }

    fun addQuestion(
        competitionId: String,
        question: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String,
        points: Long,
        orderIndex: Long,
        imageBase64: String = "",
        imageUrl: String = "",
    ) {
        runMutation("تم رفع السؤال إلى المسابقة بنجاح!") {
            repository.addQuestion(
                competitionId = competitionId,
                question = question,
                options = options,
                correctIndex = correctIndex,
                explanation = explanation,
                points = points,
                orderIndex = orderIndex,
                imageBase64 = imageBase64,
                imageUrl = imageUrl,
            )
        }
    }

    fun uploadQuestionsBatch(
        competitionId: String,
        questions: List<QuizQuestion>,
        pointsPerQuestion: Long,
        startOrderIndex: Long,
    ) {
        viewModelScope.launch {
            repository.addQuestionsBatch(competitionId, questions, pointsPerQuestion, startOrderIndex)
                .onSuccess { count -> onNotify("تم رفع $count سؤال دفعة واحدة بنجاح!") }
                .onFailure { err -> onNotify(err.localizedMessage ?: friendlyArabicFirestoreError(err)) }
        }
    }

    fun generateAndUploadAiQuestions(
        competitionId: String,
        subject: String,
        topic: String,
        count: Int,
        difficulty: QuizDifficulty,
        pointsPerQuestion: Long,
        startOrderIndex: Long,
    ) {
        if (_isGeneratingAiQuestions.value) return
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) {
            onNotify("يرجى كتابة موضوع الدرس لتوليد الأسئلة")
            return
        }
        viewModelScope.launch {
            _isGeneratingAiQuestions.value = true
            try {
                aiRepository.generateQuickQuiz(subject, cleanTopic, count, difficulty)
                    .onSuccess { generated ->
                        repository.addQuestionsBatch(competitionId, generated, pointsPerQuestion, startOrderIndex)
                            .onSuccess { uploaded ->
                                onNotify("تم توليد ورفع $uploaded أسئلة ذكية إلى المسابقة!")
                            }
                            .onFailure { err ->
                                onNotify(err.localizedMessage ?: friendlyArabicFirestoreError(err))
                            }
                    }
                    .onFailure { err ->
                        onNotify(err.localizedMessage ?: "تعذر توليد الأسئلة بالذكاء الاصطناعي")
                    }
            } finally {
                _isGeneratingAiQuestions.value = false
            }
        }
    }

    fun deleteQuestion(competitionId: String, questionId: String) {
        runMutation("تم حذف السؤال") {
            repository.deleteQuestion(competitionId, questionId)
        }
    }

    fun submitEntry(
        competitionId: String,
        displayName: String,
        studentTrack: String,
        score: Long,
        totalQuestions: Long,
        pointsEarned: Long,
        elapsedSeconds: Long,
    ) {
        runMutation("تم تسجيل نتيجتك في لوحة المتصدرين!") {
            repository.submitEntry(
                competitionId = competitionId,
                displayName = displayName,
                studentTrack = studentTrack,
                score = score,
                totalQuestions = totalQuestions,
                pointsEarned = pointsEarned,
                elapsedSeconds = elapsedSeconds,
            )
        }
    }

    fun resetStudentEntry(competitionId: String, entryUserId: String) {
        runMutation("تم حذف محاولة الطالب للسماح بإعادة المحاولة") {
            repository.deleteEntry(competitionId, entryUserId)
        }
    }

    private companion object {
        const val TAG = "CompetitionViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
