package com.example.ui.screens

import android.app.DownloadManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Restore
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Size
import com.example.data.AiRepository
import com.example.data.BaccalaureateDefaults
import com.example.data.CourseAccessCode
import com.example.data.CourseAttachment
import com.example.data.Exam
import com.example.data.FileBlobRepository
import com.example.data.LastWatched
import com.example.data.LastWatchedStore
import com.example.data.LibraryDefaults
import com.example.data.StudentExamResult
import com.example.data.StudyVideo
import com.example.data.VideoCourse
import com.example.data.VideoUnit
import com.example.data.groupVideosByUnit
import com.example.utils.SafeUrl
import com.example.data.UiState
import com.example.data.YouTubeUrlHelper
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.utils.CoverImageEncoder
import com.example.utils.VideoProgressStore
import com.example.utils.VideoSubjectsStore
import com.example.data.VideoAdminApi
import com.example.ui.components.GlowingFilterChip
import com.example.ui.components.StableCoverImage
import com.example.ui.components.glowAura
import com.example.utils.VideoWatchProgress
import com.example.utils.formatVideoTime

@Composable
fun VideosScreen(
    videosState: UiState<List<StudyVideo>>,
    currentUserId: String,
    currentUserName: String,
    isAdmin: Boolean,
    isUploading: Boolean,
    uploadProgress: Float?,
    uploadStatusLabel: String,
    blobRepository: FileBlobRepository,
    onRetryVideos: () -> Unit,
    onAddYouTubeOrDirect: (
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
    ) -> Unit,
    onUploadLocalVideo: (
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
    ) -> Unit,
    onToggleLike: (StudyVideo) -> Unit,
    onRecordView: (String) -> Unit,
    onTogglePublished: (StudyVideo) -> Unit,
    onDeleteVideo: (StudyVideo) -> Unit,
    catalogCovers: Map<String, String> = emptyMap(),
    units: List<VideoUnit> = emptyList(),
    courses: List<VideoCourse> = emptyList(),
    onAddCourse: (String, String, String?, String?, String?, String?) -> Unit = { _, _, _, _, _, _ -> },
    onRenameCourse: (VideoCourse, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onDeleteCourse: (VideoCourse) -> Unit = {},
    onMoveCourse: (VideoCourse, Boolean) -> Unit = { _, _ -> },
    onSetCourseCover: (VideoCourse, String?) -> Unit = { _, _ -> },
    onAddUnitToCourse: (VideoCourse, String) -> Unit = { _, _ -> },
    onAddUnit: (subject: String, title: String) -> Unit = { _, _ -> },
    onRenameUnit: (VideoUnit, String) -> Unit = { _, _ -> },
    onDeleteUnit: (VideoUnit) -> Unit = {},
    onMoveUnit: (VideoUnit, Boolean) -> Unit = { _, _ -> },
    onMoveLesson: (StudyVideo, Boolean) -> Unit = { _, _ -> },
    onMoveLessonToUnit: (StudyVideo, String?) -> Unit = { _, _ -> },
    onAddLessonToUnit: (VideoCourse, VideoUnit, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onAddUploadedLessonToUnit: (VideoCourse, VideoUnit, String, Context, Uri, String, String, String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onAddCourseAttachmentUrl: (VideoCourse, String, String) -> Unit = { _, _, _ -> },
    onUploadCourseAttachmentFile: (Context, VideoCourse, Uri, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteCourseAttachment: (VideoCourse, CourseAttachment) -> Unit = { _, _ -> },
    onImportBac2027Pack: () -> Unit = {},
    onUpdateVideo: (
        StudyVideo,
        VideoAdminApi.VideoEdit,
        CoverImageEncoder.EncodedCover?,
        Boolean,
        (Boolean, String?) -> Unit,
    ) -> Unit = { _, _, _, _, _ -> },
    onNotify: (String) -> Unit,
    sheetMessage: String? = null,
    coursesLoadError: String? = null,
    onReloadCourses: () -> Unit = {},
    enrolledCourseIds: Set<String> = emptySet(),
    courseCodes: List<CourseAccessCode> = emptyList(),
    codesError: String? = null,
    onAddCourseWithPricing: (String, String, String?, String?, String?, String?, Boolean, String, String) -> Unit = { t, s, c, d, tn, tb, _, _, _ -> onAddCourse(t, s, c, d, tn, tb) },
    onUpdateCoursePricing: (VideoCourse, Boolean, String, String) -> Unit = { _, _, _, _ -> },
    onObserveCourseCodes: (String) -> Unit = {},
    onGenerateCourseCodes: (String, Int, Int, String, String) -> Unit = { _, _, _, _, _ -> },
    onToggleCodeActive: (CourseAccessCode) -> Unit = {},
    onDeleteCourseCode: (CourseAccessCode) -> Unit = {},
    onRedeemCourseCode: (String, String, (Boolean, String?) -> Unit) -> Unit = { _, _, cb -> cb(false, "الخدمة غير متاحة حالياً.") },
    onLookupCoupon: (String, String, (com.example.data.CourseCoupon?, String?) -> Unit) -> Unit = { _, _, cb -> cb(null, "الخدمة غير متاحة حالياً.") },
    onRedeemFreeCoupon: (String, String, (Boolean, String?) -> Unit) -> Unit = { _, _, cb -> cb(false, "الخدمة غير متاحة حالياً.") },
    onOpenSupport: () -> Unit = {},
    exams: List<Exam> = emptyList(),
    myExamResults: List<StudentExamResult> = emptyList(),
    onOpenExamsForCourse: (String) -> Unit = {},
    aiRepository: AiRepository? = null,
    onOpenAiPrompt: ((subject: String?, topic: String?, prompt: String) -> Unit)? = null,
    onSaveAiToVault: ((title: String, body: String, subject: String) -> Unit)? = null,
) {
    val context = LocalContext.current
    var lockedCoursePrompt by remember { mutableStateOf<VideoCourse?>(null) }
    val progressStore = remember(context) { VideoProgressStore.get(context) }
    val progressMap by progressStore.progressMap.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("الكل") }
    var selectedGrade by remember { mutableStateOf("الكل") }
    var selectedTerm by remember { mutableStateOf("الكل") }
    var courseFilter by remember { mutableStateOf("الكل") }
    var showFilters by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    var activeVideo by remember { mutableStateOf<StudyVideo?>(null) }
    var activePdfPreview by remember { mutableStateOf<Triple<Uri, String, String>?>(null) }
    var busyAttachmentId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteVideo by remember { mutableStateOf<StudyVideo?>(null) }
    var editingVideo by remember { mutableStateOf<StudyVideo?>(null) }
    // null = قايمة الكورسات، وإلا اسم المادة اللي فاتحة جواها الوحدات والدروس.
    var selectedCourse by remember { mutableStateOf<String?>(null) }
    var selectedCourseId by remember { mutableStateOf<String?>(null) }
    // تصميم شاشة الكورس: قسم ظاهر (المنهج / الملفات / عن الكورس) ووحدة مفتوحة.
    var courseSection by remember { mutableStateOf(0) }
    var expandedUnitKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedCourseId) {
        courseSection = 0
        expandedUnitKey = units.firstOrNull { it.courseId == selectedCourseId }?.id
    }
    // لو الوحدات لسه ما وصلتش وقت فتح الكورس، نفتح أول وحدة أول ما توصل.
    LaunchedEffect(selectedCourseId, units.size) {
        if (selectedCourseId != null && expandedUnitKey == null) {
            expandedUnitKey = units.firstOrNull { it.courseId == selectedCourseId }?.id
        }
    }
    var showUnitsAdmin by remember { mutableStateOf(false) }
    var savingEdit by remember { mutableStateOf(false) }
    // عشان القوايم تتحدّث أول ما يضيف مادة جديدة من شيت التعديل.
    var subjectsVersion by remember { mutableIntStateOf(0) }

    // آخر درس فتحه الطالب: محفوظ على مستند المستخدم في Firestore (users/{uid}).
    var lastWatched by remember { mutableStateOf<LastWatched?>(null) }
    LaunchedEffect(currentUserId) {
        lastWatched = if (currentUserId.isBlank()) null else LastWatchedStore.load(context)
    }
    // كل ما درس يتفتح بنسجّله: الفيديو + الوحدة + الكورس + التاريخ.
    LaunchedEffect(activeVideo?.id) {
        val opened = activeVideo ?: return@LaunchedEffect
        val courseId = units.firstOrNull { it.id == opened.unitId }?.courseId.orEmpty()
        val cover = opened.thumbnailUrl?.takeIf { it.startsWith("http") }.orEmpty()
        LastWatchedStore.save(context, opened, courseId, cover)
        lastWatched = LastWatched(
            videoId = opened.id,
            title = opened.title,
            unitId = opened.unitId.orEmpty(),
            courseId = courseId,
            coverUrl = cover,
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    val allSubjects = remember(subjectsVersion) { VideoSubjectsStore.subjects(context) }
    val subjectOptions = remember(subjectsVersion) { listOf("الكل") + allSubjects }
    val gradeOptions = remember { listOf("الكل") + LibraryDefaults.grades }
    val termOptions = remember { listOf("الكل") + LibraryDefaults.terms }

    val activeFilterCount = listOf(selectedGrade != "الكل", selectedTerm != "الكل").count { it }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Cinema Academy Hero Banner
            item(key = "videos_hero") {
                val allVideos = (videosState as? UiState.Success)?.data.orEmpty()
                val totalCount = allVideos.size
                val completedTotal = allVideos.count { progressMap[it.id]?.completed == true }
                val cyanOrb = Color(0xFF38BDF8)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0A1128), HeroGradientStart, HeroGradientMid, Color(0xFF0E7490)),
                            ),
                        )
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .glowAura(cyanOrb, alpha = 0.45f)
                                    .background(
                                        Brush.linearGradient(listOf(cyanOrb, Color(0xFF6366F1))),
                                        RoundedCornerShape(16.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "أكاديمية الكورسات والشروحات",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                )
                                Text(
                                    text = if (isAdmin) {
                                        "إدارة الكورسات والوحدات والدروس مع أعلى جودة بث متاحة"
                                    } else {
                                        "دروس مرتبة بالكورسات والوحدات • تشغيل بأعلى جودة متاحة"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                )
                            }
                        }

                        // Live Academy Stats Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = "${courses.size}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = "كورس",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.82f),
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = "$totalCount",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = "درس",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.82f),
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF10B981).copy(alpha = 0.24f),
                                border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.45f)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = "$completedTotal",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = "مكتمل",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD1FAE5),
                                    )
                                }
                            }
                        }

                        if (isAdmin) {
                            Surface(
                                onClick = { showUnitsAdmin = true },
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White,
                                contentColor = MaterialTheme.colorScheme.primary,
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("manage_units_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FilterList,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "إدارة الكورسات والوحدات",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Search Bar + Filter Toggle
            item(key = "videos_search") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("ابحث عن كورس أو درس أو مدرس...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "مسح البحث")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("videos_search_input"),
                    )
                    Surface(
                        onClick = { showFilters = !showFilters },
                        shape = RoundedCornerShape(18.dp),
                        color = if (showFilters || activeFilterCount > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        shadowElevation = if (showFilters || activeFilterCount > 0) 4.dp else 1.dp,
                        border = BorderStroke(
                            1.dp,
                            if (showFilters || activeFilterCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("videos_filter_toggle"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.FilterList,
                                contentDescription = "تصفية الفيديوهات",
                                tint = if (showFilters || activeFilterCount > 0) {
                                    Color.White
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            // Glowing Subject Chips (always visible)
            item(key = "videos_subject_chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(subjectOptions) { subj ->
                        val chipAccent = if (subj == "الكل") MaterialTheme.colorScheme.primary else BaccalaureateDefaults.subjectColor(subj)
                        GlowingFilterChip(
                            label = subj,
                            selected = selectedSubject == subj,
                            accent = chipAccent,
                            onClick = { selectedSubject = subj },
                            modifier = Modifier.testTag("videos_subject_chip_$subj"),
                        )
                    }
                }
            }

            // Collapsible Grade & Term Filters
            item(key = "videos_filters") {
                AnimatedVisibility(visible = showFilters) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("الصف الدراسي والترم", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                if (activeFilterCount > 0 || selectedSubject != "الكل") {
                                    TextButton(
                                        onClick = {
                                            selectedSubject = "الكل"
                                            selectedGrade = "الكل"
                                            selectedTerm = "الكل"
                                        },
                                    ) {
                                        Text("مسح الفلاتر")
                                    }
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(gradeOptions) { grade ->
                                    FilterChip(
                                        selected = selectedGrade == grade,
                                        onClick = { selectedGrade = grade },
                                        label = { Text(grade, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(termOptions) { term ->
                                    FilterChip(
                                        selected = selectedTerm == term,
                                        onClick = { selectedTerm = term },
                                        label = { Text(term) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Video Feed Content
            when (videosState) {
                is UiState.Loading -> {
                    item(key = "videos_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "جاري تحميل الفيديوهات...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "videos_error") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = videosState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    textAlign = TextAlign.Center,
                                )
                                Button(onClick = onRetryVideos) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إعادة المحاولة")
                                }
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    val filtered = videosState.data.filter { v ->
                        val q = searchQuery.trim()
                        val matchesQuery = q.isEmpty() ||
                            v.title.contains(q, ignoreCase = true) ||
                            v.subject.contains(q, ignoreCase = true) ||
                            v.description.contains(q, ignoreCase = true) ||
                            v.createdByName.contains(q, ignoreCase = true)
                        val matchesSubject = selectedSubject == "الكل" || v.subject == selectedSubject
                        val matchesGrade = selectedGrade == "الكل" ||
                            LibraryDefaults.normalizeGrade(v.grade) == LibraryDefaults.normalizeGrade(selectedGrade)
                        val matchesTerm = selectedTerm == "الكل" || v.term == selectedTerm
                        matchesQuery && matchesSubject && matchesGrade && matchesTerm
                    }

                    val continueList = if (searchQuery.isBlank() && selectedSubject == "الكل" && selectedGrade == "الكل" && selectedTerm == "الكل") {
                        videosState.data
                            .mapNotNull { v -> progressMap[v.id]?.takeIf { it.canResume }?.let { v to it } }
                            .sortedByDescending { it.second.updatedAtMs }
                            .take(6)
                    } else {
                        emptyList()
                    }
                    val resumeEntry = lastWatched?.takeIf {
                        searchQuery.isBlank() && selectedSubject == "الكل" &&
                            selectedGrade == "الكل" && selectedTerm == "الكل"
                    }
                    val resumeVideo = resumeEntry?.let { entry ->
                        videosState.data.firstOrNull { it.id == entry.videoId }
                    }
                    val openVideoSafely: (StudyVideo) -> Unit = { target ->
                        val unit = units.firstOrNull { it.id == target.unitId }
                        val owningCourse = unit?.let { u -> courses.firstOrNull { it.id == u.courseId } }
                        if (owningCourse != null && owningCourse.paid && !isAdmin && owningCourse.id !in enrolledCourseIds) {
                            lockedCoursePrompt = owningCourse
                            onNotify("هذا الكورس مدفوع — اشترك الآن لمتابعة المشاهدة.")
                        } else {
                            activeVideo = target
                        }
                    }
                    if (resumeEntry != null && resumeVideo != null) {
                        val resumeCourse = courses.firstOrNull { it.id == resumeEntry.courseId }
                        item(key = "last_watched_card") {
                            LastWatchedCard(
                                entry = resumeEntry,
                                positionMs = progressMap[resumeVideo.id]?.positionMs ?: 0L,
                                courseCoverUrl = resumeCourse?.coverUrl.orEmpty(),
                                courseCoverData = resumeCourse?.coverData.orEmpty(),
                                onOpen = { openVideoSafely(resumeVideo) },
                            )
                        }
                    }
                    if (continueList.isNotEmpty()) {
                        item(key = "videos_continue") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Restore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "متابعة المشاهدة",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(continueList, key = { "resume_${it.first.id}" }) { (vid, prog) ->
                                        val subjAccent = BaccalaureateDefaults.subjectColor(vid.subject)
                                        Surface(
                                            onClick = { openVideoSafely(vid) },
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            shadowElevation = 2.dp,
                                            border = BorderStroke(1.dp, subjAccent.copy(alpha = 0.28f)),
                                            modifier = Modifier.width(248.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .glowAura(subjAccent, alpha = 0.28f)
                                                        .background(
                                                            Brush.linearGradient(listOf(subjAccent, subjAccent.copy(alpha = 0.72f))),
                                                            RoundedCornerShape(14.dp),
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.PlayArrow,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(24.dp),
                                                    )
                                                }
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Text(
                                                        text = vid.title,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "استئناف من ${formatVideoTime(prog.positionMs)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = subjAccent,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    LinearProgressIndicator(
                                                        progress = { prog.progressFraction },
                                                        color = subjAccent,
                                                        trackColor = subjAccent.copy(alpha = 0.14f),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(5.dp)
                                                            .clip(RoundedCornerShape(999.dp)),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(44.dp),
                                    )
                                    Text(
                                        text = if (videosState.data.isEmpty()) {
                                            "لا توجد فيديوهات بعد"
                                        } else {
                                            "لا توجد نتائج مطابقة للبحث"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (isAdmin) {
                                            "ضيف الدروس من لوحة التحكم: إدارة كورسات الفيديوهات ← الكورس ← الوحدة ← ضيف درس."
                                        } else {
                                            "لسه مفيش دروس متنزلة. جرّب تحديث الصفحة بعد شوية."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else {
                        if (courses.isNotEmpty()) {
                            val activeCourse = courses.firstOrNull { it.id == selectedCourseId }
                            if (activeCourse == null) {
                                val courseUnitIds = units
                                    .filter { u -> courses.any { it.id == u.courseId } }
                                    .map { it.id }
                                    .toSet()
                                // أي فيديو مش مربوط بوحدة تابعة لكورس لازم يظهر برضه،
                                // وإلا قايمة الكورسات تخفي كل الفيديوهات القديمة أو الحرّة.
                                val unlinkedVideos = filtered.filter { v ->
                                    val unitId = v.unitId.orEmpty()
                                    unitId.isBlank() || unitId !in courseUnitIds
                                }
                                if (!coursesLoadError.isNullOrBlank()) {
                                    item(key = "courses_error_banner") {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp),
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Text(
                                                    text = coursesLoadError,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                TextButton(onClick = onReloadCourses) {
                                                    Text("إعادة المحاولة", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                                val filteredCourses = courses.filter { item ->
                                    val q = searchQuery.trim()
                                    val matchesQ = q.isEmpty() ||
                                        item.title.contains(q, ignoreCase = true) ||
                                        item.subject.contains(q, ignoreCase = true) ||
                                        item.teacherName.contains(q, ignoreCase = true)
                                    val matchesSubj = selectedSubject == "الكل" || item.subject == selectedSubject
                                    val courseUnits = units.filter { it.courseId == item.id }
                                    val courseVids = filtered.filter { v -> courseUnits.any { it.id == v.unitId } }
                                    val doneCnt = courseVids.count { progressMap[it.id]?.completed == true }
                                    val unlocked = isAdmin || !item.paid || item.id in enrolledCourseIds
                                    val isDoneCourse = courseVids.isNotEmpty() && doneCnt >= courseVids.size
                                    val matchesChip = when (courseFilter) {
                                        "مجاني" -> !item.paid
                                        "مدفوع" -> item.paid
                                        "مشترك" -> item.paid && unlocked
                                        "مكتمل" -> isDoneCourse
                                        else -> true
                                    }
                                    matchesQ && matchesSubj && matchesChip
                                }
                                item(key = "courses_header") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp)
                                                .padding(top = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(4.dp)
                                                    .height(20.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(MaterialTheme.colorScheme.primary),
                                            )
                                            Text(
                                                text = "الكورسات",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                            ) {
                                                Text(
                                                    text = if (filteredCourses.size == 1) "كورس واحد" else "${filteredCourses.size} كورس",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            items(listOf("الكل", "مجاني", "مدفوع", "مشترك", "مكتمل")) { chip ->
                                                val accentColor = when (chip) {
                                                    "مجاني" -> Color(0xFF10B981)
                                                    "مدفوع" -> Color(0xFFD97706)
                                                    "مشترك" -> Color(0xFF0EA5E9)
                                                    "مكتمل" -> Color(0xFF8B5CF6)
                                                    else -> MaterialTheme.colorScheme.primary
                                                }
                                                GlowingFilterChip(
                                                    label = chip,
                                                    selected = courseFilter == chip,
                                                    accent = accentColor,
                                                    onClick = { courseFilter = chip },
                                                    modifier = Modifier.testTag("course_filter_chip_$chip"),
                                                )
                                            }
                                        }
                                    }
                                }
                                if (filteredCourses.isEmpty()) {
                                    item(key = "courses_empty_filtered") {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 6.dp),
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(16.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Text(
                                                    text = "لا توجد كورسات مطابقة للتصفية «$courseFilter».",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                TextButton(onClick = { courseFilter = "الكل" }) {
                                                    Text("عرض الكل")
                                                }
                                            }
                                        }
                                    }
                                }
                                items(filteredCourses, key = { it.id }) { item ->
                                    val courseUnits = units.filter { it.courseId == item.id }
                                    val courseVideos = filtered.filter { v -> courseUnits.any { it.id == v.unitId } }
                                    val doneCount = courseVideos.count { progressMap[it.id]?.completed == true }
                                    val gradeLabel = courseVideos.firstOrNull { it.grade.isNotBlank() }?.grade.orEmpty()
                                    val isUnlocked = isAdmin || !item.paid || item.id in enrolledCourseIds
                                    CourseCard(
                                        subject = item.title,
                                        lessonCount = courseVideos.size,
                                        coverUrl = item.coverUrl.takeIf { it.isNotBlank() },
                                        coverData = item.coverData,
                                        coverKey = item.id,
                                        subtitle = item.subject,
                                        unitCount = courseUnits.size,
                                        teacherName = item.teacherName,
                                        completedCount = doneCount,
                                        gradeLabel = gradeLabel,
                                        attachmentCount = item.attachments.size,
                                        isPaid = item.paid,
                                        isUnlocked = isUnlocked,
                                        priceLabel = item.priceLabel,
                                        onClick = {
                                            if (isUnlocked) {
                                                selectedCourseId = item.id
                                            } else {
                                                lockedCoursePrompt = item
                                            }
                                        },
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    )
                                }
                                if (unlinkedVideos.isNotEmpty()) {
                                    item(key = "unlinked_videos_header") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp)
                                                .padding(top = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(4.dp)
                                                    .height(20.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(MaterialTheme.colorScheme.primary),
                                            )
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                Text(
                                                    text = "دروس أخرى",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = "دروس مش تابعة لكورس معيّن",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                            ) {
                                                Text(
                                                    text = if (unlinkedVideos.size == 1) "درس واحد" else "${unlinkedVideos.size} دروس",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }
                                    items(unlinkedVideos, key = { "unlinked_${it.id}" }) { video ->
                                        StudyVideoCard(
                                            video = video.copy(
                                                thumbnailUrl = catalogCovers[video.id]
                                                    ?.takeIf { it.isNotBlank() }
                                                    ?: video.thumbnailUrl,
                                            ),
                                            isLiked = currentUserId in video.likedBy,
                                            canManage = isAdmin || video.createdBy == currentUserId,
                                            canPublish = isAdmin,
                                            watchProgress = progressMap[video.id],
                                            onPlay = { activeVideo = video },
                                            onToggleLike = { onToggleLike(video) },
                                            onShare = {
                                                shareStudyVideo(context, video).onFailure {
                                                    onNotify("تعذر فتح نافذة المشاركة.")
                                                }
                                            },
                                            onTogglePublished = { onTogglePublished(video) },
                                            onEdit = { editingVideo = video },
                                            onRequestDelete = { pendingDeleteVideo = video },
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                        )
                                    }
                                }
                            } else {
                                val isActiveCourseUnlocked = isAdmin || !activeCourse.paid || activeCourse.id in enrolledCourseIds
                                val courseUnits = units.filter { it.courseId == activeCourse.id }.sortedBy { it.order }
                                val courseVideos = filtered.filter { v -> courseUnits.any { it.id == v.unitId } }
                                val orderedCourseLessons = courseUnits.flatMap { u ->
                                    courseVideos.filter { it.unitId == u.id }
                                }.ifEmpty { courseVideos }
                                val completedInCourse = orderedCourseLessons.count { progressMap[it.id]?.completed == true }
                                val nextLesson = orderedCourseLessons.firstOrNull { progressMap[it.id]?.canResume == true }
                                    ?: orderedCourseLessons.firstOrNull { progressMap[it.id]?.completed != true }
                                    ?: orderedCourseLessons.firstOrNull()
                                item(key = "course_hero") {
                                    CourseHeroBanner(
                                        title = activeCourse.title,
                                        subtitle = activeCourse.subject,
                                        description = activeCourse.description,
                                        unitCount = courseUnits.size,
                                        lessonCount = courseVideos.size,
                                        coverUrl = activeCourse.coverUrl,
                                        coverData = activeCourse.coverData,
                                        coverKey = activeCourse.id,
                                        completedCount = completedInCourse,
                                        attachmentCount = activeCourse.attachments.size,
                                        nextLessonTitle = nextLesson?.title,
                                        onStartNext = if (isActiveCourseUnlocked) {
                                            nextLesson?.let { target -> { activeVideo = target } }
                                        } else {
                                            { lockedCoursePrompt = activeCourse }
                                        },
                                        isPaid = activeCourse.paid,
                                        priceLabel = activeCourse.priceLabel,
                                        onBack = { selectedCourseId = null },
                                    )
                                }
                                item(key = "course_instructor") {
                                    InstructorCard(
                                        name = activeCourse.teacherName.ifBlank { "فريق بكلوريا" },
                                        bio = activeCourse.teacherBio.ifBlank {
                                            "متابعة الكورس والرد على أسئلة الطلاب"
                                        },
                                    )
                                }
                                if (!isActiveCourseUnlocked) {
                                    item(key = "course_locked_gate") {
                                        Surface(
                                            shape = RoundedCornerShape(22.dp),
                                            color = androidx.compose.ui.graphics.Color(0xFFFEF3C7),
                                            border = BorderStroke(1.5.dp, androidx.compose.ui.graphics.Color(0xFFF59E0B)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp)
                                                .testTag("course_locked_paywall_card"),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(20.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Text(
                                                    text = "هذا الكورس مدفوع الآن",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = androidx.compose.ui.graphics.Color(0xFF92400E),
                                                )
                                                Text(
                                                    text = "حتى لو كان الكورس مجانياً من قبل، لازم تشترك وتفعّل الوصول لمتابعة مشاهدة الدروس والملفات." +
                                                        if (activeCourse.priceLabel.isNotBlank()) " السعر: ${activeCourse.priceLabel}." else "",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = androidx.compose.ui.graphics.Color(0xFF78350F),
                                                    textAlign = TextAlign.Center,
                                                )
                                                Button(
                                                    onClick = { lockedCoursePrompt = activeCourse },
                                                    shape = RoundedCornerShape(14.dp),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = androidx.compose.ui.graphics.Color(0xFFD97706),
                                                        contentColor = androidx.compose.ui.graphics.Color.White,
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(50.dp)
                                                        .testTag("course_paywall_subscribe_button"),
                                                ) {
                                                    Text(
                                                        text = if (activeCourse.priceLabel.isNotBlank()) "اشترك الآن • ${activeCourse.priceLabel}" else "اشترك الآن لفتح الكورس",
                                                        fontWeight = FontWeight.ExtraBold,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                val courseExams = exams.filter { it.courseId == activeCourse.id }
                                item(key = "course_nav") {
                                    CourseSectionNav(
                                        selected = courseSection,
                                        onSelect = { courseSection = it },
                                        filesCount = activeCourse.attachments.size,
                                        examsCount = courseExams.size,
                                    )
                                }
                                if (courseSection == 3) {
                                    item(key = "course_exams_tab") {
                                        CourseExamsSection(
                                            course = activeCourse,
                                            exams = courseExams,
                                            myResults = myExamResults,
                                            isAdmin = isAdmin,
                                            onOpenExamsHub = { onOpenExamsForCourse(activeCourse.id) },
                                            onStartExam = { onOpenExamsForCourse(activeCourse.id) },
                                        )
                                    }
                                } else if (courseSection == 1) {
                                    if (activeCourse.attachments.isEmpty()) {
                                        item(key = "course_files_empty") {
                                            Surface(
                                                shape = RoundedCornerShape(18.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(20.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text("لا توجد ملفات مرفقة حالياً", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                    Text(
                                                        text = if (isAdmin) "اضغط زر «إدارة» لإضافة ملازم PDF أو روابط مباشرة لهذا الكورس." else "سيتم إضافة الملازم والملخصات هنا قريباً.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        textAlign = TextAlign.Center,
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        items(activeCourse.attachments, key = { it.id }) { att ->
                                            CourseAttachmentCard(
                                                attachment = att,
                                                isBusy = busyAttachmentId == att.id,
                                                onOpen = {
                                                    if (att.isUploadedFile) {
                                                        busyAttachmentId = att.id
                                                        scope.launch {
                                                            val res = blobRepository.downloadBlobToCache(
                                                                context = context,
                                                                blobId = att.blobId,
                                                                fileNameHint = att.fileName.ifBlank { att.title },
                                                            )
                                                            busyAttachmentId = null
                                                            res.onSuccess { file ->
                                                                val contentUri = runCatching {
                                                                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                                                }.getOrNull() ?: return@onSuccess
                                                                if (att.isPdf) {
                                                                    activePdfPreview = Triple(contentUri, att.title, activeCourse.subject)
                                                                } else if (FileBlobRepository.isDangerousAttachment(att.fileName.ifBlank { att.title }, att.mimeType)) {
                                                                    onNotify("تم حظر فتح هذا الملف لأسباب أمنية.")
                                                                } else {
                                                                    runCatching {
                                                                        context.startActivity(
                                                                            Intent(Intent.ACTION_VIEW).apply {
                                                                                setDataAndType(contentUri, att.mimeType.ifBlank { "application/octet-stream" })
                                                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                            },
                                                                        )
                                                                    }.onFailure { onNotify("لا يوجد تطبيق مناسب لفتح هذا الملف.") }
                                                                }
                                                            }.onFailure { onNotify("تعذر تحميل الملف. حاول مرة أخرى.") }
                                                        }
                                                    } else if (SafeUrl.isSafeHttpUrl(att.url)) {
                                                        runCatching {
                                                            context.startActivity(
                                                                Intent(Intent.ACTION_VIEW, Uri.parse(att.url)).apply {
                                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                },
                                                            )
                                                        }.onFailure { onNotify("تعذر فتح الرابط.") }
                                                    } else {
                                                        onNotify("الرابط غير صالح.")
                                                    }
                                                },
                                                onDownload = {
                                                    if (att.isUploadedFile) {
                                                        busyAttachmentId = att.id
                                                        scope.launch {
                                                            val res = blobRepository.downloadBlobToCache(
                                                                context = context,
                                                                blobId = att.blobId,
                                                                fileNameHint = att.fileName.ifBlank { att.title },
                                                            )
                                                            busyAttachmentId = null
                                                            res.onSuccess { file ->
                                                                val shareUri = runCatching {
                                                                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                                                }.getOrNull() ?: return@onSuccess
                                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                                    type = att.mimeType.ifBlank { "application/octet-stream" }
                                                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                                                    clipData = ClipData.newRawUri(att.title, shareUri)
                                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                                }
                                                                runCatching {
                                                                    context.startActivity(
                                                                        Intent.createChooser(share, "حفظ / مشاركة ${att.title}").apply {
                                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                        },
                                                                    )
                                                                }.onFailure { onNotify("تم تجهيز الملف لكن تعذرت المشاركة.") }
                                                            }.onFailure { onNotify("تعذر تنزيل الملف.") }
                                                        }
                                                    } else if (SafeUrl.isSafeHttpUrl(att.url)) {
                                                        runCatching {
                                                            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                                            val safeName = (att.fileName.ifBlank { att.title }).replace(Regex("[^\\p{L}\\p{N}._\\- ]"), "_")
                                                            val req = DownloadManager.Request(Uri.parse(att.url))
                                                                .setTitle(att.title)
                                                                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                                                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
                                                            dm.enqueue(req)
                                                            onNotify("بدأ تحميل «${att.title}» إلى مجلد التنزيلات.")
                                                        }.onFailure {
                                                            SafeUrl.openExternalUrl(context, att.url)
                                                                .onFailure { onNotify("تعذر تحميل الرابط.") }
                                                        }
                                                    }
                                                },
                                                onDelete = if (isAdmin) { { onDeleteCourseAttachment(activeCourse, att) } } else null,
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                            )
                                        }
                                    }
                                } else if (courseSection == 2) {
                                    item(key = "course_about") {
                                        Card(
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = "عن الكورس",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = activeCourse.description.ifBlank { "مفيش وصف للكورس لحد دلوقتي." },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = "المادة: ${activeCourse.subject.ifBlank { "عام" }}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = "${courseUnits.size} وحدة • ${courseVideos.size} درس • ${activeCourse.attachments.size} ملفات ومرفقات",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    // الوحدات الفاضية بتظهر برضه عشان الطالب يشوف هيكل الكورس،
                                    // وأي دروس مش مربوطة بوحدة بتنزل تحت «دروس من غير وحدة».
                                    val grouped = groupVideosByUnit(courseVideos, courseUnits)
                                    val shownUnitIds = grouped.mapNotNull { it.first?.id }.toSet()
                                    val emptyUnits = courseUnits
                                        .filter { it.id !in shownUnitIds }
                                        .map { it to emptyList<StudyVideo>() }
                                    val allGroups = grouped + emptyUnits
                                    val lockedVideoIds = if (!activeCourse.sequentialLock || isAdmin) {
                                        emptySet()
                                    } else {
                                        val flat = allGroups.flatMap { it.second }
                                        val locked = mutableSetOf<String>()
                                        var seenUncompleted = false
                                        for (lesson in flat) {
                                            if (seenUncompleted) {
                                                locked.add(lesson.id)
                                            } else if (progressMap[lesson.id]?.completed != true) {
                                                seenUncompleted = true
                                            }
                                        }
                                        locked
                                    }
                                    if (allGroups.isEmpty()) {
                                        item(key = "course_empty") {
                                            Surface(
                                                shape = RoundedCornerShape(18.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp),
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(20.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text(
                                                        text = "لسه مفيش دروس في الكورس ده",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Text(
                                                        text = "لو في فلتر أو بحث شغال جرّب تمسحه، أو ارجع للكورسات تاني.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        textAlign = TextAlign.Center,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    allGroups.forEachIndexed { groupIdx, (unit, lessons) ->
                                        val unitKey = unit?.id ?: "loose"
                                        val expanded = expandedUnitKey == unitKey
                                        val unitCompleted = lessons.count { progressMap[it.id]?.completed == true }
                                        item(key = "unit_$unitKey") {
                                            UnitAccordionHeader(
                                                title = unit?.title ?: "دروس من غير وحدة",
                                                count = lessons.size,
                                                expanded = expanded,
                                                completedCount = unitCompleted,
                                                unitIndex = if (unit != null) groupIdx + 1 else 0,
                                                onClick = {
                                                    expandedUnitKey = if (expanded) null else unitKey
                                                },
                                            )
                                        }
                                        if (expanded) {
                                            if (lessons.isEmpty()) {
                                                item(key = "unit_empty_$unitKey") {
                                                    Text(
                                                        text = "لسه مفيش دروس اتضافت في الوحدة دي.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 24.dp, vertical = 6.dp),
                                                    )
                                                }
                                            } else {
                                                itemsIndexed(lessons, key = { _, video -> video.id }) { index, video ->
                                                    val progress = progressMap[video.id]
                                                    val isLessonLocked = video.id in lockedVideoIds
                                                    LessonListRow(
                                                        index = index + 1,
                                                        title = video.title,
                                                        durationLabel = video.durationLabel,
                                                        progressLabel = if (progress != null && progress.canResume) {
                                                            "وقفت عند ${formatVideoTime(progress.positionMs)}"
                                                        } else {
                                                            ""
                                                        },
                                                        isCompleted = progress?.completed == true,
                                                        progressFraction = progress?.progressFraction ?: 0f,
                                                        isUpNext = nextLesson?.id == video.id,
                                                        isLocked = isLessonLocked,
                                                        onClick = {
                                                            if (isLessonLocked) {
                                                                onNotify("أكمل المحاضرة السابقة أولاً لفتح هذا الدرس.")
                                                            } else {
                                                                activeVideo = video
                                                            }
                                                        },
                                                        onDelete = if (isAdmin || video.createdBy == currentUserId) {
                                                            { pendingDeleteVideo = video }
                                                        } else null,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                }
                            }
                        } else {
                        val course = selectedCourse
                        if (course == null) {
                            // قايمة الكورسات: كارت لكل مادة مع غلاف أول فيديو عنده غلاف.
                            val bySubject = filtered.groupBy { it.subject.ifBlank { "عام" } }
                            items(bySubject.entries.toList(), key = { it.key }) { entry ->
                                val doneCount = entry.value.count { progressMap[it.id]?.completed == true }
                                CourseCard(
                                    subject = entry.key,
                                    lessonCount = entry.value.size,
                                    coverUrl = entry.value.firstNotNullOfOrNull { v ->
                                        catalogCovers[v.id]?.takeIf { it.isNotBlank() }
                                            ?: v.thumbnailUrl?.takeIf { it.isNotBlank() }
                                    },
                                    completedCount = doneCount,
                                    onClick = { selectedCourse = entry.key },
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        } else {
                            val courseVideos = filtered.filter { it.subject.ifBlank { "عام" } == course }
                            val courseUnits = units.filter { it.subject == course }
                            item(key = "course_header") {
                                CourseHeaderBar(
                                    subject = course,
                                    unitCount = courseUnits.size,
                                    lessonCount = courseVideos.size,
                                    onBack = { selectedCourse = null },
                                )
                            }
                            groupVideosByUnit(courseVideos, courseUnits).forEach { (unit, lessons) ->
                                item(key = "unit_${unit?.id ?: "loose"}") {
                                    UnitSectionHeader(
                                        title = unit?.title ?: "دروس من غير وحدة",
                                        count = lessons.size,
                                    )
                                }
                                items(lessons, key = { it.id }) { video ->
                            StudyVideoCard(
                                // غلاف الكتالوج (cu) بياخد الأولوية لو موجود.
                                video = video.copy(
                                    thumbnailUrl = catalogCovers[video.id]
                                        ?.takeIf { it.isNotBlank() }
                                        ?: video.thumbnailUrl,
                                ),
                                isLiked = currentUserId in video.likedBy,
                                canManage = isAdmin || video.createdBy == currentUserId,
                                canPublish = isAdmin,
                                watchProgress = progressMap[video.id],
                                onPlay = { activeVideo = video },
                                onToggleLike = { onToggleLike(video) },
                                onShare = {
                                    shareStudyVideo(context, video).onFailure {
                                        onNotify("تعذر فتح نافذة المشاركة.")
                                    }
                                },
                                onTogglePublished = { onTogglePublished(video) },
                                onEdit = { editingVideo = video },
                                onRequestDelete = { pendingDeleteVideo = video },
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                                }
                            }
                        }
                        }
                    }
                }
            }
        }
    }

    // Active Video Player Dialog (with real-time paid course enforcement)
    activeVideo?.let { playing ->
        val fresh = (videosState as? UiState.Success)?.data?.firstOrNull { it.id == playing.id } ?: playing
        val owningUnit = units.firstOrNull { it.id == fresh.unitId }
        val owningCourse = owningUnit?.let { u -> courses.firstOrNull { it.id == u.courseId } }
        val blockedByPayment = owningCourse != null && owningCourse.paid && !isAdmin && owningCourse.id !in enrolledCourseIds
        val blockedBySequence = owningCourse != null && owningCourse.sequentialLock && !isAdmin && run {
            val allVideos = (videosState as? UiState.Success)?.data.orEmpty()
            val cUnits = units.filter { it.courseId == owningCourse.id }
            val cUnitIds = cUnits.map { it.id }.toSet()
            val cVideos = allVideos.filter { it.unitId in cUnitIds }
            val flat = groupVideosByUnit(cVideos, cUnits).flatMap { it.second }
            val idx = flat.indexOfFirst { it.id == fresh.id }
            idx > 0 && flat.take(idx).any { progressMap[it.id]?.completed != true }
        }
        if (blockedByPayment) {
            activeVideo = null
            lockedCoursePrompt = owningCourse
            onNotify("هذا الكورس أصبح مدفوعاً — اشترك الآن لمتابعة المشاهدة.")
        } else if (blockedBySequence) {
            activeVideo = null
            onNotify("أكمل المحاضرة السابقة أولاً لفتح هذا الدرس.")
        } else {
            VideoPlayerDialog(
                video = fresh,
                isLiked = currentUserId in fresh.likedBy,
                blobRepository = blobRepository,
                onToggleLike = { onToggleLike(fresh) },
                onRecordView = { onRecordView(fresh.id) },
                onNotify = onNotify,
                onDismiss = { activeVideo = null },
            )
        }
    }

    // شيت تعديل بيانات الفيديو (الاسم/الرابط/الغلاف) + إضافة مادة جديدة
    editingVideo?.let { target ->
        EditVideoDialog(
            video = target,
            subjectOptions = allSubjects,
            isSaving = savingEdit,
            onAddSubject = { name ->
                VideoSubjectsStore.addSubject(context, name)
                subjectsVersion += 1
                onNotify("اتضافت مادة «$name».")
            },
            onDismiss = { if (!savingEdit) editingVideo = null },
            onSave = { edit, cover, removeCover ->
                savingEdit = true
                onUpdateVideo(target, edit, cover, removeCover) { ok, message ->
                    savingEdit = false
                    if (ok) {
                        editingVideo = null
                        onNotify(message ?: "اتحدّثت بيانات الفيديو.")
                    } else {
                        onNotify(message ?: "تعذر حفظ التعديلات، جرّب تاني.")
                    }
                }
            },
        )
    }

    // قارئ PDF مدمج لملفات وملازم الكورس
    activePdfPreview?.let { (pdfUri, pdfTitle, pdfSubject) ->
        PdfViewerDialog(
            uri = pdfUri,
            title = pdfTitle,
            subject = pdfSubject,
            aiRepository = aiRepository,
            onAskInFullAi = onOpenAiPrompt?.let { cb ->
                { prompt -> cb(pdfSubject, pdfTitle, prompt) }
            },
            onSaveAiToVault = onSaveAiToVault,
            onDismiss = { activePdfPreview = null },
        )
    }

    // إدارة الوحدات والدروس (لوحة التحكم)
    if (showUnitsAdmin) {
        VideoUnitsAdminSheet(
            subjects = allSubjects,
            initialSubject = allSubjects.firstOrNull().orEmpty(),
            courses = courses,
            onAddCourse = onAddCourse,
            onAddCourseWithPricing = onAddCourseWithPricing,
            onUpdateCoursePricing = onUpdateCoursePricing,
            courseCodes = courseCodes,
            codesError = codesError,
            onObserveCourseCodes = onObserveCourseCodes,
            onGenerateCourseCodes = onGenerateCourseCodes,
            onToggleCodeActive = onToggleCodeActive,
            onDeleteCourseCode = onDeleteCourseCode,
            onRenameCourse = onRenameCourse,
            onDeleteCourse = onDeleteCourse,
            onMoveCourse = onMoveCourse,
            onSetCourseCover = onSetCourseCover,
            onAddSubject = { name ->
                VideoSubjectsStore.addSubject(context, name)
                subjectsVersion++
            },
            onAddUnit = onAddUnitToCourse,
            units = units,
            videos = (videosState as? UiState.Success)?.data.orEmpty(),
            onRenameUnit = onRenameUnit,
            onDeleteUnit = onDeleteUnit,
            onMoveUnit = onMoveUnit,
            onMoveLesson = onMoveLesson,
            onMoveLessonToUnit = onMoveLessonToUnit,
            onDeleteLesson = onDeleteVideo,
            onAddLessonToUnit = onAddLessonToUnit,
            onUploadLessonToUnit = { targetCourse, targetUnit, title, uri, displayName, mime, duration ->
                onAddUploadedLessonToUnit(targetCourse, targetUnit, title, context, uri, displayName, mime, duration)
            },
            onAddCourseAttachmentUrl = onAddCourseAttachmentUrl,
            onUploadCourseAttachmentFile = { targetCourse, uri, title, fileName, mime ->
                onUploadCourseAttachmentFile(context, targetCourse, uri, title, fileName, mime)
            },
            onDeleteCourseAttachment = onDeleteCourseAttachment,
            onImportBac2027Pack = onImportBac2027Pack,
            isUploading = isUploading,
            uploadProgress = uploadProgress,
            uploadStatusLabel = uploadStatusLabel,
            onDismiss = { showUnitsAdmin = false },
            message = sheetMessage,
            loadError = coursesLoadError,
            onRetryLoad = onReloadCourses,
        )
        // صفحة كاملة: مفيش شاشة فيديوهات تحتها.
        return
    }

    // Delete Confirmation Dialog
    pendingDeleteVideo?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteVideo = null },
            title = { Text("حذف الفيديو") },
            text = { Text("هل أنت متأكد من حذف «${target.title}» نهائياً؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteVideo(target)
                        pendingDeleteVideo = null
                    },
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteVideo = null }) {
                    Text("إلغاء")
                }
            },
        )
    }

    lockedCoursePrompt?.let { lockedCourse ->
        RedeemCourseCodeDialog(
            course = lockedCourse,
            onRedeem = { code, onDone ->
                onRedeemCourseCode(lockedCourse.id, code) { ok, err ->
                    onDone(ok, err)
                    if (ok) {
                        lockedCoursePrompt = null
                        selectedCourseId = lockedCourse.id
                    }
                }
            },
            onLookupCoupon = { couponCode, onDone ->
                onLookupCoupon(couponCode, lockedCourse.id, onDone)
            },
            onRedeemFreeCoupon = { couponCode, onDone ->
                onRedeemFreeCoupon(lockedCourse.id, couponCode) { ok, err ->
                    onDone(ok, err)
                    if (ok) {
                        lockedCoursePrompt = null
                        selectedCourseId = lockedCourse.id
                    }
                }
            },
            onOpenSupport = onOpenSupport,
            onDismiss = { lockedCoursePrompt = null },
        )
    }
}

@Composable
private fun StudyVideoCard(
    video: StudyVideo,
    isLiked: Boolean,
    canManage: Boolean,
    canPublish: Boolean = false,
    watchProgress: VideoWatchProgress?,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit,
    onShare: () -> Unit,
    onTogglePublished: () -> Unit,
    onRequestDelete: () -> Unit,
    onEdit: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val subjectColor = BaccalaureateDefaults.subjectColor(video.subject)
    val teacherName = video.createdByName.trim().ifBlank { "مدرس المادة" }
    val teacherInitial = teacherName.firstOrNull()?.toString() ?: "م"
    val normalizedGrade = remember(video.grade) { LibraryDefaults.normalizeGrade(video.grade) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .testTag("video_card_${video.id}"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, subjectColor.copy(alpha = 0.24f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column {
            // Full-Frame Uncropped Course Artwork (shows entire poster, faces, and titles clearly)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF0B1120),
                                subjectColor.copy(alpha = 0.35f),
                                Color(0xFF0B1120),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (hasThumbnailCandidate(video)) {
                    // Ambient soft backdrop filling side bars if source isn't exact 16:9
                    StudyVideoThumbnailImage(
                        video = video,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        applyAmbientDim = true,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = 0.32f },
                    )
                    // Full crisp uncropped artwork centered cleanly
                    StudyVideoThumbnailImage(
                        video = video,
                        contentDescription = video.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayCircle,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(48.dp),
                        )
                        Text(
                            text = video.subject.ifBlank { "كورس تعليمي" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }

                // Subtle bottom scrim only for crisp badge readability without covering artwork
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                            ),
                        ),
                )

                // Floating sleek play ring
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    border = BorderStroke(2.dp, Color.White.copy(alpha = 0.92f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier.size(54.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "تشغيل الدرس",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }

                // Top Subject + Source pills
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = subjectColor.copy(alpha = 0.92f),
                    ) {
                        Text(
                            text = video.subject.ifBlank { "درس" },
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                    ) {
                        Text(
                            text = when (video.sourceType) {
                                "YOUTUBE" -> "HD يوتيوب"
                                "UPLOADED" -> "مرفوع"
                                else -> "بث مباشر"
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                if (!video.published) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFB45309),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = "مخفي",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                if (video.durationLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.80f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = video.durationLabel,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                if (watchProgress?.completed == true) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF0F766E).copy(alpha = 0.94f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                            Text("مكتمل", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                } else if (watchProgress?.canResume == true) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = "استئناف ${formatVideoTime(watchProgress.positionMs)}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                if (watchProgress != null && watchProgress.progressFraction > 0.02f) {
                    LinearProgressIndicator(
                        progress = { watchProgress.progressFraction },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(4.dp),
                        color = if (watchProgress.completed) Color(0xFF14B8A6) else subjectColor,
                        trackColor = Color.Black.copy(alpha = 0.35f),
                    )
                }
            }

            // Academy-style Teacher Header, Course Title & Action Bar
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Teacher avatar emblem
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(subjectColor, subjectColor.copy(alpha = 0.65f)),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = teacherInitial,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = teacherName,
                                style = MaterialTheme.typography.labelMedium,
                                color = subjectColor,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "$normalizedGrade • ${video.term}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (video.description.isNotBlank()) {
                    Text(
                        text = video.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Bottom Academy Action Bar: CTA + Engagement + Manage
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Button(
                        onClick = onPlay,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = when {
                                watchProgress?.completed == true -> "أعد المشاهدة"
                                watchProgress?.canResume == true -> "أكمل الدرس"
                                else -> "شاهد الآن"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(end = 2.dp),
                        ) {
                            Icon(
                                Icons.Filled.Visibility,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "${video.viewsCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onToggleLike) {
                            Icon(
                                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isLiked) "إلغاء الإعجاب" else "إعجاب",
                                tint = if (isLiked) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = onShare) {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = "مشاركة الفيديو",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        if (canManage) {
                            if (canPublish) {
                                IconButton(onClick = onTogglePublished) {
                                    Icon(
                                        imageVector = if (video.published) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (video.published) "إخفاء الفيديو" else "إظهار الفيديو",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            IconButton(onClick = onEdit) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = "تعديل بيانات الفيديو",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(onClick = onRequestDelete) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "حذف الفيديو",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddStudyVideoDialog(
    defaultAuthorName: String,
    isUploading: Boolean,
    uploadProgress: Float?,
    uploadStatusLabel: String,
    onDismiss: () -> Unit,
    onAddUrlVideo: (
        title: String,
        subject: String,
        grade: String,
        term: String,
        desc: String,
        sourceType: String,
        url: String,
        duration: String,
    ) -> Unit,
    onUploadLocal: (
        uri: Uri,
        fileName: String,
        mime: String,
        title: String,
        subject: String,
        grade: String,
        term: String,
        desc: String,
        duration: String,
    ) -> Unit,
) {
    val context = LocalContext.current
    var modeTab by remember { mutableIntStateOf(0) } // 0=YouTube, 1=DirectURL, 2=Upload
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf(BaccalaureateDefaults.subjects.first()) }
    var grade by remember { mutableStateOf(LibraryDefaults.grades.first()) }
    var term by remember { mutableStateOf(LibraryDefaults.terms.first()) }
    var description by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }
    var durationLabel by remember { mutableStateOf("") }

    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedName by remember { mutableStateOf("") }
    var pickedMime by remember { mutableStateOf("video/mp4") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            pickedUri = uri
            pickedMime = context.contentResolver.getType(uri) ?: "video/mp4"
            pickedName = resolveVideoDisplayName(context, uri)
            if (title.isBlank()) {
                title = pickedName.substringBeforeLast('.').take(100)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "إضافة فيديو تعليمي",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TabRow(selectedTabIndex = modeTab) {
                    Tab(
                        selected = modeTab == 0,
                        onClick = { if (!isUploading) modeTab = 0 },
                        text = { Text("يوتيوب", maxLines = 1) },
                    )
                    Tab(
                        selected = modeTab == 1,
                        onClick = { if (!isUploading) modeTab = 1 },
                        text = { Text("رابط مباشر", maxLines = 1) },
                    )
                    Tab(
                        selected = modeTab == 2,
                        onClick = { if (!isUploading) modeTab = 2 },
                        text = { Text("رفع ملف", maxLines = 1) },
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الفيديو") },
                    singleLine = true,
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth().testTag("add_video_title_input"),
                )

                when (modeTab) {
                    0 -> {
                        OutlinedTextField(
                            value = videoUrl,
                            onValueChange = { videoUrl = it },
                            label = { Text("رابط يوتيوب") },
                            placeholder = { Text("https://youtu.be/...") },
                            leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                            singleLine = true,
                            enabled = !isUploading,
                            modifier = Modifier.fillMaxWidth().testTag("add_video_url_input"),
                        )
                        val previewYtId = remember(videoUrl) { YouTubeUrlHelper.extractVideoId(videoUrl) }
                        if (!previewYtId.isNullOrBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "معاينة الصورة عالية الدقة (HD)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                ) {
                                    StudyVideoThumbnailImage(
                                        video = StudyVideo(
                                            youtubeId = previewYtId,
                                            videoUrl = videoUrl,
                                            sourceType = "YOUTUBE",
                                        ),
                                        contentDescription = "معاينة صورة الفيديو",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                    1 -> OutlinedTextField(
                        value = videoUrl,
                        onValueChange = { videoUrl = it },
                        label = { Text("رابط فيديو مباشر (MP4 / Stream)") },
                        placeholder = { Text("https://...") },
                        leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                        singleLine = true,
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth().testTag("add_video_direct_url_input"),
                    )
                    2 -> OutlinedButton(
                        onClick = { videoPicker.launch(arrayOf("video/*")) },
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth().testTag("pick_video_file_button"),
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (pickedName.isNotBlank()) pickedName else "اختر فيديو من الجهاز (حتى 50 ميجا)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Text("المادة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BaccalaureateDefaults.subjects) { item ->
                        FilterChip(
                            selected = subject == item,
                            onClick = { subject = item },
                            label = { Text(item) },
                            enabled = !isUploading,
                        )
                    }
                }

                Text("الصف:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LibraryDefaults.grades) { item ->
                        FilterChip(
                            selected = grade == item,
                            onClick = { grade = item },
                            label = { Text(item, maxLines = 1) },
                            enabled = !isUploading,
                        )
                    }
                }

                Text("الترم:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LibraryDefaults.terms) { item ->
                        FilterChip(
                            selected = term == item,
                            onClick = { term = item },
                            label = { Text(item) },
                            enabled = !isUploading,
                        )
                    }
                }

                OutlinedTextField(
                    value = durationLabel,
                    onValueChange = { durationLabel = it },
                    label = { Text("مدة الفيديو (اختياري، مثل 15:30)") },
                    singleLine = true,
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف مختصر (اختياري)") },
                    minLines = 2,
                    maxLines = 3,
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isUploading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = uploadStatusLabel.ifBlank { "جاري الحفظ..." },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (uploadProgress != null) {
                            LinearProgressIndicator(
                                progress = { uploadProgress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }

                Text(
                    text = "سيُنشر الفيديو باسم: $defaultAuthorName",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isUploading && title.trim().length >= 2 && (
                    (modeTab in 0..1 && videoUrl.isNotBlank()) ||
                        (modeTab == 2 && pickedUri != null)
                    ),
                onClick = {
                    if (modeTab == 2) {
                        val uri = pickedUri ?: return@Button
                        onUploadLocal(
                            uri,
                            pickedName.ifBlank { "video.mp4" },
                            pickedMime,
                            title.trim(),
                            subject,
                            grade,
                            term,
                            description.trim(),
                            durationLabel.trim(),
                        )
                    } else {
                        val type = if (modeTab == 0) "YOUTUBE" else "DIRECT_URL"
                        onAddUrlVideo(
                            title.trim(),
                            subject,
                            grade,
                            term,
                            description.trim(),
                            type,
                            videoUrl.trim(),
                            durationLabel.trim(),
                        )
                    }
                },
                modifier = Modifier.testTag("submit_add_video_button"),
            ) {
                Text(if (isUploading) "جاري الرفع..." else "نشر الفيديو")
            }
        },
        dismissButton = {
            TextButton(enabled = !isUploading, onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}

private fun resolveYouTubeIdForThumbnail(video: StudyVideo): String? =
    video.youtubeId?.takeIf { YouTubeUrlHelper.isValidVideoId(it) }
        ?: YouTubeUrlHelper.extractVideoId(video.videoUrl)
        ?: YouTubeUrlHelper.extractVideoIdFromThumbnailUrl(video.thumbnailUrl)

fun hasThumbnailCandidate(video: StudyVideo): Boolean =
    !resolveYouTubeIdForThumbnail(video).isNullOrBlank() ||
        (!video.thumbnailUrl.isNullOrBlank() && video.thumbnailUrl.startsWith("https://"))

/**
 * Renders full uncropped HD video thumbnails with automatic fallback:
 * maxresdefault (1280x720) -> sddefault (640x480) -> hqdefault (480x360),
 * rejecting YouTube's tiny 120x90 placeholder and preserving the ENTIRE image without cropping faces or text.
 */
@Composable
fun StudyVideoThumbnailImage(
    video: StudyVideo,
    contentDescription: String?,
    contentScale: ContentScale = ContentScale.Fit,
    applyAmbientDim: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val candidates = remember(video.youtubeId, video.videoUrl, video.thumbnailUrl) {
        val ytId = resolveYouTubeIdForThumbnail(video)
        buildList {
            if (!ytId.isNullOrBlank()) {
                addAll(YouTubeUrlHelper.thumbnailFallbackUrls(ytId))
            }
            val custom = video.thumbnailUrl?.takeIf {
                it.startsWith("https://") && !it.contains("img.youtube.com/vi/")
            }
            if (!custom.isNullOrBlank()) add(0, custom)
        }.distinct()
    }

    if (candidates.isEmpty()) return

    var candidateIndex by remember(candidates) { mutableIntStateOf(0) }
    val currentUrl = candidates[candidateIndex.coerceIn(0, candidates.lastIndex)]

    val request = remember(context, currentUrl) {
        ImageRequest.Builder(context)
            .data(currentUrl)
            .size(Size.ORIGINAL)
            .precision(Precision.INEXACT)
            .crossfade(true)
            .allowHardware(true)
            .build()
    }

    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = contentScale,
        onSuccess = { result ->
            // YouTube returns a 120x90 grey placeholder when maxresdefault does not exist.
            val width = result.result.drawable.intrinsicWidth
            if (width in 1..200 && candidateIndex < candidates.lastIndex) {
                candidateIndex++
            }
        },
        onError = {
            if (candidateIndex < candidates.lastIndex) {
                candidateIndex++
            }
        },
        modifier = modifier.then(
            if (applyAmbientDim) Modifier.background(Color(0xFF0B1120)) else Modifier,
        ),
    )
}

private fun resolveVideoDisplayName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "video.mp4"
}

/**
 * كارت صغير فوق شاشة الفيديوهات: «كمّل من حيث ما وقفت».
 *
 * بيقرا آخر درس فتحه الطالب من مستند المستخدم (مش من الجهاز)، وبيوريه غلاف
 * الكورس أو الدرس، ولو عنده تقدّم محفوظ على الجهاز بيقول وقف عند فين.
 * لو مفيش درس مفتوح قبل كده الكارت مش بيظهر خالص.
 */
@Composable
private fun LastWatchedCard(
    entry: LastWatched,
    positionMs: Long,
    courseCoverUrl: String,
    courseCoverData: String,
    onOpen: () -> Unit,
) {
    val coverShape = RoundedCornerShape(14.dp)
    val coverBitmap = if (courseCoverData.isNotBlank()) {
        remember(courseCoverData) {
            runCatching {
                val bytes = android.util.Base64.decode(courseCoverData, android.util.Base64.DEFAULT)
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    } else {
        null
    }
    val coverModel = entry.coverUrl.ifBlank { courseCoverUrl }
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(coverShape)
                    .background(Brush.linearGradient(listOf(HeroGradientStart, HeroGradientEnd)), coverShape),
                contentAlignment = Alignment.Center,
            ) {
                StableCoverImage(
                    coverKey = entry.videoId,
                    coverUrl = entry.coverUrl.ifBlank { courseCoverUrl },
                    coverData = courseCoverData,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    fallback = {
                        Icon(
                            imageVector = Icons.Filled.PlayCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    },
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = "كمّل من حيث وقفت",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = entry.title.ifBlank { "آخر درس" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (positionMs > 0L) {
                    Text(
                        text = "وقفت عند ${formatVideoTime(positionMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Button(
                onClick = onOpen,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("كمّل", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
