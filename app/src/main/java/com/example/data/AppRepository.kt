package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import com.example.utils.currentEpochDay
import kotlinx.coroutines.tasks.await

class AppRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun isOwnerSession(expectedUid: String): Boolean =
        auth.currentUser?.uid == expectedUid

    private fun normalizeOptionalHttpUrl(raw: String?, maxLen: Int = 300): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        val withScheme = when {
            lower.startsWith("https://") || lower.startsWith("http://") -> trimmed
            lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:") ->
                throw IllegalArgumentException("الرابط غير آمن — استخدم رابط يبدأ بـ https://")
            '.' in trimmed && ' ' !in trimmed -> "https://$trimmed"
            else -> throw IllegalArgumentException("صيغة الرابط غير صحيحة — اكتب رابطاً كاملاً يبدأ بـ https://")
        }
        return withScheme.take(maxLen)
    }

    private fun normalizeOptionalHttpsUrl(raw: String?, maxLen: Int = 400): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        val withScheme = when {
            lower.startsWith("https://") -> trimmed
            lower.startsWith("http://") -> "https://" + trimmed.removePrefix("http://").removePrefix("HTTP://")
            lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:") ->
                throw IllegalArgumentException("رابط التحديث يجب أن يبدأ بـ https://")
            '.' in trimmed && ' ' !in trimmed -> "https://$trimmed"
            else -> throw IllegalArgumentException("رابط التحديث غير صحيح — يجب أن يبدأ بـ https://")
        }
        return withScheme.take(maxLen)
    }

    private suspend fun <T> withAuthRetry(block: suspend () -> T): T {
        return try {
            block()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                e.code == FirebaseFirestoreException.Code.UNAUTHENTICATED ||
                e.code == FirebaseFirestoreException.Code.UNAVAILABLE
            ) {
                runCatching { auth.currentUser?.getIdToken(true)?.await() }
                block()
            } else {
                throw e
            }
        }
    }

    private fun logStreamError(error: Throwable, operation: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: return
        if (isOwnerSession(expectedUid)) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
    }

    // --- Profile ---
    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                },
        )
    }

    suspend fun ensureProfileExists(userId: String, defaultName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            // Ensure Firebase Auth token claims (email / email_verified) are fresh before first write.
            runCatching { auth.currentUser?.getIdToken(false)?.await() }

            suspend fun createOrSync(): Unit {
                val ref = db.collection("users").document(uid)
                val snap = ref.get().await()
                val currentEmail = auth.currentUser?.email?.trim()?.take(120)
                val currentPhotoUrl = auth.currentUser?.photoUrl?.toString()?.trim()
                    ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                    ?.take(800)
                val normalizedEmail = currentEmail?.lowercase()
                val emailVerified = auth.currentUser?.isEmailVerified == true
                val initialRole = when {
                    emailVerified && normalizedEmail == BaccalaureateDefaults.PRIMARY_OWNER_EMAIL.lowercase() -> UserRole.OWNER.name
                    emailVerified && normalizedEmail == BaccalaureateDefaults.BOOTSTRAPPED_ADMIN_EMAIL.lowercase() -> UserRole.MODERATOR.name
                    else -> UserRole.STUDENT.name
                }
                if (!snap.exists()) {
                    val safeName = defaultName.trim().ifBlank { "طالب بكالوريا" }.take(80)
                    val targetExamEpochDay = currentEpochDay() + 150L
                    val payload = mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "email" to currentEmail?.ifBlank { null },
                        "accountPhotoUrl" to currentPhotoUrl,
                        "studentTrack" to BaccalaureateDefaults.tracks.first(),
                        "dailyGoalMinutes" to 180L,
                        "examDateEpochDays" to targetExamEpochDay,
                        "streakDays" to 1L,
                        "totalStudyMinutes" to 0L,
                        "preferredDarkMode" to false,
                        "accountStatus" to AccountStatus.ACTIVE.name,
                        "role" to initialRole,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    ref.set(payload).await()
                } else {
                    val updates = mutableMapOf<String, Any>()
                    if (!currentEmail.isNullOrBlank() && snap.getString("email").isNullOrBlank()) {
                        updates["email"] = currentEmail
                    }
                    if (!currentPhotoUrl.isNullOrBlank() && snap.getString("accountPhotoUrl") != currentPhotoUrl) {
                        updates["accountPhotoUrl"] = currentPhotoUrl
                    }
                    if (emailVerified &&
                        normalizedEmail == BaccalaureateDefaults.PRIMARY_OWNER_EMAIL.lowercase() &&
                        snap.getString("role") != UserRole.OWNER.name
                    ) {
                        updates["role"] = UserRole.OWNER.name
                    }
                    if (updates.isNotEmpty()) {
                        updates["updatedAt"] = FieldValue.serverTimestamp()
                        ref.update(updates).await()
                    }
                }
            }

            try {
                createOrSync()
            } catch (firstErr: FirebaseFirestoreException) {
                if (firstErr.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                    firstErr.code == FirebaseFirestoreException.Code.UNAVAILABLE
                ) {
                    runCatching { auth.currentUser?.getIdToken(true)?.await() }
                    createOrSync()
                } else {
                    throw firstErr
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        userId: String,
        displayName: String,
        studentTrack: String,
        dailyGoalMinutes: Long,
        examDateEpochDays: Long,
        schoolName: String?,
        preferredDarkMode: Boolean,
        governorate: String? = null,
        academicYear: String? = null,
        address: String? = null,
        phoneNumber: String? = null,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val cleanName = displayName.trim().ifBlank { "طالب بكالوريا" }.take(80)
            val cleanTrack = studentTrack.trim().ifBlank { "علمي علوم" }.take(40)
            val cleanGoal = dailyGoalMinutes.coerceIn(15L, 720L)
            val cleanExamDay = examDateEpochDays.coerceIn(0L, 50000L)
            val updates = buildMap<String, Any> {
                put("displayName", cleanName)
                put("studentTrack", cleanTrack)
                put("dailyGoalMinutes", cleanGoal)
                put("examDateEpochDays", cleanExamDay)
                put("preferredDarkMode", preferredDarkMode)
                put("updatedAt", FieldValue.serverTimestamp())
                val cleanSchool = schoolName?.trim()?.take(100)
                if (!cleanSchool.isNullOrEmpty()) {
                    put("schoolName", cleanSchool)
                }
                if (governorate != null) {
                    put("governorate", governorate.trim().take(60))
                }
                if (academicYear != null) {
                    put("academicYear", academicYear.trim().take(60))
                }
                if (address != null) {
                    put("address", address.trim().take(200))
                }
                if (phoneNumber != null) {
                    val asciiNormalized = buildString(phoneNumber.length) {
                        for (ch in phoneNumber.trim()) {
                            append(
                                when (ch) {
                                    in '\u0660'..'\u0669' -> ('0' + (ch - '\u0660'))
                                    in '\u06F0'..'\u06F9' -> ('0' + (ch - '\u06F0'))
                                    else -> ch
                                },
                            )
                        }
                    }
                    val sanitizedPhone = asciiNormalized
                        .filter { it in '0'..'9' || it in "+()- " }
                        .take(24)
                    if (sanitizedPhone.isEmpty() || sanitizedPhone.count { it in '0'..'9' } in 7..20) {
                        put("phoneNumber", sanitizedPhone)
                    } else {
                        throw IllegalArgumentException("رقم الهاتف غير صالح — أدخل رقم هاتف صحيح.")
                    }
                }
            }
            withAuthRetry {
                db.collection("users").document(uid).update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleDarkMode(userId: String, darkMode: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid).update(
                mapOf(
                    "preferredDarkMode" to darkMode,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Backlog Lessons ---
    fun observeLessons(userId: String): Flow<List<BacklogLesson>> = flow {
        val path = "users/$userId/lessons"
        emitAll(
            db.collection("users").document(userId).collection("lessons")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BacklogLesson::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareBy<BacklogLesson> {
                            when (it.statusEnum) {
                                LessonStatus.PENDING -> 0
                                LessonStatus.IN_PROGRESS -> 1
                                LessonStatus.COMPLETED -> 2
                            }
                        }.thenBy {
                            when (it.priorityEnum) {
                                LessonPriority.HIGH -> 0
                                LessonPriority.MEDIUM -> 1
                                LessonPriority.LOW -> 2
                            }
                        }.thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) },
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun addLesson(
        userId: String,
        subject: String,
        title: String,
        unitName: String,
        priority: LessonPriority,
        estimatedMinutes: Long,
        notes: String?,
        resourceUrl: String?,
    ): Result<Unit> {
        var docPath = "users/$userId/lessons"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "يرجى كتابة عنوان الدرس" }
            val docRef = db.collection("users").document(uid).collection("lessons").document()
            docPath = docRef.path
            val normalizedUrl = normalizeOptionalHttpUrl(resourceUrl, 300)
            val payload = mapOf(
                "userId" to uid,
                "subject" to subject.trim().ifBlank { "فيزياء" }.take(50),
                "title" to cleanTitle,
                "unitName" to unitName.trim().take(80),
                "priority" to priority.name,
                "status" to LessonStatus.PENDING.name,
                "estimatedMinutes" to estimatedMinutes.coerceIn(5L, 600L),
                "notes" to notes?.trim()?.take(500)?.ifEmpty { null },
                "resourceUrl" to normalizedUrl,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            withAuthRetry { docRef.set(payload).await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLesson(
        userId: String,
        lessonId: String,
        subject: String,
        title: String,
        unitName: String,
        priority: LessonPriority,
        status: LessonStatus,
        estimatedMinutes: Long,
        notes: String?,
        resourceUrl: String?,
    ): Result<Unit> {
        val docPath = "users/$userId/lessons/$lessonId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(lessonId.isNotBlank()) { "Lesson ID required" }
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "يرجى كتابة عنوان الدرس" }
            val normalizedUrl = normalizeOptionalHttpUrl(resourceUrl, 300)
            val updates = mapOf(
                "subject" to subject.trim().ifBlank { "فيزياء" }.take(50),
                "title" to cleanTitle,
                "unitName" to unitName.trim().take(80),
                "priority" to priority.name,
                "status" to status.name,
                "estimatedMinutes" to estimatedMinutes.coerceIn(5L, 600L),
                "notes" to notes?.trim()?.take(500)?.ifEmpty { null },
                "resourceUrl" to normalizedUrl,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            withAuthRetry {
                db.collection("users").document(uid).collection("lessons").document(lessonId)
                    .update(updates)
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLessonStatus(userId: String, lessonId: String, status: LessonStatus): Result<Unit> {
        val docPath = "users/$userId/lessons/$lessonId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            withAuthRetry {
                db.collection("users").document(uid).collection("lessons").document(lessonId)
                    .update(
                        mapOf(
                            "status" to status.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLesson(userId: String, lessonId: String): Result<Unit> {
        val docPath = "users/$userId/lessons/$lessonId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid).collection("lessons").document(lessonId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Schedules ---
    fun observeSchedules(userId: String): Flow<List<ScheduleItem>> = flow {
        val path = "users/$userId/schedules"
        emitAll(
            db.collection("users").document(userId).collection("schedules")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScheduleItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(compareBy({ it.dayOfWeek }, { it.startTime }))
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun addScheduleItem(
        userId: String,
        dayOfWeek: Int,
        startTime: String,
        durationMinutes: Long,
        subject: String,
        title: String,
        lessonId: String? = null,
        notes: String? = null,
    ): Result<Unit> {
        var docPath = "users/$userId/schedules"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "يرجى كتابة عنوان الحصة" }
            val cleanStart = startTime.trim().ifBlank { "16:00" }.take(10).padEnd(4, '0')
            val docRef = db.collection("users").document(uid).collection("schedules").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "dayOfWeek" to dayOfWeek.coerceIn(1, 7).toLong(),
                "startTime" to cleanStart,
                "durationMinutes" to durationMinutes.coerceIn(10L, 360L),
                "subject" to subject.trim().ifBlank { "فيزياء" }.take(50),
                "title" to cleanTitle,
                "status" to ScheduleStatus.PLANNED.name,
                "lessonId" to lessonId?.trim()?.take(128)?.ifEmpty { null },
                "notes" to notes?.trim()?.take(300)?.ifEmpty { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            withAuthRetry { docRef.set(payload).await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun importAiSchedule(userId: String, items: List<AiScheduleSuggestion>): Result<Int> {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            var added = 0
            val col = db.collection("users").document(uid).collection("schedules")
            for (suggestion in items.take(14)) {
                val cleanTitle = suggestion.title.trim().take(120)
                if (cleanTitle.isEmpty()) continue
                val cleanStart = suggestion.startTime.trim().ifBlank { "16:00" }.take(10).padEnd(4, '0')
                val payload = mapOf(
                    "userId" to uid,
                    "dayOfWeek" to suggestion.dayOfWeek.coerceIn(1, 7).toLong(),
                    "startTime" to cleanStart,
                    "durationMinutes" to suggestion.durationMinutes.toLong().coerceIn(10L, 360L),
                    "subject" to suggestion.subject.trim().ifBlank { "فيزياء" }.take(50),
                    "title" to cleanTitle,
                    "status" to ScheduleStatus.PLANNED.name,
                    "notes" to suggestion.tip.trim().take(300).ifEmpty { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                col.document().set(payload).await()
                added++
            }
            Result.success(added)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$userId/schedules")
            Result.failure(e)
        }
    }

    suspend fun toggleScheduleStatus(userId: String, scheduleId: String, done: Boolean): Result<Unit> {
        val docPath = "users/$userId/schedules/$scheduleId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid).collection("schedules").document(scheduleId)
                .update(
                    mapOf(
                        "status" to if (done) ScheduleStatus.DONE.name else ScheduleStatus.PLANNED.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteScheduleItem(userId: String, scheduleId: String): Result<Unit> {
        val docPath = "users/$userId/schedules/$scheduleId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid).collection("schedules").document(scheduleId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Study Sessions (Pomodoro Focus Logs) ---
    fun observeStudySessions(userId: String): Flow<List<StudySession>> = flow {
        val path = "users/$userId/study_sessions"
        emitAll(
            db.collection("users").document(userId).collection("study_sessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudySession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    /** خطة اليوم: مستند واحد لكل يوم تحت بيانات الطالب نفسه. */
    fun observeDailyPlan(userId: String, epochDay: Long): Flow<DailyPlan?> = flow {
        val path = "users/$userId/daily_plans/$epochDay"
        emitAll(
            db.collection("users").document(userId).collection("daily_plans")
                .document(epochDay.toString())
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            DailyPlan::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    /** بيحفظ خطة اليوم. set() كامل عشان التعديل على مهمة واحدة يتبعت كله مرة واحدة. */
    suspend fun saveDailyPlan(userId: String, plan: DailyPlan): Result<Unit> {
        val path = "users/$userId/daily_plans/${plan.epochDay}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            withAuthRetry {
                db.collection("users").document(uid).collection("daily_plans")
                    .document(plan.epochDay.toString())
                    .set(
                        mapOf(
                            "epochDay" to plan.epochDay,
                            "headline" to plan.headline.take(200),
                            "tip" to plan.tip.take(400),
                            "tasks" to plan.tasks.take(12).map { task ->
                                mapOf(
                                    "subject" to task.subject.take(60),
                                    "topic" to task.topic.take(160),
                                    "minutes" to task.minutes.coerceIn(5L, 180L),
                                    "reason" to task.reason.take(200),
                                    "done" to task.done,
                                )
                            },
                            "updatedAt" to FieldValue.serverTimestamp(),
                            "createdAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logStudySession(
        userId: String,
        subject: String,
        durationMinutes: Long,
        lessonTitle: String?,
    ): Result<Unit> {
        val path = "users/$userId/study_sessions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val clampedMinutes = durationMinutes.coerceIn(1L, 300L)
            val docRef = db.collection("users").document(uid).collection("study_sessions").document()
            val payload = mapOf(
                "userId" to uid,
                "subject" to subject.trim().ifBlank { "تركيز عام" }.take(50),
                "durationMinutes" to clampedMinutes,
                "lessonTitle" to lessonTitle?.trim()?.take(120)?.ifEmpty { null },
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            withAuthRetry {
                docRef.set(payload).await()
                // Increment user totalStudyMinutes atomically
                db.collection("users").document(uid).update(
                    mapOf(
                        "totalStudyMinutes" to FieldValue.increment(clampedMinutes),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Live Over-The-Air Config (Remote Updates without APK reinstall) ---
    fun observeLiveConfig(userId: String): Flow<LiveAppConfig> = flow {
        val path = "app_config/${BaccalaureateDefaults.LIVE_CONFIG_DOC_ID}"
        emitAll(
            db.collection("app_config").document(BaccalaureateDefaults.LIVE_CONFIG_DOC_ID)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) LiveAppConfig()
                    else snapshot.toObject(LiveAppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: LiveAppConfig()
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                },
        )
    }

    suspend fun refreshLiveConfig(): Result<LiveAppConfig> {
        val path = "app_config/${BaccalaureateDefaults.LIVE_CONFIG_DOC_ID}"
        return try {
            requireUserId()
            val snap = db.collection("app_config").document(BaccalaureateDefaults.LIVE_CONFIG_DOC_ID).get().await()
            val config = if (!snap.exists()) LiveAppConfig()
            else snap.toObject(LiveAppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: LiveAppConfig()
            Result.success(config)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun publishLiveConfig(
        bannerTitle: String,
        bannerMessage: String,
        dailyQuote: String,
        changelogNote: String,
        aiTutorEnabled: Boolean,
        pomodoroEnabled: Boolean,
        forumEnabled: Boolean,
        chatLocked: Boolean,
        forumWelcomeMessage: String,
        maintenanceMode: Boolean,
        forceUpdateEnabled: Boolean,
        minRequiredVersionCode: Long,
        latestVersionName: String,
        updateUrl: String,
        updateMessage: String,
        nextVersion: Long,
    ): Result<Unit> {
        val path = "app_config/${BaccalaureateDefaults.LIVE_CONFIG_DOC_ID}"
        return try {
            requireUserId()
            val ref = db.collection("app_config").document(BaccalaureateDefaults.LIVE_CONFIG_DOC_ID)
            val cleanVersion = nextVersion.coerceIn(1L, 100000L)
            val cleanMinVersionCode = minRequiredVersionCode.coerceIn(1L, 100000L)
            val normalizedUpdateUrl = normalizeOptionalHttpsUrl(updateUrl, 400)
            val common = mapOf(
                "configVersion" to cleanVersion,
                "bannerTitle" to bannerTitle.trim().take(120),
                "bannerMessage" to bannerMessage.trim().take(500),
                "dailyQuote" to dailyQuote.trim().take(300),
                "changelogNote" to changelogNote.trim().take(500),
                "aiTutorEnabled" to aiTutorEnabled,
                "pomodoroEnabled" to pomodoroEnabled,
                "forumEnabled" to forumEnabled,
                "chatLocked" to chatLocked,
                "forumWelcomeMessage" to forumWelcomeMessage.trim().take(300),
                "maintenanceMode" to maintenanceMode,
                "forceUpdateEnabled" to forceUpdateEnabled,
                "minRequiredVersionCode" to cleanMinVersionCode,
                "latestVersionName" to latestVersionName.trim().ifBlank { "1.0" }.take(30),
                "updateUrl" to normalizedUpdateUrl,
                "updateMessage" to updateMessage.trim().take(400),
                "updatedBy" to BaccalaureateDefaults.DEVELOPER_CREDIT,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            withAuthRetry {
                val snap = ref.get().await()
                if (snap.exists()) {
                    ref.update(common).await()
                } else {
                    ref.set(common + ("createdAt" to FieldValue.serverTimestamp())).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Owner & Admin checks ---
    fun isPrimaryOwnerSession(): Boolean {
        val currentEmail = auth.currentUser?.email?.trim()?.lowercase()
        val emailVerified = auth.currentUser?.isEmailVerified == true
        return emailVerified && currentEmail == BaccalaureateDefaults.PRIMARY_OWNER_EMAIL.lowercase()
    }

    suspend fun checkIsAdmin(userId: String): Boolean {
        val currentEmail = auth.currentUser?.email?.trim()?.lowercase()
        val emailVerified = auth.currentUser?.isEmailVerified == true
        if (emailVerified && (
                currentEmail == BaccalaureateDefaults.PRIMARY_OWNER_EMAIL.lowercase() ||
                currentEmail == BaccalaureateDefaults.BOOTSTRAPPED_ADMIN_EMAIL.lowercase()
            )
        ) {
            return true
        }
        return try {
            db.collection("admins").document(userId).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    // --- Owner / Admin User Account Management ---
    fun observeAllUsers(adminUid: String): Flow<List<UserProfile>> = flow {
        val path = "users"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareBy<UserProfile> {
                            when (it.roleEnum) {
                                UserRole.OWNER -> 0
                                UserRole.MODERATOR -> 1
                                UserRole.STUDENT -> 2
                            }
                        }.thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) },
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, adminUid)
                    throw error
                },
        )
    }

    suspend fun updateUserAccountStatus(targetUserId: String, status: AccountStatus): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId)
                .update(
                    mapOf(
                        "accountStatus" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserAdminNote(targetUserId: String, note: String): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId)
                .update(
                    mapOf(
                        "adminNote" to note.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resetUserTwoStepSecurity(targetUserId: String): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId)
                .update(
                    mapOf(
                        "securityResetAtMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setUserTwoStepPinByOwner(
        targetUserId: String,
        saltB64: String,
        hashB64: String,
        pinLength: Int,
        updatedAtMs: Long,
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId)
                .update(
                    mapOf(
                        "ownerPinSalt" to saltB64,
                        "ownerPinHash" to hashB64,
                        "ownerPinLength" to pinLength.toLong(),
                        "ownerPinUpdatedAtMs" to updatedAtMs,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudentAvatarByAdmin(
        targetUserId: String,
        adminPhotoBase64: String?,
        useAdminPhoto: Boolean,
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "avatarSource" to if (useAdminPhoto && !adminPhotoBase64.isNullOrBlank()) "ADMIN" else "ACCOUNT",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (adminPhotoBase64 != null) {
                payload["adminPhotoBase64"] = adminPhotoBase64.take(195_000)
            }
            db.collection("users").document(targetUserId)
                .update(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setUserModeratorRole(
        targetUserId: String,
        targetEmail: String?,
        targetName: String,
        makeModerator: Boolean,
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            val newRole = if (makeModerator) UserRole.MODERATOR else UserRole.STUDENT
            db.collection("users").document(targetUserId)
                .update(
                    mapOf(
                        "role" to newRole.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            val adminRef = db.collection("admins").document(targetUserId)
            if (makeModerator) {
                val adminPayload = mapOf(
                    "uid" to targetUserId,
                    "email" to targetEmail?.trim()?.take(120)?.ifBlank { null },
                    "displayName" to targetName.trim().take(80),
                    "addedBy" to (auth.currentUser?.email ?: BaccalaureateDefaults.PRIMARY_OWNER_EMAIL),
                    "addedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                adminRef.set(adminPayload).await()
            } else {
                adminRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccountRecord(targetUserId: String): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId).delete().await()
            runCatching { db.collection("admins").document(targetUserId).delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Public Curated Resources ---
    fun observePublicResources(userId: String, includeUnpublished: Boolean): Flow<List<PublicResource>> = flow {
        val path = "public_resources"
        val query = if (includeUnpublished) {
            db.collection(path)
        } else {
            // Strictly aligned with firestore.rules `allow list: if isSignedIn() && (resource.data.published == true || isAdmin())`
            db.collection(path).whereEqualTo("published", true)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PublicResource::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun publishResource(
        subject: String,
        title: String,
        summary: String,
        url: String?,
        published: Boolean,
    ): Result<Unit> {
        var docPath = "public_resources"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanSummary = summary.trim().take(600)
            require(cleanTitle.isNotEmpty() && cleanSummary.isNotEmpty()) {
                "يرجى إدخال العنوان والملخص"
            }
            val ref = db.collection("public_resources").document()
            docPath = ref.path
            val normalizedUrl = normalizeOptionalHttpUrl(url, 300)
            val payload = mapOf(
                "subject" to subject.trim().ifBlank { "نصائح عامة" }.take(50),
                "title" to cleanTitle,
                "summary" to cleanSummary,
                "url" to normalizedUrl,
                "published" to published,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            withAuthRetry { ref.set(payload).await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePublicResource(resourceId: String): Result<Unit> {
        val path = "public_resources/$resourceId"
        return try {
            requireUserId()
            db.collection("public_resources").document(resourceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
