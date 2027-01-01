package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiWebsiteTaskMode
import com.example.data.ChatMessage
import com.example.ui.components.MarkdownText
import com.example.ui.components.cleanAiTextForCopyOrSpeech
import com.example.utils.decodeScaledBitmap
import kotlinx.coroutines.delay

/**
 * Ephemeral in-sheet AI coding & chapter task helper overlaid on top of "موقعي".
 * Keeps zero history in Firestore and attaches page content/screenshots strictly on explicit user tap.
 */
@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiWebsiteSolverSheet(
    siteHost: String,
    messages: List<ChatMessage>,
    isLoading: Boolean,
    error: String?,
    taskMode: AiWebsiteTaskMode,
    onSelectTaskMode: (AiWebsiteTaskMode) -> Unit,
    fastMode: Boolean,
    capturedSnapshots: List<Bitmap>,
    extractedPageText: String?,
    detectedLanguage: String?,
    onToggleFastMode: (Boolean) -> Unit,
    onCaptureScreen: () -> Unit,
    onRemoveSnapshot: (Int) -> Unit,
    onReadPageText: () -> Unit,
    onClearPageText: () -> Unit,
    onAttachPhotoBitmap: (Bitmap) -> Unit,
    onSend: (prompt: String, pageText: String?, screenshots: List<Bitmap>, mode: AiWebsiteTaskMode) -> Unit,
    onRetry: () -> Unit,
    onCancelStreaming: () -> Unit,
    onResetChat: () -> Unit,
    onSpeak: (String) -> Unit,
    onSaveToVault: (String) -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            decodeScaledBitmap(context, uri, maxDimension = 1568)?.let(onAttachPhotoBitmap)
        }
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.lastIndex)
        }
    }

    val quickPrompts = remember(taskMode) {
        when (taskMode) {
            AiWebsiteTaskMode.SOLVE_CHAPTER -> listOf(
                "حل كل أسئلة الفصل بالترتيب وراجع النواتج",
                "اعمل خطة حل سريعة لجميع مهام هذا الفصل",
                "استخرج أهم القوانين والأفكار قبل الحل",
            )
            AiWebsiteTaskMode.DEBUG_CODE -> listOf(
                "اكتشف الخطأ وصحّح الكود كامل مع حالات اختبار",
                "ليه الكود مش بيشتغل أو بيدي خطأ منطقي؟",
                "حسّن سرعة الكود واكتب الـ Time Complexity",
            )
            AiWebsiteTaskMode.EXPLAIN_SUMMARY -> listOf(
                "اشرح الدرس ده ببساطة مع مثال عملي",
                "لخّص أهم النقاط في 5 سطور للامتحان",
                "اعمل لي 3 أسئلة تدريب على الصفحة دي",
            )
            AiWebsiteTaskMode.SOLVE_PROBLEM -> listOf(
                "حل المسألة الظاهرة خطوة بخطوة وتأكد من الناتج",
                "اكتب الكود الكامل مع Dry Run والمخرجات",
                "اعطني تلميح ذكي الأول بدون الحل الكامل",
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 420.dp, max = 660.dp)
                .padding(bottom = 12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "مساعد البرمجة والفصول",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        if (!detectedLanguage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = detectedLanguage.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "$siteHost • دقة عالية • بدون تخزين",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onResetChat) {
                    Icon(
                        imageVector = Icons.Filled.DeleteSweep,
                        contentDescription = "مسح محادثة المساعد المؤقتة",
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق المساعد")
                }
            }

            // Task mode selector strip (حل مسألة / حل الفصل كامل / تصحيح كود / شرح وتلخيص)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(AiWebsiteTaskMode.entries) { mode ->
                    val modeIcon = when (mode) {
                        AiWebsiteTaskMode.SOLVE_PROBLEM -> Icons.Filled.AutoAwesome
                        AiWebsiteTaskMode.SOLVE_CHAPTER -> Icons.Filled.MenuBook
                        AiWebsiteTaskMode.DEBUG_CODE -> Icons.Filled.BugReport
                        AiWebsiteTaskMode.EXPLAIN_SUMMARY -> Icons.Filled.Code
                    }
                    FilterChip(
                        selected = taskMode == mode,
                        onClick = { onSelectTaskMode(mode) },
                        leadingIcon = {
                            Icon(modeIcon, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = {
                            Text(mode.labelAr, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        },
                        modifier = Modifier.testTag("ai_website_mode_${mode.name.lowercase()}"),
                    )
                }
            }

            // Action strip: Speed + Capture Screen (up to 3) + Read Chapter/Code Text
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    FilterChip(
                        selected = !fastMode,
                        onClick = { onToggleFastMode(!fastMode) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (fastMode) Icons.Filled.Bolt else Icons.Filled.Psychology,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        label = {
                            Text(if (fastMode) "سريع ⚡" else "أعلى دقة 🎯", style = MaterialTheme.typography.labelSmall)
                        },
                    )
                }
                item {
                    FilterChip(
                        selected = capturedSnapshots.isNotEmpty(),
                        onClick = onCaptureScreen,
                        leadingIcon = {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = {
                            Text(
                                text = if (capturedSnapshots.isEmpty()) "التقاط شاشة" else "إضافة لقطة (${capturedSnapshots.size}/3)",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        modifier = Modifier.testTag("ai_website_capture_screen_chip"),
                    )
                }
                item {
                    FilterChip(
                        selected = !extractedPageText.isNullOrBlank(),
                        onClick = onReadPageText,
                        leadingIcon = {
                            Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = {
                            Text("قراءة الفصل/الكود", style = MaterialTheme.typography.labelSmall)
                        },
                        modifier = Modifier.testTag("ai_website_read_text_chip"),
                    )
                }
            }

            // Messages area
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (msg.isUser) 18.dp else 4.dp,
                                bottomEnd = if (msg.isUser) 4.dp else 18.dp,
                            ),
                            color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.widthIn(max = 326.dp),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                if (msg.hasImage) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(bottom = 4.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Image,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "صور مرفقة للتحليل",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                                        )
                                    }
                                }
                                if (msg.isStreaming && msg.text.isBlank()) {
                                    var elapsed by remember(msg.id) { mutableIntStateOf(0) }
                                    LaunchedEffect(msg.id) {
                                        while (true) {
                                            delay(1000L)
                                            elapsed += 1
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Text(
                                            text = if (elapsed == 0) "جاري تحليل وحل المهمة بدقة..." else "جاري التحليل والمراجعة... (${elapsed}ث)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                } else if (msg.isUser) {
                                    SelectionContainer {
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    }
                                } else {
                                    SelectionContainer {
                                        MarkdownText(
                                            text = msg.text,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                                if (!msg.isUser && !msg.isStreaming && msg.text.isNotBlank()) {
                                    Row(modifier = Modifier.padding(top = 4.dp)) {
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(cleanAiTextForCopyOrSpeech(msg.text)))
                                                onNotify("تم نسخ الحل")
                                            },
                                        ) {
                                            Icon(
                                                Icons.Filled.ContentCopy,
                                                contentDescription = "نسخ الحل",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(onClick = { onSpeak(cleanAiTextForCopyOrSpeech(msg.text)) }) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = "قراءة الحل صوتياً",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(onClick = { onSaveToVault(cleanAiTextForCopyOrSpeech(msg.text)) }) {
                                            Icon(
                                                Icons.Filled.BookmarkAdd,
                                                contentDescription = "حفظ الحل فقط في محفوظاتي",
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!error.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedButton(
                                    onClick = onRetry,
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("إعادة", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // Context-aware quick prompts
            if (!isLoading) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(quickPrompts) { prompt ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                            modifier = Modifier.clickable {
                                onSend(prompt, extractedPageText, capturedSnapshots, taskMode)
                            },
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            // Multi-screenshot preview strip (user verifies every shot before sending!)
            if (capturedSnapshots.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(capturedSnapshots) { idx, bmp ->
                        Box {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "لقطة ${idx + 1} قبل الإرسال",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp),
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .minimumInteractiveComponentSize()
                                    .size(22.dp)
                                    .clickable { onRemoveSnapshot(idx) },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "حذف لقطة ${idx + 1}",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Preview of extracted non-form page text / code
            if (!extractedPageText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Filled.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "محتوى مرفق (${extractedPageText.length} حرف) — بدون حقول الإدخال وكلمات المرور",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = extractedPageText.replace('\n', ' ').take(110),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = onClearPageText) {
                            Icon(Icons.Filled.Close, contentDescription = "إزالة النص المرفق")
                        }
                    }
                }
            }

            // Composer
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = "إرفاق صورة مسألة أو كود من المعرض",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = {
                            Text(
                                text = when (taskMode) {
                                    AiWebsiteTaskMode.SOLVE_CHAPTER -> "اكتب: حل الفصل كامل أو رقم السؤال..."
                                    AiWebsiteTaskMode.DEBUG_CODE -> "الصق الكود أو اشرح الخطأ..."
                                    else -> "اكتب سؤالك أو المسألة..."
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        maxLines = 3,
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_website_solver_input"),
                    )
                    val canSend = input.isNotBlank() || capturedSnapshots.isNotEmpty() || !extractedPageText.isNullOrBlank()
                    if (isLoading) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { onCancelStreaming() },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = "إيقاف الرد",
                                    tint = MaterialTheme.colorScheme.onError,
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(enabled = canSend) {
                                    val toSend = input
                                    input = ""
                                    onSend(toSend, extractedPageText, capturedSnapshots, taskMode)
                                }
                                .testTag("ai_website_solver_send"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "إرسال",
                                    tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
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
