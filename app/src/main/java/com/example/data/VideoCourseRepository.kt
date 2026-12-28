package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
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

    suspend fun createUnit(subject: String, title: String, order: Int, courseId: String = ""): Result<String> = runCatching {
        val doc = unitsCollection.document()
        doc.set(
            mapOf(
                "subject" to subject.trim(),
                "courseId" to courseId.trim(),
                "title" to title.trim(),
                "order" to order,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        doc.id
    }

    suspend fun updateUnit(unitId: String, title: String? = null, order: Int? = null): Result<Unit> = runCatching {
        val payload = buildMap<String, Any> {
            if (title != null) put("title", title.trim())
            if (order != null) put("order", order)
            put("updatedAt", FieldValue.serverTimestamp())
        }
        unitsCollection.document(unitId).update(payload).await()
        Unit
    }

    suspend fun deleteUnit(unitId: String): Result<Unit> = runCatching {
        unitsCollection.document(unitId).delete().await()
        Unit
    }

    /** يربط الوحدة بكورس معيّن. */
    suspend fun setUnitCourse(unitId: String, courseId: String, order: Int? = null): Result<Unit> = runCatching {
        val payload = buildMap<String, Any> {
            put("courseId", courseId)
            if (order != null) put("order", order)
            put("updatedAt", FieldValue.serverTimestamp())
        }
        unitsCollection.document(unitId).update(payload).await()
        Unit
    }

    /** ترتيب جديد لمجموعة وحدات مرة واحدة (Atomic Batch). */
    suspend fun applyUnitOrder(ordered: List<VideoUnit>): Result<Unit> = runCatching {
        if (ordered.isEmpty()) return@runCatching
        val batch = db.batch()
        ordered.forEachIndexed { index, unit ->
            batch.update(
                unitsCollection.document(unit.id),
                mapOf("order" to index, "updatedAt" to FieldValue.serverTimestamp()),
            )
        }
        batch.commit().await()
        Unit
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
