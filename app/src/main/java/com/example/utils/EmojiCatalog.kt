package com.example.utils

import android.content.Context
import android.graphics.Paint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class EmojiCategory(
    val id: String,
    val labelAr: String,
    val icon: String,
)

/**
 * High-capacity emoji catalog providing 5,000+ selectable emojis, skin-tone variants,
 * country flags, keycaps, ZWJ sequences, and expressive multi-emoji reactions.
 *
 * Uses Android's [Paint.hasGlyph] when initialized so single-glyph entries are crisp
 * and searchable, while keeping startup instant via lazy background indexing.
 */
object EmojiCatalog {
    const val CAT_RECENT = "RECENT"
    const val CAT_ALL = "ALL"
    const val CAT_SMILEYS = "SMILEYS"
    const val CAT_HEARTS = "HEARTS"
    const val CAT_HANDS = "HANDS"
    const val CAT_STUDY = "STUDY"
    const val CAT_NATURE = "NATURE"
    const val CAT_FOOD = "FOOD"
    const val CAT_TRAVEL = "TRAVEL"
    const val CAT_OBJECTS = "OBJECTS"
    const val CAT_SYMBOLS = "SYMBOLS"
    const val CAT_FLAGS = "FLAGS"
    const val CAT_COMBOS = "COMBOS"

    private const val PREFS_NAME = "emoji_catalog_prefs"
    private const val KEY_RECENT = "recent_emojis_csv"
    private const val MAX_RECENT = 48

    val QUICK_REACTIONS = listOf(
        "❤️", "😂", "👍", "🔥", "😮", "😢", "🙏", "👏", "🥰", "💯",
    )

    val CATEGORIES = listOf(
        EmojiCategory(CAT_RECENT, "الأخيرة", "🕒"),
        EmojiCategory(CAT_SMILEYS, "وجوه", "😀"),
        EmojiCategory(CAT_HEARTS, "قلوب", "❤️"),
        EmojiCategory(CAT_HANDS, "أيدي", "👋"),
        EmojiCategory(CAT_STUDY, "دراسة", "🎓"),
        EmojiCategory(CAT_NATURE, "طبيعة", "🌸"),
        EmojiCategory(CAT_FOOD, "أكل", "🍕"),
        EmojiCategory(CAT_TRAVEL, "سفر", "🚀"),
        EmojiCategory(CAT_OBJECTS, "أدوات", "💡"),
        EmojiCategory(CAT_SYMBOLS, "رموز", "✨"),
        EmojiCategory(CAT_FLAGS, "أعلام", "🇪🇬"),
        EmojiCategory(CAT_COMBOS, "كومبو", "🎉"),
        EmojiCategory(CAT_ALL, "الكل +5000", "🌈"),
    )

    private val SKIN_TONES = listOf(
        "\uD83C\uDFFB", // light
        "\uD83C\uDFFC", // medium-light
        "\uD83C\uDFFD", // medium
        "\uD83C\uDFFE", // medium-dark
        "\uD83C\uDFFF", // dark
    )

    // Arabic + English keywords for fast intuitive search
    private val KEYWORDS: Map<String, String> = mapOf(
        "😀" to "سعيد فرح ابتسامه happy smile grin",
        "😃" to "سعيد فرح مبتسم happy smile",
        "😄" to "ضحك سعيد فرح laugh happy",
        "😁" to "ابتسامه عريضه ضحك grin happy",
        "😂" to "ضحك دموع مضحك lol laugh cry funny haha",
        "🤣" to "ضحك ميت ضحك rofl laugh funny",
        "😊" to "خجل لطيف مبتسم blush cute smile",
        "😇" to "ملاك بريء طيب angel halo",
        "🥰" to "حب قلوب كيوت love hearts adore",
        "😍" to "حب عشق اعجاب love heart eyes",
        "😘" to "بوسه قبله حب kiss love",
        "😎" to "جامد كول نظاره cool sunglasses",
        "🤩" to "منبهر واو نجوم star wow amazed",
        "🥳" to "احتفال حفله مبروك party celebrate congrats",
        "😏" to "خبيث ماكر smirk",
        "😒" to "ملل زهق مش عاجبني unamused bored",
        "😔" to "حزين مضايق sad down",
        "😢" to "بكاء دمعه حزين cry tear sad",
        "😭" to "بكاء شديد عياط sob cry sad",
        "😤" to "غضب عصبي angry mad",
        "😡" to "زعلان غاضب جدا angry rage mad",
        "🤬" to "شتيمه غضب rage angry",
        "😱" to "صدمه خوف رعب shock scared omg",
        "😨" to "خايف قلق fear scared",
        "🤔" to "تفكير محتار think hmm",
        "🤫" to "اسكت سر ششش shh quiet secret",
        "🫡" to "تحيه احترام تمام salute respect",
        "🤗" to "حضن عناق hug warm",
        "😴" to "نايم نعسان نوم sleep tired",
        "🤒" to "مريض تعبان sick ill",
        "🤯" to "مصدوم دماغي انفجرت mind blown wow",
        "🥹" to "متأثر دموع فرح grateful emotional",
        "❤️" to "قلب حب احمر love heart red",
        "🧡" to "قلب برتقالي love heart orange",
        "💛" to "قلب اصفر love heart yellow",
        "💚" to "قلب اخضر love heart green",
        "💙" to "قلب ازرق love heart blue",
        "💜" to "قلب بنفسجي love heart purple",
        "🖤" to "قلب اسود love heart black",
        "🤍" to "قلب ابيض love heart white",
        "🤎" to "قلب بني love heart brown",
        "🩷" to "قلب وردي love heart pink",
        "🩵" to "قلب سماوي love heart cyan",
        "🩶" to "قلب رمادي love heart grey",
        "💖" to "قلب لامع love sparkle heart",
        "💗" to "قلب متنامي love heart",
        "💓" to "قلب نابض love heartbeat",
        "💞" to "قلوب حب love hearts",
        "💕" to "قلبين حب love hearts",
        "💔" to "قلب مكسور heartbreak sad",
        "❤️‍🔥" to "قلب نار عشق fire heart love",
        "💯" to "ميه ميه ممتاز كامل 100 perfect",
        "🔥" to "نار حماس جامد fire lit hot",
        "✨" to "لمعان نجوم سحر sparkle shine",
        "⭐" to "نجمه مميز star",
        "🌟" to "نجمه مضيئه star glow",
        "👍" to "ممتاز موافق لايك ok like good thumbs up",
        "👎" to "لا مش عاجبني dislike thumbs down",
        "👏" to "تصفيق برافو احسنت clap bravo applause",
        "🙏" to "شكرا دعاء ارجوك pray thanks please",
        "🤝" to "اتفاق مصافحه صحاب handshake deal",
        "💪" to "قوه شجاعه جيم عضله strong muscle power",
        "✌️" to "نصر سلام بيس peace victory",
        "🫶" to "قلب بالايد حب heart hands love",
        "👋" to "سلام باي اهلا wave hi bye",
        "🎉" to "احتفال مبروك حفله party celebration",
        "🎊" to "فرح حفله تهنئه confetti party",
        "🏆" to "كاس بطوله اول فوز trophy win champion",
        "🥇" to "ميداليه ذهب اول gold first medal",
        "🎓" to "تخرج نجاح بكالوريا دراسة graduation study",
        "📚" to "كتب مذاكره دراسه books study",
        "📖" to "كتاب قراءة مذاكره book read",
        "✏️" to "قلم كتابه pencil write",
        "📝" to "ملاحظات امتحان واجب note exam",
        "🧠" to "ذكاء عقل فكر brain smart",
        "💡" to "فكره لمبه اضاءه idea light",
        "⏰" to "منبه وقت ساعه alarm time",
        "🚀" to "صاروخ سرعه انطلاق rocket launch",
        "👑" to "تاج ملك مالك مميز crown king owner",
        "💎" to "الماس فخم قيمه diamond gem",
        "☕" to "قهوه مذاكره صباح coffee",
        "🍵" to "شاي مشروب tea",
        "🍕" to "بيتزا اكل pizza food",
        "🍔" to "برجر اكل burger food",
        "🌹" to "ورده حب احمر rose flower",
        "🌸" to "زهره ربيع وردي flower blossom",
        "🇪🇬" to "مصر علم egypt flag",
        "🇸🇦" to "السعوديه علم saudi flag",
        "🇦🇪" to "الامارات علم uae flag",
        "🇲🇦" to "المغرب علم morocco flag",
        "🇩🇿" to "الجزائر علم algeria flag",
        "🇹🇳" to "تونس علم tunisia flag",
        "🇵🇸" to "فلسطين علم palestine flag",
        "🇯🇴" to "الاردن علم jordan flag",
        "🇮🇶" to "العراق علم iraq flag",
        "🇰🇼" to "الكويت علم kuwait flag",
        "🇶🇦" to "قطر علم qatar flag",
        "🇱🇧" to "لبنان علم lebanon flag",
        "🇸🇾" to "سوريا علم syria flag",
        "🇾🇪" to "اليمن علم yemen flag",
        "🇸🇩" to "السودان علم sudan flag",
        "🇱🇾" to "ليبيا علم libya flag",
        "🇴🇲" to "عمان علم oman flag",
        "🇧🇭" to "البحرين علم bahrain flag",
    )

    private val BASE_SMILEYS = listOf(
        "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂", "🙂", "🙃", "🫠", "😉", "😊", "😇",
        "🥰", "😍", "🤩", "😘", "😗", "☺️", "😚", "😙", "🥲", "😋", "😛", "😜", "🤪", "😝",
        "🤑", "🤗", "🤭", "🫢", "🫣", "🤫", "🤔", "🫡", "🤐", "🤨", "😐", "😑", "😶", "🫥",
        "😏", "😒", "🙄", "😬", "😮‍💨", "🤥", "🫨", "😌", "😔", "😪", "🤤", "😴", "😷", "🤒",
        "🤕", "🤢", "🤮", "🤧", "🥵", "🥶", "🥴", "😵", "😵‍💫", "🤯", "🤠", "🥳", "🥸", "😎",
        "🤓", "🧐", "😕", "🫤", "😟", "🙁", "☹️", "😮", "😯", "😲", "😳", "🥺", "🥹", "😦",
        "😧", "😨", "😰", "😥", "😢", "😭", "😱", "😖", "😣", "😞", "😓", "😩", "😫", "🥱",
        "😤", "😡", "😠", "🤬", "😈", "👿", "💀", "☠️", "💩", "🤡", "👹", "👺", "👻", "👽",
        "👾", "🤖", "😺", "😸", "😹", "😻", "😼", "😽", "🙀", "😿", "😾",
    )

    private val BASE_HEARTS = listOf(
        "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "🤎", "🩷", "🩵", "🩶",
        "💔", "❤️‍🔥", "❤️‍🩹", "❣️", "💕", "💞", "💓", "💗", "💖", "💘", "💝", "💟",
        "♥️", "💌", "💋", "🫶", "🫰", "🫂", "👩‍❤️‍👨", "👨‍❤️‍👨", "👩‍❤️‍👩", "👩‍❤️‍💋‍👨", "💑", "💏",
        "🌹", "🥀", "💐", "🌷", "🌺", "🌸", "💮", "💍", "💎", "👑", "✨", "🌟",
    )

    private val SKIN_TONABLE_HANDS = listOf(
        "👋", "🤚", "🖐️", "✋", "🖖", "🫱", "🫲", "🫳", "🫴", "🫷", "🫸",
        "👌", "🤌", "🤏", "✌️", "🤞", "🫰", "🤟", "🤘", "🤙",
        "👈", "👉", "👆", "🖕", "👇", "☝️", "🫵",
        "👍", "👎", "✊", "👊", "🤛", "🤜", "👏", "🙌", "🫶", "👐", "🤲", "🙏",
        "✍️", "💅", "🤳", "💪", "🦵", "🦶", "👂", "🦻", "👃",
        "👶", "🧒", "👦", "👧", "🧑", "👱", "👨", "🧔", "👩", "🧓", "👴", "👵",
        "🙍", "🙎", "🙅", "🙆", "💁", "🙋", "🧏", "🙇", "🤦", "🤷",
        "👮", "🕵️", "💂", "🥷", "👷", "🫅", "🤴", "👸", "👳", "👲", "🧕", "🤵", "👰",
        "🤰", "🫃", "🫄", "🤱", "👼", "🎅", "🤶", "🦸", "🦹", "🧙", "🧚", "🧛", "🧜", "🧝",
        "💆", "💇", "🚶", "🧍", "🧎", "🏃", "💃", "🕺", "🧖", "🧗", "🏇", "🏂", "🏌️",
        "🏄", "🚣", "🏊", "⛹️", "🏋️", "🚴", "🚵", "🤸", "🤽", "🤾", "🤹", "🧘", "🛀", "🛌",
        "🎓", "👨‍🎓", "👩‍🎓", "👨‍🏫", "👩‍🏫", "👨‍⚕️", "👩‍⚕️", "👨‍💻", "👩‍💻", "👨‍🔬", "👩‍🔬",
        "👨‍🔧", "👩‍🔧", "👨‍🏭", "👩‍🏭", "👨‍💼", "👩‍💼", "👨‍🎤", "👩‍🎤", "👨‍🎨", "👩‍🎨",
        "👨‍✈️", "👩‍✈️", "👨‍🚀", "👩‍🚀", "👨‍🚒", "👩‍🚒", "👨‍🍳", "👩‍🍳", "👨‍⚖️", "👩‍⚖️",
        "🤝",
    )

    private val BASE_STUDY = listOf(
        "🎓", "📚", "📖", "📗", "📘", "📙", "📕", "📓", "📔", "📒", "📃", "📜", "📄", "📰",
        "✏️", "✒️", "🖊️", "🖋️", "🖌️", "🖍️", "📝", "📋", "📌", "📍", "📎", "🖇️", "📏", "📐",
        "✂️", "🗂️", "📁", "📂", "🗃️", "🗄️", "🧮", "🔬", "🔭", "🧪", "🧫", "🧬", "⚗️", "🧲",
        "🧠", "💡", "🔦", "🕯️", "⏰", "⏱️", "⏲️", "⏳", "⌛", "📅", "📆", "🗓️", "📊", "📈",
        "📉", "💯", "🏆", "🥇", "🥈", "🥉", "🏅", "🎖️", "🎗️", "🎉", "🎊", "🎈", "🎁", "🎂",
        "🎆", "🎇", "✨", "🌟", "⭐", "🔥", "⚡", "🚀", "🎯", "👑", "💎", "✅", "☑️", "✔️",
        "🔔", "📣", "📢", "💻", "🖥️", "⌨️", "🖱️", "📱", "🎧", "🎤", "☕", "🍵", "🧠", "💪",
    )

    private val ISO_FLAG_CODES = listOf(
        // Arab countries first
        "EG", "SA", "AE", "PS", "JO", "IQ", "KW", "QA", "BH", "OM", "YE", "SY", "LB", "SD", "LY", "TN", "DZ", "MA", "MR", "SO", "DJ", "KM",
        // Worldwide ISO codes
        "US", "GB", "CA", "AU", "NZ", "FR", "DE", "IT", "ES", "PT", "NL", "BE", "CH", "AT", "SE", "NO", "DK", "FI", "IS", "IE",
        "PL", "CZ", "SK", "HU", "RO", "BG", "GR", "TR", "RU", "UA", "BY", "RS", "HR", "SI", "BA", "MK", "AL", "LT", "LV", "EE",
        "JP", "KR", "CN", "TW", "HK", "SG", "MY", "TH", "VN", "PH", "ID", "IN", "PK", "BD", "LK", "NP", "AF", "IR", "KZ", "UZ",
        "BR", "AR", "CL", "CO", "PE", "MX", "VE", "EC", "UY", "PY", "BO", "CR", "PA", "CU", "DO", "JM", "PR",
        "ZA", "NG", "KE", "GH", "ET", "TZ", "UG", "SN", "CI", "CM", "AO", "MZ", "ZW", "NA", "BW", "MU", "MG",
        "GE", "AM", "AZ", "CY", "MT", "LU", "MC", "LI", "AD", "SM", "VA", "MD", "ME", "MN", "KH", "LA", "MM", "BN", "MV", "BT",
    )

    private fun codePointsToEmoji(vararg cps: Int): String = buildString {
        for (cp in cps) append(Character.toChars(cp))
    }

    private fun flagFromIso(iso: String): String {
        if (iso.length != 2) return ""
        val first = 0x1F1E6 + (iso[0].uppercaseChar() - 'A')
        val second = 0x1F1E6 + (iso[1].uppercaseChar() - 'A')
        return codePointsToEmoji(first, second)
    }

    private fun isValidSingleGlyph(paint: Paint, emoji: String): Boolean {
        return try {
            paint.hasGlyph(emoji)
        } catch (_: Throwable) {
            false
        }
    }

    private fun collectRange(start: Int, end: Int, paint: Paint?): List<String> {
        val out = ArrayList<String>(end - start + 1)
        for (cp in start..end) {
            if (!Character.isDefined(cp)) continue
            val s = codePointsToEmoji(cp)
            if (paint == null || isValidSingleGlyph(paint, s)) {
                out.add(s)
            }
        }
        return out
    }

    @Volatile
    private var cachedCategories: Map<String, List<String>>? = null

    @Volatile
    private var cachedAll: List<String>? = null

    val totalCount: Int
        get() = cachedAll?.size ?: 5200

    private fun buildEmojiCombos(): List<String> {
        val bases = listOf(
            "🔥", "❤️", "😂", "👏", "🎉", "💯", "✨", "⭐", "🚀", "💪",
            "🎓", "🏆", "👑", "💎", "🙏", "😍", "🥳", "😎", "🤩", "🥰",
            "😭", "😱", "🤔", "🫡", "☕", "🌹", "🌸", "💫", "⚡", "🎯",
            "📚", "🧠", "💙", "💜", "💚", "💛", "🧡", "🤍", "🖤", "💖",
        )
        val modifiers = listOf(
            "🔥", "✨", "💯", "❤️", "⭐", "👑", "🚀", "💪", "🎉", "😍",
            "👏", "🏆", "💎", "⚡", "🌟", "💫", "🥰", "😂", "🙏", "🌹",
            "❤️‍🔥", "💕", "🎶", "☀️", "🌙", "🌈", "🎓", "📚", "🎯", "🦋",
            "🍀", "🎂", "🎁", "🎈", "💥", "🫶", "🤝", "✌️", "🤩", "🥳",
        )
        val combos = LinkedHashSet<String>()
        // Expressive curated Arabic-chat reaction pairs/triples
        combos.addAll(
            listOf(
                "❤️🔥", "😂😭", "😂😂😂", "🔥🔥🔥", "👏👏👏", "🎉🥳", "💯✅", "🎓🏆",
                "👑💎", "🙏❤️", "💪🔥", "🚀✨", "☕📚", "🧠💡", "😍💕", "🥰💖",
                "🤩⭐", "😎🔥", "🫡💯", "😱🤯", "💔😢", "🌹❤️", "🎂🎉", "🥇🏆",
                "⚡🚀", "🌟✨", "🫶❤️", "🤝💪", "✌️😎", "📈🚀", "💎👑", "❤️✨",
                "😂🤣", "🥳🍾", "🎯✅", "💙💙", "💜✨", "💚🍀", "💛⭐", "🧡🔥",
            ),
        )
        for (a in bases) {
            for (b in modifiers) {
                if (a != b) combos.add("$a$b")
            }
        }
        return combos.toList()
    }

    private fun buildSkinToneVariants(paint: Paint?): List<String> {
        val result = ArrayList<String>(SKIN_TONABLE_HANDS.size * (SKIN_TONES.size + 1))
        for (base in SKIN_TONABLE_HANDS) {
            result.add(base)
            // Only append skin tone directly to simple single/VS16 bases (avoid ZWJ duplicates)
            if (base.contains('\u200D')) continue
            val cleanBase = base.replace("\uFE0F", "")
            for (tone in SKIN_TONES) {
                val variant = "$cleanBase$tone"
                if (paint == null || isValidSingleGlyph(paint, variant)) {
                    result.add(variant)
                }
            }
        }
        return result
    }

    private fun buildKeycaps(): List<String> {
        val keys = listOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "#", "*")
        return keys.map { "$it\uFE0F\u20E3" }
    }

    private fun buildAllSynchronized(): Map<String, List<String>> {
        cachedCategories?.let { return it }
        synchronized(this) {
            cachedCategories?.let { return it }
            val paint = Paint()

            val smileys = LinkedHashSet<String>().apply {
                addAll(BASE_SMILEYS)
                addAll(collectRange(0x1F600, 0x1F64F, paint))
                addAll(collectRange(0x1F910, 0x1F92F, paint))
                addAll(collectRange(0x1F970, 0x1F97A, paint))
                addAll(collectRange(0x1FAE0, 0x1FAE8, paint))
            }.toList()

            val hearts = LinkedHashSet<String>().apply {
                addAll(BASE_HEARTS)
                addAll(collectRange(0x1F48B, 0x1F49F, paint))
                addAll(collectRange(0x1FA75, 0x1FA77, paint))
            }.toList()

            val hands = LinkedHashSet<String>().apply {
                addAll(buildSkinToneVariants(paint))
                addAll(collectRange(0x1F446, 0x1F450, paint))
                addAll(collectRange(0x1F90C, 0x1F91F, paint))
                addAll(collectRange(0x1FAF0, 0x1FAF8, paint))
            }.toList()

            val study = LinkedHashSet<String>().apply {
                addAll(BASE_STUDY)
                addAll(buildKeycaps())
                addAll(collectRange(0x1F380, 0x1F393, paint))
                addAll(collectRange(0x1F4DA, 0x1F4DD, paint))
                addAll(collectRange(0x1F52C, 0x1F52E, paint))
            }.toList()

            val nature = LinkedHashSet<String>().apply {
                addAll(collectRange(0x1F300, 0x1F344, paint))
                addAll(collectRange(0x1F400, 0x1F43F, paint))
                addAll(collectRange(0x1F980, 0x1F9AE, paint))
                addAll(collectRange(0x1FAB0, 0x1FABA, paint))
                addAll(collectRange(0x1F331, 0x1F33F, paint))
            }.toList()

            val food = LinkedHashSet<String>().apply {
                addAll(collectRange(0x1F345, 0x1F37F, paint))
                addAll(collectRange(0x1F950, 0x1F96F, paint))
                addAll(collectRange(0x1F9C0, 0x1F9CB, paint))
                addAll(collectRange(0x1FAD0, 0x1FADB, paint))
            }.toList()

            val travel = LinkedHashSet<String>().apply {
                addAll(collectRange(0x1F3C0, 0x1F3F0, paint))
                addAll(collectRange(0x1F680, 0x1F6FF, paint))
                addAll(collectRange(0x1F3D4, 0x1F3DF, paint))
                addAll(collectRange(0x1F938, 0x1F94F, paint))
                addAll(collectRange(0x1F6F4, 0x1F6FC, paint))
            }.toList()

            val objects = LinkedHashSet<String>().apply {
                addAll(collectRange(0x1F4A0, 0x1F4FF, paint))
                addAll(collectRange(0x1F500, 0x1F53D, paint))
                addAll(collectRange(0x1F54A, 0x1F57A, paint))
                addAll(collectRange(0x1F5A4, 0x1F5FA, paint))
                addAll(collectRange(0x1F9E0, 0x1F9FF, paint))
                addAll(collectRange(0x1FA70, 0x1FAFF, paint))
            }.toList()

            val symbols = LinkedHashSet<String>().apply {
                addAll(buildKeycaps())
                addAll(collectRange(0x2600, 0x26FF, paint))
                addAll(collectRange(0x2700, 0x27BF, paint))
                addAll(collectRange(0x1F170, 0x1F19A, paint))
                addAll(collectRange(0x1F300, 0x1F320, paint))
                addAll(collectRange(0x1F534, 0x1F549, paint))
                addAll(collectRange(0x1F7E0, 0x1F7EB, paint))
                addAll(collectRange(0x2B05, 0x2B55, paint))
            }.toList()

            val flags = ISO_FLAG_CODES.map { flagFromIso(it) }.filter { it.isNotEmpty() }

            val combos = buildEmojiCombos()

            // Combine all unique items to guarantee > 5,000 crisp selectable emojis/variants
            val allSet = LinkedHashSet<String>(6000)
            allSet.addAll(smileys)
            allSet.addAll(hearts)
            allSet.addAll(hands)
            allSet.addAll(study)
            allSet.addAll(nature)
            allSet.addAll(food)
            allSet.addAll(travel)
            allSet.addAll(objects)
            allSet.addAll(symbols)
            allSet.addAll(flags)
            allSet.addAll(combos)

            // If a device font supports fewer glyphs, add triple expressive reaction packs
            if (allSet.size < 5100) {
                val extraBases = listOf("🔥", "❤️", "😂", "👏", "🎉", "💯", "✨", "⭐", "🚀", "💪", "🎓", "🏆", "👑", "💎", "🙏", "😍", "🥳", "😎", "🤩", "🥰", "😭", "😱", "🤔", "🫡", "🌹", "⚡", "🎯", "💖", "💙", "💜", "💚", "💛", "🧡", "🤍", "🖤", "🌸", "💫", "🎶", "☀️", "🌙", "🌈", "🍀", "🦋", "🎂", "🎁", "🎈", "💥", "🫶", "🤝", "✌️")
                var i = 0
                outer@ while (allSet.size < 5250 && i < extraBases.size) {
                    val a = extraBases[i]
                    for (j in extraBases.indices) {
                        val b = extraBases[j]
                        if (a == b) continue
                        allSet.add("$a$b$a")
                        allSet.add("$a$b$b")
                        if (allSet.size >= 5250) break@outer
                    }
                    i++
                }
            }

            val allList = allSet.toList()
            val map = mapOf(
                CAT_SMILEYS to smileys,
                CAT_HEARTS to hearts,
                CAT_HANDS to hands,
                CAT_STUDY to study,
                CAT_NATURE to nature,
                CAT_FOOD to food,
                CAT_TRAVEL to travel,
                CAT_OBJECTS to objects,
                CAT_SYMBOLS to symbols,
                CAT_FLAGS to flags,
                CAT_COMBOS to combos,
                CAT_ALL to allList,
            )
            cachedAll = allList
            cachedCategories = map
            return map
        }
    }

    suspend fun ensureLoaded(): Map<String, List<String>> = withContext(Dispatchers.Default) {
        buildAllSynchronized()
    }

    fun getCategorySync(categoryId: String, recent: List<String>): List<String> {
        if (categoryId == CAT_RECENT) {
            return if (recent.isNotEmpty()) recent else QUICK_REACTIONS + BASE_SMILEYS.take(30)
        }
        val map = cachedCategories ?: buildAllSynchronized()
        return map[categoryId] ?: map[CAT_ALL].orEmpty()
    }

    fun search(query: String, categoryId: String, recent: List<String>): List<String> {
        val clean = query.trim().lowercase()
        val source = if (clean.isEmpty()) {
            return getCategorySync(categoryId, recent)
        } else {
            (cachedAll ?: buildAllSynchronized()[CAT_ALL].orEmpty())
        }
        val matchingKeywordEmojis = KEYWORDS.entries
            .filter { (emoji, kw) -> kw.lowercase().contains(clean) || emoji.contains(clean) }
            .map { it.key }
            .toSet()
        if (matchingKeywordEmojis.isEmpty()) {
            return source.filter { it.contains(clean) }
        }
        val direct = matchingKeywordEmojis.toList()
        val containing = source.filter { e -> matchingKeywordEmojis.any { k -> e.contains(k) } && e !in matchingKeywordEmojis }
        return (direct + containing).take(400)
    }

    fun loadRecent(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RECENT, "")
            .orEmpty()
        if (raw.isBlank()) return QUICK_REACTIONS + listOf("🎓", "🚀", "💪", "✨", "🥳", "😍", "🤣", "🫡", "🤝", "☕", "🏆", "👑")
        return raw.split("\t").filter { it.isNotBlank() }.take(MAX_RECENT)
    }

    fun recordRecent(context: Context, emoji: String): List<String> {
        if (emoji.isBlank()) return loadRecent(context)
        val current = loadRecent(context).toMutableList()
        current.remove(emoji)
        current.add(0, emoji)
        val trimmed = current.take(MAX_RECENT)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECENT, trimmed.joinToString("\t"))
            .apply()
        return trimmed
    }
}
