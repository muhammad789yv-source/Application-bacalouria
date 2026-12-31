package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DirectChat
import com.example.data.DirectMessage
import com.example.data.DirectoryUser
import com.example.data.FriendCodeRecord
import com.example.data.FriendRequest
import com.example.data.SocialRepository
import com.example.data.SocialSpace
import com.example.data.SpaceInvite
import com.example.data.SpaceMessage
import com.example.data.UiState
import com.example.data.UserRole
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
class SocialViewModel(
    private val repository: SocialRepository,
    val currentUserId: String,
    private val onNotify: (String) -> Unit,
) : ViewModel() {

    private val _retryNonce = MutableStateFlow(0)
    private val _myDirectory = MutableStateFlow<DirectoryUser?>(null)
    val myDirectory: StateFlow<DirectoryUser?> = _myDirectory.asStateFlow()

    private val _activeDirectChat = MutableStateFlow<DirectChat?>(null)
    val activeDirectChat: StateFlow<DirectChat?> = _activeDirectChat.asStateFlow()

    private val _activeSpaceId = MutableStateFlow<String?>(null)
    val activeSpaceId: StateFlow<String?> = _activeSpaceId.asStateFlow()

    private val _inviteLookupState = MutableStateFlow<UiState<SpaceInvite>?>(null)
    val inviteLookupState: StateFlow<UiState<SpaceInvite>?> = _inviteLookupState.asStateFlow()

    private val _friendLookupState = MutableStateFlow<UiState<FriendCodeRecord>?>(null)
    val friendLookupState: StateFlow<UiState<FriendCodeRecord>?> = _friendLookupState.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private fun Throwable.unwrapFirestoreOrRethrow(): Throwable {
        val firestoreError = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && this is CancellationException) throw this
        return firestoreError ?: this
    }

    val directoryState: StateFlow<UiState<List<DirectoryUser>>> =
        _retryNonce
            .flatMapLatest {
                repository.observeDirectory(currentUserId)
                    .map<List<DirectoryUser>, UiState<List<DirectoryUser>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = error.unwrapFirestoreOrRethrow()
                        Log.w(TAG, "directory error", root)
                        emit(UiState.Error(friendlyArabicFirestoreError(root)))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val friendRequestsState: StateFlow<UiState<List<FriendRequest>>> =
        _retryNonce
            .flatMapLatest {
                repository.observeFriendRequests(currentUserId)
                    .map<List<FriendRequest>, UiState<List<FriendRequest>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = error.unwrapFirestoreOrRethrow()
                        Log.w(TAG, "friend requests error", root)
                        emit(UiState.Error(friendlyArabicFirestoreError(root)))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val directChatsState: StateFlow<UiState<List<DirectChat>>> =
        _retryNonce
            .flatMapLatest {
                repository.observeDirectChats(currentUserId)
                    .map<List<DirectChat>, UiState<List<DirectChat>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = error.unwrapFirestoreOrRethrow()
                        Log.w(TAG, "direct chats error", root)
                        emit(UiState.Error(friendlyArabicFirestoreError(root)))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val mySpacesState: StateFlow<UiState<List<SocialSpace>>> =
        _retryNonce
            .flatMapLatest {
                repository.observeMySpaces(currentUserId)
                    .map<List<SocialSpace>, UiState<List<SocialSpace>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = error.unwrapFirestoreOrRethrow()
                        Log.w(TAG, "my spaces error", root)
                        emit(UiState.Error(friendlyArabicFirestoreError(root)))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val publicChannelsState: StateFlow<UiState<List<SocialSpace>>> =
        _retryNonce
            .flatMapLatest {
                repository.observePublicChannels(currentUserId)
                    .map<List<SocialSpace>, UiState<List<SocialSpace>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = error.unwrapFirestoreOrRethrow()
                        Log.w(TAG, "public channels error", root)
                        emit(UiState.Error(friendlyArabicFirestoreError(root)))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeDirectMessagesState: StateFlow<UiState<List<DirectMessage>>> =
        combine(_activeDirectChat, _retryNonce) { chat, _ -> chat?.id }
            .flatMapLatest { chatId ->
                if (chatId.isNullOrBlank()) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeDirectMessages(currentUserId, chatId)
                        .map<List<DirectMessage>, UiState<List<DirectMessage>>> { UiState.Success(it) }
                        .catch { error ->
                            val root = error.unwrapFirestoreOrRethrow()
                            Log.w(TAG, "dm messages error", root)
                            emit(UiState.Error(friendlyArabicFirestoreError(root)))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    val activeSpaceMessagesState: StateFlow<UiState<List<SpaceMessage>>> =
        combine(_activeSpaceId, _retryNonce) { id, _ -> id }
            .flatMapLatest { spaceId ->
                if (spaceId.isNullOrBlank()) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeSpaceMessages(currentUserId, spaceId)
                        .map<List<SpaceMessage>, UiState<List<SpaceMessage>>> { UiState.Success(it) }
                        .catch { error ->
                            val root = error.unwrapFirestoreOrRethrow()
                            Log.w(TAG, "space messages error", root)
                            emit(UiState.Error(friendlyArabicFirestoreError(root)))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    private fun friendlyError(error: Throwable): String =
        error.localizedMessage?.takeIf { it.isNotBlank() && !it.contains("PERMISSION") }
            ?: friendlyArabicFirestoreError(error)

    fun retryAll() {
        _retryNonce.value += 1
    }

    fun syncDirectoryProfile(displayName: String, studentTrack: String, role: UserRole) {
        viewModelScope.launch {
            repository.ensureDirectoryProfile(displayName, studentTrack, role)
                .onSuccess { _myDirectory.value = it }
        }
    }

    fun openDirectChat(chat: DirectChat?) {
        _activeDirectChat.value = chat
    }

    fun openSpace(spaceId: String?) {
        _activeSpaceId.value = spaceId
    }

    fun clearInviteLookup() {
        _inviteLookupState.value = null
    }

    fun clearFriendLookup() {
        _friendLookupState.value = null
    }

    fun lookupFriendCode(rawCode: String) {
        viewModelScope.launch {
            _friendLookupState.value = UiState.Loading
            repository.lookupUserByFriendCode(rawCode)
                .onSuccess { _friendLookupState.value = UiState.Success(it) }
                .onFailure { _friendLookupState.value = UiState.Error(friendlyError(it)) }
        }
    }

    fun sendFriendRequest(
        myName: String,
        myTrack: String,
        toUserId: String,
        toName: String,
        toTrack: String,
    ) {
        viewModelScope.launch {
            _busy.value = true
            repository.sendFriendRequest(myName, myTrack, toUserId, toName, toTrack)
                .onSuccess {
                    onNotify("تم إرسال طلب الصداقة إلى $toName!")
                    _friendLookupState.value = null
                }
                .onFailure { onNotify(friendlyError(it)) }
            _busy.value = false
        }
    }

    fun respondToFriendRequest(requestId: String, accept: Boolean) {
        viewModelScope.launch {
            repository.respondToFriendRequest(requestId, accept)
                .onSuccess {
                    onNotify(if (accept) "تم قبول طلب الصداقة 🎉" else "تم رفض طلب الصداقة")
                }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun removeFriendship(requestId: String) {
        viewModelScope.launch {
            repository.removeFriendship(requestId)
                .onSuccess { onNotify("تمت الإزالة من قائمة الأصدقاء.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun startDirectChat(
        myName: String,
        myTrack: String,
        otherUserId: String,
        otherName: String,
        otherTrack: String,
    ) {
        viewModelScope.launch {
            _busy.value = true
            repository.openOrCreateDirectChat(myName, myTrack, otherUserId, otherName, otherTrack)
                .onSuccess { chat -> _activeDirectChat.value = chat }
                .onFailure { onNotify(friendlyError(it)) }
            _busy.value = false
        }
    }

    fun sendDirectMessage(
        chat: DirectChat,
        senderName: String,
        text: String,
        replyTo: DirectMessage? = null,
    ) {
        viewModelScope.launch {
            repository.sendDirectMessage(chat, senderName, text, replyTo)
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun deleteDirectMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteDirectMessage(chatId, messageId)
                .onSuccess { onNotify("تم حذف الرسالة.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun createSpace(
        kind: String,
        name: String,
        description: String,
        subject: String,
        publicSpace: Boolean,
        onlyAdminsPost: Boolean,
        ownerName: String,
        onCreated: (SocialSpace) -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            repository.createSpace(kind, name, description, subject, publicSpace, onlyAdminsPost, ownerName)
                .onSuccess { space ->
                    val label = if (space.isChannel) "القناة" else "الجروب"
                    onNotify("تم إنشاء $label «${space.name}» بنجاح!")
                    _activeSpaceId.value = space.id
                    onCreated(space)
                }
                .onFailure { onNotify(friendlyError(it)) }
            _busy.value = false
        }
    }

    fun lookupInvite(rawInput: String) {
        viewModelScope.launch {
            _inviteLookupState.value = UiState.Loading
            repository.lookupInvite(rawInput)
                .onSuccess { _inviteLookupState.value = UiState.Success(it) }
                .onFailure { _inviteLookupState.value = UiState.Error(friendlyError(it)) }
        }
    }

    fun joinSpaceByInvite(rawInput: String, onJoined: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            repository.joinSpaceByInvite(rawInput)
                .onSuccess { space ->
                    val label = if (space.isChannel) "القناة" else "الجروب"
                    onNotify("تم الانضمام إلى $label «${space.name}»!")
                    _inviteLookupState.value = null
                    _activeSpaceId.value = space.id
                    onJoined()
                }
                .onFailure { onNotify(friendlyError(it)) }
            _busy.value = false
        }
    }

    fun joinPublicSpace(space: SocialSpace) {
        viewModelScope.launch {
            repository.joinPublicSpace(space)
                .onSuccess {
                    onNotify("تم الانضمام إلى «${space.name}»!")
                    _activeSpaceId.value = space.id
                }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun leaveSpace(space: SocialSpace) {
        viewModelScope.launch {
            repository.leaveSpace(space)
                .onSuccess {
                    onNotify("تمت المغادرة.")
                    if (_activeSpaceId.value == space.id) _activeSpaceId.value = null
                }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun updateSpaceSettings(
        space: SocialSpace,
        name: String,
        description: String,
        onlyAdminsPost: Boolean,
        inviteEnabled: Boolean,
        publicSpace: Boolean,
    ) {
        viewModelScope.launch {
            repository.updateSpaceSettings(space, name, description, onlyAdminsPost, inviteEnabled, publicSpace)
                .onSuccess { onNotify("تم تحديث الإعدادات بنجاح.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun regenerateInviteCode(space: SocialSpace, onNewCode: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.regenerateInviteCode(space)
                .onSuccess { code ->
                    onNotify("تم إنشاء رابط دعوة جديد وإلغاء الرابط السابق.")
                    onNewCode(code)
                }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun deleteSpace(space: SocialSpace) {
        viewModelScope.launch {
            repository.deleteSpace(space)
                .onSuccess {
                    onNotify("تم حذف «${space.name}».")
                    if (_activeSpaceId.value == space.id) _activeSpaceId.value = null
                }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun sendSpaceMessage(
        space: SocialSpace,
        senderName: String,
        senderTrack: String,
        senderRole: UserRole,
        text: String,
        replyTo: SpaceMessage? = null,
    ) {
        viewModelScope.launch {
            repository.sendSpaceMessage(space, senderName, senderTrack, senderRole, text, replyTo)
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun toggleSpaceMessageLike(spaceId: String, message: SpaceMessage) {
        val liked = currentUserId in message.likedBy
        viewModelScope.launch {
            repository.toggleSpaceMessageLike(spaceId, message.id, liked)
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun toggleSpaceMessagePin(spaceId: String, message: SpaceMessage) {
        viewModelScope.launch {
            repository.toggleSpaceMessagePin(spaceId, message.id, !message.pinned)
                .onSuccess { onNotify(if (!message.pinned) "تم تثبيت الرسالة." else "تم إلغاء التثبيت.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun deleteSpaceMessage(spaceId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteSpaceMessage(spaceId, messageId)
                .onSuccess { onNotify("تم حذف الرسالة.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    private companion object {
        const val TAG = "SocialViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
