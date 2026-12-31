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
    const val INVITE_SCHEME = "baccalaureate"
    const val INVITE_HOST = "join"
    const val INVITE_WEB_PREFIX = "https://baccalaureate.app/join/"
    const val INVITE_DEEP_PREFIX = "baccalaureate://join/"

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

    fun deterministicPairId(uidA: String, uidB: String): String {
        val (first, second) = if (uidA <= uidB) uidA to uidB else uidB to uidA
        return "${first}_${second}"
    }

    fun directChatId(uidA: String, uidB: String): String = "dm_${deterministicPairId(uidA, uidB)}"

    fun inviteShareText(spaceName: String, kind: String, inviteCode: String): String {
        val label = if (kind == KIND_CHANNEL) "قناة" else "جروب"
        return buildString {
            appendLine("انضم إلى $label «$spaceName» على تطبيق بكالوريا!")
            appendLine("رابط الانضمام المباشر: $INVITE_DEEP_PREFIX$inviteCode")
            appendLine("أو الرابط: $INVITE_WEB_PREFIX$inviteCode")
            append("كود الدعوة: $inviteCode")
        }
    }

    fun friendShareText(displayName: String, friendCode: String): String =
        "أضفني كصديق على تطبيق بكالوريا للمذاكرة والتواصل!\nالاسم: $displayName\nكود الصداقة: $friendCode"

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
    val bio: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val roleEnum: UserRole get() = UserRole.fromRaw(role)
}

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
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SocialSpace(
    @DocumentId val id: String = "",
    val kind: String = SocialConstants.KIND_GROUP,
    val name: String = "",
    val description: String = "",
    val subject: String = "عام",
    val ownerId: String = "",
    val ownerName: String = "",
    val inviteCode: String = "",
    val inviteEnabled: Boolean = true,
    val publicSpace: Boolean = false,
    val onlyAdminsPost: Boolean = false,
    val adminUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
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
    fun canPost(uid: String, isAppAdmin: Boolean): Boolean =
        isAppAdmin || isSpaceAdmin(uid) || (!onlyAdminsPost && isMember(uid))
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
    val text: String = "",
    val replyToId: String? = null,
    val replyToName: String? = null,
    val replyToText: String? = null,
    val pinned: Boolean = false,
    val likedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val senderRoleEnum: UserRole get() = UserRole.fromRaw(senderRole)
}
