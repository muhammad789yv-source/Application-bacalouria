package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.QuizDifficulty
import com.example.data.VideoCourse

private val QUICK_SUBJECTS = listOf("فيزياء", "كيمياء", "أحياء", "رياضيات", "عربي", "إنجليزي")

@Composable
fun AiExamGeneratorScreen(
    courses: List<VideoCourse>,
    initialCourseId: String,
    isGenerating: Boolean,
    generationStatus: String = "",
    generationProgress: Pair<Int, Int> = 0 to 0,
    onDismiss: () -> Unit,
    onGenerate: (
        subject: String,
        title: String,
        mcqCount: Int,
        essayCount: Int,
        text: String,
        bytes: ByteArray?,
        mime: String,
        bitmap: Bitmap?,
        courseId: String,
        difficulty: QuizDifficulty,
        fastMode: Boolean,
        topicHint: String,
    ) -> Unit,
) {
    Dialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = !isGenerating,
            dismissOnClickOutside = false,
        ),
    ) {
        BackHandler(enabled = !isGenerating) { onDismiss() }

        val context = LocalContext.current
        var title by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf("فيزياء") }
        var topicHint by remember { mutableStateOf("") }
        var mcqCountText by remember { mutableStateOf("7") }
        var essayCountText by remember { mutableStateOf("2") }
        var difficulty by remember { mutableStateOf(QuizDifficulty.MEDIUM) }
        var fastMode by remember { mutableStateOf(true) }
        var extraText by remember { mutableStateOf("") }
        var pickedFileName by remember { mutableStateOf("") }
        var pickedMime by remember { mutableStateOf("") }
        var pickedBytes by remember { mutableStateOf<ByteArray?>(null) }
        var pickedBitmap by remember { mutableStateOf<Bitmap?>(null) }
        var fileError by remember { mutableStateOf<String?>(null) }

        val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            fileError = null
            runCatching {
                val mime = context.contentResolver.getType(uri).orEmpty()
                var displayName = "ملف مرفق"
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && c.moveToFirst()) displayName = c.getString(idx) ?: displayName
                }
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("تعذر قراءة الملف.")
                if (rawBytes.size > 15 * 1024 * 1024) {
                    throw IllegalArgumentException("حجم الملف أكبر من 15 ميجابايت — اختر ملفاً أصغر.")
                }
                pickedFileName = displayName
                pickedMime = mime
                when {
                    mime.startsWith("image/") -> {
                        pickedBitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                        pickedBytes = null
                    }
                    mime.startsWith("text/") || displayName.endsWith(".txt", ignoreCase = true) -> {
                        extraText = rawBytes.toString(Charsets.UTF_8).take(18_000)
                        pickedBytes = null
                        pickedBitmap = null
                    }
                    else -> {
                        pickedBytes = rawBytes
                        pickedBitmap = null
                    }
                }
            }.onFailure { err ->
                fileError = err.message ?: "تعذر قراءة الملف."
            }
        }

        val canGenerate = !isGenerating && (
            pickedBytes != null ||
                pickedBitmap != null ||
                extraText.isNotBlank() ||
                topicHint.isNotBlank() ||
                title.isNotBlank()
            ) && ((mcqCountText.toIntOrNull() ?: 0) + (essayCountText.toIntOrNull() ?: 0) > 0)

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(Color(0xFF4F46E5), Color(0xFF0284C7))))
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss, enabled = !isGenerating) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "رجوع", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "مولّد الامتحانات الذكي",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (fastMode) "وضع سريع ⚡ مع بث حي للأسئلة" else "وضع دقة عالية 🎯 لتحليل الملفات المعقدة",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFFDE047), modifier = Modifier.size(22.dp))
                        }
                    }
                }
            },
            bottomBar = {
                Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AnimatedVisibility(visible = isGenerating) {
                            val (found, total) = generationProgress
                            val pct = if (total > 0) (found.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = generationStatus.ifBlank { "جارٍ التوليد…" },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (total > 0) {
                                        Text(
                                            text = "$found / $total",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                if (found > 0 && total > 0) {
                                    LinearProgressIndicator(
                                        progress = { pct },
                                        modifier = Modifier.fillMaxWidth().height(6.dp),
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(6.dp))
                                }
                            }
                        }
                        Button(
                            enabled = canGenerate,
                            onClick = {
                                val mcq = (mcqCountText.toIntOrNull() ?: 5).coerceIn(0, 25)
                                val essay = (essayCountText.toIntOrNull() ?: 2).coerceIn(0, 15)
                                onGenerate(
                                    subject.ifBlank { "عام" },
                                    title.trim(),
                                    mcq,
                                    essay,
                                    extraText.trim(),
                                    pickedBytes,
                                    pickedMime,
                                    pickedBitmap,
                                    initialCourseId,
                                    difficulty,
                                    fastMode,
                                    topicHint.trim(),
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("ai_exam_generate_submit_button"),
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("جارٍ إنشاء الامتحان…", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("توليد الامتحان الآن", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .widthIn(max = 780.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Speed Mode Selector
                item(key = "ai_speed_mode") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SpeedModeOptionCard(
                            selected = fastMode,
                            title = "وضع سريع ⚡",
                            subtitle = "توليد خلال ثوانٍ",
                            accent = Color(0xFF059669),
                            icon = { Icon(Icons.Filled.Bolt, contentDescription = null, tint = if (fastMode) Color(0xFF059669) else MaterialTheme.colorScheme.onSurfaceVariant) },
                            onClick = { fastMode = true },
                            modifier = Modifier.weight(1f),
                        )
                        SpeedModeOptionCard(
                            selected = !fastMode,
                            title = "دقة عالية 🎯",
                            subtitle = "للملفات والصور المعقدة",
                            accent = Color(0xFF4F46E5),
                            icon = { Icon(Icons.Filled.TrackChanges, contentDescription = null, tint = if (!fastMode) Color(0xFF4F46E5) else MaterialTheme.colorScheme.onSurfaceVariant) },
                            onClick = { fastMode = false },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Core Info Card
                item(key = "ai_core_info") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("بيانات الامتحان", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("عنوان الامتحان") },
                                placeholder = { Text("مثال: اختبار الفصل الأول فيزياء") },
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
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                QUICK_SUBJECTS.forEach { s ->
                                    FilterChip(
                                        selected = subject == s,
                                        onClick = { subject = s },
                                        label = { Text(s) },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = topicHint,
                                onValueChange = { topicHint = it },
                                label = { Text("الدرس أو المحور (يعمل حتى بدون ملف!)") },
                                placeholder = { Text("مثال: قانون أوم وتوصيل المقاومات") },
                                maxLines = 2,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // Questions & Difficulty Card
                item(key = "ai_counts") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("عدد الأسئلة ومستوى الصعوبة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "سريع (5+1)" to ("5" to "1"),
                                    "متوازن (7+2)" to ("7" to "2"),
                                    "شامل (12+3)" to ("12" to "3"),
                                    "اختياري (10)" to ("10" to "0"),
                                ).forEach { (label, pair) ->
                                    FilterChip(
                                        selected = mcqCountText == pair.first && essayCountText == pair.second,
                                        onClick = {
                                            mcqCountText = pair.first
                                            essayCountText = pair.second
                                        },
                                        label = { Text(label) },
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = mcqCountText,
                                    onValueChange = { mcqCountText = it.filter(Char::isDigit).take(2) },
                                    label = { Text("عدد الاختياري") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = essayCountText,
                                    onValueChange = { essayCountText = it.filter(Char::isDigit).take(2) },
                                    label = { Text("عدد المقالي") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Text("مستوى الصعوبة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QuizDifficulty.entries.forEach { d ->
                                    FilterChip(
                                        selected = difficulty == d,
                                        onClick = { difficulty = d },
                                        label = { Text(d.labelAr) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Source Content Card
                item(key = "ai_source") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("المصدر (اختياري عند كتابة الموضوع)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (pickedFileName.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = pickedFileName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = {
                                                pickedFileName = ""
                                                pickedMime = ""
                                                pickedBytes = null
                                                pickedBitmap = null
                                            },
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "إزالة الملف")
                                        }
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    enabled = !isGenerating,
                                    onClick = { filePicker.launch(arrayOf("application/pdf", "image/*", "text/plain")) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("ai_exam_pick_file_button"),
                                ) {
                                    Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("إرفاق ملف (PDF / صورة صفحة / TXT)")
                                }
                            }
                            if (fileError != null) {
                                Text(fileError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedTextField(
                                value = extraText,
                                onValueChange = { extraText = it },
                                label = { Text("أو الصق محتوى الدرس / ملاحظات إضافية") },
                                minLines = 3,
                                maxLines = 7,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedModeOptionCard(
    selected: Boolean,
    title: String,
    subtitle: String,
    accent: Color,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        ),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            icon()
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
