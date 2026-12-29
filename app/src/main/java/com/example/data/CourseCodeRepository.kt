package com.example.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

data class CourseAccessCode(
    val code: String = "",
    val courseId: String = "",
    val maxUses: Int = 1,
    val usedCount: Int = 0,
    val usedBy: List<String> = emptyList(),
    val active: Boolean = true,
    val note: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
) {
    val remainingUses: Int get() = (maxUses - usedCount).coerceAtLeast(0)
    val isExhausted: Boolean get() = usedCount >= maxUses
    val isUsable: Boolean get() = active && !isExhausted
}

data class CourseEnrollment(
    val userId: String = "",
    val courseId: String = "",
    val codeId: String = "",
    val code: String = "",
    val redeemedAtMs: Long = 0L,
)

class CourseCodeRepository(private val db: FirebaseFirestore) {

    private val codesCol = db.collection("course_codes")
    private val random = SecureRandom()

    fun generateRandomCode(prefix: String = "BAC"): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        fun chunk(len: Int): String = buildString(len) {
            repeat(len) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
        val safePrefix = prefix.trim().uppercase().replace(Regex("[^A-Z0-9]"), "").ifBlank { "BAC" }.take(6)
        return "$safePrefix-${chunk(4)}-${chunk(4)}"
    }

    fun normalizeCode(raw: String): String =
        raw.trim().uppercase().replace(Regex("\\s+"), "")

    fun observeCodesForCourse(courseId: String): Flow<List<CourseAccessCode>> = callbackFlow {
        if (courseId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val reg = codesCol
            .whereEqualTo("courseId", courseId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    runCatching {
                        @Suppress("UNCHECKED_CAST")
                        val usedList = (doc.get("usedBy") as? List<*>)
                            ?.mapNotNull { it as? String }
                            .orEmpty()
                        CourseAccessCode(
                            code = doc.getString("code").orEmpty().ifBlank { doc.id },
                            courseId = doc.getString("courseId").orEmpty(),
                            maxUses = (doc.getLong("maxUses") ?: 1L).toInt(),
                            usedCount = (doc.getLong("usedCount") ?: 0L).toInt(),
                            usedBy = usedList,
                            active = doc.getBoolean("active") ?: true,
                            note = doc.getString("note").orEmpty(),
                            createdAtMs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.toDate()?.time ?: 0L,
                            updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.toDate()?.time ?: 0L,
                        )
                    }.getOrNull()
                }.sortedWith(compareByDescending<CourseAccessCode> { it.isUsable }.thenByDescending { it.createdAtMs })
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeUserEnrollments(userId: String): Flow<Set<String>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptySet())
            awaitClose {}
            return@callbackFlow
        }
        val reg = db.collection("users")
            .document(userId)
            .collection("course_enrollments")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val enrolledCourseIds = snapshot?.documents.orEmpty()
                    .mapNotNull { doc -> doc.getString("courseId")?.ifBlank { doc.id } ?: doc.id }
                    .toSet()
                trySend(enrolledCourseIds)
            }
        awaitClose { reg.remove() }
    }

    suspend fun generateCodes(
        courseId: String,
        count: Int,
        maxUsesPerCode: Int = 1,
        note: String = "",
        customCode: String = "",
    ): Result<List<String>> = try {
        val safeCourseId = courseId.trim()
        require(safeCourseId.isNotBlank()) { "اختار الكورس الأول." }
        val safeMaxUses = maxUsesPerCode.coerceIn(1, 5000)
        val safeNote = note.trim().take(160)

        val toCreate = if (customCode.isNotBlank()) {
            val normalized = normalizeCode(customCode)
            require(normalized.matches(Regex("^[A-Z0-9_-]{4,40}$"))) {
                "الكود لازم يكون حروف إنجليزية وأرقام وشرطة (-) فقط (من 4 إلى 40 حرف)."
            }
            val existing = codesCol.document(normalized).get().await()
            require(!existing.exists()) { "الكود ده موجود بالفعل، جرّب كود تاني." }
            listOf(normalized)
        } else {
            val target = count.coerceIn(1, 50)
            buildList {
                var attempts = 0
                while (size < target && attempts < target * 4) {
                    attempts++
                    val candidate = generateRandomCode("BAC")
                    if (candidate !in this) add(candidate)
                }
            }
        }

        val batch = db.batch()
        toCreate.forEach { code ->
            val ref = codesCol.document(code)
            batch.set(
                ref,
                buildMap<String, Any> {
                    put("code", code)
                    put("courseId", safeCourseId)
                    put("maxUses", safeMaxUses)
                    put("usedCount", 0)
                    put("usedBy", emptyList<String>())
                    put("active", true)
                    if (safeNote.isNotBlank()) put("note", safeNote)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                },
            )
        }
        batch.commit().await()
        Result.success(toCreate)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "course_codes")
        Result.failure(e)
    }

    suspend fun toggleCodeActive(code: String, active: Boolean): Result<Unit> = try {
        codesCol.document(normalizeCode(code)).update(
            mapOf(
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "course_codes/$code")
        Result.failure(e)
    }

    suspend fun deleteCode(code: String): Result<Unit> = try {
        codesCol.document(normalizeCode(code)).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "course_codes/$code")
        Result.failure(e)
    }

    suspend fun redeemCode(
        userId: String,
        courseId: String,
        rawCode: String,
    ): Result<CourseEnrollment> = try {
        require(userId.isNotBlank()) { "لازم تسجّل دخولك بحساب جوجل الأول." }
        val normalized = normalizeCode(rawCode)
        require(normalized.matches(Regex("^[A-Z0-9_-]{4,40}$"))) {
            "اكتب كود التفعيل بشكل صحيح (حروف إنجليزية وأرقام وشرطة مثل BAC-ABCD-1234)."
        }

        val codeRef = codesCol.document(normalized)
        val enrollmentRef = db.collection("users")
            .document(userId)
            .collection("course_enrollments")
            .document(courseId)

        db.runTransaction { tx ->
            val snap = tx.get(codeRef)
            if (!snap.exists()) {
                throw IllegalStateException("الكود ده غير صحيح أو مش موجود. اتأكد من الحروف وجرّب تاني.")
            }
            val codeCourseId = snap.getString("courseId").orEmpty()
            if (codeCourseId != courseId) {
                throw IllegalStateException("الكود ده مخصص لكورس تاني، مش الكورس ده.")
            }
            val active = snap.getBoolean("active") ?: false
            if (!active) {
                throw IllegalStateException("الكود ده موقوف حالياً. تواصل مع الدعم الفني.")
            }
            val maxUses = (snap.getLong("maxUses") ?: 1L).toInt()
            val usedCount = (snap.getLong("usedCount") ?: 0L).toInt()
            @Suppress("UNCHECKED_CAST")
            val usedBy = (snap.get("usedBy") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            if (userId in usedBy) {
                throw IllegalStateException("أنت فعّلت الكود ده قبل كده بالفعل.")
            }
            if (usedCount >= maxUses) {
                throw IllegalStateException("الكود ده اتستخدم قبل كده ووصل للحد الأقصى.")
            }
            tx.update(
                codeRef,
                mapOf(
                    "usedCount" to usedCount + 1,
                    "usedBy" to FieldValue.arrayUnion(userId),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            tx.set(
                enrollmentRef,
                mapOf(
                    "userId" to userId,
                    "courseId" to courseId,
                    "codeId" to normalized,
                    "code" to normalized,
                    "redeemedAt" to FieldValue.serverTimestamp(),
                ),
            )
        }.await()

        Result.success(
            CourseEnrollment(
                userId = userId,
                courseId = courseId,
                codeId = normalized,
                code = normalized,
                redeemedAtMs = System.currentTimeMillis(),
            ),
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "course_codes")
        Result.failure(e)
    }

    // ---------- فتح الكورس يدوياً لأي طالب بدون كود (للإدارة فقط) ----------

    fun observeManualGrantsForCourse(courseId: String): Flow<List<CourseManualGrant>> = callbackFlow {
        if (courseId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val reg = db.collection("course_grants")
            .whereEqualTo("courseId", courseId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    runCatching {
                        CourseManualGrant(
                            id = doc.id,
                            courseId = doc.getString("courseId").orEmpty(),
                            userId = doc.getString("userId").orEmpty(),
                            userName = doc.getString("userName").orEmpty(),
                            userEmail = doc.getString("userEmail").orEmpty(),
                            note = doc.getString("note").orEmpty(),
                            grantedAtMs = doc.getTimestamp("grantedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.toDate()?.time ?: 0L,
                        )
                    }.getOrNull()
                }.sortedByDescending { it.grantedAtMs }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun grantCourseWithoutCode(
        courseId: String,
        targetUserId: String,
        userName: String = "",
        userEmail: String = "",
        note: String = "",
    ): Result<Unit> = try {
        val safeCourseId = courseId.trim()
        val safeUserId = targetUserId.trim()
        require(safeCourseId.isNotBlank()) { "اختار الكورس الأول." }
        require(safeUserId.isNotBlank()) { "اختار الطالب أو اكتب معرّف الحساب (UID)." }
        require(safeUserId.matches(Regex("^[a-zA-Z0-9_-]{1,128}$"))) {
            "معرّف الطالب غير صالح."
        }
        val safeName = userName.trim().take(80)
        val safeEmail = userEmail.trim().take(120)
        val safeNote = note.trim().take(160)

        val grantId = "${safeCourseId}__${safeUserId}"
        val grantRef = db.collection("course_grants").document(grantId)
        val enrollmentRef = db.collection("users")
            .document(safeUserId)
            .collection("course_enrollments")
            .document(safeCourseId)

        val batch = db.batch()
        batch.set(
            enrollmentRef,
            buildMap<String, Any> {
                put("userId", safeUserId)
                put("courseId", safeCourseId)
                put("codeId", "ADMIN_GRANT")
                put("code", "ADMIN_GRANT")
                put("grantType", "ADMIN_GRANT")
                put("redeemedAt", FieldValue.serverTimestamp())
            },
        )
        batch.set(
            grantRef,
            buildMap<String, Any> {
                put("courseId", safeCourseId)
                put("userId", safeUserId)
                if (safeName.isNotBlank()) put("userName", safeName)
                if (safeEmail.isNotBlank()) put("userEmail", safeEmail)
                if (safeNote.isNotBlank()) put("note", safeNote)
                put("grantedAt", FieldValue.serverTimestamp())
            },
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "course_grants")
        Result.failure(e)
    }

    suspend fun revokeManualGrant(courseId: String, targetUserId: String): Result<Unit> = try {
        val safeCourseId = courseId.trim()
        val safeUserId = targetUserId.trim()
        val grantId = "${safeCourseId}__${safeUserId}"
        val grantRef = db.collection("course_grants").document(grantId)
        val enrollmentRef = db.collection("users")
            .document(safeUserId)
            .collection("course_enrollments")
            .document(safeCourseId)

        val batch = db.batch()
        batch.delete(enrollmentRef)
        batch.delete(grantRef)
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "course_grants")
        Result.failure(e)
    }

    companion object {
        fun create(db: FirebaseFirestore): CourseCodeRepository = CourseCodeRepository(db)
    }
}

data class CourseManualGrant(
    val id: String = "",
    val courseId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val note: String = "",
    val grantedAtMs: Long = 0L,
)
