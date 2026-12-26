package com.example.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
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
)

class CourseRepository(private val db: FirebaseFirestore) {

    private val coursesCollection = db.collection("courses")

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
                    )
                }.getOrNull()
            }.sortedWith(compareBy({ it.order }, { it.title }))
            trySend(courses)
        }
        awaitClose { registration.remove() }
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
    ): Result<String> = runCatching {
        val doc = coursesCollection.document()
        doc.set(
            buildMap<String, Any> {
                put("title", title.trim())
                put("subject", subject.trim())
                if (!description.isNullOrBlank()) put("description", description.trim())
                put("order", order)
                if (!coverUrl.isNullOrBlank()) put("coverUrl", coverUrl)
                if (!coverData.isNullOrBlank()) put("coverData", coverData)
                if (!teacherName.isNullOrBlank()) put("teacherName", teacherName.trim())
                if (!teacherBio.isNullOrBlank()) put("teacherBio", teacherBio.trim())
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            },
        ).await()
        doc.id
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
    ): Result<Unit> = runCatching {
        val payload = buildMap<String, Any> {
            if (title != null) put("title", title.trim())
            if (subject != null) put("subject", subject.trim())
            if (description != null) put("description", description.trim())
            if (order != null) put("order", order)
            if (coverUrl != null) put("coverUrl", coverUrl)
            if (coverData != null) put("coverData", coverData)
            if (teacherName != null) put("teacherName", teacherName.trim())
            if (teacherBio != null) put("teacherBio", teacherBio.trim())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        coursesCollection.document(courseId).update(payload).await()
        Unit
    }

    suspend fun deleteCourse(courseId: String): Result<Unit> = runCatching {
        coursesCollection.document(courseId).delete().await()
        Unit
    }

    suspend fun applyCourseOrder(ordered: List<VideoCourse>): Result<Unit> = runCatching {
        ordered.forEachIndexed { index, course ->
            coursesCollection.document(course.id).update(
                mapOf("order" to index, "updatedAt" to FieldValue.serverTimestamp()),
            ).await()
        }
        Unit
    }

    companion object {
        fun create(db: FirebaseFirestore): CourseRepository = CourseRepository(db)
    }
}
