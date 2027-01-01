package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Exam
import com.example.data.ExamQuestion
import com.example.data.ExamQuestionType
import com.example.data.VideoCourse
import com.example.ui.components.QuestionHeaderImage
import com.example.ui.components.encodeCompactExamImage
import kotlinx.coroutines.launch

@Composable
fun ExamEditorScreen(
    existing: Exam?,
    initialTitle: String,
    initialSubject: String,
    initialQuestions: List<ExamQuestion>,
    initialCourseId: String,
    courses: List<VideoCourse>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        subject: String,
        description: String,
        courseId: String,
        courseTitle: String,
        timeLimitMinutes: Int,
        passingPercent: Int,
        allowRetake: Boolean,
        maxAttempts: Int,
        shuffleQuestions: Boolean,
        shuffleOptions: Boolean,
        showAnswersAfterSubmit: Boolean,
        published: Boolean,
        isClosed: Boolean,
        accessCode: String,
        startsAtMs: Long,
        endsAtMs: Long,
        coverBase64: String,
        questions: List<ExamQuestion>,
    ) -> Unit,
) {
    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = !isSaving,
            dismissOnClickOutside = false,
        ),
    ) {
        BackHandler(enabled = !isSaving) { onDismiss() }

        var selectedTab by remember { mutableIntStateOf(if (initialQuestions.isNotEmpty() && existing == null) 1 else 0) }
        var title by remember { mutableStateOf(existing?.title ?: initialTitle) }
        var subject by remember { mutableStateOf(existing?.subject ?: initialSubject.ifBlank { "فيزياء" }) }
        var description by remember { mutableStateOf(existing?.description.orEmpty()) }
        var selectedCourseId by remember { mutableStateOf(existing?.courseId ?: initialCourseId) }
        var timeLimitText by remember { mutableStateOf((existing?.timeLimitMinutes ?: 20).toString()) }
        var passingText by remember { mutableStateOf((existing?.passingPercent ?: 50).toString()) }
        var maxAttempts by remember {
            mutableIntStateOf(
                when {
                    existing != null && existing.maxAttempts > 0 -> existing.maxAttempts
                    existing != null && !existing.allowRetake -> 1
                    else -> 0
                },
            )
        }
        val allowRetake = maxAttempts != 1
        var shuffleQuestions by remember { mutableStateOf(existing?.shuffleQuestions ?: false) }
        var shuffleOptions by remember { mutableStateOf(existing?.shuffleOptions ?: false) }
        var showAnswersAfterSubmit by remember { mutableStateOf(existing?.showAnswersAfterSubmit ?: true) }
        var published by remember { mutableStateOf(existing?.published ?: true) }
        var isClosed by remember { mutableStateOf(existing?.isClosed ?: false) }
        var accessCode by remember { mutableStateOf(existing?.accessCode.orEmpty()) }
        var startsAtMs by remember { mutableStateOf(existing?.startsAtMs ?: 0L) }
        var endsAtMs by remember { mutableStateOf(existing?.endsAtMs ?: 0L) }
        var coverBase64 by remember { mutableStateOf(existing?.coverBase64.orEmpty()) }
        var scheduleError by remember { mutableStateOf<String?>(null) }

        val questions = remember {
            mutableStateListOf<ExamQuestion>().apply {
                addAll(existing?.questions ?: initialQuestions)
            }
        }

        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var editingQuestionIndex by remember { mutableStateOf<Int?>(null) }
        var qDraftText by remember { mutableStateOf("") }
        var qDraftEssay by remember { mutableStateOf(false) }
        var qDraftOpt0 by remember { mutableStateOf("") }
        var qDraftOpt1 by remember { mutableStateOf("") }
        var qDraftOpt2 by remember { mutableStateOf("") }
        var qDraftOpt3 by remember { mutableStateOf("") }
        var qDraftCorrect by remember { mutableIntStateOf(0) }
        var qDraftModelAns by remember { mutableStateOf("") }
        var qDraftPoints by remember { mutableStateOf("2") }
        var qDraftImageBase64 by remember { mutableStateOf("") }
        val qDraftOptImages = remember { mutableStateListOf("", "", "", "") }
        var pendingPickTarget by remember { mutableStateOf<String?>(null) }
        var isEncodingDraftImage by remember { mutableStateOf(false) }
        var draftImageError by remember { mutableStateOf<String?>(null) }
        var saveSizeWarning by remember { mutableStateOf<String?>(null) }

        val draftImagePicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri: Uri? ->
            val target = pendingPickTarget
            pendingPickTarget = null
            if (uri == null || target == null) return@rememberLauncherForActivityResult
            draftImageError = null
            isEncodingDraftImage = true
            val maxDim = when (target) {
                "cover" -> 900
                "question" -> 720
                else -> 560
            }
            val maxB = when (target) {
                "cover" -> 140_000
                "question" -> 85_000
                else -> 55_000
            }
            scope.launch {
                encodeCompactExamImage(context, uri, maxDimension = maxDim, maxBytes = maxB)
                    .onSuccess { b64 ->
                        when (target) {
                            "cover" -> coverBase64 = b64
                            "question" -> qDraftImageBase64 = b64
                            else -> {
                                val idx = target.removePrefix("opt_").toIntOrNull()
                                if (idx != null && idx in 0..3) qDraftOptImages[idx] = b64
                            }
                        }
                    }
                    .onFailure { err -> draftImageError = err.message ?: "تعذر تجهيز الصورة." }
                isEncodingDraftImage = false
            }
        }

        val resetDraft = {
            editingQuestionIndex = null
            qDraftText = ""
            qDraftOpt0 = ""
            qDraftOpt1 = ""
            qDraftOpt2 = ""
            qDraftOpt3 = ""
            qDraftCorrect = 0
            qDraftModelAns = ""
            qDraftImageBase64 = ""
            qDraftPoints = if (qDraftEssay) "4" else "1"
            for (i in 0..3) qDraftOptImages[i] = ""
        }

        val totalPoints = questions.sumOf { it.points }
        val canSave = !isSaving && !isEncodingDraftImage && title.trim().length >= 2 && questions.isNotEmpty() && scheduleError == null

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
            topBar = {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(Color(0xFF0F766E), Color(0xFF0284C7))))
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onDismiss, enabled = !isSaving) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "إلغاء", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (existing == null) "إنشاء / مراجعة الامتحان" else "تعديل الامتحان",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${questions.size} سؤال • $totalPoints درجة",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }
                    }
                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("الإعدادات والوصول", fontWeight = FontWeight.SemiBold) },
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("الأسئلة (${questions.size})", fontWeight = FontWeight.SemiBold) },
                        )
                    }
                }
            },
            bottomBar = {
                Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (saveSizeWarning != null) {
                            Text(
                                text = saveSizeWarning.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        } else if (!canSave && !isSaving) {
                            val hint = when {
                                title.trim().length < 2 -> "أدخل عنوان الامتحان من تبويب الإعدادات"
                                questions.isEmpty() -> "أضف سؤالاً واحداً على الأقل من تبويب الأسئلة"
                                scheduleError != null -> scheduleError.orEmpty()
                                else -> ""
                            }
                            if (hint.isNotEmpty()) {
                                Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Button(
                            enabled = canSave,
                            onClick = {
                                if (startsAtMs > 0L && endsAtMs > 0L && endsAtMs <= startsAtMs) {
                                    scheduleError = "موعد الانتهاء يجب أن يكون بعد موعد البداية."
                                    selectedTab = 0
                                    return@Button
                                }
                                val approxImageChars = coverBase64.length + questions.sumOf { q ->
                                    q.imageBase64.length + q.optionImages.sumOf { it.length }
                                }
                                if (approxImageChars > 820_000) {
                                    saveSizeWarning = "مجموع حجم الصور والغلاف كبير جداً للحفظ السحابي. قلّل عدد الصور أو استبدلها بصور أصغر."
                                    return@Button
                                }
                                saveSizeWarning = null
                                val cTitle = courses.firstOrNull { it.id == selectedCourseId }?.title.orEmpty()
                                onSave(
                                    title.trim(),
                                    subject.trim().ifBlank { "عام" },
                                    description.trim(),
                                    selectedCourseId,
                                    cTitle,
                                    (timeLimitText.toIntOrNull() ?: 20).coerceIn(1, 240),
                                    (passingText.toIntOrNull() ?: 50).coerceIn(1, 100),
                                    allowRetake,
                                    maxAttempts,
                                    shuffleQuestions,
                                    shuffleOptions,
                                    showAnswersAfterSubmit,
                                    published,
                                    isClosed,
                                    accessCode.trim(),
                                    startsAtMs,
                                    endsAtMs,
                                    coverBase64,
                                    questions.toList(),
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("exam_editor_save_button"),
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("جارٍ الحفظ…", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("حفظ الامتحان", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .widthIn(max = 780.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "ed_basic") {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text("المعلومات الأساسية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    label = { Text("عنوان الامتحان") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = subject,
                                    onValueChange = { subject = it },
                                    label = { Text("المادة") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = description,
                                    onValueChange = { description = it },
                                    label = { Text("وصف مختصر (اختياري)") },
                                    maxLines = 3,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = timeLimitText,
                                        onValueChange = { timeLimitText = it.filter(Char::isDigit).take(3) },
                                        label = { Text("المدة (دقيقة)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedTextField(
                                        value = passingText,
                                        onValueChange = { passingText = it.filter(Char::isDigit).take(3) },
                                        label = { Text("النجاح (%)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (courses.isNotEmpty()) {
                                    Text("ربط بكورس (اختياري):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        FilterChip(
                                            selected = selectedCourseId.isBlank(),
                                            onClick = { selectedCourseId = "" },
                                            label = { Text("عام") },
                                        )
                                        courses.take(10).forEach { c ->
                                            FilterChip(
                                                selected = selectedCourseId == c.id,
                                                onClick = { selectedCourseId = c.id },
                                                label = { Text(c.title.take(18)) },
                                            )
                                        }
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "نظام المحاولات المسموحة للطالب",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        listOf(
                                            1 to "مرة واحدة فقط 🔒",
                                            2 to "محاولتين",
                                            3 to "3 محاولات",
                                            0 to "مفتوح بدون حد",
                                        ).forEach { (value, label) ->
                                            FilterChip(
                                                selected = maxAttempts == value,
                                                onClick = { maxAttempts = value },
                                                label = { Text(label) },
                                                modifier = Modifier.testTag("exam_editor_attempts_$value"),
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (maxAttempts == 1) Color(0xFFDC2626).copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = when (maxAttempts) {
                                                1 -> "عند اختيار «مرة واحدة فقط» لن يتمكن الطالب من الدخول أو التسليم مرة أخرى نهائياً بعد إنهاء محاولته (محمي من السيرفر)."
                                                0 -> "يمكن للطالب إعادة الامتحان بحرية."
                                                else -> "يُسمح للطالب بحد أقصى $maxAttempts محاولات فقط ثم يُغلق أمامه تلقائياً من السيرفر."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (maxAttempts == 1) Color(0xFFB91C1C) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(10.dp),
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("خلط ترتيب الأسئلة", style = MaterialTheme.typography.bodyMedium)
                                        Text("يظهر الترتيب مختلفاً لكل طالب لمنع الغش.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = shuffleQuestions, onCheckedChange = { shuffleQuestions = it })
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("خلط ترتيب الاختيارات", style = MaterialTheme.typography.bodyMedium)
                                        Text("يعيد ترتيب (أ، ب، ج، د) عشوائياً لكل محاولة.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = shuffleOptions, onCheckedChange = { shuffleOptions = it })
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("إظهار الإجابات الصحيحة بعد التسليم", style = MaterialTheme.typography.bodyMedium)
                                        Text("أوقفه إذا كان الامتحان ما زال مستمراً لباقي الطلاب.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = showAnswersAfterSubmit, onCheckedChange = { showAnswersAfterSubmit = it })
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("منشور للطلاب", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Switch(checked = published, onCheckedChange = { published = it })
                                }
                            }
                        }
                    }

                    item(key = "ed_cover") {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text("صورة غلاف الامتحان (اختياري)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (coverBase64.isNotBlank()) {
                                    ExamCoverImageBanner(
                                        coverBase64 = coverBase64,
                                        title = title.ifBlank { "الامتحان" },
                                        height = 148.dp,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            enabled = !isEncodingDraftImage,
                                            onClick = {
                                                pendingPickTarget = "cover"
                                                draftImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("exam_editor_change_cover"),
                                        ) {
                                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("تغيير الغلاف")
                                        }
                                        TextButton(
                                            onClick = { coverBase64 = "" },
                                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف صورة الغلاف", modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("إزالة")
                                        }
                                    }
                                } else {
                                    OutlinedButton(
                                        enabled = !isEncodingDraftImage,
                                        onClick = {
                                            pendingPickTarget = "cover"
                                            draftImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("exam_editor_pick_cover"),
                                    ) {
                                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("اختيار صورة غلاف للامتحان")
                                    }
                                }
                            }
                        }
                    }

                    item(key = "ed_access") {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text("التحكم في فتح وإغلاق الامتحان", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isClosed) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f) else Color(0xFF059669).copy(alpha = 0.1f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = null,
                                            tint = if (isClosed) MaterialTheme.colorScheme.error else Color(0xFF059669),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isClosed) "الامتحان مغلق حالياً" else "الامتحان مفتوح للطلاب",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = if (isClosed) "لن يتمكن الطلاب من الدخول أو التسليم" else "متاح حسب الموعد وكود الدخول",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(
                                            checked = isClosed,
                                            onCheckedChange = { isClosed = it },
                                            modifier = Modifier.testTag("exam_editor_closed_switch"),
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = accessCode,
                                        onValueChange = { accessCode = it.trim().take(32) },
                                        label = { Text("كود الدخول (اختياري)") },
                                        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).testTag("exam_editor_access_code"),
                                    )
                                    FilledTonalButton(
                                        onClick = { accessCode = generateRandomExamCode(6) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(52.dp),
                                    ) {
                                        Text("توليد")
                                    }
                                }
                                ExamSchedulePickerField(
                                    label = "موعد البداية (اختياري)",
                                    epochMs = startsAtMs,
                                    onPick = {
                                        startsAtMs = it
                                        scheduleError = if (endsAtMs > 0L && endsAtMs <= it) {
                                            "موعد الانتهاء يجب أن يكون بعد موعد البداية."
                                        } else null
                                    },
                                    onClear = {
                                        startsAtMs = 0L
                                        scheduleError = null
                                    },
                                    testTag = "exam_editor_pick_start",
                                )
                                ExamSchedulePickerField(
                                    label = "موعد الانتهاء (اختياري)",
                                    epochMs = endsAtMs,
                                    onPick = {
                                        endsAtMs = it
                                        scheduleError = if (startsAtMs > 0L && it <= startsAtMs) {
                                            "موعد الانتهاء يجب أن يكون بعد موعد البداية."
                                        } else null
                                    },
                                    onClear = {
                                        endsAtMs = 0L
                                        scheduleError = null
                                    },
                                    testTag = "exam_editor_pick_end",
                                )
                                if (scheduleError != null) {
                                    Text(scheduleError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            } else {
                // Tab 1: Questions List + Add/Edit Form
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .widthIn(max = 780.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Add / Edit Question Form
                    item(key = "ed_question_form") {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (editingQuestionIndex != null) "تعديل السؤال رقم ${editingQuestionIndex!! + 1}" else "إضافة سؤال جديد",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (editingQuestionIndex != null) {
                                        TextButton(onClick = resetDraft) { Text("إلغاء التعديل") }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = !qDraftEssay, onClick = { qDraftEssay = false }, label = { Text("اختياري") })
                                    FilterChip(selected = qDraftEssay, onClick = { qDraftEssay = true }, label = { Text("مقالي") })
                                }
                                OutlinedTextField(
                                    value = qDraftText,
                                    onValueChange = { qDraftText = it },
                                    label = { Text("نص السؤال") },
                                    minLines = 2,
                                    maxLines = 5,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (qDraftImageBase64.isNotBlank()) {
                                    QuestionHeaderImage(imageBase64 = qDraftImageBase64, maxHeight = 160.dp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            enabled = !isEncodingDraftImage,
                                            onClick = {
                                                pendingPickTarget = "question"
                                                draftImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                        ) {
                                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("تغيير صورة السؤال")
                                        }
                                        TextButton(
                                            onClick = { qDraftImageBase64 = "" },
                                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف صورة السؤال", modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("إزالة")
                                        }
                                    }
                                } else {
                                    OutlinedButton(
                                        enabled = !isEncodingDraftImage,
                                        onClick = {
                                            pendingPickTarget = "question"
                                            draftImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("exam_editor_pick_question_image"),
                                    ) {
                                        if (isEncodingDraftImage) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            Spacer(Modifier.width(6.dp))
                                            Text("جارٍ ضغط الصورة…")
                                        } else {
                                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("إرفاق صورة للسؤال (اختياري)")
                                        }
                                    }
                                }
                                if (draftImageError != null) {
                                    Text(draftImageError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                                }
                                if (qDraftEssay) {
                                    OutlinedTextField(
                                        value = qDraftModelAns,
                                        onValueChange = { qDraftModelAns = it },
                                        label = { Text("الإجابة النموذجية (لتصحيح الـ AI / المدرس)") },
                                        minLines = 2,
                                        maxLines = 4,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    listOf(
                                        0 to (qDraftOpt0 to { v: String -> qDraftOpt0 = v }),
                                        1 to (qDraftOpt1 to { v: String -> qDraftOpt1 = v }),
                                        2 to (qDraftOpt2 to { v: String -> qDraftOpt2 = v }),
                                        3 to (qDraftOpt3 to { v: String -> qDraftOpt3 = v }),
                                    ).forEach { (i, pair) ->
                                        val optImg = qDraftOptImages[i]
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                RadioButton(selected = qDraftCorrect == i, onClick = { qDraftCorrect = i })
                                                OutlinedTextField(
                                                    value = pair.first,
                                                    onValueChange = pair.second,
                                                    label = { Text("اختيار ${i + 1}") },
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.weight(1f),
                                                )
                                                IconButton(
                                                    enabled = !isEncodingDraftImage,
                                                    onClick = {
                                                        pendingPickTarget = "opt_$i"
                                                        draftImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                    },
                                                    modifier = Modifier.testTag("exam_editor_pick_opt_image_$i"),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.AddPhotoAlternate,
                                                        contentDescription = "إرفاق صورة للاختيار ${i + 1}",
                                                        tint = if (optImg.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            if (optImg.isNotBlank()) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(start = 44.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    QuestionHeaderImage(
                                                        imageBase64 = optImg,
                                                        maxHeight = 84.dp,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    IconButton(onClick = { qDraftOptImages[i] = "" }) {
                                                        Icon(
                                                            Icons.Filled.DeleteOutline,
                                                            contentDescription = "حذف صورة الاختيار ${i + 1}",
                                                            tint = MaterialTheme.colorScheme.error,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = qDraftPoints,
                                        onValueChange = { qDraftPoints = it.filter(Char::isDigit).take(2) },
                                        label = { Text("الدرجة") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.width(96.dp),
                                    )
                                    FilledTonalButton(
                                        enabled = !isEncodingDraftImage,
                                        onClick = {
                                            if (qDraftText.isBlank()) return@FilledTonalButton
                                            val rawTexts = listOf(qDraftOpt0, qDraftOpt1, qDraftOpt2, qDraftOpt3)
                                            val paired = rawTexts.mapIndexedNotNull { idx, txt ->
                                                val cleanTxt = txt.trim()
                                                val img = qDraftOptImages[idx]
                                                if (cleanTxt.isNotBlank() || img.isNotBlank()) {
                                                    (cleanTxt.ifBlank { "صورة ${idx + 1}" }) to img
                                                } else null
                                            }
                                            if (!qDraftEssay && paired.size < 2) return@FilledTonalButton
                                            val finalOpts = if (qDraftEssay) emptyList() else paired.map { it.first }
                                            val finalOptImgs = if (qDraftEssay) emptyList() else paired.map { it.second }
                                            val remappedCorrect = if (qDraftEssay) {
                                                0
                                            } else {
                                                val rawCorrectIdx = qDraftCorrect.coerceIn(0, 3)
                                                var mapped = 0
                                                var seen = 0
                                                rawTexts.forEachIndexed { idx, txt ->
                                                    val present = txt.trim().isNotBlank() || qDraftOptImages[idx].isNotBlank()
                                                    if (idx == rawCorrectIdx && present) mapped = seen
                                                    if (present) seen += 1
                                                }
                                                mapped.coerceIn(0, (finalOpts.size - 1).coerceAtLeast(0))
                                            }
                                            val targetIdx = editingQuestionIndex
                                            val updatedQ = ExamQuestion(
                                                id = if (targetIdx != null) {
                                                    questions[targetIdx].id
                                                } else {
                                                    "q_${questions.size + 1}_${System.currentTimeMillis() % 1000}"
                                                },
                                                type = if (qDraftEssay) ExamQuestionType.ESSAY.key else ExamQuestionType.MCQ.key,
                                                question = qDraftText.trim(),
                                                options = finalOpts,
                                                correctIndex = remappedCorrect,
                                                modelAnswer = qDraftModelAns.trim(),
                                                points = (qDraftPoints.toIntOrNull() ?: 1).coerceIn(1, 100),
                                                imageBase64 = qDraftImageBase64,
                                                optionImages = if (finalOptImgs.any { it.isNotBlank() }) finalOptImgs else emptyList(),
                                                keyPoints = if (targetIdx != null) questions[targetIdx].keyPoints else emptyList(),
                                                explanation = if (targetIdx != null) questions[targetIdx].explanation else "",
                                            )
                                            if (targetIdx != null && targetIdx in questions.indices) {
                                                questions[targetIdx] = updatedQ
                                            } else {
                                                questions.add(updatedQ)
                                            }
                                            resetDraft()
                                            saveSizeWarning = null
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp),
                                    ) {
                                        Icon(if (editingQuestionIndex != null) Icons.Filled.Save else Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (editingQuestionIndex != null) "تحديث السؤال" else "إضافة السؤال")
                                    }
                                }
                            }
                        }
                    }

                    item(key = "ed_list_header") {
                        Text(
                            text = "الأسئلة المضافة (${questions.size} • $totalPoints درجة)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (questions.isEmpty()) {
                        item(key = "ed_empty") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "لم تُضف أسئلة بعد — استخدم النموذج بالأعلى لإضافة أول سؤال.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    } else {
                        itemsIndexed(questions, key = { idx, q -> "${q.id}_$idx" }) { idx, q ->
                            val hasAnyImg = q.imageBase64.isNotBlank() || q.imageUrl.isNotBlank() || q.optionImages.any { it.isNotBlank() }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(
                                    width = if (editingQuestionIndex == idx) 2.dp else 1.dp,
                                    color = if (editingQuestionIndex == idx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = "${idx + 1}. [${q.typeEnum.labelAr}] ${q.question}" + if (hasAnyImg) " 📷" else "",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${q.points} درجة" + if (!q.isEssay) " • ${q.options.size} اختيارات" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        IconButton(
                                            enabled = idx > 0,
                                            onClick = {
                                                val item = questions.removeAt(idx)
                                                questions.add(idx - 1, item)
                                            },
                                        ) {
                                            Icon(Icons.Filled.ArrowUpward, contentDescription = "تحريك لأعلى", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            enabled = idx < questions.lastIndex,
                                            onClick = {
                                                val item = questions.removeAt(idx)
                                                questions.add(idx + 1, item)
                                            },
                                        ) {
                                            Icon(Icons.Filled.ArrowDownward, contentDescription = "تحريك لأسفل", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                editingQuestionIndex = idx
                                                qDraftEssay = q.isEssay
                                                qDraftText = q.question
                                                qDraftModelAns = q.modelAnswer
                                                qDraftPoints = q.points.toString()
                                                qDraftImageBase64 = q.imageBase64
                                                qDraftCorrect = q.correctIndex.coerceIn(0, 3)
                                                qDraftOpt0 = q.options.getOrNull(0).orEmpty()
                                                qDraftOpt1 = q.options.getOrNull(1).orEmpty()
                                                qDraftOpt2 = q.options.getOrNull(2).orEmpty()
                                                qDraftOpt3 = q.options.getOrNull(3).orEmpty()
                                                for (i in 0..3) {
                                                    qDraftOptImages[i] = q.optionImages.getOrNull(i).orEmpty()
                                                }
                                            },
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = "تعديل السؤال", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(
                                            onClick = {
                                                if (editingQuestionIndex == idx) resetDraft()
                                                questions.removeAt(idx)
                                            },
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = "حذف سؤال", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
