package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AbaqiraQuestionBank
import com.example.data.AudienceReaction
import com.example.data.CompetitionQuestion
import com.example.data.DraftLiveQuestion
import com.example.data.LiveAudienceMember
import com.example.data.LiveDifficulty
import com.example.data.LiveExtraTeam
import com.example.data.LiveMatch
import com.example.data.LiveMatchAnalytics
import com.example.data.LiveMatchEvent
import com.example.data.LiveMatchMessage
import com.example.data.LiveMatchMode
import com.example.data.LiveMatchQuestion
import com.example.data.LiveMatchRepository
import com.example.data.LiveMatchStatus
import com.example.data.LiveQuestionType
import com.example.data.LiveVoiceMode
import com.example.data.LiveVoicePacket
import com.example.data.UiState
import com.example.data.computeLiveMatchAnalytics
import com.example.data.friendlyArabicFirestoreError
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class LiveMatchViewModel(
    private val repository: LiveMatchRepository,
    val currentUserId: String,
    private val onNotify: (String) -> Unit,
) : ViewModel() {

    private val _isAdminAccess = MutableStateFlow(false)
    private val _matchesRetryTrigger = MutableStateFlow(0)
    private val _activeMatchId = MutableStateFlow<String?>(null)
    val activeMatchId: StateFlow<String?> = _activeMatchId.asStateFlow()

    private val _activeMatchRetryTrigger = MutableStateFlow(0)
    private val _activeMatchError = MutableStateFlow<String?>(null)
    val activeMatchError: StateFlow<String?> = _activeMatchError.asStateFlow()

    private val _isLoadingActiveMatch = MutableStateFlow(false)
    val isLoadingActiveMatch: StateFlow<Boolean> = _isLoadingActiveMatch.asStateFlow()

    private val _isCreating = MutableStateFlow(false)
    val isCreating: StateFlow<Boolean> = _isCreating.asStateFlow()

    private val _isJudging = MutableStateFlow(false)
    val isJudging: StateFlow<Boolean> = _isJudging.asStateFlow()

    private val _lastSpeakerPingMs = MutableStateFlow(0L)
    private var lastPruneMs = 0L

    fun setAdminAccess(isAdmin: Boolean) {
        _isAdminAccess.value = isAdmin
    }

    fun retryMatches() {
        _matchesRetryTrigger.value += 1
    }

    fun retryActiveMatch() {
        _activeMatchError.value = null
        _isLoadingActiveMatch.value = !_activeMatchId.value.isNullOrBlank()
        _activeMatchRetryTrigger.value += 1
    }

    fun selectMatch(matchId: String?) {
        _activeMatchError.value = null
        _isLoadingActiveMatch.value = !matchId.isNullOrBlank()
        _activeMatchId.value = matchId
    }

    private fun Throwable.unwrapFirestoreOrRethrow(): Throwable {
        val fs = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fs == null && this is CancellationException) throw this
        return fs ?: this
    }

    val matchesState: StateFlow<UiState<List<LiveMatch>>> =
        combine(_isAdminAccess, _matchesRetryTrigger) { isAdmin, _ -> isAdmin }
            .flatMapLatest { isAdmin ->
                repository.observeMatches(includeAllForAdmin = isAdmin)
                    .map<List<LiveMatch>, UiState<List<LiveMatch>>> { UiState.Success(it) }
                    .catch { err ->
                        val root = err.unwrapFirestoreOrRethrow()
                        Log.w(TAG, "observeMatches error", root)
                        emit(UiState.Error(friendlyArabicFirestoreError(root)))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeMatch: StateFlow<LiveMatch?> =
        combine(_activeMatchId, _activeMatchRetryTrigger) { id, _ -> id }
            .flatMapLatest { id ->
                if (id.isNullOrBlank()) {
                    _isLoadingActiveMatch.value = false
                    _activeMatchError.value = null
                    flowOf(null)
                } else {
                    _isLoadingActiveMatch.value = true
                    _activeMatchError.value = null
                    repository.observeMatch(id)
                        .map { m ->
                            _isLoadingActiveMatch.value = false
                            if (m == null) {
                                _activeMatchError.value = "تعذر العثور على غرفة المسابقة أو تم حذفها."
                            } else {
                                _activeMatchError.value = null
                            }
                            m
                        }
                        .catch { err ->
                            val root = err.unwrapFirestoreOrRethrow()
                            Log.w(TAG, "observeMatch error", root)
                            val friendly = friendlyArabicFirestoreError(root)
                            _isLoadingActiveMatch.value = false
                            _activeMatchError.value = friendly
                            onNotify(friendly)
                            emit(null)
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val questions: StateFlow<List<LiveMatchQuestion>> =
        combine(_activeMatchId, _activeMatchRetryTrigger) { id, _ -> id }
            .flatMapLatest { id ->
                if (id.isNullOrBlank()) flowOf(emptyList())
                else repository.observeQuestions(id).catch { err ->
                    Log.w(TAG, "observeQuestions error", err.unwrapFirestoreOrRethrow())
                    emit(emptyList())
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val events: StateFlow<List<LiveMatchEvent>> =
        combine(_activeMatchId, _activeMatchRetryTrigger) { id, _ -> id }
            .flatMapLatest { id ->
                if (id.isNullOrBlank()) flowOf(emptyList())
                else repository.observeEvents(id).catch { err ->
                    Log.w(TAG, "observeEvents error", err.unwrapFirestoreOrRethrow())
                    emit(emptyList())
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val messages: StateFlow<List<LiveMatchMessage>> =
        combine(_activeMatchId, _activeMatchRetryTrigger) { id, _ -> id }
            .flatMapLatest { id ->
                if (id.isNullOrBlank()) flowOf(emptyList())
                else repository.observeMessages(id).catch { err ->
                    Log.w(TAG, "observeMessages error", err.unwrapFirestoreOrRethrow())
                    emit(emptyList())
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val voicePackets: StateFlow<List<LiveVoicePacket>> =
        combine(_activeMatchId, _activeMatchRetryTrigger) { id, _ -> id }
            .flatMapLatest { id ->
                if (id.isNullOrBlank()) flowOf(emptyList())
                else repository.observeVoicePackets(id).catch { err ->
                    Log.w(TAG, "observeVoicePackets error", err.unwrapFirestoreOrRethrow())
                    emit(emptyList())
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val extraTeams: StateFlow<List<LiveExtraTeam>> =
        combine(_activeMatchId, _activeMatchRetryTrigger) { id, _ -> id }
            .flatMapLatest { id ->
                if (id.isNullOrBlank()) flowOf(emptyList())
                else repository.observeExtraTeams(id).catch { err ->
                    Log.w(TAG, "observeExtraTeams error", err.unwrapFirestoreOrRethrow())
                    emit(emptyList())
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val audience: StateFlow<List<LiveAudienceMember>> =
        combine(_activeMatchId, _activeMatchRetryTrigger) { id, _ -> id }
            .flatMapLatest { id ->
                if (id.isNullOrBlank()) flowOf(emptyList())
                else repository.observeAudience(id).catch { err ->
                    Log.w(TAG, "observeAudience error", err.unwrapFirestoreOrRethrow())
                    emit(emptyList())
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val analytics: StateFlow<LiveMatchAnalytics?> =
        combine(activeMatch, events) { m, evs ->
            if (m == null) null else computeLiveMatchAnalytics(m, evs)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun createMatch(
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
        timerSeconds: Long,
        stealAllowed: Boolean,
        preloadStarterPack: Boolean,
    ) {
        if (_isCreating.value) return
        _isCreating.value = true
        viewModelScope.launch {
            repository.createMatch(
                title = title,
                hostName = hostName,
                mode = mode,
                visibility = visibility,
                roundName = roundName,
                teamAName = teamAName,
                teamBName = teamBName,
                teamCName = teamCName,
                teamDName = teamDName,
                teamCount = teamCount,
                maxPlayersPerTeam = maxPlayersPerTeam,
                maxSpectators = maxSpectators,
                audienceEnabled = audienceEnabled,
                audienceChatEnabled = audienceChatEnabled,
                timerSecondsPerQuestion = timerSeconds,
                stealAllowed = stealAllowed,
                preloadStarterPack = preloadStarterPack,
            ).onSuccess { result ->
                selectMatch(result.matchId)
                retryMatches()
                if (result.warning != null) {
                    onNotify(result.warning)
                } else {
                    onNotify("تم إنشاء حلبة العباقرة ($teamCount فرق • حتى $maxPlayersPerTeam/فريق)! شارك الكود.")
                }
            }.onFailure { err ->
                val msg = err.localizedMessage?.takeIf { it.isNotBlank() && !it.contains("PERMISSION") }
                    ?: friendlyArabicFirestoreError(err)
                Log.w(TAG, "createMatch failed", err)
                onNotify(msg)
            }
            _isCreating.value = false
        }
    }

    fun joinByCode(code: String) {
        viewModelScope.launch {
            repository.findMatchByCode(code)
                .onSuccess { found ->
                    if (found == null) {
                        onNotify("لم يتم العثور على مسابقة عامة بهذا الكود.")
                    } else {
                        selectMatch(found.id)
                        onNotify("أهلاً بك في ${found.title}!")
                    }
                }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun joinTeam(team: String, displayName: String) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.joinTeam(id, team, displayName)
                .onSuccess {
                    val slotName = activeMatch.value?.allTeamSlots(extraTeams.value)?.firstOrNull { it.key == team }?.name ?: "الفريق"
                    onNotify("انضممت إلى $slotName بنجاح!")
                }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun leaveTeam() {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.leaveTeam(id)
                .onSuccess { onNotify("تمت مغادرة الفريق. يمكنك اختيار فريق آخر الآن.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostKickPlayer(targetUid: String, team: String, name: String) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostKickFromTeam(id, targetUid, team)
                .onSuccess { onNotify("تم إخراج $name من الفريق.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostPromoteAudience(targetUid: String, name: String, team: String) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostPromoteAudienceToTeam(id, targetUid, name, team)
                .onSuccess { onNotify("تمت إضافة $name إلى الفريق $team!") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostKickAudience(viewerUid: String, name: String) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostKickAudience(id, viewerUid)
                .onSuccess { onNotify("تم إزالة $name من الجمهور.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostRenameTeams(
        teamAName: String,
        teamBName: String,
        roundName: String,
        teamCName: String? = null,
        teamDName: String? = null,
    ) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostRenameTeamsAndRound(id, teamAName, teamBName, roundName, teamCName, teamDName)
                .onSuccess { onNotify("تم تحديث أسماء الفرق والجولة.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostUpdateRoomCapacity(
        teamCount: Int,
        maxPlayersPerTeam: Int,
        maxSpectators: Int,
        audienceEnabled: Boolean,
        audienceChatEnabled: Boolean,
    ) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostUpdateRoomCapacity(
                matchId = id,
                teamCount = teamCount,
                maxPlayersPerTeam = maxPlayersPerTeam,
                maxSpectators = maxSpectators,
                audienceEnabled = audienceEnabled,
                audienceChatEnabled = audienceChatEnabled,
            )
                .onSuccess { onNotify("تم تحديث سعة الفرق والجمهور فوراً!") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostTriggerFiftyFifty() {
        val m = activeMatch.value ?: return
        val q = questions.value.getOrNull(m.currentQuestionIndex.toInt()) ?: return
        if (q.typeEnum != LiveQuestionType.MCQ || q.options.size < 4) {
            onNotify("حذف إجابتين متاح لأسئلة الاختيار من متعدد (4 خيارات).")
            return
        }
        val wrongIndices = (0 until q.options.size).filter { it != q.correctIndex.toInt() }.shuffled().take(2).map { it.toLong() }
        viewModelScope.launch {
            repository.hostUpdateSettings(m.id, mapOf("eliminatedOptions" to wrongIndices))
                .onSuccess { onNotify("تم حذف إجابتين خاطئتين (50:50)!") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostToggleAudiencePoll(active: Boolean) {
        val m = activeMatch.value ?: return
        if (m.currentQuestionIndex < 0L) {
            onNotify("افتح سؤالاً أولاً لتشغيل تصويت الجمهور.")
            return
        }
        viewModelScope.launch {
            repository.hostUpdateSettings(
                m.id,
                mapOf(
                    "audiencePollActive" to active,
                    "audiencePollQuestionIndex" to if (active) m.currentQuestionIndex else -1L,
                ),
            )
                .onSuccess { onNotify(if (active) "تم فتح مساعدة اسأل الجمهور!" else "تم إغلاق تصويت الجمهور.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostToggleDoublePoints(active: Boolean) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostUpdateSettings(id, mapOf("doublePointsActive" to active))
                .onSuccess { onNotify(if (active) "🔥 تم تفعيل الجولة الذهبية (نقاط ×2)!" else "تم إلغاء المضاعفة.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun joinAsAudiencePresence(matchId: String, displayName: String) {
        val m = activeMatch.value ?: return
        if (m.id != matchId || !m.audienceEnabled || m.createdAt == null) return
        viewModelScope.launch {
            repository.upsertAudiencePresence(matchId, displayName)
        }
    }

    fun leaveAudiencePresence(matchId: String) {
        if (matchId.isBlank()) return
        viewModelScope.launch {
            repository.leaveAudience(matchId)
        }
    }

    fun setCheeringTeam(displayName: String, teamKey: String) {
        val m = activeMatch.value ?: return
        viewModelScope.launch {
            repository.setAudienceCheeringTeam(m.id, displayName, teamKey)
                .onSuccess {
                    if (teamKey != "NONE") {
                        val tName = m.allTeamSlots(extraTeams.value).firstOrNull { it.key == teamKey }?.name ?: teamKey
                        onNotify("أنت الآن تشجّع $tName!")
                    }
                }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun sendReaction(displayName: String, reaction: AudienceReaction) {
        val m = activeMatch.value ?: return
        if (!m.audienceEnabled) return
        viewModelScope.launch {
            repository.sendAudienceReaction(m.id, displayName, reaction)
        }
    }

    fun submitAudiencePollVote(displayName: String, optionIndex: Int) {
        val m = activeMatch.value ?: return
        if (!m.audiencePollActive) return
        viewModelScope.launch {
            repository.submitAudiencePollVote(m.id, displayName, m.currentQuestionIndex, optionIndex)
                .onSuccess { onNotify("تم تسجيل صوتك في استطلاع الجمهور!") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostToggleAllowLateJoin(allowed: Boolean) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostUpdateSettings(id, mapOf("allowLateJoin" to allowed))
                .onSuccess { onNotify(if (allowed) "تم السماح بالانضمام المتأخر." else "تم إغلاق الانضمام للغرفة.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostToggleStealAllowed(allowed: Boolean) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostUpdateSettings(id, mapOf("stealAllowed" to allowed))
                .onSuccess { onNotify(if (allowed) "تم تفعيل خطف السؤال." else "تم إيقاف خطف السؤال.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun pressBuzzer(displayName: String) {
        val m = activeMatch.value ?: return
        val team = m.teamOfUser(currentUserId, extraTeams.value)
        if (team == "NONE") {
            onNotify("انضم إلى أحد الفرق أولاً للضغط على البازر.")
            return
        }
        viewModelScope.launch {
            repository.pressBuzzer(m.id, team, displayName)
                .onSuccess { onNotify("ضغطت البازر أولاً! تكلم أو أجب الآن.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun submitTeamOption(optionIndex: Int) {
        val m = activeMatch.value ?: return
        val team = m.teamOfUser(currentUserId, extraTeams.value)
        if (team == "NONE") {
            onNotify("انضم إلى أحد الفرق لتثبيت إجابتك.")
            return
        }
        viewModelScope.launch {
            repository.submitTeamOption(m.id, team, optionIndex, m.questionOpenedAtMs)
                .onSuccess { onNotify("تم تثبيت إجابة فريقك!") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostOpenQuestion(index: Int, roundName: String? = null) {
        val m = activeMatch.value ?: return
        val qList = questions.value
        val q = qList.getOrNull(index) ?: run {
            onNotify("أضف أسئلة أولاً قبل فتح السؤال.")
            return
        }
        viewModelScope.launch {
            repository.hostStartOrOpenQuestion(m.id, index, q, roundName)
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostPauseTimer(remainingSec: Long) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostPauseTimer(id, remainingSec)
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostResumeTimer(remainingSec: Long) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostResumeTimer(id, remainingSec)
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostExtendTimer(extraSec: Long = 10L) {
        val m = activeMatch.value ?: return
        viewModelScope.launch {
            repository.hostExtendTimer(m.id, m, extraSec)
                .onSuccess { onNotify("تم إضافة +$extraSec ثوانٍ للمؤقت.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostResetBuzzer(reopenTimerSec: Long? = 15L) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostResetBuzzer(id, reopenTimerSec)
                .onSuccess { onNotify("تم فتح البازر من جديد (فرصة خطف السؤال)!") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostRevealAnswer() {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostRevealAnswer(id)
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostJudgeTeam(
        team: String,
        correct: Boolean,
        customPoints: Long? = null,
        isSteal: Boolean = false,
        revealAfter: Boolean = true,
    ) {
        val m = activeMatch.value ?: return
        val slot = m.allTeamSlots(extraTeams.value).firstOrNull { it.key == team }
        val q = questions.value.getOrNull(m.currentQuestionIndex.toInt())
        val basePts = customPoints ?: (q?.points ?: 20L)
        val multiplier = if (m.doublePointsActive) 2L else 1L
        val delta = if (correct) basePts * multiplier else 0L
        val responderId = when {
            m.buzzedTeam == team -> m.buzzedByUid
            slot != null -> slot.captainId
            else -> ""
        }
        val responderName = when {
            m.buzzedTeam == team -> m.buzzedByName
            slot != null -> slot.captainName.ifBlank { slot.name }
            else -> team
        }
        val selectedOpt = slot?.selectedOption ?: -1L
        val rawRespMs = when {
            (slot?.answerTimeMs ?: 0L) > 0L -> slot?.answerTimeMs ?: 0L
            m.buzzedTeam == team && m.buzzedAtMs > 0L && m.questionOpenedAtMs > 0L ->
                (m.buzzedAtMs - m.questionOpenedAtMs).coerceIn(0L, 600_000L)
            else -> 0L
        }
        if (_isJudging.value) return
        _isJudging.value = true
        viewModelScope.launch {
            try {
                repository.hostRecordJudgment(
                    matchId = m.id,
                    question = q,
                    team = team,
                    correct = correct,
                    pointsDelta = delta,
                    userId = responderId,
                    userName = responderName,
                    selectedOption = selectedOpt,
                    responseMs = rawRespMs,
                    isSteal = isSteal,
                    revealAfter = revealAfter,
                ).onSuccess {
                    val tName = slot?.name ?: team
                    val multTag = if (multiplier > 1L && correct) " (×2 ذهبية!)" else ""
                    onNotify(if (correct) "+$delta نقطة لـ $tName!$multTag" else "تم تسجيل إجابة غير صحيحة لـ $tName.")
                }.onFailure { onNotify(friendlyArabicFirestoreError(it)) }
            } finally {
                _isJudging.value = false
            }
        }
    }

    fun hostAdjustRawScore(team: String, delta: Long) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostAdjustRawScore(id, team, delta)
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostSetVoiceMode(mode: LiveVoiceMode) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostUpdateSettings(id, mapOf("voiceMode" to mode.name))
                .onSuccess { onNotify("تم تغيير وضع الصوت: ${mode.labelAr}") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostToggleVoiceEnabled(enabled: Boolean) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostUpdateSettings(id, mapOf("voiceEnabled" to enabled))
                .onSuccess { onNotify(if (enabled) "تم تفعيل الصوت المباشر." else "تم كتم الصوت المباشر للجميع.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostToggleMuteUser(uid: String) {
        val m = activeMatch.value ?: return
        val next = if (uid in m.mutedUids) m.mutedUids - uid else m.mutedUids + uid
        viewModelScope.launch {
            repository.hostUpdateSettings(m.id, mapOf("mutedUids" to next.take(50)))
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostToggleBuzzer(open: Boolean) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostUpdateSettings(id, mapOf("buzzerOpen" to open))
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostToggleMatchStatus(status: LiveMatchStatus) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.hostUpdateSettings(id, mapOf("status" to status.name, "hostPresent" to true))
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun hostFinishMatch() {
        val m = activeMatch.value ?: return
        viewModelScope.launch {
            repository.hostFinishMatch(m.id, m, extraTeams.value)
                .onSuccess { onNotify("انتهت المباراة! شاهد التحليل والنتائج النهائية.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun sendVoicePacket(senderName: String, senderRole: String, seq: Int, base64Audio: String, level: Int) {
        val m = activeMatch.value ?: return
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            repository.sendVoicePacket(m.id, senderName, senderRole, seq, base64Audio, level)
            if (now - _lastSpeakerPingMs.value > 1100L) {
                _lastSpeakerPingMs.value = now
                repository.updateActiveSpeaker(m.id, currentUserId, senderName, senderRole, level)
            }
            if (_isAdminAccess.value && now - lastPruneMs > 15_000L) {
                lastPruneMs = now
                repository.pruneOldVoicePackets(m.id)
            }
        }
    }

    fun releaseMicIndicator() {
        val m = activeMatch.value ?: return
        if (m.activeSpeakerUid == currentUserId) {
            viewModelScope.launch {
                repository.updateActiveSpeaker(m.id, "", "", "NONE", 0)
            }
        }
    }

    fun addQuestion(draft: DraftLiveQuestion) {
        val id = _activeMatchId.value ?: return
        val nextOrder = questions.value.size.toLong()
        viewModelScope.launch {
            repository.addQuestion(id, draft, nextOrder)
                .onSuccess { onNotify("تم إضافة السؤال لبنك المباراة.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun addQuestionsBatch(drafts: List<DraftLiveQuestion>) {
        val id = _activeMatchId.value ?: return
        val nextOrder = questions.value.size.toLong()
        viewModelScope.launch {
            repository.addQuestionsBatch(id, drafts, nextOrder)
                .onSuccess { count -> onNotify("تم تحميل $count سؤال بنجاح!") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun loadStarterPack() {
        addQuestionsBatch(AbaqiraQuestionBank.starterPack)
    }

    fun parseAndImportBulk(rawText: String, defaultCategory: String, defaultDifficulty: LiveDifficulty) {
        val parsed = AbaqiraQuestionBank.parseBulkQuestions(rawText, defaultCategory, defaultDifficulty)
        if (parsed.isEmpty()) {
            onNotify("تأكد من الصيغة: السؤال | خيار1 | خيار2 | خيار3 | خيار4 | رقم الصحيح")
            return
        }
        addQuestionsBatch(parsed)
    }

    fun importClassicCompetitionQuestions(
        sourceTitle: String,
        sourceQuestions: List<CompetitionQuestion>,
        defaultTimeSeconds: Long = 25L,
    ) {
        if (sourceQuestions.isEmpty()) {
            onNotify("المسابقة المختارة لا تحتوي على أسئلة حالياً.")
            return
        }
        val mapped = sourceQuestions.mapNotNull { cq ->
            if (cq.question.trim().length < 3 || cq.options.size < 2) return@mapNotNull null
            DraftLiveQuestion(
                category = sourceTitle.trim().ifBlank { "مسابقة سابقة" }.take(60),
                type = LiveQuestionType.MCQ,
                difficulty = LiveDifficulty.MEDIUM,
                questionText = cq.question.trim(),
                options = cq.options.take(4),
                correctIndex = cq.correctIndex.toInt().coerceIn(0, (cq.options.size - 1).coerceAtLeast(0)),
                explanation = cq.explanation.trim(),
                points = cq.points.coerceIn(1L, 500L),
                timeSeconds = defaultTimeSeconds.coerceIn(5L, 180L),
                imageBase64 = cq.imageBase64,
                imageUrl = cq.imageUrl,
            )
        }
        if (mapped.isEmpty()) {
            onNotify("لم يتم العثور على أسئلة صالحة للاستيراد.")
            return
        }
        addQuestionsBatch(mapped)
    }

    fun deleteQuestion(questionId: String) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.deleteQuestion(id, questionId)
                .onSuccess { onNotify("تم حذف السؤال.") }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun sendMessage(senderName: String, senderRole: String, text: String) {
        val id = _activeMatchId.value ?: return
        viewModelScope.launch {
            repository.sendMessage(id, senderName, senderRole, text)
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    fun deleteMatch(matchId: String) {
        viewModelScope.launch {
            repository.deleteMatch(matchId)
                .onSuccess {
                    if (_activeMatchId.value == matchId) _activeMatchId.value = null
                    onNotify("تم حذف المسابقة.")
                }
                .onFailure { onNotify(friendlyArabicFirestoreError(it)) }
        }
    }

    companion object {
        private const val TAG = "LiveMatchViewModel"
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
