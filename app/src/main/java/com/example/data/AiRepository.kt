package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
// Chat answers go to the fast model first: a student waiting on a reply cares more
// about the first words arriving quickly than about the last word being perfect.
private const val CHAT_MODEL = "gemini-3.5-flash-lite"
private const val CHAT_FALLBACK_MODEL = "gemini-4-hydrogen"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val TUTOR_SYSTEM_PROMPT =
    "أنت معلم ذكي ومساعد دراسي متقدم لطلاب البكالوريا والثانوية العامة داخل تطبيق «متراكم البكالوريا» " +
        "برعاية وتطوير محمد رمضان الحرباوي. تحدث باللغة العربية الواضحة المشجعة والمنظمة. " +
        "استخدم نقاطاً قصيرة وخطوات مرقمة سهلة القراءة على الهاتف، مع ذكر القوانين والنصائح الامتحانية عند الحاجة."

class AiRepository {

    private fun buildTextModel(modelName: String, level: ThinkingLevel, systemPrompt: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(systemPrompt) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryTutorModel by lazy {
        buildTextModel(CHAT_MODEL, ThinkingLevel.MINIMAL, TUTOR_SYSTEM_PROMPT)
    }

    private val fallbackTutorModel by lazy {
        buildTextModel(CHAT_FALLBACK_MODEL, ThinkingLevel.LOW, TUTOR_SYSTEM_PROMPT)
    }

    private val quizSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string(description = "Arabic multiple-choice question"),
                            "options" to Schema.array(
                                items = Schema.string(),
                                description = "Exactly 4 concise Arabic answer choices",
                            ),
                            "correctIndex" to Schema.integer(description = "Zero-based index of the correct option (0-3)"),
                            "explanation" to Schema.string(description = "Short Arabic explanation of why the answer is right"),
                        ),
                    ),
                    description = "List of Baccalaureate practice questions",
                ),
            ),
        )
    }

    private val flashcardsSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "cards" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "front" to Schema.string(description = "Question, term, or law name in Arabic"),
                            "back" to Schema.string(description = "Concise clear Arabic answer, formula, or explanation"),
                            "hint" to Schema.string(description = "Very short Arabic memory cue or exam tip"),
                        ),
                    ),
                    description = "Set of Baccalaureate study flashcards",
                ),
            ),
        )
    }

    private val scheduleSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "sessions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "dayOfWeek" to Schema.integer(description = "1=Saturday, 2=Sunday, 3=Monday, 4=Tuesday, 5=Wednesday, 6=Thursday, 7=Friday"),
                            "startTime" to Schema.string(description = "24-hour start time HH:mm such as 16:00"),
                            "durationMinutes" to Schema.integer(description = "Duration in minutes between 25 and 120"),
                            "subject" to Schema.string(description = "Arabic subject name"),
                            "title" to Schema.string(description = "Arabic session title"),
                            "tip" to Schema.string(description = "Short Arabic study tip"),
                        ),
                    ),
                    description = "Structured weekly recovery schedule sessions",
                ),
            ),
        )
    }

    private fun buildJsonModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(TUTOR_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryQuizModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, quizSchema) }
    private val fallbackQuizModel by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, quizSchema) }

    private val primaryFlashcardModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, flashcardsSchema) }
    private val fallbackFlashcardModel by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, flashcardsSchema) }

    private val primaryScheduleModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, scheduleSchema) }
    private val fallbackScheduleModel by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, scheduleSchema) }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamWithFallback(
        block: suspend (GenerativeModel, suspend (String) -> Unit) -> Unit,
        emitChunk: suspend (String) -> Unit,
    ) {
        var emittedAny = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                block(primaryTutorModel) { text ->
                    emittedAny = true
                    emitChunk(text)
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (!emittedAny) {
                Log.w(TAG, "Primary stream timed out before first token; falling back", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    block(fallbackTutorModel, emitChunk)
                }
            } else {
                throw e
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!emittedAny && isTransientFailure(e)) {
                Log.w(TAG, "Primary stream hit transient error; falling back", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    block(fallbackTutorModel, emitChunk)
                }
            } else {
                throw e
            }
        }
    }

    fun streamChatReply(
        history: List<Content>,
        userMessage: String,
        studyMode: AiStudyMode = AiStudyMode.EXPLAIN,
        imageBitmap: Bitmap? = null,
    ): Flow<String> = flow {
        val enrichedPrompt = buildString {
            appendLine("[أسلوب الرد المطلوب: ${studyMode.instructionAr}]")
            if (userMessage.isNotBlank()) {
                append(userMessage)
            } else if (imageBitmap != null) {
                append("اقرأ السؤال أو المسألة الموجودة في الصورة واشرح حلها خطوة بخطوة باللغة العربية.")
            }
        }
        val accumulated = StringBuilder()
        streamWithFallback(
            block = { model, onDelta ->
                if (imageBitmap != null) {
                    val promptContent = content {
                        image(imageBitmap)
                        text(enrichedPrompt)
                    }
                    model.generateContentStream(promptContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            onDelta(accumulated.toString())
                        }
                    }
                } else {
                    val chat = model.startChat(history = history)
                    chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            onDelta(accumulated.toString())
                        }
                    }
                }
            },
            emitChunk = { emit(it) },
        )
    }

    fun streamLessonSummary(subject: String, lessonTitle: String, notes: String): Flow<String> = flow {
        val prompt = buildString {
            appendLine("أنشئ ورقة ذهبية وملخصاً شاملاً لدرس البكالوريا التالي باللغة العربية:")
            appendLine("المادة: $subject")
            appendLine("عنوان الدرس: $lessonTitle")
            if (notes.isNotBlank()) {
                appendLine("ملاحظات الطالب: $notes")
            }
            appendLine("نظّم الرد بهذه العناوين الواضحة:")
            appendLine("1) الفكرة الأساسية في سطرين")
            appendLine("2) أهم القوانين والتعريفات والنقاط للحفظ")
            appendLine("3) أكثر 3 أخطاء شائعة في الامتحان وكيف تتجنبها")
            appendLine("4) خطة مراجعة عملية في 15 دقيقة")
        }
        val accumulated = StringBuilder()
        streamWithFallback(
            block = { model, onDelta ->
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onDelta(accumulated.toString())
                    }
                }
            },
            emitChunk = { emit(it) },
        )
    }

    suspend fun generateDailyAdvice(
        pendingCount: Int,
        highPriorityCount: Int,
        examDaysLeft: Long,
        track: String,
    ): Result<String> {
        return try {
            val prompt = "طالب بكالوريا شعبة «$track» لديه $pendingCount درس متراكم " +
                "($highPriorityCount بأولوية قصوى)، ومتبقي $examDaysLeft يوم على الامتحانات. " +
                "اكتب نصيحة دراسية مركزة وعملية ومشجعة في سطرين فقط (بحد أقصى 35 كلمة)."
            val response = runWithFallback(primaryTutorModel, fallbackTutorModel) { model ->
                model.generateContent(prompt)
            }
            val text = response.text?.trim().orEmpty()
            if (text.isBlank()) Result.failure(IllegalStateException("رد فارغ")) else Result.success(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Daily advice failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateFlashcards(subject: String, topic: String, count: Int = 6): Result<List<Flashcard>> {
        return try {
            val safeCount = count.coerceIn(4, 10)
            val prompt = "أنشئ $safeCount بطاقات مراجعة سريعة (Flashcards) بمستوى البكالوريا " +
                "في مادة «$subject» حول درس «$topic». اجعل الوجه الأمامي سؤالاً أو قانوناً أو مصطلحاً، " +
                "والوجه الخلفي إجابة مختصرة ودقيقة، مع تلميح قصير للحفظ السريع."
            val jsonString = runWithFallback(primaryFlashcardModel, fallbackFlashcardModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("لم يُرجع النموذج بطاقات."))
            }
            val arr = JSONObject(jsonString).getJSONArray("cards")
            val cards = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        Flashcard(
                            front = obj.getString("front"),
                            back = obj.getString("back"),
                            hint = obj.optString("hint", ""),
                        ),
                    )
                }
            }
            if (cards.isEmpty()) Result.failure(IllegalStateException("تعذر إنشاء البطاقات.")) else Result.success(cards)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Flashcard generation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Flashcard generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateQuickQuiz(
        subject: String,
        topic: String,
        questionCount: Int = 4,
        difficulty: QuizDifficulty = QuizDifficulty.MEDIUM,
    ): Result<List<QuizQuestion>> {
        return try {
            val safeCount = questionCount.coerceIn(3, 8)
            val prompt = "أنشئ $safeCount أسئلة اختيار من متعدد (${difficulty.promptLabel}) " +
                "في مادة «$subject» حول موضوع «$topic». لكل سؤال 4 خيارات فقط باللغة العربية مع مؤشر الإجابة الصحيحة وشرح مختصر."
            val jsonString = runWithFallback(primaryQuizModel, fallbackQuizModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("لم يُرجع النموذج أسئلة."))
            }
            val root = JSONObject(jsonString)
            val arr = root.getJSONArray("questions")
            val result = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val optionsArr = obj.getJSONArray("options")
                    val options = (0 until optionsArr.length()).map { optionsArr.getString(it) }
                    if (options.size >= 2) {
                        add(
                            QuizQuestion(
                                question = obj.getString("question"),
                                options = options,
                                correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, options.lastIndex),
                                explanation = obj.optString("explanation", ""),
                            ),
                        )
                    }
                }
            }
            if (result.isEmpty()) {
                Result.failure(IllegalStateException("تعذر توليد أسئلة صالحة."))
            } else {
                Result.success(result)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Quiz generation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Quiz generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateRecoverySchedule(
        pendingLessons: List<BacklogLesson>,
        dailyGoalMinutes: Long,
    ): Result<List<AiScheduleSuggestion>> {
        return try {
            val lessonsText = if (pendingLessons.isEmpty()) {
                "لا توجد دروس متراكمة محددة بعد؛ اقترح جدول مذاكرة نموذجي ومتوازن لمواد البكالوريا الأساسية."
            } else {
                pendingLessons.take(10).joinToString("\n") {
                    "- المادة: ${it.subject} | الدرس: ${it.title} | الأولوية: ${it.priorityEnum.labelAr} | المدة المقدرة: ${it.estimatedMinutes} دقيقة"
                }
            }
            val prompt = buildString {
                appendLine("أنت مخطط دراسي ذكي لطلاب البكالوريا. ابنِ جدولاً واقعياً لتصفية الدروس المتراكمة التالية:")
                appendLine(lessonsText)
                appendLine("الهدف اليومي التقريبي للطالب: $dailyGoalMinutes دقيقة.")
                appendLine("اقترح من 5 إلى 8 جلسات مذاكرة موزعة على أيام الأسبوع (1=السبت ... 7=الجمعة) مع أوقات واضحة مثل 16:00 و18:00 ونصيحة مختصرة لكل جلسة.")
            }
            val jsonString = runWithFallback(primaryScheduleModel, fallbackScheduleModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("لم يُرجع النموذج جدولاً."))
            }
            val root = JSONObject(jsonString)
            val arr = root.getJSONArray("sessions")
            val result = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        AiScheduleSuggestion(
                            dayOfWeek = obj.optInt("dayOfWeek", (i % 7) + 1).coerceIn(1, 7),
                            startTime = obj.optString("startTime", "16:00").take(10),
                            durationMinutes = obj.optInt("durationMinutes", 60).coerceIn(20, 180),
                            subject = obj.optString("subject", "مراجعة عامة").take(50),
                            title = obj.optString("title", "جلسة تصفية متراكم").take(120),
                            tip = obj.optString("tip", "ابدأ بالتركيز دون تشتيت").take(250),
                        ),
                    )
                }
            }
            if (result.isEmpty()) {
                Result.failure(IllegalStateException("تعذر توليد جلسات جدول."))
            } else {
                Result.success(result)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Schedule generation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Schedule generation failed", e)
            Result.failure(e)
        }
    }
}
