package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiRepository
import com.example.data.AiScheduleSuggestion
import com.example.data.AiStudyMode
import com.example.data.BacklogLesson
import com.example.data.ChatHistoryRepository
import com.example.data.ChatMessage
import com.example.data.Flashcard
import com.example.data.QuizDifficulty
import com.example.data.QuizQuestion
import com.example.data.UiState
import com.google.firebase.ai.type.Content
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class AiViewModel(
    private val aiRepository: AiRepository = AiRepository(),
    private val userId: String = "",
    private val databaseId: String = "",
) : ViewModel() {

    private val chatHistory = mutableListOf<Content>()

    private val firestore: FirebaseFirestore? =
        if (databaseId.isBlank()) null else FirebaseFirestore.getInstance(databaseId)
    private var currentChatId: String = UUID.randomUUID().toString()
    private var currentTitle: String = ""

    private val _messages = MutableStateFlow(
        listOf(
            ChatMessage(
                id = "welcome",
                isUser = false,
                text = "أهلاً بك يا بطل البكالوريا! أنا معلمك الذكي المطوّر.\n• اختر أسلوب الرد (شرح مبسط، حل مسألة، سؤال امتحاني).\n• أرفق صورة أي سؤال صعب من كتابك لأحله لك خطوة بخطوة.\n• جرّب تبويب بطاقات المراجعة والاختبارات السريعة والورقة الذهبية!",
            ),
        ),
    )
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

    fun selectStudyMode(mode: AiStudyMode) {
        _studyMode.value = mode
    }

    fun sendMessage(userText: String, imageBitmap: Bitmap? = null) {
        val cleanText = userText.trim()
        if ((cleanText.isEmpty() && imageBitmap == null) || _isChatLoading.value) return

        val displayUserText = if (cleanText.isNotEmpty()) cleanText else "اشرح وحل السؤال في الصورة المرفقة"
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
        viewModelScope.launch {
            var finalReply = ""
            try {
                aiRepository.streamChatReply(
                    history = chatHistory.takeLast(8),
                    userMessage = cleanText,
                    studyMode = currentMode,
                    imageBitmap = imageBitmap,
                ).collect { partial ->
                    finalReply = partial
                    _messages.value = _messages.value.map { msg ->
                        if (msg.id == assistantMsgId) msg.copy(text = partial, isStreaming = true) else msg
                    }
                }
                if (finalReply.isNotBlank()) {
                    if (imageBitmap == null) {
                        chatHistory.add(content("user") { text(displayUserText) })
                        chatHistory.add(content("model") { text(finalReply) })
                    }
                    _messages.value = _messages.value.map { msg ->
                        if (msg.id == assistantMsgId) msg.copy(text = finalReply, isStreaming = false) else msg
                    }
                    val db = firestore
                    if (db != null && userId.isNotBlank()) {
                        if (currentTitle.isBlank()) currentTitle = displayUserText.take(60)
                        val chatId = currentChatId
                        val title = currentTitle
                        viewModelScope.launch {
                            ChatHistoryRepository.saveTurn(
                                db = db,
                                uid = userId,
                                chatId = chatId,
                                title = title,
                                userMessageId = userMsg.id,
                                userText = displayUserText,
                                replyMessageId = assistantMsgId,
                                replyText = finalReply,
                            )
                        }
                    }
                } else {
                    _messages.value = _messages.value.filterNot { it.id == assistantMsgId }
                    _chatError.value = "لم يُرجع المساعد رداً. يرجى المحاولة مرة أخرى."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _messages.value = _messages.value.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                _chatError.value = "استغرق الرد وقتاً أطول من المعتاد. يرجى المحاولة مجدداً."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _messages.value = _messages.value.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                _chatError.value = e.localizedMessage ?: "تعذر الاتصال بالمساعد الذكي."
            } finally {
                _isChatLoading.value = false
            }
        }
    }

    fun openConversation(chatId: String) {
        val db = firestore ?: return
        if (userId.isBlank()) return
        viewModelScope.launch {
            val loaded = ChatHistoryRepository.loadMessages(db, chatId)
            if (loaded.isEmpty()) return@launch
            currentChatId = chatId
            currentTitle = loaded.firstOrNull { it.isUser }?.text?.take(60) ?: "محادثة"
            chatHistory.clear()
            loaded.takeLast(8).forEach { message ->
                chatHistory.add(content(if (message.isUser) "user" else "model") { text(message.text) })
            }
            _chatError.value = null
            _messages.value = loaded
        }
    }

    fun clearChat() {
        chatHistory.clear()
        currentChatId = UUID.randomUUID().toString()
        currentTitle = ""
        _chatError.value = null
        _messages.value = listOf(
            ChatMessage(
                id = "welcome_reset",
                isUser = false,
                text = "بدأت محادثة جديدة. اختر أسلوب الشرح أو أرفق صورة مسألة لنبدأ فوراً!",
            ),
        )
    }

    fun generateFlashcards(subject: String, topic: String, count: Int = 6) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) {
            _flashcardsState.value = UiState.Error("يرجى كتابة اسم الدرس لإنشاء بطاقات المراجعة.")
            return
        }
        _hasUsedAi.value = true
        viewModelScope.launch {
            _flashcardsState.value = UiState.Loading
            aiRepository.generateFlashcards(subject, cleanTopic, count)
                .onSuccess { cards -> _flashcardsState.value = UiState.Success(cards) }
                .onFailure { err ->
                    _flashcardsState.value = UiState.Error(
                        if (err is TimeoutCancellationException) {
                            "انتهى وقت إنشاء البطاقات. حاول مجدداً."
                        } else {
                            err.localizedMessage ?: "تعذر إنشاء بطاقات المراجعة حالياً."
                        },
                    )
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
        viewModelScope.launch {
            _quizState.value = UiState.Loading
            aiRepository.generateQuickQuiz(subject, cleanTopic, count, difficulty)
                .onSuccess { questions -> _quizState.value = UiState.Success(questions) }
                .onFailure { err ->
                    _quizState.value = UiState.Error(
                        if (err is TimeoutCancellationException) {
                            "انتهى وقت التوليد. يرجى المحاولة مرة أخرى."
                        } else {
                            err.localizedMessage ?: "تعذر توليد الاختبار حالياً."
                        },
                    )
                }
        }
    }

    fun summarizeLesson(subject: String, lessonTitle: String, notes: String) {
        val cleanTitle = lessonTitle.trim()
        if (cleanTitle.isEmpty()) {
            _summaryState.value = UiState.Error("يرجى إدخال عنوان الدرس لتلخيصه.")
            return
        }
        _hasUsedAi.value = true
        viewModelScope.launch {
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
                _summaryState.value = UiState.Error("انتهى وقت التلخيص. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Summary failed", e)
                _summaryState.value = UiState.Error(e.localizedMessage ?: "تعذر تلخيص الدرس.")
            }
        }
    }

    fun generateRecoverySchedule(pendingLessons: List<BacklogLesson>, dailyGoalMinutes: Long) {
        _hasUsedAi.value = true
        viewModelScope.launch {
            _schedulePlanState.value = UiState.Loading
            aiRepository.generateRecoverySchedule(pendingLessons, dailyGoalMinutes)
                .onSuccess { items -> _schedulePlanState.value = UiState.Success(items) }
                .onFailure { err ->
                    _schedulePlanState.value = UiState.Error(
                        if (err is TimeoutCancellationException) {
                            "استغرق بناء الجدول وقتاً طويلاً. يرجى المحاولة مرة أخرى."
                        } else {
                            err.localizedMessage ?: "تعذر توليد خطة المذاكرة."
                        },
                    )
                }
        }
    }

    fun refreshDailyAdvice(pendingCount: Int, highPriorityCount: Int, examDaysLeft: Long, track: String) {
        _hasUsedAi.value = true
        viewModelScope.launch {
            _dailyAdviceState.value = UiState.Loading
            aiRepository.generateDailyAdvice(pendingCount, highPriorityCount, examDaysLeft, track)
                .onSuccess { advice -> _dailyAdviceState.value = UiState.Success(advice) }
                .onFailure { err ->
                    _dailyAdviceState.value = UiState.Error(err.localizedMessage ?: "تعذر تحميل نصيحة اليوم الذكية.")
                }
        }
    }

    fun clearSchedulePlan() {
        _schedulePlanState.value = null
    }

    private companion object {
        const val TAG = "AiViewModel"
    }
}
