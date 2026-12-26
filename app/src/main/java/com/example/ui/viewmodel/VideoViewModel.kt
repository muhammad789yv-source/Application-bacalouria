package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FileBlobRepository
import com.example.data.StudyVideo
import com.example.data.BookCoverCatalog
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import com.example.data.VideoAdminApi
import com.example.data.VideoCourseRepository
import com.example.data.VideoUnit
import com.example.utils.CoverImageEncoder
import com.example.data.UiState
import com.example.data.VideoRepository
import com.example.data.YouTubeUrlHelper
import com.example.utils.SafeUrl
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class VideoViewModel(
    private val repository: VideoRepository,
    val blobRepository: FileBlobRepository,
    private val currentUserId: String,
    private val onNotify: (String) -> Unit,
) : ViewModel() {

    private val _videosState = MutableStateFlow<UiState<List<StudyVideo>>>(UiState.Loading)
    val videosState: StateFlow<UiState<List<StudyVideo>>> = _videosState.asStateFlow()

    private val _isUploading = MutableStateFlow(false)
    val isUploading: StateFlow<Boolean> = _isUploading.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val _uploadStatusLabel = MutableStateFlow("")
    val uploadStatusLabel: StateFlow<String> = _uploadStatusLabel.asStateFlow()

    private var currentIsAdmin = false
    private var observeJob: Job? = null

    // أغلفة الكتالوج (cu) للفيديوهات اللي جوه books — بتتقرأ من السيرفر وبتتحدّث لوحدها.
    private val _catalogCovers = MutableStateFlow<Map<String, String>>(emptyMap())
    val catalogCovers: StateFlow<Map<String, String>> = _catalogCovers.asStateFlow()

    private val _units = MutableStateFlow<List<VideoUnit>>(emptyList())
    val units: StateFlow<List<VideoUnit>> = _units.asStateFlow()
    private var unitsJob: Job? = null

    init {
        startObserving(isAdmin = false)
        refreshCatalogCovers()
        observeUnits()
    }

    private fun observeUnits() {
        unitsJob?.cancel()
        unitsJob = viewModelScope.launch {
            runCatching {
                VideoCourseRepository.create(Firebase.firestore).observeUnits().collect { list -> _units.value = list }
            }
        }
    }

    fun refreshCatalogCovers() {
        viewModelScope.launch {
            val covers = BookCoverCatalog.covers()
            if (covers.isNotEmpty()) _catalogCovers.value = covers
        }
    }

    fun updateAdminStatus(isAdmin: Boolean) {
        if (isAdmin != currentIsAdmin) {
            currentIsAdmin = isAdmin
            startObserving(isAdmin)
        }
    }

    fun retryVideos() {
        startObserving(currentIsAdmin)
        refreshCatalogCovers()
    }

    private fun startObserving(isAdmin: Boolean) {
        observeJob?.cancel()
        _videosState.value = UiState.Loading
        observeJob = viewModelScope.launch {
            repository.observeVideos(isAdmin = isAdmin, currentUserId = currentUserId)
                .catch { e ->
                    _videosState.value = UiState.Error(
                        e.localizedMessage ?: "تعذر تحميل قائمة الفيديوهات حالياً.",
                    )
                }
                .collect { list ->
                    _videosState.value = UiState.Success(list)
                }
        }
    }

    fun addYouTubeOrDirectVideo(
        title: String,
        subject: String,
        grade: String,
        term: String,
        description: String,
        sourceType: String,
        rawUrl: String,
        durationLabel: String,
        createdByName: String,
        onComplete: (Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            val cleaned = rawUrl.trim()
            if (sourceType == "YOUTUBE") {
                val ytId = YouTubeUrlHelper.extractVideoId(cleaned)
                if (ytId.isNullOrBlank()) {
                    onNotify("رابط يوتيوب غير صالح. تأكد من نسخ الرابط كامل مثل youtube.com/watch?v=...")
                    onComplete(false)
                    return@launch
                }
                _isUploading.value = true
                _uploadStatusLabel.value = "جاري حفظ الفيديو..."
                val result = repository.createOrUpdateVideo(
                    title = title,
                    subject = subject,
                    grade = grade,
                    term = term,
                    description = description,
                    sourceType = "YOUTUBE",
                    videoUrl = YouTubeUrlHelper.watchUrl(ytId),
                    videoBlobId = null,
                    youtubeId = ytId,
                    thumbnailUrl = YouTubeUrlHelper.thumbnailUrl(ytId),
                    fileSizeLabel = null,
                    durationLabel = durationLabel,
                    published = true,
                    createdByName = createdByName,
                )
                _isUploading.value = false
                _uploadStatusLabel.value = ""
                result.onSuccess {
                    onNotify("تم إضافة فيديو يوتيوب بنجاح.")
                    onComplete(true)
                }.onFailure { err ->
                    onNotify(err.localizedMessage ?: "تعذر حفظ الفيديو.")
                    onComplete(false)
                }
            } else {
                if (!SafeUrl.isSafeHttpUrl(cleaned)) {
                    onNotify("يرجى إدخال رابط فيديو مباشر يبدأ بـ https:// أو http://")
                    onComplete(false)
                    return@launch
                }
                _isUploading.value = true
                _uploadStatusLabel.value = "جاري حفظ رابط الفيديو..."
                val result = repository.createOrUpdateVideo(
                    title = title,
                    subject = subject,
                    grade = grade,
                    term = term,
                    description = description,
                    sourceType = "DIRECT_URL",
                    videoUrl = cleaned,
                    videoBlobId = null,
                    youtubeId = null,
                    thumbnailUrl = null,
                    fileSizeLabel = null,
                    durationLabel = durationLabel,
                    published = true,
                    createdByName = createdByName,
                )
                _isUploading.value = false
                _uploadStatusLabel.value = ""
                result.onSuccess {
                    onNotify("تم إضافة رابط الفيديو بنجاح.")
                    onComplete(true)
                }.onFailure { err ->
                    onNotify(err.localizedMessage ?: "تعذر حفظ الفيديو.")
                    onComplete(false)
                }
            }
        }
    }

    fun uploadLocalVideo(
        context: Context,
        uri: Uri,
        displayName: String,
        mimeType: String,
        title: String,
        subject: String,
        grade: String,
        term: String,
        description: String,
        durationLabel: String,
        createdByName: String,
        onComplete: (Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            _isUploading.value = true
            _uploadProgress.value = 0f
            _uploadStatusLabel.value = "جاري تجهيز ورفع الفيديو..."

            val uploadResult = blobRepository.uploadUri(
                context = context,
                uri = uri,
                kind = "VIDEO",
                displayName = displayName,
                mime = mimeType.ifBlank { "video/mp4" },
                onProgress = { done, total ->
                    if (total > 0) {
                        _uploadProgress.value = done.toFloat() / total.toFloat()
                        _uploadStatusLabel.value = "جاري رفع الفيديو... ($done / $total)"
                    }
                },
            )

            uploadResult.onFailure { err ->
                _isUploading.value = false
                _uploadProgress.value = null
                _uploadStatusLabel.value = ""
                onNotify(err.localizedMessage ?: "فشل رفع الفيديو. تأكد أن الحجم أقل من 50 ميجابايت أو استخدم رابط يوتيوب.")
                onComplete(false)
                return@launch
            }

            val blob = uploadResult.getOrNull()!!
            _uploadStatusLabel.value = "جاري حفظ بيانات الفيديو..."
            val saveResult = repository.createOrUpdateVideo(
                title = title,
                subject = subject,
                grade = grade,
                term = term,
                description = description,
                sourceType = "UPLOADED",
                videoUrl = "",
                videoBlobId = blob.blobId,
                youtubeId = null,
                thumbnailUrl = null,
                fileSizeLabel = FileBlobRepository.formatBytes(blob.sizeBytes),
                durationLabel = durationLabel,
                published = true,
                createdByName = createdByName,
            )

            _isUploading.value = false
            _uploadProgress.value = null
            _uploadStatusLabel.value = ""

            saveResult.onSuccess {
                onNotify("تم رفع الفيديو ومشاركته مع الطلاب بنجاح.")
                onComplete(true)
            }.onFailure { err ->
                runCatching { blobRepository.deleteBlob(blob.blobId) }
                onNotify(err.localizedMessage ?: "تم رفع الملف لكن تعذر حفظ بيانات الفيديو.")
                onComplete(false)
            }
        }
    }

    /**
     * تعديل بيانات فيديو موجود (الاسم/الرابط/الغلاف) عن طريق VideoAdminApi،
     * فالكتابة كلها في ملف واحد لو السيرفر اتغيّر بعدين.
     */
    fun updateVideoDetails(
        video: StudyVideo,
        edit: VideoAdminApi.VideoEdit,
        cover: CoverImageEncoder.EncodedCover? = null,
        removeCover: Boolean = false,
        onComplete: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        viewModelScope.launch {
            // الغلاف الأول: لو رفعه فشل، بنقول للمستخدم ومش بنحفظ باقي التعديلات نص-نص.
            if (cover != null) {
                VideoAdminApi.uploadCover(repository, video.id, cover)
                    .onFailure { error ->
                        onComplete(false, error.localizedMessage ?: "تعذر رفع الغلاف، جرّب تاني.")
                        return@launch
                    }
            } else if (removeCover) {
                VideoAdminApi.clearCover(repository, video.id)
            }
            VideoAdminApi.updateVideo(repository, video, edit)
                .onSuccess { result -> onComplete(true, result.note) }
                .onFailure { error ->
                    onComplete(false, error.localizedMessage ?: "تعذر حفظ التعديلات، جرّب تاني.")
                }
        }
    }

    fun toggleLike(video: StudyVideo) {
        val liked = currentUserId in video.likedBy
        viewModelScope.launch {
            repository.toggleLike(video.id, liked).onFailure { err ->
                onNotify(err.localizedMessage ?: "تعذر تحديث الإعجاب.")
            }
        }
    }

    fun recordView(videoId: String) {
        if (videoId.isBlank()) return
        viewModelScope.launch {
            repository.incrementViews(videoId)
        }
    }

    fun togglePublished(video: StudyVideo) {
        viewModelScope.launch {
            repository.togglePublished(video.id, !video.published)
                .onSuccess {
                    onNotify(if (!video.published) "تم إظهار الفيديو للطلاب." else "تم إخفاء الفيديو مؤقتاً.")
                }
                .onFailure { err ->
                    onNotify(err.localizedMessage ?: "تعذر تحديث حالة الفيديو.")
                }
        }
    }

    fun deleteVideo(video: StudyVideo) {
        viewModelScope.launch {
            repository.deleteVideo(video.id, video.videoBlobId, blobRepository)
                .onSuccess {
                    onNotify("تم حذف الفيديو بنجاح.")
                }
                .onFailure { err ->
                    onNotify(err.localizedMessage ?: "تعذر حذف الفيديو.")
                }
        }
    }
}
