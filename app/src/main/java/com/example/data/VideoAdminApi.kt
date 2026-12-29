package com.example.data

import com.example.utils.CoverImageEncoder
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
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
        val description: String? = null,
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
            description = edit.description ?: video.description,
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
            description = edit.description ?: video.description,
        )
        return Result.success(SaveResult(ok = true, note = note))
    }

    /**
     * رفع غلاف جديد: POST /api/miniapp?action=video-cover
     * body: { id, image: "data:image/jpeg;base64,..." } — الصورة بتتصغّر قبل الرفع
     * في CoverImageEncoder (أقصى 1280px، JPEG 80، أقل من 400 كيلوبايت).
     * السيرفر بيرجّع coverUrl وبيحطه على مستنده، وبنحفظه في Firestore كمان عشان
     * التطبيق يعرضه فورًا من غير ما يستنى المزامنة.
     */
    suspend fun uploadCover(
        repository: VideoRepository,
        videoId: String,
        cover: CoverImageEncoder.EncodedCover,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val token = requireToken()
            val payload = JSONObject().apply {
                put("id", videoId)
                put("image", "data:image/jpeg;base64,${cover.base64}")
            }.toString()
            val raw = postJson("$ENDPOINT?action=video-cover", payload, token)
            val coverUrl = runCatching { JSONObject(raw).optString("coverUrl") }.getOrDefault("")
            require(coverUrl.isNotBlank()) { "السيرفر مارجّعش رابط الغلاف." }
            repository.setThumbnailUrl(videoId, coverUrl).getOrThrow()
            Result.success(coverUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** مسح الغلاف: video-save بـ coverUrl فاضي، وبعدها بنمسحه من Firestore كمان. */
    suspend fun clearCover(
        repository: VideoRepository,
        videoId: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val token = requireToken()
            val payload = JSONObject().apply {
                put("id", videoId)
                put("coverUrl", "")
            }.toString()
            postJson("$ENDPOINT?action=video-save", payload, token)
            repository.setThumbnailUrl(videoId, "").getOrThrow()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun requireToken(): String {
        val user = FirebaseAuth.getInstance().currentUser
            ?: error("مفيش تسجيل دخول، مش هنقدر نرفع الغلاف للسيرفر.")
        return user.getIdToken(false).await().token ?: error("التوكن مش جاهز، جرّب تاني.")
    }

    /** POST JSON مع التوكن، وبيرجّع جسم الرد. بيرمي رسالة عربية واضحة لو الكود مش 2xx. */
    private fun postJson(url: String, body: String, token: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Authorization", "Bearer $token")
        }
        return try {
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            when (code) {
                in 200..299 -> text
                400 -> error(
                    if (text.contains("mime")) "صيغة الصورة مش مدعومة، استخدم JPG أو PNG."
                    else "الصورة مرفوضة من السيرفر، جرّب صورة تانية.",
                )
                404 -> error("الفيديو مش موجود على السيرفر بنفس الرقم.")
                413 -> error("الصورة كبيرة على السيرفر، جرّب صورة أصغر.")
                401, 403 -> error("السيرفر رفض الصلاحية، اتأكد إنك مسجل دخول بحساب المالك.")
                else -> error("السيرفر رجّع كود $code.")
            }
        } finally {
            runCatching { connection.disconnect() }
        }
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
        description: String? = null,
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
                if (!description.isNullOrBlank()) put("description", description)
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
