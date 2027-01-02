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
    const val CAT_EXAMS = "EXAMS"
    const val CAT_COFFEE = "COFFEE"
    const val CAT_PRAY = "PRAY"
    const val CAT_HYPE = "HYPE"
    const val CAT_GREET = "GREET"

    val CATEGORIES = listOf(
        StickerCategory(CAT_ALL, "الكل", "✨"),
        StickerCategory(CAT_FUN, "ضحك ومشاعر", "😂"),
        StickerCategory(CAT_CHEER, "تشجيع ونجاح", "🏆"),
        StickerCategory(CAT_LOVE, "حب وتقدير", "❤️"),
        StickerCategory(CAT_STUDY, "مذاكرة وبكالوريا", "🎓"),
        StickerCategory(CAT_EXAMS, "امتحانات ومراجعة", "📝"),
        StickerCategory(CAT_COFFEE, "قهوة وسهر", "☕"),
        StickerCategory(CAT_PRAY, "دعاء وتوفيق", "🤲"),
        StickerCategory(CAT_HYPE, "حماس وطاقة", "🔥"),
        StickerCategory(CAT_QUICK, "ردود سريعة", "⚡"),
        StickerCategory(CAT_GREET, "تحية ووداع", "👋"),
    )

    private val CORE_STICKERS: List<SoundSticker> = listOf(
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

    private data class PackSpec(
        val category: String,
        val emojis: List<String>,
        val basePhrases: List<String>,
        val endings: List<String>,
        val soundBases: List<String>,
        val palettes: List<Pair<Long, Long>>,
    )

    private val PACK_SPECS = listOf(
        PackSpec(
            CAT_FUN,
            listOf("😂", "🤣", "😆", "😅", "😜", "🤪", "🙃", "🫠", "😬", "🤭", "😱", "😮", "🤯", "😵", "😭", "😤"),
            listOf("هموت ضحك", "مش قادر", "إيه الجمدان", "دماغي فصلت", "كفاية هزار", "يا لهوي", "يا سلام", "قوية أوي", "حصل بالظبط", "مش معقول", "مسخرة والله", "يا عيني"),
            listOf("", "يا جدع", "بجد!", "يا نجم", "والله", "أوي!", "ده!", "خالص", "يا صاحبي"),
            listOf("laugh", "shock", "wow", "wink", "cry", "boom"),
            listOf(0xFFF59E0B to 0xFFEF4444, 0xFF7C3AED to 0xFFEC4899, 0xFF0284C7 to 0xFF4F46E5, 0xFFEA580C to 0xFFF59E0B),
        ),
        PackSpec(
            CAT_CHEER,
            listOf("🏆", "🥇", "👏", "🥳", "🎉", "🎊", "👑", "🌟", "💯", "🙌", "💪", "✨", "🚀", "🎯", "🔥", "💎"),
            listOf("برافو عليك", "ألف مبروك", "عاش يا بطل", "المركز الأول", "مفيش زيك", "شغل عالي", "قمة الفخر", "أسطورة بجد", "قدوة والله", "نجاح مستحق", "بطل الجولة", "أحسنت"),
            listOf("", "يا وحش", "بامتياز", "النهاردة", "يا ملك", "يا قمر", "فوق!", "دايماً", "كده!"),
            listOf("applause", "victory", "party", "crown", "rocket", "congrats"),
            listOf(0xFF10B981 to 0xFF0284C7, 0xFFD97706 to 0xFFF59E0B, 0xFFEC4899 to 0xFF8B5CF6, 0xFF0D9488 to 0xFF2563EB),
        ),
        PackSpec(
            CAT_LOVE,
            listOf("❤️", "💖", "💕", "💗", "💞", "🥰", "😍", "😘", "🤗", "🌹", "💐", "🫶", "🙏", "✨", "🤍", "💙"),
            listOf("تسلم إيدك", "شكراً جداً", "يا أغلى حد", "نورت الدنيا", "كلك ذوق", "أحلى صديق", "فرحتني أوي", "ربنا يسعدك", "دايماً في ضهرك", "وردة ليك", "تقدير كبير", "أحلى تحية"),
            listOf("", "يا غالي", "من القلب", "والله", "دايماً", "يا طيب", "يا عسل", "بجد", "لك"),
            listOf("heart", "kiss", "sparkle", "music", "congrats"),
            listOf(0xFFE11D48 to 0xFFEC4899, 0xFFDB2777 to 0xFFF43F5E, 0xFF8B5CF6 to 0xFFEC4899, 0xFF0F766E to 0xFF059669),
        ),
        PackSpec(
            CAT_STUDY,
            listOf("🎓", "📚", "📖", "✍️", "🧠", "💡", "🔬", "🧪", "📐", "📊", "💻", "🖥️", "📝", "🎯", "⏳", "🏅"),
            listOf("يلا نذاكر", "شد حيلك", "خلّص المتراكم", "ركز يا بطل", "درس واحد كمان", "جولة معسكر", "برافو مذاكرة", "أحلى تركيز", "قدها في البكالوريا", "قفلنا الفصل", "فهمتها خلاص", "معلومة ذهبية"),
            listOf("", "دلوقتي", "بهدوء", "صح!", "يا دكتور", "يا مهندس", "بجد!", "على طول", "تاني"),
            listOf("bell", "think", "congrats", "rocket", "coffee", "salute"),
            listOf(0xFF4338CA to 0xFF0284C7, 0xFF0F766E to 0xFF0D9488, 0xFF1D4ED8 to 0xFF4F46E5, 0xFF0284C7 to 0xFF06B6D4),
        ),
        PackSpec(
            CAT_EXAMS,
            listOf("📝", "✅", "💯", "⏰", "🔔", "📋", "🏅", "🎓", "🧠", "❓", "✔️", "⚡", "📈", "🔍", "🎯", "🏆"),
            listOf("وقت الامتحان", "الدرجة النهائية", "إجابة صح", "راجع كويس", "حل سريع", "تركيز كامل", "هتقفل المادة", "سؤال سهل", "امتحان عدى", "ألف مبروك النجاح", "تحقق من الحل", "مراجعة أخيرة"),
            listOf("", "يا بطل", "100%", "بإذن الله", "دلوقتي", "تمام", "تاني", "صح!", "اليوم"),
            listOf("bell", "victory", "alert", "applause", "think", "congrats"),
            listOf(0xFF059669 to 0xFF0284C7, 0xFFB91C1C to 0xFFEA580C, 0xFF4338CA to 0xFF7C3AED, 0xFF0E7490 to 0xFF0D9488),
        ),
        PackSpec(
            CAT_COFFEE,
            listOf("☕", "🍵", "🌙", "🌌", "🌃", "🦉", "✨", "🎧", "🎵", "🕯️", "🍫", "🧃", "💤", "😴", "🌟", "⏰"),
            listOf("كوباية قهوة", "معسكر السهر", "سهّرنا مذاكرة", "فوق معايا", "مزاج عالي", "هدوء الليل", "استراحة قصيرة", "شاي بالنعناع", "ليلة إنجاز", "نكمل الصبح", "تصبح على خير", "الفجر قرب"),
            listOf("", "وتكمل", "يا سهران", "بهدوء", "دلوقتي", "والله", "يا نجم", "على رواقة", "تاني"),
            listOf("coffee", "night", "music", "sparkle", "bell"),
            listOf(0xFF78350F to 0xFFD97706, 0xFF312E81 to 0xFF6D28D9, 0xFF1E293B to 0xFF0284C7, 0xFF4C1D95 to 0xFFBE185D),
        ),
        PackSpec(
            CAT_PRAY,
            listOf("🤲", "🌙", "⭐", "✨", "🕊️", "🌿", "🤍", "💚", "☀️", "🌸", "💫", "🙏", "🌅", "🌟", "🌺", "💎"),
            listOf("بالتوفيق يا رب", "ربنا معاك", "الله يفتحها عليك", "إن شاء الله خير", "ربنا يكرمك", "دعوة حلوة ليك", "تسهّل كل صعب", "ربنا يطمنك", "أبشر بالخير", "اللهم توفيقك", "ربنا يسدد خطاك", "جبر خاطر"),
            listOf("", "يا بطل", "دايماً", "النهاردة", "يا رب", "بإذن الله", "في الامتحان", "يا غالي", "آمين"),
            listOf("heart", "sparkle", "congrats", "music", "night"),
            listOf(0xFF0F766E to 0xFF10B981, 0xFF047857 to 0xFF0284C7, 0xFF0369A1 to 0xFF6366F1, 0xFF166534 to 0xFF0D9488),
        ),
        PackSpec(
            CAT_HYPE,
            listOf("🔥", "⚡", "🚀", "💪", "🦅", "🦁", "⚔️", "🏁", "🎯", "💥", "🌪️", "⭐", "👑", "🏆", "🚀", "🛡️"),
            listOf("هات آخر ما عندك", "يلا بينا", "فوق يا وحش", "طاقة فول", "مستوى تاني", "مفيش توقف", "دوس بنزين", "سريع جداً", "جولة نارية", "قوة وإصرار", "إحنا قدها", "انطلق"),
            listOf("", "دلوقتي!", "يا بطل", "بسرعة", "فوراً", "للقمة", "بقوة!", "يا نجم", "على طول"),
            listOf("fire", "rocket", "alert", "boom", "crown", "victory"),
            listOf(0xFFEA580C to 0xFFDC2626, 0xFFCA8A04 to 0xFFEA580C, 0xFF2563EB to 0xFF06B6D4, 0xFF9333EA to 0xFFDC2626),
        ),
        PackSpec(
            CAT_QUICK,
            listOf("⚡", "🫡", "👍", "👌", "✔️", "🤝", "💬", "👀", "⏳", "🔄", "📍", "🚀", "🎉", "❗", "✨", "🙌"),
            listOf("تمام", "حاضر", "ماشي يا باشا", "ثانية واحدة", "وصلت الرسالة", "فهمت عليك", "يلا دلوقتي", "خلصت!", "جاهز تمام", "ممتاز", "كلام سليم", "متفقين"),
            listOf("", "يا فندم", "أكيد", "بسرعة", "حالا", "جداً", "صح!", "يا صاحبي", "👍"),
            listOf("salute", "alert", "wink", "sparkle", "bell", "applause"),
            listOf(0xFF047857 to 0xFF0D9488, 0xFF0369A1 to 0xFF0284C7, 0xFF475569 to 0xFF0F766E, 0xFF1D4ED8 to 0xFF0D9488),
        ),
        PackSpec(
            CAT_GREET,
            listOf("👋", "☀️", "🌅", "🌙", "🌸", "😊", "🤗", "🎉", "🕊️", "⭐", "💫", "🌹", "🤝", "✨", "☕", "🌟"),
            listOf("صباح الفل", "مساء الورد", "أهلاً وسهلاً", "نورت الجروب", "أخبارك إيه", "وحشتنا يا بطل", "سلام عليكم", "يومك سعيد", "مع السلامة", "نشوفك قريب", "ربنا يحفظك", "تصبح على خير"),
            listOf("", "يا غالي", "يا نجم", "النهاردة", "دايماً", "بكل خير", "يا صديقي", "يا بطل", "تاني"),
            listOf("music", "sparkle", "heart", "congrats", "night", "wink"),
            listOf(0xFF0284C7 to 0xFF10B981, 0xFF6366F1 to 0xFFEC4899, 0xFF0D9488 to 0xFFF59E0B, 0xFF3B82F6 to 0xFF8B5CF6),
        ),
    )

    // Generates 24 core + (10 packs × 108 unique variants) = 1,104 distinct offline sound stickers
    val ALL_STICKERS: List<SoundSticker> by lazy {
        val anims = StickerAnimType.entries
        buildList(1120) {
            addAll(CORE_STICKERS)
            var counter = 0
            PACK_SPECS.forEach { spec ->
                // 12 phrases × 9 endings = 108 distinct stickers per category
                for (pIdx in spec.basePhrases.indices) {
                    val base = spec.basePhrases[pIdx]
                    for (eIdx in spec.endings.indices) {
                        val end = spec.endings[eIdx]
                        val label = if (end.isEmpty()) base else "$base $end"
                        val emoji = spec.emojis[(pIdx * 3 + eIdx) % spec.emojis.size]
                        val soundBase = spec.soundBases[(pIdx + eIdx) % spec.soundBases.size]
                        val variant = (pIdx + eIdx * 2) % 10
                        val palette = spec.palettes[(pIdx + eIdx) % spec.palettes.size]
                        val anim = anims[(pIdx + eIdx) % anims.size]
                        counter += 1
                        add(
                            SoundSticker(
                                id = "stk_${spec.category.lowercase()}_$counter",
                                emoji = emoji,
                                label = label,
                                soundId = "${soundBase}_v$variant",
                                category = spec.category,
                                colorStartHex = palette.first,
                                colorEndHex = palette.second,
                                animationType = anim,
                            ),
                        )
                    }
                }
            }
        }
    }

    private val byIdMap: Map<String, SoundSticker> by lazy { ALL_STICKERS.associateBy { it.id } }

    fun byId(id: String?): SoundSticker? = if (id == null) null else byIdMap[id]
    fun bySoundId(soundId: String?): SoundSticker? =
        if (soundId == null) null else ALL_STICKERS.firstOrNull { it.soundId == soundId }

    fun inCategory(categoryId: String): List<SoundSticker> =
        if (categoryId == CAT_ALL) ALL_STICKERS else ALL_STICKERS.filter { it.category == categoryId }

    fun search(query: String, categoryId: String): List<SoundSticker> {
        val base = inCategory(categoryId)
        val q = query.trim().lowercase()
        if (q.isEmpty()) return base
        return base.filter { it.label.lowercase().contains(q) || it.emoji.contains(q) }
    }
}

/**
 * Zero-dependency pure-Kotlin PCM synthesizer using [AudioTrack] to play crisp,
 * varied sound effects for 1,100+ animated stickers instantly and offline.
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
        val lower = soundId.lowercase()
        val match = Regex("^([a-z]+)(?:_v(\\d+))?$").matchEntire(lower)
        val base = match?.groupValues?.getOrNull(1).orEmpty().ifBlank { lower }
        val variant = match?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
        val pitchScale = 0.85 + (variant % 10) * 0.045
        val tempoScale = 0.88 + (variant % 5) * 0.06

        fun f(hz: Double) = hz * pitchScale
        fun d(ms: Int) = (ms * tempoScale).toInt().coerceAtLeast(20)

        return when (base) {
            "laugh" -> sequence(
                tone(f(520.0), d(90), 0.35, slideTo = f(780.0)),
                silence(d(30)),
                tone(f(600.0), d(90), 0.38, slideTo = f(900.0)),
                silence(d(30)),
                tone(f(680.0), d(100), 0.40, slideTo = f(1040.0)),
                silence(d(30)),
                tone(f(760.0), d(130), 0.32, slideTo = f(560.0)),
            )
            "heart" -> sequence(
                chord(listOf(f(523.25), f(659.25)), d(140), 0.25),
                silence(20),
                chord(listOf(f(659.25), f(783.99)), d(140), 0.28),
                chord(listOf(f(783.99), f(1046.5)), d(260), 0.28),
            )
            "applause" -> sequence(
                clapBurst(d(55)), silence(d(45)),
                clapBurst(d(55)), silence(d(35)),
                clapBurst(d(65)), silence(d(30)),
                clapBurst(d(60)), silence(d(30)),
                clapBurst(d(80)), silence(d(40)),
                clapBurst(d(95)),
            )
            "shock" -> sequence(
                tone(f(880.0), d(90), 0.40, slideTo = f(220.0)),
                silence(20),
                tone(f(660.0), d(260), 0.42, slideTo = f(110.0)),
            )
            "fire" -> sequence(
                tone(f(260.0), d(110), 0.30, slideTo = f(640.0)),
                tone(f(440.0), d(130), 0.34, slideTo = f(1120.0)),
                chord(listOf(f(880.0), f(1174.66)), d(190), 0.24),
            )
            "cry" -> sequence(
                tone(f(620.0), d(180), 0.28, slideTo = f(460.0)),
                silence(d(35)),
                tone(f(500.0), d(200), 0.28, slideTo = f(350.0)),
                silence(d(35)),
                tone(f(400.0), d(280), 0.25, slideTo = f(260.0)),
            )
            "victory" -> sequence(
                tone(f(523.25), d(95), 0.35),
                tone(f(659.25), d(95), 0.35),
                tone(f(783.99), d(95), 0.35),
                chord(listOf(f(523.25), f(659.25), f(783.99), f(1046.5)), d(380), 0.22),
            )
            "kiss" -> sequence(
                tone(f(1200.0), d(75), 0.30, slideTo = f(420.0)),
                silence(25),
                tone(f(950.0), d(120), 0.32, slideTo = f(1580.0)),
            )
            "rocket" -> sequence(
                tone(f(140.0), d(320), 0.34, slideTo = f(920.0)),
                tone(f(920.0), d(220), 0.26, slideTo = f(1520.0)),
            )
            "think" -> sequence(
                tone(f(440.0), d(130), 0.26),
                silence(d(50)),
                tone(f(493.88), d(130), 0.26),
                silence(d(50)),
                tone(f(587.33), d(220), 0.26, slideTo = f(620.0)),
            )
            "night" -> sequence(
                tone(f(659.25), d(220), 0.22),
                tone(f(523.25), d(240), 0.20),
                chord(listOf(f(392.0), f(493.88)), d(420), 0.16),
            )
            "congrats", "sparkle" -> sequence(
                tone(f(587.33), d(85), 0.28),
                tone(f(739.99), d(85), 0.28),
                tone(f(880.0), d(85), 0.30),
                tone(f(1174.66), d(260), 0.28),
            )
            "coffee" -> sequence(
                tone(f(320.0), d(90), 0.28, slideTo = f(640.0)),
                silence(d(30)),
                tone(f(480.0), d(110), 0.30, slideTo = f(820.0)),
                chord(listOf(f(659.25), f(987.77)), d(180), 0.22),
            )
            "bell" -> sequence(
                bellTone(f(987.77), d(260), 0.32),
                silence(20),
                bellTone(f(1318.5), d(420), 0.28),
            )
            "boom" -> sequence(
                tone(f(180.0), d(280), 0.45, slideTo = f(55.0)),
                clapBurst(d(90)),
            )
            "wow" -> sequence(
                tone(f(330.0), d(150), 0.32, slideTo = f(740.0)),
                tone(f(740.0), d(220), 0.32, slideTo = f(1180.0)),
            )
            "salute" -> sequence(
                tone(f(523.25), d(80), 0.32),
                silence(25),
                tone(f(783.99), d(170), 0.34),
            )
            "music" -> sequence(
                tone(f(523.25), d(110), 0.26),
                tone(f(659.25), d(110), 0.26),
                tone(f(783.99), d(110), 0.26),
                tone(f(987.77), d(130), 0.26),
                chord(listOf(f(523.25), f(783.99), f(1046.5)), d(260), 0.20),
            )
            "party" -> sequence(
                tone(f(523.25), d(75), 0.30),
                tone(f(659.25), d(75), 0.30),
                tone(f(783.99), d(75), 0.32),
                tone(f(659.25), d(75), 0.30),
                chord(listOf(f(783.99), f(1046.5), f(1318.5)), d(320), 0.20),
            )
            "alert" -> sequence(
                tone(f(880.0), d(90), 0.36),
                silence(d(40)),
                tone(f(1174.66), d(90), 0.36),
                silence(d(40)),
                tone(f(1567.98), d(160), 0.30),
            )
            "wink" -> sequence(
                tone(f(700.0), d(75), 0.28, slideTo = f(1120.0)),
                silence(d(30)),
                tone(f(920.0), d(120), 0.28, slideTo = f(1380.0)),
            )
            "crown" -> sequence(
                chord(listOf(f(440.0), f(554.37), f(659.25)), d(140), 0.20),
                chord(listOf(f(554.37), f(659.25), f(880.0)), d(160), 0.22),
                chord(listOf(f(659.25), f(880.0), f(1108.73)), d(340), 0.20),
            )
            else -> sequence(
                tone(f(587.33), d(90), 0.26),
                tone(f(880.0), d(160), 0.26),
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
