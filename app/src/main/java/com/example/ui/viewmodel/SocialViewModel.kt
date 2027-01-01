package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DirectChat
import com.example.data.DirectMessage
import com.example.data.DirectoryUser
import com.example.data.FriendCodeRecord
import com.example.data.FriendRequest
import com.example.data.MediaAttachment
import com.example.data.SocialRepository
import com.example.data.SocialSpace
import com.example.data.SpaceInvite
import com.example.data.SpaceMessage
import com.example.data.SpamBotAppeal
import com.example.data.UiState
import com.example.data.UserBlock
import com.example.data.UserRole
import com.example.data.UsernameRecord
import com.example.data.VerificationPlanOption
import com.example.data.VerificationRequest
import com.example.data.friendlyArabicFirestoreError
import com.example.utils.SoundSticker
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
    private val _isAdminAccess = MutableStateFlow(false)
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

    private val _usernameLookupState = MutableStateFlow<UiState<UsernameRecord>?>(null)
    val usernameLookupState: StateFlow<UiState<UsernameRecord>?> = _usernameLookupState.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val viewedMessageIds = mutableSetOf<String>()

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

    val blockedUsersState: StateFlow<UiState<List<UserBlock>>> =
        _retryNonce
            .flatMapLatest {
                repository.observeBlockedUsers(currentUserId)
                    .map<List<UserBlock>, UiState<List<UserBlock>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = error.unwrapFirestoreOrRethrow()
                        Log.w(TAG, "blocked users error", root)
                        emit(UiState.Error(friendlyArabicFirestoreError(root)))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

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

    /** Live active direct chat synchronized with Firestore updates (for instant delivered/read ticks). */
    val activeDirectChatLive: StateFlow<DirectChat?> =
        combine(_activeDirectChat, directChatsState) { selected, listState ->
            if (selected == null) null
            else (listState as? UiState.Success)?.data?.firstOrNull { it.id == selected.id } ?: selected
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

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

    val allSpacesAdminState: StateFlow<UiState<List<SocialSpace>>> =
        combine(_isAdminAccess, _retryNonce) { isAdmin, _ -> isAdmin }
            .flatMapLatest { isAdmin ->
                if (!isAdmin) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeAllSpacesForAdmin(currentUserId)
                        .map<List<SocialSpace>, UiState<List<SocialSpace>>> { UiState.Success(it) }
                        .catch { error ->
                            val root = error.unwrapFirestoreOrRethrow()
                            Log.w(TAG, "admin spaces error", root)
                            emit(UiState.Error(friendlyArabicFirestoreError(root)))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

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

    val myVerificationRequestsState: StateFlow<UiState<List<VerificationRequest>>> =
        _retryNonce
            .flatMapLatest {
                repository.observeMyVerificationRequests(currentUserId)
                    .map<List<VerificationRequest>, UiState<List<VerificationRequest>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = error.unwrapFirestoreOrRethrow()
                        Log.w(TAG, "my verification requests error", root)
                        emit(UiState.Error(friendlyArabicFirestoreError(root)))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    val allVerificationRequestsState: StateFlow<UiState<List<VerificationRequest>>> =
        combine(_isAdminAccess, _retryNonce) { isAdmin, _ -> isAdmin }
            .flatMapLatest { isAdmin ->
                if (!isAdmin) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeAllVerificationRequests(currentUserId)
                        .map<List<VerificationRequest>, UiState<List<VerificationRequest>>> { UiState.Success(it) }
                        .catch { error ->
                            val root = error.unwrapFirestoreOrRethrow()
                            Log.w(TAG, "all verification requests error", root)
                            emit(UiState.Error(friendlyArabicFirestoreError(root)))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    val activeSpaceAppealsState: StateFlow<UiState<List<SpamBotAppeal>>> =
        combine(_activeSpaceId, _retryNonce) { id, _ -> id }
            .flatMapLatest { spaceId ->
                if (spaceId.isNullOrBlank()) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeSpaceAppeals(currentUserId, spaceId)
                        .map<List<SpamBotAppeal>, UiState<List<SpamBotAppeal>>> { UiState.Success(it) }
                        .catch { error ->
                            val root = error.unwrapFirestoreOrRethrow()
                            Log.w(TAG, "space appeals error", root)
                            emit(UiState.Error(friendlyArabicFirestoreError(root)))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    private fun friendlyError(error: Throwable): String =
        error.localizedMessage?.takeIf { it.isNotBlank() && !it.contains("PERMISSION") }
            ?: friendlyArabicFirestoreError(error)

    fun setAdminAccess(isAdmin: Boolean) {
        _isAdminAccess.value = isAdmin
    }

    fun retryAll() {
        _retryNonce.value += 1
    }

    fun syncDirectoryProfile(displayName: String, studentTrack: String, role: UserRole) {
        viewModelScope.launch {
            repository.ensureDirectoryProfile(displayName, studentTrack, role)
                .onSuccess { _myDirectory.value = it }
        }
    }

    fun claimUsername(
        handle: String,
        displayName: String,
        studentTrack: String,
        onDone: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        viewModelScope.launch {
            _busy.value = true
            repository.claimUserUsername(handle, displayName, studentTrack)
                .onSuccess { saved ->
                    _myDirectory.value = _myDirectory.value?.copy(
                        username = saved,
                        allowSearchByUsername = true,
                    )
                    onNotify("تم تثبيت اسم المستخدم @$saved نهائياً!")
                    onDone(true, null)
                }
                .onFailure {
                    val msg = friendlyError(it)
                    onNotify(msg)
                    onDone(false, msg)
                }
            _busy.value = false
        }
    }

    fun updatePrivacy(allowSearch: Boolean, allowDm: Boolean, bio: String) {
        viewModelScope.launch {
            repository.updatePrivacySettings(allowSearch, allowDm, bio)
                .onSuccess {
                    _myDirectory.value = _myDirectory.value?.copy(
                        allowSearchByUsername = allowSearch,
                        allowDirectMessages = allowDm,
                        bio = bio.trim().take(160),
                    )
                    onNotify("تم حفظ إعدادات الخصوصية.")
                }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun lookupUsername(rawHandle: String) {
        viewModelScope.launch {
            _usernameLookupState.value = UiState.Loading
            repository.lookupUsername(rawHandle)
                .onSuccess { _usernameLookupState.value = UiState.Success(it) }
                .onFailure { _usernameLookupState.value = UiState.Error(friendlyError(it)) }
        }
    }

    fun clearUsernameLookup() {
        _usernameLookupState.value = null
    }

    fun blockUser(targetUid: String, targetName: String, targetUsername: String, targetTrack: String) {
        viewModelScope.launch {
            repository.blockUser(targetUid, targetName, targetUsername, targetTrack)
                .onSuccess { onNotify("تم حظر $targetName ولن تصلك منه رسائل أو طلبات.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun unblockUser(targetUid: String, targetName: String) {
        viewModelScope.launch {
            repository.unblockUser(targetUid)
                .onSuccess { onNotify("تم فك الحظر عن $targetName.") }
                .onFailure { onNotify(friendlyError(it)) }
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
            repository.openOrCreateDirectChat(
                myName = myName,
                myTrack = myTrack,
                otherUserId = otherUserId,
                otherName = otherName,
                otherTrack = otherTrack,
                isAdmin = _isAdminAccess.value,
            )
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
        attachment: MediaAttachment? = null,
    ) {
        val me = _myDirectory.value
        val verified = me?.isVerifiedActive() == true
        val emoji = me?.effectiveStatusEmoji.orEmpty()
        val theme = if (verified) me?.premiumTheme.orEmpty() else ""
        viewModelScope.launch {
            repository.sendDirectMessage(
                chat = chat,
                senderName = senderName,
                text = text,
                replyTo = replyTo,
                attachment = attachment,
                senderVerified = verified,
                senderEmoji = emoji,
                senderTheme = theme,
                isAdmin = _isAdminAccess.value,
            ).onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun sendDirectSticker(
        chat: DirectChat,
        senderName: String,
        sticker: SoundSticker,
        replyTo: DirectMessage? = null,
    ) {
        val me = _myDirectory.value
        val verified = me?.isVerifiedActive() == true
        val emoji = me?.effectiveStatusEmoji.orEmpty()
        val theme = if (verified) me?.premiumTheme.orEmpty() else ""
        viewModelScope.launch {
            repository.sendDirectSticker(
                chat = chat,
                senderName = senderName,
                sticker = sticker,
                replyTo = replyTo,
                senderVerified = verified,
                senderEmoji = emoji,
                senderTheme = theme,
                isAdmin = _isAdminAccess.value,
            ).onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun toggleDirectReaction(chatId: String, messageId: String, emoji: String) {
        viewModelScope.launch {
            repository.toggleDirectReaction(chatId, messageId, emoji)
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun markDirectChatDelivered(chatId: String, deliveredAtMs: Long) {
        if (chatId.isBlank() || deliveredAtMs <= 0L) return
        viewModelScope.launch {
            repository.markDirectChatDelivered(chatId, deliveredAtMs)
        }
    }

    fun markDirectChatRead(chatId: String, readAtMs: Long) {
        if (chatId.isBlank() || readAtMs <= 0L) return
        viewModelScope.launch {
            repository.markDirectChatRead(chatId, readAtMs)
        }
    }

    fun editDirectMessage(chatId: String, messageId: String, newText: String) {
        viewModelScope.launch {
            repository.editDirectMessage(chatId, messageId, newText)
                .onSuccess { onNotify("تم تعديل الرسالة.") }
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
        username: String = "",
        publicSpace: Boolean,
        onlyAdminsPost: Boolean,
        slowModeSeconds: Long = 0L,
        ownerName: String,
        onCreated: (SocialSpace) -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            repository.createSpace(
                kind = kind,
                name = name,
                description = description,
                subject = subject,
                username = username,
                publicSpace = publicSpace,
                onlyAdminsPost = onlyAdminsPost,
                slowModeSeconds = slowModeSeconds,
                ownerName = ownerName,
            )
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

    fun joinSpaceByInvite(rawInput: String, myName: String = "عضو", onJoined: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            repository.joinSpaceByInvite(rawInput, myName)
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

    fun joinPublicSpace(space: SocialSpace, myName: String = "عضو") {
        viewModelScope.launch {
            repository.joinPublicSpace(space, myName)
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
        username: String,
        onlyAdminsPost: Boolean,
        inviteEnabled: Boolean,
        publicSpace: Boolean,
        slowModeSeconds: Long,
    ) {
        viewModelScope.launch {
            repository.updateSpaceSettings(space, name, description, username, onlyAdminsPost, inviteEnabled, publicSpace, slowModeSeconds)
                .onSuccess { onNotify("تم تحديث الإعدادات بنجاح.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun promoteSpaceAdmin(space: SocialSpace, targetUid: String, targetName: String) {
        viewModelScope.launch {
            repository.promoteSpaceAdmin(space, targetUid)
                .onSuccess { onNotify("تمت ترقية $targetName إلى مشرف.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun demoteSpaceAdmin(space: SocialSpace, targetUid: String, targetName: String) {
        viewModelScope.launch {
            repository.demoteSpaceAdmin(space, targetUid)
                .onSuccess { onNotify("تمت إزالة صلاحية الإشراف من $targetName.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun kickMemberFromSpace(space: SocialSpace, targetUid: String, targetName: String) {
        viewModelScope.launch {
            repository.kickMemberFromSpace(space, targetUid)
                .onSuccess { onNotify("تم طرد $targetName.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun banMemberFromSpace(space: SocialSpace, targetUid: String, targetName: String) {
        viewModelScope.launch {
            repository.banMemberFromSpace(space, targetUid, targetName)
                .onSuccess { onNotify("تم حظر $targetName ومنعه من الانضمام.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun unbanMemberFromSpace(space: SocialSpace, targetUid: String) {
        viewModelScope.launch {
            repository.unbanMemberFromSpace(space, targetUid)
                .onSuccess { onNotify("تم فك الحظر.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun muteMemberInSpace(space: SocialSpace, targetUid: String, targetName: String) {
        viewModelScope.launch {
            repository.muteMemberInSpace(space, targetUid, targetName)
                .onSuccess { onNotify("تم قفل الإرسال عن $targetName داخل ${if (space.isChannel) "القناة" else "الجروب"}.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun unmuteMemberInSpace(space: SocialSpace, targetUid: String, targetName: String) {
        viewModelScope.launch {
            repository.unmuteMemberInSpace(space, targetUid)
                .onSuccess { onNotify("تم فتح الإرسال مجدداً لـ $targetName.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun setSpaceSuspended(spaceId: String, suspended: Boolean) {
        viewModelScope.launch {
            repository.setSpaceSuspended(spaceId, suspended)
                .onSuccess {
                    onNotify(if (suspended) "تم إيقاف القناة/الجروب مؤقتاً." else "تمت إعادة التفعيل بنجاح.")
                }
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

    fun deleteSpaceById(spaceId: String) {
        viewModelScope.launch {
            repository.deleteSpaceById(spaceId)
                .onSuccess {
                    onNotify("تم حذف المساحة نهائياً.")
                    if (_activeSpaceId.value == spaceId) _activeSpaceId.value = null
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
        attachment: MediaAttachment? = null,
    ) {
        val me = _myDirectory.value
        val isVerified = (me?.isVerifiedActive() == true) || senderRole == UserRole.OWNER
        val emoji = me?.effectiveStatusEmoji.orEmpty().ifBlank { if (senderRole == UserRole.OWNER) "👑" else "" }
        val theme = if (isVerified) me?.premiumTheme.orEmpty() else ""
        viewModelScope.launch {
            repository.sendSpaceMessage(
                space = space,
                senderName = senderName,
                senderTrack = senderTrack,
                senderRole = senderRole,
                text = text,
                replyTo = replyTo,
                attachment = attachment,
                senderVerified = isVerified,
                senderEmoji = emoji,
                senderTheme = theme,
            ).onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun sendSpacePoll(
        space: SocialSpace,
        senderName: String,
        senderTrack: String,
        senderRole: UserRole,
        question: String,
        options: List<String>,
    ) {
        viewModelScope.launch {
            repository.sendSpacePoll(space, senderName, senderTrack, senderRole, question, options)
                .onSuccess { onNotify("تم نشر التصويت.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun voteInPoll(spaceId: String, messageId: String, optionIndex: Int) {
        viewModelScope.launch {
            repository.voteInPoll(spaceId, messageId, optionIndex)
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun toggleSpaceReaction(spaceId: String, message: SpaceMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleSpaceReaction(spaceId, message, emoji)
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun editSpaceMessage(spaceId: String, messageId: String, newText: String) {
        viewModelScope.launch {
            repository.editSpaceMessage(spaceId, messageId, newText)
                .onSuccess { onNotify("تم تعديل الرسالة.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun markMessageViewed(spaceId: String, messageId: String) {
        val key = "$spaceId/$messageId"
        if (!viewedMessageIds.add(key)) return
        viewModelScope.launch {
            repository.incrementSpaceMessageView(spaceId, messageId)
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

    // --- Telegram Premium Styling, Verification Payment & Auto-Expiry ---

    fun updateMyPremiumStyle(themeKey: String, statusEmoji: String) {
        viewModelScope.launch {
            _busy.value = true
            repository.updateMyPremiumStyle(themeKey, statusEmoji)
                .onSuccess {
                    _myDirectory.value = _myDirectory.value?.copy(
                        premiumTheme = themeKey,
                        statusEmoji = statusEmoji.trim().take(16),
                    )
                    onNotify("تم تحديث مظهر صفحتك المميز والإيموجي ✨")
                }
                .onFailure { onNotify(friendlyError(it)) }
            _busy.value = false
        }
    }

    fun submitVerificationRequest(
        requesterName: String,
        targetType: String,
        targetId: String,
        targetName: String,
        plan: VerificationPlanOption,
        paymentMethod: String,
        transferReference: String,
        receiptBase64: String?,
        notes: String,
        onSubmitted: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            repository.submitVerificationRequest(
                requesterName = requesterName,
                targetType = targetType,
                targetId = targetId,
                targetName = targetName,
                plan = plan,
                paymentMethod = paymentMethod,
                transferReference = transferReference,
                receiptBase64 = receiptBase64,
                notes = notes,
            ).onSuccess {
                onNotify("تم إرسال طلب التوثيق والدفع للمراجعة بنجاح ✅")
                onSubmitted()
            }.onFailure { onNotify(friendlyError(it)) }
            _busy.value = false
        }
    }

    fun resolveVerificationRequest(request: VerificationRequest, approve: Boolean, adminNote: String = "") {
        viewModelScope.launch {
            _busy.value = true
            repository.resolveVerificationRequest(request, approve, adminNote)
                .onSuccess {
                    onNotify(if (approve) "تم قبول طلب التوثيق وتفعيله بنجاح ✨" else "تم رفض طلب التوثيق.")
                }
                .onFailure { onNotify(friendlyError(it)) }
            _busy.value = false
        }
    }

    fun grantManualVerification(targetType: String, targetId: String, durationDays: Int, planLabel: String, emoji: String = "⭐") {
        viewModelScope.launch {
            _busy.value = true
            repository.grantManualVerification(targetType, targetId, durationDays, planLabel, emoji)
                .onSuccess { onNotify("تم تفعيل/تجديد التوثيق لمدة $durationDays يوم ✨") }
                .onFailure { onNotify(friendlyError(it)) }
            _busy.value = false
        }
    }

    fun revokeVerification(targetType: String, targetId: String, suspendSpaceOnRevoke: Boolean = false) {
        viewModelScope.launch {
            _busy.value = true
            repository.revokeVerification(targetType, targetId, suspendSpaceOnRevoke)
                .onSuccess { onNotify("تم إلغاء التوثيق.") }
                .onFailure { onNotify(friendlyError(it)) }
            _busy.value = false
        }
    }

    fun enforceExpiredSpaces(spaces: List<SocialSpace>) {
        if (spaces.isEmpty()) return
        viewModelScope.launch {
            repository.enforceExpiredSpaces(spaces)
        }
    }

    // --- «بوت سبام» (Spam Bot) Actions ---

    fun submitSpamBotAppeal(space: SocialSpace, requesterName: String, appealType: String, reason: String) {
        viewModelScope.launch {
            _busy.value = true
            repository.submitSpamBotAppeal(space, requesterName, appealType, reason)
                .onSuccess { onNotify("تم إرسال طلبك إلى بوت سبام والمشرفين ✅") }
                .onFailure { onNotify(friendlyError(it)) }
            _busy.value = false
        }
    }

    fun resolveSpamBotAppeal(appeal: SpamBotAppeal, space: SocialSpace?, approve: Boolean, resolverName: String) {
        viewModelScope.launch {
            repository.resolveSpamBotAppeal(appeal, space, approve, resolverName)
                .onSuccess { onNotify(if (approve) "تم استرجاع الحساب بنجاح ✅" else "تم رفض الطلب.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun restoreAllBannedAccounts(
        space: SocialSpace,
        pendingAppeals: List<SpamBotAppeal>,
        resolverName: String,
        senderTrack: String,
        senderRole: UserRole,
    ) {
        viewModelScope.launch {
            _busy.value = true
            repository.restoreAllBannedAccounts(space, pendingAppeals, resolverName, senderTrack, senderRole)
                .onSuccess { count -> onNotify("بوت سبام: تم استرجاع $count حساب محظور ومراجعة الطلبات ✅") }
                .onFailure { onNotify(friendlyError(it)) }
            _busy.value = false
        }
    }

    fun toggleSpaceSpamBot(spaceId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleSpaceSpamBot(spaceId, enabled)
                .onSuccess { onNotify(if (enabled) "تم تفعيل بوت سبام 🤖" else "تم إيقاف بوت سبام مؤقتاً.") }
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    fun sendSpaceBotMessage(
        space: SocialSpace,
        senderName: String,
        senderTrack: String,
        senderRole: UserRole,
        botText: String,
    ) {
        viewModelScope.launch {
            repository.sendSpaceBotMessage(space, senderName, senderTrack, senderRole, botText)
                .onFailure { onNotify(friendlyError(it)) }
        }
    }

    private companion object {
        const val TAG = "SocialViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
