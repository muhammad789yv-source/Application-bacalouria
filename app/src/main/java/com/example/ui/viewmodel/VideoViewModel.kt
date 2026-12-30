package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FileBlobRepository
import com.example.data.StudyVideo
import com.example.data.BookCoverCatalog
import com.example.data.CourseAttachment
import com.example.data.CourseAccessCode
import com.example.data.CourseCodeRepository
import com.example.data.CourseCoupon
import com.example.data.CourseCouponRepository
import com.example.data.CourseManualGrant
import com.example.data.TelegramVideoHelper
import com.example.data.VideoCourse
import com.example.data.CourseRepository
import java.util.UUID
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.example.data.VideoAdminApi
import com.example.data.VideoCourseRepository
import com.example.data.VideoUnit
import com.example.utils.CoverImageEncoder
import com.example.data.UiState
import com.example.data.VideoRepository
import com.example.data.YouTubeUrlHelper
import com.example.utils.SafeUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class VideoViewModel(
    private val repository: VideoRepository,
    val blobRepository: FileBlobRepository,
    private val currentUserId: String,
    private val onNotify: (String) -> Unit,
    /**
     * نفس قاعدة Firestore اللي باقي التطبيق بيستخدمها (قاعدة بالاسم من
     * firebase_applet_config، مش (default)). الكورسات والوحدات كانت بتتكتب على
     * القاعدة الافتراضية اللي مش موجودة أصلًا في المشروع، فكانت كل عملية بتفضل
     * معلّقة لحد الـtimeout.
     */
    private val db: FirebaseFirestore,
) : ViewModel() {

    /**
     * آخر رسالة اتعرضت. الشيتات اللي بتفتح فوق الشاشة (Dialog) بتغطي الـsnackbar،
     * فبنعرض الرسالة جوه الشيت نفسه من الحالة دي عشان الأدمن يشوف سبب الفشل فورًا.
     */
    private val _lastMessage = MutableStateFlow<String?>(null)
    val lastMessage: StateFlow<String?> = _lastMessage.asStateFlow()

    private fun notify(text: String) {
        _lastMessage.value = text
        onNotify(text)
    }

    /**
     * أي عملية كتابة لازم يكون لها نهاية: نجاح، خطأ، أو مهلة.
     */
    private suspend fun <T> guarded(scope: String, block: suspend () -> Result<T>): Result<T> =
        try {
            withTimeout(45_000) { block() }
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("$scope: تأخر السيرفر في الرد (DEADLINE_EXCEEDED) — الاتصال بطيء أو السيرفر مشغول، جرّب تاني."))
        }

    /** رسالة مفهومة للطالب بدل نص الخطأ الإنجليزي من السيرفر. */
    private fun userMessage(error: Throwable, fallback: String, scope: String = ""): String {
        val rootFs = generateSequence(error) { it.cause }
            .firstOrNull { it is com.google.firebase.firestore.FirebaseFirestoreException }
            as? com.google.firebase.firestore.FirebaseFirestoreException
        val raw = (rootFs?.message ?: error.localizedMessage).orEmpty()
        val code = rootFs?.code?.name
            ?: Regex("^([A-Z_]{3,})").find(raw)?.groupValues?.getOrNull(1)
        val label = if (scope.isBlank()) "" else "$scope: "
        return when {
            code == "UNAUTHENTICATED" ->
                label + "انتهت جلسة الدخول — سجّل دخولك بحساب جوجل تاني."
            code == "PERMISSION_DENIED" || raw.contains("Missing or insufficient permissions", true) ->
                label + "السيرفر رفض الحفظ (PERMISSION_DENIED) — اتأكد من صلاحية حسابك وصحة البيانات والروابط."
            code == "INVALID_ARGUMENT" ->
                label + "البيانات مرفوضة (INVALID_ARGUMENT) — غالبًا حجم الصورة/الغلاف أكبر من المسموح أو فيه حقل مش صحيح."
            code == "DEADLINE_EXCEEDED" || raw.contains("DEADLINE_EXCEEDED", true) || raw.contains("timeout", true) ->
                label + "السيرفر اتأخر في الرد (انتهت المهلة) — جرّب تاني بعد لحظة."
            code == "UNAVAILABLE" ->
                label + "تعذّر الوصول للسيرفر دلوقتي (UNAVAILABLE) — اتأكد من النت وحاول تاني."
            code == "RESOURCE_EXHAUSTED" ->
                label + "حد الاستخدام المؤقت اتعدّى — جرّب بعد شوية."
            code == "NOT_FOUND" -> label + "الحاجة دي مش موجودة على السيرفر (NOT_FOUND)."
            code == "ALREADY_EXISTS" -> label + "الحاجة دي موجودة بالفعل (ALREADY_EXISTS)."
            code == "FAILED_PRECONDITION" ->
                label + "السيرفر رافض العملية دلوقتي (FAILED_PRECONDITION) — جرّب تاني."
            raw.any { it in '\u0600'..'\u06FF' } -> label + raw
            raw.isNotBlank() -> label + "$fallback (${code ?: "ERROR"})"
            else -> label + fallback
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

    private val courseRepository: CourseRepository by lazy { CourseRepository.create(db) }
    private val _courses = MutableStateFlow<List<VideoCourse>>(emptyList())
    val courses: StateFlow<List<VideoCourse>> = _courses.asStateFlow()
    private var coursesJob: Job? = null

    private val _units = MutableStateFlow<List<VideoUnit>>(emptyList())
    val units: StateFlow<List<VideoUnit>> = _units.asStateFlow()
    private var unitsJob: Job? = null

    /** لو قايمة الكورسات/الوحدات فشلت في التحميل بنعرض السبب بدل ما تفضل فاضية في صمت. */
    private val _coursesError = MutableStateFlow<String?>(null)
    val coursesError: StateFlow<String?> = _coursesError.asStateFlow()
    private val _unitsError = MutableStateFlow<String?>(null)
    val unitsError: StateFlow<String?> = _unitsError.asStateFlow()

    private val courseCodeRepository: CourseCodeRepository by lazy { CourseCodeRepository.create(db) }
    private val _enrolledCourseIds = MutableStateFlow<Set<String>>(emptySet())
    val enrolledCourseIds: StateFlow<Set<String>> = _enrolledCourseIds.asStateFlow()
    private var enrollmentsJob: Job? = null

    private val _selectedCourseCodes = MutableStateFlow<List<CourseAccessCode>>(emptyList())
    val selectedCourseCodes: StateFlow<List<CourseAccessCode>> = _selectedCourseCodes.asStateFlow()
    private var codesJob: Job? = null
    private var observedCodesCourseId: String = ""

    private val _codesError = MutableStateFlow<String?>(null)
    val codesError: StateFlow<String?> = _codesError.asStateFlow()

    private val couponRepository: CourseCouponRepository by lazy { CourseCouponRepository.create(db) }
    private val _allCoupons = MutableStateFlow<List<CourseCoupon>>(emptyList())
    val allCoupons: StateFlow<List<CourseCoupon>> = _allCoupons.asStateFlow()
    private val _couponsError = MutableStateFlow<String?>(null)
    val couponsError: StateFlow<String?> = _couponsError.asStateFlow()
    private var couponsJob: Job? = null

    private val _selectedCourseGrants = MutableStateFlow<List<CourseManualGrant>>(emptyList())
    val selectedCourseGrants: StateFlow<List<CourseManualGrant>> = _selectedCourseGrants.asStateFlow()
    private val _grantsError = MutableStateFlow<String?>(null)
    val grantsError: StateFlow<String?> = _grantsError.asStateFlow()
    private var grantsJob: Job? = null
    private var observedGrantsCourseId: String = ""

    init {
        startObserving(isAdmin = false)
        refreshCatalogCovers()
        observeUnits()
        observeCourses()
        observeEnrollments()
    }

    private fun observeEnrollments() {
        enrollmentsJob?.cancel()
        if (currentUserId.isBlank()) {
            _enrolledCourseIds.value = emptySet()
            return
        }
        enrollmentsJob = viewModelScope.launch {
            courseCodeRepository.observeUserEnrollments(currentUserId)
                .catch { /* keep existing set cleanly on transient error */ }
                .collect { ids -> _enrolledCourseIds.value = ids }
        }
    }

    fun observeCodesForCourse(courseId: String) {
        if (!currentIsAdmin || courseId.isBlank()) {
            codesJob?.cancel()
            observedCodesCourseId = ""
            _selectedCourseCodes.value = emptyList()
            _codesError.value = null
            return
        }
        if (observedCodesCourseId == courseId && codesJob?.isActive == true) return
        observedCodesCourseId = courseId
        codesJob?.cancel()
        _codesError.value = null
        codesJob = viewModelScope.launch {
            courseCodeRepository.observeCodesForCourse(courseId)
                .catch { err -> _codesError.value = userMessage(err, "تعذر تحميل الأكواد.", "أكواد") }
                .collect { list ->
                    _selectedCourseCodes.value = list
                    _codesError.value = null
                }
        }
    }

    fun generateCourseCodes(
        courseId: String,
        count: Int,
        maxUsesPerCode: Int = 1,
        note: String = "",
        customCode: String = "",
        onResult: (Result<List<String>>) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = guarded("أكواد") {
                courseCodeRepository.generateCodes(courseId, count, maxUsesPerCode, note, customCode)
            }
            result
                .onSuccess { created ->
                    notify("تم توليد ${created.size} كود تفعيل بنجاح.")
                }
                .onFailure { err ->
                    notify(userMessage(err, "تعذر توليد الأكواد.", "أكواد"))
                }
            onResult(result)
        }
    }

    fun toggleCourseCodeActive(code: CourseAccessCode) {
        viewModelScope.launch {
            guarded("أكواد") { courseCodeRepository.toggleCodeActive(code.code, !code.active) }
                .onSuccess {
                    notify(if (!code.active) "تم تفعيل الكود ${code.code}." else "تم إيقاف الكود ${code.code}.")
                }
                .onFailure { notify(userMessage(it, "تعذر تحديث حالة الكود.", "أكواد")) }
        }
    }

    fun deleteCourseCode(code: CourseAccessCode) {
        viewModelScope.launch {
            guarded("أكواد") { courseCodeRepository.deleteCode(code.code) }
                .onSuccess { notify("تم حذف الكود ${code.code}.") }
                .onFailure { notify(userMessage(it, "تعذر حذف الكود.", "أكواد")) }
        }
    }

    fun redeemCourseCode(
        courseId: String,
        rawCode: String,
        onComplete: (Boolean, String?) -> Unit,
    ) {
        viewModelScope.launch {
            val res = guarded("تفعيل") {
                courseCodeRepository.redeemCode(currentUserId, courseId, rawCode)
            }
            res.onSuccess {
                _enrolledCourseIds.value = _enrolledCourseIds.value + courseId
                notify("تم تفعيل الكورس بنجاح! استمتع بالمشاهدة.")
                onComplete(true, null)
            }.onFailure { err ->
                val msg = userMessage(err, "تعذر تفعيل الكود.", "تفعيل")
                onComplete(false, msg)
            }
        }
    }

    // ---------- كوبونات الخصم ----------

    fun observeAllCoupons() {
        if (!currentIsAdmin) {
            couponsJob?.cancel()
            _allCoupons.value = emptyList()
            _couponsError.value = null
            return
        }
        if (couponsJob?.isActive == true) return
        _couponsError.value = null
        couponsJob = viewModelScope.launch {
            couponRepository.observeAllCoupons()
                .catch { err -> _couponsError.value = userMessage(err, "تعذر تحميل الكوبونات.", "كوبون") }
                .collect { list ->
                    _allCoupons.value = list
                    _couponsError.value = null
                }
        }
    }

    fun createCoupon(
        customCode: String,
        courseId: String,
        discountType: String,
        discountValue: Int,
        maxUses: Int,
        note: String = "",
    ) {
        viewModelScope.launch {
            guarded("كوبون") {
                couponRepository.createCoupon(customCode, courseId, discountType, discountValue, maxUses, note)
            }.onSuccess { created ->
                notify("تم إنشاء كوبون الخصم ${created.code} (${created.discountLabel()}) بنجاح.")
            }.onFailure { err ->
                notify(userMessage(err, "تعذر إنشاء الكوبون.", "كوبون"))
            }
        }
    }

    fun toggleCouponActive(coupon: CourseCoupon) {
        viewModelScope.launch {
            guarded("كوبون") { couponRepository.toggleCouponActive(coupon.code, !coupon.active) }
                .onSuccess {
                    notify(if (!coupon.active) "تم تفعيل الكوبون ${coupon.code}." else "تم إيقاف الكوبون ${coupon.code}.")
                }
                .onFailure { notify(userMessage(it, "تعذر تحديث الكوبون.", "كوبون")) }
        }
    }

    fun deleteCoupon(coupon: CourseCoupon) {
        viewModelScope.launch {
            guarded("كوبون") { couponRepository.deleteCoupon(coupon.code) }
                .onSuccess { notify("تم حذف الكوبون ${coupon.code}.") }
                .onFailure { notify(userMessage(it, "تعذر حذف الكوبون.", "كوبون")) }
        }
    }

    fun lookupCoupon(
        rawCode: String,
        courseId: String,
        onComplete: (CourseCoupon?, String?) -> Unit,
    ) {
        viewModelScope.launch {
            val res = guarded("كوبون") {
                couponRepository.lookupCoupon(rawCode, courseId, currentUserId)
            }
            res.onSuccess { onComplete(it, null) }
                .onFailure { err -> onComplete(null, userMessage(err, "الكوبون غير صالح.", "كوبون")) }
        }
    }

    fun redeemFreeCoupon(
        courseId: String,
        rawCode: String,
        onComplete: (Boolean, String?) -> Unit,
    ) {
        viewModelScope.launch {
            val res = guarded("كوبون") {
                couponRepository.redeemHundredPercentCoupon(currentUserId, courseId, rawCode)
            }
            res.onSuccess {
                _enrolledCourseIds.value = _enrolledCourseIds.value + courseId
                notify("تم تفعيل الكورس مجاناً بكوبون الخصم 100%! استمتع بالمشاهدة.")
                onComplete(true, null)
            }.onFailure { err ->
                onComplete(false, userMessage(err, "تعذر تفعيل الكوبون.", "كوبون"))
            }
        }
    }

    // ---------- فتح الكورس يدوياً لطالب بدون كود (للإدارة) ----------

    fun observeGrantsForCourse(courseId: String) {
        if (!currentIsAdmin || courseId.isBlank()) {
            grantsJob?.cancel()
            observedGrantsCourseId = ""
            _selectedCourseGrants.value = emptyList()
            _grantsError.value = null
            return
        }
        if (observedGrantsCourseId == courseId && grantsJob?.isActive == true) return
        observedGrantsCourseId = courseId
        grantsJob?.cancel()
        _grantsError.value = null
        grantsJob = viewModelScope.launch {
            courseCodeRepository.observeManualGrantsForCourse(courseId)
                .catch { err -> _grantsError.value = userMessage(err, "تعذر تحميل قائمة الفتح اليدوي.", "وصول") }
                .collect { list ->
                    _selectedCourseGrants.value = list
                    _grantsError.value = null
                }
        }
    }

    fun grantCourseWithoutCode(
        courseId: String,
        targetUserId: String,
        userName: String = "",
        userEmail: String = "",
        note: String = "",
    ) {
        viewModelScope.launch {
            guarded("وصول") {
                courseCodeRepository.grantCourseWithoutCode(courseId, targetUserId, userName, userEmail, note)
            }.onSuccess {
                notify("تم فتح الكورس لـ ${userName.ifBlank { userEmail.ifBlank { "الطالب" } }} بدون كود بنجاح.")
            }.onFailure { err ->
                notify(userMessage(err, "تعذر فتح الكورس للطالب.", "وصول"))
            }
        }
    }

    fun revokeManualGrant(grant: CourseManualGrant) {
        viewModelScope.launch {
            guarded("وصول") {
                courseCodeRepository.revokeManualGrant(grant.courseId, grant.userId)
            }.onSuccess {
                notify("تم إلغاء فتح الكورس عن ${grant.userName.ifBlank { grant.userEmail.ifBlank { "الطالب" } }}.")
            }.onFailure { err ->
                notify(userMessage(err, "تعذر إلغاء الوصول.", "وصول"))
            }
        }
    }

    private fun observeCourses() {
        coursesJob?.cancel()
        coursesJob = viewModelScope.launch {
            var attempt = 0
            while (isActive) {
                var failure: Throwable? = null
                try {
                    courseRepository.observeCourses().collect { list ->
                        _courses.value = list
                        _coursesError.value = null
                        attempt = 0
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    failure = e
                }
                // الـlistener وقف (صلاحيات/نت/تلاشي توكن): منسيبش القايمة فاضية للأبد،
                // نعرض الخطأ ونعيد المحاولة لوحدنا بتباعد متزايد.
                if (failure != null) {
                    _coursesError.value = userMessage(failure, "تعذر تحميل الكورسات.", "كورس")
                }
                attempt = (attempt + 1).coerceAtMost(5)
                delay(minOf(30_000L, 1_000L * (1L shl attempt)))
            }
        }
    }

    /** إعادة تحميل الكورسات والوحدات فورًا (زرار «جرّب تاني» في إدارة الكورسات). */
    fun reloadCoursesAndUnits() {
        _coursesError.value = null
        _unitsError.value = null
        observeCourses()
        observeUnits()
    }

    // ---------- الكورسات (اسم وغلاف مستقل لكل كورس) ----------

    fun addCourse(
        title: String,
        subject: String,
        coverData: String? = null,
        description: String? = null,
        teacherName: String? = null,
        teacherBio: String? = null,
        paid: Boolean = false,
        priceLabel: String = "",
        purchaseContact: String = "",
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) {
            notify("اكتب اسم الكورس الأول.")
            return
        }
        val cleanCoverData = coverData?.trim()?.takeIf { it.isNotBlank() }
        if (cleanCoverData != null && cleanCoverData.length > 500_000) {
            notify("كورس: صورة الغلاف كبيرة جداً — اختر صورة أصغر أو ضغّطها الأول.")
            return
        }
        viewModelScope.launch {
            val nextOrder = (_courses.value.maxOfOrNull { it.order } ?: -1) + 1
            val result = guarded("كورس") {
                courseRepository.createCourse(
                    clean,
                    subject,
                    nextOrder,
                    coverData = cleanCoverData,
                    description = description,
                    teacherName = teacherName,
                    teacherBio = teacherBio,
                    paid = paid,
                    priceLabel = priceLabel,
                    purchaseContact = purchaseContact,
                )
            }
            result
                .onSuccess { newId ->
                    _courses.value = (_courses.value + VideoCourse(
                        id = newId,
                        title = clean,
                        subject = subject,
                        description = description.orEmpty(),
                        coverData = cleanCoverData.orEmpty(),
                        teacherName = teacherName.orEmpty(),
                        teacherBio = teacherBio.orEmpty(),
                        order = nextOrder,
                        paid = paid,
                        priceLabel = priceLabel.trim(),
                        purchaseContact = purchaseContact.trim(),
                    )).distinctBy { it.id }.sortedWith(compareBy({ it.order }, { it.title }))
                    notify("اتعمل كورس «$clean» بنجاح.")
                }
                .onFailure { notify(userMessage(it, "تعذر إنشاء الكورس.", "كورس")) }
        }
    }

    fun renameCourse(
        course: VideoCourse,
        title: String,
        description: String? = null,
        teacherName: String? = null,
        teacherBio: String? = null,
        paid: Boolean? = null,
        priceLabel: String? = null,
        purchaseContact: String? = null,
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            courseRepository.updateCourse(
                course.id,
                title = clean,
                description = description,
                teacherName = teacherName,
                teacherBio = teacherBio,
                paid = paid,
                priceLabel = priceLabel,
                purchaseContact = purchaseContact,
            )
                .onFailure { notify(userMessage(it, "تعذر تعديل الكورس.", "كورس")) }
        }
    }

    fun updateCoursePricing(
        course: VideoCourse,
        paid: Boolean,
        priceLabel: String,
        purchaseContact: String,
    ) {
        viewModelScope.launch {
            guarded("كورس") {
                courseRepository.updateCourse(
                    course.id,
                    paid = paid,
                    priceLabel = priceLabel,
                    purchaseContact = purchaseContact,
                )
            }
                .onSuccess {
                    notify(if (paid) "تم تحويل الكورس إلى مدفوع بكود تفعيل." else "تم تحويل الكورس إلى مجاني.")
                }
                .onFailure { notify(userMessage(it, "تعذر تحديث نظام الكورس.", "كورس")) }
        }
    }

    fun setCourseSequentialLock(course: VideoCourse, locked: Boolean) {
        viewModelScope.launch {
            guarded("كورس") {
                courseRepository.updateCourse(course.id, sequentialLock = locked)
            }
                .onSuccess {
                    _courses.value = _courses.value.map {
                        if (it.id == course.id) it.copy(sequentialLock = locked) else it
                    }
                    notify(
                        if (locked) "تم تفعيل قفل الدروس بالتسلسل — الطالب لازم يسمع الدرس السابق أولاً."
                        else "تم إلغاء قفل التسلسل — جميع الدروس مفتوحة بحرية.",
                    )
                }
                .onFailure { notify(userMessage(it, "تعذر تحديث قفل الدروس.", "كورس")) }
        }
    }

    fun setCourseCover(course: VideoCourse, coverData: String?) {
        viewModelScope.launch {
            guarded("كورس") { courseRepository.updateCourse(course.id, coverData = coverData.orEmpty()) }
                .onSuccess { notify("اتغيّر غلاف الكورس.") }
                .onFailure { notify(userMessage(it, "تعذر تغيير الغلاف.", "كورس")) }
        }
    }

    fun moveCourse(course: VideoCourse, up: Boolean) {
        val ordered = _courses.value.sortedWith(compareBy({ it.order }, { it.title }))
        val index = ordered.indexOfFirst { it.id == course.id }
        val target = if (up) index - 1 else index + 1
        if (index < 0 || target !in ordered.indices) return
        val reordered = ordered.toMutableList().apply { add(target, removeAt(index)) }
        viewModelScope.launch {
            guarded("كورس") { courseRepository.applyCourseOrder(reordered) }
                .onSuccess { notify("كورس: اترتب.") }
                .onFailure { notify(userMessage(it, "تعذر ترتيب الكورسات.", "كورس")) }
        }
    }

    fun deleteCourse(course: VideoCourse) {
        viewModelScope.launch {
            // وحدات الكورس بتفك الارتباط بدل ما تضيع، ودروسها تفضل زي ما هي.
            _units.value.filter { it.courseId == course.id }.forEach { unit ->
                courseRepositoryRunner.setUnitCourse(unit.id, "")
            }
            guarded("كورس") { courseRepository.deleteCourse(course.id) }
                .onSuccess { notify("اتحذف الكورس، ووحداته اتفصلت عنه.") }
                .onFailure { notify(userMessage(it, "تعذر حذف الكورس.", "كورس")) }
        }
    }

    // ---------- ملفات وملازم وروابط الكورس ----------

    fun addCourseAttachmentUrl(course: VideoCourse, title: String, rawUrl: String) {
        val cleanTitle = title.trim()
        val url = rawUrl.trim()
        if (cleanTitle.isEmpty()) {
            notify("ملف: اكتب عنوان الملف أو الرابط الأول.")
            return
        }
        if (!SafeUrl.isSafeHttpUrl(url)) {
            notify("ملف: حط رابط صحيح يبدأ بـ https:// أو http://")
            return
        }
        viewModelScope.launch {
            val newItem = CourseAttachment(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                url = url,
                fileName = cleanTitle,
                mimeType = if (url.substringBefore('?').endsWith(".pdf", true)) "application/pdf" else "text/uri-list",
                sizeLabel = if (url.contains("youtube.com", true) || url.contains("youtu.be", true)) "رابط قناة/يوتيوب" else "رابط مباشر",
                createdAtMs = System.currentTimeMillis(),
            )
            val updated = listOf(newItem) + course.attachments
            guarded("ملف") { courseRepository.setCourseAttachments(course.id, updated) }
                .onSuccess { notify("اتضاف «$cleanTitle» جوه ملفات الكورس.") }
                .onFailure { notify(userMessage(it, "تعذر حفظ الرابط.", "ملف")) }
        }
    }

    fun uploadCourseAttachmentFile(
        context: Context,
        course: VideoCourse,
        uri: Uri,
        title: String,
        displayName: String,
        mimeType: String,
    ) {
        val cleanName = displayName.trim().ifBlank { "ملف_كورس.pdf" }
        val cleanTitle = title.trim().ifBlank { cleanName.substringBeforeLast('.').ifBlank { cleanName } }
        viewModelScope.launch {
            _isUploading.value = true
            _uploadProgress.value = 0f
            _uploadStatusLabel.value = "جاري رفع الملف للكورس..."
            val uploadResult = blobRepository.uploadUri(
                context = context,
                uri = uri,
                kind = "FILE",
                displayName = cleanName,
                mime = mimeType.ifBlank { "application/octet-stream" },
                onProgress = { done, total ->
                    if (total > 0) {
                        _uploadProgress.value = done.toFloat() / total.toFloat()
                        _uploadStatusLabel.value = "جاري رفع الملف... ($done / $total)"
                    }
                },
            )
            val blob = uploadResult.getOrNull()
            if (uploadResult.isFailure || blob == null) {
                _isUploading.value = false
                _uploadProgress.value = null
                _uploadStatusLabel.value = ""
                notify(
                    userMessage(
                        uploadResult.exceptionOrNull() ?: IllegalStateException("فشل رفع الملف."),
                        "تعذر رفع الملف. اتأكد إن الحجم أقل من 50 ميجابايت.",
                        "ملف",
                    ),
                )
                return@launch
            }
            _uploadStatusLabel.value = "جاري ربط الملف بالكورس..."
            val newItem = CourseAttachment(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                blobId = blob.blobId,
                fileName = cleanName,
                mimeType = mimeType.ifBlank { "application/octet-stream" },
                sizeLabel = FileBlobRepository.formatBytes(blob.sizeBytes),
                createdAtMs = System.currentTimeMillis(),
            )
            val updated = listOf(newItem) + course.attachments
            val saved = guarded("ملف") { courseRepository.setCourseAttachments(course.id, updated) }
            _isUploading.value = false
            _uploadProgress.value = null
            _uploadStatusLabel.value = ""
            saved
                .onSuccess { notify("تم رفع «$cleanTitle» وإضافته للكورس.") }
                .onFailure {
                    runCatching { blobRepository.deleteBlob(blob.blobId) }
                    notify(userMessage(it, "تعذر ربط الملف بالكورس.", "ملف"))
                }
        }
    }

    fun deleteCourseAttachment(course: VideoCourse, attachment: CourseAttachment) {
        viewModelScope.launch {
            val remaining = course.attachments.filterNot { it.id == attachment.id }
            guarded("ملف") { courseRepository.setCourseAttachments(course.id, remaining) }
                .onSuccess {
                    if (attachment.blobId.isNotBlank()) {
                        runCatching { blobRepository.deleteBlob(attachment.blobId) }
                    }
                    notify("اتحذف الملف من الكورس.")
                }
                .onFailure { notify(userMessage(it, "تعذر حذف الملف.", "ملف")) }
        }
    }

    // ---------- باقة كورسات بكالوريا 2027 (قنوات المدرسين الموثقة + 3 محاضرات عربية موثقة) ----------

    private data class SeedLesson(val title: String, val url: String, val duration: String)
    private data class SeedUnit(val title: String, val lessons: List<SeedLesson> = emptyList())
    private data class SeedCourse(
        val title: String,
        val subject: String,
        val teacherName: String,
        val teacherBio: String,
        val description: String,
        val units: List<SeedUnit>,
        val links: List<Pair<String, String>>,
    )

    fun importBaccalaureate2027Pack() {
        viewModelScope.launch {
            val seedCatalog = listOf(
                SeedCourse(
                    title = "اللغة العربية — بكالوريا 2027",
                    subject = "اللغة العربية",
                    teacherName = "أ/ محمد صلاح (بسطتهالك)",
                    teacherBio = "شرح مبسط للنحو والبلاغة والأدب والنصوص مع مراجعات شهرية ونصف العام.",
                    description = "كورس منظم بالكامل لمادة اللغة العربية للبكالوريا 2027 يضم محاضرات النحو والمراجعات الموثقة ورابط القناة الرسمية.",
                    units = listOf(
                        SeedUnit(
                            title = "النحو والمحاضرات التأسيسية",
                            lessons = listOf(
                                SeedLesson(
                                    title = "محاضرة ومراجعة النحو — بسطتهالك",
                                    url = "https://www.youtube.com/watch?v=H-3ragBdpAg",
                                    duration = "فيديو موثق",
                                ),
                            ),
                        ),
                        SeedUnit(
                            title = "مراجعات نصف العام والمراجعة الشهرية",
                            lessons = listOf(
                                SeedLesson(
                                    title = "مراجعة نصف العام — لغة عربية",
                                    url = "https://www.youtube.com/watch?v=HWjzFFKOWbQ",
                                    duration = "مراجعة",
                                ),
                                SeedLesson(
                                    title = "تفاصيل المراجعة الشهرية للثانوية",
                                    url = "https://www.youtube.com/watch?v=Fusb6Nz-n6M",
                                    duration = "خطة مراجعة",
                                ),
                            ),
                        ),
                        SeedUnit(title = "البلاغة والأدب والنصوص المتحررة"),
                    ),
                    links = listOf(
                        "قناة بسطتهالك — أ/ محمد صلاح (يوتيوب)" to "https://www.youtube.com/watch?v=H-3ragBdpAg",
                    ),
                ),
                SeedCourse(
                    title = "اللغة الإنجليزية — بكالوريا 2027",
                    subject = "اللغة الإنجليزية",
                    teacherName = "مستر عمرو رجب • دليلك للإنجليزي",
                    teacherBio = "تأسيس القواعد والكلمات والقطع والترجمة مع تدريبات نظام حديث.",
                    description = "مسار متكامل لمادة اللغة الإنجليزية للبكالوريا 2027 مع روابط القنوات الرسمية لأشهر المدرسين.",
                    units = listOf(
                        SeedUnit(title = "تأسيس الجرامر والمهارات"),
                        SeedUnit(title = "الوحدات الدراسية والترجمة"),
                        SeedUnit(title = "قطع الفهم والمقال (Writing)"),
                    ),
                    links = listOf(
                        "القناة الرسمية — مستر عمرو رجب" to "https://www.youtube.com/@amroragab",
                        "القناة الرسمية — دليلك للإنجليزي (عبد الرحمن حجازي)" to "https://www.youtube.com/@dalilk4english",
                    ),
                ),
                SeedCourse(
                    title = "الفيزياء — بكالوريا 2027",
                    subject = "الفيزياء",
                    teacherName = "أ/ محمد عبد المعبود • م/ محمود مجدي",
                    teacherBio = "فهم عميق للقوانين وحل أفكار المسائل والامتحانات الشاملة.",
                    description = "كورس الفيزياء للبكالوريا 2027 منظم بالوحدات مع روابط القنوات الرسمية للمدرسين لإضافة المحاضرات بسهولة.",
                    units = listOf(
                        SeedUnit(title = "الأساسيات الرياضية والتحويلات"),
                        SeedUnit(title = "الميكانيكا والحركة والقوى"),
                        SeedUnit(title = "الكهربية والمغناطيسية والحديثة"),
                    ),
                    links = listOf(
                        "القناة الرسمية — أ/ محمد عبد المعبود" to "https://www.youtube.com/@mr.abdelmaaboud",
                        "القناة الرسمية — م/ محمود مجدي (Physics Society)" to "https://www.youtube.com/@PhysicsMahmoudMagdy",
                    ),
                ),
                SeedCourse(
                    title = "الكيمياء — بكالوريا 2027",
                    subject = "الكيمياء",
                    teacherName = "م/ خالد صقر • أ/ محمد عبد الجواد",
                    teacherBio = "تبسيط المعادلات والحسابات الكيميائية والعضوية خطوة بخطوة.",
                    description = "منهج الكيمياء للبكالوريا 2027 مقسم لوحدات منظمة مع روابط القنوات الرسمية للمدرسين.",
                    units = listOf(
                        SeedUnit(title = "تأسيس الكيمياء والمعادلات"),
                        SeedUnit(title = "الحساب الكيميائي والاتزان"),
                        SeedUnit(title = "الكيمياء الكهربية والعضوية"),
                    ),
                    links = listOf(
                        "القناة الرسمية — م/ خالد صقر" to "https://www.youtube.com/@khaledsakr8181",
                        "القناة الرسمية — أ/ محمد عبد الجواد" to "https://www.youtube.com/@magfullmark",
                    ),
                ),
                SeedCourse(
                    title = "الرياضيات — بكالوريا 2027",
                    subject = "الرياضيات",
                    teacherName = "مستر لطفي زهران",
                    teacherBio = "شرح مبسط للجبر والتفاضل والتكامل وحساب المثلثات والهندسة.",
                    description = "كورس الرياضيات للبكالوريا 2027 مقسم لوحدات عملية مع رابط القناة الرسمية لإضافة الشرح.",
                    units = listOf(
                        SeedUnit(title = "الجبر وحساب المثلثات"),
                        SeedUnit(title = "التفاضل والتكامل"),
                        SeedUnit(title = "الهندسة والميكانيكا التطبيقية"),
                    ),
                    links = listOf(
                        "القناة الرسمية — مستر لطفي زهران" to "https://www.youtube.com/@-mrlotfyzahran4469",
                    ),
                ),
                SeedCourse(
                    title = "الأحياء — بكالوريا 2027",
                    subject = "الأحياء",
                    teacherName = "د/ أحمد الجوهري • د/ محمد أيمن",
                    teacherBio = "ربط المفاهيم البيولوجية بالرسومات وحل الأسئلة الفهمية والاستنتاجية.",
                    description = "كورس الأحياء للبكالوريا 2027 منظم بالوحدات مع روابط القنوات الرسمية للمدرسين.",
                    units = listOf(
                        SeedUnit(title = "الدعامة والحركة والتنسيق"),
                        SeedUnit(title = "التكاثر والمناعة"),
                        SeedUnit(title = "البيولوجيا الجزيئية (DNA / RNA)"),
                    ),
                    links = listOf(
                        "القناة الرسمية — د/ أحمد الجوهري" to "https://www.youtube.com/@Gohary",
                        "القناة الرسمية — د/ محمد أيمن" to "https://www.youtube.com/@DrMohamedAyman",
                    ),
                ),
            )

            val existingTitles = _courses.value.map { it.title.trim().lowercase() }.toSet()
            var nextOrder = (_courses.value.maxOfOrNull { it.order } ?: -1) + 1
            var createdCourses = 0
            var createdVideos = 0
            val now = System.currentTimeMillis()

            for (seed in seedCatalog) {
                if (seed.title.trim().lowercase() in existingTitles) continue
                val attachments = seed.links.mapIndexed { idx, (label, link) ->
                    CourseAttachment(
                        id = UUID.randomUUID().toString(),
                        title = label,
                        url = link,
                        fileName = label,
                        mimeType = "text/uri-list",
                        sizeLabel = "قناة رسمية",
                        createdAtMs = now - idx,
                    )
                }
                val courseRes = guarded("كورس") {
                    courseRepository.createCourse(
                        title = seed.title,
                        subject = seed.subject,
                        order = nextOrder++,
                        description = seed.description,
                        teacherName = seed.teacherName,
                        teacherBio = seed.teacherBio,
                        attachments = attachments,
                    )
                }
                val courseId = courseRes.getOrNull() ?: continue
                createdCourses++

                seed.units.forEachIndexed { uIdx, unitSeed ->
                    val unitRes = guarded("وحدة") {
                        courseRepositoryRunner.createUnit(
                            subject = seed.subject,
                            title = unitSeed.title,
                            order = uIdx,
                            courseId = courseId,
                        )
                    }
                    val unitId = unitRes.getOrNull() ?: return@forEachIndexed
                    unitSeed.lessons.forEachIndexed { lIdx, lesson ->
                        val ytId = YouTubeUrlHelper.extractVideoId(lesson.url)
                        val vRes = guarded("درس") {
                            repository.createOrUpdateVideo(
                                title = lesson.title,
                                subject = seed.subject,
                                grade = "بكالوريا 2027",
                                term = "الترم الأول",
                                description = "محاضرة موثقة ضمن كورس ${seed.title}",
                                sourceType = if (!ytId.isNullOrBlank()) "YOUTUBE" else "DIRECT_URL",
                                videoUrl = lesson.url,
                                videoBlobId = null,
                                youtubeId = ytId,
                                thumbnailUrl = ytId?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" },
                                fileSizeLabel = null,
                                durationLabel = lesson.duration,
                                published = true,
                                createdByName = seed.teacherName,
                            )
                        }
                        val vId = vRes.getOrNull()
                        if (!vId.isNullOrBlank()) {
                            repository.setLessonPlacement(vId, unitId, lIdx)
                            createdVideos++
                        }
                    }
                }
            }

            if (createdCourses == 0) {
                notify("باقة كورسات بكالوريا 2027 مضافة بالفعل.")
            } else {
                notify("تمت إضافة $createdCourses كورس بكالوريا 2027 (و$createdVideos محاضرات موثقة وروابط القنوات الرسمية).")
            }
        }
    }

    /**
     * إضافة درس جديد جوه وحدة: بيعمل الفيديو الأول (يوتيوب أو رابط مباشر)،
     * وبعدين بيربطه بالوحدة ويحطله ترتيب في آخر الوحدة.
     */
    fun addLessonToUnit(
        course: VideoCourse,
        unit: VideoUnit,
        title: String,
        rawUrl: String,
        durationLabel: String,
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2) {
            notify("درس: اكتب اسم الدرس (حرفين على الأقل).")
            return
        }
        val url = rawUrl.trim()
        if (url.isBlank()) {
            notify("درس: حط رابط الفيديو الأول.")
            return
        }
        val tgRef = TelegramVideoHelper.parse(url)
        val ytIdPreview = YouTubeUrlHelper.extractVideoId(url)
        if (tgRef == null && ytIdPreview.isNullOrBlank() && !SafeUrl.isSafeHttpUrl(url)) {
            notify("درس: حط رابط يوتيوب أو تيليجرام (عام/خاص) أو Drive أو رابط مباشر يبدأ بـ https://")
            return
        }
        viewModelScope.launch {
            val youtubeId = if (tgRef == null) YouTubeUrlHelper.extractVideoId(url) else null
            val sourceType = when {
                tgRef != null -> "TELEGRAM"
                !youtubeId.isNullOrBlank() -> "YOUTUBE"
                else -> "DIRECT_URL"
            }
            var autoThumb = youtubeId?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" }
            var autoDuration = durationLabel.trim().take(20)
            val normalizedUrl = when {
                tgRef != null -> {
                    _uploadStatusLabel.value = "جاري جلب بيانات فيديو تيليجرام..."
                    val meta = TelegramVideoHelper.fetchMeta(url).getOrNull()
                    if (meta != null) {
                        if (autoThumb.isNullOrBlank() && meta.thumbnailUrl.isNotBlank()) autoThumb = meta.thumbnailUrl
                        if (autoDuration.isBlank() && meta.durationLabel.isNotBlank()) autoDuration = meta.durationLabel
                    }
                    tgRef.normalizedUrl
                }
                !youtubeId.isNullOrBlank() -> YouTubeUrlHelper.watchUrl(youtubeId)
                else -> VideoRepository.normalizeDirectVideoUrl(url)
            }
            val created = try {
                _uploadStatusLabel.value = "جاري حفظ الدرس..."
                withTimeout(30_000) {
                    repository.createOrUpdateVideo(
                        title = cleanTitle,
                        subject = course.subject.ifBlank { "عام" },
                        grade = "تانية بكالوريا",
                        term = "الترم الأول",
                        description = if (tgRef?.isPrivate == true) "رابط قناة تيليجرام خاصة" else "",
                        sourceType = sourceType,
                        videoUrl = normalizedUrl,
                        videoBlobId = null,
                        youtubeId = youtubeId,
                        thumbnailUrl = autoThumb,
                        fileSizeLabel = null,
                        durationLabel = autoDuration,
                        published = true,
                        createdByName = course.teacherName.ifBlank { "المدرس" },
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _uploadStatusLabel.value = ""
                notify("درس: الحفظ خد وقت طويل (TIMEOUT) — اتأكد من النت و جرّب تاني.")
                return@launch
            }
            _uploadStatusLabel.value = ""
            created.onFailure {
                notify(userMessage(it, "تعذر إضافة الدرس.", "درس"))
                return@launch
            }
            val videoId = created.getOrNull()
            if (videoId.isNullOrBlank()) {
                notify("درس: السيرفر مرحّش رقم الفيديو، جرّب تاني.")
                return@launch
            }
            val order = currentVideos().count { it.unitId.orEmpty() == unit.id }
            repository.setLessonPlacement(videoId, unit.id, order)
                .onSuccess { notify("درس: اتضاف «$cleanTitle» جوه ${unit.title}.") }
                .onFailure { notify(userMessage(it, "الدرس اتعمل بس مش اتنقل للوحدة.", "درس")) }
        }
    }

    /**
     * إضافة درس جديد جوه وحدة برفع فيديو من جهاز الأدمن (حتى 50 ميجا).
     * بيمر بنفس مسار الرابط: يرفع الملف، يعمل الدرس، وبعدين يربطه بالوحدة.
     */
    fun addUploadedLessonToUnit(
        context: Context,
        course: VideoCourse,
        unit: VideoUnit,
        title: String,
        uri: Uri,
        displayName: String,
        mimeType: String,
        durationLabel: String,
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2) {
            notify("درس: اكتب اسم الدرس (حرفين على الأقل).")
            return
        }
        viewModelScope.launch {
            _isUploading.value = true
            _uploadProgress.value = 0f
            _uploadStatusLabel.value = "جاري تجهيز ورفع الفيديو..."
            val uploadResult = blobRepository.uploadUri(
                context = context,
                uri = uri,
                kind = "VIDEO",
                displayName = displayName.ifBlank { "video.mp4" },
                mime = mimeType.ifBlank { "video/mp4" },
                onProgress = { done, total ->
                    if (total > 0) {
                        _uploadProgress.value = done.toFloat() / total.toFloat()
                        _uploadStatusLabel.value = "جاري رفع الفيديو... ($done / $total)"
                    }
                },
            )
            val blob = uploadResult.getOrNull()
            if (uploadResult.isFailure || blob == null) {
                _isUploading.value = false
                _uploadProgress.value = null
                _uploadStatusLabel.value = ""
                notify(
                    userMessage(
                        uploadResult.exceptionOrNull() ?: IllegalStateException("فشل رفع الفيديو."),
                        "فشل رفع الفيديو. حد الرفع المباشر للسحابة 50 ميجا؛ للفيديوهات حتى 5 جيجا استخدم رابط Google Drive / YouTube داخل التطبيق.",
                        "درس",
                    ),
                )
                return@launch
            }
            _uploadStatusLabel.value = "جاري حفظ بيانات الفيديو..."
            val created = try {
                withTimeout(30_000) {
                    repository.createOrUpdateVideo(
                        title = cleanTitle,
                        subject = course.subject.ifBlank { "عام" },
                        grade = "تانية بكالوريا",
                        term = "الترم الأول",
                        description = "",
                        sourceType = "UPLOADED",
                        videoUrl = "",
                        videoBlobId = blob.blobId,
                        youtubeId = null,
                        thumbnailUrl = null,
                        fileSizeLabel = FileBlobRepository.formatBytes(blob.sizeBytes),
                        durationLabel = durationLabel.trim(),
                        published = true,
                        createdByName = "المدرس",
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _isUploading.value = false
                _uploadProgress.value = null
                _uploadStatusLabel.value = ""
                runCatching { blobRepository.deleteBlob(blob.blobId) }
                notify("درس: الحفظ خد وقت طويل (TIMEOUT) — اتأكد من النت و جرّب تاني.")
                return@launch
            }
            _isUploading.value = false
            _uploadProgress.value = null
            _uploadStatusLabel.value = ""
            val videoId = created.getOrNull()
            if (created.isFailure || videoId.isNullOrBlank()) {
                runCatching { blobRepository.deleteBlob(blob.blobId) }
                notify(
                    userMessage(
                        created.exceptionOrNull() ?: IllegalStateException("فشل حفظ الدرس."),
                        "تم رفع الملف لكن تعذر حفظ بيانات الفيديو.",
                        "درس",
                    ),
                )
                return@launch
            }
            val order = currentVideos().count { it.unitId.orEmpty() == unit.id }
            repository.setLessonPlacement(videoId, unit.id, order)
                .onSuccess { notify("درس: اتضاف «$cleanTitle» جوه ${unit.title}.") }
                .onFailure { notify(userMessage(it, "الفيديو اترفع بس مش اتنقل للوحدة.", "درس")) }
        }
    }

    /** إضافة وحدة جوه كورس معيّن. */
    fun addUnitToCourse(course: VideoCourse, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) {
            notify("اكتب اسم الوحدة الأول.")
            return
        }
        viewModelScope.launch {
            val nextOrder = (_units.value.filter { it.courseId == course.id }.maxOfOrNull { it.order } ?: -1) + 1
            val result = try {
                // مهلة واضحة: لو السيرفر ما ردّش، تظهر رسالة بدل ما الزرار يفضل ساكت.
                withTimeout(20_000) {
                    courseRepositoryRunner.createUnit(course.subject, clean, nextOrder, courseId = course.id)
                }
            } catch (e: TimeoutCancellationException) {
                notify("وحدة: الحفظ خد وقت طويل (TIMEOUT) — اتأكد من النت و جرّب تاني.")
                return@launch
            }
            result
                .onSuccess { newId ->
                    // تحديث فوري للقايمة: الوحدة تظهر حتى لو الـlistener اتأخر.
                    _units.value = (_units.value + VideoUnit(
                        id = newId,
                        courseId = course.id,
                        subject = course.subject,
                        title = clean,
                        order = nextOrder,
                    )).distinctBy { it.id }.sortedWith(compareBy({ it.order }, { it.title }))
                    notify("اتضافت الوحدة «$clean».")
                }
                .onFailure { notify(userMessage(it, "تعذر إضافة الوحدة.", "وحدة")) }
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
            var attempt = 0
            while (isActive) {
                var failure: Throwable? = null
                try {
                    courseRepositoryRunner.observeUnits().collect { list ->
                        _units.value = list
                        _unitsError.value = null
                        attempt = 0
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    failure = e
                }
                if (failure != null) {
                    _unitsError.value = userMessage(failure, "تعذر تحميل الوحدات.", "وحدة")
                }
                attempt = (attempt + 1).coerceAtMost(5)
                delay(minOf(30_000L, 1_000L * (1L shl attempt)))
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
            if (isAdmin) observeAllCoupons()
        }
    }

    fun retryVideos() {
        startObserving(currentIsAdmin)
        refreshCatalogCovers()
        reloadCoursesAndUnits()
    }

    private fun startObserving(isAdmin: Boolean) {
        observeJob?.cancel()
        _videosState.value = UiState.Loading
        observeJob = viewModelScope.launch {
            var attempt = 0
            var hasData = false
            while (isActive) {
                var failure: Throwable? = null
                try {
                    repository.observeVideos(isAdmin = isAdmin, currentUserId = currentUserId)
                        .collect { list ->
                            _videosState.value = UiState.Success(list)
                            hasData = true
                            attempt = 0
                        }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    failure = e
                }
                // الـlistener وقف (نت/توكن/صلاحيات): لو معندناش بيانات نعرض الخطأ،
                // وفي الحالتين نرجع نحاول لوحدنا بتباعد متزايد بدل ما الشاشة تفضل واقفة.
                if (failure != null && !hasData) {
                    _videosState.value = UiState.Error(
                        userMessage(failure, "تعذر تحميل قائمة الفيديوهات حالياً.", "درس"),
                    )
                }
                attempt = (attempt + 1).coerceAtMost(5)
                delay(minOf(30_000L, 1_000L * (1L shl attempt)))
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
            val tgRef = TelegramVideoHelper.parse(cleaned)
            if (tgRef != null) {
                _isUploading.value = true
                _uploadStatusLabel.value = "جاري جلب بيانات فيديو تيليجرام..."
                val meta = TelegramVideoHelper.fetchMeta(cleaned).getOrNull()
                val finalTitle = title.trim().ifBlank { meta?.title.orEmpty().ifBlank { "درس تيليجرام" } }
                val finalDuration = durationLabel.trim().ifBlank { meta?.durationLabel.orEmpty() }
                val result = repository.createOrUpdateVideo(
                    title = finalTitle,
                    subject = subject,
                    grade = grade,
                    term = term,
                    description = description.ifBlank { if (tgRef.isPrivate) "رابط قناة تيليجرام خاصة" else "" },
                    sourceType = "TELEGRAM",
                    videoUrl = tgRef.normalizedUrl,
                    videoBlobId = null,
                    youtubeId = null,
                    thumbnailUrl = meta?.thumbnailUrl?.takeIf { it.isNotBlank() },
                    fileSizeLabel = null,
                    durationLabel = finalDuration,
                    published = true,
                    createdByName = createdByName,
                )
                _isUploading.value = false
                _uploadStatusLabel.value = ""
                result.onSuccess {
                    notify(
                        if (tgRef.isPrivate) {
                            "تم إضافة فيديو القناة الخاصة من تيليجرام. سيعمل داخل مشغل التطبيق بعد تسجيل الدخول."
                        } else {
                            "تم إضافة فيديو تيليجرام بنجاح."
                        },
                    )
                    onComplete(true)
                }.onFailure { err ->
                    notify(userMessage(err, "تعذر حفظ فيديو تيليجرام.", "درس"))
                    onComplete(false)
                }
            } else if (sourceType == "YOUTUBE") {
                val ytId = YouTubeUrlHelper.extractVideoId(cleaned)
                if (ytId.isNullOrBlank()) {
                    notify("رابط يوتيوب غير صالح. تأكد من نسخ الرابط كامل مثل youtube.com/watch?v=...")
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
                    notify("تم إضافة فيديو يوتيوب بنجاح.")
                    onComplete(true)
                }.onFailure { err ->
                    notify(userMessage(err, "تعذر حفظ الفيديو.", "درس"))
                    onComplete(false)
                }
            } else {
                if (!SafeUrl.isSafeHttpUrl(cleaned)) {
                    notify("يرجى إدخال رابط فيديو مباشر يبدأ بـ https:// أو http://")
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
                    videoUrl = VideoRepository.normalizeDirectVideoUrl(cleaned),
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
                    notify("تم إضافة رابط الفيديو بنجاح.")
                    onComplete(true)
                }.onFailure { err ->
                    notify(userMessage(err, "تعذر حفظ الفيديو.", "درس"))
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
                notify(userMessage(err, "فشل رفع الفيديو. حد الرفع المباشر 50 ميجا؛ للفيديوهات حتى 5 جيجا استخدم رابط مباشر (Google Drive / YouTube).", "درس"))
                onComplete(false)
                return@launch
            }

            val blob = uploadResult.getOrNull() ?: run {
                _isUploading.value = false
                _uploadProgress.value = null
                _uploadStatusLabel.value = ""
                notify("تعذر قراءة بيانات الملف المرفوع. حاول مرة أخرى.")
                onComplete(false)
                return@launch
            }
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
                notify("تم رفع الفيديو ومشاركته مع الطلاب بنجاح.")
                onComplete(true)
            }.onFailure { err ->
                runCatching { blobRepository.deleteBlob(blob.blobId) }
                notify(userMessage(err, "تم رفع الملف لكن تعذر حفظ بيانات الفيديو.", "درس"))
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
            // الغلاف بيترفع الأول، لكن فشل رفعه (مثلًا السيرفر مش عارف الفيديو)
            // مش بيمنع حفظ باقي التعديلات — بنكمل ونقول للمستخدم إن الغلاف ماتحفظش.
            var coverNote: String? = null
            var effectiveEdit = edit
            if (cover != null) {
                VideoAdminApi.uploadCover(repository, video.id, cover)
                    .onSuccess { newUrl ->
                        effectiveEdit = edit.copy(thumbnailUrl = newUrl)
                    }
                    .onFailure { error ->
                        val reason = error.localizedMessage
                            ?.takeIf { it.isNotBlank() }
                            ?: "خطأ غير معروف"
                        coverNote = "الغلاف ماتحفظش ($reason)، بس باقي التعديلات اتحفظت."
                    }
            } else if (removeCover) {
                effectiveEdit = edit.copy(thumbnailUrl = null)
                VideoAdminApi.clearCover(repository, video.id)
                    .onFailure { coverNote = "الغلاف اتمسح من التطبيق، ومزامنة الموقع فشلت." }
            }
            VideoAdminApi.updateVideo(repository, video, effectiveEdit)
                .onSuccess { result ->
                    val notes = listOfNotNull(coverNote, result.note)
                    onComplete(true, notes.takeIf { it.isNotEmpty() }?.joinToString(" "))
                }
                .onFailure { error ->
                    onComplete(false, userMessage(error, "تعذر حفظ التعديلات، جرّب تاني.", "درس"))
                }
        }
    }

    // ---------- إدارة الوحدات والدروس (لوحة التحكم) ----------

    private val courseRepositoryRunner: VideoCourseRepository by lazy {
        VideoCourseRepository.create(db)
    }

    private fun currentVideos(): List<StudyVideo> =
        (_videosState.value as? UiState.Success)?.data.orEmpty()

    fun addUnit(subject: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) {
            notify("اكتب اسم الوحدة الأول.")
            return
        }
        viewModelScope.launch {
            val nextOrder = (_units.value.filter { it.subject == subject }.maxOfOrNull { it.order } ?: -1) + 1
            courseRepositoryRunner.createUnit(subject, clean, nextOrder)
                .onSuccess { notify("اتضافت الوحدة «$clean».") }
                .onFailure { notify(userMessage(it, "تعذر إضافة الوحدة.", "وحدة")) }
        }
    }

    fun renameUnit(unit: VideoUnit, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            guarded("وحدة") { courseRepositoryRunner.updateUnit(unit.id, title = clean) }
                .onSuccess { notify("اتغيّر اسم الوحدة.") }
                .onFailure { notify(userMessage(it, "تعذر تعديل الوحدة.", "وحدة")) }
        }
    }

    fun deleteUnit(unit: VideoUnit) {
        viewModelScope.launch {
            // دروس الوحدة بترجع «من غير وحدة» بدل ما تضيع.
            currentVideos().filter { it.unitId == unit.id }.forEachIndexed { index, video ->
                repository.setLessonPlacement(video.id, null, index)
            }
            guarded("وحدة") { courseRepositoryRunner.deleteUnit(unit.id) }
                .onSuccess { notify("اتحذفت الوحدة، ودروسها رجعت لقايمة «من غير وحدة».") }
                .onFailure { notify(userMessage(it, "تعذر حذف الوحدة.", "وحدة")) }
        }
    }

    /** ترتيب الوحدات: بيبدّل مكان الوحدة مع اللي قبلها/بعدها جوه نفس الكورس (أو المادة للوحدات القديمة). */
    fun moveUnit(unit: VideoUnit, up: Boolean) {
        val siblings = _units.value
            .filter {
                if (unit.courseId.isNotBlank()) it.courseId == unit.courseId
                else it.courseId.isBlank() && it.subject == unit.subject
            }
            .sortedWith(compareBy({ it.order }, { it.title }))
        val index = siblings.indexOfFirst { it.id == unit.id }
        val target = if (up) index - 1 else index + 1
        if (index < 0 || target !in siblings.indices) return
        val reordered = siblings.toMutableList().apply {
            val item = removeAt(index)
            add(target, item)
        }
        viewModelScope.launch {
            guarded("وحدة") { courseRepositoryRunner.applyUnitOrder(reordered) }
                .onSuccess { notify("تم تحديث ترتيب الوحدات.") }
                .onFailure { notify(userMessage(it, "تعذر ترتيب الوحدات.", "وحدة")) }
        }
    }

    /** ترتيب الدروس جوه وحدتها في عملية واحدة (Atomic Batch). */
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
            guarded("درس") { repository.applyLessonOrder(reordered) }
                .onSuccess { notify("تم تحديث ترتيب الدروس.") }
                .onFailure { error -> notify(userMessage(error, "تعذر ترتيب الدروس.", "درس")) }
        }
    }

    /** نقل درس لوحدة تانية (أو لوحدة فاضية = من غير وحدة). */
    fun moveLessonToUnit(video: StudyVideo, targetUnitId: String?) {
        val nextOrder = currentVideos()
            .count { it.unitId.orEmpty() == targetUnitId.orEmpty() }
        viewModelScope.launch {
            guarded("درس") { repository.setLessonPlacement(video.id, targetUnitId, nextOrder) }
                .onSuccess { notify("اتنقل الدرس.") }
                .onFailure { notify(userMessage(it, "تعذر نقل الدرس.", "درس")) }
        }
    }

    fun toggleLike(video: StudyVideo) {
        val liked = currentUserId in video.likedBy
        viewModelScope.launch {
            repository.toggleLike(video.id, liked).onFailure { err ->
                notify(userMessage(err, "تعذر تحديث الإعجاب.", "درس"))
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
                    notify(if (!video.published) "تم إظهار الفيديو للطلاب." else "تم إخفاء الفيديو مؤقتاً.")
                }
                .onFailure { err ->
                    notify(userMessage(err, "تعذر تحديث حالة الفيديو.", "درس"))
                }
        }
    }

    fun deleteVideo(video: StudyVideo) {
        viewModelScope.launch {
            repository.deleteVideo(video.id, video.videoBlobId, blobRepository)
                .onSuccess {
                    notify("تم حذف الفيديو بنجاح.")
                }
                .onFailure { err ->
                    notify(userMessage(err, "تعذر حذف الفيديو.", "درس"))
                }
        }
    }
}
