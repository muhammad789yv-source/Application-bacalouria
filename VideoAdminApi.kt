package com.example.data

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * طبقة الكتابة الوحيدة لفيديوهات «الفيديوهات».
 *
 * فيه مكانين بيتكتب فيهم، فبنكتب في الاتنين من هنا وخلاص — أي تغيير في السيرفر
 * أو في شكل الـ API بيتعمل في الملف ده لوحده:
 *
 * 1) Firestore: المصدر اللي التطبيق بيقرأ منه القايمة، فالتعديل بيبان فورًا.
 * 2) موقع البوت (HTTP): POST /api/miniapp?action=video-save مع Firebase ID token،
 *    عشان نسخة الموقع تفضل متطابقة. لو رجع 404 معناها الفيديو مش موجود عند الموقع
 *    (أو الـ id مختلف)، وده مش خطأ بنوقف عنده.
 *
 * الغلاف (coverUrl) لسه مش مدعوم على السيرفر، فبيتخزن في Firestore بس دلوقتي،
 * ولما السيرفر يدعمه بيتضاف سطر واحد في pushToServer.
 */
object VideoAdminApi {

    private const val ENDPOINT = "https://bacalouria-books-bot.vercel.app/api/miniapp"

    /** الحقول اللي المستخدم بيعدّلها من شيت «تعديل الفيديو». */
    data class VideoEdit(
        val title: String,
        val subject: String,
        val videoUrl: String,
        val thumbnailUrl: String?,
    )

    /** نتيجة الحفظ: نجاح + ملاحظة اختيارية عن مزامنة الموقع. */
    data class SaveResult(val ok: Boolean, val note: String? = null)

    /**
     * بيحدّث بيانات فيديو موجود (الاسم، المادة، الرابط، الغلاف) وبيسيب باقي
     * الحقول زي ما هي: الوصف، الصف، الترم، النوع، المدة، النشر، وصاحب الفيديو.
     */
    suspend fun updateVideo(
        repository: VideoRepository,
        video: StudyVideo,
        edit: VideoEdit,
    ): Result<SaveResult> {
        val firestore = repository.createOrUpdateVideo(
            videoId = video.id,
            title = edit.title,
            subject = edit.subject,
            grade = video.grade,
            term = video.term,
            description = video.description,
            sourceType = video.sourceType,
            videoUrl = edit.videoUrl,
            videoBlobId = video.videoBlobId,
            youtubeId = video.youtubeId,
            thumbnailUrl = edit.thumbnailUrl ?: video.thumbnailUrl,
            fileSizeLabel = video.fileSizeLabel,
            durationLabel = video.durationLabel,
            published = video.published,
            createdByName = video.createdByName,
        )
        if (firestore.isFailure) {
            return Result.failure(firestore.exceptionOrNull() ?: IllegalStateException("تعذر الحفظ"))
        }
        // مزامنة الموقع: محاولة، ومش بنفشل التعديل لو فشلت.
        val note = pushToServer(
            videoId = video.id,
            title = edit.title,
            subject = edit.subject,
            url = edit.videoUrl,
        )
        return Result.success(SaveResult(ok = true, note = note))
    }

    /**
     * POST /api/miniapp?action=video-save
     * body: { id, title, subject, url } — السيرفر بيدمج، فبنبعت اللي اتغيّر.
     * بيرجّع رسالة تحذير لو المزامنة ماحصلتش، أو null لو تمام.
     */
    private suspend fun pushToServer(
        videoId: String,
        title: String,
        subject: String,
        url: String,
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val user = FirebaseAuth.getInstance().currentUser
                ?: return@runCatching "اتحفظ على جهازك، بس مش متزامن مع الموقع (مفيش تسجيل دخول)."
            val token = user.getIdToken(false).await().token
                ?: return@runCatching "اتحفظ، بس مش متزامن مع الموقع (التوكن مش جاهز)."

            val body = JSONObject().apply {
                put("id", videoId)
                put("title", title)
                if (subject.isNotBlank()) put("subject", subject)
                if (url.isNotBlank()) put("url", url)
            }.toString()

            val connection = (URL("$ENDPOINT?action=video-save").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body) }
                val code = connection.responseCode
                when (code) {
                    in 200..299 -> null
                    404 -> "اتحفظ في التطبيق، بس الفيديو مش موجود على الموقع بنفس الرقم."
                    400 -> "اتحفظ في التطبيق، والموقع رفض الحقول (تأكد من العنوان والرابط)."
                    else -> "اتحفظ في التطبيق، ومزامنة الموقع رجّعت كود $code."
                }
            } finally {
                runCatching { connection.disconnect() }
            }
        }.getOrElse { error ->
            "اتحفظ في التطبيق، ومزامنة الموقع فشلت: ${error.localizedMessage ?: "خطأ شبكة"}"
        }
    }
}
