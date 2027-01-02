package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiConversation
import com.example.data.AiHistoryRepository
import com.example.data.AiRepository
import com.example.data.AiScheduleSuggestion
import com.example.data.AiStudyMode
import com.example.data.AiWebsiteTaskMode
import com.example.data.BacklogLesson
import com.example.data.ChatMessage
import com.example.data.EssayGrade
import com.example.data.Flashcard
import com.example.data.QuizDifficulty
import com.example.data.QuizQuestion
import com.example.data.UiState
import com.example.data.friendlyAiError
import com.example.data.friendlyArabicFirestoreError
import com.example.data.normalizeChatHistory
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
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
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class AiViewModel(
    private val aiRepository: AiRepository = AiRepository(),
) : ViewModel() {

    private var historyRepository: AiHistoryRepository? = null
    private val _historyUserId = MutableStateFlow<String?>(null)
    private val _historyRetryNonce = MutableStateFlow(0)

    private val chatHistory = mutableListOf<Content>()
    private var activeStreamJob: Job? = null
    private var flashcardsJob: Job? = null
    private var quizJob: Job? = null
    private var summaryJob: Job? = null
    private var lastPromptText: String = ""
    private var lastPromptBitmap: Bitmap? = null
    private var hasAutoRestoredLatest: Boolean = false

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _fastMode = MutableStateFlow(true)
    val fastMode: StateFlow<Boolean> = _fastMode.asStateFlow()

    private val _isHistoryLoading = MutableStateFlow(false)
    val isHistoryLoading: StateFlow<Boolean> = _isHistoryLoading.asStateFlow()

    private val _messages = MutableStateFlow(listOf(welcomeMessage()))
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _hasUsedAi = MutableStateFlow(false)
    val hasUsedAi: StateFlow<Boolean> = _hasUsedAi.asStateFlow()

    private val _studyMode = MutableStateFlow(AiStudyMode.EXPLAIN)
    val studyMode: StateFlow<AiStudyMode> = _studyMode.asStateFlow()

    private val _quizState = MutableStateFlow<UiState<List<QuizQuestion>>?>(null)
    val quizState: StateFlow<UiState<List<QuizQuestion>>?> = _quizState.asStateFlow()

    private val _flashcardsState = MutableStateFlow<UiState<List<Flashcard>>?>(null)
    val flashcardsState: StateFlow<UiState<List<Flashcard>>?> = _flashcardsState.asStateFlow()

    private val _summaryState = MutableStateFlow<UiState<String>?>(null)
    val summaryState: StateFlow<UiState<String>?> = _summaryState.asStateFlow()

    private val _schedulePlanState = MutableStateFlow<UiState<List<AiScheduleSuggestion>>?>(null)
    val schedulePlanState: StateFlow<UiState<List<AiScheduleSuggestion>>?> = _schedulePlanState.asStateFlow()

    private val _dailyAdviceState = MutableStateFlow<UiState<String>?>(null)
    val dailyAdviceState: StateFlow<UiState<String>?> = _dailyAdviceState.asStateFlow()

    // Ephemeral in-memory AI solver for the "موقعي" preview (never stored in Firestore)
    private val websiteAiHistory = mutableListOf<Content>()
    private var websiteAiJob: Job? = null
    private var lastWebsitePrompt: String = ""
    private var lastWebsitePageText: String? = null
    private var lastWebsiteQuestions: List<String> = emptyList()
    private var lastWebsiteScreenshots: List<Bitmap> = emptyList()
    private var lastWebsiteHost: String = ""
    private var lastWebsiteLang: String? = null
    private var lastWebsiteFormMap: String? = null
    private val _websiteAiTaskMode = MutableStateFlow(AiWebsiteTaskMode.SOLVE_PROBLEM)
    val websiteAiTaskMode: StateFlow<AiWebsiteTaskMode> = _websiteAiTaskMode.asStateFlow()
    private val _websiteAiMessages = MutableStateFlow(listOf(websiteWelcomeMessage()))
    val websiteAiMessages: StateFlow<List<ChatMessage>> = _websiteAiMessages.asStateFlow()
    private val _isWebsiteAiLoading = MutableStateFlow(false)
    val isWebsiteAiLoading: StateFlow<Boolean> = _isWebsiteAiLoading.asStateFlow()
    private val _websiteAiError = MutableStateFlow<String?>(null)
    val websiteAiError: StateFlow<String?> = _websiteAiError.asStateFlow()

    val conversationsState: StateFlow<UiState<List<AiConversation>>> =
        combine(_historyUserId, _historyRetryNonce) { uid, _ -> uid }
            .flatMapLatest { uid ->
                val repo = historyRepository
                if (uid.isNullOrBlank() || repo == null) {
                    flowOf<UiState<List<AiConversation>>>(UiState.Success(emptyList()))
                } else {
                    repo.observeConversations(uid)
                        .map<List<AiConversation>, UiState<List<AiConversation>>> { UiState.Success(it) }
                        .catch { err ->
                            if (err is CancellationException) throw err
                            Log.w(TAG, "Error observing AI conversation history", err)
                            emit(UiState.Error(friendlyArabicFirestoreError(err)))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    fun retryHistory() {
        _historyRetryNonce.value += 1
    }

    fun attachHistory(repository: AiHistoryRepository, userId: String?) {
        historyRepository = repository
        if (_historyUserId.value != userId) {
            _historyUserId.value = userId
            hasAutoRestoredLatest = false
            if (userId == null) {
                _activeConversationId.value = null
            } else {
                // Auto-restore the most recent saved conversation once on open
                viewModelScope.launch {
                    try {
                        repository.observeConversations(userId).collect { list ->
                            if (!hasAutoRestoredLatest &&
                                _activeConversationId.value == null &&
                                !_hasUsedAi.value &&
                                !_isChatLoading.value &&
                                list.isNotEmpty()
                            ) {
                                hasAutoRestoredLatest = true
                                loadConversation(list.first())
                            } else if (list.isEmpty()) {
                                hasAutoRestoredLatest = true
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Auto-restore history check failed", e)
                    }
                }
            }
        }
    }

    fun selectStudyMode(mode: AiStudyMode) {
        _studyMode.value = mode
    }

    fun toggleFastMode(enabled: Boolean) {
        _fastMode.value = enabled
    }

    fun cancelStreaming() {
        activeStreamJob?.cancel()
        activeStreamJob = null
        _isChatLoading.value = false
        _messages.value = _messages.value.mapNotNull { msg ->
            if (msg.isStreaming) {
                if (msg.text.isBlank()) null else msg.copy(isStreaming = false)
            } else {
                msg
            }
        }
    }

    fun retryLastMessage() {
        val safeBitmap = lastPromptBitmap?.takeIf { !it.isRecycled }
        if (lastPromptText.isBlank() && safeBitmap == null) return
        // Avoid duplicating the failed user message bubble on retry
        val current = _messages.value
        val lastUserIdx = current.indexOfLast { it.isUser }
        if (lastUserIdx >= 0) {
            _messages.value = current.subList(0, lastUserIdx)
        }
        sendMessage(lastPromptText, safeBitmap)
    }

    fun sendMessage(userText: String, imageBitmap: Bitmap? = null) {
        val cleanText = userText.trim()
        if ((cleanText.isEmpty() && imageBitmap == null) || _isChatLoading.value) return

        val displayUserText = if (cleanText.isNotEmpty()) cleanText else "اشرح وحل السؤال في الصورة المرفقة"
        lastPromptText = cleanText
        lastPromptBitmap = imageBitmap

        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = displayUserText,
            hasImage = imageBitmap != null,
        )
        val assistantMsgId = UUID.randomUUID().toString()
        val placeholderMsg = ChatMessage(id = assistantMsgId, isUser = false, text = "", isStreaming = true)

        _chatError.value = null
        _isChatLoading.value = true
        _hasUsedAi.value = true
        _messages.value = _messages.value + userMsg + placeholderMsg

        val currentMode = _studyMode.value
        val useFast = _fastMode.value
        val safeHistorySnapshot = normalizeChatHistory(chatHistory.toList())

        activeStreamJob = viewModelScope.launch {
            var finalReply = ""
            var lastUiEmitMs = 0L
            try {
                aiRepository.streamChatReply(
                    history = safeHistorySnapshot,
                    userMessage = cleanText,
                    studyMode = currentMode,
                    imageBitmap = imageBitmap,
                    fastMode = useFast,
                ).collect { partial ->
                    finalReply = partial
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (lastUiEmitMs == 0L || (now - lastUiEmitMs) >= 50L) {
                        lastUiEmitMs = now
                        _messages.value = _messages.value.map { msg ->
                            if (msg.id == assistantMsgId) msg.copy(text = partial, isStreaming = true) else msg
                        }
                    }
                }
                if (finalReply.isNotBlank()) {
                    chatHistory.add(content("user") { text(displayUserText) })
                    chatHistory.add(content("model") { text(finalReply) })
                    lastPromptBitmap = null
                    _messages.value = _messages.value.map { msg ->
                        if (msg.id == assistantMsgId) msg.copy(text = finalReply, isStreaming = false) else msg
                    }
                    persistTurnAsync(
                        userText = displayUserText,
                        hasImage = imageBitmap != null,
                        assistantReply = finalReply,
                        studyMode = currentMode,
                    )
                } else {
                    _messages.value = _messages.value.filterNot { it.id == assistantMsgId }
                    _chatError.value = "لم يُرجع المساعد رداً. يرجى المحاولة مرة أخرى."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _messages.value = _messages.value.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                _chatError.value = friendlyAiError(e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _messages.value = _messages.value.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                _chatError.value = friendlyAiError(e)
            } finally {
                _isChatLoading.value = false
                activeStreamJob = null
            }
        }
    }

    private fun persistTurnAsync(
        userText: String,
        hasImage: Boolean,
        assistantReply: String,
        studyMode: AiStudyMode,
    ) {
        val repo = historyRepository ?: return
        if (_historyUserId.value.isNullOrBlank()) return
        viewModelScope.launch {
            try {
                val convId = _activeConversationId.value ?: run {
                    val autoTitle = userText.replace('\n', ' ').trim().take(52).ifBlank { "محادثة دراسية" }
                    repo.createConversation(autoTitle, studyMode, assistantReply.take(160))
                        .onFailure { err ->
                            Log.w(TAG, "Failed creating AI conversation", err)
                            _chatError.value = "لم يُحفظ سجل المحادثة: ${friendlyArabicFirestoreError(err)}"
                        }
                        .getOrNull()
                        ?.also { _activeConversationId.value = it }
                } ?: return@launch

                repo.saveTurn(
                    conversationId = convId,
                    userText = userText,
                    hasImage = hasImage,
                    assistantReply = assistantReply,
                    studyMode = studyMode,
                ).onFailure { err ->
                    Log.w(TAG, "Failed saving AI turn", err)
                    _chatError.value = "تعذر حفظ آخر رسالة في السجل: ${friendlyArabicFirestoreError(err)}"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed persisting AI chat turn", e)
            }
        }
    }

    fun startNewConversation() {
        hasAutoRestoredLatest = true
        cancelStreaming()
        chatHistory.clear()
        _activeConversationId.value = null
        _chatError.value = null
        lastPromptText = ""
        lastPromptBitmap = null
        _messages.value = listOf(
            ChatMessage(
                id = "welcome_${System.currentTimeMillis()}",
                isUser = false,
                text = "بدأت محادثة جديدة — محادثاتك السابقة محفوظة تلقائياً في «السجل». اختر أسلوب الشرح أو الوضع السريع ولنبدأ!",
            ),
        )
    }

    fun loadConversation(conversation: AiConversation) {
        val repo = historyRepository ?: return
        cancelStreaming()
        _isHistoryLoading.value = true
        _chatError.value = null
        viewModelScope.launch {
            try {
                repo.getConversationMessages(conversation.id)
                    .onSuccess { saved ->
                        _activeConversationId.value = conversation.id
                        AiStudyMode.entries.firstOrNull { it.name == conversation.studyMode }?.let {
                            _studyMode.value = it
                        }
                        chatHistory.clear()
                        val rawHistory = saved.mapNotNull { msg ->
                            val text = msg.text.trim()
                            if (text.isEmpty()) null
                            else content(if (msg.fromUser) "user" else "model") { text(text) }
                        }
                        chatHistory.addAll(normalizeChatHistory(rawHistory))
                        _messages.value = if (saved.isEmpty()) {
                            listOf(welcomeMessage())
                        } else {
                            saved.map { msg ->
                                ChatMessage(
                                    id = msg.id.ifBlank { UUID.randomUUID().toString() },
                                    isUser = msg.fromUser,
                                    text = msg.text,
                                    hasImage = msg.hasImage,
                                )
                            }
                        }
                    }
                    .onFailure { err ->
                        _chatError.value = err.localizedMessage ?: "تعذر تحميل المحادثة المحفوظة."
                    }
            } finally {
                _isHistoryLoading.value = false
            }
        }
    }

    fun togglePinConversation(conversation: AiConversation) {
        val repo = historyRepository ?: return
        viewModelScope.launch {
            repo.togglePinConversation(conversation.id, !conversation.pinned)
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        val repo = historyRepository ?: return
        viewModelScope.launch {
            repo.renameConversation(conversationId, newTitle)
        }
    }

    fun deleteConversation(conversationId: String) {
        val repo = historyRepository ?: return
        viewModelScope.launch {
            repo.deleteConversation(conversationId).onSuccess {
                if (_activeConversationId.value == conversationId) {
                    startNewConversation()
                }
            }
        }
    }

    fun clearChat() = startNewConversation()

    fun generateFlashcards(subject: String, topic: String, count: Int = 6) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) {
            _flashcardsState.value = UiState.Error("يرجى كتابة اسم الدرس لإنشاء بطاقات المراجعة.")
            return
        }
        _hasUsedAi.value = true
        flashcardsJob?.cancel()
        flashcardsJob = viewModelScope.launch {
            _flashcardsState.value = UiState.Loading
            aiRepository.generateFlashcards(subject, cleanTopic, count)
                .onSuccess { cards -> _flashcardsState.value = UiState.Success(cards) }
                .onFailure { err ->
                    if (err is CancellationException) throw err
                    _flashcardsState.value = UiState.Error(friendlyAiError(err))
                }
        }
    }

    fun generateQuiz(
        subject: String,
        topic: String,
        count: Int = 4,
        difficulty: QuizDifficulty = QuizDifficulty.MEDIUM,
    ) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) {
            _quizState.value = UiState.Error("يرجى كتابة اسم الدرس أو الموضوع أولاً.")
            return
        }
        _hasUsedAi.value = true
        quizJob?.cancel()
        quizJob = viewModelScope.launch {
            _quizState.value = UiState.Loading
            aiRepository.generateQuickQuiz(subject, cleanTopic, count, difficulty)
                .onSuccess { questions -> _quizState.value = UiState.Success(questions) }
                .onFailure { err ->
                    if (err is CancellationException) throw err
                    _quizState.value = UiState.Error(friendlyAiError(err))
                }
        }
    }

    private var gradeJob: Job? = null
    private val _gradeState = MutableStateFlow<UiState<EssayGrade>?>(null)
    val gradeState: StateFlow<UiState<EssayGrade>?> = _gradeState.asStateFlow()

    /**
     * تصحيح إجابة مقالية: بيستخدم gradeEssayAnswer اللي في AiRepository، وبيتخزن
     * في _gradeState عشان شاشة «صحّح إجابتي» تعرض الدرجة والنقط اللي فاتت.
     */
    fun gradeAnswer(
        question: String,
        keyPoints: List<String>,
        modelAnswer: String,
        studentAnswer: String,
    ) {
        val cleanQuestion = question.trim()
        val cleanAnswer = studentAnswer.trim()
        if (cleanQuestion.isEmpty()) {
            _gradeState.value = UiState.Error("اكتب السؤال اللي بتجاوب عليه الأول.")
            return
        }
        if (cleanAnswer.length < 10) {
            _gradeState.value = UiState.Error("اكتب إجابتك كاملة (١٠ حروف على الأقل) عشان نقدر نصحّحها.")
            return
        }
        _hasUsedAi.value = true
        gradeJob?.cancel()
        gradeJob = viewModelScope.launch {
            _gradeState.value = UiState.Loading
            aiRepository.gradeEssayAnswer(cleanQuestion, keyPoints, modelAnswer.trim(), cleanAnswer)
                .onSuccess { _gradeState.value = UiState.Success(it) }
                .onFailure { err ->
                    if (err is CancellationException) throw err
                    _gradeState.value = UiState.Error(friendlyAiError(err))
                }
        }
    }

    fun resetGradeState() {
        _gradeState.value = null
    }

    fun summarizeLesson(subject: String, lessonTitle: String, notes: String) {
        val cleanTitle = lessonTitle.trim()
        if (cleanTitle.isEmpty()) {
            _summaryState.value = UiState.Error("يرجى إدخال عنوان الدرس لتلخيصه.")
            return
        }
        _hasUsedAi.value = true
        summaryJob?.cancel()
        summaryJob = viewModelScope.launch {
            _summaryState.value = UiState.Loading
            var gotText = false
            try {
                aiRepository.streamLessonSummary(subject, cleanTitle, notes.trim()).collect { partial ->
                    if (partial.isNotBlank()) {
                        gotText = true
                        _summaryState.value = UiState.Success(partial)
                    }
                }
                if (!gotText) {
                    _summaryState.value = UiState.Error("لم يتم توليد ملخص. يرجى المحاولة مجدداً.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Summary timed out", e)
                _summaryState.value = UiState.Error(friendlyAiError(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Summary failed", e)
                _summaryState.value = UiState.Error(friendlyAiError(e))
            }
        }
    }

    fun generateRecoverySchedule(pendingLessons: List<BacklogLesson>, dailyGoalMinutes: Long) {
        _hasUsedAi.value = true
        viewModelScope.launch {
            _schedulePlanState.value = UiState.Loading
            aiRepository.generateRecoverySchedule(pendingLessons, dailyGoalMinutes)
                .onSuccess { items -> _schedulePlanState.value = UiState.Success(items) }
                .onFailure { err -> _schedulePlanState.value = UiState.Error(friendlyAiError(err)) }
        }
    }

    fun refreshDailyAdvice(pendingCount: Int, highPriorityCount: Int, examDaysLeft: Long, track: String) {
        _hasUsedAi.value = true
        viewModelScope.launch {
            _dailyAdviceState.value = UiState.Loading
            aiRepository.generateDailyAdvice(pendingCount, highPriorityCount, examDaysLeft, track)
                .onSuccess { advice -> _dailyAdviceState.value = UiState.Success(advice) }
                .onFailure { err -> _dailyAdviceState.value = UiState.Error(friendlyAiError(err)) }
        }
    }

    fun clearSchedulePlan() {
        _schedulePlanState.value = null
    }

    fun cancelWebsiteAiStreaming() {
        websiteAiJob?.cancel()
        websiteAiJob = null
        _isWebsiteAiLoading.value = false
        _websiteAiMessages.value = _websiteAiMessages.value.mapNotNull { msg ->
            if (msg.isStreaming) {
                if (msg.text.isBlank()) null else msg.copy(isStreaming = false)
            } else {
                msg
            }
        }
    }

    fun selectWebsiteTaskMode(mode: AiWebsiteTaskMode) {
        _websiteAiTaskMode.value = mode
    }

    fun resetWebsiteAiChat() {
        cancelWebsiteAiStreaming()
        websiteAiHistory.clear()
        lastWebsitePrompt = ""
        lastWebsitePageText = null
        lastWebsiteQuestions = emptyList()
        lastWebsiteScreenshots = emptyList()
        lastWebsiteHost = ""
        lastWebsiteLang = null
        lastWebsiteFormMap = null
        _websiteAiError.value = null
        _websiteAiMessages.value = listOf(websiteWelcomeMessage())
    }

    fun retryLastWebsiteAiHelp() {
        val safeShots = lastWebsiteScreenshots.filter { !it.isRecycled }
        if (lastWebsitePrompt.isBlank() && lastWebsitePageText.isNullOrBlank() && lastWebsiteQuestions.isEmpty() && safeShots.isEmpty()) return
        val current = _websiteAiMessages.value
        val lastUserIdx = current.indexOfLast { it.isUser }
        if (lastUserIdx >= 0) {
            _websiteAiMessages.value = current.subList(0, lastUserIdx)
        }
        sendWebsiteAiHelp(
            userPrompt = lastWebsitePrompt,
            pageTextSnippet = lastWebsitePageText,
            detectedQuestions = lastWebsiteQuestions,
            screenshots = safeShots,
            siteHost = lastWebsiteHost,
            taskMode = _websiteAiTaskMode.value,
            detectedLanguage = lastWebsiteLang,
            formMapJson = lastWebsiteFormMap,
        )
    }

    fun sendWebsiteAiHelp(
        userPrompt: String,
        pageTextSnippet: String? = null,
        detectedQuestions: List<String> = emptyList(),
        screenshots: List<Bitmap> = emptyList(),
        siteHost: String = "",
        taskMode: AiWebsiteTaskMode = _websiteAiTaskMode.value,
        detectedLanguage: String? = null,
        formMapJson: String? = null,
    ) {
        val cleanPrompt = userPrompt.trim()
        val cleanPageText = pageTextSnippet?.trim().orEmpty().take(12_000)
        val cleanQuestions = detectedQuestions.map { it.trim() }.filter { it.isNotEmpty() }.take(25)
        val safeShots = screenshots.filter { !it.isRecycled }.take(3)
        if ((cleanPrompt.isEmpty() && cleanPageText.isEmpty() && cleanQuestions.isEmpty() && safeShots.isEmpty()) || _isWebsiteAiLoading.value) {
            return
        }
        _websiteAiTaskMode.value = taskMode
        lastWebsitePrompt = cleanPrompt
        lastWebsitePageText = cleanPageText.ifBlank { null }
        lastWebsiteQuestions = cleanQuestions
        lastWebsiteScreenshots = safeShots
        lastWebsiteHost = siteHost
        lastWebsiteLang = detectedLanguage
        lastWebsiteFormMap = formMapJson?.trim()?.takeIf { it.length > 2 }

        val displayUserText = when {
            cleanPrompt.isNotEmpty() -> cleanPrompt
            cleanQuestions.isNotEmpty() -> "حل تلقائي لجميع الأسئلة المكتشفة (${cleanQuestions.size}) بالترتيب"
            taskMode == AiWebsiteTaskMode.SOLVE_CHAPTER -> "حل الفصل كامل بالترتيب وبدقة عالية"
            taskMode == AiWebsiteTaskMode.DEBUG_CODE -> "راجع الكود وصحّح الأخطاء مع الشرح"
            taskMode == AiWebsiteTaskMode.EXPLAIN_SUMMARY -> "اشرح ولخّص المحتوى الظاهر ببساطة"
            safeShots.isNotEmpty() -> "حل المسألة الموجودة في ${if (safeShots.size > 1) "الصور (${safeShots.size})" else "الصورة"} خطوة بخطوة"
            else -> "حل المسألة الموجودة في النص المرفق خطوة بخطوة"
        }

        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = "[${taskMode.labelAr}] $displayUserText",
            hasImage = safeShots.isNotEmpty(),
        )
        val assistantMsgId = UUID.randomUUID().toString()
        val placeholderMsg = ChatMessage(id = assistantMsgId, isUser = false, text = "", isStreaming = true)

        _websiteAiError.value = null
        _isWebsiteAiLoading.value = true
        _hasUsedAi.value = true
        _websiteAiMessages.value = _websiteAiMessages.value + userMsg + placeholderMsg

        val safeHistory = normalizeChatHistory(websiteAiHistory.toList())
        val preferHighAccuracy = !_fastMode.value || safeShots.isNotEmpty()

        websiteAiJob = viewModelScope.launch {
            var finalReply = ""
            var lastUiEmitMs = 0L
            try {
                aiRepository.streamWebsiteTaskSolver(
                    history = safeHistory,
                    userMessage = cleanPrompt,
                    taskMode = taskMode,
                    pageTextSnippet = cleanPageText.ifBlank { null },
                    detectedQuestions = cleanQuestions,
                    siteHost = siteHost,
                    detectedLanguage = detectedLanguage,
                    screenshots = safeShots,
                    preferHighAccuracy = preferHighAccuracy,
                    formMapJson = formMapJson,
                ).collect { partial ->
                    finalReply = partial
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (lastUiEmitMs == 0L || (now - lastUiEmitMs) >= 50L) {
                        lastUiEmitMs = now
                        _websiteAiMessages.value = _websiteAiMessages.value.map { msg ->
                            if (msg.id == assistantMsgId) msg.copy(text = partial, isStreaming = true) else msg
                        }
                    }
                }
                if (finalReply.isNotBlank()) {
                    websiteAiHistory.add(content("user") { text(displayUserText) })
                    websiteAiHistory.add(content("model") { text(finalReply) })
                    lastWebsiteScreenshots = emptyList()
                    _websiteAiMessages.value = _websiteAiMessages.value.map { msg ->
                        if (msg.id == assistantMsgId) msg.copy(text = finalReply, isStreaming = false) else msg
                    }
                } else {
                    _websiteAiMessages.value = _websiteAiMessages.value.filterNot { it.id == assistantMsgId }
                    _websiteAiError.value = "لم يصل رد من المساعد الذكي. اضغط إعادة المحاولة."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Website AI solver timed out", e)
                _websiteAiMessages.value = _websiteAiMessages.value.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                _websiteAiError.value = friendlyAiError(e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Website AI solver failed", e)
                _websiteAiMessages.value = _websiteAiMessages.value.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                _websiteAiError.value = friendlyAiError(e)
            } finally {
                _isWebsiteAiLoading.value = false
                websiteAiJob = null
            }
        }
    }

    private companion object {
        const val TAG = "AiViewModel"
        const val STOP_TIMEOUT_MS = 5000L

        fun welcomeMessage() = ChatMessage(
            id = "welcome",
            isUser = false,
            text = "أهلاً بك يا بطل البكالوريا! أنا معلمك الذكي الأسرع والمحفوظ دائماً.\n• كل محادثاتك تُحفظ تلقائياً في «السجل» لتعود لها وقتما تشاء.\n• بدّل بين الوضع السريع ⚡ والعميق 🧠 حسب صعوبة السؤال.\n• أرفق صورة أي مسألة لأحلها لك خطوة بخطوة!",
        )

        fun websiteWelcomeMessage() = ChatMessage(
            id = "website_welcome",
            isUser = false,
            text = "المساعد التلقائي جاهز — من غير تصوير!\n• أول ما تفتح أي فصل أو مسألة، التطبيق بيتعرّف على كل الأسئلة تلقائياً (مع تجاهل حقول الإدخال وكلمات المرور).\n• اضغط «حل كل الأسئلة تلقائياً» أو اكتب «حل» وهحلهم لك كلهم بالترتيب وبدقة عالية، وهيكتب الإجابات والكود جوه الصفحة تلقائياً بدل النسخ واللصق.",
        )
    }
}
