package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiRepository
import com.example.data.SupportCategory
import com.example.data.SupportMessage
import com.example.data.SupportRepository
import com.example.data.SupportStatus
import com.example.data.SupportTicket
import com.example.data.friendlyAiError
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class SupportAiChatItem(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val suggestEscalation: Boolean = false,
    val isError: Boolean = false,
)

class SupportViewModel(
    private val aiRepository: AiRepository,
    private val supportRepository: SupportRepository,
    private val currentUserId: String,
    private val currentUserName: String,
    private val currentUserEmail: String,
    private val onNotify: (String) -> Unit,
) : ViewModel() {

    private companion object {
        const val ESCALATION_MARKER = "[[ESCALATE_TO_HUMAN]]"
        val WELCOME_MSG = SupportAiChatItem(
            id = "welcome",
            fromUser = false,
            text = "أهلاً بك في الدعم الفني المباشر! اشرح مشكلتك هنا وسأساعدك فوراً، أو اضغط «رسائل مباشرة» للتحدث مع الفريق البشري في نفس اللحظة.",
        )
    }

    private val _aiMessages = MutableStateFlow(listOf(WELCOME_MSG))
    val aiMessages: StateFlow<List<SupportAiChatItem>> = _aiMessages.asStateFlow()

    private val _aiStreaming = MutableStateFlow(false)
    val aiStreaming: StateFlow<Boolean> = _aiStreaming.asStateFlow()

    private val _escalating = MutableStateFlow(false)
    val escalating: StateFlow<Boolean> = _escalating.asStateFlow()

    private val _sendingDirect = MutableStateFlow(false)
    val sendingDirect: StateFlow<Boolean> = _sendingDirect.asStateFlow()

    private val _myTickets = MutableStateFlow<List<SupportTicket>>(emptyList())
    val myTickets: StateFlow<List<SupportTicket>> = _myTickets.asStateFlow()

    /** Direct single conversation thread for the student (most recent conversation). */
    private val _activeUserConversation = MutableStateFlow<SupportTicket?>(null)
    val activeUserConversation: StateFlow<SupportTicket?> = _activeUserConversation.asStateFlow()

    private val _userDirectMessages = MutableStateFlow<List<SupportMessage>>(emptyList())
    val userDirectMessages: StateFlow<List<SupportMessage>> = _userDirectMessages.asStateFlow()

    private val _allTickets = MutableStateFlow<List<SupportTicket>>(emptyList())
    val allTickets: StateFlow<List<SupportTicket>> = _allTickets.asStateFlow()

    private val _ticketsError = MutableStateFlow<String?>(null)
    val ticketsError: StateFlow<String?> = _ticketsError.asStateFlow()

    private val _selectedTicketMessages = MutableStateFlow<List<SupportMessage>>(emptyList())
    val selectedTicketMessages: StateFlow<List<SupportMessage>> = _selectedTicketMessages.asStateFlow()

    private var myTicketsJob: Job? = null
    private var userMsgsJob: Job? = null
    private var allTicketsJob: Job? = null
    private var adminMsgsJob: Job? = null
    private var streamJob: Job? = null
    private var activeAdminTicketId: String = ""
    private var activeUserConvId: String = ""
    private var currentIsAdmin = false
    private var lastForwardedAiCount = 0

    init {
        observeMyTickets()
    }

    fun updateAdminStatus(isAdmin: Boolean) {
        if (isAdmin == currentIsAdmin) return
        currentIsAdmin = isAdmin
        if (isAdmin) {
            observeAllTickets()
        } else {
            allTicketsJob?.cancel()
            _allTickets.value = emptyList()
        }
    }

    private fun observeMyTickets() {
        myTicketsJob?.cancel()
        if (currentUserId.isBlank()) {
            _myTickets.value = emptyList()
            _activeUserConversation.value = null
            return
        }
        myTicketsJob = viewModelScope.launch {
            supportRepository.observeMyTickets(currentUserId)
                .catch { err -> _ticketsError.value = err.localizedMessage ?: "تعذر تحميل المحادثة." }
                .collect { list ->
                    _myTickets.value = list
                    _ticketsError.value = null
                    val latest = list.firstOrNull()
                    _activeUserConversation.value = latest
                    if (latest != null && latest.id != activeUserConvId) {
                        observeUserConversationMessages(latest.id)
                    } else if (latest == null) {
                        activeUserConvId = ""
                        userMsgsJob?.cancel()
                        _userDirectMessages.value = emptyList()
                    }
                }
        }
    }

    private fun observeUserConversationMessages(conversationId: String) {
        activeUserConvId = conversationId
        userMsgsJob?.cancel()
        userMsgsJob = viewModelScope.launch {
            supportRepository.observeMessages(conversationId)
                .catch { err -> onNotify(err.localizedMessage ?: "تعذر تحميل الرسائل.") }
                .collect { msgs -> _userDirectMessages.value = msgs }
        }
    }

    fun markUserConversationRead() {
        val conv = _activeUserConversation.value ?: return
        if (!conv.unreadByUser) return
        viewModelScope.launch {
            supportRepository.markRead(conv.id, asAdmin = false)
        }
    }

    private fun observeAllTickets() {
        allTicketsJob?.cancel()
        allTicketsJob = viewModelScope.launch {
            supportRepository.observeAllTickets()
                .catch { err -> _ticketsError.value = err.localizedMessage ?: "تعذر تحميل محادثات الدعم." }
                .collect { list ->
                    _allTickets.value = list
                    _ticketsError.value = null
                }
        }
    }

    fun openTicket(ticketId: String, asAdmin: Boolean) {
        if (!asAdmin) {
            if (ticketId.isNotBlank()) observeUserConversationMessages(ticketId)
            markUserConversationRead()
            return
        }
        if (ticketId.isBlank()) {
            activeAdminTicketId = ""
            adminMsgsJob?.cancel()
            _selectedTicketMessages.value = emptyList()
            return
        }
        activeAdminTicketId = ticketId
        adminMsgsJob?.cancel()
        adminMsgsJob = viewModelScope.launch {
            supportRepository.observeMessages(ticketId)
                .catch { err -> onNotify(err.localizedMessage ?: "تعذر تحميل رسائل المحادثة.") }
                .collect { msgs -> _selectedTicketMessages.value = msgs }
        }
        viewModelScope.launch {
            supportRepository.markRead(ticketId, asAdmin = true)
        }
    }

    fun sendAiSupportMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _aiStreaming.value) return

        val history = _aiMessages.value
            .filter { it.id != "welcome" && !it.isError }
            .map { item ->
                content(if (item.fromUser) "user" else "model") { text(item.text) }
            }

        val userItem = SupportAiChatItem(
            id = "u_${System.currentTimeMillis()}",
            fromUser = true,
            text = text,
        )
        val aiId = "a_${System.currentTimeMillis()}"
        _aiMessages.value = _aiMessages.value + userItem + SupportAiChatItem(
            id = aiId,
            fromUser = false,
            text = "",
        )
        _aiStreaming.value = true

        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            val buffer = StringBuilder()
            try {
                aiRepository.streamSupportReply(history = history, userMessage = text)
                    .collect { chunk ->
                        buffer.append(chunk)
                        val raw = buffer.toString()
                        val shouldEscalate = raw.contains(ESCALATION_MARKER)
                        val cleaned = raw
                            .replace(ESCALATION_MARKER, "")
                            .replace("**", "")
                            .trimStart()
                        _aiMessages.value = _aiMessages.value.map { item ->
                            if (item.id == aiId) {
                                item.copy(text = cleaned, suggestEscalation = shouldEscalate)
                            } else {
                                item
                            }
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = friendlyAiError(e)
                _aiMessages.value = _aiMessages.value.map { item ->
                    if (item.id == aiId) {
                        item.copy(
                            text = if (buffer.isBlank()) errMsg else buffer.toString().replace(ESCALATION_MARKER, "").trim(),
                            suggestEscalation = true,
                            isError = buffer.isBlank(),
                        )
                    } else {
                        item
                    }
                }
            } finally {
                _aiStreaming.value = false
            }
        }
    }

    fun resetAiChat() {
        streamJob?.cancel()
        _aiStreaming.value = false
        lastForwardedAiCount = 0
        _aiMessages.value = listOf(WELCOME_MSG)
    }

    /**
     * Switches seamlessly into the student's live direct conversation with human support.
     * If there are new AI chat messages, forwards them + a brief summary silently in the background.
     */
    fun openDirectHumanChatFromAi(onReady: () -> Unit) {
        onReady()
        if (currentUserId.isBlank()) {
            onNotify("سجّل دخولك بحساب جوجل لإرسال رسائل مباشرة للدعم.")
            return
        }
        val transcript = _aiMessages.value
            .filter { it.id != "welcome" && it.text.isNotBlank() && !it.isError }
            .map { item -> (if (item.fromUser) "USER" else "AI") to item.text }

        val hasNewAiContext = transcript.isNotEmpty() && transcript.size > lastForwardedAiCount
        if (!hasNewAiContext || _escalating.value) {
            markUserConversationRead()
            return
        }

        _escalating.value = true
        viewModelScope.launch {
            try {
                val summary = aiRepository.summarizeSupportConversation(transcript)
                val existing = _activeUserConversation.value
                if (existing != null) {
                    val handoffText = if (summary.isNotBlank()) {
                        "ملخص محادثتي مع المساعد الذكي:\n$summary"
                    } else {
                        transcript.lastOrNull { it.first == "USER" }?.second.orEmpty()
                    }
                    if (handoffText.isNotBlank()) {
                        supportRepository.sendMessage(
                            ticketId = existing.id,
                            senderId = currentUserId,
                            senderName = currentUserName,
                            isAdminReply = false,
                            text = handoffText,
                            reopenIfResolved = true,
                        ).onSuccess {
                            lastForwardedAiCount = transcript.size
                        }
                    }
                } else {
                    val title = transcript.firstOrNull { it.first == "USER" }?.second?.take(60)
                        ?: "محادثة دعم مباشر"
                    supportRepository.createTicketWithTranscript(
                        userId = currentUserId,
                        userName = currentUserName,
                        userEmail = currentUserEmail,
                        subject = title,
                        category = SupportCategory.TECHNICAL,
                        aiSummary = summary,
                        transcriptMessages = transcript,
                    ).onSuccess { id ->
                        lastForwardedAiCount = transcript.size
                        observeUserConversationMessages(id)
                        onNotify("تم تحويل المحادثة للفريق البشري بنجاح.")
                    }.onFailure { err ->
                        onNotify(err.localizedMessage ?: "تعذر تحويل المحادثة.")
                    }
                }
            } finally {
                _escalating.value = false
            }
        }
    }

    /** Sends a real-time direct message from the student (creates their conversation automatically if first time). */
    fun sendDirectHumanMessage(
        rawText: String,
        onDone: (Boolean) -> Unit = {},
    ) {
        val clean = rawText.trim()
        if (clean.isEmpty() || _sendingDirect.value) return
        if (currentUserId.isBlank()) {
            onNotify("سجّل دخولك بحساب جوجل لإرسال رسالة مباشرة.")
            onDone(false)
            return
        }
        _sendingDirect.value = true
        viewModelScope.launch {
            try {
                val existing = _activeUserConversation.value
                if (existing != null) {
                    val res = supportRepository.sendMessage(
                        ticketId = existing.id,
                        senderId = currentUserId,
                        senderName = currentUserName,
                        isAdminReply = false,
                        text = clean,
                        reopenIfResolved = existing.statusEnum == SupportStatus.RESOLVED,
                    )
                    res.onSuccess { onDone(true) }
                        .onFailure { err ->
                            onNotify(err.localizedMessage ?: "تعذر إرسال الرسالة.")
                            onDone(false)
                        }
                } else {
                    val res = supportRepository.createTicketWithTranscript(
                        userId = currentUserId,
                        userName = currentUserName,
                        userEmail = currentUserEmail,
                        subject = clean.take(60),
                        category = SupportCategory.OTHER,
                        aiSummary = "",
                        transcriptMessages = listOf("USER" to clean),
                    )
                    res.onSuccess { id ->
                        observeUserConversationMessages(id)
                        onDone(true)
                    }.onFailure { err ->
                        onNotify(err.localizedMessage ?: "تعذر إرسال الرسالة.")
                        onDone(false)
                    }
                }
            } finally {
                _sendingDirect.value = false
            }
        }
    }

    fun sendTicketReply(
        ticket: SupportTicket,
        text: String,
        asAdmin: Boolean,
        onDone: (Boolean) -> Unit = {},
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val res = supportRepository.sendMessage(
                ticketId = ticket.id,
                senderId = currentUserId,
                senderName = if (asAdmin) "فريق الدعم الفني" else currentUserName,
                isAdminReply = asAdmin,
                text = clean,
                reopenIfResolved = !asAdmin && ticket.statusEnum == SupportStatus.RESOLVED,
            )
            res.onSuccess { onDone(true) }
                .onFailure { err ->
                    onNotify(err.localizedMessage ?: "تعذر إرسال الرسالة.")
                    onDone(false)
                }
        }
    }

    fun updateTicketStatus(ticketId: String, status: SupportStatus) {
        val label = when (status) {
            SupportStatus.OPEN -> "جديدة"
            SupportStatus.IN_PROGRESS -> "جارية"
            SupportStatus.RESOLVED -> "مكتملة"
        }
        viewModelScope.launch {
            supportRepository.updateTicketStatus(ticketId, status)
                .onSuccess { onNotify("تم تغيير حالة المحادثة إلى «$label».") }
                .onFailure { err -> onNotify(err.localizedMessage ?: "تعذر تحديث الحالة.") }
        }
    }

    fun deleteTicket(ticketId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            supportRepository.deleteTicket(ticketId)
                .onSuccess {
                    onNotify("تم حذف المحادثة.")
                    if (activeAdminTicketId == ticketId) openTicket("", asAdmin = true)
                    onDeleted()
                }
                .onFailure { err -> onNotify(err.localizedMessage ?: "تعذر حذف المحادثة.") }
        }
    }

    fun reloadTickets() {
        observeMyTickets()
        if (currentIsAdmin) observeAllTickets()
    }
}
