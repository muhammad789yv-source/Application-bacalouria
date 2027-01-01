package com.example.utils

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

enum class StickerAnimType(val key: String) {
    BOUNCE("BOUNCE"),
    SHAKE("SHAKE"),
    PULSE("PULSE"),
    FLOAT("FLOAT"),
    SPIN("SPIN"),
    POP("POP");

    companion object {
        fun fromKey(raw: String?): StickerAnimType =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: BOUNCE
    }
}

data class SoundSticker(
    val id: String,
    val emoji: String,
    val label: String,
    val soundId: String,
    val category: String,
    val colorStartHex: Long,
    val colorEndHex: Long,
    val animationType: StickerAnimType = StickerAnimType.BOUNCE,
)

data class StickerCategory(
    val id: String,
    val labelAr: String,
    val icon: String,
)

object SoundStickerCatalog {
    const val CAT_ALL = "ALL"
    const val CAT_FUN = "FUN"
    const val CAT_CHEER = "CHEER"
    const val CAT_LOVE = "LOVE"
    const val CAT_STUDY = "STUDY"
    const val CAT_QUICK = "QUICK"

    val CATEGORIES = listOf(
        StickerCategory(CAT_ALL, "الكل", "✨"),
        StickerCategory(CAT_FUN, "ضحك ومشاعر", "😂"),
        StickerCategory(CAT_CHEER, "تشجيع ونجاح", "🏆"),
        StickerCategory(CAT_LOVE, "حب وتقدير", "❤️"),
        StickerCategory(CAT_STUDY, "مذاكرة وبكالوريا", "🎓"),
        StickerCategory(CAT_QUICK, "ردود سريعة", "⚡"),
    )

    val ALL_STICKERS: List<SoundSticker> = listOf(
        // FUN
        SoundSticker("stk_laugh", "🤣", "هاهاها موتّني", "laugh", CAT_FUN, 0xFFF59E0B, 0xFFEF4444, StickerAnimType.SHAKE),
        SoundSticker("stk_shock", "😱", "يا لهوي!", "shock", CAT_FUN, 0xFF7C3AED, 0xFFEC4899, StickerAnimType.SHAKE),
        SoundSticker("stk_cry", "😭", "يا عيني يا قلبي", "cry", CAT_FUN, 0xFF0284C7, 0xFF4F46E5, StickerAnimType.FLOAT),
        SoundSticker("stk_wow", "🤯", "دماغي طارت!", "wow", CAT_FUN, 0xFFEC4899, 0xFFF97316, StickerAnimType.POP),
        SoundSticker("stk_wink", "😉", "فاهمك يا نجم", "wink", CAT_FUN, 0xFF0D9488, 0xFF0284C7, StickerAnimType.BOUNCE),
        SoundSticker("stk_anger", "😤", "خلاص كفاية!", "boom", CAT_FUN, 0xFFDC2626, 0xFF991B1B, StickerAnimType.SHAKE),

        // CHEER
        SoundSticker("stk_applause", "👏", "برافو عليك!", "applause", CAT_CHEER, 0xFF10B981, 0xFF0284C7, StickerAnimType.BOUNCE),
        SoundSticker("stk_victory", "🏆", "البطل الأول!", "victory", CAT_CHEER, 0xFFD97706, 0xFFF59E0B, StickerAnimType.POP),
        SoundSticker("stk_party", "🥳", "ألف مبروك!", "party", CAT_CHEER, 0xFFEC4899, 0xFF8B5CF6, StickerAnimType.SPIN),
        SoundSticker("stk_fire", "🔥", "نار يا حبيبي!", "fire", CAT_CHEER, 0xFFEA580C, 0xFFDC2626, StickerAnimType.PULSE),
        SoundSticker("stk_rocket", "🚀", "انطلق للقمة!", "rocket", CAT_CHEER, 0xFF2563EB, 0xFF06B6D4, StickerAnimType.FLOAT),
        SoundSticker("stk_crown", "👑", "عاش يا ملك", "crown", CAT_CHEER, 0xFFB45309, 0xFF4F46E5, StickerAnimType.PULSE),

        // LOVE
        SoundSticker("stk_heart", "💖", "بحبك جداً", "heart", CAT_LOVE, 0xFFE11D48, 0xFFEC4899, StickerAnimType.PULSE),
        SoundSticker("stk_kiss", "😘", "أحلى بوسة", "kiss", CAT_LOVE, 0xFFDB2777, 0xFFF43F5E, StickerAnimType.POP),
        SoundSticker("stk_hug", "🤗", "حضن كبير ليك", "sparkle", CAT_LOVE, 0xFF8B5CF6, 0xFFEC4899, StickerAnimType.BOUNCE),
        SoundSticker("stk_rose", "🌹", "وردة ليك يا غالي", "music", CAT_LOVE, 0xFFBE123C, 0xFFFB7185, StickerAnimType.FLOAT),
        SoundSticker("stk_thanks", "🙏", "شكراً من القلب", "congrats", CAT_LOVE, 0xFF0F766E, 0xFF059669, StickerAnimType.PULSE),

        // STUDY
        SoundSticker("stk_grad", "🎓", "قدّها وقدود!", "congrats", CAT_STUDY, 0xFF4338CA, 0xFF0284C7, StickerAnimType.BOUNCE),
        SoundSticker("stk_coffee", "☕", "يلا نذاكر بقوة", "coffee", CAT_STUDY, 0xFF78350F, 0xFFD97706, StickerAnimType.FLOAT),
        SoundSticker("stk_bell", "🔔", "وقت المراجعة!", "bell", CAT_STUDY, 0xFF0891B2, 0xFF6366F1, StickerAnimType.SHAKE),
        SoundSticker("stk_think", "🤔", "ثواني بفكر…", "think", CAT_STUDY, 0xFF475569, 0xFF0284C7, StickerAnimType.FLOAT),
        SoundSticker("stk_night", "😴", "تصبح على خير", "night", CAT_STUDY, 0xFF312E81, 0xFF6D28D9, StickerAnimType.FLOAT),

        // QUICK
        SoundSticker("stk_salute", "🫡", "تمام يا فندم!", "salute", CAT_QUICK, 0xFF047857, 0xFF0D9488, StickerAnimType.POP),
        SoundSticker("stk_alert", "⚡", "فوق يا بطل!", "alert", CAT_QUICK, 0xFFCA8A04, 0xFFEA580C, StickerAnimType.SHAKE),
    )

    fun byId(id: String?): SoundSticker? = ALL_STICKERS.firstOrNull { it.id == id }
    fun bySoundId(soundId: String?): SoundSticker? = ALL_STICKERS.firstOrNull { it.soundId == soundId }
    fun inCategory(categoryId: String): List<SoundSticker> =
        if (categoryId == CAT_ALL) ALL_STICKERS else ALL_STICKERS.filter { it.category == categoryId }
}

/**
 * Zero-dependency pure-Kotlin PCM synthesizer using [AudioTrack] to play crisp,
 * pleasant sound effects for animated stickers instantly and offline.
 */
object StickerSoundPlayer {
    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var lastPlayedAtMs: Long = 0L

    fun play(soundId: String, minCooldownMs: Long = 140L) {
        val now = System.currentTimeMillis()
        if (now - lastPlayedAtMs < minCooldownMs) return
        lastPlayedAtMs = now

        scope.launch {
            runCatching {
                val samples = synthesize(soundId)
                if (samples.isEmpty()) return@launch
                val bufferBytes = samples.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(bufferBytes.coerceAtLeast(2048))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                val durationMs = (samples.size * 1000L) / SAMPLE_RATE
                delay(durationMs + 120L)
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    private fun synthesize(soundId: String): ShortArray {
        return when (soundId.lowercase()) {
            "laugh" -> sequence(
                tone(520.0, 90, 0.35, slideTo = 780.0),
                silence(30),
                tone(600.0, 90, 0.38, slideTo = 900.0),
                silence(30),
                tone(680.0, 100, 0.40, slideTo = 1040.0),
                silence(30),
                tone(760.0, 130, 0.32, slideTo = 560.0),
            )
            "heart" -> sequence(
                chord(listOf(523.25, 659.25), 140, 0.25),
                silence(20),
                chord(listOf(659.25, 783.99), 140, 0.28),
                chord(listOf(783.99, 1046.5), 260, 0.28),
            )
            "applause" -> sequence(
                clapBurst(55), silence(45),
                clapBurst(55), silence(35),
                clapBurst(65), silence(30),
                clapBurst(60), silence(30),
                clapBurst(80), silence(40),
                clapBurst(95),
            )
            "shock" -> sequence(
                tone(880.0, 90, 0.40, slideTo = 220.0),
                silence(20),
                tone(660.0, 260, 0.42, slideTo = 110.0),
            )
            "fire" -> sequence(
                tone(260.0, 110, 0.30, slideTo = 640.0),
                tone(440.0, 130, 0.34, slideTo = 1120.0),
                chord(listOf(880.0, 1174.66), 190, 0.24),
            )
            "cry" -> sequence(
                tone(620.0, 180, 0.28, slideTo = 460.0),
                silence(35),
                tone(500.0, 200, 0.28, slideTo = 350.0),
                silence(35),
                tone(400.0, 280, 0.25, slideTo = 260.0),
            )
            "victory" -> sequence(
                tone(523.25, 95, 0.35),
                tone(659.25, 95, 0.35),
                tone(783.99, 95, 0.35),
                chord(listOf(523.25, 659.25, 783.99, 1046.5), 380, 0.22),
            )
            "kiss" -> sequence(
                tone(1200.0, 75, 0.30, slideTo = 420.0),
                silence(25),
                tone(950.0, 120, 0.32, slideTo = 1580.0),
            )
            "rocket" -> sequence(
                tone(140.0, 320, 0.34, slideTo = 920.0),
                tone(920.0, 220, 0.26, slideTo = 1520.0),
            )
            "think" -> sequence(
                tone(440.0, 130, 0.26),
                silence(50),
                tone(493.88, 130, 0.26),
                silence(50),
                tone(587.33, 220, 0.26, slideTo = 620.0),
            )
            "night" -> sequence(
                tone(659.25, 220, 0.22),
                tone(523.25, 240, 0.20),
                chord(listOf(392.0, 493.88), 420, 0.16),
            )
            "congrats", "sparkle" -> sequence(
                tone(587.33, 85, 0.28),
                tone(739.99, 85, 0.28),
                tone(880.0, 85, 0.30),
                tone(1174.66, 260, 0.28),
            )
            "coffee" -> sequence(
                tone(320.0, 90, 0.28, slideTo = 640.0),
                silence(30),
                tone(480.0, 110, 0.30, slideTo = 820.0),
                chord(listOf(659.25, 987.77), 180, 0.22),
            )
            "bell" -> sequence(
                bellTone(987.77, 260, 0.32),
                silence(20),
                bellTone(1318.5, 420, 0.28),
            )
            "boom" -> sequence(
                tone(180.0, 280, 0.45, slideTo = 55.0),
                clapBurst(90),
            )
            "wow" -> sequence(
                tone(330.0, 150, 0.32, slideTo = 740.0),
                tone(740.0, 220, 0.32, slideTo = 1180.0),
            )
            "salute" -> sequence(
                tone(523.25, 80, 0.32),
                silence(25),
                tone(783.99, 170, 0.34),
            )
            "music" -> sequence(
                tone(523.25, 110, 0.26),
                tone(659.25, 110, 0.26),
                tone(783.99, 110, 0.26),
                tone(987.77, 130, 0.26),
                chord(listOf(523.25, 783.99, 1046.5), 260, 0.20),
            )
            "party" -> sequence(
                tone(523.25, 75, 0.30),
                tone(659.25, 75, 0.30),
                tone(783.99, 75, 0.32),
                tone(659.25, 75, 0.30),
                chord(listOf(783.99, 1046.5, 1318.5), 320, 0.20),
            )
            "alert" -> sequence(
                tone(880.0, 90, 0.36),
                silence(40),
                tone(1174.66, 90, 0.36),
                silence(40),
                tone(1567.98, 160, 0.30),
            )
            "wink" -> sequence(
                tone(700.0, 75, 0.28, slideTo = 1120.0),
                silence(30),
                tone(920.0, 120, 0.28, slideTo = 1380.0),
            )
            "crown" -> sequence(
                chord(listOf(440.0, 554.37, 659.25), 140, 0.20),
                chord(listOf(554.37, 659.25, 880.0), 160, 0.22),
                chord(listOf(659.25, 880.0, 1108.73), 340, 0.20),
            )
            else -> sequence(
                tone(587.33, 90, 0.26),
                tone(880.0, 160, 0.26),
            )
        }
    }

    private fun tone(freqHz: Double, durationMs: Int, volume: Double, slideTo: Double = freqHz): ShortArray {
        val count = ((SAMPLE_RATE * durationMs) / 1000).coerceAtLeast(1)
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = freqHz + (slideTo - freqHz) * t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = when {
                t < 0.06 -> t / 0.06
                t > 0.78 -> (1.0 - t) / 0.22
                else -> 1.0
            }.coerceIn(0.0, 1.0)
            val s = sin(phase) * env * volume
            out[i] = (s * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun bellTone(freqHz: Double, durationMs: Int, volume: Double): ShortArray {
        val count = ((SAMPLE_RATE * durationMs) / 1000).coerceAtLeast(1)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val decay = kotlin.math.exp(-4.2 * t)
            val sec = i.toDouble() / SAMPLE_RATE
            val s = (sin(2 * PI * freqHz * sec) * 0.7 + sin(2 * PI * freqHz * 2.0 * sec) * 0.2 + sin(2 * PI * freqHz * 3.0 * sec) * 0.1) * decay * volume
            out[i] = (s * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun chord(freqs: List<Double>, durationMs: Int, volumePerVoice: Double): ShortArray {
        val count = ((SAMPLE_RATE * durationMs) / 1000).coerceAtLeast(1)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val sec = i.toDouble() / SAMPLE_RATE
            val env = when {
                t < 0.05 -> t / 0.05
                t > 0.72 -> (1.0 - t) / 0.28
                else -> 1.0
            }.coerceIn(0.0, 1.0)
            var sum = 0.0
            for (f in freqs) sum += sin(2.0 * PI * f * sec)
            val s = sum * env * volumePerVoice
            out[i] = (s * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun clapBurst(durationMs: Int): ShortArray {
        val count = ((SAMPLE_RATE * durationMs) / 1000).coerceAtLeast(1)
        val out = ShortArray(count)
        var seed = 1337L + durationMs
        for (i in 0 until count) {
            val t = i.toDouble() / count
            seed = (seed * 6364136223846793005L + 1442695040888963407L)
            val noise = (((seed ushr 33) and 0xFFFF).toDouble() / 32768.0) - 1.0
            val env = kotlin.math.exp(-5.5 * t)
            val s = noise * env * 0.36
            out[i] = (s * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun silence(durationMs: Int): ShortArray =
        ShortArray(((SAMPLE_RATE * durationMs) / 1000).coerceAtLeast(1))

    private fun sequence(vararg parts: ShortArray): ShortArray {
        val total = parts.sumOf { it.size }
        val out = ShortArray(total)
        var offset = 0
        for (part in parts) {
            System.arraycopy(part, 0, out, offset, part.size)
            offset += part.size
        }
        return out
    }
}
