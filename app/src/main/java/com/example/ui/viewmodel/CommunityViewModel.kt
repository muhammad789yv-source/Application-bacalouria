package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CommunityRepository
import com.example.data.ForumPost
import com.example.data.ForumReply
import com.example.data.ForumReport
import com.example.data.GroupChatMessage
import com.example.data.MediaAttachment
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
class CommunityViewModel(
    private val repository: CommunityRepository,
    val currentUserId: String,
    private val onNotify: (String) -> Unit,
) : ViewModel() {

    private val _activeRoomId = MutableStateFlow("general")
    val activeRoomId: StateFlow<String> = _activeRoomId.asStateFlow()

    private val _selectedPostId = MutableStateFlow<String?>(null)
    val selectedPostId: StateFlow<String?> = _selectedPostId.asStateFlow()

    private val _isAdminAccess = MutableStateFlow(false)
    private val _chatRetryNonce = MutableStateFlow(0)
    private val _postsRetryNonce = MutableStateFlow(0)
    private val _repliesRetryNonce = MutableStateFlow(0)

    fun setAdminAccess(isAdmin: Boolean) {
        _isAdminAccess.value = isAdmin
    }

    fun selectRoom(roomId: String) {
        _activeRoomId.value = roomId
    }

    fun selectPost(postId: String?) {
        _selectedPostId.value = postId
    }

    fun retryChat() {
        _chatRetryNonce.value += 1
    }

    fun retryPosts() {
        _postsRetryNonce.value += 1
    }

    fun retryReplies() {
        _repliesRetryNonce.value += 1
    }

    private fun Throwable.unwrapFirestoreOrRethrow(): Throwable {
        val firestoreError = generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && this is CancellationException) throw this
        return firestoreError ?: this
    }

    val chatMessagesState: StateFlow<UiState<List<GroupChatMessage>>> =
        combine(_activeRoomId, _chatRetryNonce) { roomId, _ -> roomId }
            .flatMapLatest { roomId ->
                repository.observeChatMessages(currentUserId, roomId)
                    .map<List<GroupChatMessage>, UiState<List<GroupChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = error.unwrapFirestoreOrRethrow()
                        Log.w(TAG, "Error observing chat messages", root)
                        emit(UiState.Error(friendlyArabicFirestoreError(root)))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val forumPostsState: StateFlow<UiState<List<ForumPost>>> =
        _postsRetryNonce
            .flatMapLatest {
                repository.observeForumPosts(currentUserId)
                    .map<List<ForumPost>, UiState<List<ForumPost>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = error.unwrapFirestoreOrRethrow()
                        Log.w(TAG, "Error observing forum posts", root)
                        emit(UiState.Error(friendlyArabicFirestoreError(root)))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeRepliesState: StateFlow<UiState<List<ForumReply>>> =
        combine(_selectedPostId, _repliesRetryNonce) { postId, _ -> postId }
            .flatMapLatest { postId ->
                if (postId.isNullOrBlank()) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeForumReplies(currentUserId, postId)
                        .map<List<ForumReply>, UiState<List<ForumReply>>> { UiState.Success(it) }
                        .catch { error ->
                            val root = error.unwrapFirestoreOrRethrow()
                            Log.w(TAG, "Error observing replies", root)
                            emit(UiState.Error(friendlyArabicFirestoreError(root)))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val reportsState: StateFlow<UiState<List<ForumReport>>> =
        _isAdminAccess
            .flatMapLatest { admin ->
                if (admin) {
                    repository.observeReports(currentUserId)
                } else {
                    flowOf(emptyList())
                }
            }
            .map<List<ForumReport>, UiState<List<ForumReport>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.unwrapFirestoreOrRethrow()
                Log.w(TAG, "Error observing reports", root)
                emit(UiState.Error(friendlyArabicFirestoreError(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private fun runMutation(successMessage: String? = null, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            block()
                .onSuccess { if (successMessage != null) onNotify(successMessage) }
                .onFailure { err ->
                    onNotify(
                        err.localizedMessage?.takeIf { it.isNotBlank() && !it.contains("PERMISSION") }
                            ?: friendlyArabicFirestoreError(err),
                    )
                }
        }
    }

    fun sendChatMessage(
        roomId: String,
        authorName: String,
        authorTrack: String,
        authorRole: UserRole,
        text: String,
        replyTo: GroupChatMessage? = null,
        attachment: MediaAttachment? = null,
    ) {
        runMutation {
            repository.sendChatMessage(roomId, authorName, authorTrack, authorRole, text, replyTo, attachment)
        }
    }

    fun toggleChatLike(message: GroupChatMessage) {
        val liked = currentUserId in message.likedBy
        runMutation {
            repository.toggleChatMessageLike(message.id, liked)
        }
    }

    fun toggleChatPin(message: GroupChatMessage) {
        val next = !message.pinned
        runMutation(if (next) "تم تثبيت الرسالة في الغرفة" else "تم إلغاء تثبيت الرسالة") {
            repository.toggleChatMessagePin(message.id, next)
        }
    }

    fun deleteChatMessage(messageId: String, attachmentBlobId: String? = null) {
        runMutation("تم حذف الرسالة") {
            repository.deleteChatMessage(messageId, attachmentBlobId)
        }
    }

    fun deleteChatMessagesBatch(messages: List<GroupChatMessage>) {
        if (messages.isEmpty()) return
        viewModelScope.launch {
            repository.deleteChatMessagesBatch(messages)
                .onSuccess { count -> onNotify("تم حذف $count رسالة بنجاح") }
                .onFailure { err ->
                    onNotify(
                        err.localizedMessage?.takeIf { it.isNotBlank() && !it.contains("PERMISSION") }
                            ?: friendlyArabicFirestoreError(err),
                    )
                }
        }
    }

    fun createForumPost(
        authorName: String,
        authorTrack: String,
        authorRole: UserRole,
        subject: String,
        title: String,
        body: String,
        attachment: MediaAttachment? = null,
    ) {
        runMutation("تم نشر سؤالك في منتدى الطلاب!") {
            repository.createForumPost(authorName, authorTrack, authorRole, subject, title, body, attachment)
        }
    }

    fun togglePostUpvote(post: ForumPost) {
        val upvoted = currentUserId in post.upvotedBy
        runMutation {
            repository.toggleForumPostUpvote(post.id, upvoted)
        }
    }

    fun togglePostSolved(post: ForumPost) {
        val next = !post.solved
        runMutation(if (next) "تم تحديد السؤال كمُجاب بنجاح" else "أُعيد فتح السؤال") {
            repository.toggleForumPostSolved(post.id, next)
        }
    }

    fun togglePostPinned(post: ForumPost) {
        val next = !post.pinned
        runMutation(if (next) "تم تثبيت المنشور في أعلى المنتدى" else "تم إلغاء تثبيت المنشور") {
            repository.toggleForumPostPinned(post.id, next)
        }
    }

    fun updateForumPost(postId: String, subject: String, title: String, body: String) {
        runMutation("تم تحديث المنشور بنجاح") {
            repository.updateForumPost(postId, subject, title, body)
        }
    }

    fun deleteForumPost(postId: String, attachmentBlobId: String? = null) {
        if (_selectedPostId.value == postId) {
            _selectedPostId.value = null
        }
        runMutation("تم حذف المنشور") {
            repository.deleteForumPost(postId, attachmentBlobId)
        }
    }

    fun addForumReply(
        postId: String,
        authorName: String,
        authorTrack: String,
        authorRole: UserRole,
        text: String,
        attachment: MediaAttachment? = null,
    ) {
        runMutation("تم نشر ردك بنجاح") {
            repository.addForumReply(postId, authorName, authorTrack, authorRole, text, attachment)
        }
    }

    fun deleteForumReply(postId: String, replyId: String, attachmentBlobId: String? = null) {
        runMutation("تم حذف الرد") {
            repository.deleteForumReply(postId, replyId, attachmentBlobId)
        }
    }

    fun submitReport(
        reporterName: String,
        targetType: String,
        targetId: String,
        parentPostId: String?,
        targetAuthorId: String,
        targetAuthorName: String,
        targetSnippet: String,
        reason: String,
    ) {
        runMutation("تم إرسال البلاغ للإدارة للمراجعة") {
            repository.submitReport(
                reporterName = reporterName,
                targetType = targetType,
                targetId = targetId,
                parentPostId = parentPostId,
                targetAuthorId = targetAuthorId,
                targetAuthorName = targetAuthorName,
                targetSnippet = targetSnippet,
                reason = reason,
            )
        }
    }

    fun updateReportStatus(reportId: String, status: String) {
        val msg = when (status) {
            "RESOLVED" -> "تم حل البلاغ"
            "DISMISSED" -> "تم تجاهل البلاغ"
            else -> "تم تحديث حالة البلاغ"
        }
        runMutation(msg) {
            repository.updateReportStatus(reportId, status)
        }
    }

    fun deleteReport(reportId: String) {
        runMutation("تم حذف البلاغ") {
            repository.deleteReport(reportId)
        }
    }

    private companion object {
        const val TAG = "CommunityViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
