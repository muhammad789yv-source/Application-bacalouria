package com.example.data

import com.google.firebase.Timestamp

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
    val published: Boolean = true,
    val kind: String = ExamKind.MIXED.key,
    val questions: List<ExamQuestion> = emptyList(),
    val totalPoints: Int = 0,
    val createdBy: String = "",
    val createdByName: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val kindEnum: ExamKind get() = ExamKind.fromKey(kind)
    val mcqCount: Int get() = questions.count { !it.isEssay }
    val essayCount: Int get() = questions.count { it.isEssay }
    val hasEssay: Boolean get() = essayCount > 0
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
