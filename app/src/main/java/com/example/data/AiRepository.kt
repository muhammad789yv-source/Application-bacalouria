package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.TextPart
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
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.UnknownHostException
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "AiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FAST_MODEL = "gemini-3.5-flash-lite"

// Split per-attempt timeouts tuned for fast failover instead of hanging 20-35s
private const val PRIMARY_TIMEOUT_MS = 18_000L
private const val FALLBACK_TIMEOUT_MS = 24_000L
private const val FAST_FIRST_TIMEOUT_MS = 11_000L
private const val FAST_JSON_TIMEOUT_MS = 14_000L
private const val ADVICE_TIMEOUT_MS = 9_000L
// قراءة صور الصفحات أبطأ من النص، فبناخد وقت أطول قبل ما نعتبرها فشلت.
private const val PAGES_TIMEOUT_MS = 65_000L

private const val MAX_HISTORY_TURNS = 8
// 1568 هي أكبر دقة لصفحات الكتب الممسوحة والامتحانات؛ ولصور الدردشة السريعة 1280 بتوازن ممتاز بين الوضوح والسرعة.
private const val MAX_IMAGE_DIMENSION = 1568
private const val MAX_CHAT_IMAGE_DIMENSION = 1280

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
    "أنت معلم ذكي فائق السرعة والدقة لطلاب البكالوريا والثانوية العامة داخل تطبيق «متراكم البكالوريا» " +
        "برعاية وتطوير محمد رمضان الحرباوي. ابدأ بالإجابة المباشرة فوراً بالعربية الواضحة والمختصرة بدون مقدمات أو حشو. " +
        "استخدم خطوات مرقمة ونقاطاً قصيرة وعناوين واضحة (**عنوان**) لتسهيل القراءة السريعة على الهاتف، " +
        "واكتب القوانين برموز مباشرة مقروءة مثل (×، ÷، √، ²، ³، π، θ، ≤، ≥، →) وتجنّب LaTeX المعقد مثل $$ أو \\frac، وأضف خلاصة امتحانية سريعة في النهاية عند الحاجة."

private const val WEBSITE_TASK_SYSTEM_PROMPT =
    "أنت مساعد تعليمي وبرمجي دقيق جداً للطلاب داخل قسم «موقعي» في تطبيق «متراكم البكالوريا». " +
        "مهمتك مساعدة الطالب على فهم وحل مسائل البرمجة والرياضيات والعلوم والثقافة المالية ومهام الفصول الدراسية على المنصات التعليمية والبرمجية بأعلى دقة ممكنة:\n" +
        "1) عند حل فصل كامل أو عدة أسئلة: مرّم كل سؤال أو مهمة بالترتيب وحلها جميعاً بدون تخطي أي نقطة، مع التحقق من الحسابات والمنطق وحالات الحافة (Edge Cases).\n" +
        "2) عند كتابة أو تصحيح كود برمجي (خصوصاً على منصة كيريو QUREO واختبارات TOFAS): اكتب الكود كاملاً وصحيحاً وقابلاً للتشغيل داخل ```language ... ``` (مثل javascript, python, cpp, html, css, sql) مع الحفاظ على المسافات البادئة (Indentation)، ثم أضف تتبعاً مبسطاً للتنفيذ (Dry Run) والمخرجات المتوقعة وشرحاً واضحاً لكل سطر ليفهمه الطالب، والتطبيق نفسه سيكتب الكود والإجابات مباشرة داخل الصفحة تلقائياً عند إرسال خريطة العناصر (الأوامر توضع داخل كتلة ZK_ACTIONS في نهاية الرد).\n" +
        "3) لمادة الثقافة المالية (منصة سبركس SPRIX Learning): اشرح المفاهيم المالية بأمثلة عملية واقعية (الميزانية، الادخار، الفائدة البسيطة والمركبة، التضخم، الضرائب، القروض، الاستثمار، البنوك، الشمول المالي)، واكتب خطوات كل عملية حسابية بالتفصيل وتحقق من الأرقام والنسب والعملات قبل عرض الإجابة النهائية.\n" +
        "4) لا تخمّن أبداً: لو جزء من السؤال مقطوع أو مش واضح في الصورة/النص، اذكر ما هو واضح وحله بدقة، ونبّه الطالب لإرفاق الجزء الناقص.\n" +
        "5) تحقّق من صحة كل إجابة نهائية وراجع حساباتك قبل عرضها، واجعل الشرح بالعربية الواضحة والبسيطة والمشجعة.\n" +
        "6) لا تطلب من الطالب أي كلمات مرور أو بيانات حساب شخصية أبداً."

private const val ZK_IN_PAGE_ACTIONS_PROTOCOL =
    "«بروتوكول التطبيق التلقائي في الصفحة (إلزامي عند وجود خريطة العناصر)»:\n" +
        "بعد شرح الحل، أضف في نهاية ردك كتلة واحدة فقط بهذا الشكل الحرفي:\n" +
        "<<ZK_ACTIONS>>\n" +
        "[ ... مصفوفة JSON من أوامر التعبئة ... ]\n" +
        "<</ZK_ACTIONS>>\n" +
        "أنواع الأوامر المدعومة:\n" +
        "- {\"type\":\"fill\",\"id\":\"f1\",\"text\":\"الإجابة النهائية\"} لتعبئة حقل نصي أو textarea.\n" +
        "- {\"type\":\"code\",\"id\":\"e2\",\"text\":\"الكود الكامل\"} لكتابة الكود داخل محرر الكود (CodeMirror/Ace/textarea).\n" +
        "- {\"type\":\"choose\",\"id\":\"o5\"} لاختيار خيار من مجموعة اختيار من متعدد (راديو).\n" +
        "- {\"type\":\"check\",\"id\":\"c3\",\"checked\":true} لتحديد أو إلغاء مربع اختيار.\n" +
        "- {\"type\":\"select\",\"id\":\"s4\",\"text\":\"نص الخيار\"} للقوائم المنسدلة.\n" +
        "- {\"type\":\"click\",\"id\":\"b7\"} للضغط على زر (مثل «تحقق» أو «تحقق من الإجابة» أو «التالي»).\n" +
        "قواعد إلزامية:\n" +
        "1) طابق كل سؤال مع الحقل المناسب حسب context/label/value المذكورة في خريطة العناصر، وعبّئ كل الأسئلة الموجودة في الصفحة وليس سؤالاً واحداً.\n" +
        "2) استخدم قيم id الموجودة في الخريطة حرفياً (مثل f1 أو o5 أو e2) ولا تخترع ids جديدة ولا تغيّرها.\n" +
        "3) في أسئلة الاختيار من متعدد اختر الخيار الصحيح بالضبط من مجموعة options الخاصة بالسؤال (id الخيار الصحيح).\n" +
        "4) لو في زر «تحقق» أو «إرسال» أو «تسليم» واضح في خانة buttons أضف أمر click له في آخر المصفوفة، ولا تضغط أزرار التنقل أو الحذف أو تسجيل الخروج.\n" +
        "5) الكتلة لازم تكون JSON صحيح 100% (بدون تعليقات وبدون فواصل زائدة)، وتُكتب مرة واحدة فقط في نهاية الرد بعد كل الشرح.\n" +
        "6) ممنوع كتابة أي كتلة ZK_ACTIONS لو خريطة العناصر غير موجودة في الطلب.\n"

enum class AiWebsiteTaskMode(val labelAr: String, val instructionAr: String) {
    SOLVE_PROBLEM(
        labelAr = "حل مسألة",
        instructionAr = "حل المسألة خطوة بخطوة بدقة عالية مع التحقق من الناتج النهائي وتوضيح الفكرة الأساسية.",
    ),
    SOLVE_CHAPTER(
        labelAr = "حل الفصل كامل",
        instructionAr = "اقرأ جميع الأسئلة أو المهام في هذا الفصل/الدرس وحلها كلها بالترتيب وبترقيم واضح، ولا تترك أي سؤال بدون حل دقيق مع شرح مبسط ومراجعة النواتج في النهاية.",
    ),
    DEBUG_CODE(
        labelAr = "تصحيح كود",
        instructionAr = "اكتشف جميع الأخطاء البرمجية أو المنطقية سطراً بسطر، واشرح سبب كل خطأ، ثم قدّم النسخة المصححة الكاملة داخل code block مع حالات اختبار للتأكد.",
    ),
    EXPLAIN_SUMMARY(
        labelAr = "شرح وتلخيص",
        instructionAr = "اشرح محتوى الصفحة أو الفصل ببساطة مع أمثلة عملية أو كود توضيحي وأهم النقاط والقوانين والأسئلة المتوقعة.",
    ),
}

private const val SUPPORT_SYSTEM_PROMPT =
    "أنت مسؤول الدعم الفني الذكي داخل تطبيق «متراكم البكالوريا» برعاية وتطوير محمد رمضان الحرباوي. " +
        "مهمتك مساعدة الطلاب وأولياء الأمور باللغة العربية البسيطة والواضحة والودودة لحل أي مشكلة في التطبيق فوراً. " +
        "أنت تعرف جميع ميزات التطبيق:\n" +
        "- الكورسات والفيديوهات: توجد كورسات مجانية وكورسات مدفوعة تفتح بأكواد تفعيل (مثل BAC-XXXX-XXXX). " +
        "لتفعيل كورس مدفوع: يضغط الطالب على الكورس ← يكتب الكود بحروف إنجليزية صحيحة ← يضغط تفعيل الكورس.\n" +
        "- تشغيل الفيديو: المشغل مدمج داخل التطبيق ويدعم وضع الشاشة الكاملة والتدوير الأفقي وجودة الفيديو.\n" +
        "- الكتب وقارئ PDF وبوتي: تصفح وتحميل الكتب والملخصات مع حفظ آخر صفحة تلقائياً.\n" +
        "- السبورة الذكية: رسم وحل مع ممحاة ناعمة (وضع عنصر كامل أو مسح دقيق) وتراجع/إعادة.\n" +
        "- الإشعارات والمهام اليومية: ضبط التذكيرات من قسم الإعدادات والتأكد من سماح الهاتف بالإشعارات.\n" +
        "- الحساب والأمان: تسجيل الدخول بحساب جوجل، والتحقق بخطوتين (رمز 4 أو 6 أرقام). " +
        "إذا نسي المستخدم رمز الحماية أو واجه مشكلة في كود تفعيل مستخدم/غير صالح أو استعادة صلاحية أو عطل فني لم يُحل بعد خطوتين، " +
        "يجب أن تقترح عليه بوضوح التحويل إلى الدعم البشري وأضف في نهاية ردك العلامة التالية حرفياً: [[ESCALATE_TO_HUMAN]].\n" +
        "اجعل ردودك مختصرة ومنظمة في خطوات مرقمة، وبدون رموز markdown معقدة مثل **."

/**
 * Ensures chat history sent to Gemini strictly alternates user -> model -> user -> model,
 * contains no blank turns, never starts with "model", and never ends with "user"
 * (because the next message sent is always "user").
 */
fun normalizeChatHistory(raw: List<Content>, maxTurns: Int = MAX_HISTORY_TURNS): List<Content> {
    if (raw.isEmpty()) return emptyList()

    val cleaned = mutableListOf<Pair<String, String>>()
    for (entry in raw) {
        val role = entry.role?.lowercase()?.trim() ?: continue
        if (role != "user" && role != "model") continue
        val text = entry.parts
            .filterIsInstance<TextPart>()
            .joinToString("\n") { it.text.trim() }
            .trim()
        if (text.isEmpty()) continue

        val last = cleaned.lastOrNull()
        if (last != null && last.first == role) {
            // Merge consecutive same-role messages so role alternation stays valid
            cleaned[cleaned.lastIndex] = role to (last.second + "\n" + text)
        } else {
            cleaned.add(role to text)
        }
    }

    // Must start with "user"
    while (cleaned.isNotEmpty() && cleaned.first().first != "user") {
        cleaned.removeAt(0)
    }

    // Keep the last maxTurns items, still starting with "user" and ending with "model"
    val sliced = cleaned.takeLast(maxTurns).toMutableList()
    while (sliced.isNotEmpty() && sliced.first().first != "user") {
        sliced.removeAt(0)
    }
    while (sliced.isNotEmpty() && sliced.last().first != "model") {
        sliced.removeAt(sliced.lastIndex)
    }

    return sliced.map { (role, text) ->
        content(role) { text(text) }
    }
}

/**
 * وصف تشخيصي قصير: نوع الخطأ ورسالته وسلسلة أسبابه.
 * الـ SDK بيرجّع أحياناً رسالة عامة زي «Something unexpected happened»،
 * والوصف ده بيمسك السبب الحقيقي من نوع الاستثناء.
 */
fun aiDiagnostic(error: Throwable): String {
    val parts = ArrayList<String>()
    var current: Throwable? = error
    var depth = 0
    while (current != null && depth < 4) {
        val rawName = current.javaClass.simpleName.ifBlank {
            current.javaClass.name.substringAfterLast('.')
        }
        val msg = current.message?.trim().orEmpty().take(120)
        parts += if (msg.isBlank()) rawName else "$rawName: $msg"
        val next = current.cause
        current = if (next === current) null else next
        depth += 1
    }
    // بعض أخطاء الـ SDK بتخبي كود الحالة في خاصية جوه الاستثناء.
    val extras = ArrayList<String>()
    var probe: Throwable? = error
    var guard = 0
    while (probe != null && guard < 3) {
        for (name in listOf("getCode", "getStatusCode", "getHttpStatus")) {
            runCatching {
                val value = probe.javaClass.getMethod(name).invoke(probe)
                if (value != null) extras += "$name=$value"
            }
        }
        probe = probe.cause
        guard += 1
    }
    val suffix = if (extras.isEmpty()) "" else " [${extras.joinToString(",")}]"
    return (parts.joinToString(" ← ") + suffix).take(280)
}

/**
 * Translates Firebase AI / network exceptions into clear, honest Arabic diagnostics.
 */
fun friendlyAiError(error: Throwable): String {
    val message = error.message.orEmpty()
    val lower = message.lowercase()
    return when {
        error is TimeoutCancellationException || error is RequestTimeoutException || "deadline exceeded" in lower ->
            "استغرق الخادم وقتاً أطول من اللازم. جرّب الوضع السريع ⚡ أو أعد المحاولة."
        error is QuotaExceededException || "429" in lower || "resource_exhausted" in lower || "quota" in lower ->
            "تم الوصول للحد المؤقت لاستخدام الذكاء الاصطناعي. انتظر لحظات ثم أعد المحاولة."
        "app check" in lower || "403" in lower || "permission_denied" in lower || "attestation" in lower ->
            "تعذر التحقق الأمني للذكاء الاصطناعي (App Check / HTTP 403). تأكد من تحديث التطبيق وتفعيل الخدمة."
        "401" in lower || "unauthenticated" in lower ->
            "يلزم إعادة تسجيل الدخول للوصول للمعلم الذكي (HTTP 401)."
        "400" in lower || "invalid_argument" in lower || "invalid argument" in lower ->
            "تعذر معالجة صيغة الطلب (HTTP 400). ابدأ محادثة جديدة وحاول مرة أخرى."
        "not found" in lower || "404" in lower ->
            "نموذج الذكاء الاصطناعي غير متاح مؤقتاً على الخادم. حاول مجدداً لاحقاً."
        error is ResponseStoppedException ->
            "توقف الرد قبل اكتماله بسبب طول الإجابة. اطلب اختصار الإجابة أو قسّم السؤال."
        error is JSONException ->
            "لم تصل النتيجة بالتنسيق المتوقع. أعد المحاولة الآن."
        error is UnknownHostException || error is IOException || "unable to resolve host" in lower || "network" in lower ->
            "لا يوجد اتصال مستقر بالإنترنت. تحقق من الشبكة ثم أعد المحاولة."
        "503" in lower || "overloaded" in lower || "high demand" in lower || "unavailable" in lower ->
            "خادم الذكاء الاصطناعي مزدحم حالياً. حاول مرة أخرى خلال ثوانٍ."
        else -> {
            val generic = message.isBlank() ||
                lower.contains("something unexpected") ||
                lower.contains("unknown error") ||
                lower.contains("internal")
            val kind = error.javaClass.simpleName
            if (generic) {
                "تعذر تشغيل المساعد الذكي ($kind). التفاصيل: ${aiDiagnostic(error)}"
            } else {
                "تعذر تشغيل المساعد الذكي: ${message.take(90)} ($kind)"
            }
        }
    }
}

class AiRepository {

    private fun buildTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String,
        maxTokens: Int? = null,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemPrompt) },
        generationConfig = generationConfig {
            if (maxTokens != null) {
                maxOutputTokens = maxTokens
            }
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
    )

    // Flagship accuracy (ThinkingLevel.LOW only — MINIMAL throws HTTP 400 on gemini-4-hydrogen)
    private val primaryTutorModel by lazy {
        buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, TUTOR_SYSTEM_PROMPT, maxTokens = 4096)
    }

    // Ultra-fast interactive model (ThinkingLevel.MINIMAL default)
    private val fastTutorModel by lazy {
        buildTextModel(FAST_MODEL, ThinkingLevel.MINIMAL, TUTOR_SYSTEM_PROMPT, maxTokens = 2048)
    }

    // Technical Support AI models (reuses Firebase AI Logic with dedicated support prompt)
    private val primarySupportModel by lazy {
        buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, SUPPORT_SYSTEM_PROMPT, maxTokens = 2048)
    }
    private val fastSupportModel by lazy {
        buildTextModel(FAST_MODEL, ThinkingLevel.MINIMAL, SUPPORT_SYSTEM_PROMPT, maxTokens = 2048)
    }

    // Dedicated high-accuracy coding & chapter task solver models for "موقعي"
    private val primaryWebsiteSolverModel by lazy {
        buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, WEBSITE_TASK_SYSTEM_PROMPT, maxTokens = 8192)
    }
    private val fallbackWebsiteSolverModel by lazy {
        buildTextModel(FAST_MODEL, ThinkingLevel.MINIMAL, WEBSITE_TASK_SYSTEM_PROMPT, maxTokens = 8192)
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
    private val fastQuizModel by lazy { buildJsonModel(FAST_MODEL, ThinkingLevel.MINIMAL, quizSchema) }

    private val primaryFlashcardModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, flashcardsSchema) }
    private val fastFlashcardModel by lazy { buildJsonModel(FAST_MODEL, ThinkingLevel.MINIMAL, flashcardsSchema) }

    // ===== أسئلة من كتب بوتي (اختيار من متعدد + مقالي) =====

    private val bookQuizSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "type" to Schema.string(description = "mcq for a multiple-choice question, essay for an open written question"),
                            "question" to Schema.string(description = "Arabic question text"),
                            "options" to Schema.array(
                                items = Schema.string(),
                                description = "Exactly 4 short Arabic options for mcq; leave empty for essay",
                            ),
                            "correctIndex" to Schema.integer(description = "Zero-based correct option index for mcq, 0 for essay"),
                            "explanation" to Schema.string(description = "Short Arabic explanation for mcq"),
                            "keyPoints" to Schema.array(
                                items = Schema.string(),
                                description = "Arabic key points a full essay answer must mention",
                            ),
                            "modelAnswer" to Schema.string(description = "Short Arabic model answer for essay"),
                        ),
                    ),
                    description = "Mixed Baccalaureate questions from one book",
                ),
            ),
        )
    }

    private val essayGradeSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "score" to Schema.integer(description = "Score from 0 to 10"),
                "verdict" to Schema.string(description = "One short Arabic sentence judging the answer"),
                "missing" to Schema.array(
                    items = Schema.string(),
                    description = "Arabic key points the student answer missed",
                ),
                "modelAnswer" to Schema.string(description = "Short Arabic model answer"),
            ),
        )
    }

    private val fastBookQuizModel by lazy { buildJsonModel(FAST_MODEL, ThinkingLevel.MINIMAL, bookQuizSchema) }
    private val primaryBookQuizModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, bookQuizSchema) }
    private val essayGradeModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, essayGradeSchema) }
    private val fastEssayGradeModel by lazy { buildJsonModel(FAST_MODEL, ThinkingLevel.MINIMAL, essayGradeSchema) }

    // ===== خطة مذاكرة اليوم =====

    private val dailyPlanSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "headline" to Schema.string(description = "Short Arabic headline for today's plan, one line"),
                "tip" to Schema.string(description = "One short practical Arabic study tip for today"),
                "tasks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "subject" to Schema.string(description = "Arabic subject name, must be one of the subjects given"),
                            "topic" to Schema.string(description = "Specific Arabic topic or lesson title to study"),
                            "minutes" to Schema.integer(description = "Minutes for this task, between 20 and 90"),
                            "reason" to Schema.string(description = "Short Arabic reason why this task today"),
                        ),
                    ),
                    description = "Six to eight tasks that add up to roughly the daily goal",
                ),
            ),
        )
    }

    private val dailyPlanModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, dailyPlanSchema) }
    private val dailyPlanFastModel by lazy { buildJsonModel(FAST_MODEL, ThinkingLevel.MINIMAL, dailyPlanSchema) }

    // ===== أسئلة من صور صفحات الكتاب =====

    private val bookPagesQuizSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "type" to Schema.string(description = "mcq for a multiple-choice question, essay for an open written question"),
                            "question" to Schema.string(description = "Arabic question text taken from the attached pages"),
                            "page" to Schema.integer(description = "1-based page number the question came from"),
                            "options" to Schema.array(
                                items = Schema.string(),
                                description = "Exactly 4 short Arabic options for mcq; leave empty for essay",
                            ),
                            "correctIndex" to Schema.integer(description = "Zero-based correct option index for mcq, 0 for essay"),
                            "explanation" to Schema.string(description = "Short Arabic explanation for mcq"),
                            "keyPoints" to Schema.array(
                                items = Schema.string(),
                                description = "Arabic key points a full essay answer must mention",
                            ),
                            "modelAnswer" to Schema.string(description = "Short Arabic model answer for essay"),
                        ),
                    ),
                    description = "Questions written from the attached book page images",
                ),
            ),
        )
    }

    private val pagesQuizModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, bookPagesQuizSchema) }
    private val pagesQuizFastModel by lazy { buildJsonModel(FAST_MODEL, ThinkingLevel.MINIMAL, bookPagesQuizSchema) }

    private val primaryScheduleModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, scheduleSchema) }
    private val fastScheduleModel by lazy { buildJsonModel(FAST_MODEL, ThinkingLevel.MINIMAL, scheduleSchema) }

    private fun isNonFallbackAuthError(e: Exception): Boolean {
        val message = e.message.orEmpty().lowercase()
        return "app check" in message ||
            "attestation" in message ||
            Regex("\\b(?:401|403)\\b").containsMatchIn(message)
    }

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

    private fun prepareBitmapForAi(source: Bitmap, maxDimension: Int = MAX_IMAGE_DIMENSION): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDimension || source.width <= 0 || source.height <= 0) {
            return source
        }
        val scale = maxDimension.toFloat() / largest.toFloat()
        val newW = max(1, (source.width * scale).roundToInt())
        val newH = max(1, (source.height * scale).roundToInt())
        return runCatching { Bitmap.createScaledBitmap(source, newW, newH, true) }.getOrDefault(source)
    }

    private suspend fun <T> runWithFallback(
        firstModel: GenerativeModel,
        secondModel: GenerativeModel,
        firstTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        secondTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(firstTimeoutMs) { block(firstModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "First model timed out after ${firstTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isNonFallbackAuthError(e)) {
                Log.w(TAG, "First model hit non-fallback auth/AppCheck error: ${aiDiagnostic(e)}")
                throw e
            }
            if (!isTransientFailure(e)) {
                Log.w(TAG, "First model failed (non-transient), trying secondary: ${aiDiagnostic(e)}", e)
            } else {
                Log.w(TAG, "First model hit transient failure; falling back", e)
            }
        }
        return withTimeout(secondTimeoutMs) { block(secondModel) }
    }

    private suspend fun streamWithFallback(
        fastMode: Boolean,
        block: suspend (GenerativeModel, suspend (String) -> Unit) -> Unit,
        emitChunk: suspend (String) -> Unit,
    ) {
        val firstModel = if (fastMode) fastTutorModel else primaryTutorModel
        val secondModel = if (fastMode) primaryTutorModel else fastTutorModel
        val firstTimeout = if (fastMode) FAST_FIRST_TIMEOUT_MS else PRIMARY_TIMEOUT_MS
        val secondTimeout = if (fastMode) PRIMARY_TIMEOUT_MS else FALLBACK_TIMEOUT_MS
        var emittedAny = false
        var shouldFallback = false
        try {
            withTimeout(firstTimeout) {
                block(firstModel) { text ->
                    if (text.isNotBlank()) {
                        emittedAny = true
                    }
                    emitChunk(text)
                }
            }
            if (!emittedAny) {
                Log.w(TAG, "First stream completed with empty text; falling back to secondary model")
                shouldFallback = true
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (!emittedAny) {
                Log.w(TAG, "First stream timed out before first token (${firstTimeout}ms); falling back", e)
                shouldFallback = true
            } else {
                throw e
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!emittedAny && !isNonFallbackAuthError(e)) {
                Log.w(TAG, "First stream failed before first token; falling back: ${aiDiagnostic(e)}", e)
                shouldFallback = true
            } else {
                throw e
            }
        }
        if (shouldFallback) {
            currentCoroutineContext().ensureActive()
            withTimeout(secondTimeout) {
                block(secondModel) { text ->
                    if (text.isNotBlank()) emittedAny = true
                    emitChunk(text)
                }
            }
        }
    }

    fun streamChatReply(
        history: List<Content>,
        userMessage: String,
        studyMode: AiStudyMode = AiStudyMode.EXPLAIN,
        imageBitmap: Bitmap? = null,
        fastMode: Boolean = true,
    ): Flow<String> = flow {
        val enrichedPrompt = buildString {
            appendLine("[أسلوب الرد: ${studyMode.instructionAr}]")
            if (userMessage.isNotBlank()) {
                append(userMessage.trim())
            } else if (imageBitmap != null) {
                append("اقرأ السؤال أو المسألة الموجودة في الصورة واشرح حلها خطوة بخطوة باللغة العربية.")
            }
        }
        val safeHistory = normalizeChatHistory(history, MAX_HISTORY_TURNS)
        val safeBitmap = imageBitmap?.let { prepareBitmapForAi(it, MAX_CHAT_IMAGE_DIMENSION) }
        // أي صورة بتروح للموديل القوي بدقة 1280 متوازنة بين قراءة النص وسرعة الرد.
        val effectiveFastMode = if (safeBitmap != null) false else fastMode

        streamWithFallback(
            fastMode = effectiveFastMode,
            block = { model, onDelta ->
                val accumulated = StringBuilder()
                if (safeBitmap != null) {
                    val promptContent = content {
                        image(safeBitmap)
                        text(enrichedPrompt)
                    }
                    // لو فيه كلام سابق، بنكمل المحادثة بدل ما نبدأ من الصفر،
                    // عشان سؤال المتابعة بعد الصورة يفضل فاهم اللي قبله.
                    val stream = if (safeHistory.isEmpty()) {
                        model.generateContentStream(promptContent)
                    } else {
                        model.startChat(history = safeHistory).sendMessageStream(promptContent)
                    }
                    stream.collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            onDelta(accumulated.toString())
                        }
                    }
                } else if (safeHistory.isEmpty()) {
                    // Faster single-turn call when no history exists
                    model.generateContentStream(enrichedPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            onDelta(accumulated.toString())
                        }
                    }
                } else {
                    val chat = model.startChat(history = safeHistory)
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

    /**
     * Streams high-accuracy coding, math, and full-chapter task help for the "موقعي" preview.
     * Supports up to 3 in-memory screenshots plus indentation-preserving non-form chapter text.
     * Uses primary gemini-4-hydrogen (LOW) with split-timeout transient failover to gemini-3.5-flash-lite.
     */
    fun streamWebsiteTaskSolver(
        history: List<Content>,
        userMessage: String,
        taskMode: AiWebsiteTaskMode = AiWebsiteTaskMode.SOLVE_PROBLEM,
        pageTextSnippet: String? = null,
        detectedQuestions: List<String> = emptyList(),
        siteHost: String = "",
        detectedLanguage: String? = null,
        screenshots: List<Bitmap> = emptyList(),
        preferHighAccuracy: Boolean = true,
        formMapJson: String? = null,
    ): Flow<String> = flow {
        val safeText = pageTextSnippet?.trim().orEmpty().take(12_000)
        val safeQuestions = detectedQuestions.map { it.trim() }.filter { it.isNotEmpty() }.take(25)
        val safeImages = screenshots
            .filter { !it.isRecycled }
            .take(3)
            .map { prepareBitmapForAi(it, MAX_IMAGE_DIMENSION) }

        val safeFormMap = formMapJson?.trim().orEmpty().take(7000)
        val enrichedPrompt = buildString {
            appendLine("[الوضع: ${taskMode.labelAr} — ${taskMode.instructionAr}]")
            if (siteHost.isNotBlank()) {
                appendLine("[الموقع/المنصة: $siteHost]")
            }
            if (safeFormMap.isNotEmpty()) {
                appendLine("--- خريطة عناصر الإدخال في الصفحة (form map) — استخدمها لتعبئة الحل تلقائياً بدل النسخ واللصق ---")
                appendLine(safeFormMap)
                appendLine("--- نهاية خريطة العناصر ---")
                appendLine(ZK_IN_PAGE_ACTIONS_PROTOCOL)
            }
            if (!detectedLanguage.isNullOrBlank()) {
                appendLine("[لغة البرمجة المكتشفة: $detectedLanguage]")
            }
            if (safeQuestions.isNotEmpty()) {
                appendLine("--- الأسئلة/المهام المكتشفة تلقائياً (${safeQuestions.size}) — يجب حلها جميعاً بالترتيب وبدقة عالية ---")
                safeQuestions.forEachIndexed { idx, q ->
                    appendLine("${idx + 1}) ${q.take(500)}")
                }
                appendLine("--- نهاية قائمة الأسئلة ---")
            }
            if (safeText.isNotEmpty()) {
                appendLine("--- محتوى الفصل / الصفحة الكامل (بدون أي حقول إدخال أو بيانات خاصة) ---")
                appendLine(safeText)
                appendLine("--- نهاية المحتوى ---")
            }
            if (!preferHighAccuracy && safeImages.isEmpty()) {
                appendLine("[وضع السرعة الفائقة: أعطِ الإجابة النهائية والكود الكامل مباشرة لكل سؤال مرقّماً وبأقل حشو ممكن، مع سبب/خطوة واحدة مختصرة لكل إجابة.]")
            }
            if (userMessage.isNotBlank()) {
                append(userMessage.trim())
            } else if (safeQuestions.isNotEmpty()) {
                append("حل جميع الأسئلة المكتشفة تلقائياً (${safeQuestions.size}) بالترتيب الكامل وبدقة عالية مع مراجعة كل إجابة نهائية.")
            } else if (taskMode == AiWebsiteTaskMode.SOLVE_CHAPTER) {
                append("حل جميع الأسئلة والمهام في هذا الفصل بالترتيب وبدقة عالية وتحقق من كل إجابة.")
            } else if (taskMode == AiWebsiteTaskMode.DEBUG_CODE) {
                append("راجع الكود واكتشف كل الأخطاء وقدّم النسخة المصححة الكاملة مع الشرح وحالات الاختبار.")
            } else if (safeImages.isNotEmpty()) {
                append("اقرأ جميع المسائل/الأكواد في الصور المرفقة وحلها بدقة خطوة بخطوة.")
            }
        }

        val safeHistory = normalizeChatHistory(history, MAX_HISTORY_TURNS)
        val usePrimaryFirst = preferHighAccuracy || safeImages.isNotEmpty()
        val firstModel = if (usePrimaryFirst) primaryWebsiteSolverModel else fallbackWebsiteSolverModel
        val secondModel = if (usePrimaryFirst) fallbackWebsiteSolverModel else primaryWebsiteSolverModel
        val firstTimeout = if (usePrimaryFirst) 25_000L else 14_000L
        val secondTimeout = 35_000L

        var emittedAny = false
        var shouldFallback = false
        suspend fun runAttempt(model: GenerativeModel) {
            val accumulated = StringBuilder()
            val stream = if (safeImages.isNotEmpty()) {
                val promptContent = content {
                    safeImages.forEach { img -> image(img) }
                    text(enrichedPrompt)
                }
                if (safeHistory.isEmpty()) {
                    model.generateContentStream(promptContent)
                } else {
                    model.startChat(history = safeHistory).sendMessageStream(promptContent)
                }
            } else if (safeHistory.isEmpty()) {
                model.generateContentStream(enrichedPrompt)
            } else {
                model.startChat(history = safeHistory).sendMessageStream(enrichedPrompt)
            }
            stream.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    emittedAny = true
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
        }

        try {
            withTimeout(firstTimeout) { runAttempt(firstModel) }
            if (!emittedAny) {
                Log.w(TAG, "Website solver primary stream was empty; falling back")
                shouldFallback = true
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (!emittedAny) {
                Log.w(TAG, "Website solver primary timed out (${firstTimeout}ms); falling back", e)
                shouldFallback = true
            } else {
                throw e
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!emittedAny && !isNonFallbackAuthError(e) && isTransientFailure(e)) {
                Log.w(TAG, "Website solver hit transient error; falling back", e)
                shouldFallback = true
            } else {
                throw e
            }
        }

        if (shouldFallback) {
            currentCoroutineContext().ensureActive()
            withTimeout(secondTimeout) { runAttempt(secondModel) }
        }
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
        streamWithFallback(
            fastMode = true,
            block = { model, onDelta ->
                val accumulated = StringBuilder()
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
            val response = runWithFallback(
                firstModel = fastTutorModel,
                secondModel = primaryTutorModel,
                firstTimeoutMs = ADVICE_TIMEOUT_MS,
                secondTimeoutMs = PRIMARY_TIMEOUT_MS,
            ) { model ->
                model.generateContent(prompt)
            }
            val text = response.text?.trim().orEmpty()
            if (text.isBlank()) Result.failure(IllegalStateException("رد فارغ من النموذج")) else Result.success(text)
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
            val jsonString = runWithFallback(
                firstModel = fastFlashcardModel,
                secondModel = primaryFlashcardModel,
                firstTimeoutMs = FAST_JSON_TIMEOUT_MS,
                secondTimeoutMs = PRIMARY_TIMEOUT_MS,
            ) { model ->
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
            val jsonString = runWithFallback(
                firstModel = fastQuizModel,
                secondModel = primaryQuizModel,
                firstTimeoutMs = FAST_JSON_TIMEOUT_MS,
                secondTimeoutMs = PRIMARY_TIMEOUT_MS,
            ) { model ->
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
            Log.e(TAG, "Quiz generation failed: ${aiDiagnostic(e)}", e)
            Result.failure(IllegalStateException(aiDiagnostic(e), e))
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
            val jsonString = runWithFallback(
                firstModel = fastScheduleModel,
                secondModel = primaryScheduleModel,
                firstTimeoutMs = FAST_JSON_TIMEOUT_MS,
                secondTimeoutMs = PRIMARY_TIMEOUT_MS,
            ) { model ->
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

    /**
     * بيولّد أسئلة من كتاب في مكتبة بوتي: العدد اللي الطالب اختاره (20 أو 40)،
     * مخلوطة بين اختيار من متعدد ومقالي. بنقسّمها دفعات عشان النموذج ميتوهش في طلب واحد كبير.
     */
    suspend fun generateQuestionsFromBook(
        book: BookSource,
        questionCount: Int,
        difficulty: QuizDifficulty = QuizDifficulty.MEDIUM,
        includeEssay: Boolean = true,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Result<List<QuizQuestion>> {
        val total = questionCount.coerceIn(10, 40)
        val batchSize = 10
        val essayPerBatch = if (includeEssay) 2 else 0
        val mcqPerBatch = batchSize - essayPerBatch
        val batchCount = (total + batchSize - 1) / batchSize
        val collected = ArrayList<QuizQuestion>(total)
        var lastFailure: Throwable? = null
        for (batch in 0 until batchCount) {
            val wanted = minOf(batchSize, total - collected.size)
            val essaysWanted = minOf(essayPerBatch, wanted)
            val mcqWanted = wanted - essaysWanted
            val prompt = buildString {
                appendLine("أنت معلم بكالوريا خبير في وضع الامتحانات.")
                appendLine("اكتب $mcqWanted سؤال اختيار من متعدد و$essaysWanted سؤال مقالي (إجابة مفتوحة) من الكتاب التالي، بمستوى ${difficulty.promptLabel}.")
                appendLine("عنوان الكتاب: ${book.title}")
                if (book.category.isNotBlank()) appendLine("المادة: ${book.category}")
                if (book.section.isNotBlank()) appendLine("القسم: ${book.section}")
                if (book.description.isNotBlank()) appendLine("وصف الكتاب: ${book.description.take(700)}")
                appendLine("شروط:")
                appendLine("- كل الأسئلة بالعربي الفصيح، ومربوطة بمحتوى الكتاب نفسه مش بمواضيع عامة.")
                appendLine("- الاختيار من متعدد: 4 خيارات، خيار واحد صحيح بس، وشرح مختصر للإجابة.")
                appendLine("- المقالي: سؤال يطلب شرح أو تحليل أو مقارنة، مع 3 نقاط أساسية لازم تتواجد في الإجابة وإجابة نموذجية قصيرة.")
                appendLine("- دي الدفعة ${batch + 1} من $batchCount، فخلّي الأسئلة مختلفة ومتنوعة ومتتكررش.")
            }
            val jsonString = try {
                runWithFallback(
                    firstModel = fastBookQuizModel,
                    secondModel = primaryBookQuizModel,
                    firstTimeoutMs = FAST_JSON_TIMEOUT_MS,
                    secondTimeoutMs = PRIMARY_TIMEOUT_MS,
                ) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                    buffer.toString()
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Book quiz batch timed out", e)
                lastFailure = e
                continue
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Book quiz batch failed: ${aiDiagnostic(e)}", e)
                lastFailure = e
                continue
            }
            if (jsonString.isBlank()) {
                lastFailure = IllegalStateException("لم يُرجع النموذج أسئلة.")
                continue
            }
            try {
                val arr = JSONObject(jsonString).getJSONArray("questions")
                for (i in 0 until arr.length()) {
                    parseBookQuestion(arr.getJSONObject(i))?.let { collected.add(it) }
                }
            } catch (e: JSONException) {
                Log.e(TAG, "Book quiz batch returned bad JSON", e)
                lastFailure = e
            }
            onProgress(minOf(collected.size, total), total)
        }
        val unique = collected
            .distinctBy { it.question.trim().replace(" ", "").take(120) }
            .shuffled()
            .take(total)
        if (unique.isEmpty()) {
            val cause = lastFailure ?: IllegalStateException("تعذر توليد أسئلة من الكتاب.")
            return Result.failure(cause)
        }
        return Result.success(unique)
    }

    private fun parseBookQuestion(obj: JSONObject): QuizQuestion? {
        val text = obj.optString("question", "").trim()
        if (text.length < 8) return null
        val type = obj.optString("type", "mcq").trim().lowercase()
        val isEssay = type.startsWith("essay") || type.startsWith("مقال")
        if (isEssay) {
            val keyPoints = obj.optJSONArray("keyPoints")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it, "").trim() }.filter { it.isNotBlank() }.take(6)
            } ?: emptyList()
            return QuizQuestion(
                question = text,
                options = emptyList(),
                correctIndex = 0,
                explanation = "",
                format = "essay",
                keyPoints = keyPoints,
                modelAnswer = obj.optString("modelAnswer", "").trim().take(600),
                page = obj.optInt("page", 0).coerceAtLeast(0),
            )
        }
        val options = obj.optJSONArray("options")?.let { arr ->
            (0 until arr.length()).map { arr.optString(it, "").trim() }.filter { it.isNotBlank() }
        } ?: emptyList()
        if (options.size < 2) return null
        return QuizQuestion(
            question = text,
            options = options,
            correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, options.lastIndex),
            explanation = obj.optString("explanation", "").trim().take(500),
            format = "mcq",
            page = obj.optInt("page", 0).coerceAtLeast(0),
        )
    }

    /**
     * بيولّد أسئلة من صور صفحات الكتاب نفسه: الصفحات المختارة بتتبعت للنموذج
     * في طلب واحد، وكل سؤال بيرجّع رقم الصفحة اللي جه منها.
     */
    suspend fun generateQuestionsFromBookPages(
        book: BookSource,
        pages: List<Pair<Int, Bitmap>>,
        totalPages: Int,
        questionCount: Int,
        difficulty: QuizDifficulty = QuizDifficulty.MEDIUM,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Result<List<QuizQuestion>> {
        if (pages.isEmpty()) {
            return Result.failure(IllegalStateException("مفيش صفحات اتقرأت من الكتاب."))
        }
        val total = questionCount.coerceIn(10, 40)
        val essayTarget = (total * 0.2).roundToInt().coerceIn(2, (total / 2).coerceAtLeast(2))
        val collected = ArrayList<QuizQuestion>(total)
        var lastFailure: Throwable? = null
        var attempt = 0
        while (collected.size < total && attempt < 2) {
            val missing = total - collected.size
            val essayWanted = if (attempt == 0) {
                essayTarget.coerceAtMost(missing)
            } else {
                (missing * 0.2).roundToInt().coerceIn(1, missing)
            }
            val mcqWanted = (missing - essayWanted).coerceAtLeast(0)
            val alreadyAsked = collected.map { it.question }
            val prompt = buildString {
                appendLine("أنت معلم بكالوريا خبير.")
                appendLine(
                    "معاك صور صفحات من كتاب «${book.title}»" +
                        (if (book.category.isNotBlank()) " (مادة ${book.category})" else "") +
                        (if (book.section.isNotBlank()) " - ${book.section}" else "") +
                        "، والكتاب كله $totalPages صفحة.",
                )
                appendLine("اقرا النص اللي في الصور المرفقة بس، واكتب $missing سؤال من محتواها الحقيقي.")
                appendLine("الصفحات المرفقة أرقامها: ${pages.joinToString("، ") { it.first.toString() }}.")
                appendLine("التوزيع المطلوب: $mcqWanted سؤال اختيار من متعدد و$essayWanted سؤال مقالي.")
                appendLine("شروط:")
                appendLine("- كل سؤال لازم يكون من نص مقروء في الصور، وممنوع تأليف محتوى مش موجود فيها.")
                appendLine("- سجّل رقم الصفحة اللي السؤال جه منها في الحقل page، بنفس أرقام الصفحات اللي فوق.")
                appendLine("- لو صفحة مفيهاش نص مقروء (رسومات أو صور بس)، متاخدش منها أسئلة.")
                appendLine("- لو النص المقروء مش كافي للعدد المطلوب، ارجّع أقل عدد ممكن بدون اختراع.")
                appendLine("- مستوى الصعوبة: ${difficulty.promptLabel}.")
                appendLine("- كل الأسئلة بالعربي الفصيح. الاختيار من متعدد: 4 خيارات وشرح مختصر. المقالي: 3 نقاط أساسية وإجابة نموذجية قصيرة.")
                if (alreadyAsked.isNotEmpty()) {
                    appendLine("- دي أسئلة اتكتبت خلاص، متكررهاش:")
                    alreadyAsked.take(20).forEach { appendLine("• $it") }
                }
            }
            val jsonString = try {
                runWithFallback(
                    firstModel = pagesQuizModel,
                    secondModel = pagesQuizFastModel,
                    firstTimeoutMs = PAGES_TIMEOUT_MS,
                    secondTimeoutMs = PAGES_TIMEOUT_MS,
                ) { model ->
                    val request = content {
                        text(prompt)
                        pages.forEach { (pageNumber, bitmap) ->
                            text("صفحة $pageNumber:")
                            image(bitmap)
                        }
                    }
                    model.generateContent(request).text.orEmpty()
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Page quiz generation timed out", e)
                lastFailure = e
                break
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Page quiz generation failed: ${aiDiagnostic(e)}", e)
                lastFailure = e
                break
            }
            if (jsonString.isBlank()) {
                lastFailure = IllegalStateException("لم يُرجع النموذج أسئلة.")
                break
            }
            try {
                val arr = JSONObject(jsonString).getJSONArray("questions")
                for (i in 0 until arr.length()) {
                    parseBookQuestion(arr.getJSONObject(i))?.let { collected.add(it) }
                }
            } catch (e: JSONException) {
                Log.e(TAG, "Page quiz returned bad JSON", e)
                lastFailure = e
                break
            }
            attempt += 1
            onProgress(minOf(collected.size, total), total)
        }
        val unique = collected
            .distinctBy { it.question.trim().replace(" ", "").take(120) }
            .take(total)
        if (unique.isEmpty()) {
            return Result.failure(lastFailure ?: IllegalStateException("تعذر توليد أسئلة من صفحات الكتاب."))
        }
        return Result.success(unique)
    }

    /**
     * خطة مذاكرة لليوم من منهجه الحقيقي: مواده، متراكمه، وآخر 7 أيام من مذاكرته.
     * مفيش اختراع لعدد أيام متبقي لو الطالب محدّدش تاريخ الامتحان.
     */
    suspend fun generateDailyPlan(
        track: String,
        subjects: List<String>,
        examDaysLeft: Long?,
        pendingLessons: List<BacklogLesson>,
        lastSevenDaysMinutes: List<Pair<Long, Long>>,
        dailyGoalMinutes: Long,
    ): Result<DailyPlan> {
        return try {
            val subjectList = subjects.filter { it.isNotBlank() }.distinct().take(12)
            if (subjectList.isEmpty()) {
                return Result.failure(IllegalStateException("مفيش مواد معروفة عشان نبني عليها خطة."))
            }
            val studiedTotal = lastSevenDaysMinutes.sumOf { it.second }
            val studiedDays = lastSevenDaysMinutes.count { it.second > 0L }
            val prompt = buildString {
                appendLine("أنت مخطط مذاكرة لطالب بكالوريا. اكتب خطة مذاكرة ليوم واحد بس، واقعية وقابلة للتنفيذ.")
                appendLine("الشعبة: ${track.ifBlank { "غير محددة" }}.")
                appendLine("المواد المتاحة: ${subjectList.joinToString("، ")}.")
                appendLine("هدف الطالب اليومي: $dailyGoalMinutes دقيقة تقريباً.")
                if (examDaysLeft != null) {
                    appendLine("باقي $examDaysLeft يوم على الامتحان.")
                } else {
                    appendLine("الطالب لسه محددش تاريخ الامتحان، فمتبنيش الخطة على عدد أيام متبقي.")
                }
                appendLine("آخر 7 أيام: ذاكر $studiedDays يوم بإجمالي $studiedTotal دقيقة.")
                if (pendingLessons.isNotEmpty()) {
                    appendLine("دروسه المتراكمة (الأهم الأول):")
                    pendingLessons.take(10).forEach { lesson ->
                        appendLine("- ${lesson.subject}: ${lesson.title} (أولوية ${lesson.priorityEnum.labelAr})")
                    }
                }
                appendLine("شروط:")
                appendLine("- من 6 لـ 8 مهام، ومجموع دقايقها قريب من هدفه اليومي.")
                appendLine("- كل مهمة بمادة من المواد اللي فوق، وموضوع محدد مش كلام عام.")
                appendLine("- لو فيه متراكم، ابدأ بيه؛ ولو مذاكرته ضعيفة في مادة الأسبوع اللي فات، إدّيها وزن أكبر.")
                appendLine("- سطر واحد لكل مهمة يوضح ليه النهاردة.")
                appendLine("- كله بالعربي الفصيح والمختصر.")
            }
            val jsonString = runWithFallback(
                firstModel = dailyPlanModel,
                secondModel = dailyPlanFastModel,
                firstTimeoutMs = PRIMARY_TIMEOUT_MS,
                secondTimeoutMs = FAST_JSON_TIMEOUT_MS,
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("لم يُرجع النموذج خطة."))
            }
            val root = JSONObject(jsonString)
            val tasksArray = root.optJSONArray("tasks") ?: return Result.failure(IllegalStateException("الخطة رجعت فاضية."))
            val tasks = buildList {
                for (i in 0 until tasksArray.length()) {
                    val obj = tasksArray.optJSONObject(i) ?: continue
                    val subject = obj.optString("subject", "").trim().take(60)
                    val topic = obj.optString("topic", "").trim().take(160)
                    if (subject.isBlank() || topic.isBlank()) continue
                    add(
                        DailyPlanTask(
                            subject = subject,
                            topic = topic,
                            minutes = obj.optInt("minutes", 30).coerceIn(15, 120).toLong(),
                            reason = obj.optString("reason", "").trim().take(200),
                        ),
                    )
                }
            }.take(10)
            if (tasks.isEmpty()) {
                return Result.failure(IllegalStateException("الخطة رجعت من غير مهام صالحة."))
            }
            Result.success(
                DailyPlan(
                    epochDay = 0L,
                    headline = root.optString("headline", "خطة النهاردة").trim().take(200),
                    tip = root.optString("tip", "").trim().take(400),
                    tasks = tasks,
                ),
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Daily plan generation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Daily plan generation failed: ${aiDiagnostic(e)}", e)
            Result.failure(IllegalStateException(aiDiagnostic(e), e))
        }
    }

    private fun extractCleanJsonObject(raw: String): JSONObject {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return try {
            JSONObject(trimmed)
        } catch (_: JSONException) {
            val start = trimmed.indexOf('{')
            val end = trimmed.lastIndexOf('}')
            if (start >= 0 && end > start) {
                JSONObject(trimmed.substring(start, end + 1))
            } else {
                throw JSONException("Invalid JSON envelope")
            }
        }
    }

    private fun decodeBase64ToBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val clean = base64.substringAfter("base64,", base64)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { prepareBitmapForAi(it, MAX_CHAT_IMAGE_DIMENSION) }
        }.getOrNull()
    }

    /** بيصحّح إجابة سؤال مقالي (نص أو صورة خط يد) ويحدد الدرجة من 10 والنقاط اللي ناقصة. */
    suspend fun gradeEssayAnswer(
        question: String,
        keyPoints: List<String>,
        modelAnswer: String,
        studentAnswer: String,
        studentImageBase64: String = "",
    ): Result<EssayGrade> {
        val decodedImage = decodeBase64ToBitmap(studentImageBase64)
        if (studentAnswer.isBlank() && decodedImage == null) {
            return Result.success(
                EssayGrade(
                    score = 0,
                    verdict = "مفيش إجابة، السؤال فاضي.",
                    modelAnswer = modelAnswer,
                ),
            )
        }
        return try {
            val promptText = buildString {
                appendLine("أنت مصحّح امتحان بكالوريا، وصحّح إجابة الطالب على السؤال المقالي التالي بإنصاف ووضوح.")
                appendLine("السؤال: $question")
                if (keyPoints.isNotEmpty()) {
                    appendLine("نقاط لازم تتواجد في الإجابة الكاملة: ${keyPoints.joinToString(" | ")}")
                }
                if (modelAnswer.isNotBlank()) appendLine("إجابة نموذجية مختصرة: ${modelAnswer.take(600)}")
                if (studentAnswer.isNotBlank()) {
                    appendLine("إجابة الطالب المكتوبة: ${studentAnswer.take(2000)}")
                }
                if (decodedImage != null) {
                    appendLine("مرفق صورة إجابة الطالب بخط اليد — اقرأها بدقة وصحّح محتواها.")
                }
                appendLine("إدّي درجة من 0 لـ 10، وحكم في جملة واحدة بالعربي، والنقاط اللي ناقصة في إجابته، وإجابة نموذجية قصيرة.")
                appendLine("لو الإجابة بعيدة عن السؤال أو غير واضحة تماماً، وضّح السبب بإنصاف.")
            }
            val requestContent = content {
                if (decodedImage != null) image(decodedImage)
                text(promptText)
            }
            val jsonString = runWithFallback(
                firstModel = fastEssayGradeModel,
                secondModel = essayGradeModel,
                firstTimeoutMs = if (decodedImage != null) 20_000L else FAST_JSON_TIMEOUT_MS,
                secondTimeoutMs = if (decodedImage != null) 24_000L else PRIMARY_TIMEOUT_MS,
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(requestContent).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("لم يُرجع النموذج تصحيحاً."))
            }
            val root = extractCleanJsonObject(jsonString)
            val missing = root.optJSONArray("missing")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it, "").trim() }.filter { it.isNotBlank() }.take(6)
            } ?: emptyList()
            Result.success(
                EssayGrade(
                    score = root.optInt("score", 0).coerceIn(0, 10),
                    maxScore = 10,
                    verdict = root.optString("verdict", "").trim().take(400),
                    missing = missing,
                    modelAnswer = root.optString("modelAnswer", modelAnswer).trim().take(600),
                ),
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Essay grading timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Essay grading failed: ${aiDiagnostic(e)}", e)
            Result.failure(IllegalStateException(aiDiagnostic(e), e))
        }
    }

    /**
     * يبني امتحان كامل (اختياري + مقالي) بالذكاء الاصطناعي من ملف PDF أو صورة أو نص خام أو موضوع فقط.
     * يدعم الوضع السريع ⚡ (gemini-3.5-flash-lite أولاً) والوضع الدقيق 🎯 (gemini-4-hydrogen أولاً) مع بث حي لعدد الأسئلة.
     */
    suspend fun generateExamFromFile(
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
        onProgress: (generatedSoFar: Int, totalRequested: Int, statusText: String) -> Unit = { _, _, _ -> },
    ): Result<List<ExamQuestion>> {
        val safeMcq = mcqCount.coerceIn(0, 25)
        val safeEssay = essayCount.coerceIn(0, 15)
        val totalRequested = safeMcq + safeEssay
        if (totalRequested == 0) {
            return Result.failure(IllegalArgumentException("حدد عدد الأسئلة (اختياري أو مقالي) أولاً."))
        }
        onProgress(0, totalRequested, "جارٍ تجهيز المحتوى والاتصال بالذكاء الاصطناعي…")
        val preparedBitmap = bitmap?.let { prepareBitmapForAi(it) }
        val hasAttachment = (fileBytes != null && fileBytes.isNotEmpty() && mimeType.isNotBlank()) || preparedBitmap != null
        val questionMarkerRegex = Regex("\"question\"\\s*:")

        val requestContent = content {
            if (fileBytes != null && fileBytes.isNotEmpty() && mimeType.isNotBlank()) {
                inlineData(fileBytes, mimeType)
            }
            if (preparedBitmap != null) {
                image(preparedBitmap)
            }
            text(
                buildString {
                    appendLine("أنت خبير وضع امتحانات للثانوية العامة والبكالوريا المصرية.")
                    appendLine("المادة: ${subject.ifBlank { "عام" }}")
                    if (examTitle.isNotBlank()) appendLine("عنوان الامتحان: $examTitle")
                    if (topicHint.isNotBlank()) appendLine("الدرس / المحور المستهدف: ${topicHint.take(400)}")
                    appendLine("مستوى الصعوبة: ${difficulty.labelAr} (${difficulty.promptLabel}).")
                    appendLine("اكتب بسرعة ودقة وبأسلوب عربي واضح ومباشر بدون مقدمات أو حشو:")
                    appendLine("- أسئلة اختيار من متعدد (type=mcq): $safeMcq")
                    appendLine("- أسئلة مقالية (type=essay): $safeEssay")
                    appendLine("القواعد:")
                    appendLine("1. لكل سؤال mcq: 4 اختيارات قصيرة ومتميزة في options، correctIndex من 0 إلى 3، explanation في جملة واحدة.")
                    appendLine("2. لكل سؤال essay: options فارغة []، modelAnswer مختصرة واضحة، و2 إلى 4 keyPoints قصيرة للتصحيح.")
                    if (hasAttachment || textContent.isNotBlank()) {
                        appendLine("3. التزم تماماً بمحتوى الملف أو النص المرفق.")
                    } else {
                        appendLine("3. ابتكر أسئلة امتحانية أصلية ومتنوعة تغطي الموضوع والمادة المطلوبين بدقة منهج البكالوريا المصرية.")
                    }
                    if (textContent.isNotBlank()) {
                        appendLine("\n--- المحتوى المرجعي ---")
                        appendLine(textContent.take(18_000))
                    }
                },
            )
        }

        val firstModel = if (fastMode) fastBookQuizModel else primaryBookQuizModel
        val secondModel = if (fastMode) primaryBookQuizModel else fastBookQuizModel
        val firstTimeoutMs = when {
            fastMode && hasAttachment -> 30_000L
            fastMode -> 18_000L
            hasAttachment -> 32_000L
            else -> 24_000L
        }
        val secondTimeoutMs = if (hasAttachment) 28_000L else 24_000L

        suspend fun streamQuestions(model: GenerativeModel, label: String): String {
            onProgress(0, totalRequested, label)
            val buffer = StringBuilder()
            var lastCount = -1
            model.generateContentStream(requestContent).collect { chunk ->
                val piece = chunk.text.orEmpty()
                if (piece.isNotEmpty()) {
                    buffer.append(piece)
                    val found = questionMarkerRegex.findAll(buffer).count().coerceAtMost(totalRequested)
                    if (found != lastCount) {
                        lastCount = found
                        val msg = if (found == 0) {
                            label
                        } else {
                            "تم تجهيز $found من $totalRequested سؤال…"
                        }
                        onProgress(found, totalRequested, msg)
                    }
                }
            }
            return buffer.toString()
        }

        return try {
            val jsonString = try {
                withTimeout(firstTimeoutMs) {
                    val label = if (fastMode) "توليد سريع ⚡ جارٍ صياغة الأسئلة…" else "وضع الدقة 🎯 جارٍ تحليل المحتوى وصياغة الأسئلة…"
                    streamQuestions(firstModel, label)
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "First exam model timed out after ${firstTimeoutMs}ms; falling back", e)
                withTimeout(secondTimeoutMs) {
                    streamQuestions(secondModel, "تحويل تلقائي للنموذج البديل لإكمال الأسئلة…")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isNonFallbackAuthError(e)) throw e
                Log.w(TAG, "First exam model failed; falling back: ${aiDiagnostic(e)}", e)
                withTimeout(secondTimeoutMs) {
                    streamQuestions(secondModel, "تحويل تلقائي للنموذج البديل لإكمال الأسئلة…")
                }
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("لم يُرجع الذكاء الاصطناعي أي أسئلة."))
            }
            onProgress(totalRequested, totalRequested, "جارٍ مراجعة التنسيق وترتيب الأسئلة…")
            val root = try {
                extractCleanJsonObject(jsonString)
            } catch (parseErr: Exception) {
                Log.w(TAG, "Malformed JSON from first exam model; retrying with secondary", parseErr)
                val retryJson = withTimeout(secondTimeoutMs) {
                    streamQuestions(secondModel, "إعادة تنسيق الأسئلة بالنموذج البديل…")
                }
                extractCleanJsonObject(retryJson)
            }
            val arr = root.optJSONArray("questions")
                ?: return Result.failure(IllegalStateException("تنسيق الأسئلة غير صالح، أعد المحاولة."))
            val parsed = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val qText = obj.optString("question", "").trim()
                    if (qText.isBlank()) continue
                    val isEssay = obj.optString("type", "mcq").equals("essay", ignoreCase = true)
                    val opts = obj.optJSONArray("options")?.let { oArr ->
                        (0 until oArr.length()).map { oArr.optString(it, "").trim() }.filter { it.isNotBlank() }.take(4)
                    }.orEmpty()
                    val kps = obj.optJSONArray("keyPoints")?.let { kArr ->
                        (0 until kArr.length()).map { kArr.optString(it, "").trim() }.filter { it.isNotBlank() }.take(6)
                    }.orEmpty()
                    if (!isEssay && opts.size < 2) continue
                    add(
                        ExamQuestion(
                            id = "ai_${i + 1}",
                            type = if (isEssay) ExamQuestionType.ESSAY.key else ExamQuestionType.MCQ.key,
                            question = qText.take(1200),
                            options = if (isEssay) emptyList() else opts,
                            correctIndex = if (isEssay) 0 else obj.optInt("correctIndex", 0).coerceIn(0, (opts.size - 1).coerceAtLeast(0)),
                            explanation = obj.optString("explanation", "").trim().take(600),
                            modelAnswer = obj.optString("modelAnswer", "").trim().take(1200),
                            keyPoints = kps,
                            points = if (isEssay) 4 else 1,
                        ),
                    )
                }
            }
            if (parsed.isEmpty()) {
                Result.failure(IllegalStateException("تعذر استخراج أسئلة، جرّب موضوعاً أوضح أو ملفاً مختلفاً."))
            } else {
                Result.success(parsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI exam generation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI exam generation failed: ${aiDiagnostic(e)}", e)
            Result.failure(IllegalStateException(aiDiagnostic(e), e))
        }
    }

    /**
     * Streams a real-time Arabic technical support reply via Firebase AI Logic.
     * Emits cumulative text chunks; caller strips [[ESCALATE_TO_HUMAN]] to show the human handoff CTA.
     */
    fun streamSupportReply(
        history: List<Content>,
        userMessage: String,
    ): Flow<String> = flow {
        val normalizedHistory = normalizeChatHistory(history)
        val firstModel = fastSupportModel
        val secondModel = primarySupportModel
        var emittedAny = false
        var shouldFallback = false
        try {
            withTimeout(FAST_FIRST_TIMEOUT_MS) {
                val chat = firstModel.startChat(history = normalizedHistory)
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        emittedAny = true
                        emit(piece)
                    }
                }
            }
            if (!emittedAny) {
                Log.w(TAG, "Fast support model returned empty response; retrying with primary")
                shouldFallback = true
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            if (emittedAny) throw e
            Log.w(TAG, "Fast support model timed out; retrying with primary", e)
            shouldFallback = true
        } catch (e: Exception) {
            if (emittedAny || isNonFallbackAuthError(e)) throw e
            Log.w(TAG, "Fast support model failed; retrying with primary: ${aiDiagnostic(e)}", e)
            shouldFallback = true
        }
        if (shouldFallback) {
            currentCoroutineContext().ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = secondModel.startChat(history = normalizedHistory)
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) emit(piece)
                }
            }
        }
    }

    /** Summarizes the AI support chat in 2-3 crisp Arabic sentences for the human admin inbox. */
    suspend fun summarizeSupportConversation(
        transcript: List<Pair<String, String>>,
    ): String {
        if (transcript.isEmpty()) return ""
        val formatted = transcript.takeLast(10).joinToString("\n") { (role, text) ->
            val label = if (role == "AI") "المساعد الذكي" else "الطالب"
            "$label: ${text.take(400)}"
        }
        val prompt =
            "لخّص مشكلة الطالب التالية في جملتين أو ثلاث جمل عربية واضحة ومختصرة جداً لفريق الدعم البشري " +
                "(اذكر المشكلة والخطوات التي جُربت إن وجدت، بدون رموز ** أو مقدمات):\n$formatted"
        return runCatching {
            runWithFallback(
                firstModel = fastSupportModel,
                secondModel = primarySupportModel,
                firstTimeoutMs = ADVICE_TIMEOUT_MS,
                secondTimeoutMs = PRIMARY_TIMEOUT_MS,
            ) { model ->
                model.generateContent(prompt).text.orEmpty().trim()
            }.replace("**", "").take(1000)
        }.getOrElse {
            transcript.lastOrNull { it.first != "AI" }?.second?.take(300).orEmpty()
        }
    }
}
