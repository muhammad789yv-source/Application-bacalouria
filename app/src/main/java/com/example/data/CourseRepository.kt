package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * كورس الفيديوهات: كيان له اسمه الخاص ومادته وغلافه.
 *
 * المادة بقت مجرد تصنيف، والكورس هو اللي بيتفتح للطالب: كورس «مراجعة التفاضل»
 * مثلًا جوه مادة الرياضيات، وجواه وحدات، وكل وحدة فيها دروس (فيديوهات).
 * الغلاف بيتخزّن على الكورس نفسه (coverUrl رابط، أو coverData صورة مضغوطة
 * base64 لحد ما السيرفر يبقى عنده مسار أغلفة للكورسات).
 */
data class CourseAttachment(
    val id: String = "",
    val title: String = "",
    val url: String = "",
    val blobId: String = "",
    val fileName: String = "",
    val mimeType: String = "",
    val sizeLabel: String = "",
    val createdAtMs: Long = 0L,
) {
    val isUploadedFile: Boolean get() = blobId.isNotBlank()
    val isPdf: Boolean
        get() = mimeType.contains("pdf", ignoreCase = true) ||
            fileName.endsWith(".pdf", ignoreCase = true) ||
            url.substringBefore('?').endsWith(".pdf", ignoreCase = true)
    val isYouTubeChannelOrLink: Boolean
        get() = url.contains("youtube.com", ignoreCase = true) ||
            url.contains("youtu.be", ignoreCase = true)
}

data class VideoCourse(
    val id: String = "",
    val title: String = "",
    val subject: String = "",
    val description: String = "",
    val coverUrl: String = "",
    val coverData: String = "",
    /** اسم المدرس/المرشد ووصفه المختصر — بيتعرضوا في كارت المدرس جوه شاشة الكورس. */
    val teacherName: String = "",
    val teacherBio: String = "",
    val order: Int = 0,
    /** ملفات وملازم وروابط الكورس القابلة للفتح أو التحميل للطالب. */
    val attachments: List<CourseAttachment> = emptyList(),
    /** هل الكورس مدفوع ويحتاج كود تفعيل؟ (مخزن في Firestore باسم paid). */
    val paid: Boolean = false,
    /** نص السعر المعروض للطالب مثل «١٥٠ جنيه» أو «باقة الترم». */
    val priceLabel: String = "",
    /** وسيلة التواصل أو تعليمات الحصول على كود التفعيل. */
    val purchaseContact: String = "",
    /** قفل الدروس بالتسلسل: لا يفتح الدرس التالي قبل إتمام المحاضرة السابقة. */
    val sequentialLock: Boolean = false,
)

class CourseRepository(private val db: FirebaseFirestore) {

    private val coursesCollection = db.collection("courses")

    @Suppress("UNCHECKED_CAST")
    private fun parseAttachments(raw: Any?): List<CourseAttachment> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { entry ->
            val map = entry as? Map<String, Any?> ?: return@mapNotNull null
            val id = (map["id"] as? String).orEmpty().ifBlank { return@mapNotNull null }
            CourseAttachment(
                id = id,
                title = (map["title"] as? String).orEmpty().ifBlank { "ملف مرفق" },
                url = (map["url"] as? String).orEmpty(),
                blobId = (map["blobId"] as? String).orEmpty(),
                fileName = (map["fileName"] as? String).orEmpty(),
                mimeType = (map["mimeType"] as? String).orEmpty(),
                sizeLabel = (map["sizeLabel"] as? String).orEmpty(),
                createdAtMs = (map["createdAtMs"] as? Number)?.toLong() ?: 0L,
            )
        }.sortedByDescending { it.createdAtMs }
    }

    private fun CourseAttachment.toFirestoreMap(): Map<String, Any> = buildMap {
        put("id", id)
        put("title", title.trim())
        if (url.isNotBlank()) put("url", url.trim())
        if (blobId.isNotBlank()) put("blobId", blobId.trim())
        if (fileName.isNotBlank()) put("fileName", fileName.trim())
        if (mimeType.isNotBlank()) put("mimeType", mimeType.trim())
        if (sizeLabel.isNotBlank()) put("sizeLabel", sizeLabel.trim())
        put("createdAtMs", createdAtMs)
    }

    fun observeCourses(): Flow<List<VideoCourse>> = callbackFlow {
        val registration = coursesCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val courses = snapshot?.documents.orEmpty().mapNotNull { doc ->
                runCatching {
                    VideoCourse(
                        id = doc.id,
                        title = doc.getString("title").orEmpty().ifBlank { "كورس" },
                        subject = doc.getString("subject").orEmpty(),
                        description = doc.getString("description").orEmpty(),
                        coverUrl = doc.getString("coverUrl").orEmpty(),
                        coverData = doc.getString("coverData").orEmpty(),
                        teacherName = doc.getString("teacherName").orEmpty(),
                        teacherBio = doc.getString("teacherBio").orEmpty(),
                        order = (doc.getLong("order") ?: 0L).toInt(),
                        attachments = parseAttachments(doc.get("files")),
                        paid = doc.getBoolean("paid") ?: false,
                        priceLabel = doc.getString("priceLabel").orEmpty(),
                        purchaseContact = doc.getString("purchaseContact").orEmpty(),
                        sequentialLock = doc.getBoolean("sequentialLock") ?: false,
                    )
                }.getOrNull()
            }.sortedWith(compareBy({ it.order }, { it.title }))
            trySend(courses)
        }
        awaitClose { registration.remove() }
    }

    private suspend fun <T> withAuthRetry(block: suspend () -> T): T {
        return try {
            block()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                e.code == FirebaseFirestoreException.Code.UNAUTHENTICATED ||
                e.code == FirebaseFirestoreException.Code.UNAVAILABLE
            ) {
                runCatching { Firebase.auth.currentUser?.getIdToken(true)?.await() }
                block()
            } else {
                throw e
            }
        }
    }

    suspend fun createCourse(
        title: String,
        subject: String,
        order: Int,
        coverUrl: String? = null,
        coverData: String? = null,
        description: String? = null,
        teacherName: String? = null,
        teacherBio: String? = null,
        attachments: List<CourseAttachment> = emptyList(),
        paid: Boolean = false,
        priceLabel: String = "",
        purchaseContact: String = "",
        sequentialLock: Boolean = false,
    ): Result<String> = try {
        val cleanTitle = title.trim().take(160)
        require(cleanTitle.isNotEmpty()) { "اكتب عنوان الكورس أولاً." }
        val cleanCoverData = coverData?.trim().orEmpty()
        require(cleanCoverData.length <= 500_000) {
            "صورة غلاف الكورس كبيرة جداً. اختر صورة أصغر ثم حاول مرة أخرى."
        }
        val cleanCoverUrl = coverUrl?.trim().orEmpty().let { raw ->
            when {
                raw.isEmpty() -> ""
                raw.startsWith("https://", ignoreCase = true) || raw.startsWith("http://", ignoreCase = true) -> raw
                else -> "https://$raw"
            }
        }
        val doc = coursesCollection.document()
        val payload = buildMap<String, Any> {
            put("title", cleanTitle)
            put("subject", subject.trim().take(80))
            if (!description.isNullOrBlank()) put("description", description.trim().take(2000))
            put("order", order.coerceAtLeast(0))
            if (cleanCoverUrl.isNotBlank()) put("coverUrl", cleanCoverUrl.take(800))
            if (cleanCoverData.isNotBlank()) put("coverData", cleanCoverData)
            if (!teacherName.isNullOrBlank()) put("teacherName", teacherName.trim().take(100))
            if (!teacherBio.isNullOrBlank()) put("teacherBio", teacherBio.trim().take(600))
            if (attachments.isNotEmpty()) put("files", attachments.take(100).map { it.toFirestoreMap() })
            put("paid", paid)
            put("sequentialLock", sequentialLock)
            if (priceLabel.isNotBlank()) put("priceLabel", priceLabel.trim().take(80))
            if (purchaseContact.isNotBlank()) put("purchaseContact", purchaseContact.trim().take(400))
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        withAuthRetry { doc.set(payload).await() }
        Result.success(doc.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "courses")
        Result.failure(e)
    }

    suspend fun updateCourse(
        courseId: String,
        title: String? = null,
        subject: String? = null,
        order: Int? = null,
        coverUrl: String? = null,
        coverData: String? = null,
        description: String? = null,
        teacherName: String? = null,
        teacherBio: String? = null,
        paid: Boolean? = null,
        priceLabel: String? = null,
        purchaseContact: String? = null,
        sequentialLock: Boolean? = null,
    ): Result<Unit> = try {
        val payload = buildMap<String, Any> {
            if (title != null) put("title", title.trim().take(160))
            if (subject != null) put("subject", subject.trim().take(80))
            if (description != null) put("description", description.trim().take(2000))
            if (order != null) put("order", order.coerceAtLeast(0))
            if (coverUrl != null) {
                val trimmed = coverUrl.trim()
                val normalized = when {
                    trimmed.isEmpty() -> ""
                    trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true) -> trimmed
                    else -> "https://$trimmed"
                }
                put("coverUrl", normalized.take(800))
            }
            if (coverData != null) {
                val clean = coverData.trim()
                require(clean.length <= 500_000) {
                    "صورة غلاف الكورس كبيرة جداً. اختر صورة أصغر ثم حاول مرة أخرى."
                }
                put("coverData", clean)
            }
            if (teacherName != null) put("teacherName", teacherName.trim().take(100))
            if (teacherBio != null) put("teacherBio", teacherBio.trim().take(600))
            if (paid != null) put("paid", paid)
            if (sequentialLock != null) put("sequentialLock", sequentialLock)
            if (priceLabel != null) put("priceLabel", priceLabel.trim().take(80))
            if (purchaseContact != null) put("purchaseContact", purchaseContact.trim().take(400))
            put("updatedAt", FieldValue.serverTimestamp())
        }
        withAuthRetry { coursesCollection.document(courseId).update(payload).await() }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "courses/$courseId")
        Result.failure(e)
    }

    suspend fun setCourseAttachments(
        courseId: String,
        attachments: List<CourseAttachment>,
    ): Result<Unit> = try {
        withAuthRetry {
            coursesCollection.document(courseId).update(
                mapOf(
                    "files" to attachments.take(100).map { it.toFirestoreMap() },
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "courses/$courseId")
        Result.failure(e)
    }

    suspend fun deleteCourse(courseId: String): Result<Unit> = try {
        withAuthRetry { coursesCollection.document(courseId).delete().await() }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "courses/$courseId")
        Result.failure(e)
    }

    suspend fun applyCourseOrder(ordered: List<VideoCourse>): Result<Unit> = try {
        if (ordered.isNotEmpty()) {
            withAuthRetry {
                ordered.mapIndexed { index, course -> course to index }.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { (course, index) ->
                        batch.update(
                            coursesCollection.document(course.id),
                            mapOf("order" to index, "updatedAt" to FieldValue.serverTimestamp()),
                        )
                    }
                    batch.commit().await()
                }
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "courses")
        Result.failure(e)
    }

    companion object {
        fun create(db: FirebaseFirestore): CourseRepository = CourseRepository(db)
    }
}
