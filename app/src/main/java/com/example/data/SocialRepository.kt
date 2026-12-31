package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب Google أولاً.")

    private fun isOwnerSession(expectedUid: String): Boolean =
        auth.currentUser?.uid == expectedUid

    private fun logStreamError(error: Throwable, operation: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: return
        if (isOwnerSession(expectedUid)) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
    }

    // --- Public Privacy-Safe Directory & Friend Codes ---

    suspend fun ensureDirectoryProfile(
        displayName: String,
        studentTrack: String,
        role: UserRole,
        bio: String = "",
    ): Result<DirectoryUser> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "user_directory/$uid"
        return try {
            val cleanName = displayName.trim().ifBlank { "طالب بكالوريا" }.take(80)
            val cleanTrack = studentTrack.trim().ifBlank { "علمي علوم" }.take(40)
            val cleanBio = bio.trim().take(160)
            val friendCode = SocialConstants.generateFriendCode(uid)

            val dirRef = db.collection("user_directory").document(uid)
            val existing = dirRef.get().await()
            val effectiveCode = existing.getString("friendCode")?.takeIf { it.isNotBlank() } ?: friendCode

            val payload = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "studentTrack" to cleanTrack,
                "role" to role.name,
                "friendCode" to effectiveCode,
                "bio" to cleanBio,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            dirRef.set(payload).await()

            val codeRef = db.collection("friend_codes").document(effectiveCode)
            val codeSnap = codeRef.get().await()
            if (!codeSnap.exists()) {
                codeRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "studentTrack" to cleanTrack,
                        "friendCode" to effectiveCode,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else if (codeSnap.getString("userId") == uid) {
                codeRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "studentTrack" to cleanTrack,
                    ),
                ).await()
            }

            Result.success(
                DirectoryUser(
                    id = uid,
                    userId = uid,
                    displayName = cleanName,
                    studentTrack = cleanTrack,
                    role = role.name,
                    friendCode = effectiveCode,
                    bio = cleanBio,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeDirectory(userId: String): Flow<List<DirectoryUser>> = flow {
        val path = "user_directory"
        emitAll(
            db.collection(path)
                .limit(120L)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DirectoryUser::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).filter { it.userId.isNotBlank() && it.userId != userId }
                        .sortedBy { it.displayName }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun lookupUserByFriendCode(rawCode: String): Result<FriendCodeRecord> {
        val normalized = SocialConstants.normalizeFriendCode(rawCode)
        if (normalized.length < 6) {
            return Result.failure(IllegalArgumentException("أدخل كود صداقة صحيح (مثال: BAC-4K9M2Q)."))
        }
        val path = "friend_codes/$normalized"
        return try {
            val uid = requireUserId()
            val snap = db.collection("friend_codes").document(normalized).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("لم يتم العثور على طالب بهذا الكود."))
            }
            val record = snap.toObject(
                FriendCodeRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: return Result.failure(IllegalStateException("تعذر قراءة بيانات الطالب."))
            if (record.userId == uid) {
                return Result.failure(IllegalArgumentException("هذا هو كود الصداقة الخاص بك."))
            }
            Result.success(record)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    // --- Friends & Friend Requests ---

    fun observeFriendRequests(userId: String): Flow<List<FriendRequest>> = flow {
        val path = "friend_requests"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FriendRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun sendFriendRequest(
        myName: String,
        myTrack: String,
        toUserId: String,
        toName: String,
        toTrack: String,
    ): Result<Unit> {
        var path = "friend_requests"
        return try {
            val uid = requireUserId()
            require(toUserId.isNotBlank() && toUserId != uid) { "لا يمكنك إضافة نفسك كصديق." }
            val pairId = SocialConstants.deterministicPairId(uid, toUserId)
            val ref = db.collection("friend_requests").document(pairId)
            path = ref.path

            val existing = ref.get().await()
            if (existing.exists()) {
                val status = existing.getString("status").orEmpty()
                if (status == SocialConstants.REQ_ACCEPTED) {
                    return Result.failure(IllegalArgumentException("أنتما أصدقاء بالفعل! يمكنك بدء محادثة خاصة مباشرة."))
                }
                if (status == SocialConstants.REQ_PENDING) {
                    return if (existing.getString("toUserId") == uid) {
                        ref.update(
                            mapOf(
                                "status" to SocialConstants.REQ_ACCEPTED,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        ).await()
                        Result.success(Unit)
                    } else {
                        Result.failure(IllegalArgumentException("تم إرسال طلب الصداقة مسبقاً، بانتظار القبول."))
                    }
                }
                ref.update(
                    mapOf(
                        "fromUserId" to uid,
                        "fromName" to myName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                        "fromTrack" to myTrack.trim().ifBlank { "علمي علوم" }.take(40),
                        "toUserId" to toUserId,
                        "toName" to toName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                        "toTrack" to toTrack.trim().ifBlank { "علمي علوم" }.take(40),
                        "status" to SocialConstants.REQ_PENDING,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
                return Result.success(Unit)
            }

            val participants = listOf(uid, toUserId).sorted()
            ref.set(
                mapOf(
                    "fromUserId" to uid,
                    "fromName" to myName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                    "fromTrack" to myTrack.trim().ifBlank { "علمي علوم" }.take(40),
                    "toUserId" to toUserId,
                    "toName" to toName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                    "toTrack" to toTrack.trim().ifBlank { "علمي علوم" }.take(40),
                    "participantUids" to participants,
                    "status" to SocialConstants.REQ_PENDING,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToFriendRequest(requestId: String, accept: Boolean): Result<Unit> {
        val path = "friend_requests/$requestId"
        return try {
            requireUserId()
            val status = if (accept) SocialConstants.REQ_ACCEPTED else SocialConstants.REQ_DECLINED
            db.collection("friend_requests").document(requestId)
                .update(
                    mapOf(
                        "status" to status,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriendship(requestId: String): Result<Unit> {
        val path = "friend_requests/$requestId"
        return try {
            requireUserId()
            db.collection("friend_requests").document(requestId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Direct Private 1-on-1 Chats ---

    fun observeDirectChats(userId: String): Flow<List<DirectChat>> = flow {
        val path = "direct_chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DirectChat::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun openOrCreateDirectChat(
        myName: String,
        myTrack: String,
        otherUserId: String,
        otherName: String,
        otherTrack: String,
    ): Result<DirectChat> {
        var path = "direct_chats"
        return try {
            val uid = requireUserId()
            require(otherUserId.isNotBlank() && otherUserId != uid) { "اختر طالباً آخر لبدء المحادثة." }
            val chatId = SocialConstants.directChatId(uid, otherUserId)
            val ref = db.collection("direct_chats").document(chatId)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                val chat = snap.toObject(
                    DirectChat::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
                if (chat != null) return Result.success(chat)
            }
            val participants = listOf(uid, otherUserId).sorted()
            val names = mapOf(
                uid to myName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                otherUserId to otherName.trim().ifBlank { "صديق" }.take(80),
            )
            val tracks = mapOf(
                uid to myTrack.trim().ifBlank { "علمي علوم" }.take(40),
                otherUserId to otherTrack.trim().ifBlank { "بكالوريا" }.take(40),
            )
            ref.set(
                mapOf(
                    "participantUids" to participants,
                    "participantNames" to names,
                    "participantTracks" to tracks,
                    "lastMessageText" to "",
                    "lastMessageSenderId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(
                DirectChat(
                    id = chatId,
                    participantUids = participants,
                    participantNames = names,
                    participantTracks = tracks,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeDirectMessages(userId: String, chatId: String): Flow<List<DirectMessage>> = flow {
        val path = "direct_chats/$chatId/messages"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", userId)
                .limit(200L)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DirectMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun sendDirectMessage(
        chat: DirectChat,
        senderName: String,
        text: String,
        replyTo: DirectMessage? = null,
    ): Result<Unit> {
        var path = "direct_chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1200)
            require(cleanText.isNotEmpty()) { "اكتب رسالتك أولاً." }
            val msgRef = db.collection("direct_chats").document(chat.id)
                .collection("messages").document()
            path = msgRef.path
            val payload = mapOf(
                "chatId" to chat.id,
                "participantUids" to chat.participantUids,
                "senderId" to uid,
                "senderName" to senderName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                "text" to cleanText,
                "replyToId" to replyTo?.id?.ifBlank { null },
                "replyToName" to replyTo?.senderName?.take(80)?.ifBlank { null },
                "replyToText" to replyTo?.text?.take(200)?.ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            msgRef.set(payload).await()

            db.collection("direct_chats").document(chat.id).update(
                mapOf(
                    "lastMessageText" to cleanText.take(200),
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDirectMessage(chatId: String, messageId: String): Result<Unit> {
        val path = "direct_chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("direct_chats").document(chatId)
                .collection("messages").document(messageId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- WhatsApp-Style Groups & Channels ---

    fun observeMySpaces(userId: String): Flow<List<SocialSpace>> = flow {
        val path = "social_spaces"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SocialSpace::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    fun observePublicChannels(userId: String): Flow<List<SocialSpace>> = flow {
        val path = "social_spaces"
        emitAll(
            db.collection(path)
                .whereEqualTo("publicSpace", true)
                .limit(60L)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SocialSpace::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.memberCount }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun createSpace(
        kind: String,
        name: String,
        description: String,
        subject: String,
        publicSpace: Boolean,
        onlyAdminsPost: Boolean,
        ownerName: String,
    ): Result<SocialSpace> {
        var path = "social_spaces"
        return try {
            val uid = requireUserId()
            val cleanKind = if (kind == SocialConstants.KIND_CHANNEL) SocialConstants.KIND_CHANNEL else SocialConstants.KIND_GROUP
            val cleanName = name.trim().take(80)
            require(cleanName.length >= 2) { "اكتب اسماً واضحاً (حرفين على الأقل)." }
            val cleanDesc = description.trim().take(300)
            val cleanSubject = subject.trim().ifBlank { "عام" }.take(50)
            val cleanOwnerName = ownerName.trim().ifBlank { "طالب بكالوريا" }.take(80)
            val effectiveAdminsOnly = if (cleanKind == SocialConstants.KIND_CHANNEL) true else onlyAdminsPost
            val inviteCode = SocialConstants.generateInviteCode(8)

            val spaceRef = db.collection("social_spaces").document()
            path = spaceRef.path
            val payload = mapOf(
                "kind" to cleanKind,
                "name" to cleanName,
                "description" to cleanDesc,
                "subject" to cleanSubject,
                "ownerId" to uid,
                "ownerName" to cleanOwnerName,
                "inviteCode" to inviteCode,
                "inviteEnabled" to true,
                "publicSpace" to publicSpace,
                "onlyAdminsPost" to effectiveAdminsOnly,
                "adminUids" to listOf(uid),
                "memberUids" to listOf(uid),
                "memberCount" to 1L,
                "lastMessageText" to "",
                "lastMessageSenderName" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            spaceRef.set(payload).await()

            db.collection("space_invites").document(inviteCode).set(
                mapOf(
                    "spaceId" to spaceRef.id,
                    "inviteCode" to inviteCode,
                    "kind" to cleanKind,
                    "name" to cleanName,
                    "description" to cleanDesc,
                    "ownerId" to uid,
                    "memberCount" to 1L,
                    "inviteEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()

            Result.success(
                SocialSpace(
                    id = spaceRef.id,
                    kind = cleanKind,
                    name = cleanName,
                    description = cleanDesc,
                    subject = cleanSubject,
                    ownerId = uid,
                    ownerName = cleanOwnerName,
                    inviteCode = inviteCode,
                    inviteEnabled = true,
                    publicSpace = publicSpace,
                    onlyAdminsPost = effectiveAdminsOnly,
                    adminUids = listOf(uid),
                    memberUids = listOf(uid),
                    memberCount = 1L,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun lookupInvite(rawInput: String): Result<SpaceInvite> {
        val code = SocialConstants.extractInviteCode(rawInput)
        if (code.length < 5) {
            return Result.failure(IllegalArgumentException("رابط أو كود الدعوة غير صحيح."))
        }
        val path = "space_invites/$code"
        return try {
            requireUserId()
            val snap = db.collection("space_invites").document(code).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("لم يتم العثور على جروب أو قناة بهذا الرابط."))
            }
            val invite = snap.toObject(
                SpaceInvite::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: return Result.failure(IllegalStateException("تعذر قراءة بيانات الدعوة."))
            if (!invite.inviteEnabled) {
                return Result.failure(IllegalArgumentException("تم إيقاف رابط الدعوة هذا من قِبل المالك."))
            }
            Result.success(invite)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun joinSpaceByInvite(rawInput: String): Result<SocialSpace> {
        val inviteResult = lookupInvite(rawInput)
        val invite = inviteResult.getOrElse { return Result.failure(it) }
        val path = "social_spaces/${invite.spaceId}"
        return try {
            val uid = requireUserId()
            val spaceRef = db.collection("social_spaces").document(invite.spaceId)
            val snap = spaceRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("الجروب أو القناة لم تعد موجودة."))
            }
            val currentSpace = snap.toObject(
                SocialSpace::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: return Result.failure(IllegalStateException("تعذر قراءة بيانات الجروب."))
            if (!currentSpace.inviteEnabled || currentSpace.inviteCode != invite.inviteCode) {
                return Result.failure(IllegalArgumentException("انتهت صلاحية رابط الدعوة. اطلب رابطاً جديداً."))
            }
            if (uid !in currentSpace.memberUids) {
                spaceRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "memberCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            val updated = currentSpace.copy(
                memberUids = (currentSpace.memberUids + uid).distinct(),
                memberCount = if (uid in currentSpace.memberUids) currentSpace.memberCount else currentSpace.memberCount + 1L,
            )
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinPublicSpace(space: SocialSpace): Result<Unit> {
        val path = "social_spaces/${space.id}"
        return try {
            val uid = requireUserId()
            if (uid in space.memberUids) return Result.success(Unit)
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveSpace(space: SocialSpace): Result<Unit> {
        val path = "social_spaces/${space.id}"
        return try {
            val uid = requireUserId()
            require(space.ownerId != uid) { "بصفتك المالك لا يمكنك المغادرة؛ يمكنك حذف الجروب أو القناة بدلاً من ذلك." }
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(uid),
                    "adminUids" to FieldValue.arrayRemove(uid),
                    "memberCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSpaceSettings(
        space: SocialSpace,
        name: String,
        description: String,
        onlyAdminsPost: Boolean,
        inviteEnabled: Boolean,
        publicSpace: Boolean,
    ): Result<Unit> {
        val path = "social_spaces/${space.id}"
        return try {
            requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.length >= 2) { "الاسم قصير جداً." }
            val cleanDesc = description.trim().take(300)
            val effectiveAdminsOnly = if (space.isChannel) true else onlyAdminsPost
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "name" to cleanName,
                    "description" to cleanDesc,
                    "onlyAdminsPost" to effectiveAdminsOnly,
                    "inviteEnabled" to inviteEnabled,
                    "publicSpace" to publicSpace,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            if (space.inviteCode.isNotBlank()) {
                runCatching {
                    db.collection("space_invites").document(space.inviteCode).update(
                        mapOf(
                            "name" to cleanName,
                            "description" to cleanDesc,
                            "inviteEnabled" to inviteEnabled,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun regenerateInviteCode(space: SocialSpace): Result<String> {
        val path = "social_spaces/${space.id}"
        return try {
            val uid = requireUserId()
            val oldCode = space.inviteCode
            val newCode = SocialConstants.generateInviteCode(8)
            db.collection("space_invites").document(newCode).set(
                mapOf(
                    "spaceId" to space.id,
                    "inviteCode" to newCode,
                    "kind" to space.kind,
                    "name" to space.name,
                    "description" to space.description,
                    "ownerId" to uid,
                    "memberCount" to space.memberCount,
                    "inviteEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "inviteCode" to newCode,
                    "inviteEnabled" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            if (oldCode.isNotBlank() && oldCode != newCode) {
                runCatching { db.collection("space_invites").document(oldCode).delete().await() }
            }
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSpace(space: SocialSpace): Result<Unit> {
        val path = "social_spaces/${space.id}"
        return try {
            requireUserId()
            if (space.inviteCode.isNotBlank()) {
                runCatching { db.collection("space_invites").document(space.inviteCode).delete().await() }
            }
            db.collection("social_spaces").document(space.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Group / Channel Messages ---

    fun observeSpaceMessages(userId: String, spaceId: String): Flow<List<SpaceMessage>> = flow {
        val path = "social_spaces/$spaceId/messages"
        emitAll(
            db.collection(path)
                .limit(200L)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SpaceMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun sendSpaceMessage(
        space: SocialSpace,
        senderName: String,
        senderTrack: String,
        senderRole: UserRole,
        text: String,
        replyTo: SpaceMessage? = null,
    ): Result<Unit> {
        var path = "social_spaces/${space.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1200)
            require(cleanText.isNotEmpty()) { "اكتب رسالتك أولاً." }
            val cleanName = senderName.trim().ifBlank { "طالب بكالوريا" }.take(80)
            val msgRef = db.collection("social_spaces").document(space.id)
                .collection("messages").document()
            path = msgRef.path
            val payload = mapOf(
                "spaceId" to space.id,
                "senderId" to uid,
                "senderName" to cleanName,
                "senderTrack" to senderTrack.trim().ifBlank { "علمي علوم" }.take(40),
                "senderRole" to senderRole.name,
                "text" to cleanText,
                "replyToId" to replyTo?.id?.ifBlank { null },
                "replyToName" to replyTo?.senderName?.take(80)?.ifBlank { null },
                "replyToText" to replyTo?.text?.take(200)?.ifBlank { null },
                "pinned" to false,
                "likedBy" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            msgRef.set(payload).await()

            runCatching {
                db.collection("social_spaces").document(space.id).update(
                    mapOf(
                        "lastMessageText" to cleanText.take(200),
                        "lastMessageSenderName" to cleanName,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSpaceMessageLike(spaceId: String, messageId: String, currentlyLiked: Boolean): Result<Unit> {
        val path = "social_spaces/$spaceId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val update = if (currentlyLiked) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid)
            db.collection("social_spaces").document(spaceId)
                .collection("messages").document(messageId)
                .update("likedBy", update).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSpaceMessagePin(spaceId: String, messageId: String, pinned: Boolean): Result<Unit> {
        val path = "social_spaces/$spaceId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("social_spaces").document(spaceId)
                .collection("messages").document(messageId)
                .update("pinned", pinned).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSpaceMessage(spaceId: String, messageId: String): Result<Unit> {
        val path = "social_spaces/$spaceId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("social_spaces").document(spaceId)
                .collection("messages").document(messageId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
