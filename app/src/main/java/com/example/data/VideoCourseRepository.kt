package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await

/**
 * وحدة جوه كورس المادة: «الوحدة الأولى — التفاضل» مثلًا.
 *
 * الفيديوهات بتترتب جوه الوحدة بحقل order على الدرس، والوحدة نفسها بحقل order
 * على الوحدة. المجموعة اسمها video_units، والـ id هو نفسه اللي الدرس بيشاور عليه
 * في unitId.
 */
data class VideoUnit(
    val id: String = "",
    /** الكورس اللي الوحدة جواه (courses). */
    val courseId: String = "",
    val subject: String = "",
    val title: String = "",
    val order: Int = 0,
)

/**
 * قراءة وحدات الكورسات. الكتابة (إضافة/تعديل/ترتيب) بتيجي في المرحلة التانية من
 * لوحة التحكم، فالمكان ده للقراءة بس دلوقتي.
 */
class VideoCourseRepository(private val db: FirebaseFirestore) {

    private val unitsCollection = db.collection("video_units")

    fun observeUnits(): Flow<List<VideoUnit>> = callbackFlow {
        val registration = unitsCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val units = snapshot?.documents.orEmpty().mapNotNull { doc ->
                runCatching {
                    VideoUnit(
                        id = doc.id,
                        courseId = doc.getString("courseId").orEmpty(),
                        subject = doc.getString("subject").orEmpty(),
                        title = doc.getString("title").orEmpty().ifBlank { "بدون عنوان" },
                        order = (doc.getLong("order") ?: 0L).toInt(),
                    )
                }.getOrNull()
            }.sortedWith(compareBy({ it.order }, { it.title }))
            trySend(units)
        }
        awaitClose { registration.remove() }
    }

    // ---------- الكتابة (لوحة التحكم) ----------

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

    suspend fun createUnit(subject: String, title: String, order: Int, courseId: String = ""): Result<String> = try {
        val doc = unitsCollection.document()
        val payload = mapOf(
            "subject" to subject.trim().take(80),
            "courseId" to courseId.trim().take(128),
            "title" to title.trim().take(160),
            "order" to order.coerceAtLeast(0),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        withAuthRetry { doc.set(payload).await() }
        Result.success(doc.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "video_units")
        Result.failure(e)
    }

    suspend fun updateUnit(unitId: String, title: String? = null, order: Int? = null): Result<Unit> = try {
        val payload = buildMap<String, Any> {
            if (title != null) put("title", title.trim().take(160))
            if (order != null) put("order", order.coerceAtLeast(0))
            put("updatedAt", FieldValue.serverTimestamp())
        }
        withAuthRetry { unitsCollection.document(unitId).update(payload).await() }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "video_units/$unitId")
        Result.failure(e)
    }

    suspend fun deleteUnit(unitId: String): Result<Unit> = try {
        withAuthRetry { unitsCollection.document(unitId).delete().await() }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "video_units/$unitId")
        Result.failure(e)
    }

    /** يربط الوحدة بكورس معيّن. */
    suspend fun setUnitCourse(unitId: String, courseId: String, order: Int? = null): Result<Unit> = try {
        val payload = buildMap<String, Any> {
            put("courseId", courseId.trim().take(128))
            if (order != null) put("order", order.coerceAtLeast(0))
            put("updatedAt", FieldValue.serverTimestamp())
        }
        withAuthRetry { unitsCollection.document(unitId).update(payload).await() }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "video_units/$unitId")
        Result.failure(e)
    }

    /** ترتيب جديد لمجموعة وحدات مرة واحدة (Chunked Atomic Batch). */
    suspend fun applyUnitOrder(ordered: List<VideoUnit>): Result<Unit> = try {
        if (ordered.isNotEmpty()) {
            withAuthRetry {
                ordered.mapIndexed { index, unit -> unit to index }.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { (unit, index) ->
                        batch.update(
                            unitsCollection.document(unit.id),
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
        handleFirestoreError(e, OperationType.UPDATE, "video_units")
        Result.failure(e)
    }

    companion object {
        fun create(db: FirebaseFirestore): VideoCourseRepository = VideoCourseRepository(db)
    }
}

/**
 * بيرتّب فيديوهات مادة واحدة على وحداتها.
 *
 * أي فيديو مالوش unitId (أو unitId بتاع وحدة مش موجودة) بيتجمّع في مجموعة
 * «دروس من غير وحدة» في الآخر، عشان محدش يختفي من الشاشة.
 */
fun groupVideosByUnit(
    videos: List<StudyVideo>,
    units: List<VideoUnit>,
): List<Pair<VideoUnit?, List<StudyVideo>>> {
    val byUnit = videos.groupBy { it.unitId.orEmpty() }
    val result = ArrayList<Pair<VideoUnit?, List<StudyVideo>>>()
    units.forEach { unit ->
        val list = byUnit[unit.id].orEmpty()
        if (list.isNotEmpty()) {
            result.add(unit to list.sortedWith(compareBy({ it.order }, { it.title })))
        }
    }
    val known = units.map { it.id }.toSet()
    val loose = videos.filter { it.unitId.isNullOrBlank() || it.unitId !in known }
    if (loose.isNotEmpty()) {
        result.add(null to loose.sortedWith(compareBy({ it.order }, { it.title })))
    }
    return result
}
