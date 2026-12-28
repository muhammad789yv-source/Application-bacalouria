package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AnnouncementCategory
import com.example.data.AnnouncementComment
import com.example.data.AnnouncementPost
import com.example.data.AnnouncementReaction
import com.example.data.AnnouncementsRepository
import com.example.data.AnnouncementsSeenStore
import com.example.data.MediaAttachment
import com.example.data.UiState
import com.example.data.UserRole
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class AnnouncementsViewModel(
    private val repository: AnnouncementsRepository,
    private val onNotify: (String) -> Unit,
) : ViewModel() {

    private val _postsState = MutableStateFlow<UiState<List<AnnouncementPost>>>(UiState.Loading)
    val postsState: StateFlow<UiState<List<AnnouncementPost>>> = _postsState.asStateFlow()

    private val _commentsState = MutableStateFlow<UiState<List<AnnouncementComment>>>(UiState.Success(emptyList()))
    val commentsState: StateFlow<UiState<List<AnnouncementComment>>> = _commentsState.asStateFlow()

    private val _selectedPostId = MutableStateFlow<String?>(null)
    val selectedPostId: StateFlow<String?> = _selectedPostId.asStateFlow()

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    private var postsJob: Job? = null
    private var commentsJob: Job? = null
    private var lastSeenMs: Long = 0L

    fun start(context: Context) {
        lastSeenMs = AnnouncementsSeenStore.getLastSeenMs(context)
        if (postsJob?.isActive == true) return
        postsJob = viewModelScope.launch {
            _postsState.value = UiState.Loading
            repository.observePosts()
                .catch { err ->
                    _postsState.value = UiState.Error(err.localizedMessage ?: "تعذر تحميل قناة الإعلامات.")
                }
                .collect { list ->
                    _postsState.value = UiState.Success(list)
                    recomputeUnread(list)
                }
        }
    }

    fun retry(context: Context) {
        postsJob?.cancel()
        postsJob = null
        start(context)
    }

    fun markAllSeen(context: Context) {
        val latestMs = (_postsState.value as? UiState.Success)?.data
            ?.maxOfOrNull { it.createdAt?.toDate()?.time ?: 0L } ?: 0L
        AnnouncementsSeenStore.markSeenNow(context, latestMs)
        lastSeenMs = AnnouncementsSeenStore.getLastSeenMs(context)
        _unreadCount.value = 0
    }

    private fun recomputeUnread(posts: List<AnnouncementPost>) {
        if (lastSeenMs <= 0L) {
            _unreadCount.value = posts.size.coerceAtMost(99)
        } else {
            _unreadCount.value = posts.count { (it.createdAt?.toDate()?.time ?: 0L) > lastSeenMs }.coerceAtMost(99)
        }
    }

    fun openComments(postId: String?) {
        _selectedPostId.value = postId
        commentsJob?.cancel()
        if (postId.isNullOrBlank()) {
            _commentsState.value = UiState.Success(emptyList())
            return
        }
        commentsJob = viewModelScope.launch {
            _commentsState.value = UiState.Loading
            repository.observeComments(postId)
                .catch { err ->
                    _commentsState.value = UiState.Error(err.localizedMessage ?: "تعذر تحميل التعليقات.")
                }
                .collect { list ->
                    _commentsState.value = UiState.Success(list)
                }
        }
    }

    fun publishPost(
        authorName: String,
        authorRole: UserRole,
        category: AnnouncementCategory,
        text: String,
        attachment: MediaAttachment?,
        pinned: Boolean,
        onComplete: (Boolean) -> Unit,
    ) {
        if (_isPublishing.value) return
        val currentPosts = (_postsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _isPublishing.value = true
            val res = repository.createPost(authorName, authorRole, category, text, attachment, pinned, currentPosts)
            _isPublishing.value = false
            res.onSuccess {
                onNotify("تم نشر الإعلان في قناة الإعلامات الموثقة ✅")
                onComplete(true)
            }.onFailure { err ->
                onNotify(err.localizedMessage ?: "تعذر نشر الإعلان.")
                onComplete(false)
            }
        }
    }

    fun updatePost(postId: String, text: String, category: AnnouncementCategory, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            repository.updatePost(postId, text, category)
                .onSuccess {
                    onNotify("تم تعديل المنشور.")
                    onComplete(true)
                }
                .onFailure { err ->
                    onNotify(err.localizedMessage ?: "تعذر تعديل المنشور.")
                    onComplete(false)
                }
        }
    }

    fun togglePinned(post: AnnouncementPost) {
        val currentPosts = (_postsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            repository.togglePinned(post, currentPosts)
                .onSuccess {
                    onNotify(if (!post.pinned) "تم تثبيت الرسالة أعلى القناة 📌" else "تم إلغاء التثبيت.")
                }
                .onFailure { err ->
                    onNotify(err.localizedMessage ?: "تعذر تغيير حالة التثبيت.")
                }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deletePost(postId)
                .onSuccess {
                    if (_selectedPostId.value == postId) openComments(null)
                    onNotify("تم حذف المنشور من القناة.")
                }
                .onFailure { err ->
                    onNotify(err.localizedMessage ?: "تعذر حذف المنشور.")
                }
        }
    }

    fun toggleReaction(post: AnnouncementPost, reaction: AnnouncementReaction) {
        viewModelScope.launch {
            repository.toggleReaction(post, reaction)
                .onFailure { err ->
                    onNotify(err.localizedMessage ?: "تعذر تسجيل التفاعل.")
                }
        }
    }

    fun addComment(
        postId: String,
        authorName: String,
        authorTrack: String,
        authorRole: UserRole,
        text: String,
        onComplete: (Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            repository.addComment(postId, authorName, authorTrack, authorRole, text)
                .onSuccess { onComplete(true) }
                .onFailure { err ->
                    onNotify(err.localizedMessage ?: "تعذر إرسال التعليق.")
                    onComplete(false)
                }
        }
    }

    fun deleteComment(postId: String, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(postId, commentId)
                .onSuccess { onNotify("تم حذف التعليق.") }
                .onFailure { err -> onNotify(err.localizedMessage ?: "تعذر حذف التعليق.") }
        }
    }
}
