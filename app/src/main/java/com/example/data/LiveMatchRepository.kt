package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

private const val MAX_LIVE_MATCHES = 50L
private const val MAX_LIVE_QUESTIONS = 200L
private const val MAX_LIVE_EVENTS = 400L
private const val MAX_LIVE_MESSAGES = 120L
private const val MAX_VOICE_PACKETS = 20L

class LiveMatchRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً للدخول إلى حلبة العباقرة.")

    private fun generateJoinCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }

    private suspend fun <T> withAuthRetry(block: suspend () -> T): T {
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val shouldRefresh = e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                e.code == FirebaseFirestoreException.Code.UNAUTHENTICATED ||
                e.code == FirebaseFirestoreException.Code.UNAVAILABLE
            if (!shouldRefresh) throw e
            runCatching { auth.currentUser?.getIdToken(true)?.await() }
            block()
        }
    }

    private fun logStreamError(error: Throwable, operation: OperationType, path: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) return
        val toLog = fsError ?: (error as? Exception) ?: return
        handleFirestoreError(toLog, operation, path)
    }

    fun observeMatches(includeAllForAdmin: Boolean): Flow<List<LiveMatch>> = flow {
        val path = "live_matches"
        val query = if (includeAllForAdmin) {
            db.collection(path).limit(MAX_LIVE_MATCHES)
        } else {
            db.collection(path).whereEqualTo("visibility", "PUBLIC").limit(MAX_LIVE_MATCHES)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(LiveMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<LiveMatch> {
                                when (it.statusEnum) {
                                    LiveMatchStatus.LIVE -> 0
                                    LiveMatchStatus.PAUSED -> 1
                                    LiveMatchStatus.LOBBY -> 2
                                    LiveMatchStatus.FINISHED -> 3
                                }
                            }.thenByDescending { it.updatedAt?.toDate()?.time ?: 0L },
                        )
                }
                .catch { err ->
                    logStreamError(err, OperationType.LIST, path)
                    throw err
                },
        )
    }

    fun observeMatch(matchId: String): Flow<LiveMatch?> = flow {
        val path = "live_matches/$matchId"
        emitAll(
            db.collection("live_matches").document(matchId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(LiveMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { err ->
                    logStreamError(err, OperationType.GET, path)
                    throw err
                },
        )
    }

    fun observeQuestions(matchId: String): Flow<List<LiveMatchQuestion>> = flow {
        val path = "live_matches/$matchId/questions"
        emitAll(
            db.collection("live_matches").document(matchId)
                .collection("questions")
                .limit(MAX_LIVE_QUESTIONS)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveMatchQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<LiveMatchQuestion> { it.orderIndex }.thenBy { it.createdAt?.toDate()?.time ?: 0L })
                }
                .catch { err ->
                    logStreamError(err, OperationType.LIST, path)
                    throw err
                },
        )
    }

    fun observeEvents(matchId: String): Flow<List<LiveMatchEvent>> = flow {
        val path = "live_matches/$matchId/events"
        emitAll(
            db.collection("live_matches").document(matchId)
                .collection("events")
                .limit(MAX_LIVE_EVENTS)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveMatchEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { err ->
                    logStreamError(err, OperationType.LIST, path)
                    throw err
                },
        )
    }

    fun observeMessages(matchId: String): Flow<List<LiveMatchMessage>> = flow {
        val path = "live_matches/$matchId/messages"
        emitAll(
            db.collection("live_matches").document(matchId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(MAX_LIVE_MESSAGES)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveMatchMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .reversed()
                }
                .catch { err ->
                    logStreamError(err, OperationType.LIST, path)
                    throw err
                },
        )
    }

    fun observeVoicePackets(matchId: String): Flow<List<LiveVoicePacket>> = flow {
        val path = "live_matches/$matchId/voice_packets"
        emitAll(
            db.collection("live_matches").document(matchId)
                .collection("voice_packets")
                .orderBy("createdAtMs", Query.Direction.DESCENDING)
                .limit(MAX_VOICE_PACKETS)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveVoicePacket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAtMs }
                }
                .catch { err ->
                    logStreamError(err, OperationType.LIST, path)
                    throw err
                },
        )
    }

    suspend fun findMatchByCode(rawCode: String): Result<LiveMatch?> = runCatching {
        requireUserId()
        val code = rawCode.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
        if (code.length != 6) throw IllegalArgumentException("كود الغرفة يجب أن يتكون من 6 أحرف أو أرقام.")
        withAuthRetry {
            // Index-free direct lookup (supports both PUBLIC and PRIVATE rooms).
            val codeSnap = runCatching {
                db.collection("live_match_codes").document(code).get().await()
            }.getOrNull()
            val mappedMatchId = codeSnap?.getString("matchId").orEmpty()
            if (mappedMatchId.isNotBlank()) {
                val matchSnap = db.collection("live_matches").document(mappedMatchId).get().await()
                if (matchSnap.exists()) {
                    return@withAuthRetry matchSnap.toObject(
                        LiveMatch::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
            }
            // Fallback for older PUBLIC matches created before live_match_codes existed (single-field query, no composite index needed).
            val legacySnap = db.collection("live_matches")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(MAX_LIVE_MATCHES)
                .get()
                .await()
            legacySnap.toObjects(
                LiveMatch::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ).firstOrNull { it.joinCode.equals(code, ignoreCase = true) }
        }
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.LIST, "live_matches")
    }

    suspend fun createMatch(
        title: String,
        hostName: String,
        mode: LiveMatchMode,
        visibility: String,
        roundName: String,
        teamAName: String,
        teamBName: String,
        timerSecondsPerQuestion: Long,
        stealAllowed: Boolean,
        preloadStarterPack: Boolean,
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2) throw IllegalArgumentException("عنوان المسابقة يجب أن يكون حرفين على الأقل.")
        val cleanTeamA = teamAName.trim().ifBlank { "الفريق الأول" }.take(60)
        val cleanTeamB = teamBName.trim().ifBlank { "الفريق الثاني" }.take(60)
        val cleanHost = hostName.trim().ifBlank { "المالك" }.take(80)
        val timer = timerSecondsPerQuestion.coerceIn(5L, 180L)
        val docRef = db.collection("live_matches").document()
        val now = System.currentTimeMillis()
        val joinCode = generateJoinCode()
        val safeVisibility = if (visibility == "PRIVATE") "PRIVATE" else "PUBLIC"
        val data = hashMapOf<String, Any>(
            "title" to cleanTitle.take(120),
            "joinCode" to joinCode,
            "mode" to mode.name,
            "visibility" to safeVisibility,
            "status" to LiveMatchStatus.LOBBY.name,
            "phase" to LiveMatchPhase.WAITING.name,
            "hostId" to uid,
            "hostName" to cleanHost,
            "hostPresent" to true,
            "roundName" to roundName.trim().ifBlank { "جولة المعلومات العامة" }.take(80),
            "teamAName" to cleanTeamA,
            "teamBName" to cleanTeamB,
            "teamACaptainId" to "",
            "teamACaptainName" to "",
            "teamBCaptainId" to "",
            "teamBCaptainName" to "",
            "teamAMemberUids" to emptyList<String>(),
            "teamBMemberUids" to emptyList<String>(),
            "teamAMemberNames" to emptyList<String>(),
            "teamBMemberNames" to emptyList<String>(),
            "teamAScore" to 0L,
            "teamBScore" to 0L,
            "teamACorrect" to 0L,
            "teamBCorrect" to 0L,
            "teamAAnswered" to 0L,
            "teamBAnswered" to 0L,
            "teamAStreak" to 0L,
            "teamBStreak" to 0L,
            "teamAAvgMs" to 0L,
            "teamBAvgMs" to 0L,
            "currentQuestionIndex" to -1L,
            "questionCount" to 0L,
            "timerSecondsPerQuestion" to timer,
            "timerEndsAtMs" to 0L,
            "timerPausedRemainingSec" to 0L,
            "timerRunning" to false,
            "buzzerOpen" to false,
            "buzzedTeam" to "NONE",
            "buzzedByUid" to "",
            "buzzedByName" to "",
            "buzzedAtMs" to 0L,
            "teamASelectedOption" to -1L,
            "teamBSelectedOption" to -1L,
            "teamAAnswerTimeMs" to 0L,
            "teamBAnswerTimeMs" to 0L,
            "stealAllowed" to stealAllowed,
            "allowLateJoin" to true,
            "winnerTeam" to "NONE",
            "voiceEnabled" to true,
            "voiceMode" to LiveVoiceMode.OPEN_STAGE.name,
            "mutedUids" to emptyList<String>(),
            "activeSpeakerUid" to "",
            "activeSpeakerName" to "",
            "activeSpeakerRole" to "NONE",
            "activeSpeakerLevel" to 0L,
            "activeSpeakerUpdatedAtMs" to now,
            "questionOpenedAtMs" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val codeRef = db.collection("live_match_codes").document(joinCode)
        val codeData = hashMapOf<String, Any>(
            "matchId" to docRef.id,
            "visibility" to safeVisibility,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        withAuthRetry {
            val batch = db.batch()
            batch.set(docRef, data)
            batch.set(codeRef, codeData)
            batch.commit().await()
        }
        if (preloadStarterPack) {
            addQuestionsBatch(docRef.id, AbaqiraQuestionBank.starterPack, startOrder = 0L)
        }
        docRef.id
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.CREATE, "live_matches")
    }

    suspend fun joinTeam(matchId: String, team: String, displayName: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanName = displayName.trim().ifBlank { "طالب" }.take(80)
        val docRef = db.collection("live_matches").document(matchId)
        withAuthRetry {
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val match = snap.toObject(LiveMatch::class.java)
                    ?: throw IllegalStateException("المسابقة غير موجودة.")
                if (uid in match.teamAMemberUids || uid in match.teamBMemberUids) {
                    return@runTransaction
                }
                if (match.statusEnum != LiveMatchStatus.LOBBY && !match.allowLateJoin) {
                    throw IllegalStateException("الانضمام مغلق الآن من المالك.")
                }
                if (team == "A") {
                    if (match.teamAMemberUids.size >= 10) throw IllegalStateException("اكتمل عدد أعضاء الفريق الأول.")
                    val updates = mutableMapOf<String, Any>(
                        "teamAMemberUids" to (match.teamAMemberUids + uid),
                        "teamAMemberNames" to (match.teamAMemberNames + cleanName),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (match.teamACaptainId.isBlank()) {
                        updates["teamACaptainId"] = uid
                        updates["teamACaptainName"] = cleanName
                    }
                    tx.update(docRef, updates)
                } else {
                    if (match.teamBMemberUids.size >= 10) throw IllegalStateException("اكتمل عدد أعضاء الفريق الثاني.")
                    val updates = mutableMapOf<String, Any>(
                        "teamBMemberUids" to (match.teamBMemberUids + uid),
                        "teamBMemberNames" to (match.teamBMemberNames + cleanName),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (match.teamBCaptainId.isBlank()) {
                        updates["teamBCaptainId"] = uid
                        updates["teamBCaptainName"] = cleanName
                    }
                    tx.update(docRef, updates)
                }
            }.await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun leaveTeam(matchId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("live_matches").document(matchId)
        withAuthRetry {
            db.runTransaction { tx ->
                val match = tx.get(docRef).toObject(LiveMatch::class.java)
                    ?: throw IllegalStateException("المسابقة غير موجودة.")
                if (match.statusEnum != LiveMatchStatus.LOBBY) {
                    throw IllegalStateException("يمكن مغادرة أو تغيير الفريق أثناء مرحلة الانتظار فقط.")
                }
                val idxA = match.teamAMemberUids.indexOf(uid)
                val idxB = match.teamBMemberUids.indexOf(uid)
                if (idxA >= 0) {
                    val newUids = match.teamAMemberUids.toMutableList().apply { removeAt(idxA) }
                    val newNames = match.teamAMemberNames.toMutableList().apply {
                        if (idxA < size) removeAt(idxA)
                    }
                    while (newNames.size < newUids.size) newNames.add("طالب")
                    while (newNames.size > newUids.size) newNames.removeAt(newNames.lastIndex)
                    val updates = mutableMapOf<String, Any>(
                        "teamAMemberUids" to newUids,
                        "teamAMemberNames" to newNames,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (match.teamACaptainId == uid) {
                        updates["teamACaptainId"] = newUids.firstOrNull().orEmpty()
                        updates["teamACaptainName"] = newNames.firstOrNull().orEmpty()
                    }
                    tx.update(docRef, updates)
                } else if (idxB >= 0) {
                    val newUids = match.teamBMemberUids.toMutableList().apply { removeAt(idxB) }
                    val newNames = match.teamBMemberNames.toMutableList().apply {
                        if (idxB < size) removeAt(idxB)
                    }
                    while (newNames.size < newUids.size) newNames.add("طالب")
                    while (newNames.size > newUids.size) newNames.removeAt(newNames.lastIndex)
                    val updates = mutableMapOf<String, Any>(
                        "teamBMemberUids" to newUids,
                        "teamBMemberNames" to newNames,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (match.teamBCaptainId == uid) {
                        updates["teamBCaptainId"] = newUids.firstOrNull().orEmpty()
                        updates["teamBCaptainName"] = newNames.firstOrNull().orEmpty()
                    }
                    tx.update(docRef, updates)
                }
            }.await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun hostKickFromTeam(matchId: String, targetUid: String, team: String): Result<Unit> = runCatching {
        requireUserId()
        val docRef = db.collection("live_matches").document(matchId)
        withAuthRetry {
            db.runTransaction { tx ->
                val match = tx.get(docRef).toObject(LiveMatch::class.java)
                    ?: throw IllegalStateException("المسابقة غير موجودة.")
                if (team == "A") {
                    val idx = match.teamAMemberUids.indexOf(targetUid)
                    if (idx < 0) return@runTransaction
                    val newUids = match.teamAMemberUids.toMutableList().apply { removeAt(idx) }
                    val newNames = match.teamAMemberNames.toMutableList().apply { if (idx < size) removeAt(idx) }
                    while (newNames.size < newUids.size) newNames.add("طالب")
                    while (newNames.size > newUids.size) newNames.removeAt(newNames.lastIndex)
                    val updates = mutableMapOf<String, Any>(
                        "teamAMemberUids" to newUids,
                        "teamAMemberNames" to newNames,
                        "mutedUids" to (match.mutedUids - targetUid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (match.teamACaptainId == targetUid) {
                        updates["teamACaptainId"] = newUids.firstOrNull().orEmpty()
                        updates["teamACaptainName"] = newNames.firstOrNull().orEmpty()
                    }
                    if (match.buzzedByUid == targetUid) {
                        updates["buzzedTeam"] = "NONE"
                        updates["buzzedByUid"] = ""
                        updates["buzzedByName"] = ""
                    }
                    tx.update(docRef, updates)
                } else {
                    val idx = match.teamBMemberUids.indexOf(targetUid)
                    if (idx < 0) return@runTransaction
                    val newUids = match.teamBMemberUids.toMutableList().apply { removeAt(idx) }
                    val newNames = match.teamBMemberNames.toMutableList().apply { if (idx < size) removeAt(idx) }
                    while (newNames.size < newUids.size) newNames.add("طالب")
                    while (newNames.size > newUids.size) newNames.removeAt(newNames.lastIndex)
                    val updates = mutableMapOf<String, Any>(
                        "teamBMemberUids" to newUids,
                        "teamBMemberNames" to newNames,
                        "mutedUids" to (match.mutedUids - targetUid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (match.teamBCaptainId == targetUid) {
                        updates["teamBCaptainId"] = newUids.firstOrNull().orEmpty()
                        updates["teamBCaptainName"] = newNames.firstOrNull().orEmpty()
                    }
                    if (match.buzzedByUid == targetUid) {
                        updates["buzzedTeam"] = "NONE"
                        updates["buzzedByUid"] = ""
                        updates["buzzedByName"] = ""
                    }
                    tx.update(docRef, updates)
                }
            }.await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun hostRenameTeamsAndRound(
        matchId: String,
        teamAName: String,
        teamBName: String,
        roundName: String,
    ): Result<Unit> = runCatching {
        requireUserId()
        val updates = mapOf<String, Any>(
            "teamAName" to teamAName.trim().ifBlank { "الفريق الأول" }.take(60),
            "teamBName" to teamBName.trim().ifBlank { "الفريق الثاني" }.take(60),
            "roundName" to roundName.trim().ifBlank { "جولة جديدة" }.take(80),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        withAuthRetry {
            db.collection("live_matches").document(matchId).update(updates).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun pressBuzzer(matchId: String, team: String, displayName: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanName = displayName.trim().ifBlank { "متسابق" }.take(80)
        val docRef = db.collection("live_matches").document(matchId)
        withAuthRetry {
            db.runTransaction { tx ->
                val match = tx.get(docRef).toObject(LiveMatch::class.java)
                    ?: throw IllegalStateException("المسابقة غير موجودة.")
                if (match.statusEnum != LiveMatchStatus.LIVE || match.phaseEnum != LiveMatchPhase.QUESTION_OPEN) {
                    throw IllegalStateException("البازر غير متاح الآن.")
                }
                if (!match.buzzerOpen || match.buzzedTeam != "NONE") {
                    throw IllegalStateException("فريق آخر ضغط البازر قبلك!")
                }
                val validTeam = match.teamOfUser(uid)
                if (validTeam != "A" && validTeam != "B") {
                    throw IllegalStateException("انضم إلى أحد الفريقين أولاً للضغط على البازر.")
                }
                tx.update(
                    docRef,
                    mapOf(
                        "phase" to LiveMatchPhase.BUZZED.name,
                        "buzzedTeam" to validTeam,
                        "buzzedByUid" to uid,
                        "buzzedByName" to cleanName,
                        "buzzedAtMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun submitTeamOption(matchId: String, team: String, optionIndex: Int, questionOpenedAtMs: Long): Result<Unit> = runCatching {
        requireUserId()
        val elapsed = if (questionOpenedAtMs > 0L) (System.currentTimeMillis() - questionOpenedAtMs).coerceIn(0L, 600_000L) else 0L
        val fieldOpt = if (team == "A") "teamASelectedOption" else "teamBSelectedOption"
        val fieldTime = if (team == "A") "teamAAnswerTimeMs" else "teamBAnswerTimeMs"
        withAuthRetry {
            db.collection("live_matches").document(matchId).update(
                mapOf(
                    fieldOpt to optionIndex.toLong().coerceIn(0L, 3L),
                    fieldTime to elapsed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun hostStartOrOpenQuestion(
        matchId: String,
        questionIndex: Int,
        question: LiveMatchQuestion,
        roundName: String? = null,
    ): Result<Unit> = runCatching {
        requireUserId()
        val now = System.currentTimeMillis()
        val durationSec = question.timeSeconds.coerceIn(5L, 180L)
        val updates = mutableMapOf<String, Any>(
            "status" to LiveMatchStatus.LIVE.name,
            "phase" to LiveMatchPhase.QUESTION_OPEN.name,
            "hostPresent" to true,
            "currentQuestionIndex" to questionIndex.toLong(),
            "timerSecondsPerQuestion" to durationSec,
            "timerEndsAtMs" to (now + durationSec * 1000L),
            "timerPausedRemainingSec" to 0L,
            "timerRunning" to true,
            "buzzerOpen" to true,
            "buzzedTeam" to "NONE",
            "buzzedByUid" to "",
            "buzzedByName" to "",
            "buzzedAtMs" to 0L,
            "teamASelectedOption" to -1L,
            "teamBSelectedOption" to -1L,
            "teamAAnswerTimeMs" to 0L,
            "teamBAnswerTimeMs" to 0L,
            "questionOpenedAtMs" to now,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!roundName.isNullOrBlank()) {
            updates["roundName"] = roundName.trim().take(80)
        }
        withAuthRetry {
            db.collection("live_matches").document(matchId).update(updates).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun hostPauseTimer(matchId: String, remainingSec: Long): Result<Unit> = runCatching {
        requireUserId()
        withAuthRetry {
            db.collection("live_matches").document(matchId).update(
                mapOf(
                    "timerRunning" to false,
                    "timerPausedRemainingSec" to remainingSec.coerceIn(0L, 300L),
                    "timerEndsAtMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun hostResumeTimer(matchId: String, remainingSec: Long): Result<Unit> = runCatching {
        requireUserId()
        val secs = remainingSec.coerceIn(1L, 300L)
        withAuthRetry {
            db.collection("live_matches").document(matchId).update(
                mapOf(
                    "status" to LiveMatchStatus.LIVE.name,
                    "timerRunning" to true,
                    "timerEndsAtMs" to (System.currentTimeMillis() + secs * 1000L),
                    "timerPausedRemainingSec" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun hostExtendTimer(matchId: String, match: LiveMatch, extraSeconds: Long): Result<Unit> = runCatching {
        requireUserId()
        val updates = if (match.timerRunning && match.timerEndsAtMs > 0L) {
            val base = maxOf(System.currentTimeMillis(), match.timerEndsAtMs)
            mapOf(
                "timerEndsAtMs" to (base + extraSeconds * 1000L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        } else {
            val nextRem = (match.timerPausedRemainingSec + extraSeconds).coerceIn(1L, 300L)
            mapOf(
                "timerPausedRemainingSec" to nextRem,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        }
        withAuthRetry {
            db.collection("live_matches").document(matchId).update(updates).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun hostResetBuzzer(matchId: String, reopenTimerSeconds: Long? = null): Result<Unit> = runCatching {
        requireUserId()
        val updates = mutableMapOf<String, Any>(
            "phase" to LiveMatchPhase.QUESTION_OPEN.name,
            "buzzerOpen" to true,
            "buzzedTeam" to "NONE",
            "buzzedByUid" to "",
            "buzzedByName" to "",
            "buzzedAtMs" to 0L,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (reopenTimerSeconds != null && reopenTimerSeconds > 0L) {
            updates["timerRunning"] = true
            updates["timerEndsAtMs"] = System.currentTimeMillis() + reopenTimerSeconds.coerceIn(5L, 180L) * 1000L
            updates["timerPausedRemainingSec"] = 0L
        }
        withAuthRetry {
            db.collection("live_matches").document(matchId).update(updates).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun hostRevealAnswer(matchId: String): Result<Unit> = runCatching {
        requireUserId()
        withAuthRetry {
            db.collection("live_matches").document(matchId).update(
                mapOf(
                    "phase" to LiveMatchPhase.REVEALED.name,
                    "timerRunning" to false,
                    "buzzerOpen" to false,
                    "timerEndsAtMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun hostRecordJudgment(
        matchId: String,
        question: LiveMatchQuestion?,
        team: String,
        correct: Boolean,
        pointsDelta: Long,
        userId: String,
        userName: String,
        selectedOption: Long,
        responseMs: Long,
        isSteal: Boolean,
        revealAfter: Boolean,
    ): Result<Unit> = runCatching {
        requireUserId()
        val matchRef = db.collection("live_matches").document(matchId)
        val eventRef = matchRef.collection("events").document()
        val clampedDelta = pointsDelta.coerceIn(-500L, 500L)
        withAuthRetry {
            db.runTransaction { tx ->
                val match = tx.get(matchRef).toObject(LiveMatch::class.java)
                    ?: throw IllegalStateException("المسابقة غير موجودة.")
                val updates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (team == "A") {
                    val newAns = match.teamAAnswered + 1L
                    val newCor = match.teamACorrect + if (correct) 1L else 0L
                    val newStreak = if (correct) match.teamAStreak + 1L else 0L
                    val prevTotalMs = match.teamAAvgMs * match.teamAAnswered
                    val nextAvg = if (responseMs > 0L) ((prevTotalMs + responseMs) / newAns).coerceIn(0L, 600_000L) else match.teamAAvgMs
                    updates["teamAScore"] = (match.teamAScore + clampedDelta).coerceIn(-5000L, 100_000L)
                    updates["teamAAnswered"] = newAns.coerceIn(0L, 500L)
                    updates["teamACorrect"] = newCor.coerceIn(0L, 500L)
                    updates["teamAStreak"] = newStreak.coerceIn(0L, 500L)
                    updates["teamAAvgMs"] = nextAvg
                } else {
                    val newAns = match.teamBAnswered + 1L
                    val newCor = match.teamBCorrect + if (correct) 1L else 0L
                    val newStreak = if (correct) match.teamBStreak + 1L else 0L
                    val prevTotalMs = match.teamBAvgMs * match.teamBAnswered
                    val nextAvg = if (responseMs > 0L) ((prevTotalMs + responseMs) / newAns).coerceIn(0L, 600_000L) else match.teamBAvgMs
                    updates["teamBScore"] = (match.teamBScore + clampedDelta).coerceIn(-5000L, 100_000L)
                    updates["teamBAnswered"] = newAns.coerceIn(0L, 500L)
                    updates["teamBCorrect"] = newCor.coerceIn(0L, 500L)
                    updates["teamBStreak"] = newStreak.coerceIn(0L, 500L)
                    updates["teamBAvgMs"] = nextAvg
                }
                if (revealAfter) {
                    updates["phase"] = LiveMatchPhase.REVEALED.name
                    updates["timerRunning"] = false
                    updates["buzzerOpen"] = false
                    updates["timerEndsAtMs"] = 0L
                }
                tx.update(matchRef, updates)
                val eventData = hashMapOf<String, Any>(
                    "matchId" to matchId,
                    "questionId" to (question?.id ?: ""),
                    "questionIndex" to match.currentQuestionIndex.coerceAtLeast(0L),
                    "category" to (question?.category ?: "معلومات عامة").take(60),
                    "difficulty" to (question?.difficulty ?: LiveDifficulty.MEDIUM.name),
                    "team" to if (team == "B") "B" else "A",
                    "userId" to userId.take(128),
                    "userName" to userName.ifBlank { if (team == "B") match.teamBName else match.teamAName }.take(80),
                    "correct" to correct,
                    "pointsDelta" to clampedDelta,
                    "responseMs" to responseMs.coerceIn(0L, 600_000L),
                    "selectedOption" to selectedOption.coerceIn(-1L, 3L),
                    "isSteal" to isSteal,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                tx.set(eventRef, eventData)
            }.await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun hostAdjustRawScore(matchId: String, team: String, delta: Long): Result<Unit> = runCatching {
        requireUserId()
        val matchRef = db.collection("live_matches").document(matchId)
        withAuthRetry {
            db.runTransaction { tx ->
                val match = tx.get(matchRef).toObject(LiveMatch::class.java) ?: return@runTransaction
                val field = if (team == "A") "teamAScore" else "teamBScore"
                val cur = if (team == "A") match.teamAScore else match.teamBScore
                tx.update(
                    matchRef,
                    mapOf(
                        field to (cur + delta).coerceIn(-5000L, 100_000L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun hostUpdateSettings(matchId: String, updates: Map<String, Any>): Result<Unit> = runCatching {
        requireUserId()
        val payload = updates.toMutableMap().apply {
            put("updatedAt", FieldValue.serverTimestamp())
        }
        withAuthRetry {
            db.collection("live_matches").document(matchId).update(payload).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun hostFinishMatch(matchId: String, match: LiveMatch): Result<Unit> = runCatching {
        requireUserId()
        val winner = when {
            match.teamAScore > match.teamBScore -> "A"
            match.teamBScore > match.teamAScore -> "B"
            else -> "DRAW"
        }
        withAuthRetry {
            db.collection("live_matches").document(matchId).update(
                mapOf(
                    "status" to LiveMatchStatus.FINISHED.name,
                    "phase" to LiveMatchPhase.SUMMARY.name,
                    "timerRunning" to false,
                    "buzzerOpen" to false,
                    "timerEndsAtMs" to 0L,
                    "winnerTeam" to winner,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun updateActiveSpeaker(
        matchId: String,
        speakerUid: String,
        speakerName: String,
        speakerRole: String,
        level: Int,
    ): Result<Unit> = runCatching {
        withAuthRetry {
            db.collection("live_matches").document(matchId).update(
                mapOf(
                    "activeSpeakerUid" to speakerUid.take(128),
                    "activeSpeakerName" to speakerName.take(80),
                    "activeSpeakerRole" to speakerRole,
                    "activeSpeakerLevel" to level.toLong().coerceIn(0L, 100L),
                    "activeSpeakerUpdatedAtMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
        Unit
    }

    suspend fun sendVoicePacket(
        matchId: String,
        senderName: String,
        senderRole: String,
        seq: Int,
        audioBase64: String,
        level: Int,
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val now = System.currentTimeMillis()
        val data = hashMapOf<String, Any>(
            "matchId" to matchId,
            "senderId" to uid,
            "senderName" to senderName.trim().ifBlank { "مشارك" }.take(80),
            "senderRole" to senderRole,
            "seq" to seq.toLong().coerceAtLeast(0L),
            "audioBase64" to audioBase64,
            "sampleRate" to 8000L,
            "level" to level.toLong().coerceIn(0L, 100L),
            "createdAtMs" to now,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        val packetRef = db.collection("live_matches").document(matchId)
            .collection("voice_packets").document()
        try {
            packetRef.set(data).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.UNAUTHENTICATED) {
                runCatching { auth.currentUser?.getIdToken(true)?.await() }
                packetRef.set(data).await()
            } else {
                throw e
            }
        }
        Unit
    }

    suspend fun pruneOldVoicePackets(matchId: String) {
        runCatching {
            val cutoff = System.currentTimeMillis() - 12_000L
            val stale = db.collection("live_matches").document(matchId)
                .collection("voice_packets")
                .whereLessThan("createdAtMs", cutoff)
                .limit(20)
                .get()
                .await()
            if (stale.isEmpty) return
            val batch = db.batch()
            stale.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
    }

    suspend fun addQuestion(matchId: String, draft: DraftLiveQuestion, orderIndex: Long): Result<Unit> = runCatching {
        requireUserId()
        val qRef = db.collection("live_matches").document(matchId).collection("questions").document()
        val mRef = db.collection("live_matches").document(matchId)
        val cleanOpts = draft.options.map { it.trim().take(200) }.filter { it.isNotBlank() }.take(4)
        val correctIdx = if (draft.type == LiveQuestionType.ORAL_BUZZER) -1L else draft.correctIndex.toLong().coerceIn(0L, (cleanOpts.size - 1).coerceAtLeast(0).toLong())
        val data = hashMapOf<String, Any>(
            "matchId" to matchId,
            "category" to draft.category.trim().ifBlank { "معلومات عامة" }.take(60),
            "questionType" to draft.type.name,
            "difficulty" to draft.difficulty.name,
            "questionText" to draft.questionText.trim().take(800),
            "options" to cleanOpts,
            "correctIndex" to correctIdx,
            "oralAnswer" to draft.oralAnswer.trim().take(300),
            "explanation" to draft.explanation.trim().take(800),
            "hint" to draft.hint.trim().take(300),
            "points" to draft.points.coerceIn(1L, 500L),
            "timeSeconds" to draft.timeSeconds.coerceIn(5L, 180L),
            "orderIndex" to orderIndex.coerceIn(0L, 500L),
            "createdAt" to FieldValue.serverTimestamp(),
        )
        withAuthRetry {
            val batch = db.batch()
            batch.set(qRef, data)
            batch.update(mRef, mapOf("questionCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.CREATE, "live_matches/$matchId/questions")
    }

    suspend fun addQuestionsBatch(matchId: String, drafts: List<DraftLiveQuestion>, startOrder: Long): Result<Int> = runCatching {
        requireUserId()
        if (drafts.isEmpty()) return@runCatching 0
        val mRef = db.collection("live_matches").document(matchId)
        val qCol = mRef.collection("questions")
        val limited = drafts.take(80)
        withAuthRetry {
            val batch = db.batch()
            limited.forEachIndexed { idx, draft ->
                val cleanOpts = draft.options.map { it.trim().take(200) }.filter { it.isNotBlank() }.take(4)
                val correctIdx = if (draft.type == LiveQuestionType.ORAL_BUZZER) -1L else draft.correctIndex.toLong().coerceIn(0L, (cleanOpts.size - 1).coerceAtLeast(0).toLong())
                val data = hashMapOf<String, Any>(
                    "matchId" to matchId,
                    "category" to draft.category.trim().ifBlank { "معلومات عامة" }.take(60),
                    "questionType" to draft.type.name,
                    "difficulty" to draft.difficulty.name,
                    "questionText" to draft.questionText.trim().take(800),
                    "options" to cleanOpts,
                    "correctIndex" to correctIdx,
                    "oralAnswer" to draft.oralAnswer.trim().take(300),
                    "explanation" to draft.explanation.trim().take(800),
                    "hint" to draft.hint.trim().take(300),
                    "points" to draft.points.coerceIn(1L, 500L),
                    "timeSeconds" to draft.timeSeconds.coerceIn(5L, 180L),
                    "orderIndex" to (startOrder + idx).coerceIn(0L, 500L),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                batch.set(qCol.document(), data)
            }
            batch.update(mRef, mapOf("questionCount" to FieldValue.increment(limited.size.toLong()), "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
        }
        limited.size
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.CREATE, "live_matches/$matchId/questions")
    }

    suspend fun deleteQuestion(matchId: String, questionId: String): Result<Unit> = runCatching {
        requireUserId()
        val mRef = db.collection("live_matches").document(matchId)
        val qRef = mRef.collection("questions").document(questionId)
        withAuthRetry {
            db.runTransaction { tx ->
                val match = tx.get(mRef).toObject(LiveMatch::class.java)
                val nextCount = ((match?.questionCount ?: 1L) - 1L).coerceAtLeast(0L)
                tx.delete(qRef)
                tx.update(mRef, mapOf("questionCount" to nextCount, "updatedAt" to FieldValue.serverTimestamp()))
            }.await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.DELETE, "live_matches/$matchId/questions/$questionId")
    }

    suspend fun sendMessage(matchId: String, senderName: String, senderRole: String, text: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val clean = text.trim()
        if (clean.isEmpty()) return@runCatching
        val data = hashMapOf<String, Any>(
            "matchId" to matchId,
            "senderId" to uid,
            "senderName" to senderName.trim().ifBlank { "مشاهد" }.take(80),
            "senderRole" to senderRole,
            "text" to clean.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
        )
        withAuthRetry {
            db.collection("live_matches").document(matchId).collection("messages").document().set(data).await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.CREATE, "live_matches/$matchId/messages")
    }

    suspend fun deleteMatch(matchId: String): Result<Unit> = runCatching {
        requireUserId()
        val mRef = db.collection("live_matches").document(matchId)
        withAuthRetry {
            val joinCode = runCatching { mRef.get().await().getString("joinCode").orEmpty() }.getOrDefault("")
            val subCollections = listOf("questions", "voice_packets", "events", "messages")
            for (sub in subCollections) {
                while (true) {
                    val snap = mRef.collection(sub).limit(200).get().await()
                    if (snap.isEmpty) break
                    val batch = db.batch()
                    snap.documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                    if (snap.size() < 200) break
                }
            }
            val finalBatch = db.batch()
            if (joinCode.length == 6) {
                finalBatch.delete(db.collection("live_match_codes").document(joinCode.uppercase()))
            }
            finalBatch.delete(mRef)
            finalBatch.commit().await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.DELETE, "live_matches/$matchId")
    }
}
