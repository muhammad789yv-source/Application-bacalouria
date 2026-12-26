package com.example.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * آخر درس فتحه الطالب.
 *
 * بيتحفظ على مستند المستخدم نفسه في Firestore: users/{uid} وحقل lastWatched،
 * فالطالب يلاقي «كمّل من حيث ما وقفت» على أي جهاز، مش على الموبايل ده بس.
 * مش بنخزّن هنا أي حاجة عن المحتوى نفسه — الفيديو والوحدة والكورس بأرقامهم.
 */
data class LastWatched(
    val videoId: String = "",
    val title: String = "",
    val unitId: String = "",
    val courseId: String = "",
    /** رابط غلاف الدرس لو موجود (مش صورة base64، عشان حجم المستند). */
    val coverUrl: String = "",
    val updatedAtMs: Long = 0L,
)

object LastWatchedStore {

    private const val USERS = "users"
    private const val FIELD = "lastWatched"

    private fun uidOrNull(): String? =
        FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() }

    private fun userDoc(uid: String) =
        FirebaseFirestore.getInstance().collection(USERS).document(uid)

    /** بيرجّع null لو مفيش حاجة محفوظة، أو لو مفيش مستخدم مسجّل، أو لو القراءة فشلت. */
    suspend fun load(): LastWatched? {
        val uid = uidOrNull() ?: return null
        return try {
            val snapshot = userDoc(uid).get().await()
            val raw = snapshot.get(FIELD) as? Map<*, *> ?: return null
            val videoId = (raw["videoId"] as? String).orEmpty()
            if (videoId.isBlank()) return null
            LastWatched(
                videoId = videoId,
                title = (raw["title"] as? String).orEmpty(),
                unitId = (raw["unitId"] as? String).orEmpty(),
                courseId = (raw["courseId"] as? String).orEmpty(),
                coverUrl = (raw["coverUrl"] as? String).orEmpty(),
                updatedAtMs = (raw["updatedAtMs"] as? Number)?.toLong() ?: 0L,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /** بيتنادى أول ما درس يتفتح. الفشل هنا مش بيوقف المشاهدة. */
    // آخر درس اتحفظ ووقته — عشان ما نكتبش نفس الدرس كل مرة يتفتح فيها.
    private var lastSavedId: String? = null
    private var lastSavedAtMs: Long = 0L

    suspend fun save(video: StudyVideo, courseId: String, coverUrl: String) {
        val uid = uidOrNull() ?: return
        if (video.id.isBlank()) return
        val now = System.currentTimeMillis()
        if (video.id == lastSavedId && now - lastSavedAtMs < 60_000L) return
        val payload = mapOf(
            "videoId" to video.id,
            "title" to video.title,
            "unitId" to video.unitId.orEmpty(),
            "courseId" to courseId,
            "coverUrl" to coverUrl,
            "updatedAtMs" to System.currentTimeMillis(),
        )
        lastSavedId = video.id
        lastSavedAtMs = now
        try {
            userDoc(uid)
                .set(mapOf(FIELD to payload), SetOptions.merge())
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // تجاهل: الحفظ مش حرج، والشاشة بتكمّل عادي.
        }
    }

    /** بيمسح آخر مشاهدة لو كانت لنفس الدرس اللي اتحذف. */
    suspend fun clearIf(videoId: String) {
        val uid = uidOrNull() ?: return
        if (videoId.isBlank()) return
        try {
            val snapshot = userDoc(uid).get().await()
            val raw = snapshot.get(FIELD) as? Map<*, *> ?: return
            if ((raw["videoId"] as? String) != videoId) return
            userDoc(uid).update(FIELD, com.google.firebase.firestore.FieldValue.delete()).await()
            lastSavedId = null
            lastSavedAtMs = 0L
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // مش حرج
        }
    }
}
