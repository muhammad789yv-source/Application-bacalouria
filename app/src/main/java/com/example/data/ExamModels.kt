package com.example.data

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExamAccessStatus(val labelAr: String) {
    OPEN("مفتوح"),
    CLOSED("مغلق"),
    NOT_STARTED("لم يبدأ بعد"),
    ENDED("انتهى"),
}

enum class ExamQuestionType(val key: String, val labelAr: String) {
    MCQ("MCQ", "اختياري"),
    ESSAY("ESSAY", "مقالي");

    companion object {
        fun fromKey(raw: String?): ExamQuestionType =
            if (raw.equals("ESSAY", ignoreCase = true)) ESSAY else MCQ
    }
}

enum class ExamKind(val key: String, val labelAr: String) {
    MIXED("MIXED", "مختلط"),
    MCQ_ONLY("MCQ_ONLY", "اختياري فقط"),
    ESSAY_ONLY("ESSAY_ONLY", "مقالي فقط");

    companion object {
        fun fromKey(raw: String?): ExamKind = when (raw?.uppercase()) {
            "MCQ_ONLY" -> MCQ_ONLY
            "ESSAY_ONLY" -> ESSAY_ONLY
            else -> MIXED
        }
    }
}

enum class ExamGradingStatus(val key: String, val labelAr: String) {
    AUTO_GRADED("AUTO_GRADED", "مصحّح تلقائياً"),
    PENDING_REVIEW("PENDING_REVIEW", "بانتظار التصحيح"),
    AI_GRADED("AI_GRADED", "مصحّح بالذكاء الاصطناعي"),
    MANUAL_GRADED("MANUAL_GRADED", "مصحّح يدوياً");

    companion object {
        fun fromKey(raw: String?): ExamGradingStatus = when (raw?.uppercase()) {
            "PENDING_REVIEW" -> PENDING_REVIEW
            "AI_GRADED" -> AI_GRADED
            "MANUAL_GRADED" -> MANUAL_GRADED
            else -> AUTO_GRADED
        }
    }
}

enum class HonorRollMode(val key: String, val labelAr: String) {
    AUTO("AUTO", "تلقائي من النتائج"),
    MANUAL("MANUAL", "معدّل يدوياً");

    companion object {
        fun fromKey(raw: String?): HonorRollMode =
            if (raw.equals("MANUAL", ignoreCase = true)) MANUAL else AUTO
    }
}

data class HonorRollEntry(
    val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val studentTrack: String = "",
    val score: Int = 0,
    val maxScore: Int = 100,
    val percentage: Int = 0,
    val rank: Int = 1,
    val badge: String = "",
    val note: String = "",
    val elapsedSeconds: Int = 0,
    val manual: Boolean = false,
)

data class ExamQuestion(
    val id: String = "",
    val type: String = ExamQuestionType.MCQ.key,
    val question: String = "",
    val imageBase64: String = "",
    val imageUrl: String = "",
    val options: List<String> = emptyList(),
    val optionImages: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val explanation: String = "",
    val modelAnswer: String = "",
    val keyPoints: List<String> = emptyList(),
    val points: Int = 1,
) {
    val typeEnum: ExamQuestionType get() = ExamQuestionType.fromKey(type)
    val isEssay: Boolean get() = typeEnum == ExamQuestionType.ESSAY
}

data class Exam(
    val id: String = "",
    val title: String = "",
    val subject: String = "",
    val description: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val unitId: String = "",
    val timeLimitMinutes: Int = 20,
    val passingPercent: Int = 50,
    val allowRetake: Boolean = true,
    val maxAttempts: Int = 0, // 0 = unlimited (when allowRetake=true), 1 = single attempt only, N = exact max
    val shuffleQuestions: Boolean = false,
    val shuffleOptions: Boolean = false,
    val showAnswersAfterSubmit: Boolean = true,
    val published: Boolean = true,
    val isClosed: Boolean = false,
    val accessCode: String = "",
    val startsAtMs: Long = 0L,
    val endsAtMs: Long = 0L,
    val coverBase64: String = "",
    val kind: String = ExamKind.MIXED.key,
    val questions: List<ExamQuestion> = emptyList(),
    val totalPoints: Int = 0,
    val createdBy: String = "",
    val createdByName: String = "",
    val honorRollEnabled: Boolean = true,
    val honorRollTitle: String = "",
    val honorRollNote: String = "",
    val honorRollMode: String = HonorRollMode.AUTO.key,
    val honorRollEntries: List<HonorRollEntry> = emptyList(),
    val honorRollUpdatedAtMs: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val kindEnum: ExamKind get() = ExamKind.fromKey(kind)
    val honorRollModeEnum: HonorRollMode get() = HonorRollMode.fromKey(honorRollMode)
    val mcqCount: Int get() = questions.count { !it.isEssay }
    val essayCount: Int get() = questions.count { it.isEssay }
    val hasEssay: Boolean get() = essayCount > 0
    val requiresAccessCode: Boolean get() = accessCode.isNotBlank()
    val hasScheduleWindow: Boolean get() = startsAtMs > 0L || endsAtMs > 0L

    /** Effective max attempts: explicit maxAttempts (>0), else 1 if !allowRetake, else 0 (unlimited). */
    val effectiveMaxAttempts: Int
        get() = when {
            maxAttempts > 0 -> maxAttempts
            !allowRetake -> 1
            else -> 0
        }

    val isSingleAttemptOnly: Boolean get() = effectiveMaxAttempts == 1

    fun remainingAttempts(usedCount: Int): Int? =
        if (effectiveMaxAttempts <= 0) null else (effectiveMaxAttempts - usedCount.coerceAtLeast(0)).coerceAtLeast(0)

    fun isExhausted(usedCount: Int): Boolean =
        effectiveMaxAttempts > 0 && usedCount >= effectiveMaxAttempts

    fun attemptsBadgeLabel(usedCount: Int): String = when {
        effectiveMaxAttempts == 1 && usedCount >= 1 -> "محاولة واحدة • تم التأدية ✓"
        effectiveMaxAttempts == 1 -> "محاولة واحدة فقط"
        effectiveMaxAttempts > 1 && usedCount >= effectiveMaxAttempts -> "انتهت المحاولات ($usedCount/$effectiveMaxAttempts)"
        effectiveMaxAttempts > 1 && usedCount > 0 -> "متبقي ${effectiveMaxAttempts - usedCount} من $effectiveMaxAttempts"
        effectiveMaxAttempts > 1 -> "$effectiveMaxAttempts محاولات"
        usedCount > 0 -> "محاولات مفتوحة ($usedCount)"
        else -> "محاولات مفتوحة"
    }

    fun accessStatus(nowMs: Long = System.currentTimeMillis()): ExamAccessStatus = when {
        isClosed -> ExamAccessStatus.CLOSED
        startsAtMs > 0L && nowMs < startsAtMs -> ExamAccessStatus.NOT_STARTED
        endsAtMs > 0L && nowMs >= endsAtMs -> ExamAccessStatus.ENDED
        else -> ExamAccessStatus.OPEN
    }

    fun matchesAccessCode(raw: String): Boolean =
        accessCode.isBlank() || raw.trim().equals(accessCode.trim(), ignoreCase = true)
}

fun formatExamDateTime(epochMs: Long): String {
    if (epochMs <= 0L) return "غير محدد"
    val fmt = SimpleDateFormat("yyyy/MM/dd • hh:mm a", Locale("ar"))
    return fmt.format(Date(epochMs))
}

data class ExamAnswer(
    val questionId: String = "",
    val questionText: String = "",
    val questionImageBase64: String = "",
    val type: String = ExamQuestionType.MCQ.key,
    val selectedOption: Int = -1,
    val correctOption: Int = -1,
    val essayText: String = "",
    val essayImageBase64: String = "",
    val modelAnswer: String = "",
    val keyPoints: List<String> = emptyList(),
    val maxPoints: Int = 1,
    val earnedPoints: Int = 0,
    val feedback: String = "",
    val gradedBy: String = "AUTO", // AUTO, PENDING, AI, MANUAL
) {
    val isEssay: Boolean get() = ExamQuestionType.fromKey(type) == ExamQuestionType.ESSAY
}

data class ExamSubmission(
    val id: String = "",
    val examId: String = "",
    val examTitle: String = "",
    val subject: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val userId: String = "",
    val userName: String = "",
    val studentTrack: String = "",
    val answers: List<ExamAnswer> = emptyList(),
    val mcqScore: Int = 0,
    val mcqMax: Int = 0,
    val essayScore: Int = 0,
    val essayMax: Int = 0,
    val totalScore: Int = 0,
    val maxScore: Int = 0,
    val percentage: Int = 0,
    val gradingStatus: String = ExamGradingStatus.AUTO_GRADED.key,
    val overallFeedback: String = "",
    val elapsedSeconds: Int = 0,
    val leaveCount: Int = 0,
    val submittedAt: Timestamp? = null,
    val gradedAt: Timestamp? = null,
) {
    val statusEnum: ExamGradingStatus get() = ExamGradingStatus.fromKey(gradingStatus)
}

data class StudentExamResult(
    val id: String = "",
    val examId: String = "",
    val examTitle: String = "",
    val subject: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val userId: String = "",
    val mcqScore: Int = 0,
    val mcqMax: Int = 0,
    val essayScore: Int = 0,
    val essayMax: Int = 0,
    val totalScore: Int = 0,
    val maxScore: Int = 0,
    val percentage: Int = 0,
    val gradingStatus: String = ExamGradingStatus.AUTO_GRADED.key,
    val overallFeedback: String = "",
    val elapsedSeconds: Int = 0,
    val submittedAt: Timestamp? = null,
    val gradedAt: Timestamp? = null,
) {
    val statusEnum: ExamGradingStatus get() = ExamGradingStatus.fromKey(gradingStatus)
}

fun inferExamKind(questions: List<ExamQuestion>): String {
    val hasMcq = questions.any { !it.isEssay }
    val hasEssay = questions.any { it.isEssay }
    return when {
        hasMcq && hasEssay -> ExamKind.MIXED.key
        hasEssay -> ExamKind.ESSAY_ONLY.key
        else -> ExamKind.MCQ_ONLY.key
    }
}

fun defaultBadgeForRank(rank: Int, percentage: Int, isFastest: Boolean = false): String = when {
    rank == 1 && percentage >= 100 -> "🏆 بطل الامتحان • درجة نهائية"
    rank == 1 -> "🥇 المركز الأول"
    rank == 2 -> "🥈 المركز الثاني"
    rank == 3 -> "🥉 المركز الثالث"
    percentage >= 100 -> "💯 الدرجة النهائية"
    isFastest -> "⚡ أسرع حل متميز"
    percentage >= 90 -> "⭐ امتياز مع مرتبة الشرف"
    else -> "🎖️ من المتفوقين"
}

/**
 * Generates a clean, deduplicated Top-N Honor Roll from real exam submissions,
 * keeping each student's best attempt (highest %, highest score, fastest time).
 */
fun buildAutoHonorRoll(
    submissions: List<ExamSubmission>,
    maxCount: Int = 10,
): List<HonorRollEntry> {
    if (submissions.isEmpty()) return emptyList()
    val bestByStudent = submissions
        .filter { it.maxScore > 0 && (it.userId.isNotBlank() || it.userName.isNotBlank()) }
        .groupBy { it.userId.ifBlank { it.userName.trim().lowercase() } }
        .values
        .mapNotNull { attempts ->
            attempts.maxWithOrNull(
                compareBy<ExamSubmission>(
                    { if (it.statusEnum == ExamGradingStatus.PENDING_REVIEW) 0 else 1 },
                    { it.percentage },
                    { it.totalScore },
                    { -(it.elapsedSeconds.takeIf { s -> s > 0 } ?: Int.MAX_VALUE) },
                    { -(it.submittedAt?.seconds ?: Long.MAX_VALUE) },
                ),
            )
        }
        .sortedWith(
            compareByDescending<ExamSubmission> { it.percentage }
                .thenByDescending { it.totalScore }
                .thenBy { it.elapsedSeconds.takeIf { s -> s > 0 } ?: Int.MAX_VALUE }
                .thenBy { it.submittedAt?.seconds ?: Long.MAX_VALUE },
        )
        .take(maxCount.coerceIn(1, 30))

    val fastestUid = bestByStudent
        .filter { it.percentage >= 70 && it.elapsedSeconds > 0 }
        .minByOrNull { it.elapsedSeconds }
        ?.userId

    return bestByStudent.mapIndexed { idx, sub ->
        val rank = idx + 1
        HonorRollEntry(
            id = "auto_${sub.userId.ifBlank { idx.toString() }}",
            userId = sub.userId,
            studentName = sub.userName.trim().ifBlank { "طالب متفوق" },
            studentTrack = sub.studentTrack.trim().ifBlank { "بكالوريا" },
            score = sub.totalScore.coerceAtLeast(0),
            maxScore = sub.maxScore.coerceAtLeast(1),
            percentage = sub.percentage.coerceIn(0, 100),
            rank = rank,
            badge = defaultBadgeForRank(rank, sub.percentage, isFastest = (sub.userId.isNotBlank() && sub.userId == fastestUid && rank > 3)),
            note = if (rank == 1) "ألف مبروك التفوق والمركز الأول!" else if (sub.percentage >= 95) "أداء رائع ومميز!" else "",
            elapsedSeconds = sub.elapsedSeconds.coerceAtLeast(0),
            manual = false,
        )
    }
}
