package com.example.ui.whiteboard

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

data class RecordedVideoResult(
    val galleryUri: Uri?,
    val cacheFile: File,
    val displayName: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val hasAudio: Boolean,
)

/**
 * Hardware-encoded on-device MP4 video recorder for the Teacher Interactive Whiteboard.
 * Encodes live whiteboard frames via H.264 (`video/avc`) Input Surface and optional
 * microphone voice via AAC (`audio/mp4a-latm`) directly into a real `.mp4` saved to
 * `Movies/BaccalaureateWhiteboard/` on the user's phone.
 */
class WhiteboardVideoRecorder(
    private val context: Context,
    private val width: Int = 720,
    private val height: Int = 1280,
    private val fps: Int = 24,
    private val bitrate: Int = 2_400_000,
    private val withAudio: Boolean,
    private val captureFullStudio: Boolean = true,
    private val showSlideBadge: Boolean = true,
    private val showTimerBadge: Boolean = true,
    private val showBrandTag: Boolean = false,
    private val slideLabelProvider: () -> String = { "1/1" },
    private val activeToolLabelProvider: () -> String = { "قلم" },
    private val activeColorProvider: () -> Int = { 0xFF0F172A.toInt() },
) {
    private val isRecording = AtomicBoolean(false)
    private val isPaused = AtomicBoolean(false)
    private val latestSnapshot = AtomicReference<WhiteboardRenderSnapshot?>(null)
    private val elapsedMs = AtomicLong(0L)

    private var videoThread: Thread? = null
    private var audioThread: Thread? = null
    private var tempFile: File? = null
    private var startTimeNs = 0L
    private var totalPausedNs = 0L
    private var pauseStartNs = 0L
    private var actualHasAudio = false

    fun updateSnapshot(snapshot: WhiteboardRenderSnapshot) {
        latestSnapshot.set(snapshot)
    }

    fun elapsedMillis(): Long = elapsedMs.get()
    fun recordingActive(): Boolean = isRecording.get()
    fun paused(): Boolean = isPaused.get()

    @SuppressLint("MissingPermission")
    fun start(initialSnapshot: WhiteboardRenderSnapshot): Result<Unit> = runCatching {
        if (isRecording.get()) error("التسجيل يعمل بالفعل.")
        latestSnapshot.set(initialSnapshot)

        val outDir = File(context.cacheDir, "whiteboard_videos").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(outDir, "Lesson_$stamp.mp4")
        tempFile = outFile

        // Ensure even H.264 dimensions
        val encW = if (width % 2 == 0) width else width - 1
        val encH = if (height % 2 == 0) height else height - 1

        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, encW, encH).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        videoEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface: Surface = videoEncoder.createInputSurface()
        videoEncoder.start()

        // Optional AAC audio encoder + AudioRecord
        var audioEncoder: MediaCodec? = null
        var audioRecord: AudioRecord? = null
        val sampleRate = 44_100
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (withAudio && minBuf > 0) {
            runCatching {
                val ar = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2,
                )
                if (ar.state == AudioRecord.STATE_INITIALIZED) {
                    val af = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
                        setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                        setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
                        setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, minBuf * 2)
                    }
                    val ae = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                    ae.configure(af, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    ae.start()
                    ar.startRecording()
                    audioRecord = ar
                    audioEncoder = ae
                } else {
                    ar.release()
                }
            }
        }
        actualHasAudio = audioRecord != null && audioEncoder != null

        val muxer = try {
            MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        } catch (err: Exception) {
            runCatching { audioRecord?.stop() }
            runCatching { audioRecord?.release() }
            runCatching { audioEncoder?.stop() }
            runCatching { audioEncoder?.release() }
            runCatching { videoEncoder.stop() }
            runCatching { videoEncoder.release() }
            runCatching { inputSurface.release() }
            throw err
        }
        val muxerLock = Object()
        var videoTrackIndex = -1
        var audioTrackIndex = -1
        var muxerStarted = false

        fun maybeStartMuxerLocked() {
            val needAudio = actualHasAudio
            val ready = videoTrackIndex >= 0 && (!needAudio || audioTrackIndex >= 0)
            if (ready && !muxerStarted) {
                muxer.start()
                muxerStarted = true
                muxerLock.notifyAll()
            }
        }

        isRecording.set(true)
        isPaused.set(false)
        elapsedMs.set(0L)
        startTimeNs = System.nanoTime()
        totalPausedNs = 0L
        pauseStartNs = 0L

        val frameIntervalMs = (1000L / fps).coerceAtLeast(33L)

        videoThread = Thread({
            val vInfo = MediaCodec.BufferInfo()
            var lastVideoPtsUs = -1L

            fun drainVideo(eos: Boolean) {
                if (eos) {
                    runCatching { videoEncoder.signalEndOfInputStream() }
                }
                var eosRetries = 0
                while (true) {
                    val outIdx = runCatching {
                        videoEncoder.dequeueOutputBuffer(vInfo, if (eos) 15_000L else 0L)
                    }.getOrDefault(MediaCodec.INFO_TRY_AGAIN_LATER)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!eos) break
                            eosRetries++
                            if (eosRetries > 35) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            synchronized(muxerLock) {
                                if (videoTrackIndex < 0) {
                                    videoTrackIndex = muxer.addTrack(videoEncoder.outputFormat)
                                    maybeStartMuxerLocked()
                                }
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf: ByteBuffer? = videoEncoder.getOutputBuffer(outIdx)
                            if (outBuf != null && (vInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && vInfo.size > 0) {
                                synchronized(muxerLock) {
                                    if (!muxerStarted && !eos) {
                                        // wait briefly for audio format change
                                        runCatching { muxerLock.wait(250L) }
                                    }
                                    if (muxerStarted && videoTrackIndex >= 0) {
                                        val nowPts = ((System.nanoTime() - startTimeNs - totalPausedNs) / 1000L).coerceAtLeast(0L)
                                        val safePts = if (nowPts <= lastVideoPtsUs) lastVideoPtsUs + 33_000L else nowPts
                                        lastVideoPtsUs = safePts
                                        vInfo.presentationTimeUs = safePts
                                        outBuf.position(vInfo.offset)
                                        outBuf.limit(vInfo.offset + vInfo.size)
                                        runCatching { muxer.writeSampleData(videoTrackIndex, outBuf, vInfo) }
                                    }
                                }
                            }
                            videoEncoder.releaseOutputBuffer(outIdx, false)
                            if ((vInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                        else -> break
                    }
                }
            }

            try {
                while (isRecording.get()) {
                    val loopStart = System.currentTimeMillis()
                    if (!isPaused.get()) {
                        val activeNs = (System.nanoTime() - startTimeNs - totalPausedNs).coerceAtLeast(0L)
                        elapsedMs.set(activeNs / 1_000_000L)
                        val snap = latestSnapshot.get()
                        if (snap != null) {
                            runCatching {
                                val canvas = inputSurface.lockCanvas(null)
                                try {
                                    renderStudioCompositeFrame(
                                        canvas = canvas,
                                        width = encW,
                                        height = encH,
                                        snapshot = snap,
                                        captureFullStudio = captureFullStudio,
                                        elapsedSec = (activeNs / 1_000_000_000L),
                                        slideLabel = slideLabelProvider(),
                                        activeToolLabel = activeToolLabelProvider(),
                                        activeColor = activeColorProvider(),
                                        showSlideBadge = showSlideBadge,
                                        showTimerBadge = showTimerBadge,
                                        showBrandTag = showBrandTag,
                                        nowMs = System.currentTimeMillis(),
                                    )
                                } finally {
                                    inputSurface.unlockCanvasAndPost(canvas)
                                }
                            }
                        }
                        drainVideo(false)
                    }
                    val spent = System.currentTimeMillis() - loopStart
                    val sleepMs = (frameIntervalMs - spent).coerceAtLeast(8L)
                    runCatching { Thread.sleep(sleepMs) }
                }
                drainVideo(true)
            } finally {
                // Audio thread joins in stop() before muxer release
                runCatching { videoEncoder.stop() }
                runCatching { videoEncoder.release() }
                runCatching { inputSurface.release() }
            }
        }, "WhiteboardVideoEncoder").apply { start() }

        if (actualHasAudio) {
            val ar = audioRecord!!
            val ae = audioEncoder!!
            audioThread = Thread({
                val pcmBuffer = ByteArray(minBuf)
                val aInfo = MediaCodec.BufferInfo()
                var lastAudioPtsUs = -1L

                fun drainAudio(eos: Boolean) {
                    while (true) {
                        val outIdx = runCatching {
                            ae.dequeueOutputBuffer(aInfo, if (eos) 10_000L else 0L)
                        }.getOrDefault(MediaCodec.INFO_TRY_AGAIN_LATER)
                        when {
                            outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                synchronized(muxerLock) {
                                    if (audioTrackIndex < 0) {
                                        audioTrackIndex = muxer.addTrack(ae.outputFormat)
                                        maybeStartMuxerLocked()
                                    }
                                }
                            }
                            outIdx >= 0 -> {
                                val outBuf = ae.getOutputBuffer(outIdx)
                                if (outBuf != null && (aInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && aInfo.size > 0) {
                                    synchronized(muxerLock) {
                                        if (muxerStarted && audioTrackIndex >= 0) {
                                            val pts = ((System.nanoTime() - startTimeNs - totalPausedNs) / 1000L).coerceAtLeast(0L)
                                            val safePts = if (pts <= lastAudioPtsUs) lastAudioPtsUs + 23_220L else pts
                                            lastAudioPtsUs = safePts
                                            aInfo.presentationTimeUs = safePts
                                            outBuf.position(aInfo.offset)
                                            outBuf.limit(aInfo.offset + aInfo.size)
                                            runCatching { muxer.writeSampleData(audioTrackIndex, outBuf, aInfo) }
                                        }
                                    }
                                }
                                ae.releaseOutputBuffer(outIdx, false)
                                if ((aInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                            }
                            else -> break
                        }
                    }
                }

                try {
                    while (isRecording.get()) {
                        val read = ar.read(pcmBuffer, 0, pcmBuffer.size)
                        if (read > 0 && !isPaused.get()) {
                            val inIdx = runCatching { ae.dequeueInputBuffer(5_000L) }.getOrDefault(-1)
                            if (inIdx >= 0) {
                                val inBuf = ae.getInputBuffer(inIdx)
                                if (inBuf != null) {
                                    inBuf.clear()
                                    val toCopy = minOf(read, inBuf.remaining())
                                    inBuf.put(pcmBuffer, 0, toCopy)
                                    val pts = ((System.nanoTime() - startTimeNs - totalPausedNs) / 1000L).coerceAtLeast(0L)
                                    runCatching {
                                        ae.queueInputBuffer(inIdx, 0, toCopy, pts, 0)
                                    }
                                }
                            }
                        }
                        drainAudio(false)
                    }
                    // Signal EOS
                    val eosIdx = runCatching { ae.dequeueInputBuffer(10_000L) }.getOrDefault(-1)
                    if (eosIdx >= 0) {
                        runCatching { ae.queueInputBuffer(eosIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM) }
                    }
                    drainAudio(true)
                } finally {
                    runCatching { ar.stop() }
                    runCatching { ar.release() }
                    runCatching { ae.stop() }
                    runCatching { ae.release() }
                }
            }, "WhiteboardAudioEncoder").apply { start() }
        }

        // Keep reference to finalize muxer in stop()
        activeMuxer = muxer
        activeMuxerStarted = { muxerStarted }
    }

    private var activeMuxer: MediaMuxer? = null
    private var activeMuxerStarted: (() -> Boolean)? = null

    fun setPaused(pause: Boolean) {
        if (!isRecording.get()) return
        val wasPaused = isPaused.getAndSet(pause)
        if (!wasPaused && pause) {
            pauseStartNs = System.nanoTime()
        } else if (wasPaused && !pause && pauseStartNs > 0L) {
            totalPausedNs += (System.nanoTime() - pauseStartNs).coerceAtLeast(0L)
            pauseStartNs = 0L
        }
    }

    fun stopAndSaveToGallery(): Result<RecordedVideoResult> = runCatching {
        if (!isRecording.getAndSet(false)) {
            error("لا يوجد تسجيل نشط.")
        }
        val duration = elapsedMs.get()
        runCatching { audioThread?.join(4_000L) }
        runCatching { videoThread?.join(4_000L) }
        audioThread = null
        videoThread = null

        val muxer = activeMuxer
        activeMuxer = null
        val started = activeMuxerStarted?.invoke() == true
        activeMuxerStarted = null
        if (muxer != null) {
            if (started) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }

        val file = tempFile ?: error("ملف الفيديو المؤقت غير موجود.")
        require(file.exists() && file.length() > 1024L) {
            "الفيديو قصير جداً أو لم يتم التقاط إطارات كافية."
        }

        val galleryUri = exportMp4ToMovies(context, file, file.name)
        RecordedVideoResult(
            galleryUri = galleryUri,
            cacheFile = file,
            displayName = file.name,
            sizeBytes = file.length(),
            durationMs = duration,
            hasAudio = actualHasAudio,
        )
    }

    fun abort() {
        isRecording.set(false)
        runCatching { audioThread?.join(1_500L) }
        runCatching { videoThread?.join(1_500L) }
        audioThread = null
        videoThread = null
        activeMuxer?.let { m ->
            if (activeMuxerStarted?.invoke() == true) runCatching { m.stop() }
            runCatching { m.release() }
        }
        activeMuxer = null
        tempFile?.let { runCatching { it.delete() } }
    }

    private fun exportMp4ToMovies(context: Context, sourceFile: File, displayName: String): Uri? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/BaccalaureateWhiteboard")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(itemUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                itemUri
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                    "BaccalaureateWhiteboard",
                ).apply { mkdirs() }
                val dest = File(dir, displayName)
                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(dest).use { out -> input.copyTo(out) }
                }
                MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf("video/mp4"), null)
                Uri.fromFile(dest)
            }
        }.getOrNull()
    }
}
