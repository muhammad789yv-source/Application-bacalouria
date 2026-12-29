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

data class LiveMatchCreateResult(
    val matchId: String,
    val warning: String? = null,
)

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

    fun observeExtraTeams(matchId: String): Flow<List<LiveExtraTeam>> = flow {
        val path = "live_matches/$matchId/extra_teams"
        emitAll(
            db.collection("live_matches").document(matchId)
                .collection("extra_teams")
                .limit(4L)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveExtraTeam::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.teamKey }
                }
                .catch { err ->
                    logStreamError(err, OperationType.LIST, path)
                    throw err
                },
        )
    }

    fun observeAudience(matchId: String): Flow<List<LiveAudienceMember>> = flow {
        val path = "live_matches/$matchId/audience"
        emitAll(
            db.collection("live_matches").document(matchId)
                .collection("audience")
                .limit(200L)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveAudienceMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastSeenAtMs }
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
        teamCName: String = "فريق الأبطال",
        teamDName: String = "فريق العباقرة",
        teamCount: Int = 2,
        maxPlayersPerTeam: Int = 5,
        maxSpectators: Int = 100,
        audienceEnabled: Boolean = true,
        audienceChatEnabled: Boolean = true,
        timerSecondsPerQuestion: Long,
        stealAllowed: Boolean,
        preloadStarterPack: Boolean,
    ): Result<LiveMatchCreateResult> = runCatching {
        val uid = requireUserId()
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2) throw IllegalArgumentException("عنوان المسابقة يجب أن يكون حرفين على الأقل.")
        val cleanTeamA = teamAName.trim().ifBlank { "الفريق الأول" }.take(60)
        val cleanTeamB = teamBName.trim().ifBlank { "الفريق الثاني" }.take(60)
        val cleanTeamC = teamCName.trim().ifBlank { "الفريق الثالث" }.take(60)
        val cleanTeamD = teamDName.trim().ifBlank { "الفريق الرابع" }.take(60)
        val safeTeamCount = teamCount.coerceIn(2, 4)
        val safeMaxPlayers = maxPlayersPerTeam.coerceIn(1, 15)
        val safeMaxSpectators = maxSpectators.coerceIn(0, 200)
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
            "teamCount" to safeTeamCount.toLong(),
            "maxPlayersPerTeam" to safeMaxPlayers.toLong(),
            "maxSpectators" to safeMaxSpectators.toLong(),
            "audienceEnabled" to (audienceEnabled && safeMaxSpectators > 0),
            "audienceChatEnabled" to audienceChatEnabled,
            "audiencePollActive" to false,
            "audiencePollQuestionIndex" to -1L,
            "eliminatedOptions" to emptyList<Long>(),
            "doublePointsActive" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val codeRef = db.collection("live_match_codes").document(joinCode)
        val codeData = hashMapOf<String, Any>(
            "matchId" to docRef.id,
            "visibility" to safeVisibility,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        val warnings = mutableListOf<String>()

        // 1) Commit the primary match document FIRST and await server acknowledgment
        // so an auxiliary doc snag or code collision can NEVER roll back / wipe the room.
        withAuthRetry {
            docRef.set(data).await()
        }

        // 2) Best-effort room code lookup doc (never destroys the created match on collision).
        runCatching {
            withAuthRetry {
                codeRef.set(codeData).await()
            }
        }.onFailure { err ->
            logStreamError(err, OperationType.CREATE, "live_match_codes/$joinCode")
            warnings.add("تعذر ربط كود الدخول السريع، لكن الغرفة محفوظة.")
        }

        // 3) Create extra teams (C/D) cleanly if requested.
        if (safeTeamCount >= 3) {
            runCatching {
                withAuthRetry {
                    val extraBatch = db.batch()
                    extraBatch.set(docRef.collection("extra_teams").document("C"), extraTeamInitData("C", cleanTeamC))
                    if (safeTeamCount >= 4) {
                        extraBatch.set(docRef.collection("extra_teams").document("D"), extraTeamInitData("D", cleanTeamD))
                    }
                    extraBatch.commit().await()
                }
            }.onFailure { err ->
                logStreamError(err, OperationType.CREATE, "live_matches/${docRef.id}/extra_teams")
                warnings.add("تعذر تجهيز الفرق الإضافية حالياً — يمكنك تفعيلها من إعدادات السعة.")
            }
        }

        // 4) Optional starter question pack — surface error instead of swallowing it.
        if (preloadStarterPack) {
            addQuestionsBatch(docRef.id, AbaqiraQuestionBank.starterPack, startOrder = 0L)
                .onFailure { err ->
                    logStreamError(err, OperationType.CREATE, "live_matches/${docRef.id}/questions")
                    warnings.add("تم إنشاء الغرفة لكن تعذر تحميل حزمة الأسئلة الجاهزة — يمكنك إضافتها يدوياً.")
                }
        }

        LiveMatchCreateResult(
            matchId = docRef.id,
            warning = warnings.firstOrNull(),
        )
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.CREATE, "live_matches")
    }

    private fun extraTeamInitData(teamKey: String, teamName: String): HashMap<String, Any> = hashMapOf(
        "teamKey" to teamKey,
        "teamName" to teamName.take(60),
        "captainId" to "",
        "captainName" to "",
        "memberUids" to emptyList<String>(),
        "memberNames" to emptyList<String>(),
        "score" to 0L,
        "correct" to 0L,
        "answered" to 0L,
        "streak" to 0L,
        "avgMs" to 0L,
        "selectedOption" to -1L,
        "answerTimeMs" to 0L,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    suspend fun joinTeam(matchId: String, team: String, displayName: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanName = displayName.trim().ifBlank { "طالب" }.take(80)
        val docRef = db.collection("live_matches").document(matchId)
        withAuthRetry {
            if (team == "C" || team == "D") {
                val extraRef = docRef.collection("extra_teams").document(team)
                db.runTransaction { tx ->
                    val match = tx.get(docRef).toObject(LiveMatch::class.java)
                        ?: throw IllegalStateException("المسابقة غير موجودة.")
                    if (uid in match.teamAMemberUids || uid in match.teamBMemberUids) return@runTransaction
                    if (match.statusEnum != LiveMatchStatus.LOBBY && !match.allowLateJoin) {
                        throw IllegalStateException("الانضمام مغلق الآن من المالك.")
                    }
                    val extra = tx.get(extraRef).toObject(LiveExtraTeam::class.java)
                        ?: throw IllegalStateException("هذا الفريق غير مفعّل في هذه المسابقة.")
                    if (uid in extra.memberUids) return@runTransaction
                    if (extra.memberUids.size >= match.safeMaxPlayersPerTeam) {
                        throw IllegalStateException("اكتمل عدد أعضاء ${extra.teamName} (${match.safeMaxPlayersPerTeam}).")
                    }
                    val updates = mutableMapOf<String, Any>(
                        "memberUids" to (extra.memberUids + uid),
                        "memberNames" to (extra.memberNames + cleanName),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (extra.captainId.isBlank()) {
                        updates["captainId"] = uid
                        updates["captainName"] = cleanName
                    }
                    tx.update(extraRef, updates)
                }.await()
            } else {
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
                    val maxPlayers = match.safeMaxPlayersPerTeam
                    if (team == "A") {
                        if (match.teamAMemberUids.size >= maxPlayers) throw IllegalStateException("اكتمل عدد أعضاء الفريق الأول ($maxPlayers).")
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
                        if (match.teamBMemberUids.size >= maxPlayers) throw IllegalStateException("اكتمل عدد أعضاء الفريق الثاني ($maxPlayers).")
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
                    val newNames = match.teamAMemberNames.toMutableList().apply { if (idxA < size) removeAt(idxA) }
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
                    return@runTransaction
                }
                if (idxB >= 0) {
                    val newUids = match.teamBMemberUids.toMutableList().apply { removeAt(idxB) }
                    val newNames = match.teamBMemberNames.toMutableList().apply { if (idxB < size) removeAt(idxB) }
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
                    return@runTransaction
                }
                for (teamKey in listOf("C", "D")) {
                    val extraRef = docRef.collection("extra_teams").document(teamKey)
                    val extraSnap = tx.get(extraRef)
                    val extra = extraSnap.toObject(LiveExtraTeam::class.java) ?: continue
                    val idx = extra.memberUids.indexOf(uid)
                    if (idx >= 0) {
                        val newUids = extra.memberUids.toMutableList().apply { removeAt(idx) }
                        val newNames = extra.memberNames.toMutableList().apply { if (idx < size) removeAt(idx) }
                        while (newNames.size < newUids.size) newNames.add("طالب")
                        while (newNames.size > newUids.size) newNames.removeAt(newNames.lastIndex)
                        val updates = mutableMapOf<String, Any>(
                            "memberUids" to newUids,
                            "memberNames" to newNames,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                        if (extra.captainId == uid) {
                            updates["captainId"] = newUids.firstOrNull().orEmpty()
                            updates["captainName"] = newNames.firstOrNull().orEmpty()
                        }
                        tx.update(extraRef, updates)
                        break
                    }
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
                if (team == "C" || team == "D") {
                    val extraRef = docRef.collection("extra_teams").document(team)
                    val extra = tx.get(extraRef).toObject(LiveExtraTeam::class.java) ?: return@runTransaction
                    val idx = extra.memberUids.indexOf(targetUid)
                    if (idx < 0) return@runTransaction
                    val newUids = extra.memberUids.toMutableList().apply { removeAt(idx) }
                    val newNames = extra.memberNames.toMutableList().apply { if (idx < size) removeAt(idx) }
                    while (newNames.size < newUids.size) newNames.add("طالب")
                    while (newNames.size > newUids.size) newNames.removeAt(newNames.lastIndex)
                    val updates = mutableMapOf<String, Any>(
                        "memberUids" to newUids,
                        "memberNames" to newNames,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (extra.captainId == targetUid) {
                        updates["captainId"] = newUids.firstOrNull().orEmpty()
                        updates["captainName"] = newNames.firstOrNull().orEmpty()
                    }
                    tx.update(extraRef, updates)
                    val matchUpdates = mutableMapOf<String, Any>(
                        "mutedUids" to (match.mutedUids - targetUid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (match.buzzedByUid == targetUid) {
                        matchUpdates["buzzedTeam"] = "NONE"
                        matchUpdates["buzzedByUid"] = ""
                        matchUpdates["buzzedByName"] = ""
                    }
                    tx.update(docRef, matchUpdates)
                } else if (team == "A") {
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

    suspend fun hostPromoteAudienceToTeam(
        matchId: String,
        targetUid: String,
        targetName: String,
        team: String,
    ): Result<Unit> = runCatching {
        requireUserId()
        val cleanName = targetName.trim().ifBlank { "طالب" }.take(80)
        val docRef = db.collection("live_matches").document(matchId)
        withAuthRetry {
            db.runTransaction { tx ->
                val match = tx.get(docRef).toObject(LiveMatch::class.java)
                    ?: throw IllegalStateException("المسابقة غير موجودة.")
                if (team == "C" || team == "D") {
                    val extraRef = docRef.collection("extra_teams").document(team)
                    val extra = tx.get(extraRef).toObject(LiveExtraTeam::class.java)
                        ?: throw IllegalStateException("هذا الفريق غير مفعّل.")
                    if (targetUid in extra.memberUids) return@runTransaction
                    if (extra.memberUids.size >= match.safeMaxPlayersPerTeam) {
                        throw IllegalStateException("اكتمل عدد أعضاء ${extra.teamName}.")
                    }
                    val updates = mutableMapOf<String, Any>(
                        "memberUids" to (extra.memberUids + targetUid),
                        "memberNames" to (extra.memberNames + cleanName),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (extra.captainId.isBlank()) {
                        updates["captainId"] = targetUid
                        updates["captainName"] = cleanName
                    }
                    tx.update(extraRef, updates)
                } else if (team == "A") {
                    if (targetUid in match.teamAMemberUids) return@runTransaction
                    if (match.teamAMemberUids.size >= match.safeMaxPlayersPerTeam) {
                        throw IllegalStateException("اكتمل عدد أعضاء ${match.teamAName}.")
                    }
                    val updates = mutableMapOf<String, Any>(
                        "teamAMemberUids" to (match.teamAMemberUids + targetUid),
                        "teamAMemberNames" to (match.teamAMemberNames + cleanName),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (match.teamACaptainId.isBlank()) {
                        updates["teamACaptainId"] = targetUid
                        updates["teamACaptainName"] = cleanName
                    }
                    tx.update(docRef, updates)
                } else {
                    if (targetUid in match.teamBMemberUids) return@runTransaction
                    if (match.teamBMemberUids.size >= match.safeMaxPlayersPerTeam) {
                        throw IllegalStateException("اكتمل عدد أعضاء ${match.teamBName}.")
                    }
                    val updates = mutableMapOf<String, Any>(
                        "teamBMemberUids" to (match.teamBMemberUids + targetUid),
                        "teamBMemberNames" to (match.teamBMemberNames + cleanName),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (match.teamBCaptainId.isBlank()) {
                        updates["teamBCaptainId"] = targetUid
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

    suspend fun hostRenameTeamsAndRound(
        matchId: String,
        teamAName: String,
        teamBName: String,
        roundName: String,
        teamCName: String? = null,
        teamDName: String? = null,
    ): Result<Unit> = runCatching {
        requireUserId()
        val mRef = db.collection("live_matches").document(matchId)
        val updates = mapOf<String, Any>(
            "teamAName" to teamAName.trim().ifBlank { "الفريق الأول" }.take(60),
            "teamBName" to teamBName.trim().ifBlank { "الفريق الثاني" }.take(60),
            "roundName" to roundName.trim().ifBlank { "جولة جديدة" }.take(80),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        withAuthRetry {
            val cRef = mRef.collection("extra_teams").document("C")
            val dRef = mRef.collection("extra_teams").document("D")
            val updateC = !teamCName.isNullOrBlank() && runCatching { cRef.get().await().exists() }.getOrDefault(false)
            val updateD = !teamDName.isNullOrBlank() && runCatching { dRef.get().await().exists() }.getOrDefault(false)
            val batch = db.batch()
            batch.update(mRef, updates)
            if (updateC) {
                batch.update(cRef, mapOf("teamName" to teamCName!!.trim().take(60), "updatedAt" to FieldValue.serverTimestamp()))
            }
            if (updateD) {
                batch.update(dRef, mapOf("teamName" to teamDName!!.trim().take(60), "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId")
    }

    suspend fun hostUpdateRoomCapacity(
        matchId: String,
        teamCount: Int,
        maxPlayersPerTeam: Int,
        maxSpectators: Int,
        audienceEnabled: Boolean,
        audienceChatEnabled: Boolean,
    ): Result<Unit> = runCatching {
        requireUserId()
        val safeTeamCount = teamCount.coerceIn(2, 4)
        val safeMaxPlayers = maxPlayersPerTeam.coerceIn(1, 15)
        val safeMaxSpec = maxSpectators.coerceIn(0, 200)
        val mRef = db.collection("live_matches").document(matchId)
        withAuthRetry {
            val cRef = mRef.collection("extra_teams").document("C")
            val dRef = mRef.collection("extra_teams").document("D")
            val cExists = if (safeTeamCount >= 3) runCatching { cRef.get().await().exists() }.getOrDefault(false) else true
            val dExists = if (safeTeamCount >= 4) runCatching { dRef.get().await().exists() }.getOrDefault(false) else true
            val batch = db.batch()
            batch.update(
                mRef,
                mapOf(
                    "teamCount" to safeTeamCount.toLong(),
                    "maxPlayersPerTeam" to safeMaxPlayers.toLong(),
                    "maxSpectators" to safeMaxSpec.toLong(),
                    "audienceEnabled" to (audienceEnabled && safeMaxSpec > 0),
                    "audienceChatEnabled" to audienceChatEnabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (safeTeamCount >= 3 && !cExists) {
                batch.set(cRef, extraTeamInitData("C", "فريق الأبطال"))
            }
            if (safeTeamCount >= 4 && !dExists) {
                batch.set(dRef, extraTeamInitData("D", "فريق العباقرة"))
            }
            batch.commit().await()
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
                val validTeam = when {
                    uid in match.teamAMemberUids -> "A"
                    uid in match.teamBMemberUids -> "B"
                    team == "C" || team == "D" -> {
                        val extra = tx.get(docRef.collection("extra_teams").document(team)).toObject(LiveExtraTeam::class.java)
                        if (extra != null && uid in extra.memberUids) team else "NONE"
                    }
                    else -> "NONE"
                }
                if (validTeam == "NONE") {
                    throw IllegalStateException("انضم إلى أحد الفرق أولاً للضغط على البازر.")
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
        val opt = optionIndex.toLong().coerceIn(0L, 3L)
        withAuthRetry {
            if (team == "C" || team == "D") {
                db.collection("live_matches").document(matchId)
                    .collection("extra_teams").document(team)
                    .update(
                        mapOf(
                            "selectedOption" to opt,
                            "answerTimeMs" to elapsed,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
            } else {
                val fieldOpt = if (team == "A") "teamASelectedOption" else "teamBSelectedOption"
                val fieldTime = if (team == "A") "teamAAnswerTimeMs" else "teamBAnswerTimeMs"
                db.collection("live_matches").document(matchId).update(
                    mapOf(
                        fieldOpt to opt,
                        fieldTime to elapsed,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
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
            "eliminatedOptions" to emptyList<Long>(),
            "audiencePollActive" to false,
            "audiencePollQuestionIndex" to -1L,
            "questionOpenedAtMs" to now,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!roundName.isNullOrBlank()) {
            updates["roundName"] = roundName.trim().take(80)
        }
        withAuthRetry {
            val mRef = db.collection("live_matches").document(matchId)
            val extras = runCatching { mRef.collection("extra_teams").get().await().documents }.getOrDefault(emptyList())
            val batch = db.batch()
            batch.update(mRef, updates)
            extras.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf("selectedOption" to -1L, "answerTimeMs" to 0L, "updatedAt" to FieldValue.serverTimestamp()),
                )
            }
            batch.commit().await()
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
        val clampedDelta = pointsDelta.coerceIn(-1000L, 1000L)
        withAuthRetry {
            db.runTransaction { tx ->
                val match = tx.get(matchRef).toObject(LiveMatch::class.java)
                    ?: throw IllegalStateException("المسابقة غير موجودة.")
                val updates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                var eventTeamName = match.teamAName
                if (team == "C" || team == "D") {
                    val extraRef = matchRef.collection("extra_teams").document(team)
                    val extra = tx.get(extraRef).toObject(LiveExtraTeam::class.java)
                        ?: throw IllegalStateException("الفريق غير موجود.")
                    eventTeamName = extra.teamName
                    val newAns = extra.answered + 1L
                    val newCor = extra.correct + if (correct) 1L else 0L
                    val newStreak = if (correct) extra.streak + 1L else 0L
                    val prevTotalMs = extra.avgMs * extra.answered
                    val nextAvg = if (responseMs > 0L) ((prevTotalMs + responseMs) / newAns).coerceIn(0L, 600_000L) else extra.avgMs
                    tx.update(
                        extraRef,
                        mapOf(
                            "score" to (extra.score + clampedDelta).coerceIn(-5000L, 100_000L),
                            "answered" to newAns.coerceIn(0L, 500L),
                            "correct" to newCor.coerceIn(0L, 500L),
                            "streak" to newStreak.coerceIn(0L, 500L),
                            "avgMs" to nextAvg,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else if (team == "A") {
                    eventTeamName = match.teamAName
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
                    eventTeamName = match.teamBName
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
                    updates["audiencePollActive"] = false
                }
                tx.update(matchRef, updates)
                val eventData = hashMapOf<String, Any>(
                    "matchId" to matchId,
                    "questionId" to (question?.id ?: ""),
                    "questionIndex" to match.currentQuestionIndex.coerceAtLeast(0L),
                    "category" to (question?.category ?: "معلومات عامة").take(60),
                    "difficulty" to (question?.difficulty ?: LiveDifficulty.MEDIUM.name),
                    "team" to if (team in listOf("A", "B", "C", "D")) team else "A",
                    "userId" to userId.take(128),
                    "userName" to userName.ifBlank { eventTeamName }.take(80),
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
            if (team == "C" || team == "D") {
                val extraRef = matchRef.collection("extra_teams").document(team)
                db.runTransaction { tx ->
                    val extra = tx.get(extraRef).toObject(LiveExtraTeam::class.java) ?: return@runTransaction
                    tx.update(
                        extraRef,
                        mapOf(
                            "score" to (extra.score + delta).coerceIn(-5000L, 100_000L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }.await()
            } else {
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

    suspend fun hostFinishMatch(matchId: String, match: LiveMatch, extraTeams: List<LiveExtraTeam> = emptyList()): Result<Unit> = runCatching {
        requireUserId()
        val slots = match.allTeamSlots(extraTeams)
        val topScore = slots.maxOfOrNull { it.score } ?: 0L
        val leaders = slots.filter { it.score == topScore }
        val winner = if (leaders.size == 1) leaders.first().key else "DRAW"
        withAuthRetry {
            db.collection("live_matches").document(matchId).update(
                mapOf(
                    "status" to LiveMatchStatus.FINISHED.name,
                    "phase" to LiveMatchPhase.SUMMARY.name,
                    "timerRunning" to false,
                    "buzzerOpen" to false,
                    "timerEndsAtMs" to 0L,
                    "audiencePollActive" to false,
                    "doublePointsActive" to false,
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

    // --- Live Audience Presence, Cheering, Reactions & Ask-the-Audience Poll ---

    suspend fun upsertAudiencePresence(matchId: String, displayName: String, cheeringTeam: String = "NONE"): Result<Unit> = runCatching {
        val uid = requireUserId()
        val now = System.currentTimeMillis()
        val ref = db.collection("live_matches").document(matchId).collection("audience").document(uid)
        withAuthRetry {
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(mapOf("displayName" to displayName.trim().ifBlank { "مشاهد" }.take(80), "lastSeenAtMs" to now)).await()
            } else {
                ref.set(
                    hashMapOf<String, Any>(
                        "uid" to uid,
                        "displayName" to displayName.trim().ifBlank { "مشاهد" }.take(80),
                        "cheeringTeam" to cheeringTeam.takeIf { it in listOf("NONE", "A", "B", "C", "D") }.orEmpty().ifBlank { "NONE" },
                        "reaction" to "",
                        "reactionAtMs" to 0L,
                        "pollQuestionIndex" to -1L,
                        "pollOption" to -1L,
                        "joinedAtMs" to now,
                        "lastSeenAtMs" to now,
                    ),
                ).await()
            }
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId/audience")
    }

    suspend fun setAudienceCheeringTeam(matchId: String, displayName: String, teamKey: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val safeTeam = if (teamKey in listOf("NONE", "A", "B", "C", "D")) teamKey else "NONE"
        val now = System.currentTimeMillis()
        val ref = db.collection("live_matches").document(matchId).collection("audience").document(uid)
        withAuthRetry {
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(mapOf("cheeringTeam" to safeTeam, "lastSeenAtMs" to now)).await()
            } else {
                ref.set(
                    hashMapOf<String, Any>(
                        "uid" to uid,
                        "displayName" to displayName.trim().ifBlank { "مشاهد" }.take(80),
                        "cheeringTeam" to safeTeam,
                        "reaction" to "",
                        "reactionAtMs" to 0L,
                        "pollQuestionIndex" to -1L,
                        "pollOption" to -1L,
                        "joinedAtMs" to now,
                        "lastSeenAtMs" to now,
                    ),
                ).await()
            }
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId/audience")
    }

    suspend fun sendAudienceReaction(matchId: String, displayName: String, reaction: AudienceReaction): Result<Unit> = runCatching {
        val uid = requireUserId()
        val now = System.currentTimeMillis()
        val ref = db.collection("live_matches").document(matchId).collection("audience").document(uid)
        withAuthRetry {
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "reaction" to reaction.name,
                        "reactionAtMs" to now,
                        "lastSeenAtMs" to now,
                    ),
                ).await()
            } else {
                ref.set(
                    hashMapOf<String, Any>(
                        "uid" to uid,
                        "displayName" to displayName.trim().ifBlank { "مشاهد" }.take(80),
                        "cheeringTeam" to "NONE",
                        "reaction" to reaction.name,
                        "reactionAtMs" to now,
                        "pollQuestionIndex" to -1L,
                        "pollOption" to -1L,
                        "joinedAtMs" to now,
                        "lastSeenAtMs" to now,
                    ),
                ).await()
            }
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId/audience")
    }

    suspend fun submitAudiencePollVote(matchId: String, displayName: String, questionIndex: Long, optionIndex: Int): Result<Unit> = runCatching {
        val uid = requireUserId()
        val now = System.currentTimeMillis()
        val safeOpt = optionIndex.toLong().coerceIn(0L, 3L)
        val ref = db.collection("live_matches").document(matchId).collection("audience").document(uid)
        withAuthRetry {
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "pollQuestionIndex" to questionIndex.coerceIn(0L, 500L),
                        "pollOption" to safeOpt,
                        "lastSeenAtMs" to now,
                    ),
                ).await()
            } else {
                ref.set(
                    hashMapOf<String, Any>(
                        "uid" to uid,
                        "displayName" to displayName.trim().ifBlank { "مشاهد" }.take(80),
                        "cheeringTeam" to "NONE",
                        "reaction" to "",
                        "reactionAtMs" to 0L,
                        "pollQuestionIndex" to questionIndex.coerceIn(0L, 500L),
                        "pollOption" to safeOpt,
                        "joinedAtMs" to now,
                        "lastSeenAtMs" to now,
                    ),
                ).await()
            }
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, "live_matches/$matchId/audience")
    }

    suspend fun hostKickAudience(matchId: String, viewerUid: String): Result<Unit> = runCatching {
        requireUserId()
        withAuthRetry {
            db.collection("live_matches").document(matchId).collection("audience").document(viewerUid).delete().await()
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.DELETE, "live_matches/$matchId/audience/$viewerUid")
    }

    suspend fun leaveAudience(matchId: String) {
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            db.collection("live_matches").document(matchId).collection("audience").document(uid).delete().await()
        }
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
        val cleanQuestionText = draft.questionText.trim().take(800)
        require(cleanQuestionText.length >= 3) { "نص السؤال قصير جداً — اكتب 3 أحرف على الأقل." }
        val qRef = db.collection("live_matches").document(matchId).collection("questions").document()
        val mRef = db.collection("live_matches").document(matchId)
        val cleanOpts = draft.options.map { it.trim().take(200) }.filter { it.isNotBlank() }.take(4)
        val correctIdx = if (draft.type == LiveQuestionType.ORAL_BUZZER) -1L else draft.correctIndex.toLong().coerceIn(0L, (cleanOpts.size - 1).coerceAtLeast(0).toLong())
        val data = hashMapOf<String, Any>(
            "matchId" to matchId,
            "category" to draft.category.trim().ifBlank { "معلومات عامة" }.take(60),
            "questionType" to draft.type.name,
            "difficulty" to draft.difficulty.name,
            "questionText" to cleanQuestionText,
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
        val cleanImageB64 = draft.imageBase64.trim()
        if (cleanImageB64.isNotEmpty()) {
            require(cleanImageB64.length <= 520_000) { "حجم صورة السؤال كبير جداً، اختر صورة أصغر." }
            data["imageBase64"] = cleanImageB64
        }
        val cleanImageUrl = draft.imageUrl.trim()
        if (cleanImageUrl.startsWith("https://") || cleanImageUrl.startsWith("http://")) {
            data["imageUrl"] = cleanImageUrl.take(800)
        }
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
        val limited = drafts
            .filter { it.questionText.trim().length >= 3 }
            .take(80)
        require(limited.isNotEmpty()) { "كل سؤال لازم يحتوي على 3 أحرف على الأقل." }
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
                val cleanImageB64 = draft.imageBase64.trim()
                if (cleanImageB64.isNotEmpty() && cleanImageB64.length <= 520_000) {
                    data["imageBase64"] = cleanImageB64
                }
                val cleanImageUrl = draft.imageUrl.trim()
                if (cleanImageUrl.startsWith("https://") || cleanImageUrl.startsWith("http://")) {
                    data["imageUrl"] = cleanImageUrl.take(800)
                }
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
            val subCollections = listOf("questions", "voice_packets", "events", "messages", "extra_teams", "audience")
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
