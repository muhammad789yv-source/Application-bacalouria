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
            text = "أهلاً بك في الدعم الفني الذكي! اشرح لي مشكلتك وسأساعدك فوراً، ويمكنك في أي وقت التحويل لفريق الدعم البشري.",
        )
    }

    private val _aiMessages = MutableStateFlow(listOf(WELCOME_MSG))
    val aiMessages: StateFlow<List<SupportAiChatItem>> = _aiMessages.asStateFlow()

    private val _aiStreaming = MutableStateFlow(false)
    val aiStreaming: StateFlow<Boolean> = _aiStreaming.asStateFlow()

    private val _escalating = MutableStateFlow(false)
    val escalating: StateFlow<Boolean> = _escalating.asStateFlow()

    private val _myTickets = MutableStateFlow<List<SupportTicket>>(emptyList())
    val myTickets: StateFlow<List<SupportTicket>> = _myTickets.asStateFlow()

    private val _allTickets = MutableStateFlow<List<SupportTicket>>(emptyList())
    val allTickets: StateFlow<List<SupportTicket>> = _allTickets.asStateFlow()

    private val _ticketsError = MutableStateFlow<String?>(null)
    val ticketsError: StateFlow<String?> = _ticketsError.asStateFlow()

    private val _selectedTicketMessages = MutableStateFlow<List<SupportMessage>>(emptyList())
    val selectedTicketMessages: StateFlow<List<SupportMessage>> = _selectedTicketMessages.asStateFlow()

    private var myTicketsJob: Job? = null
    private var allTicketsJob: Job? = null
    private var messagesJob: Job? = null
    private var streamJob: Job? = null
    private var activeTicketId: String = ""
    private var currentIsAdmin = false

    val openAdminTicketsCount: Int
        get() = _allTickets.value.count { it.statusEnum != SupportStatus.RESOLVED || it.unreadByAdmin }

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
            return
        }
        myTicketsJob = viewModelScope.launch {
            supportRepository.observeMyTickets(currentUserId)
                .catch { err -> _ticketsError.value = err.localizedMessage ?: "تعذر تحميل التذاكر." }
                .collect { list ->
                    _myTickets.value = list
                    _ticketsError.value = null
                }
        }
    }

    private fun observeAllTickets() {
        allTicketsJob?.cancel()
        allTicketsJob = viewModelScope.launch {
            supportRepository.observeAllTickets()
                .catch { err -> _ticketsError.value = err.localizedMessage ?: "تعذر تحميل تذاكر الدعم." }
                .collect { list ->
                    _allTickets.value = list
                    _ticketsError.value = null
                }
        }
    }

    fun openTicket(ticketId: String, asAdmin: Boolean) {
        if (ticketId.isBlank()) {
            activeTicketId = ""
            messagesJob?.cancel()
            _selectedTicketMessages.value = emptyList()
            return
        }
        activeTicketId = ticketId
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            supportRepository.observeMessages(ticketId)
                .catch { err -> onNotify(err.localizedMessage ?: "تعذر تحميل رسائل التذكرة.") }
                .collect { msgs -> _selectedTicketMessages.value = msgs }
        }
        viewModelScope.launch {
            supportRepository.markRead(ticketId, asAdmin = asAdmin)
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
        _aiMessages.value = listOf(WELCOME_MSG)
    }

    fun escalateToHuman(
        subject: String,
        category: SupportCategory,
        extraNote: String = "",
        onCreated: (String) -> Unit,
    ) {
        if (_escalating.value) return
        if (currentUserId.isBlank()) {
            onNotify("سجّل دخولك بحساب جوجل أولاً لفتح تذكرة دعم بشري.")
            return
        }
        _escalating.value = true
        viewModelScope.launch {
            try {
                val transcript = buildList {
                    _aiMessages.value
                        .filter { it.id != "welcome" && it.text.isNotBlank() && !it.isError }
                        .forEach { item ->
                            add((if (item.fromUser) "USER" else "AI") to item.text)
                        }
                    if (extraNote.isNotBlank()) {
                        add("USER" to extraNote.trim())
                    }
                }
                val summary = if (transcript.isNotEmpty()) {
                    aiRepository.summarizeSupportConversation(transcript)
                } else {
                    subject.trim()
                }
                val finalSubject = subject.trim().ifBlank {
                    transcript.firstOrNull { it.first == "USER" }?.second?.take(70) ?: "طلب دعم فني"
                }
                val res = supportRepository.createTicketWithTranscript(
                    userId = currentUserId,
                    userName = currentUserName,
                    userEmail = currentUserEmail,
                    subject = finalSubject,
                    category = category,
                    aiSummary = summary,
                    transcriptMessages = transcript.ifEmpty { listOf("USER" to finalSubject) },
                )
                res.onSuccess { ticketId ->
                    onNotify("تم تحويل محادثتك للدعم البشري بنجاح! سنتابع معك هنا.")
                    onCreated(ticketId)
                }.onFailure { err ->
                    onNotify(err.localizedMessage ?: "تعذر إرسال التذكرة. حاول مرة أخرى.")
                }
            } finally {
                _escalating.value = false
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
        viewModelScope.launch {
            supportRepository.updateTicketStatus(ticketId, status)
                .onSuccess { onNotify("تم تغيير حالة التذكرة إلى «${status.labelAr}».") }
                .onFailure { err -> onNotify(err.localizedMessage ?: "تعذر تحديث الحالة.") }
        }
    }

    fun deleteTicket(ticketId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            supportRepository.deleteTicket(ticketId)
                .onSuccess {
                    onNotify("تم حذف التذكرة.")
                    if (activeTicketId == ticketId) openTicket("", asAdmin = true)
                    onDeleted()
                }
                .onFailure { err -> onNotify(err.localizedMessage ?: "تعذر حذف التذكرة.") }
        }
    }

    fun reloadTickets() {
        observeMyTickets()
        if (currentIsAdmin) observeAllTickets()
    }
}
