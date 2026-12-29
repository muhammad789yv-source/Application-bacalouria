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
import kotlin.math.roundToInt

/**
 * كوبون خصم للكورسات المدفوعة:
 * - يدعم نسبة مئوية (PERCENT) حتى 100% أو مبلغ ثابت بالجنيه (FIXED).
 * - يمكن تحديده لكورس معين أو لكل الكورسات (courseId = "ALL").
 */
data class CourseCoupon(
    val code: String = "",
    val courseId: String = "ALL",
    val discountType: String = "PERCENT", // "PERCENT" or "FIXED"
    val discountValue: Int = 10,
    val maxUses: Int = 100,
    val usedCount: Int = 0,
    val usedBy: List<String> = emptyList(),
    val active: Boolean = true,
    val note: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
) {
    val isAllCourses: Boolean get() = courseId.isBlank() || courseId == "ALL"
    val isExhausted: Boolean get() = usedCount >= maxUses
    val isUsable: Boolean get() = active && !isExhausted
    val isHundredPercentFree: Boolean get() = discountType == "PERCENT" && discountValue >= 100

    fun appliesTo(targetCourseId: String): Boolean =
        isAllCourses || courseId == targetCourseId

    fun discountLabel(): String = if (discountType == "FIXED") {
        "خصم $discountValue جنيه"
    } else {
        "خصم $discountValue%"
    }

    fun computeFinalPrice(originalPrice: Int): Int {
        if (originalPrice <= 0) return 0
        return if (discountType == "FIXED") {
            (originalPrice - discountValue).coerceAtLeast(0)
        } else {
            val pct = discountValue.coerceIn(1, 100)
            (originalPrice * (100 - pct) / 100.0).roundToInt().coerceAtLeast(0)
        }
    }
}

class CourseCouponRepository(private val db: FirebaseFirestore) {

    private val couponsCol = db.collection("course_coupons")
    private val random = SecureRandom()

    fun normalizeCode(raw: String): String =
        raw.trim().uppercase().replace(Regex("\\s+"), "")

    fun generateRandomCoupon(prefix: String = "SAVE"): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val body = buildString(4) {
            repeat(4) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
        val safePrefix = prefix.trim().uppercase().replace(Regex("[^A-Z0-9]"), "").ifBlank { "SAVE" }.take(6)
        return "$safePrefix$body"
    }

    private fun parseCoupon(doc: DocumentSnapshot): CourseCoupon? = runCatching {
        @Suppress("UNCHECKED_CAST")
        val usedList = (doc.get("usedBy") as? List<*>)
            ?.mapNotNull { it as? String }
            .orEmpty()
        CourseCoupon(
            code = doc.getString("code").orEmpty().ifBlank { doc.id },
            courseId = doc.getString("courseId").orEmpty().ifBlank { "ALL" },
            discountType = doc.getString("discountType").orEmpty().ifBlank { "PERCENT" },
            discountValue = (doc.getLong("discountValue") ?: 10L).toInt(),
            maxUses = (doc.getLong("maxUses") ?: 100L).toInt(),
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

    fun observeAllCoupons(): Flow<List<CourseCoupon>> = callbackFlow {
        val reg = couponsCol.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "course_coupons")
                close(error)
                return@addSnapshotListener
            }
            val list = snapshot?.documents.orEmpty()
                .mapNotNull(::parseCoupon)
                .sortedWith(compareByDescending<CourseCoupon> { it.isUsable }.thenByDescending { it.createdAtMs })
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun lookupCoupon(
        rawCode: String,
        courseId: String,
        userId: String = "",
    ): Result<CourseCoupon> = try {
        val normalized = normalizeCode(rawCode)
        require(normalized.matches(Regex("^[A-Z0-9_-]{3,40}$"))) {
            "اكتب كود الكوبون بشكل صحيح (حروف إنجليزية وأرقام فقط، 3 أحرف على الأقل)."
        }
        val snap = couponsCol.document(normalized).get().await()
        if (!snap.exists()) {
            throw IllegalStateException("كوبون الخصم غير موجود. تأكد من الكود وحاول مرة أخرى.")
        }
        val coupon = parseCoupon(snap)
            ?: throw IllegalStateException("تعذر قراءة بيانات الكوبون.")
        if (!coupon.active) {
            throw IllegalStateException("هذا الكوبون موقوف حالياً.")
        }
        if (!coupon.appliesTo(courseId)) {
            throw IllegalStateException("هذا الكوبون مخصص لكورس آخر.")
        }
        if (userId.isNotBlank() && userId in coupon.usedBy) {
            throw IllegalStateException("لقد استخدمت هذا الكوبون من قبل.")
        }
        if (coupon.isExhausted) {
            throw IllegalStateException("انتهى عدد مرات استخدام هذا الكوبون.")
        }
        Result.success(coupon)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun createCoupon(
        customCode: String,
        courseId: String,
        discountType: String,
        discountValue: Int,
        maxUses: Int,
        note: String = "",
    ): Result<CourseCoupon> = try {
        val normalized = if (customCode.isBlank()) {
            generateRandomCoupon("SAVE")
        } else {
            normalizeCode(customCode)
        }
        require(normalized.matches(Regex("^[A-Z0-9_-]{3,40}$"))) {
            "كود الكوبون لازم يكون حروف إنجليزية وأرقام وشرطة (-) فقط (3 إلى 40 حرف)."
        }
        val safeType = if (discountType == "FIXED") "FIXED" else "PERCENT"
        val safeValue = if (safeType == "PERCENT") {
            require(discountValue in 1..100) { "نسبة الخصم لازم تكون بين 1% و100%." }
            discountValue
        } else {
            require(discountValue in 1..100000) { "مبلغ الخصم لازم يكون أكبر من 0." }
            discountValue
        }
        val safeMaxUses = maxUses.coerceIn(1, 10000)
        val safeCourseId = courseId.trim().ifBlank { "ALL" }
        val safeNote = note.trim().take(160)

        val ref = couponsCol.document(normalized)
        if (ref.get().await().exists()) {
            throw IllegalStateException("الكوبون $normalized موجود بالفعل، جرّب اسماً آخر.")
        }

        val payload = buildMap<String, Any> {
            put("code", normalized)
            put("courseId", safeCourseId)
            put("discountType", safeType)
            put("discountValue", safeValue)
            put("maxUses", safeMaxUses)
            put("usedCount", 0)
            put("usedBy", emptyList<String>())
            put("active", true)
            if (safeNote.isNotBlank()) put("note", safeNote)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        ref.set(payload).await()
        Result.success(
            CourseCoupon(
                code = normalized,
                courseId = safeCourseId,
                discountType = safeType,
                discountValue = safeValue,
                maxUses = safeMaxUses,
                note = safeNote,
                createdAtMs = System.currentTimeMillis(),
            ),
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "course_coupons")
        Result.failure(e)
    }

    suspend fun toggleCouponActive(code: String, active: Boolean): Result<Unit> = try {
        couponsCol.document(normalizeCode(code)).update(
            mapOf(
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "course_coupons/$code")
        Result.failure(e)
    }

    suspend fun deleteCoupon(code: String): Result<Unit> = try {
        couponsCol.document(normalizeCode(code)).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "course_coupons/$code")
        Result.failure(e)
    }

    /**
     * تفعيل فوري للكورس بكوبون خصم 100% — يتحقق من القاعدة في Firestore بشكل ذري وآمن.
     */
    suspend fun redeemHundredPercentCoupon(
        userId: String,
        courseId: String,
        rawCode: String,
    ): Result<CourseEnrollment> = try {
        require(userId.isNotBlank()) { "لازم تسجّل دخولك بحساب جوجل الأول." }
        val normalized = normalizeCode(rawCode)
        require(normalized.matches(Regex("^[A-Z0-9_-]{3,40}$"))) {
            "اكتب كود الكوبون بشكل صحيح (حروف إنجليزية وأرقام فقط، 3 أحرف على الأقل)."
        }

        val couponRef = couponsCol.document(normalized)
        val enrollmentRef = db.collection("users")
            .document(userId)
            .collection("course_enrollments")
            .document(courseId)

        db.runTransaction { tx ->
            val snap = tx.get(couponRef)
            if (!snap.exists()) {
                throw IllegalStateException("كوبون الخصم غير موجود. تأكد من الكود وحاول مرة أخرى.")
            }
            val coupon = parseCoupon(snap)
                ?: throw IllegalStateException("تعذر قراءة بيانات الكوبون.")
            if (!coupon.active) {
                throw IllegalStateException("هذا الكوبون موقوف حالياً.")
            }
            if (!coupon.appliesTo(courseId)) {
                throw IllegalStateException("هذا الكوبون مخصص لكورس آخر.")
            }
            if (userId in coupon.usedBy) {
                throw IllegalStateException("لقد استخدمت هذا الكوبون من قبل.")
            }
            if (coupon.isExhausted) {
                throw IllegalStateException("انتهى عدد مرات استخدام هذا الكوبون.")
            }
            if (!coupon.isHundredPercentFree) {
                throw IllegalStateException("هذا الكوبون لا يمنح خصم 100% — استخدمه لحساب السعر المخفّض عند الدفع.")
            }
            tx.update(
                couponRef,
                mapOf(
                    "usedCount" to coupon.usedCount + 1,
                    "usedBy" to FieldValue.arrayUnion(userId),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            tx.set(
                enrollmentRef,
                mapOf(
                    "userId" to userId,
                    "courseId" to courseId,
                    "codeId" to coupon.code,
                    "code" to coupon.code,
                    "grantType" to "COUPON_100",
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
        handleFirestoreError(e, OperationType.UPDATE, "course_coupons")
        Result.failure(e)
    }

    companion object {
        fun create(db: FirebaseFirestore): CourseCouponRepository = CourseCouponRepository(db)
    }
}
