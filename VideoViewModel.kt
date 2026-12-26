package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FileBlobRepository
import com.example.data.StudyVideo
import com.example.data.BookCoverCatalog
import com.example.data.VideoCourse
import com.example.data.CourseRepository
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

    /** رسالة مفهومة للطالب بدل نص الخطأ الإنجليزي من السيرفر. */
    private fun userMessage(error: Throwable, fallback: String): String {
        val raw = error.localizedMessage.orEmpty()
        return when {
            raw.contains("PERMISSION_DENIED", true) ||
                raw.contains("Missing or insufficient permissions", true) ->
                "مش مسموح بالحفظ على السيرفر. قواعد Firestore محتاجة تتحدّث."
            raw.contains("UNAVAILABLE", true) ||
                raw.contains("network", true) ||
                raw.contains("timeout", true) ->
                "النت مش شغال دلوقتي. اتأكد و جرّب تاني."
            raw.isBlank() -> fallback
            else -> raw
        }
    }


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

    private val courseRepository: CourseRepository by lazy { CourseRepository.create(Firebase.firestore) }
    private val _courses = MutableStateFlow<List<VideoCourse>>(emptyList())
    val courses: StateFlow<List<VideoCourse>> = _courses.asStateFlow()
    private var coursesJob: Job? = null

    private val _units = MutableStateFlow<List<VideoUnit>>(emptyList())
    val units: StateFlow<List<VideoUnit>> = _units.asStateFlow()
    private var unitsJob: Job? = null

    init {
        startObserving(isAdmin = false)
        refreshCatalogCovers()
        observeUnits()
        observeCourses()
    }

    private fun observeCourses() {
        coursesJob?.cancel()
        coursesJob = viewModelScope.launch {
            runCatching {
                courseRepository.observeCourses().collect { list -> _courses.value = list }
            }
        }
    }

    // ---------- الكورسات (اسم وغلاف مستقل لكل كورس) ----------

    fun addCourse(
        title: String,
        subject: String,
        coverData: String? = null,
        description: String? = null,
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) {
            onNotify("اكتب اسم الكورس الأول.")
            return
        }
        viewModelScope.launch {
            val nextOrder = (_courses.value.maxOfOrNull { it.order } ?: -1) + 1
            courseRepository.createCourse(
                clean,
                subject,
                nextOrder,
                coverData = coverData,
                description = description,
            )
                .onSuccess { onNotify("اتعمل كورس «$clean».") }
                .onFailure { onNotify(userMessage(it, "تعذر إنشاء الكورس.")) }
        }
    }

    fun renameCourse(course: VideoCourse, title: String, description: String? = null) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            courseRepository.updateCourse(course.id, title = clean, description = description)
                .onFailure { onNotify(userMessage(it, "تعذر تعديل الكورس.")) }
        }
    }

    fun setCourseCover(course: VideoCourse, coverData: String?) {
        viewModelScope.launch {
            courseRepository.updateCourse(course.id, coverData = coverData.orEmpty())
                .onSuccess { onNotify("اتغيّر غلاف الكورس.") }
                .onFailure { onNotify(userMessage(it, "تعذر تغيير الغلاف.")) }
        }
    }

    fun moveCourse(course: VideoCourse, up: Boolean) {
        val ordered = _courses.value.sortedWith(compareBy({ it.order }, { it.title }))
        val index = ordered.indexOfFirst { it.id == course.id }
        val target = if (up) index - 1 else index + 1
        if (index < 0 || target !in ordered.indices) return
        val reordered = ordered.toMutableList().apply { add(target, removeAt(index)) }
        viewModelScope.launch { courseRepository.applyCourseOrder(reordered) }
    }

    fun deleteCourse(course: VideoCourse) {
        viewModelScope.launch {
            // وحدات الكورس بتفك الارتباط بدل ما تضيع، ودروسها تفضل زي ما هي.
            _units.value.filter { it.courseId == course.id }.forEach { unit ->
                courseRepositoryRunner.setUnitCourse(unit.id, "")
            }
            courseRepository.deleteCourse(course.id)
                .onSuccess { onNotify("اتحذف الكورس، ووحداته اتفصلت عنه.") }
                .onFailure { onNotify(userMessage(it, "تعذر حذف الكورس.")) }
        }
    }

    /** إضافة وحدة جوه كورس معيّن. */
    fun addUnitToCourse(course: VideoCourse, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) {
            onNotify("اكتب اسم الوحدة الأول.")
            return
        }
        viewModelScope.launch {
            val nextOrder = (_units.value.filter { it.courseId == course.id }.maxOfOrNull { it.order } ?: -1) + 1
            courseRepositoryRunner.createUnit(course.subject, clean, nextOrder, courseId = course.id)
                .onSuccess { onNotify("اتضافت الوحدة «$clean».") }
                .onFailure { onNotify(userMessage(it, "تعذر إضافة الوحدة.")) }
        }
    }

    /**
     * تحويل الوحدات القديمة (اللي كانت مربوطة بالمادة) لكورس افتراضي بنفس اسم المادة.
     * بتتنفّذ مرة واحدة عمليًا: لو فيه كورس للمادة خلاص بنستخدمه، وإلا بنعمل واحد.
     */
    fun ensureDefaultCourses() {
        viewModelScope.launch {
            val orphanUnits = _units.value.filter { it.courseId.isBlank() }
            if (orphanUnits.isEmpty()) return@launch
            orphanUnits.groupBy { it.subject.ifBlank { "عام" } }.forEach { (subject, units) ->
                val existing = _courses.value.firstOrNull { it.subject == subject }
                val courseId = existing?.id ?: runCatching {
                    courseRepository.createCourse(
                        title = subject,
                        subject = subject,
                        order = (_courses.value.maxOfOrNull { it.order } ?: -1) + 1,
                    ).getOrNull()
                }.getOrNull() ?: return@forEach
                units.forEachIndexed { index, unit ->
                    courseRepositoryRunner.setUnitCourse(unit.id, courseId, index)
                }
            }
        }
    }

    private fun observeUnits() {
        unitsJob?.cancel()
        unitsJob = viewModelScope.launch {
            runCatching {
                courseRepositoryRunner.observeUnits().collect { list -> _units.value = list }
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

    // ---------- إدارة الوحدات والدروس (لوحة التحكم) ----------

    private val courseRepositoryRunner: VideoCourseRepository by lazy {
        VideoCourseRepository.create(Firebase.firestore)
    }

    private fun currentVideos(): List<StudyVideo> =
        (_videosState.value as? UiState.Success)?.data.orEmpty()

    fun addUnit(subject: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) {
            onNotify("اكتب اسم الوحدة الأول.")
            return
        }
        viewModelScope.launch {
            val nextOrder = (_units.value.filter { it.subject == subject }.maxOfOrNull { it.order } ?: -1) + 1
            courseRepositoryRunner.createUnit(subject, clean, nextOrder)
                .onSuccess { onNotify("اتضافت الوحدة «$clean».") }
                .onFailure { onNotify(userMessage(it, "تعذر إضافة الوحدة.")) }
        }
    }

    fun renameUnit(unit: VideoUnit, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            courseRepositoryRunner.updateUnit(unit.id, title = clean)
                .onSuccess { onNotify("اتغيّر اسم الوحدة.") }
                .onFailure { onNotify(userMessage(it, "تعذر تعديل الوحدة.")) }
        }
    }

    fun deleteUnit(unit: VideoUnit) {
        viewModelScope.launch {
            // دروس الوحدة بترجع «من غير وحدة» بدل ما تضيع.
            currentVideos().filter { it.unitId == unit.id }.forEachIndexed { index, video ->
                repository.setLessonPlacement(video.id, null, index)
            }
            courseRepositoryRunner.deleteUnit(unit.id)
                .onSuccess { onNotify("اتحذفت الوحدة، ودروسها رجعت لقايمة «من غير وحدة».") }
                .onFailure { onNotify(userMessage(it, "تعذر حذف الوحدة.")) }
        }
    }

    /** ترتيب الوحدات: بيبدّل مكان الوحدة مع اللي قبلها/بعدها جوه نفس المادة. */
    fun moveUnit(unit: VideoUnit, up: Boolean) {
        val siblings = _units.value.filter { it.subject == unit.subject }.sortedBy { it.order }
        val index = siblings.indexOfFirst { it.id == unit.id }
        val target = if (up) index - 1 else index + 1
        if (index < 0 || target !in siblings.indices) return
        val reordered = siblings.toMutableList().apply {
            val item = removeAt(index)
            add(target, item)
        }
        viewModelScope.launch {
            courseRepositoryRunner.applyUnitOrder(reordered)
                .onFailure { onNotify(userMessage(it, "تعذر ترتيب الوحدات.")) }
        }
    }

    /** ترتيب الدروس جوه وحدتها. */
    fun moveLesson(video: StudyVideo, up: Boolean) {
        val siblings = currentVideos()
            .filter { it.unitId.orEmpty() == video.unitId.orEmpty() }
            .sortedWith(compareBy({ it.order }, { it.title }))
        val index = siblings.indexOfFirst { it.id == video.id }
        val target = if (up) index - 1 else index + 1
        if (index < 0 || target !in siblings.indices) return
        val reordered = siblings.toMutableList().apply {
            val item = removeAt(index)
            add(target, item)
        }
        viewModelScope.launch {
            var reported = false
            reordered.forEachIndexed { position, lesson ->
                repository.setLessonPlacement(lesson.id, lesson.unitId, position)
                    .onFailure { error ->
                        if (!reported) {
                            reported = true
                            onNotify(userMessage(error, "تعذر ترتيب الدروس."))
                        }
                    }
            }
        }
    }

    /** نقل درس لوحدة تانية (أو لوحدة فاضية = من غير وحدة). */
    fun moveLessonToUnit(video: StudyVideo, targetUnitId: String?) {
        val nextOrder = currentVideos()
            .count { it.unitId.orEmpty() == targetUnitId.orEmpty() }
        viewModelScope.launch {
            repository.setLessonPlacement(video.id, targetUnitId, nextOrder)
                .onSuccess { onNotify("اتنقل الدرس.") }
                .onFailure { onNotify(userMessage(it, "تعذر نقل الدرس.")) }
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
