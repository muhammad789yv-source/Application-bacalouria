package com.example.utils

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * مسجّل بسيط للملاحظات الصوتية في «محفوظاتي».
 *
 * الاسم مختلف عن VoiceNoteRecorder بتاع المنتدى عشان مفيش تعارض في نفس الـ package.
 *
 * بيسجّل AAC جوه ملف MPEG-4 في مساحة التطبيق. الاستخدام: start() وبعدين
 * stop() اللي بيرجّع الملف ومدته، أو cancel() اللي بيمسح الملف خالص.
 * أي فشل بيرجع null بدل ما يرمي استثناء، عشان الشاشة تقدر تقول للمستخدم
 * إن التسجيل ماحصلش من غير ما التطبيق يقع.
 */
class SavedNoteRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    val isRecording: Boolean get() = recorder != null

    fun start(id: String): File? {
        releaseQuietly()
        return runCatching {
            val file = File(SavedItemsStore.folder(context), "voice_$id.m4a")
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            outputFile = file
            startedAtMs = System.currentTimeMillis()
            file
        }.getOrNull()
    }

    fun elapsedMs(): Long = if (startedAtMs == 0L) 0L else System.currentTimeMillis() - startedAtMs

    /** مستوى الصوت الحالي 0..32767، لمؤشر التسجيل. */
    fun amplitude(): Int = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)

    /** يوقف التسجيل ويرجّع (الملف، المدة). لو التسجيل فشل أو قصير جدًا بيرجع null. */
    fun stop(): Pair<File, Long>? {
        val rec = recorder ?: return null
        val file = outputFile
        val duration = elapsedMs()
        recorder = null
        outputFile = null
        startedAtMs = 0L
        val stopped = runCatching { rec.stop() }.isSuccess
        runCatching { rec.release() }
        if (!stopped || file == null || !file.exists() || file.length() <= 0L) {
            runCatching { file?.delete() }
            return null
        }
        return file to duration
    }

    fun cancel() {
        val rec = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        startedAtMs = 0L
        if (rec != null) {
            runCatching { rec.stop() }
            runCatching { rec.release() }
        }
        runCatching { file?.delete() }
    }

    private fun releaseQuietly() {
        val rec = recorder
        recorder = null
        if (rec != null) runCatching { rec.release() }
    }
}
