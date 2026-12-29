package com.example.utils

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.util.Base64
import android.util.Log
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Self-contained 4-bit IMA-ADPCM codec for low-bandwidth real-time voice streaming.
 * Compresses 8 kHz 16-bit mono PCM (16 KB/s) down to ~4 KB/s (~5.3 KB/s Base64).
 * Each packet embeds its initial predictor and step index so packet loss never corrupts audio.
 */
object ImaAdpcmCodec {
    private val STEP_TABLE = intArrayOf(
        7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31,
        34, 37, 41, 45, 50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130, 143,
        157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408, 449, 494, 544, 598, 658,
        724, 796, 876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499, 2749, 3024,
        3327, 3660, 4026, 4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899,
        15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767,
    )

    private val INDEX_TABLE = intArrayOf(
        -1, -1, -1, -1, 2, 4, 6, 8,
        -1, -1, -1, -1, 2, 4, 6, 8,
    )

    fun encode(samples: ShortArray, count: Int = samples.size): ByteArray {
        if (count <= 0) return ByteArray(0)
        var predictor = samples[0].toInt()
        var stepIndex = 0
        val payloadBytes = (count + 1) / 2
        val out = ByteArray(3 + payloadBytes)
        out[0] = (predictor and 0xFF).toByte()
        out[1] = ((predictor shr 8) and 0xFF).toByte()
        out[2] = stepIndex.toByte()

        var outIdx = 3
        var highNibble = false
        var currentByte = 0

        for (i in 0 until count) {
            val sample = samples[i].toInt()
            var step = STEP_TABLE[stepIndex]
            var diff = sample - predictor
            var code = 0
            if (diff < 0) {
                code = 8
                diff = -diff
            }
            var tempStep = step
            if (diff >= tempStep) {
                code = code or 4
                diff -= tempStep
            }
            tempStep = tempStep shr 1
            if (diff >= tempStep) {
                code = code or 2
                diff -= tempStep
            }
            tempStep = tempStep shr 1
            if (diff >= tempStep) {
                code = code or 1
            }

            var diffq = step shr 3
            if ((code and 4) != 0) diffq += step
            if ((code and 2) != 0) diffq += step shr 1
            if ((code and 1) != 0) diffq += step shr 2

            predictor += if ((code and 8) != 0) -diffq else diffq
            predictor = predictor.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())

            stepIndex += INDEX_TABLE[code and 0x0F]
            stepIndex = stepIndex.coerceIn(0, STEP_TABLE.lastIndex)

            if (!highNibble) {
                currentByte = code and 0x0F
                highNibble = true
            } else {
                currentByte = currentByte or ((code and 0x0F) shl 4)
                out[outIdx++] = currentByte.toByte()
                highNibble = false
            }
        }
        if (highNibble && outIdx < out.size) {
            out[outIdx] = currentByte.toByte()
        }
        return out
    }

    fun decode(encoded: ByteArray): ShortArray {
        if (encoded.size <= 3) return ShortArray(0)
        var predictor = ((encoded[1].toInt() shl 8) or (encoded[0].toInt() and 0xFF)).toShort().toInt()
        var stepIndex = (encoded[2].toInt() and 0xFF).coerceIn(0, STEP_TABLE.lastIndex)
        val totalSamples = (encoded.size - 3) * 2
        val out = ShortArray(totalSamples)
        var outIdx = 0

        for (i in 3 until encoded.size) {
            val byteVal = encoded[i].toInt() and 0xFF
            for (n in 0..1) {
                val code = if (n == 0) byteVal and 0x0F else (byteVal shr 4) and 0x0F
                val step = STEP_TABLE[stepIndex]
                var diffq = step shr 3
                if ((code and 4) != 0) diffq += step
                if ((code and 2) != 0) diffq += step shr 1
                if ((code and 1) != 0) diffq += step shr 2

                predictor += if ((code and 8) != 0) -diffq else diffq
                predictor = predictor.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())

                stepIndex += INDEX_TABLE[code]
                stepIndex = stepIndex.coerceIn(0, STEP_TABLE.lastIndex)

                out[outIdx++] = predictor.toShort()
            }
        }
        return out
    }
}

/**
 * Full-duplex live voice engine powered by Android AudioRecord/AudioTrack + IMA-ADPCM.
 * Streams real live microphone audio over Firestore packets so it works seamlessly
 * across mobile carriers and NATs without external TURN servers or API keys.
 */
class LiveVoiceEngine(
    context: Context,
    private val onPacketEncoded: (seq: Int, base64Audio: String, level: Int) -> Unit,
    private val onLocalLevelChanged: (Int) -> Unit,
    private val onError: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val isRecording = AtomicBoolean(false)
    private val isReleased = AtomicBoolean(false)
    private val seqCounter = AtomicInteger(0)

    private var recordThread: Thread? = null
    private var playThread: Thread? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private data class QueuedAudio(val samples: ShortArray, val enqueuedAtMs: Long)
    private val playbackQueue = LinkedBlockingQueue<QueuedAudio>(24)

    @Volatile
    private var speakerphoneEnabled: Boolean = true

    @Volatile
    private var outputMuted: Boolean = false

    fun setSpeakerphone(enabled: Boolean) {
        speakerphoneEnabled = enabled
        applyAudioRouting()
    }

    fun setOutputMuted(muted: Boolean) {
        outputMuted = muted
        if (muted) {
            playbackQueue.clear()
        }
    }

    private fun applyAudioRouting() {
        runCatching {
            if (speakerphoneEnabled) {
                audioManager.mode = AudioManager.MODE_NORMAL
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = true
            } else {
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = false
            }
        }
    }

    private fun requestFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    .setOnAudioFocusChangeListener { }
                    .build()
                audioFocusRequest = req
                audioManager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
                )
            }
        }
    }

    private fun abandonFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        }
    }

    fun startPlaybackLoop() {
        if (isReleased.get() || playThread?.isAlive == true) return
        applyAudioRouting()
        val thread = Thread({
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(SAMPLE_RATE)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                Log.w(TAG, "AudioTrack failed to initialize")
                return@Thread
            }
            audioTrack = track
            runCatching { track.play() }

            try {
                while (!isReleased.get() && !Thread.currentThread().isInterrupted) {
                    val item = playbackQueue.poll(350, TimeUnit.MILLISECONDS) ?: continue
                    if (outputMuted) continue
                    // Drop stale packets so audio stays near real-time
                    if (System.currentTimeMillis() - item.enqueuedAtMs > MAX_STALE_PACKET_MS) continue
                    runCatching {
                        track.write(item.samples, 0, item.samples.size)
                    }
                }
            } catch (_: InterruptedException) {
                // Clean stop
            } finally {
                runCatching { track.pause() }
                runCatching { track.flush() }
                runCatching { track.release() }
                audioTrack = null
            }
        }, "LiveVoicePlayback").apply {
            isDaemon = true
            start()
        }
        playThread = thread
    }

    fun enqueueRemotePacket(base64Audio: String) {
        if (isReleased.get() || outputMuted || base64Audio.isBlank()) return
        if (playThread?.isAlive != true) {
            startPlaybackLoop()
        }
        runCatching {
            val raw = Base64.decode(base64Audio, Base64.NO_WRAP)
            val pcm = ImaAdpcmCodec.decode(raw)
            if (pcm.isNotEmpty()) {
                if (playbackQueue.remainingCapacity() == 0) {
                    playbackQueue.poll()
                }
                playbackQueue.offer(QueuedAudio(pcm, System.currentTimeMillis()))
            }
        }.onFailure { err ->
            Log.w(TAG, "Failed to decode voice packet: ${err.message}")
        }
    }

    @SuppressLint("MissingPermission")
    fun startRecording(): Boolean {
        if (isReleased.get()) return false
        if (isRecording.get()) return true

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) {
            onError("الميكروفون غير مدعوم على هذا الجهاز.")
            return false
        }

        val packetSamples = (SAMPLE_RATE * PACKET_DURATION_MS) / 1000
        val recordBufBytes = max(minBuf * 2, packetSamples * 4)

        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                recordBufBytes,
            )
        }.getOrElse {
            runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    recordBufBytes,
                )
            }.getOrNull()
        }

        if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record?.release() }
            onError("تعذّر تشغيل الميكروفون. تأكد من منح إذن الصوت.")
            return false
        }

        audioRecord = record
        runCatching {
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(record.audioSessionId)?.apply {
                    enabled = true
                }
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(record.audioSessionId)?.apply {
                    enabled = true
                }
            }
        }

        requestFocus()
        applyAudioRouting()
        isRecording.set(true)

        recordThread = Thread({
            val packetBuf = ShortArray(packetSamples)
            var hangoverPackets = 0
            try {
                record.startRecording()
                while (isRecording.get() && !isReleased.get()) {
                    var filled = 0
                    while (filled < packetSamples && isRecording.get() && !isReleased.get()) {
                        val read = record.read(packetBuf, filled, packetSamples - filled)
                        if (read > 0) {
                            filled += read
                        } else if (read < 0) {
                            break
                        }
                    }
                    if (filled <= 0) continue

                    val level = computeRmsLevel(packetBuf, filled)
                    onLocalLevelChanged(level)

                    // Light VAD + hangover keeps speech smooth while conserving bandwidth/writes
                    val shouldTransmit = if (level >= VOICE_ACTIVITY_THRESHOLD) {
                        hangoverPackets = HANGOVER_PACKETS
                        true
                    } else if (hangoverPackets > 0) {
                        hangoverPackets--
                        true
                    } else {
                        false
                    }

                    if (shouldTransmit) {
                        val compressed = ImaAdpcmCodec.encode(packetBuf, filled)
                        val b64 = Base64.encodeToString(compressed, Base64.NO_WRAP)
                        if (b64.length in 4..16000) {
                            val seq = seqCounter.incrementAndGet()
                            onPacketEncoded(seq, b64, level)
                        }
                    }
                }
            } catch (err: Throwable) {
                if (isRecording.get()) {
                    Log.w(TAG, "Recording error", err)
                    onError("توقف الميكروفون مؤقتاً: ${err.localizedMessage ?: "خطأ غير متوقع"}")
                }
            } finally {
                onLocalLevelChanged(0)
                releaseRecorderOnly()
                abandonFocus()
            }
        }, "LiveVoiceCapture").apply {
            isDaemon = true
            start()
        }

        return true
    }

    fun stopRecording() {
        isRecording.set(false)
        recordThread?.interrupt()
        recordThread = null
        releaseRecorderOnly()
        onLocalLevelChanged(0)
    }

    private fun releaseRecorderOnly() {
        runCatching { echoCanceler?.release() }
        echoCanceler = null
        runCatching { noiseSuppressor?.release() }
        noiseSuppressor = null
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
    }

    fun isMicActive(): Boolean = isRecording.get()

    fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        stopRecording()
        playThread?.interrupt()
        playThread = null
        playbackQueue.clear()
        runCatching { audioTrack?.stop() }
        runCatching { audioTrack?.release() }
        audioTrack = null
        abandonFocus()
        runCatching {
            audioManager.mode = AudioManager.MODE_NORMAL
        }
    }

    private fun computeRmsLevel(samples: ShortArray, count: Int): Int {
        if (count <= 0) return 0
        var sumSq = 0.0
        var peak = 0
        for (i in 0 until count) {
            val s = samples[i].toInt()
            val a = abs(s)
            if (a > peak) peak = a
            sumSq += s.toDouble() * s.toDouble()
        }
        val rms = sqrt(sumSq / count.toDouble()).coerceAtLeast(1.0)
        val db = 20.0 * log10(rms / 32768.0)
        val normDb = ((db + 52.0) / 42.0).coerceIn(0.0, 1.0)
        val normPeak = min(1.0, peak / 22000.0)
        return ((normDb * 0.7 + normPeak * 0.3) * 100.0).toInt().coerceIn(0, 100)
    }

    companion object {
        private const val TAG = "LiveVoiceEngine"
        const val SAMPLE_RATE = 8000
        private const val PACKET_DURATION_MS = 550
        private const val VOICE_ACTIVITY_THRESHOLD = 4
        private const val HANGOVER_PACKETS = 2
        private const val MAX_STALE_PACKET_MS = 4500L
    }
}
