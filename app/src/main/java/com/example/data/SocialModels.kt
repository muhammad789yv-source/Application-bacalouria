package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.SecureRandom

enum class PremiumThemePreset(
    val key: String,
    val labelAr: String,
    val colorStartHex: Long,
    val colorMidHex: Long,
    val colorEndHex: Long,
    val accentHex: Long,
) {
    ROYAL_GOLD(
        key = "ROYAL_GOLD",
        labelAr = "الملكي الذهبي",
        colorStartHex = 0xFF78350F,
        colorMidHex = 0xFFB45309,
        colorEndHex = 0xFF4F46E5,
        accentHex = 0xFFFDE047,
    ),
    NEON_VIOLET(
        key = "NEON_VIOLET",
        labelAr = "البنفسجي النيون",
        colorStartHex = 0xFF3B0764,
        colorMidHex = 0xFF7C3AED,
        colorEndHex = 0xFFEC4899,
        accentHex = 0xFFF0ABFC,
    ),
    OCEAN_EMERALD(
        key = "OCEAN_EMERALD",
        labelAr = "المحيط الزمردي",
        colorStartHex = 0xFF064E3B,
        colorMidHex = 0xFF0D9488,
        colorEndHex = 0xFF2563EB,
        accentHex = 0xFF6EE7B7,
    ),
    SUNSET_ROSE(
        key = "SUNSET_ROSE",
        labelAr = "الغروب الوردي",
        colorStartHex = 0xFF881337,
        colorMidHex = 0xFFE11D48,
        colorEndHex = 0xFFF97316,
        accentHex = 0xFFFDA4AF,
    ),
    CYBER_CYAN(
        key = "CYBER_CYAN",
        labelAr = "السماوي المتوهج",
        colorStartHex = 0xFF0C4A6E,
        colorMidHex = 0xFF0284C7,
        colorEndHex = 0xFF6366F1,
        accentHex = 0xFF7DD3FC,
    );

    companion object {
        fun fromKey(key: String?): PremiumThemePreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: ROYAL_GOLD
    }
}

data class VerificationPlanOption(
    val id: String,
    val targetType: String, // "USER" or "SPACE"
    val labelAr: String,
    val durationDays: Int,
    val priceEgp: Int,
    val highlight: String,
)

object SocialConstants {
    const val KIND_GROUP = "GROUP"
    const val KIND_CHANNEL = "CHANNEL"
    const val REQ_PENDING = "PENDING"
    const val REQ_ACCEPTED = "ACCEPTED"
    const val REQ_DECLINED = "DECLINED"
    const val VERIFY_PENDING = "PENDING"
    const val VERIFY_APPROVED = "APPROVED"
    const val VERIFY_REJECTED = "REJECTED"
    const val APPEAL_PENDING = "PENDING"
    const val APPEAL_APPROVED = "APPROVED"
    const val APPEAL_REJECTED = "REJECTED"
    const val TARGET_USER = "USER"
    const val TARGET_SPACE = "SPACE"
    const val MSG_TYPE_TEXT = "TEXT"
    const val MSG_TYPE_POLL = "POLL"
    const val MSG_TYPE_BOT = "BOT"
    const val MSG_TYPE_STICKER = "STICKER"
    const val BOT_NAME = "بوت سبام"
    const val INVITE_SCHEME = "baccalaureate"
    const val INVITE_HOST = "join"
    const val INVITE_WEB_PREFIX = "https://baccalaureate.app/join/"
    const val INVITE_DEEP_PREFIX = "baccalaureate://join/"
    const val DEFAULT_PAYMENT_INFO = "فودافون كاش / إنستاباي — تواصل مع إدارة التطبيق لتأكيد رقم التحويل قبل الدفع."

    val REACTION_EMOJIS = listOf("👍", "❤️", "🔥", "😂", "👏", "🎉")
    val STATUS_EMOJIS = listOf("👑", "⭐", "💎", "🔥", "🚀", "⚡", "🎓", "🏆", "✅", "💙")
    val SLOW_MODE_OPTIONS = listOf(0L, 10L, 30L, 60L)
    val REPORT_REASONS = listOf(
        "محتوى غير لائق أو مسيء",
        "إزعاج أو رسائل متكررة (سبام)",
        "احتيال أو انتحال شخصية",
        "نشر روابط مشبوهة",
        "مخالفة قواعد المجتمع الدراسي",
    )

    val VERIFICATION_PLANS = listOf(
        VerificationPlanOption("user_30", TARGET_USER, "توثيق حساب — شهر", 30, 50, "شارة زرقاء + ثيمات ملونة + إيموجي حالة"),
        VerificationPlanOption("user_90", TARGET_USER, "توثيق حساب — 3 شهور", 90, 120, "وفر 20% + أولوية في الدعم والظهور"),
        VerificationPlanOption("user_365", TARGET_USER, "توثيق حساب — سنة كاملة", 365, 390, "شارة ذهبية مميزة طوال العام"),
        VerificationPlanOption("space_30", TARGET_SPACE, "توثيق قناة/جروب — شهر", 30, 80, "شارة توثيق + حماية + أولوية البحث"),
        VerificationPlanOption("space_90", TARGET_SPACE, "توثيق قناة/جروب — 3 شهور", 90, 200, "توفير + تجديد سهل قبل الانتهاء"),
        VerificationPlanOption("space_365", TARGET_SPACE, "توثيق قناة/جروب — سنة كاملة", 365, 650, "توثيق دائم طوال السنة الدراسية"),
    )

    val PAYMENT_METHODS = listOf("فودافون كاش", "إنستاباي (InstaPay)", "أورانج كاش", "إتصالات كاش")

    private val SPAM_KEYWORDS = listOf(
        "bit.ly", "tinyurl", "t.me/joinchat", "اربح مال", "ربح فوري",
        "اضغط هنا للربح", "تسريب الامتحان", "هكر حسابات", "شحن مجاني",
        "free nitro", "crypto airdrop",
    )

    fun analyzeSpamMessage(text: String): String? {
        val lower = text.trim().lowercase()
        if (lower.isBlank()) return null
        val matched = SPAM_KEYWORDS.firstOrNull { lower.contains(it) }
        if (matched != null) return "تم رصد رابط أو عبارة سبام محتملة ($matched)."
        val repeatedChars = Regex("(.)\\1{9,}").containsMatchIn(lower)
        if (repeatedChars) return "تم رصد تكرار مفرط للأحرف (إزعاج)."
        val linkCount = Regex("https?://").findAll(lower).count()
        if (linkCount >= 3) return "تم رصد عدد كبير من الروابط داخل رسالة واحدة."
        return null
    }

    private val USERNAME_REGEX = Regex("^[a-z][a-z0-9_]{3,23}$")
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun generateFriendCode(seedUid: String): String {
        val clean = seedUid.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }
        val base = clean.take(6).padEnd(6, 'X')
        return "BAC-$base"
    }

    fun generateInviteCode(length: Int = 8): String = buildString(length) {
        repeat(length) {
            append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)])
        }
    }

    fun normalizeUsername(raw: String): String =
        raw.trim()
            .removePrefix("@")
            .lowercase()
            .filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }
            .take(24)

    fun isValidUsername(raw: String): Boolean = USERNAME_REGEX.matches(normalizeUsername(raw))

    fun formatHandle(raw: String): String {
        val clean = normalizeUsername(raw)
        return if (clean.isNotEmpty()) "@$clean" else ""
    }

    fun deterministicPairId(uidA: String, uidB: String): String {
        val (first, second) = if (uidA <= uidB) uidA to uidB else uidB to uidA
        return "${first}_${second}"
    }

    fun directChatId(uidA: String, uidB: String): String = "dm_${deterministicPairId(uidA, uidB)}"

    fun inviteShareText(spaceName: String, kind: String, inviteCode: String, username: String = ""): String {
        val label = if (kind == KIND_CHANNEL) "قناة" else "جروب"
        val handle = normalizeUsername(username)
        return buildString {
            appendLine("انضم إلى $label «$spaceName» على تطبيق بكالوريا!")
            if (handle.isNotEmpty()) appendLine("المعرّف: @$handle")
            appendLine("رابط الانضمام المباشر: $INVITE_DEEP_PREFIX$inviteCode")
            appendLine("أو الرابط: $INVITE_WEB_PREFIX$inviteCode")
            append("كود الدعوة: $inviteCode")
        }
    }

    fun friendShareText(displayName: String, friendCode: String, username: String = ""): String {
        val handle = normalizeUsername(username)
        return buildString {
            appendLine("أضفني كصديق على تطبيق بكالوريا للمذاكرة والتواصل!")
            appendLine("الاسم: $displayName")
            if (handle.isNotEmpty()) appendLine("اليوزرنيم: @$handle")
            append("كود الصداقة: $friendCode")
        }
    }

    private val INVITE_LINK_REGEX = Regex("(?:join/|code=)([A-Za-z0-9]{5,16})", RegexOption.IGNORE_CASE)
    private val INVITE_ARABIC_CODE_REGEX = Regex("(?:كود الدعوة|كود الانضمام|الكود)\\s*[:：]?\\s*([A-Za-z0-9]{5,16})", RegexOption.IGNORE_CASE)

    fun extractInviteCode(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        INVITE_LINK_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.uppercase() }
        INVITE_ARABIC_CODE_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.uppercase() }
        val firstToken = trimmed
            .lineSequence()
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
            .trim()
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore('/')
            .substringBefore(' ')
            .uppercase()
            .filter { it in 'A'..'Z' || it in '0'..'9' }
            .take(16)
        return firstToken
    }

    /** Detects a baccalaureate invite link or code inside a chat message so users can tap to join directly. */
    fun findInviteCodeInText(text: String): String? {
        if (text.isBlank()) return null
        INVITE_LINK_REGEX.find(text)?.groupValues?.getOrNull(1)?.let { code ->
            if (code.length in 5..16) return code.uppercase()
        }
        INVITE_ARABIC_CODE_REGEX.find(text)?.groupValues?.getOrNull(1)?.let { code ->
            if (code.length in 5..16) return code.uppercase()
        }
        return null
    }

    fun normalizeFriendCode(raw: String): String {
        val trimmed = raw.trim().uppercase()
        val afterColon = if (trimmed.contains(":")) trimmed.substringAfterLast(":") else trimmed
        val filtered = afterColon.filter { it in 'A'..'Z' || it in '0'..'9' || it == '-' }.trim('-')
        return if (filtered.startsWith("BAC-")) filtered.take(16) else if (filtered.length == 6) "BAC-$filtered" else filtered.take(16)
    }
}

@Keep
@IgnoreExtraProperties
data class DirectoryUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "طالب بكالوريا",
    val studentTrack: String = "علمي علوم",
    val role: String = UserRole.STUDENT.name,
    val friendCode: String = "",
    val username: String = "",
    val allowSearchByUsername: Boolean = true,
    val allowDirectMessages: Boolean = true,
    val bio: String = "",
    val verified: Boolean = false,
    val verifiedUntilMs: Long = 0L,
    val verifiedPlan: String = "",
    val verifiedEmoji: String = "⭐",
    val premiumTheme: String = PremiumThemePreset.ROYAL_GOLD.key,
    val statusEmoji: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val roleEnum: UserRole get() = UserRole.fromRaw(role)
    val isOwnerAccount: Boolean get() = roleEnum == UserRole.OWNER
    fun isVerifiedActive(nowMs: Long = System.currentTimeMillis()): Boolean =
        isOwnerAccount || (verified && (verifiedUntilMs == 0L || verifiedUntilMs > nowMs))
    fun remainingVerificationDays(nowMs: Long = System.currentTimeMillis()): Int =
        if (verifiedUntilMs <= nowMs) 0 else ((verifiedUntilMs - nowMs) / 86_400_000L).toInt().coerceAtLeast(1)
    val effectiveTheme: PremiumThemePreset get() = PremiumThemePreset.fromKey(premiumTheme)
    val effectiveStatusEmoji: String
        get() = statusEmoji.ifBlank { if (isOwnerAccount) "👑" else if (verified) "⭐" else "" }
    val isPrivateAccount: Boolean get() = !allowDirectMessages
}

@Keep
@IgnoreExtraProperties
data class UsernameRecord(
    @DocumentId val id: String = "",
    val handle: String = "",
    val ownerUid: String = "",
    val targetType: String = SocialConstants.TARGET_USER,
    val userId: String = "",
    val spaceId: String = "",
    val displayName: String = "",
    val studentTrack: String = "",
    val kind: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserBlock(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val blockedUserId: String = "",
    val blockedName: String = "",
    val blockedUsername: String = "",
    val blockedTrack: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FriendCodeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val studentTrack: String = "علمي علوم",
    val friendCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUserId: String = "",
    val fromName: String = "",
    val fromTrack: String = "",
    val toUserId: String = "",
    val toName: String = "",
    val toTrack: String = "",
    val participantUids: List<String> = emptyList(),
    val status: String = SocialConstants.REQ_PENDING,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun otherUserId(myUid: String): String = if (fromUserId == myUid) toUserId else fromUserId
    fun otherName(myUid: String): String = if (fromUserId == myUid) toName else fromName
    fun otherTrack(myUid: String): String = if (fromUserId == myUid) toTrack else fromTrack
    val isPending: Boolean get() = status == SocialConstants.REQ_PENDING
    val isAccepted: Boolean get() = status == SocialConstants.REQ_ACCEPTED
}

@Keep
@IgnoreExtraProperties
data class DirectChat(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantTracks: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageAt: Timestamp? = null,
    val lastDeliveredBy: Map<String, Long> = emptyMap(),
    val lastReadBy: Map<String, Long> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun otherUserId(myUid: String): String = participantUids.firstOrNull { it != myUid }.orEmpty()
    fun otherName(myUid: String): String = participantNames[otherUserId(myUid)].orEmpty().ifBlank { "صديق" }
    fun otherTrack(myUid: String): String = participantTracks[otherUserId(myUid)].orEmpty().ifBlank { "بكالوريا" }
    fun otherReadAtMs(myUid: String): Long = lastReadBy[otherUserId(myUid)] ?: 0L
    fun otherDeliveredAtMs(myUid: String): Long = maxOf(lastDeliveredBy[otherUserId(myUid)] ?: 0L, otherReadAtMs(myUid))
    fun isMessageSeenByOther(myUid: String, msgTimeMs: Long): Boolean = msgTimeMs > 0L && otherReadAtMs(myUid) >= msgTimeMs
    fun isMessageDeliveredToOther(myUid: String, msgTimeMs: Long): Boolean = msgTimeMs > 0L && otherDeliveredAtMs(myUid) >= msgTimeMs
}

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val participantUids: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val messageType: String = SocialConstants.MSG_TYPE_TEXT,
    val text: String = "",
    val replyToId: String? = null,
    val replyToName: String? = null,
    val replyToText: String? = null,
    val attachmentType: String = "NONE",
    val attachmentName: String? = null,
    val attachmentMime: String? = null,
    val attachmentUrl: String? = null,
    val attachmentBase64: String? = null,
    val attachmentBlobId: String? = null,
    val attachmentSizeBytes: Long = 0L,
    val attachmentDurationSec: Long = 0L,
    val stickerId: String? = null,
    val stickerEmoji: String? = null,
    val stickerLabel: String? = null,
    val stickerSoundId: String? = null,
    val stickerColorStart: Long = 0L,
    val stickerColorEnd: Long = 0L,
    val stickerAnim: String? = null,
    val reactions: Map<String, List<String>> = emptyMap(),
    val senderVerified: Boolean = false,
    val senderEmoji: String = "",
    val senderTheme: String = "",
    val edited: Boolean = false,
    val forwardedFromName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val isSticker: Boolean
        get() = messageType == SocialConstants.MSG_TYPE_STICKER && !stickerEmoji.isNullOrBlank()
    val createdAtMs: Long
        get() = createdAt?.toDate()?.time ?: 0L
    val attachment: MediaAttachment
        get() = MediaAttachment(
            type = attachmentType,
            name = attachmentName.orEmpty(),
            mime = attachmentMime.orEmpty(),
            url = attachmentUrl,
            base64 = attachmentBase64,
            blobId = attachmentBlobId,
            sizeBytes = attachmentSizeBytes,
            durationSec = attachmentDurationSec,
        )
}

@Keep
@IgnoreExtraProperties
data class SocialSpace(
    @DocumentId val id: String = "",
    val kind: String = SocialConstants.KIND_GROUP,
    val name: String = "",
    val description: String = "",
    val subject: String = "عام",
    val username: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val inviteCode: String = "",
    val inviteEnabled: Boolean = true,
    val publicSpace: Boolean = false,
    val onlyAdminsPost: Boolean = false,
    val slowModeSeconds: Long = 0L,
    val suspended: Boolean = false,
    val suspendReason: String = "",
    val verified: Boolean = false,
    val verifiedUntilMs: Long = 0L,
    val verifiedPlan: String = "",
    val verifiedEmoji: String = "✅",
    val expiredSubscription: Boolean = false,
    val spamBotEnabled: Boolean = true,
    val adminUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val bannedUids: List<String> = emptyList(),
    val mutedUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberCount: Long = 1L,
    val lastMessageText: String = "",
    val lastMessageSenderName: String = "",
    val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val isChannel: Boolean get() = kind == SocialConstants.KIND_CHANNEL
    val isGroup: Boolean get() = kind == SocialConstants.KIND_GROUP
    fun isOwner(uid: String): Boolean = ownerId == uid
    fun isSpaceAdmin(uid: String): Boolean = ownerId == uid || uid in adminUids
    fun isMember(uid: String): Boolean = ownerId == uid || uid in memberUids
    fun isBanned(uid: String): Boolean = uid in bannedUids
    fun isMuted(uid: String): Boolean = uid in mutedUids
    fun isVerifiedActive(nowMs: Long = System.currentTimeMillis()): Boolean =
        verified && !expiredSubscription && (verifiedUntilMs == 0L || verifiedUntilMs > nowMs)
    fun isSubscriptionExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        expiredSubscription || (verifiedUntilMs > 0L && verifiedUntilMs <= nowMs)
    fun remainingVerificationDays(nowMs: Long = System.currentTimeMillis()): Int =
        if (verifiedUntilMs <= nowMs) 0 else ((verifiedUntilMs - nowMs) / 86_400_000L).toInt().coerceAtLeast(1)
    fun memberDisplayName(uid: String): String =
        memberNames[uid]?.takeIf { it.isNotBlank() }
            ?: if (uid == ownerId) ownerName.ifBlank { "المالك" } else "عضو (${uid.take(5)})"
    fun canPost(uid: String, isAppAdmin: Boolean, nowMs: Long = System.currentTimeMillis()): Boolean =
        isAppAdmin || (!suspended && !isSubscriptionExpired(nowMs) && !isBanned(uid) && (isSpaceAdmin(uid) || (!isMuted(uid) && !onlyAdminsPost && isMember(uid))))
}

@Keep
@IgnoreExtraProperties
data class SpaceInvite(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val inviteCode: String = "",
    val kind: String = SocialConstants.KIND_GROUP,
    val name: String = "",
    val description: String = "",
    val username: String = "",
    val ownerId: String = "",
    val memberCount: Long = 1L,
    val inviteEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SpaceMessage(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderTrack: String = "",
    val senderRole: String = UserRole.STUDENT.name,
    val messageType: String = SocialConstants.MSG_TYPE_TEXT,
    val text: String = "",
    val replyToId: String? = null,
    val replyToName: String? = null,
    val replyToText: String? = null,
    val attachmentType: String = "NONE",
    val attachmentName: String? = null,
    val attachmentMime: String? = null,
    val attachmentUrl: String? = null,
    val attachmentBase64: String? = null,
    val attachmentBlobId: String? = null,
    val attachmentSizeBytes: Long = 0L,
    val attachmentDurationSec: Long = 0L,
    val pollQuestion: String? = null,
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, Long> = emptyMap(),
    val reactions: Map<String, List<String>> = emptyMap(),
    val isBotMessage: Boolean = false,
    val botName: String = "",
    val senderVerified: Boolean = false,
    val senderEmoji: String = "",
    val senderTheme: String = "",
    val pinned: Boolean = false,
    val edited: Boolean = false,
    val viewCount: Long = 0L,
    val forwardedFromName: String? = null,
    val likedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val senderRoleEnum: UserRole get() = UserRole.fromRaw(senderRole)
    val isPoll: Boolean get() = messageType == SocialConstants.MSG_TYPE_POLL && pollOptions.size >= 2
    val isOwnerMessage: Boolean get() = !isBotMessage && senderRoleEnum == UserRole.OWNER
    val attachment: MediaAttachment
        get() = MediaAttachment(
            type = attachmentType,
            name = attachmentName.orEmpty(),
            mime = attachmentMime.orEmpty(),
            url = attachmentUrl,
            base64 = attachmentBase64,
            blobId = attachmentBlobId,
            sizeBytes = attachmentSizeBytes,
            durationSec = attachmentDurationSec,
        )
}

@Keep
@IgnoreExtraProperties
data class VerificationRequest(
    @DocumentId val id: String = "",
    val requesterUid: String = "",
    val requesterName: String = "",
    val targetType: String = SocialConstants.TARGET_USER, // USER or SPACE
    val targetId: String = "",
    val targetName: String = "",
    val planId: String = "",
    val planLabel: String = "",
    val durationDays: Int = 30,
    val amountEgp: Int = 50,
    val paymentMethod: String = "",
    val transferReference: String = "",
    val receiptBase64: String? = null,
    val notes: String = "",
    val status: String = SocialConstants.VERIFY_PENDING,
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SpamBotAppeal(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val spaceName: String = "",
    val requesterUid: String = "",
    val requesterName: String = "",
    val appealType: String = "UNBAN", // UNBAN, UNSUSPEND, ACCOUNT_RESTORE
    val reason: String = "",
    val status: String = SocialConstants.APPEAL_PENDING,
    val resolvedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
