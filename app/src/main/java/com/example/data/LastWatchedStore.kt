package com.example.data

import android.content.Context
import com.example.R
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

    /**
     * نفس قاعدة Firestore اللي باقي التطبيق بيستخدمها: القاعدة المسماة في
     * firebase_applet_config، مش (default) الغلط اللي كانت القراءة والكتابة بتروح
     * عليها وتفشل في صمت.
     */
    private fun userDoc(context: Context, uid: String) =
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
            .collection(USERS)
            .document(uid)

    /** بيرجّع null لو مفيش حاجة محفوظة، أو لو مفيش مستخدم مسجّل، أو لو القراءة فشلت. */
    suspend fun load(context: Context): LastWatched? {
        val uid = uidOrNull() ?: return null
        return try {
            val snapshot = userDoc(context.applicationContext, uid).get().await()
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
    suspend fun save(context: Context, video: StudyVideo, courseId: String, coverUrl: String) {
        val uid = uidOrNull() ?: return
        if (video.id.isBlank()) return
        val safeCoverUrl = coverUrl.trim().take(800).let { raw ->
            if (raw.startsWith("https://", ignoreCase = true) || raw.startsWith("http://", ignoreCase = true)) {
                raw
            } else {
                ""
            }
        }
        val payload = mapOf(
            "videoId" to video.id.take(128),
            "title" to video.title.take(160),
            "unitId" to video.unitId.orEmpty().take(128),
            "courseId" to courseId.take(128),
            "coverUrl" to safeCoverUrl,
            "updatedAtMs" to System.currentTimeMillis(),
        )
        try {
            userDoc(context.applicationContext, uid)
                .set(mapOf(FIELD to payload), SetOptions.merge())
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // تجاهل: الحفظ مش حرج، والشاشة بتكمّل عادي.
        }
    }
}
