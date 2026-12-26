package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.StudyVideo
import com.example.data.VideoCourse
import com.example.data.VideoUnit
import com.example.ui.components.StableCoverImage
import com.example.utils.CoverImageEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * إدارة الكورسات: كورس ← وحدة ← درس.
 *
 * كورس جديد (اسم + مادة + غلاف)، وجواه وحدات، وكل وحدة فيها دروس بتنقل وبتترتب.
 * الغلاف بيتصغّر بنفس مسار أغلفة الفيديوهات (1280px، JPEG 80، أقل من 400 كيلوبايت)
 * بس بيتحفظ على الكورس نفسه.
 */
@Composable
fun VideoUnitsAdminSheet(
    subjects: List<String>,
    initialSubject: String,
    courses: List<VideoCourse>,
    units: List<VideoUnit>,
    videos: List<StudyVideo>,
    onAddCourse: (title: String, subject: String, coverData: String?, description: String?, teacherName: String?, teacherBio: String?) -> Unit,
    onRenameCourse: (VideoCourse, String, String, String, String) -> Unit,
    onDeleteCourse: (VideoCourse) -> Unit,
    onMoveCourse: (VideoCourse, Boolean) -> Unit,
    onSetCourseCover: (VideoCourse, String?) -> Unit,
    onAddSubject: (String) -> Unit = {},
    onAddUnit: (VideoCourse, String) -> Unit,
    onRenameUnit: (VideoUnit, String) -> Unit,
    onDeleteUnit: (VideoUnit) -> Unit,
    onMoveUnit: (VideoUnit, Boolean) -> Unit,
    onMoveLesson: (StudyVideo, Boolean) -> Unit,
    onMoveLessonToUnit: (StudyVideo, String?) -> Unit,
    onAddLessonToUnit: (VideoCourse, VideoUnit, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onDismiss: () -> Unit,
    /** آخر رسالة من الـViewModel — بتتعرض جوه الشيت لأن الـsnackbar مختفي تحته. */
    message: String? = null,
    /** سبب فشل تحميل الكورسات/الوحدات (لو حصل) عشان يظهر بدل قايمة فاضية في صمت. */
    loadError: String? = null,
    onRetryLoad: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedCourseId by remember { mutableStateOf<String?>(null) }
    var selectedUnitId by remember { mutableStateOf<String?>(null) }
    var newCourseTitle by remember { mutableStateOf("") }
    var newCourseDescription by remember { mutableStateOf("") }
    var newCourseSubject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var newCourseTeacher by remember { mutableStateOf("") }
    var newCourseTeacherBio by remember { mutableStateOf("") }
    var editingTeacher by remember { mutableStateOf("") }
    var editingTeacherBio by remember { mutableStateOf("") }
    // تأكيد الحذف: مش بنمسح كورس أو وحدة على طول.
    var pendingDeleteCourse by remember { mutableStateOf<VideoCourse?>(null) }
    var pendingDeleteUnit by remember { mutableStateOf<VideoUnit?>(null) }
    var newCourseCover by remember { mutableStateOf<CoverImageEncoder.EncodedCover?>(null) }
    var newCoursePreview by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var newUnitTitle by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editingText by remember { mutableStateOf("") }
    var editingDescription by remember { mutableStateOf("") }
    // إضافة مادة جديدة من جوه إدارة الكورسات (نفس فكرة شيت تعديل الفيديو).
    var showAddSubject by remember { mutableStateOf(false) }
    var newSubjectName by remember { mutableStateOf("") }
    // لما نغيّر غلاف كورس موجود بدل ما نختار غلاف كورس جديد.
    var coverTargetCourse by remember { mutableStateOf<VideoCourse?>(null) }
    // رد فعل فوري على أي ضغطة: «بيتحفظ…» لحد ما القايمة تتغير أو توصل رسالة.
    var pending by remember { mutableStateOf(false) }
    // الرسالة القديمة اللي كانت قبل فتح الشيت بتتجاهل خالص، عشان مايظهرش
    // «تم الحفظ» أو «بيتحفظ» من غير أي عملية جديدة.
    val messageAtOpen = remember { message }
    var shownMessage by remember { mutableStateOf<String?>(null) }
    // درس جديد جوه وحدة
    var showAddVideo by remember { mutableStateOf(false) }
    var wizardCourseId by remember { mutableStateOf<String?>(null) }
    var wizardUnitId by remember { mutableStateOf<String?>(null) }
    var newLessonTitle by remember { mutableStateOf("") }
    var newLessonUrl by remember { mutableStateOf("") }
    var newLessonDuration by remember { mutableStateOf("") }
    // أول ما نموذج «إضافة فيديو» يتفتح: نختار أول كورس تلقائيًا لو فيه كورسات.
    LaunchedEffect(showAddVideo, courses.size) {
        if (showAddVideo && wizardCourseId == null && courses.isNotEmpty()) {
            wizardCourseId = courses.first().id
        }
    }
    LaunchedEffect(courses.size, units.size, videos.size) {
        pending = false
    }
    // رسالة جديدة بس هي اللي بتظهر، وبتختفي لوحدها بعد 5 ثواني.
    LaunchedEffect(message) {
        if (!message.isNullOrBlank() && message != messageAtOpen) {
            shownMessage = message
            pending = false
            kotlinx.coroutines.delay(5_000)
            if (shownMessage == message) shownMessage = null
        }
    }
    // شبكة أمان: البانر مايفضلش عالق لو مفيش أي رد خالص.
    LaunchedEffect(pending) {
        if (pending) {
            kotlinx.coroutines.delay(15_000)
            pending = false
        }
    }

    val courseCoverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) { CoverImageEncoder.encode(context, uri) }
            result.onSuccess { encoded ->
                val target = coverTargetCourse
                if (target != null) {
                    onSetCourseCover(target, encoded.base64)
                    coverTargetCourse = null
                    return@onSuccess
                }
                newCourseCover = encoded
                newCoursePreview = runCatching {
                    val bytes = android.util.Base64.decode(encoded.base64, android.util.Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    val course = courses.firstOrNull { it.id == selectedCourseId }
    val unit = units.firstOrNull { it.id == selectedUnitId }

    // صفحة كاملة مش حوار عائم: مفيش حاجة فوق حاجة، والرسائل والقوايم كلها في صفحتها.
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxSize()
            .zIndex(6f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
                // ---------- العنوان + الرجوع ----------
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (course != null) {
                        IconButton(onClick = {
                            if (unit != null) selectedUnitId = null else selectedCourseId = null
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                        }
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = if (course == null) 8.dp else 0.dp)) {
                        Text(
                            text = when {
                                unit != null -> unit.title
                                course != null -> course.title
                                else -> "الكورسات"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                unit != null -> "${videos.count { it.unitId == unit.id }} درس"
                                course != null -> "${units.count { it.courseId == course.id }} وحدة"
                                else -> "${courses.size} كورس"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق")
                    }
                }

                // ---------- حالة الحفظ / سبب الفشل ----------
                if (pending || shownMessage != null) {
                    val isError = shownMessage?.contains("مش مسموح") == true
                    Surface(
                        color = if (isError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (pending) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            }
                            Text(
                                text = if (pending) "بيتحفظ…" else shownMessage.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                            )
                        }
                    }
                }

                // ---------- سبب فشل تحميل الكورسات/الوحدات ----------
                if (!loadError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = loadError,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onRetryLoad) { Text("جرّب تاني") }
                        }
                    }
                }

                // ---------- قوايم المستويات ----------
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 160.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                // ---------- إضافة فيديو (المسار الأساسي) ----------
                    if (course == null) {
                        item(key = "add_video_section") {
                    Surface(
                        onClick = { showAddVideo = !showAddVideo },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "إضافة فيديو",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Text(
                                    text = "اختار الكورس، بعدين الوحدة، وبعدين بيانات الدرس",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                )
                            }
                            Icon(
                                imageVector = if (showAddVideo) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                    if (showAddVideo) {
                        val wizardCourse = courses.firstOrNull { it.id == wizardCourseId }
                        val wizardUnits = units.filter { it.courseId == wizardCourseId }.sortedBy { it.order }
                        val wizardUnit = wizardUnits.firstOrNull { it.id == wizardUnitId }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "1) الكورس",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (courses.isEmpty()) {
                                Text(
                                    text = "مفيش كورسات لسه. اعمل كورس من الفورم تحت الأول.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(courses, key = { it.id }) { item ->
                                        FilterChip(
                                            selected = wizardCourseId == item.id,
                                            onClick = {
                                                wizardCourseId = item.id
                                                wizardUnitId = null
                                            },
                                            label = { Text(item.title) },
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "2) الوحدة",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (wizardCourse == null) {
                                Text(
                                    text = "اختار الكورس الأول.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else if (wizardUnits.isEmpty()) {
                                Text(
                                    text = "الكورس ده مفيهوش وحدات. ضيف وحدة من الفورم تحت الأول.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(wizardUnits, key = { it.id }) { item ->
                                        FilterChip(
                                            selected = wizardUnitId == item.id,
                                            onClick = { wizardUnitId = item.id },
                                            label = { Text(item.title) },
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "3) بيانات الدرس",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            OutlinedTextField(
                                value = newLessonTitle,
                                onValueChange = { newLessonTitle = it },
                                label = { Text("اسم الدرس") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = newLessonUrl,
                                onValueChange = { newLessonUrl = it },
                                label = { Text("رابط الفيديو (يوتيوب أو رابط مباشر)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = newLessonDuration,
                                onValueChange = { newLessonDuration = it },
                                label = { Text("المدة (اختياري)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = {
                                    if (wizardCourse != null && wizardUnit != null) {
                                        pending = true
                                        onAddLessonToUnit(
                                            wizardCourse,
                                            wizardUnit,
                                            newLessonTitle,
                                            newLessonUrl,
                                            newLessonDuration,
                                        )
                                        newLessonTitle = ""
                                        newLessonUrl = ""
                                        newLessonDuration = ""
                                        showAddVideo = false
                                    }
                                },
                                enabled = wizardUnit != null &&
                                    newLessonTitle.trim().length >= 2 &&
                                    newLessonUrl.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                            ) { Text("أضف الفيديو") }
                            if (wizardUnit != null && (newLessonTitle.trim().length < 2 || newLessonUrl.isBlank())) {
                                Text(
                                    text = "اكتب اسم الدرس ورابط الفيديو عشان ينزل في «${wizardUnit.title}».",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        }
                    }
                        }
                    }

                // ---------- المستوى الأول: الكورسات ----------
                    if (course == null) {
                        item(key = "new_course_form") {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newCourseTitle,
                            onValueChange = { newCourseTitle = it },
                            label = { Text("اسم الكورس الجديد") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = newCourseDescription,
                            onValueChange = { newCourseDescription = it },
                            label = { Text("وصف الكورس (اختياري)") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = newCourseTeacher,
                            onValueChange = { newCourseTeacher = it },
                            label = { Text("اسم المدرس/المرشد (اختياري)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = newCourseTeacherBio,
                            onValueChange = { newCourseTeacherBio = it },
                            label = { Text("وصف مختصر للمدرس (اختياري)") },
                            minLines = 1,
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(subjects) { item ->
                                FilterChip(
                                    selected = newCourseSubject == item,
                                    onClick = { newCourseSubject = item },
                                    label = { Text(item) },
                                )
                            }
                        }
                        if (showAddSubject) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = newSubjectName,
                                    onValueChange = { newSubjectName = it },
                                    label = { Text("اسم المادة الجديدة") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        val name = newSubjectName.trim()
                                        if (name.isNotEmpty()) {
                                            onAddSubject(name)
                                            newCourseSubject = name
                                            newSubjectName = ""
                                            showAddSubject = false
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                ) { Text("ضيف") }
                                TextButton(onClick = { showAddSubject = false }) { Text("إلغاء") }
                            }
                        } else {
                            TextButton(onClick = { showAddSubject = true }) { Text("＋ مادة جديدة") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { courseCoverPicker.launch("image/*") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(46.dp),
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (newCourseCover == null) "غلاف الكورس" else "غيّر الغلاف")
                            }
                            Button(
                                onClick = {
                                    pending = true
                                    onAddCourse(
                                        newCourseTitle,
                                        newCourseSubject,
                                        newCourseCover?.base64,
                                        newCourseDescription,
                                        newCourseTeacher,
                                        newCourseTeacherBio,
                                    )
                                    newCourseTitle = ""
                                    newCourseDescription = ""
                                    newCourseTeacher = ""
                                    newCourseTeacherBio = ""
                                    newCourseCover = null
                                    newCoursePreview = null
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(46.dp),
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("كورس جديد")
                            }
                        }
                    }
                        }
                    }

                    if (course == null) {
                        items(courses, key = { it.id }) { item ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        StableCoverImage(
                                            coverKey = item.id,
                                            coverUrl = item.coverUrl,
                                            coverData = item.coverData,
                                            contentDescription = null,
                                            modifier = Modifier.fillMaxSize(),
                                            fallback = {
                                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                                                    Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                                        Text("ك", fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            },
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        if (editingId == item.id) {
                                            OutlinedTextField(
                                                value = editingText,
                                                onValueChange = { editingText = it },
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            OutlinedTextField(
                                                value = editingDescription,
                                                onValueChange = { editingDescription = it },
                                                label = { Text("الوصف") },
                                                minLines = 2,
                                                maxLines = 4,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            OutlinedTextField(
                                                value = editingTeacher,
                                                onValueChange = { editingTeacher = it },
                                                label = { Text("اسم المدرس") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            OutlinedTextField(
                                                value = editingTeacherBio,
                                                onValueChange = { editingTeacherBio = it },
                                                label = { Text("وصف المدرس") },
                                                minLines = 1,
                                                maxLines = 3,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        } else {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${item.subject} • ${units.count { u -> u.courseId == item.id }} وحدة",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (editingId == item.id) {
                                        IconButton(onClick = {
                                            coverTargetCourse = item
                                            courseCoverPicker.launch("image/*")
                                        }) {
                                            Icon(
                                                Icons.Filled.Image,
                                                contentDescription = "غيّر غلاف الكورس",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        TextButton(onClick = {
                                            pending = true
                                            onRenameCourse(item, editingText, editingDescription, editingTeacher, editingTeacherBio)
                                            editingId = null
                                        }) { Text("حفظ") }
                                    } else {
                                        IconButton(onClick = {
                                            pending = true
                                            onMoveCourse(item, true)
                                        }) {
                                            Icon(Icons.Filled.ArrowUpward, contentDescription = "لأعلى", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = {
                                            pending = true
                                            onMoveCourse(item, false)
                                        }) {
                                            Icon(Icons.Filled.ArrowDownward, contentDescription = "لأسفل", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = {
                                            editingId = item.id
                                            editingText = item.title
                                            editingDescription = item.description
                                            editingTeacher = item.teacherName
                                            editingTeacherBio = item.teacherBio
                                        }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "تعديل", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { pendingDeleteCourse = item }) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "حذف",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        TextButton(onClick = { selectedCourseId = item.id }) { Text("افتح") }
                                    }
                                }
                            }
                        }
                    } else if (unit == null) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = newUnitTitle,
                                    onValueChange = { newUnitTitle = it },
                                    label = { Text("وحدة جديدة") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        pending = true
                                        onAddUnit(course, newUnitTitle)
                                        newUnitTitle = ""
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(48.dp),
                                ) { Text("ضيف") }
                            }
                        }
                        items(units.filter { it.courseId == course.id }.sortedBy { it.order }, key = { it.id }) { item ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (editingId == item.id) {
                                        OutlinedTextField(
                                            value = editingText,
                                            onValueChange = { editingText = it },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = {
                                            pending = true
                                            onRenameUnit(item, editingText)
                                            editingId = null
                                        }) { Text("حفظ") }
                                    } else {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${videos.count { it.unitId == item.id }} درس",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(onClick = {
                                            pending = true
                                            onMoveUnit(item, true)
                                        }) {
                                            Icon(Icons.Filled.ArrowUpward, contentDescription = "لأعلى", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = {
                                            pending = true
                                            onMoveUnit(item, false)
                                        }) {
                                            Icon(Icons.Filled.ArrowDownward, contentDescription = "لأسفل", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = {
                                            editingId = item.id
                                            editingText = item.title
                                        }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "تعديل", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { pendingDeleteUnit = item }) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "حذف",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        TextButton(onClick = { selectedUnitId = item.id }) {
                                            Text("＋ ضيف درس")
                                        }
                                        TextButton(onClick = { selectedUnitId = item.id }) { Text("الدروس") }
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            Column(
                                modifier = Modifier.padding(vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "ضيف درس جديد في «${unit.title}»",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                OutlinedTextField(
                                    value = newLessonTitle,
                                    onValueChange = { newLessonTitle = it },
                                    label = { Text("اسم الدرس") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = newLessonUrl,
                                    onValueChange = { newLessonUrl = it },
                                    label = { Text("رابط الفيديو (يوتيوب أو رابط مباشر)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = newLessonDuration,
                                    onValueChange = { newLessonDuration = it },
                                    label = { Text("المدة (اختياري)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = {
                                        pending = true
                                        onAddLessonToUnit(
                                            course,
                                            unit,
                                            newLessonTitle,
                                            newLessonUrl,
                                            newLessonDuration,
                                        )
                                        newLessonTitle = ""
                                        newLessonUrl = ""
                                        newLessonDuration = ""
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                ) { Text("إضافة الفيديو") }
                            }
                        }
                        val lessons = videos.filter { it.unitId == unit.id }
                            .sortedWith(compareBy({ it.order }, { it.title }))
                        if (lessons.isEmpty()) {
                            item {
                                Text(
                                    text = "مفيش دروس في الوحدة دي. ضيف فيديو من شاشة الفيديوهات واختار الوحدة دي.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        val assignable = videos.filter { candidate ->
                            val known = units.any { it.id == candidate.unitId }
                            (candidate.unitId.isNullOrBlank() || !known) &&
                                (course.subject.isBlank() || candidate.subject == course.subject)
                        }
                        if (assignable.isNotEmpty()) {
                            item {
                                Text(
                                    text = "دروس من غير وحدة — دوس «ضيف» عشان تنزل الوحدة دي",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            items(assignable, key = { "assign_${it.id}" }) { candidate ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = candidate.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = {
                                        pending = true
                                        onMoveLessonToUnit(candidate, unit.id)
                                    }) {
                                        Text("ضيف")
                                    }
                                }
                            }
                        }
                        items(lessons, key = { it.id }) { lesson ->
                            LessonRow(
                                lesson = lesson,
                                units = units.filter { it.courseId == course.id }.sortedBy { it.order },
                                onMove = { up -> onMoveLesson(lesson, up) },
                                onMoveToUnit = { target -> onMoveLessonToUnit(lesson, target) },
                            )
                        }
                    }
                }
            }
        }

    // ---------- تأكيد الحذف ----------
    pendingDeleteCourse?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCourse = null },
            title = { Text("حذف الكورس") },
            text = { Text("هيتحذف «${target.title}» ووحداته هتتفصل عنه. الدروس نفسها مش هتتمسح.") },
            confirmButton = {
                TextButton(onClick = {
                    pending = true
                    onDeleteCourse(target)
                    pendingDeleteCourse = null
                }) { Text("احذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCourse = null }) { Text("إلغاء") }
            },
        )
    }
    pendingDeleteUnit?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteUnit = null },
            title = { Text("حذف الوحدة") },
            text = { Text("هتتحذف «${target.title}». دروسها هتفضل موجودة لكن من غير وحدة.") },
            confirmButton = {
                TextButton(onClick = {
                    pending = true
                    onDeleteUnit(target)
                    pendingDeleteUnit = null
                }) { Text("احذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteUnit = null }) { Text("إلغاء") }
            },
        )
    }
}

@Composable
private fun LessonRow(
    lesson: StudyVideo,
    units: List<VideoUnit>,
    onMove: (Boolean) -> Unit,
    onMoveToUnit: (String?) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = lesson.title,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { onMove(true) }) {
            Icon(Icons.Filled.ArrowUpward, contentDescription = "لأعلى", modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = { onMove(false) }) {
            Icon(Icons.Filled.ArrowDownward, contentDescription = "لأسفل", modifier = Modifier.size(16.dp))
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "نقل الدرس", modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                units.forEach { target ->
                    DropdownMenuItem(
                        text = { Text("نقل إلى: ${target.title}") },
                        onClick = {
                            menuOpen = false
                            onMoveToUnit(target.id)
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text("نقل إلى: من غير وحدة") },
                    onClick = {
                        menuOpen = false
                        onMoveToUnit(null)
                    },
                )
            }
        }
    }
}
