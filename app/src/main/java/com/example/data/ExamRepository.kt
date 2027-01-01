package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.math.roundToInt

class ExamRepository(private val db: FirebaseFirestore) {

    private val examsCol = db.collection("exams")

    private fun requireUid(): String = Firebase.auth.currentUser?.uid
        ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً.")

    @Suppress("UNCHECKED_CAST")
    private fun parseQuestions(raw: Any?): List<ExamQuestion> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapIndexedNotNull { idx, item ->
            val m = item as? Map<String, Any?> ?: return@mapIndexedNotNull null
            val qText = (m["question"] as? String).orEmpty().trim()
            if (qText.isBlank()) return@mapIndexedNotNull null
            val opts = (m["options"] as? List<*>)?.mapNotNull { it as? String }?.take(4).orEmpty()
            val optImgs = (m["optionImages"] as? List<*>)?.map { (it as? String).orEmpty() }?.take(4).orEmpty()
            val kps = (m["keyPoints"] as? List<*>)?.mapNotNull { it as? String }?.take(8).orEmpty()
            ExamQuestion(
                id = (m["id"] as? String).orEmpty().ifBlank { "q_${idx + 1}" },
                type = (m["type"] as? String).orEmpty().ifBlank { ExamQuestionType.MCQ.key },
                question = qText,
                imageBase64 = (m["imageBase64"] as? String).orEmpty(),
                imageUrl = (m["imageUrl"] as? String).orEmpty(),
                options = opts,
                optionImages = optImgs,
                correctIndex = ((m["correctIndex"] as? Number)?.toInt() ?: 0).coerceIn(0, 3),
                explanation = (m["explanation"] as? String).orEmpty(),
                modelAnswer = (m["modelAnswer"] as? String).orEmpty(),
                keyPoints = kps,
                points = ((m["points"] as? Number)?.toInt() ?: 1).coerceIn(1, 100),
            )
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseAnswers(raw: Any?): List<ExamAnswer> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { item ->
            val m = item as? Map<String, Any?> ?: return@mapNotNull null
            val kps = (m["keyPoints"] as? List<*>)?.mapNotNull { it as? String }?.take(8).orEmpty()
            ExamAnswer(
                questionId = (m["questionId"] as? String).orEmpty(),
                questionText = (m["questionText"] as? String).orEmpty(),
                questionImageBase64 = (m["questionImageBase64"] as? String).orEmpty(),
                type = (m["type"] as? String).orEmpty().ifBlank { ExamQuestionType.MCQ.key },
                selectedOption = (m["selectedOption"] as? Number)?.toInt() ?: -1,
                correctOption = (m["correctOption"] as? Number)?.toInt() ?: -1,
                essayText = (m["essayText"] as? String).orEmpty(),
                essayImageBase64 = (m["essayImageBase64"] as? String).orEmpty(),
                modelAnswer = (m["modelAnswer"] as? String).orEmpty(),
                keyPoints = kps,
                maxPoints = ((m["maxPoints"] as? Number)?.toInt() ?: 1).coerceIn(1, 100),
                earnedPoints = ((m["earnedPoints"] as? Number)?.toInt() ?: 0).coerceIn(0, 100),
                feedback = (m["feedback"] as? String).orEmpty(),
                gradedBy = (m["gradedBy"] as? String).orEmpty().ifBlank { "AUTO" },
            )
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseHonorRollEntries(raw: Any?): List<HonorRollEntry> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapIndexedNotNull { idx, item ->
            val m = item as? Map<String, Any?> ?: return@mapIndexedNotNull null
            val name = (m["studentName"] as? String).orEmpty().trim()
            if (name.isBlank()) return@mapIndexedNotNull null
            val maxScore = ((m["maxScore"] as? Number)?.toInt() ?: 100).coerceIn(1, 6000)
            val score = ((m["score"] as? Number)?.toInt() ?: 0).coerceIn(0, maxScore)
            val pct = ((m["percentage"] as? Number)?.toInt()
                ?: ((score.toFloat() / maxScore.toFloat()) * 100f).roundToInt()).coerceIn(0, 100)
            HonorRollEntry(
                id = (m["id"] as? String).orEmpty().ifBlank { "hr_${idx + 1}" },
                userId = (m["userId"] as? String).orEmpty(),
                studentName = name,
                studentTrack = (m["studentTrack"] as? String).orEmpty().ifBlank { "بكالوريا" },
                score = score,
                maxScore = maxScore,
                percentage = pct,
                rank = ((m["rank"] as? Number)?.toInt() ?: (idx + 1)).coerceIn(1, 100),
                badge = (m["badge"] as? String).orEmpty(),
                note = (m["note"] as? String).orEmpty(),
                elapsedSeconds = ((m["elapsedSeconds"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                manual = m["manual"] as? Boolean ?: false,
            )
        }.sortedBy { it.rank }
    }

    private fun HonorRollEntry.toMap(fallbackIdx: Int): Map<String, Any> {
        val safeMax = maxScore.coerceIn(1, 6000)
        val safeScore = score.coerceIn(0, safeMax)
        val safePct = ((safeScore.toFloat() / safeMax.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        return mapOf(
            "id" to id.ifBlank { "hr_${fallbackIdx + 1}_${UUID.randomUUID().toString().take(4)}" }.take(64),
            "userId" to userId.take(128),
            "studentName" to studentName.trim().take(80),
            "studentTrack" to studentTrack.trim().ifBlank { "بكالوريا" }.take(40),
            "score" to safeScore,
            "maxScore" to safeMax,
            "percentage" to safePct,
            "rank" to (fallbackIdx + 1),
            "badge" to badge.trim().take(60),
            "note" to note.trim().take(240),
            "elapsedSeconds" to elapsedSeconds.coerceIn(0, 86400),
            "manual" to manual,
        )
    }

    private fun ExamQuestion.toMap(fallbackIdx: Int): Map<String, Any> = buildMap {
        put("id", id.ifBlank { "q_${fallbackIdx + 1}" }.take(64))
        put("type", typeEnum.key)
        put("question", question.trim().take(1200))
        if (imageBase64.isNotBlank()) put("imageBase64", imageBase64.take(260_000))
        if (imageUrl.isNotBlank()) put("imageUrl", imageUrl.trim().take(600))
        put("options", if (isEssay) emptyList<String>() else options.map { it.trim().take(300) }.take(4))
        if (!isEssay && optionImages.any { it.isNotBlank() }) {
            put("optionImages", optionImages.map { it.take(150_000) }.take(4))
        }
        put("correctIndex", if (isEssay) 0 else correctIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0)))
        put("explanation", explanation.trim().take(600))
        put("modelAnswer", modelAnswer.trim().take(1200))
        put("keyPoints", keyPoints.map { it.trim().take(200) }.filter { it.isNotBlank() }.take(8))
        put("points", points.coerceIn(1, 100))
    }

    private fun ExamAnswer.toMap(): Map<String, Any> = buildMap {
        put("questionId", questionId.take(64))
        put("questionText", questionText.take(1200))
        if (questionImageBase64.isNotBlank()) put("questionImageBase64", questionImageBase64.take(200_000))
        put("type", ExamQuestionType.fromKey(type).key)
        put("selectedOption", selectedOption)
        put("correctOption", correctOption)
        put("essayText", essayText.take(3000))
        if (essayImageBase64.isNotBlank()) put("essayImageBase64", essayImageBase64.take(260_000))
        put("modelAnswer", modelAnswer.take(1200))
        put("keyPoints", keyPoints.take(8))
        put("maxPoints", maxPoints.coerceIn(1, 100))
        put("earnedPoints", earnedPoints.coerceIn(0, maxPoints.coerceIn(1, 100)))
        put("feedback", feedback.take(800))
        put("gradedBy", gradedBy.take(16))
    }

    fun observeExams(isAdmin: Boolean): Flow<UiState<List<Exam>>> = callbackFlow {
        val query: Query = if (isAdmin) {
            examsCol
        } else {
            examsCol.whereEqualTo("published", true)
        }
        val reg = query.addSnapshotListener { snap, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "exams")
                trySend(UiState.Error(friendlyArabicFirestoreError(error)))
                return@addSnapshotListener
            }
            val list = snap?.documents.orEmpty().mapNotNull { doc ->
                runCatching {
                    val qs = parseQuestions(doc.get("questions"))
                    Exam(
                        id = doc.id,
                        title = doc.getString("title").orEmpty(),
                        subject = doc.getString("subject").orEmpty(),
                        description = doc.getString("description").orEmpty(),
                        courseId = doc.getString("courseId").orEmpty(),
                        courseTitle = doc.getString("courseTitle").orEmpty(),
                        unitId = doc.getString("unitId").orEmpty(),
                        timeLimitMinutes = (doc.getLong("timeLimitMinutes") ?: 20L).toInt(),
                        passingPercent = (doc.getLong("passingPercent") ?: 50L).toInt(),
                        allowRetake = doc.getBoolean("allowRetake") ?: true,
                        maxAttempts = (doc.getLong("maxAttempts") ?: 0L).toInt().coerceIn(0, 100),
                        shuffleQuestions = doc.getBoolean("shuffleQuestions") ?: false,
                        shuffleOptions = doc.getBoolean("shuffleOptions") ?: false,
                        showAnswersAfterSubmit = doc.getBoolean("showAnswersAfterSubmit") ?: true,
                        published = doc.getBoolean("published") ?: true,
                        isClosed = doc.getBoolean("isClosed") ?: false,
                        accessCode = doc.getString("accessCode").orEmpty(),
                        startsAtMs = doc.getLong("startsAtMs") ?: 0L,
                        endsAtMs = doc.getLong("endsAtMs") ?: 0L,
                        coverBase64 = doc.getString("coverBase64").orEmpty(),
                        kind = doc.getString("kind").orEmpty().ifBlank { inferExamKind(qs) },
                        questions = qs,
                        totalPoints = (doc.getLong("totalPoints") ?: qs.sumOf { it.points }.toLong()).toInt(),
                        createdBy = doc.getString("createdBy").orEmpty(),
                        createdByName = doc.getString("createdByName").orEmpty(),
                        honorRollEnabled = doc.getBoolean("honorRollEnabled") ?: true,
                        honorRollTitle = doc.getString("honorRollTitle").orEmpty(),
                        honorRollNote = doc.getString("honorRollNote").orEmpty(),
                        honorRollMode = doc.getString("honorRollMode").orEmpty().ifBlank { HonorRollMode.AUTO.key },
                        honorRollEntries = parseHonorRollEntries(doc.get("honorRollEntries")),
                        honorRollUpdatedAtMs = doc.getLong("honorRollUpdatedAtMs") ?: 0L,
                        createdAt = doc.getTimestamp("createdAt"),
                        updatedAt = doc.getTimestamp("updatedAt"),
                    )
                }.getOrNull()
            }.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            trySend(UiState.Success(list))
        }
        awaitClose { reg.remove() }
    }

    fun observeMyResults(userId: String): Flow<UiState<List<StudentExamResult>>> = callbackFlow {
        val reg = db.collection("users").document(userId)
            .collection("exam_results")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "users/$userId/exam_results")
                    trySend(UiState.Error(friendlyArabicFirestoreError(error)))
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching {
                        StudentExamResult(
                            id = doc.id,
                            examId = doc.getString("examId").orEmpty(),
                            examTitle = doc.getString("examTitle").orEmpty(),
                            subject = doc.getString("subject").orEmpty(),
                            courseId = doc.getString("courseId").orEmpty(),
                            courseTitle = doc.getString("courseTitle").orEmpty(),
                            userId = doc.getString("userId").orEmpty(),
                            mcqScore = (doc.getLong("mcqScore") ?: 0L).toInt(),
                            mcqMax = (doc.getLong("mcqMax") ?: 0L).toInt(),
                            essayScore = (doc.getLong("essayScore") ?: 0L).toInt(),
                            essayMax = (doc.getLong("essayMax") ?: 0L).toInt(),
                            totalScore = (doc.getLong("totalScore") ?: 0L).toInt(),
                            maxScore = (doc.getLong("maxScore") ?: 0L).toInt(),
                            percentage = (doc.getLong("percentage") ?: 0L).toInt(),
                            gradingStatus = doc.getString("gradingStatus").orEmpty().ifBlank { ExamGradingStatus.AUTO_GRADED.key },
                            overallFeedback = doc.getString("overallFeedback").orEmpty(),
                            elapsedSeconds = (doc.getLong("elapsedSeconds") ?: 0L).toInt(),
                            submittedAt = doc.getTimestamp("submittedAt"),
                            gradedAt = doc.getTimestamp("gradedAt"),
                        )
                    }.getOrNull()
                }.sortedByDescending { it.submittedAt?.seconds ?: 0L }
                trySend(UiState.Success(list))
            }
        awaitClose { reg.remove() }
    }

    fun observeExamSubmissions(examId: String): Flow<UiState<List<ExamSubmission>>> = callbackFlow {
        val reg = examsCol.document(examId).collection("submissions")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "exams/$examId/submissions")
                    trySend(UiState.Error(friendlyArabicFirestoreError(error)))
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching {
                        ExamSubmission(
                            id = doc.id,
                            examId = doc.getString("examId").orEmpty().ifBlank { examId },
                            examTitle = doc.getString("examTitle").orEmpty(),
                            subject = doc.getString("subject").orEmpty(),
                            courseId = doc.getString("courseId").orEmpty(),
                            courseTitle = doc.getString("courseTitle").orEmpty(),
                            userId = doc.getString("userId").orEmpty(),
                            userName = doc.getString("userName").orEmpty(),
                            studentTrack = doc.getString("studentTrack").orEmpty(),
                            answers = parseAnswers(doc.get("answers")),
                            mcqScore = (doc.getLong("mcqScore") ?: 0L).toInt(),
                            mcqMax = (doc.getLong("mcqMax") ?: 0L).toInt(),
                            essayScore = (doc.getLong("essayScore") ?: 0L).toInt(),
                            essayMax = (doc.getLong("essayMax") ?: 0L).toInt(),
                            totalScore = (doc.getLong("totalScore") ?: 0L).toInt(),
                            maxScore = (doc.getLong("maxScore") ?: 0L).toInt(),
                            percentage = (doc.getLong("percentage") ?: 0L).toInt(),
                            gradingStatus = doc.getString("gradingStatus").orEmpty().ifBlank { ExamGradingStatus.AUTO_GRADED.key },
                            overallFeedback = doc.getString("overallFeedback").orEmpty(),
                            elapsedSeconds = (doc.getLong("elapsedSeconds") ?: 0L).toInt(),
                            leaveCount = (doc.getLong("leaveCount") ?: 0L).toInt().coerceIn(0, 999),
                            submittedAt = doc.getTimestamp("submittedAt"),
                            gradedAt = doc.getTimestamp("gradedAt"),
                        )
                    }.getOrNull()
                }.sortedByDescending { it.submittedAt?.seconds ?: 0L }
                trySend(UiState.Success(list))
            }
        awaitClose { reg.remove() }
    }

    suspend fun saveExam(
        examId: String? = null,
        title: String,
        subject: String,
        description: String,
        courseId: String,
        courseTitle: String,
        unitId: String = "",
        timeLimitMinutes: Int,
        passingPercent: Int,
        allowRetake: Boolean,
        maxAttempts: Int = if (allowRetake) 0 else 1,
        shuffleQuestions: Boolean = false,
        shuffleOptions: Boolean = false,
        showAnswersAfterSubmit: Boolean = true,
        published: Boolean,
        isClosed: Boolean = false,
        accessCode: String = "",
        startsAtMs: Long = 0L,
        endsAtMs: Long = 0L,
        coverBase64: String = "",
        questions: List<ExamQuestion>,
        authorName: String,
    ): Result<String> = try {
        val uid = requireUid()
        require(title.trim().length >= 2) { "اكتب عنوان الامتحان أولاً." }
        require(questions.isNotEmpty()) { "أضف سؤالاً واحداً على الأقل." }
        val safeStarts = startsAtMs.coerceAtLeast(0L)
        val safeEnds = endsAtMs.coerceAtLeast(0L)
        require(safeStarts == 0L || safeEnds == 0L || safeEnds > safeStarts) {
            "موعد انتهاء الامتحان يجب أن يكون بعد موعد البداية."
        }
        val cleanCode = accessCode.trim().take(32)
        val cleanCover = coverBase64.take(260_000)
        val cleanQuestions = questions.take(60).mapIndexed { idx, q ->
            val qId = q.id.ifBlank { "q_${idx + 1}_${UUID.randomUUID().toString().take(4)}" }
            q.copy(id = qId).toMap(idx)
        }
        val totalPts = questions.take(60).sumOf { it.points.coerceIn(1, 100) }.coerceAtLeast(1)
        val kind = inferExamKind(questions.take(60))
        val targetRef = if (examId.isNullOrBlank()) examsCol.document() else examsCol.document(examId)

        if (examId.isNullOrBlank()) {
            targetRef.set(
                mapOf(
                    "title" to title.trim().take(140),
                    "subject" to subject.trim().ifBlank { "عام" }.take(60),
                    "description" to description.trim().take(800),
                    "courseId" to courseId.trim().take(128),
                    "courseTitle" to courseTitle.trim().take(140),
                    "unitId" to unitId.trim().take(128),
                    "timeLimitMinutes" to timeLimitMinutes.coerceIn(1, 240),
                    "passingPercent" to passingPercent.coerceIn(1, 100),
                    "allowRetake" to allowRetake,
                    "maxAttempts" to maxAttempts.coerceIn(0, 100),
                    "shuffleQuestions" to shuffleQuestions,
                    "shuffleOptions" to shuffleOptions,
                    "showAnswersAfterSubmit" to showAnswersAfterSubmit,
                    "published" to published,
                    "isClosed" to isClosed,
                    "accessCode" to cleanCode,
                    "startsAtMs" to safeStarts,
                    "endsAtMs" to safeEnds,
                    "coverBase64" to cleanCover,
                    "kind" to kind,
                    "questions" to cleanQuestions,
                    "totalPoints" to totalPts,
                    "createdBy" to uid,
                    "createdByName" to authorName.trim().ifBlank { "المالك" }.take(80),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } else {
            targetRef.update(
                mapOf(
                    "title" to title.trim().take(140),
                    "subject" to subject.trim().ifBlank { "عام" }.take(60),
                    "description" to description.trim().take(800),
                    "courseId" to courseId.trim().take(128),
                    "courseTitle" to courseTitle.trim().take(140),
                    "unitId" to unitId.trim().take(128),
                    "timeLimitMinutes" to timeLimitMinutes.coerceIn(1, 240),
                    "passingPercent" to passingPercent.coerceIn(1, 100),
                    "allowRetake" to allowRetake,
                    "maxAttempts" to maxAttempts.coerceIn(0, 100),
                    "shuffleQuestions" to shuffleQuestions,
                    "shuffleOptions" to shuffleOptions,
                    "showAnswersAfterSubmit" to showAnswersAfterSubmit,
                    "published" to published,
                    "isClosed" to isClosed,
                    "accessCode" to cleanCode,
                    "startsAtMs" to safeStarts,
                    "endsAtMs" to safeEnds,
                    "coverBase64" to cleanCover,
                    "kind" to kind,
                    "questions" to cleanQuestions,
                    "totalPoints" to totalPts,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
        Result.success(targetRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, if (examId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, "exams")
        Result.failure(e)
    }

    suspend fun deleteExam(examId: String): Result<Unit> = try {
        requireUid()
        examsCol.document(examId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "exams/$examId")
        Result.failure(e)
    }

    suspend fun togglePublished(examId: String, published: Boolean): Result<Unit> = try {
        requireUid()
        examsCol.document(examId).update(
            mapOf("published" to published, "updatedAt" to FieldValue.serverTimestamp()),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "exams/$examId")
        Result.failure(e)
    }

    suspend fun toggleClosed(examId: String, isClosed: Boolean): Result<Unit> = try {
        requireUid()
        examsCol.document(examId).update(
            mapOf("isClosed" to isClosed, "updatedAt" to FieldValue.serverTimestamp()),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "exams/$examId")
        Result.failure(e)
    }

    suspend fun getStudentAttemptsCount(examId: String, userId: String = ""): Int {
        val uid = userId.ifBlank { Firebase.auth.currentUser?.uid.orEmpty() }
        if (uid.isBlank() || examId.isBlank()) return 0
        val lockAttempts = runCatching {
            val snap = examsCol.document(examId).collection("attempt_locks").document(uid).get().await()
            if (snap.exists()) (snap.getLong("attemptsUsed") ?: 1L).toInt() else 0
        }.getOrDefault(0)
        val resultAttempts = runCatching {
            val snap = db.collection("users").document(uid)
                .collection("exam_results")
                .whereEqualTo("examId", examId)
                .get()
                .await()
            snap.size()
        }.getOrDefault(0)
        return maxOf(lockAttempts, resultAttempts)
    }

    suspend fun resetStudentAttempts(examId: String, userId: String): Result<Unit> = try {
        requireUid()
        require(examId.isNotBlank() && userId.isNotBlank()) { "بيانات الطالب أو الامتحان غير صالحة." }
        examsCol.document(examId).collection("attempt_locks").document(userId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "exams/$examId/attempt_locks/$userId")
        Result.failure(e)
    }

    /**
     * Submits a student's attempt, auto-grading MCQ questions immediately and flagging essays
     * as PENDING_REVIEW (unless already graded by AI on request before/after submit).
     * Atomically updates exams/{examId}/attempt_locks/{uid} and mirrors a summary into users/{uid}/exam_results/{subId}.
     */
    suspend fun submitExam(
        exam: Exam,
        userName: String,
        studentTrack: String,
        selectedOptions: Map<String, Int>,
        essayTexts: Map<String, String>,
        elapsedSeconds: Int,
        preGradedAiEssays: Map<String, EssayGrade> = emptyMap(),
        essayImages: Map<String, String> = emptyMap(),
        leaveCount: Int = 0,
        isAdmin: Boolean = false,
    ): Result<StudentExamResult> = try {
        val uid = requireUid()
        val lockRef = examsCol.document(exam.id).collection("attempt_locks").document(uid)
        val lockSnap = runCatching { lockRef.get().await() }.getOrNull()
        val lockUsed = if (lockSnap?.exists() == true) (lockSnap.getLong("attemptsUsed") ?: 1L).toInt() else 0

        if (!isAdmin) {
            when (exam.accessStatus()) {
                ExamAccessStatus.CLOSED -> throw IllegalStateException("هذا الامتحان مغلق حالياً من قِبل الإدارة.")
                ExamAccessStatus.NOT_STARTED -> throw IllegalStateException("لم يبدأ موعد هذا الامتحان بعد.")
                ExamAccessStatus.ENDED -> {
                    val now = System.currentTimeMillis()
                    if (exam.endsAtMs > 0L && now > exam.endsAtMs + 300_000L) {
                        throw IllegalStateException("انتهى موعد تسليم هذا الامتحان.")
                    }
                }
                ExamAccessStatus.OPEN -> Unit
            }
            val limit = exam.effectiveMaxAttempts
            if (limit > 0) {
                val legacyCount = runCatching {
                    db.collection("users").document(uid)
                        .collection("exam_results")
                        .whereEqualTo("examId", exam.id)
                        .get()
                        .await()
                        .size()
                }.getOrDefault(0)
                val usedSoFar = maxOf(lockUsed, legacyCount)
                if (usedSoFar >= limit) {
                    val msg = if (limit == 1) {
                        "لقد أدّيت هذا الامتحان بالفعل ولا يُسمح بالدخول مرة أخرى نهائياً (1/1)."
                    } else {
                        "لقد استنفدت عدد المحاولات المسموحة لهذا الامتحان ($usedSoFar/$limit)."
                    }
                    throw IllegalStateException(msg)
                }
            }
        }
        var mcqScore = 0
        var mcqMax = 0
        var essayScore = 0
        var essayMax = 0
        var hasPendingEssay = false
        var hasAiEssay = false

        val builtAnswers = exam.questions.mapIndexed { idx, q ->
            val qId = q.id.ifBlank { "q_${idx + 1}" }
            val maxPts = q.points.coerceIn(1, 100)
            if (q.isEssay) {
                essayMax += maxPts
                val txt = essayTexts[qId].orEmpty().trim().take(3000)
                val aiGrade = preGradedAiEssays[qId]
                val earned: Int
                val feedback: String
                val gradedBy: String
                if (aiGrade != null) {
                    hasAiEssay = true
                    earned = ((aiGrade.score / aiGrade.maxScore.coerceAtLeast(1).toFloat()) * maxPts)
                        .roundToInt()
                        .coerceIn(0, maxPts)
                    essayScore += earned
                    feedback = buildString {
                        if (aiGrade.verdict.isNotBlank()) append(aiGrade.verdict)
                        if (aiGrade.missing.isNotEmpty()) {
                            if (isNotEmpty()) append(" • ")
                            append("ناقص: ${aiGrade.missing.joinToString("، ")}")
                        }
                    }.take(800)
                    gradedBy = "AI"
                } else {
                    hasPendingEssay = true
                    earned = 0
                    feedback = ""
                    gradedBy = "PENDING"
                }
                ExamAnswer(
                    questionId = qId,
                    questionText = q.question,
                    questionImageBase64 = q.imageBase64,
                    type = ExamQuestionType.ESSAY.key,
                    essayText = txt,
                    essayImageBase64 = essayImages[qId].orEmpty(),
                    modelAnswer = q.modelAnswer,
                    keyPoints = q.keyPoints,
                    maxPoints = maxPts,
                    earnedPoints = earned,
                    feedback = feedback,
                    gradedBy = gradedBy,
                )
            } else {
                mcqMax += maxPts
                val picked = selectedOptions[qId] ?: -1
                val earned = if (picked == q.correctIndex) maxPts else 0
                mcqScore += earned
                ExamAnswer(
                    questionId = qId,
                    questionText = q.question,
                    questionImageBase64 = q.imageBase64,
                    type = ExamQuestionType.MCQ.key,
                    selectedOption = picked,
                    correctOption = q.correctIndex,
                    maxPoints = maxPts,
                    earnedPoints = earned,
                    feedback = if (earned == maxPts) "إجابة صحيحة" else q.explanation,
                    gradedBy = "AUTO",
                )
            }
        }

        val totalScore = mcqScore + essayScore
        val maxScore = (mcqMax + essayMax).coerceAtLeast(1)
        val percentage = ((totalScore.toFloat() / maxScore.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        val status = when {
            hasPendingEssay -> ExamGradingStatus.PENDING_REVIEW.key
            hasAiEssay -> ExamGradingStatus.AI_GRADED.key
            else -> ExamGradingStatus.AUTO_GRADED.key
        }

        val subRef = examsCol.document(exam.id).collection("submissions").document()
        val resultRef = db.collection("users").document(uid).collection("exam_results").document(subRef.id)

        val submissionPayload = mapOf(
            "examId" to exam.id,
            "examTitle" to exam.title.take(140),
            "subject" to exam.subject.take(60),
            "courseId" to exam.courseId.take(128),
            "courseTitle" to exam.courseTitle.take(140),
            "userId" to uid,
            "userName" to userName.trim().ifBlank { "طالب" }.take(80),
            "studentTrack" to studentTrack.trim().ifBlank { "بكالوريا" }.take(40),
            "answers" to builtAnswers.map { it.toMap() },
            "mcqScore" to mcqScore,
            "mcqMax" to mcqMax,
            "essayScore" to essayScore,
            "essayMax" to essayMax,
            "totalScore" to totalScore,
            "maxScore" to maxScore,
            "percentage" to percentage,
            "gradingStatus" to status,
            "overallFeedback" to "",
            "elapsedSeconds" to elapsedSeconds.coerceIn(0, 86400),
            "leaveCount" to leaveCount.coerceIn(0, 999),
            "submittedAt" to FieldValue.serverTimestamp(),
        )

        val resultPayload = mapOf(
            "examId" to exam.id,
            "examTitle" to exam.title.take(140),
            "subject" to exam.subject.take(60),
            "courseId" to exam.courseId.take(128),
            "courseTitle" to exam.courseTitle.take(140),
            "userId" to uid,
            "mcqScore" to mcqScore,
            "mcqMax" to mcqMax,
            "essayScore" to essayScore,
            "essayMax" to essayMax,
            "totalScore" to totalScore,
            "maxScore" to maxScore,
            "percentage" to percentage,
            "gradingStatus" to status,
            "overallFeedback" to "",
            "elapsedSeconds" to elapsedSeconds.coerceIn(0, 86400),
            "submittedAt" to FieldValue.serverTimestamp(),
        )

        val batch = db.batch()
        if (lockSnap?.exists() == true) {
            val nextUsed = (lockUsed.coerceAtLeast(1)) + 1
            batch.update(
                lockRef,
                mapOf(
                    "attemptsUsed" to nextUsed,
                    "lastSubId" to subRef.id,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
        } else {
            batch.set(
                lockRef,
                mapOf(
                    "examId" to exam.id,
                    "userId" to uid,
                    "attemptsUsed" to 1,
                    "lastSubId" to subRef.id,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
        }
        batch.set(subRef, submissionPayload)
        batch.set(resultRef, resultPayload)
        batch.commit().await()

        Result.success(
            StudentExamResult(
                id = subRef.id,
                examId = exam.id,
                examTitle = exam.title,
                subject = exam.subject,
                courseId = exam.courseId,
                courseTitle = exam.courseTitle,
                userId = uid,
                mcqScore = mcqScore,
                mcqMax = mcqMax,
                essayScore = essayScore,
                essayMax = essayMax,
                totalScore = totalScore,
                maxScore = maxScore,
                percentage = percentage,
                gradingStatus = status,
                elapsedSeconds = elapsedSeconds,
            ),
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "exams/${exam.id}/submissions")
        val fe = e as? com.google.firebase.firestore.FirebaseFirestoreException
        val friendly = if (fe?.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            IllegalStateException("تعذر تسليم الامتحان: إما أنك استنفدت المحاولات المسموحة أو تم إغلاق الامتحان من الإدارة.", e)
        } else e
        Result.failure(friendly)
    }

    /**
     * Teacher/Admin updates essay scores & feedback (manually or via AI grading), and atomically
     * syncs the updated score/status to the student's users/{uid}/exam_results/{subId} summary.
     */
    suspend fun saveSubmissionGrades(
        submission: ExamSubmission,
        updatedAnswers: List<ExamAnswer>,
        overallFeedback: String,
        gradingStatus: ExamGradingStatus,
    ): Result<Unit> = try {
        requireUid()
        require(submission.examId.isNotBlank() && submission.id.isNotBlank() && submission.userId.isNotBlank()) {
            "بيانات التسليم غير مكتملة."
        }
        val mcqScore = updatedAnswers.filter { !it.isEssay }.sumOf { it.earnedPoints }
        val mcqMax = updatedAnswers.filter { !it.isEssay }.sumOf { it.maxPoints }
        val essayScore = updatedAnswers.filter { it.isEssay }.sumOf { it.earnedPoints }
        val essayMax = updatedAnswers.filter { it.isEssay }.sumOf { it.maxPoints }
        val totalScore = mcqScore + essayScore
        val maxScore = (mcqMax + essayMax).coerceAtLeast(1)
        val percentage = ((totalScore.toFloat() / maxScore.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        val cleanFeedback = overallFeedback.trim().take(1000)

        val subRef = examsCol.document(submission.examId).collection("submissions").document(submission.id)
        val resultRef = db.collection("users").document(submission.userId)
            .collection("exam_results").document(submission.id)

        val batch = db.batch()
        batch.update(
            subRef,
            mapOf(
                "answers" to updatedAnswers.map { it.toMap() },
                "mcqScore" to mcqScore,
                "mcqMax" to mcqMax,
                "essayScore" to essayScore,
                "essayMax" to essayMax,
                "totalScore" to totalScore,
                "maxScore" to maxScore,
                "percentage" to percentage,
                "gradingStatus" to gradingStatus.key,
                "overallFeedback" to cleanFeedback,
                "gradedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.set(
            resultRef,
            mapOf(
                "examId" to submission.examId,
                "examTitle" to submission.examTitle,
                "subject" to submission.subject,
                "courseId" to submission.courseId,
                "courseTitle" to submission.courseTitle,
                "userId" to submission.userId,
                "mcqScore" to mcqScore,
                "mcqMax" to mcqMax,
                "essayScore" to essayScore,
                "essayMax" to essayMax,
                "totalScore" to totalScore,
                "maxScore" to maxScore,
                "percentage" to percentage,
                "gradingStatus" to gradingStatus.key,
                "overallFeedback" to cleanFeedback,
                "elapsedSeconds" to submission.elapsedSeconds.coerceIn(0, 86400),
                "submittedAt" to (submission.submittedAt ?: FieldValue.serverTimestamp()),
                "gradedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "exams/${submission.examId}/submissions/${submission.id}")
        Result.failure(e)
    }

    /**
     * Atomically deletes a student's submission and its mirrored entry in users/{userId}/exam_results.
     */
    suspend fun deleteSubmission(
        examId: String,
        submissionId: String,
        userId: String = "",
    ): Result<Unit> = try {
        requireUid()
        require(examId.isNotBlank() && submissionId.isNotBlank()) { "معرف التسليم غير صالح." }
        val subRef = examsCol.document(examId).collection("submissions").document(submissionId)
        val resolvedUserId = userId.ifBlank {
            runCatching { subRef.get().await().getString("userId").orEmpty() }.getOrDefault("")
        }
        val batch = db.batch()
        batch.delete(subRef)
        if (resolvedUserId.isNotBlank()) {
            batch.delete(db.collection("users").document(resolvedUserId).collection("exam_results").document(submissionId))
            batch.delete(examsCol.document(examId).collection("attempt_locks").document(resolvedUserId))
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "exams/$examId/submissions/$submissionId")
        Result.failure(e)
    }

    /**
     * Saves the exam's Honor Roll directly on exams/{examId} (compatible with existing rules).
     */
    suspend fun saveHonorRoll(
        examId: String,
        enabled: Boolean,
        title: String,
        note: String,
        mode: HonorRollMode,
        entries: List<HonorRollEntry>,
    ): Result<Unit> = try {
        requireUid()
        require(examId.isNotBlank()) { "معرف الامتحان غير صالح." }
        val cleanEntries = entries.take(30).mapIndexed { idx, entry -> entry.toMap(idx) }
        examsCol.document(examId).update(
            mapOf(
                "honorRollEnabled" to enabled,
                "honorRollTitle" to title.trim().take(120),
                "honorRollNote" to note.trim().take(400),
                "honorRollMode" to mode.key,
                "honorRollEntries" to cleanEntries,
                "honorRollUpdatedAtMs" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "exams/$examId")
        Result.failure(e)
    }

    /**
     * Recomputes the Honor Roll automatically from all submissions of an exam and publishes it.
     * Optionally preserves any entries that the owner previously added manually.
     */
    suspend fun syncAutoHonorRollFromSubmissions(
        exam: Exam,
        preserveManual: Boolean = true,
        maxCount: Int = 10,
    ): Result<List<HonorRollEntry>> = try {
        requireUid()
        val snap = examsCol.document(exam.id).collection("submissions").get().await()
        val submissions = snap.documents.mapNotNull { doc ->
            runCatching {
                ExamSubmission(
                    id = doc.id,
                    examId = doc.getString("examId").orEmpty().ifBlank { exam.id },
                    examTitle = doc.getString("examTitle").orEmpty(),
                    subject = doc.getString("subject").orEmpty(),
                    userId = doc.getString("userId").orEmpty(),
                    userName = doc.getString("userName").orEmpty(),
                    studentTrack = doc.getString("studentTrack").orEmpty(),
                    mcqScore = (doc.getLong("mcqScore") ?: 0L).toInt(),
                    mcqMax = (doc.getLong("mcqMax") ?: 0L).toInt(),
                    essayScore = (doc.getLong("essayScore") ?: 0L).toInt(),
                    essayMax = (doc.getLong("essayMax") ?: 0L).toInt(),
                    totalScore = (doc.getLong("totalScore") ?: 0L).toInt(),
                    maxScore = (doc.getLong("maxScore") ?: 0L).toInt(),
                    percentage = (doc.getLong("percentage") ?: 0L).toInt(),
                    gradingStatus = doc.getString("gradingStatus").orEmpty().ifBlank { ExamGradingStatus.AUTO_GRADED.key },
                    elapsedSeconds = (doc.getLong("elapsedSeconds") ?: 0L).toInt(),
                    submittedAt = doc.getTimestamp("submittedAt"),
                )
            }.getOrNull()
        }
        val autoEntries = buildAutoHonorRoll(submissions, maxCount = maxCount)
        val merged = if (preserveManual) {
            val manualOnly = exam.honorRollEntries.filter { it.manual }
            val combined = (autoEntries + manualOnly)
                .sortedWith(
                    compareByDescending<HonorRollEntry> { it.percentage }
                        .thenByDescending { it.score }
                        .thenBy { it.elapsedSeconds.takeIf { s -> s > 0 } ?: Int.MAX_VALUE },
                )
                .take(maxCount.coerceIn(1, 30))
                .mapIndexed { idx, entry ->
                    val rank = idx + 1
                    entry.copy(
                        rank = rank,
                        badge = if (entry.manual && entry.badge.isNotBlank()) entry.badge else defaultBadgeForRank(rank, entry.percentage),
                    )
                }
            combined
        } else {
            autoEntries
        }
        val nextMode = if (preserveManual && merged.any { it.manual }) HonorRollMode.MANUAL else HonorRollMode.AUTO
        saveHonorRoll(
            examId = exam.id,
            enabled = exam.honorRollEnabled,
            title = exam.honorRollTitle,
            note = exam.honorRollNote,
            mode = nextMode,
            entries = merged,
        ).getOrThrow()
        Result.success(merged)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "exams/${exam.id}")
        Result.failure(e)
    }
}
