package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.SecureRandom

object SocialConstants {
    const val KIND_GROUP = "GROUP"
    const val KIND_CHANNEL = "CHANNEL"
    const val REQ_PENDING = "PENDING"
    const val REQ_ACCEPTED = "ACCEPTED"
    const val REQ_DECLINED = "DECLINED"
    const val TARGET_USER = "USER"
    const val TARGET_SPACE = "SPACE"
    const val MSG_TYPE_TEXT = "TEXT"
    const val MSG_TYPE_POLL = "POLL"
    const val INVITE_SCHEME = "baccalaureate"
    const val INVITE_HOST = "join"
    const val INVITE_WEB_PREFIX = "https://baccalaureate.app/join/"
    const val INVITE_DEEP_PREFIX = "baccalaureate://join/"

    val REACTION_EMOJIS = listOf("👍", "❤️", "🔥", "😂", "👏", "🎉")
    val SLOW_MODE_OPTIONS = listOf(0L, 10L, 30L, 60L)
    val REPORT_REASONS = listOf(
        "محتوى غير لائق أو مسيء",
        "إزعاج أو رسائل متكررة (سبام)",
        "احتيال أو انتحال شخصية",
        "نشر روابط مشبوهة",
        "مخالفة قواعد المجتمع الدراسي",
    )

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

    fun extractInviteCode(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val afterJoin = when {
            trimmed.contains("/join/", ignoreCase = true) ->
                trimmed.substringAfterLast("/join/", "")
            trimmed.contains("code=", ignoreCase = true) ->
                trimmed.substringAfter("code=", "")
            else -> trimmed
        }
        return afterJoin
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore('/')
            .substringBefore(' ')
            .uppercase()
            .filter { it in 'A'..'Z' || it in '0'..'9' }
            .take(16)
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
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val roleEnum: UserRole get() = UserRole.fromRaw(role)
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun otherUserId(myUid: String): String = participantUids.firstOrNull { it != myUid }.orEmpty()
    fun otherName(myUid: String): String = participantNames[otherUserId(myUid)].orEmpty().ifBlank { "صديق" }
    fun otherTrack(myUid: String): String = participantTracks[otherUserId(myUid)].orEmpty().ifBlank { "بكالوريا" }
}

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val participantUids: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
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
    val edited: Boolean = false,
    val forwardedFromName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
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
    val adminUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val bannedUids: List<String> = emptyList(),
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
    fun memberDisplayName(uid: String): String =
        memberNames[uid]?.takeIf { it.isNotBlank() }
            ?: if (uid == ownerId) ownerName.ifBlank { "المالك" } else "عضو (${uid.take(5)})"
    fun canPost(uid: String, isAppAdmin: Boolean): Boolean =
        isAppAdmin || (!suspended && !isBanned(uid) && (isSpaceAdmin(uid) || (!onlyAdminsPost && isMember(uid))))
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
    val pinned: Boolean = false,
    val edited: Boolean = false,
    val viewCount: Long = 0L,
    val forwardedFromName: String? = null,
    val likedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val senderRoleEnum: UserRole get() = UserRole.fromRaw(senderRole)
    val isPoll: Boolean get() = messageType == SocialConstants.MSG_TYPE_POLL && pollOptions.size >= 2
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
