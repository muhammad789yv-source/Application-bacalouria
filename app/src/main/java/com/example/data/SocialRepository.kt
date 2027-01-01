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

    private fun mediaAttachmentFields(attachment: MediaAttachment?): Map<String, Any> {
        val effective = attachment?.takeIf { it.hasContent }
        val fields = mutableMapOf<String, Any>(
            "attachmentType" to (effective?.type ?: "NONE"),
            "attachmentSizeBytes" to (effective?.sizeBytes ?: 0L),
            "attachmentDurationSec" to (effective?.durationSec ?: 0L),
        )
        if (effective != null) {
            if (effective.name.isNotBlank()) fields["attachmentName"] = effective.name.take(160)
            if (effective.mime.isNotBlank()) fields["attachmentMime"] = effective.mime.take(100)
            effective.url?.takeIf { it.isNotBlank() }?.let { fields["attachmentUrl"] = it.take(800) }
            effective.base64?.takeIf { it.isNotBlank() }?.let { fields["attachmentBase64"] = it }
            effective.blobId?.takeIf { it.isNotBlank() }?.let { fields["attachmentBlobId"] = it.take(128) }
        }
        return fields
    }

    private fun mediaPreviewText(text: String, attachment: MediaAttachment?): String {
        val clean = text.trim().take(1200)
        if (clean.isNotEmpty()) return clean
        return when (attachment?.type) {
            "IMAGE" -> "📷 صورة"
            "AUDIO" -> "🎤 رسالة صوتية"
            "FILE" -> "📎 ملف: ${attachment.name.ifBlank { "مرفق" }}"
            else -> ""
        }
    }

    // --- Public Privacy-Safe Directory, @Usernames & Friend Codes ---

    suspend fun ensureDirectoryProfile(
        displayName: String,
        studentTrack: String,
        role: UserRole,
        bio: String? = null,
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
            val friendCode = SocialConstants.generateFriendCode(uid)

            val dirRef = db.collection("user_directory").document(uid)
            val existing = dirRef.get().await()
            val effectiveCode = existing.getString("friendCode")?.takeIf { it.isNotBlank() } ?: friendCode
            val existingUsername = existing.getString("username").orEmpty()
            val existingAllowSearch = existing.getBoolean("allowSearchByUsername") ?: true
            val existingAllowDm = existing.getBoolean("allowDirectMessages") ?: true
            val effectiveBio = (bio ?: existing.getString("bio").orEmpty()).trim().take(160)

            val existingVerified = existing.getBoolean("verified") ?: false
            val existingVerifiedUntil = existing.getLong("verifiedUntilMs") ?: 0L
            val existingVerifiedPlan = existing.getString("verifiedPlan").orEmpty()
            val existingVerifiedEmoji = existing.getString("verifiedEmoji").orEmpty().ifBlank { if (role == UserRole.OWNER) "👑" else "⭐" }
            val existingTheme = existing.getString("premiumTheme").orEmpty().ifBlank { PremiumThemePreset.ROYAL_GOLD.key }
            val existingStatusEmoji = existing.getString("statusEmoji").orEmpty()

            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "studentTrack" to cleanTrack,
                    "role" to role.name,
                    "friendCode" to effectiveCode,
                    "username" to existingUsername,
                    "allowSearchByUsername" to existingAllowSearch,
                    "allowDirectMessages" to existingAllowDm,
                    "bio" to effectiveBio,
                    "verified" to (role == UserRole.OWNER),
                    "verifiedUntilMs" to 0L,
                    "verifiedPlan" to if (role == UserRole.OWNER) "OWNER_LIFETIME" else "",
                    "verifiedEmoji" to existingVerifiedEmoji,
                    "premiumTheme" to existingTheme,
                    "statusEmoji" to existingStatusEmoji,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                dirRef.set(payload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "studentTrack" to cleanTrack,
                    "role" to role.name,
                    "username" to existingUsername,
                    "allowSearchByUsername" to existingAllowSearch,
                    "allowDirectMessages" to existingAllowDm,
                    "bio" to effectiveBio,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                dirRef.update(updatePayload).await()
            }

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
                    username = existingUsername,
                    allowSearchByUsername = existingAllowSearch,
                    allowDirectMessages = existingAllowDm,
                    bio = effectiveBio,
                    verified = existingVerified || role == UserRole.OWNER,
                    verifiedUntilMs = existingVerifiedUntil,
                    verifiedPlan = existingVerifiedPlan,
                    verifiedEmoji = existingVerifiedEmoji,
                    premiumTheme = existingTheme,
                    statusEmoji = existingStatusEmoji,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun claimUserUsername(
        rawHandle: String,
        displayName: String,
        studentTrack: String,
    ): Result<String> {
        val handle = SocialConstants.normalizeUsername(rawHandle)
        if (!SocialConstants.isValidUsername(handle)) {
            return Result.failure(IllegalArgumentException("اليوزرنيم يجب أن يبدأ بحرف إنجليزي (4–24 حرف أو رقم أو _)."))
        }
        val path = "usernames/$handle"
        return try {
            val uid = requireUserId()
            val dirRef = db.collection("user_directory").document(uid)
            val handleRef = db.collection("usernames").document(handle)

            db.runTransaction { tx ->
                val dirSnap = tx.get(dirRef)
                if (!dirSnap.exists()) {
                    throw IllegalStateException("تعذر العثور على ملف الدليل بعد، أعد المحاولة بعد لحظة.")
                }
                val oldHandle = dirSnap.getString("username").orEmpty().trim()
                if (oldHandle.isNotBlank()) {
                    if (oldHandle == handle) {
                        return@runTransaction handle
                    }
                    throw IllegalStateException("تم تعيين اسم المستخدم مسبقاً (@$oldHandle) ولا يمكن تغييره.")
                }

                val existing = tx.get(handleRef)
                if (existing.exists() && existing.getString("ownerUid") != uid) {
                    throw IllegalArgumentException("هذا اليوزرنيم محجوز بالفعل، اختر غيره.")
                }
                if (!existing.exists()) {
                    tx.set(
                        handleRef,
                        mapOf(
                            "handle" to handle,
                            "ownerUid" to uid,
                            "targetType" to SocialConstants.TARGET_USER,
                            "userId" to uid,
                            "spaceId" to "",
                            "displayName" to displayName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                            "studentTrack" to studentTrack.trim().ifBlank { "علمي علوم" }.take(40),
                            "kind" to "",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                tx.update(
                    dirRef,
                    mapOf(
                        "username" to handle,
                        "allowSearchByUsername" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                handle
            }.await()

            Result.success(handle)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivacySettings(
        allowSearchByUsername: Boolean,
        allowDirectMessages: Boolean,
        bio: String,
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "user_directory/$uid"
        return try {
            db.collection("user_directory").document(uid).update(
                mapOf(
                    "allowSearchByUsername" to allowSearchByUsername,
                    "allowDirectMessages" to allowDirectMessages,
                    "bio" to bio.trim().take(160),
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

    suspend fun lookupUsername(rawHandle: String): Result<UsernameRecord> {
        val handle = SocialConstants.normalizeUsername(rawHandle)
        if (!SocialConstants.isValidUsername(handle)) {
            return Result.failure(IllegalArgumentException("أدخل @username صحيح (4–24 حرف إنجليزي/أرقام/_)."))
        }
        val path = "usernames/$handle"
        return try {
            requireUserId()
            val snap = db.collection("usernames").document(handle).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("لم يتم العثور على حساب أو قناة بهذا اليوزرنيم."))
            }
            val record = snap.toObject(
                UsernameRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: return Result.failure(IllegalStateException("تعذر قراءة بيانات اليوزرنيم."))
            Result.success(record)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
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

    // --- Personal Blocking ---

    fun observeBlockedUsers(userId: String): Flow<List<UserBlock>> = flow {
        val path = "user_blocks/$userId/blocked"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserBlock::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun blockUser(
        targetUid: String,
        targetName: String,
        targetUsername: String,
        targetTrack: String,
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "user_blocks/$uid/blocked/$targetUid"
        return try {
            require(targetUid.isNotBlank() && targetUid != uid) { "لا يمكنك حظر نفسك." }
            db.collection("user_blocks").document(uid)
                .collection("blocked").document(targetUid)
                .set(
                    mapOf(
                        "ownerUid" to uid,
                        "blockedUserId" to targetUid,
                        "blockedName" to targetName.trim().ifBlank { "مستخدم" }.take(80),
                        "blockedUsername" to SocialConstants.normalizeUsername(targetUsername),
                        "blockedTrack" to targetTrack.trim().take(40),
                        "createdAt" to FieldValue.serverTimestamp(),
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

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "user_blocks/$uid/blocked/$targetUid"
        return try {
            db.collection("user_blocks").document(uid)
                .collection("blocked").document(targetUid)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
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

    private suspend fun checkCanDirectMessage(
        senderUid: String,
        targetUid: String,
        isAdmin: Boolean,
    ): Result<Unit> {
        if (isAdmin || targetUid.isBlank() || targetUid == senderUid) return Result.success(Unit)
        return try {
            val targetDir = db.collection("user_directory").document(targetUid).get().await()
            val allowsDm = targetDir.getBoolean("allowDirectMessages") ?: true
            if (allowsDm) return Result.success(Unit)
            val pairId = SocialConstants.deterministicPairId(senderUid, targetUid)
            val reqSnap = db.collection("friend_requests").document(pairId).get().await()
            val areFriends = reqSnap.exists() && reqSnap.getString("status") == SocialConstants.REQ_ACCEPTED
            if (areFriends) {
                Result.success(Unit)
            } else {
                Result.failure(
                    IllegalStateException("هذا الحساب خاص ولا يستقبل رسائل إلا من الأصدقاء — أرسل طلب صداقة أولاً."),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Let Firestore security rules be the final authoritative check if lookup fails transiently
            Result.success(Unit)
        }
    }

    suspend fun openOrCreateDirectChat(
        myName: String,
        myTrack: String,
        otherUserId: String,
        otherName: String,
        otherTrack: String,
        isAdmin: Boolean = false,
    ): Result<DirectChat> {
        var path = "direct_chats"
        return try {
            val uid = requireUserId()
            require(otherUserId.isNotBlank() && otherUserId != uid) { "اختر طالباً آخر لبدء المحادثة." }
            val privacyCheck = checkCanDirectMessage(uid, otherUserId, isAdmin)
            if (privacyCheck.isFailure) {
                return Result.failure(privacyCheck.exceptionOrNull()!!)
            }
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
            val msg = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.let { fe ->
                if (fe.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    val uid = auth.currentUser?.uid.orEmpty()
                    val diag = if (uid.isNotBlank() && otherUserId.isNotBlank()) {
                        checkCanDirectMessage(uid, otherUserId, isAdmin).exceptionOrNull()?.message
                    } else null
                    diag ?: "تعذر فتح المحادثة الخاصة الآن — تأكد من عدم وجود حظر أو أن حساب الطرف الآخر يسمح بالرسائل."
                } else null
            }
            Result.failure(if (msg != null) IllegalStateException(msg, e) else e)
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
        attachment: MediaAttachment? = null,
        forwardedFromName: String? = null,
        senderVerified: Boolean = false,
        senderEmoji: String = "",
        senderTheme: String = "",
        isAdmin: Boolean = false,
    ): Result<Unit> {
        var path = "direct_chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val otherUid = chat.otherUserId(uid)
            val effectiveText = mediaPreviewText(text, attachment)
            require(effectiveText.isNotEmpty()) { "اكتب رسالتك أو أرفق ملفاً أولاً." }
            val msgRef = db.collection("direct_chats").document(chat.id)
                .collection("messages").document()
            path = msgRef.path
            val payload = mutableMapOf<String, Any>(
                "chatId" to chat.id,
                "participantUids" to chat.participantUids,
                "senderId" to uid,
                "senderName" to senderName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                "messageType" to SocialConstants.MSG_TYPE_TEXT,
                "text" to effectiveText,
                "reactions" to emptyMap<String, List<String>>(),
                "senderVerified" to senderVerified,
                "senderEmoji" to senderEmoji.take(16),
                "senderTheme" to senderTheme.take(30),
                "edited" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            payload.putAll(mediaAttachmentFields(attachment))
            replyTo?.id?.takeIf { it.isNotBlank() }?.let { payload["replyToId"] = it }
            replyTo?.senderName?.takeIf { it.isNotBlank() }?.let { payload["replyToName"] = it.take(80) }
            replyTo?.text?.takeIf { it.isNotBlank() }?.let { payload["replyToText"] = it.take(200) }
            forwardedFromName?.takeIf { it.isNotBlank() }?.let { payload["forwardedFromName"] = it.take(80) }
            msgRef.set(payload).await()

            runCatching {
                db.collection("direct_chats").document(chat.id).update(
                    mapOf(
                        "lastMessageText" to effectiveText.take(200),
                        "lastMessageSenderId" to uid,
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
            val msg = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.let { fe ->
                if (fe.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    val uid = auth.currentUser?.uid.orEmpty()
                    val otherUid = chat.otherUserId(uid)
                    val diag = if (uid.isNotBlank() && otherUid.isNotBlank()) {
                        checkCanDirectMessage(uid, otherUid, isAdmin).exceptionOrNull()?.message
                    } else null
                    diag ?: "تعذر إرسال الرسالة الخاصة — تحقق من إعدادات الخصوصية أو الحظر."
                } else null
            }
            Result.failure(if (msg != null) IllegalStateException(msg, e) else e)
        }
    }

    suspend fun sendDirectSticker(
        chat: DirectChat,
        senderName: String,
        sticker: com.example.utils.SoundSticker,
        replyTo: DirectMessage? = null,
        senderVerified: Boolean = false,
        senderEmoji: String = "",
        senderTheme: String = "",
        isAdmin: Boolean = false,
    ): Result<Unit> {
        var path = "direct_chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val preview = "🔊 ${sticker.emoji} ${sticker.label}".take(200)
            val msgRef = db.collection("direct_chats").document(chat.id)
                .collection("messages").document()
            path = msgRef.path
            val payload = mutableMapOf<String, Any>(
                "chatId" to chat.id,
                "participantUids" to chat.participantUids,
                "senderId" to uid,
                "senderName" to senderName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                "messageType" to SocialConstants.MSG_TYPE_STICKER,
                "text" to "${sticker.emoji} ${sticker.label}".take(200),
                "stickerId" to sticker.id.take(60),
                "stickerEmoji" to sticker.emoji.take(32),
                "stickerLabel" to sticker.label.take(80),
                "stickerSoundId" to sticker.soundId.take(40),
                "stickerColorStart" to sticker.colorStartHex,
                "stickerColorEnd" to sticker.colorEndHex,
                "stickerAnim" to sticker.animationType.key.take(20),
                "reactions" to emptyMap<String, List<String>>(),
                "attachmentType" to "NONE",
                "attachmentSizeBytes" to 0L,
                "attachmentDurationSec" to 0L,
                "senderVerified" to senderVerified,
                "senderEmoji" to senderEmoji.take(16),
                "senderTheme" to senderTheme.take(30),
                "edited" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            replyTo?.id?.takeIf { it.isNotBlank() }?.let { payload["replyToId"] = it }
            replyTo?.senderName?.takeIf { it.isNotBlank() }?.let { payload["replyToName"] = it.take(80) }
            replyTo?.text?.takeIf { it.isNotBlank() }?.let { payload["replyToText"] = it.take(200) }
            msgRef.set(payload).await()

            runCatching {
                db.collection("direct_chats").document(chat.id).update(
                    mapOf(
                        "lastMessageText" to preview,
                        "lastMessageSenderId" to uid,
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
            val msg = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.let { fe ->
                if (fe.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    val uid = auth.currentUser?.uid.orEmpty()
                    val otherUid = chat.otherUserId(uid)
                    val diag = if (uid.isNotBlank() && otherUid.isNotBlank()) {
                        checkCanDirectMessage(uid, otherUid, isAdmin).exceptionOrNull()?.message
                    } else null
                    diag ?: "تعذر إرسال الملصق الصوتي — تحقق من إعدادات الخصوصية أو الحظر."
                } else null
            }
            Result.failure(if (msg != null) IllegalStateException(msg, e) else e)
        }
    }

    suspend fun toggleDirectReaction(chatId: String, messageId: String, emoji: String): Result<Unit> {
        val path = "direct_chats/$chatId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val cleanEmoji = emoji.trim().take(32)
            require(cleanEmoji.isNotEmpty()) { "اختر إيموجي للتفاعل." }
            val ref = db.collection("direct_chats").document(chatId).collection("messages").document(messageId)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val current = (snap.get("reactions") as? Map<*, *>)
                    ?.mapNotNull { (k, v) ->
                        val key = k as? String ?: return@mapNotNull null
                        val list = (v as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                        key to list.toMutableList()
                    }?.toMap()?.toMutableMap() ?: mutableMapOf()
                val bucket = current.getOrPut(cleanEmoji) { mutableListOf() }
                if (uid in bucket) bucket.remove(uid) else bucket.add(uid)
                if (bucket.isEmpty()) current.remove(cleanEmoji)
                tx.update(ref, "reactions", current)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markDirectChatDelivered(chatId: String, deliveredAtMs: Long): Result<Unit> {
        if (chatId.isBlank() || deliveredAtMs <= 0L) return Result.success(Unit)
        val path = "direct_chats/$chatId"
        return try {
            val uid = requireUserId()
            db.collection("direct_chats").document(chatId)
                .update(
                    mapOf(
                        "lastDeliveredBy.$uid" to deliveredAtMs,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Silent best-effort receipt update
            Result.failure(e)
        }
    }

    suspend fun markDirectChatRead(chatId: String, readAtMs: Long): Result<Unit> {
        if (chatId.isBlank() || readAtMs <= 0L) return Result.success(Unit)
        val path = "direct_chats/$chatId"
        return try {
            val uid = requireUserId()
            db.collection("direct_chats").document(chatId)
                .update(
                    mapOf(
                        "lastReadBy.$uid" to readAtMs,
                        "lastDeliveredBy.$uid" to readAtMs,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Silent best-effort receipt update
            Result.failure(e)
        }
    }

    suspend fun editDirectMessage(chatId: String, messageId: String, newText: String): Result<Unit> {
        val path = "direct_chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            val clean = newText.trim().take(1200)
            require(clean.isNotEmpty()) { "النص لا يمكن أن يكون فارغاً." }
            db.collection("direct_chats").document(chatId)
                .collection("messages").document(messageId)
                .update(mapOf("text" to clean, "edited" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDirectMessage(chatId: String, messageId: String): Result<Unit> {
        val path = "direct_chats/$chatId/messages/$messageId"
        return try {
            val uid = requireUserId()
            db.collection("direct_chats").document(chatId)
                .collection("messages").document(messageId)
                .delete().await()
            runCatching {
                val chatRef = db.collection("direct_chats").document(chatId)
                val chatSnap = chatRef.get().await()
                if (chatSnap.exists() && chatSnap.getString("lastMessageSenderId") == uid) {
                    val remaining = chatRef.collection("messages")
                        .whereArrayContains("participantUids", uid)
                        .limit(50L)
                        .get()
                        .await()
                        .toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .maxByOrNull { it.createdAt ?: Timestamp(0, 0) }
                    val nextText = remaining?.text?.take(200) ?: ""
                    val nextSender = remaining?.senderId?.takeIf { it.isNotBlank() } ?: uid
                    val nextTime = remaining?.createdAt ?: FieldValue.serverTimestamp()
                    chatRef.update(
                        mapOf(
                            "lastMessageText" to nextText,
                            "lastMessageSenderId" to nextSender,
                            "lastMessageAt" to nextTime,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Telegram-Style Groups & Channels ---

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

    fun observeAllSpacesForAdmin(userId: String): Flow<List<SocialSpace>> = flow {
        val path = "social_spaces"
        emitAll(
            db.collection(path)
                .limit(150L)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SocialSpace::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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
        username: String = "",
        publicSpace: Boolean,
        onlyAdminsPost: Boolean,
        slowModeSeconds: Long = 0L,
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
            val cleanHandle = SocialConstants.normalizeUsername(username)
            if (cleanHandle.isNotEmpty() && !SocialConstants.isValidUsername(cleanHandle)) {
                return Result.failure(IllegalArgumentException("معرّف القناة/الجروب غير صالح (4–24 حرف إنجليزي/أرقام/_)."))
            }
            if (cleanHandle.isNotEmpty()) {
                val snap = db.collection("usernames").document(cleanHandle).get().await()
                if (snap.exists()) {
                    return Result.failure(IllegalArgumentException("المعرّف @$cleanHandle محجوز بالفعل."))
                }
            }
            val effectiveAdminsOnly = if (cleanKind == SocialConstants.KIND_CHANNEL) true else onlyAdminsPost
            val effectiveSlowMode = if (slowModeSeconds in SocialConstants.SLOW_MODE_OPTIONS) slowModeSeconds else 0L
            val inviteCode = SocialConstants.generateInviteCode(8)

            val spaceRef = db.collection("social_spaces").document()
            path = spaceRef.path
            val payload = mapOf(
                "kind" to cleanKind,
                "name" to cleanName,
                "description" to cleanDesc,
                "subject" to cleanSubject,
                "username" to cleanHandle,
                "ownerId" to uid,
                "ownerName" to cleanOwnerName,
                "inviteCode" to inviteCode,
                "inviteEnabled" to true,
                "publicSpace" to publicSpace,
                "onlyAdminsPost" to effectiveAdminsOnly,
                "slowModeSeconds" to effectiveSlowMode,
                "suspended" to false,
                "adminUids" to listOf(uid),
                "memberUids" to listOf(uid),
                "bannedUids" to emptyList<String>(),
                "memberNames" to mapOf(uid to cleanOwnerName),
                "memberCount" to 1L,
                "lastMessageText" to "",
                "lastMessageSenderName" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            spaceRef.set(payload).await()

            if (cleanHandle.isNotEmpty()) {
                runCatching {
                    db.collection("usernames").document(cleanHandle).set(
                        mapOf(
                            "handle" to cleanHandle,
                            "ownerUid" to uid,
                            "targetType" to SocialConstants.TARGET_SPACE,
                            "userId" to "",
                            "spaceId" to spaceRef.id,
                            "displayName" to cleanName,
                            "studentTrack" to "",
                            "kind" to cleanKind,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            }

            db.collection("space_invites").document(inviteCode).set(
                mapOf(
                    "spaceId" to spaceRef.id,
                    "inviteCode" to inviteCode,
                    "kind" to cleanKind,
                    "name" to cleanName,
                    "description" to cleanDesc,
                    "username" to cleanHandle,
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
                    username = cleanHandle,
                    ownerId = uid,
                    ownerName = cleanOwnerName,
                    inviteCode = inviteCode,
                    inviteEnabled = true,
                    publicSpace = publicSpace,
                    onlyAdminsPost = effectiveAdminsOnly,
                    slowModeSeconds = effectiveSlowMode,
                    suspended = false,
                    adminUids = listOf(uid),
                    memberUids = listOf(uid),
                    bannedUids = emptyList(),
                    memberNames = mapOf(uid to cleanOwnerName),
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

    suspend fun joinSpaceByInvite(rawInput: String, myName: String = "عضو"): Result<SocialSpace> {
        val inviteResult = lookupInvite(rawInput)
        val invite = inviteResult.getOrElse { return Result.failure(it) }
        val path = "social_spaces/${invite.spaceId}"
        return try {
            val uid = requireUserId()
            val cleanName = myName.trim().ifBlank { "عضو" }.take(80)
            val spaceRef = db.collection("social_spaces").document(invite.spaceId)
            val snap = spaceRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("الجروب أو القناة لم تعد موجودة."))
            }
            val currentSpace = snap.toObject(
                SocialSpace::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: return Result.failure(IllegalStateException("تعذر قراءة بيانات الجروب."))
            if (currentSpace.suspended) {
                return Result.failure(IllegalArgumentException("تم إيقاف هذه المساحة مؤقتاً من قِبل الإدارة."))
            }
            if (currentSpace.isBanned(uid)) {
                return Result.failure(IllegalArgumentException("تم حظرك من الانضمام إلى هذه المساحة."))
            }
            if (!currentSpace.inviteEnabled || currentSpace.inviteCode != invite.inviteCode) {
                return Result.failure(IllegalArgumentException("انتهت صلاحية رابط الدعوة. اطلب رابطاً جديداً."))
            }
            if (uid in currentSpace.memberUids) {
                return Result.success(currentSpace)
            }
            val updatedNames = currentSpace.memberNames.toMutableMap().apply { put(uid, cleanName) }
            spaceRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberNames" to updatedNames,
                    "memberCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            val updated = currentSpace.copy(
                memberUids = (currentSpace.memberUids + uid).distinct(),
                memberNames = currentSpace.memberNames + (uid to cleanName),
                memberCount = currentSpace.memberCount + 1L,
            )
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinPublicSpace(space: SocialSpace, myName: String = "عضو"): Result<Unit> {
        val path = "social_spaces/${space.id}"
        return try {
            val uid = requireUserId()
            if (space.suspended) {
                return Result.failure(IllegalArgumentException("تم إيقاف هذه المساحة مؤقتاً من قِبل الإدارة."))
            }
            if (space.isBanned(uid)) {
                return Result.failure(IllegalArgumentException("تم حظرك من الانضمام إلى هذه المساحة."))
            }
            if (uid in space.memberUids) return Result.success(Unit)
            val cleanName = myName.trim().ifBlank { "عضو" }.take(80)
            val updatedNames = space.memberNames.toMutableMap().apply { put(uid, cleanName) }
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberNames" to updatedNames,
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
            val updatedNames = space.memberNames.toMutableMap().apply { remove(uid) }
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(uid),
                    "adminUids" to FieldValue.arrayRemove(uid),
                    "memberNames" to updatedNames,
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
        username: String,
        onlyAdminsPost: Boolean,
        inviteEnabled: Boolean,
        publicSpace: Boolean,
        slowModeSeconds: Long,
    ): Result<Unit> {
        val path = "social_spaces/${space.id}"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.length >= 2) { "الاسم قصير جداً." }
            val cleanDesc = description.trim().take(300)
            val cleanHandle = SocialConstants.normalizeUsername(username)
            if (cleanHandle.isNotEmpty() && !SocialConstants.isValidUsername(cleanHandle)) {
                return Result.failure(IllegalArgumentException("المعرّف @username غير صالح."))
            }
            if (cleanHandle != space.username && cleanHandle.isNotEmpty()) {
                val snap = db.collection("usernames").document(cleanHandle).get().await()
                if (snap.exists() && snap.getString("spaceId") != space.id) {
                    return Result.failure(IllegalArgumentException("المعرّف @$cleanHandle محجوز بالفعل."))
                }
            }
            val effectiveAdminsOnly = if (space.isChannel) true else onlyAdminsPost
            val effectiveSlow = if (slowModeSeconds in SocialConstants.SLOW_MODE_OPTIONS) slowModeSeconds else 0L
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "name" to cleanName,
                    "description" to cleanDesc,
                    "username" to cleanHandle,
                    "onlyAdminsPost" to effectiveAdminsOnly,
                    "inviteEnabled" to inviteEnabled,
                    "publicSpace" to publicSpace,
                    "slowModeSeconds" to effectiveSlow,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            if (cleanHandle != space.username) {
                if (cleanHandle.isNotEmpty()) {
                    runCatching {
                        db.collection("usernames").document(cleanHandle).set(
                            mapOf(
                                "handle" to cleanHandle,
                                "ownerUid" to space.ownerId.ifBlank { uid },
                                "targetType" to SocialConstants.TARGET_SPACE,
                                "userId" to "",
                                "spaceId" to space.id,
                                "displayName" to cleanName,
                                "studentTrack" to "",
                                "kind" to space.kind,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        ).await()
                    }
                }
                if (space.username.isNotBlank()) {
                    runCatching { db.collection("usernames").document(space.username).delete().await() }
                }
            } else if (cleanHandle.isNotEmpty()) {
                runCatching {
                    db.collection("usernames").document(cleanHandle).update(
                        mapOf("displayName" to cleanName, "updatedAt" to FieldValue.serverTimestamp()),
                    ).await()
                }
            }
            if (space.inviteCode.isNotBlank()) {
                runCatching {
                    db.collection("space_invites").document(space.inviteCode).update(
                        mapOf(
                            "name" to cleanName,
                            "description" to cleanDesc,
                            "username" to cleanHandle,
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

    suspend fun promoteSpaceAdmin(space: SocialSpace, targetUid: String): Result<Unit> {
        val path = "social_spaces/${space.id}"
        return try {
            requireUserId()
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "adminUids" to FieldValue.arrayUnion(targetUid),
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

    suspend fun demoteSpaceAdmin(space: SocialSpace, targetUid: String): Result<Unit> {
        val path = "social_spaces/${space.id}"
        return try {
            requireUserId()
            require(targetUid != space.ownerId) { "لا يمكن إزالة إشراف المالك." }
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "adminUids" to FieldValue.arrayRemove(targetUid),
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

    suspend fun kickMemberFromSpace(space: SocialSpace, targetUid: String): Result<Unit> {
        val path = "social_spaces/${space.id}"
        return try {
            requireUserId()
            require(targetUid != space.ownerId) { "لا يمكن طرد المالك." }
            val updatedMembers = space.memberUids.filter { it != targetUid }
            val updatedAdmins = space.adminUids.filter { it != targetUid }
            val updatedNames = space.memberNames.toMutableMap().apply { remove(targetUid) }
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "memberUids" to updatedMembers,
                    "adminUids" to updatedAdmins,
                    "memberNames" to updatedNames,
                    "memberCount" to updatedMembers.size.toLong().coerceAtLeast(1L),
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

    suspend fun banMemberFromSpace(space: SocialSpace, targetUid: String, targetName: String): Result<Unit> {
        val path = "social_spaces/${space.id}"
        return try {
            requireUserId()
            require(targetUid != space.ownerId) { "لا يمكن حظر المالك." }
            val updatedMembers = space.memberUids.filter { it != targetUid }
            val updatedAdmins = space.adminUids.filter { it != targetUid }
            val updatedMuted = space.mutedUids.filter { it != targetUid }
            val updatedBanned = (space.bannedUids + targetUid).distinct()
            val updatedNames = space.memberNames.toMutableMap().apply {
                put(targetUid, targetName.trim().ifBlank { get(targetUid) ?: "محظور" }.take(80))
            }
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "memberUids" to updatedMembers,
                    "adminUids" to updatedAdmins,
                    "mutedUids" to updatedMuted,
                    "bannedUids" to updatedBanned,
                    "memberNames" to updatedNames,
                    "memberCount" to updatedMembers.size.toLong().coerceAtLeast(1L),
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

    suspend fun unbanMemberFromSpace(space: SocialSpace, targetUid: String): Result<Unit> {
        val path = "social_spaces/${space.id}"
        return try {
            requireUserId()
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "bannedUids" to FieldValue.arrayRemove(targetUid),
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

    suspend fun muteMemberInSpace(space: SocialSpace, targetUid: String, targetName: String): Result<Unit> {
        val path = "social_spaces/${space.id}"
        return try {
            requireUserId()
            require(targetUid != space.ownerId) { "لا يمكن كتم أو قفل حساب المالك." }
            val updatedNames = space.memberNames.toMutableMap().apply {
                put(targetUid, targetName.trim().ifBlank { get(targetUid) ?: "عضو" }.take(80))
            }
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "mutedUids" to FieldValue.arrayUnion(targetUid),
                    "memberNames" to updatedNames,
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

    suspend fun unmuteMemberInSpace(space: SocialSpace, targetUid: String): Result<Unit> {
        val path = "social_spaces/${space.id}"
        return try {
            requireUserId()
            db.collection("social_spaces").document(space.id).update(
                mapOf(
                    "mutedUids" to FieldValue.arrayRemove(targetUid),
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

    suspend fun setSpaceSuspended(spaceId: String, suspended: Boolean): Result<Unit> {
        val path = "social_spaces/$spaceId"
        return try {
            requireUserId()
            db.collection("social_spaces").document(spaceId).update(
                mapOf(
                    "suspended" to suspended,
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
                    "username" to space.username,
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
            if (space.username.isNotBlank()) {
                runCatching { db.collection("usernames").document(space.username).delete().await() }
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

    suspend fun deleteSpaceById(spaceId: String): Result<Unit> {
        val path = "social_spaces/$spaceId"
        return try {
            requireUserId()
            val snap = db.collection("social_spaces").document(spaceId).get().await()
            val inviteCode = snap.getString("inviteCode").orEmpty()
            val handle = snap.getString("username").orEmpty()
            if (inviteCode.isNotBlank()) {
                runCatching { db.collection("space_invites").document(inviteCode).delete().await() }
            }
            if (handle.isNotBlank()) {
                runCatching { db.collection("usernames").document(handle).delete().await() }
            }
            db.collection("social_spaces").document(spaceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Group / Channel Messages, Media, Polls, Reactions & Views ---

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
        attachment: MediaAttachment? = null,
        forwardedFromName: String? = null,
        senderVerified: Boolean = false,
        senderEmoji: String = "",
        senderTheme: String = "",
    ): Result<Unit> {
        var path = "social_spaces/${space.id}/messages"
        return try {
            val uid = requireUserId()
            val effectiveText = mediaPreviewText(text, attachment)
            require(effectiveText.isNotEmpty()) { "اكتب رسالتك أو أرفق ملفاً أولاً." }
            val cleanName = senderName.trim().ifBlank { "طالب بكالوريا" }.take(80)
            val msgRef = db.collection("social_spaces").document(space.id)
                .collection("messages").document()
            path = msgRef.path
            val payload = mutableMapOf<String, Any>(
                "spaceId" to space.id,
                "senderId" to uid,
                "senderName" to cleanName,
                "senderTrack" to senderTrack.trim().ifBlank { "علمي علوم" }.take(40),
                "senderRole" to senderRole.name,
                "messageType" to SocialConstants.MSG_TYPE_TEXT,
                "text" to effectiveText,
                "isBotMessage" to false,
                "senderVerified" to (senderVerified || senderRole == UserRole.OWNER),
                "senderEmoji" to senderEmoji.take(16),
                "senderTheme" to senderTheme.take(30),
                "pinned" to false,
                "edited" to false,
                "viewCount" to 1L,
                "likedBy" to emptyList<String>(),
                "reactions" to emptyMap<String, List<String>>(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            payload.putAll(mediaAttachmentFields(attachment))
            replyTo?.id?.takeIf { it.isNotBlank() }?.let { payload["replyToId"] = it }
            replyTo?.senderName?.takeIf { it.isNotBlank() }?.let { payload["replyToName"] = it.take(80) }
            replyTo?.text?.takeIf { it.isNotBlank() }?.let { payload["replyToText"] = it.take(200) }
            forwardedFromName?.takeIf { it.isNotBlank() }?.let { payload["forwardedFromName"] = it.take(80) }
            msgRef.set(payload).await()

            runCatching {
                db.collection("social_spaces").document(space.id).update(
                    mapOf(
                        "lastMessageText" to effectiveText.take(200),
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

    suspend fun sendSpacePoll(
        space: SocialSpace,
        senderName: String,
        senderTrack: String,
        senderRole: UserRole,
        question: String,
        options: List<String>,
    ): Result<Unit> {
        var path = "social_spaces/${space.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanQuestion = question.trim().take(240)
            val cleanOptions = options.map { it.trim().take(80) }.filter { it.isNotEmpty() }.distinct().take(6)
            require(cleanQuestion.length >= 3 && cleanOptions.size >= 2) { "اكتب سؤالاً وخيارين على الأقل." }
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
                "messageType" to SocialConstants.MSG_TYPE_POLL,
                "text" to "📊 تصويت: $cleanQuestion",
                "pollQuestion" to cleanQuestion,
                "pollOptions" to cleanOptions,
                "pollVotes" to emptyMap<String, Long>(),
                "attachmentType" to "NONE",
                "attachmentSizeBytes" to 0L,
                "attachmentDurationSec" to 0L,
                "pinned" to false,
                "edited" to false,
                "viewCount" to 1L,
                "likedBy" to emptyList<String>(),
                "reactions" to emptyMap<String, List<String>>(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            msgRef.set(payload).await()
            runCatching {
                db.collection("social_spaces").document(space.id).update(
                    mapOf(
                        "lastMessageText" to "📊 تصويت: $cleanQuestion".take(200),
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

    suspend fun voteInPoll(spaceId: String, messageId: String, optionIndex: Int): Result<Unit> {
        val path = "social_spaces/$spaceId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("social_spaces").document(spaceId).collection("messages").document(messageId)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val existingVotes = (snap.get("pollVotes") as? Map<*, *>)
                    ?.mapNotNull { (k, v) ->
                        val key = k as? String ?: return@mapNotNull null
                        val num = (v as? Number)?.toLong() ?: return@mapNotNull null
                        key to num
                    }?.toMap()?.toMutableMap() ?: mutableMapOf()
                existingVotes[uid] = optionIndex.toLong()
                tx.update(ref, "pollVotes", existingVotes)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSpaceReaction(spaceId: String, message: SpaceMessage, emoji: String): Result<Unit> {
        val path = "social_spaces/$spaceId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("social_spaces").document(spaceId).collection("messages").document(message.id)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val current = (snap.get("reactions") as? Map<*, *>)
                    ?.mapNotNull { (k, v) ->
                        val key = k as? String ?: return@mapNotNull null
                        val list = (v as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                        key to list.toMutableList()
                    }?.toMap()?.toMutableMap() ?: mutableMapOf()
                val bucket = current.getOrPut(emoji) { mutableListOf() }
                if (uid in bucket) bucket.remove(uid) else bucket.add(uid)
                if (bucket.isEmpty()) current.remove(emoji)
                tx.update(ref, "reactions", current)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun editSpaceMessage(spaceId: String, messageId: String, newText: String): Result<Unit> {
        val path = "social_spaces/$spaceId/messages/$messageId"
        return try {
            requireUserId()
            val clean = newText.trim().take(1200)
            require(clean.isNotEmpty()) { "النص لا يمكن أن يكون فارغاً." }
            db.collection("social_spaces").document(spaceId)
                .collection("messages").document(messageId)
                .update(mapOf("text" to clean, "edited" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementSpaceMessageView(spaceId: String, messageId: String) {
        runCatching {
            val ref = db.collection("social_spaces").document(spaceId).collection("messages").document(messageId)
            ref.update("viewCount", FieldValue.increment(1L)).await()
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

    // --- Telegram Premium Styling, Paid Verification & Auto-Expiry Enforcement ---

    suspend fun updateMyPremiumStyle(themeKey: String, statusEmoji: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "user_directory/$uid"
        return try {
            val validTheme = PremiumThemePreset.fromKey(themeKey).key
            db.collection("user_directory").document(uid).update(
                mapOf(
                    "premiumTheme" to validTheme,
                    "statusEmoji" to statusEmoji.trim().take(16),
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

    fun observeMyVerificationRequests(userId: String): Flow<List<VerificationRequest>> = flow {
        val path = "verification_requests"
        emitAll(
            db.collection("verification_requests")
                .whereEqualTo("requesterUid", userId)
                .limit(50L)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VerificationRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    fun observeAllVerificationRequests(userId: String): Flow<List<VerificationRequest>> = flow {
        val path = "verification_requests"
        emitAll(
            db.collection("verification_requests")
                .limit(150L)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VerificationRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun submitVerificationRequest(
        requesterName: String,
        targetType: String,
        targetId: String,
        targetName: String,
        plan: VerificationPlanOption,
        paymentMethod: String,
        transferReference: String,
        receiptBase64: String?,
        notes: String,
    ): Result<Unit> {
        var path = "verification_requests"
        return try {
            val uid = requireUserId()
            val cleanRef = transferReference.trim().take(120)
            require(cleanRef.length >= 3) { "أدخل رقم التحويل أو رقم العملية بشكل صحيح." }
            val normalizedType = if (targetType == SocialConstants.TARGET_SPACE) {
                SocialConstants.TARGET_SPACE
            } else {
                SocialConstants.TARGET_USER
            }
            val ref = db.collection("verification_requests").document()
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "requesterUid" to uid,
                "requesterName" to requesterName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                "targetType" to normalizedType,
                "targetId" to targetId.trim().take(128),
                "targetName" to targetName.trim().ifBlank { "حساب" }.take(100),
                "planId" to plan.id,
                "planLabel" to plan.labelAr.take(100),
                "durationDays" to plan.durationDays,
                "amountEgp" to plan.priceEgp,
                "paymentMethod" to paymentMethod.trim().take(60),
                "transferReference" to cleanRef,
                "notes" to notes.trim().take(240),
                "status" to SocialConstants.VERIFY_PENDING,
                "adminNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!receiptBase64.isNullOrBlank() && receiptBase64.length <= 500_000) {
                payload["receiptBase64"] = receiptBase64
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveVerificationRequest(
        request: VerificationRequest,
        approve: Boolean,
        adminNote: String = "",
    ): Result<Unit> {
        val path = "verification_requests/${request.id}"
        return try {
            requireUserId()
            val newStatus = if (approve) SocialConstants.VERIFY_APPROVED else SocialConstants.VERIFY_REJECTED
            if (approve) {
                grantManualVerification(
                    targetType = request.targetType,
                    targetId = request.targetId,
                    durationDays = request.durationDays.coerceIn(1, 730),
                    planLabel = request.planLabel.ifBlank { "${request.durationDays} يوم" },
                    emoji = if (request.targetType == SocialConstants.TARGET_SPACE) "✅" else "⭐",
                ).getOrThrow()
            }
            db.collection("verification_requests").document(request.id).update(
                mapOf(
                    "status" to newStatus,
                    "adminNote" to adminNote.trim().take(200),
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

    suspend fun grantManualVerification(
        targetType: String,
        targetId: String,
        durationDays: Int,
        planLabel: String = "توثيق مفعّل",
        emoji: String = "⭐",
    ): Result<Unit> {
        val isSpace = targetType == SocialConstants.TARGET_SPACE
        val path = if (isSpace) "social_spaces/$targetId" else "user_directory/$targetId"
        return try {
            requireUserId()
            val now = System.currentTimeMillis()
            val docRef = db.collection(if (isSpace) "social_spaces" else "user_directory").document(targetId)
            val snap = docRef.get().await()
            val existingUntil = snap.getLong("verifiedUntilMs") ?: 0L
            val baseTime = if (existingUntil > now) existingUntil else now
            val newUntil = baseTime + durationDays.coerceIn(1, 3650).toLong() * 86_400_000L

            if (isSpace) {
                docRef.update(
                    mapOf(
                        "verified" to true,
                        "verifiedUntilMs" to newUntil,
                        "verifiedPlan" to planLabel.take(60),
                        "verifiedEmoji" to emoji.take(16),
                        "expiredSubscription" to false,
                        "suspended" to false,
                        "suspendReason" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "verified" to true,
                        "verifiedUntilMs" to newUntil,
                        "verifiedPlan" to planLabel.take(60),
                        "verifiedEmoji" to emoji.take(16),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeVerification(targetType: String, targetId: String, suspendSpaceOnRevoke: Boolean = false): Result<Unit> {
        val isSpace = targetType == SocialConstants.TARGET_SPACE
        val path = if (isSpace) "social_spaces/$targetId" else "user_directory/$targetId"
        return try {
            requireUserId()
            val docRef = db.collection(if (isSpace) "social_spaces" else "user_directory").document(targetId)
            if (isSpace) {
                val updates = mutableMapOf<String, Any>(
                    "verified" to false,
                    "verifiedUntilMs" to 0L,
                    "verifiedPlan" to "",
                    "expiredSubscription" to suspendSpaceOnRevoke,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (suspendSpaceOnRevoke) {
                    updates["suspended"] = true
                    updates["suspendReason"] = "تم إيقاف القناة/الجروب بعد إلغاء التوثيق."
                }
                docRef.update(updates).await()
            } else {
                docRef.update(
                    mapOf(
                        "verified" to false,
                        "verifiedUntilMs" to 0L,
                        "verifiedPlan" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun enforceExpiredSpaces(spaces: List<SocialSpace>) {
        val now = System.currentTimeMillis()
        spaces.forEach { space ->
            if (space.verifiedUntilMs > 0L && space.verifiedUntilMs <= now && (!space.suspended || !space.expiredSubscription || space.verified)) {
                runCatching {
                    db.collection("social_spaces").document(space.id).update(
                        mapOf(
                            "suspended" to true,
                            "suspendReason" to "انتهى اشتراك التوثيق تلقائياً — يرجى التجديد لإعادة التفعيل.",
                            "verified" to false,
                            "expiredSubscription" to true,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            }
        }
    }

    // --- «بوت سبام» (Spam Bot) Appeals, Restore All & Bot Announcements ---

    fun observeSpaceAppeals(userId: String, spaceId: String): Flow<List<SpamBotAppeal>> = flow {
        val path = "spam_bot_appeals"
        emitAll(
            db.collection("spam_bot_appeals")
                .whereEqualTo("spaceId", spaceId)
                .limit(100L)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SpamBotAppeal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun submitSpamBotAppeal(
        space: SocialSpace,
        requesterName: String,
        appealType: String,
        reason: String,
    ): Result<Unit> {
        var path = "spam_bot_appeals"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim().take(400)
            require(cleanReason.length >= 3) { "اشرح سبب طلب الاسترجاع." }
            val safeType = if (appealType in listOf("UNBAN", "UNSUSPEND", "ACCOUNT_RESTORE")) appealType else "ACCOUNT_RESTORE"
            val ref = db.collection("spam_bot_appeals").document()
            path = ref.path
            ref.set(
                mapOf(
                    "spaceId" to space.id,
                    "spaceName" to space.name.take(80),
                    "requesterUid" to uid,
                    "requesterName" to requesterName.trim().ifBlank { "عضو" }.take(80),
                    "appealType" to safeType,
                    "reason" to cleanReason,
                    "status" to SocialConstants.APPEAL_PENDING,
                    "resolvedByName" to "",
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

    suspend fun resolveSpamBotAppeal(
        appeal: SpamBotAppeal,
        space: SocialSpace?,
        approve: Boolean,
        resolverName: String,
    ): Result<Unit> {
        val path = "spam_bot_appeals/${appeal.id}"
        return try {
            requireUserId()
            val status = if (approve) SocialConstants.APPEAL_APPROVED else SocialConstants.APPEAL_REJECTED
            if (approve && space != null && appeal.requesterUid in space.bannedUids) {
                unbanMemberFromSpace(space, appeal.requesterUid)
            }
            db.collection("spam_bot_appeals").document(appeal.id).update(
                mapOf(
                    "status" to status,
                    "resolvedByName" to resolverName.trim().ifBlank { "مشرف" }.take(80),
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

    suspend fun restoreAllBannedAccounts(
        space: SocialSpace,
        pendingAppeals: List<SpamBotAppeal>,
        resolverName: String,
        senderTrack: String,
        senderRole: UserRole,
    ): Result<Int> {
        val path = "social_spaces/${space.id}"
        return try {
            requireUserId()
            val restoredCount = space.bannedUids.size
            if (restoredCount > 0) {
                db.collection("social_spaces").document(space.id).update(
                    mapOf(
                        "bannedUids" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            pendingAppeals.filter { it.spaceId == space.id && it.status == SocialConstants.APPEAL_PENDING }.forEach { appeal ->
                runCatching {
                    db.collection("spam_bot_appeals").document(appeal.id).update(
                        mapOf(
                            "status" to SocialConstants.APPEAL_APPROVED,
                            "resolvedByName" to resolverName.trim().ifBlank { "مشرف" }.take(80),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            }
            sendSpaceBotMessage(
                space = space,
                senderName = resolverName,
                senderTrack = senderTrack,
                senderRole = senderRole,
                botText = "تم تنفيذ أمر «استرجاع حسابات الكل» ✅\n• تم فك الحظر عن $restoredCount حساب.\n• تمت مراجعة والموافقة على طلبات الاسترجاع المعلّقة (${pendingAppeals.size}).\nيمكن للجميع الآن الانضمام والمشاركة من جديد باحترام لقواعد الجروب!",
            )
            Result.success(restoredCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSpaceSpamBot(spaceId: String, enabled: Boolean): Result<Unit> {
        val path = "social_spaces/$spaceId"
        return try {
            requireUserId()
            db.collection("social_spaces").document(spaceId).update(
                mapOf(
                    "spamBotEnabled" to enabled,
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

    suspend fun sendSpaceBotMessage(
        space: SocialSpace,
        senderName: String,
        senderTrack: String,
        senderRole: UserRole,
        botText: String,
    ): Result<Unit> {
        var path = "social_spaces/${space.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = botText.trim().take(1200)
            require(cleanText.isNotEmpty()) { "نص رسالة البوت فارغ." }
            val msgRef = db.collection("social_spaces").document(space.id)
                .collection("messages").document()
            path = msgRef.path
            val payload = mapOf(
                "spaceId" to space.id,
                "senderId" to uid,
                "senderName" to senderName.trim().ifBlank { "عضو" }.take(80),
                "senderTrack" to senderTrack.trim().ifBlank { "عام" }.take(40),
                "senderRole" to senderRole.name,
                "messageType" to SocialConstants.MSG_TYPE_BOT,
                "isBotMessage" to true,
                "botName" to SocialConstants.BOT_NAME,
                "senderVerified" to true,
                "senderEmoji" to "🤖",
                "senderTheme" to PremiumThemePreset.CYBER_CYAN.key,
                "text" to cleanText,
                "attachmentType" to "NONE",
                "attachmentSizeBytes" to 0L,
                "attachmentDurationSec" to 0L,
                "pinned" to false,
                "edited" to false,
                "viewCount" to 1L,
                "likedBy" to emptyList<String>(),
                "reactions" to emptyMap<String, List<String>>(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            msgRef.set(payload).await()
            runCatching {
                db.collection("social_spaces").document(space.id).update(
                    mapOf(
                        "lastMessageText" to "🤖 ${cleanText.lineSequence().firstOrNull().orEmpty()}".take(200),
                        "lastMessageSenderName" to SocialConstants.BOT_NAME,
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
}
