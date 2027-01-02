package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableStateListOf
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
 * Zero-screenshot automatic AI problem & chapter solver sheet overlaid on "موقعي".
 * Automatically displays all read-only detected questions (no password/form values ever touched)
 * and solves them all in order on one tap.
 */
@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiWebsiteSolverSheet(
    siteHost: String,
    platformKind: AiPlatformKind = AiPlatformKind.GENERAL,
    messages: List<ChatMessage>,
    isLoading: Boolean,
    error: String?,
    taskMode: AiWebsiteTaskMode,
    onSelectTaskMode: (AiWebsiteTaskMode) -> Unit,
    fastMode: Boolean,
    detectedInfo: AutoDetectedPageInfo?,
    capturedSnapshots: List<Bitmap>,
    onToggleFastMode: (Boolean) -> Unit,
    onSolveAllAutomatically: () -> Unit,
    onReadAndSolveNewChapter: () -> Unit,
    onRefreshScan: () -> Unit,
    onCaptureScreenOptional: () -> Unit,
    onRemoveSnapshot: (Int) -> Unit,
    onAttachPhotoBitmap: (Bitmap) -> Unit,
    onSend: (prompt: String, screenshots: List<Bitmap>, mode: AiWebsiteTaskMode) -> Unit,
    onRetry: () -> Unit,
    onCancelStreaming: () -> Unit,
    onResetChat: () -> Unit,
    onSpeak: (String) -> Unit,
    onSaveToVault: (String) -> Unit,
    onNotify: (String) -> Unit,
    onFinishAndWipeSession: (() -> Unit)? = null,
    onSwitchToSplitView: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    var showDetectedPreview by remember { mutableStateOf(false) }
    val reviewedQuestionIndices = remember(detectedInfo?.signature) { mutableStateListOf<Int>() }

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

    val quickPrompts = remember(taskMode, platformKind) {
        when {
            platformKind == AiPlatformKind.QUREO -> listOf(
                "حل كل أسئلة ومهام كيريو تلقائياً بالأكواد الكاملة",
                "ليه الكود مش بيعدي الاختبار؟ صحّحه سطراً بسطر",
                "اشرح الفصل ببساطة مع أمثلة Python / JavaScript",
            )
            platformKind == AiPlatformKind.SPRIX_FINANCIAL -> listOf(
                "حل كل أسئلة فصل الثقافة المالية تلقائياً بالحسابات",
                "احسب الناتج المالي خطوة بخطوة وتأكد من الأرقام",
                "لخّص الفصل في نقاط سريعة للتقييم الأسبوعي",
            )
            taskMode == AiWebsiteTaskMode.DEBUG_CODE -> listOf(
                "اكتشف الخطأ وصحّح الكود كامل مع حالات اختبار",
                "حسّن سرعة الكود واكتب الـ Time Complexity",
            )
            else -> listOf(
                "حل كل الأسئلة تلقائياً بالترتيب وراجع النواتج",
                "اشرح الدرس ده ببساطة مع مثال عملي",
                "لخّص أهم النقاط في 5 سطور للامتحان",
            )
        }
    }

    val usableDetected = detectedInfo?.takeIf { !it.isLoginPage }
    val detectedCount = usableDetected?.questionCount ?: 0
    val hasReadable = usableDetected != null && (usableDetected.questions.isNotEmpty() || usableDetected.content.isNotBlank())
    val lastCompletedReply = remember(messages, isLoading) {
        if (isLoading) null
        else messages.lastOrNull {
            !it.isUser && !it.isStreaming && it.id != "website_welcome" && it.text.isNotBlank()
        }
    }
    val extractedCodes = remember(lastCompletedReply?.id, lastCompletedReply?.text) {
        lastCompletedReply?.text?.let(::extractWebsiteCodeBlocks).orEmpty()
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
                            imageVector = Icons.Filled.AutoFixHigh,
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
                            text = "الحل التلقائي بدون تصوير",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        if (!usableDetected?.detectedLanguage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = usableDetected?.detectedLanguage.orEmpty().uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "${platformKind.badgeAr} • $siteHost • بدون تخزين",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onRefreshScan) {
                    Icon(Icons.Filled.Refresh, contentDescription = "إعادة فحص أسئلة الصفحة")
                }
                if (onSwitchToSplitView != null) {
                    IconButton(
                        onClick = onSwitchToSplitView,
                        modifier = Modifier.testTag("ai_website_split_view_toggle"),
                    ) {
                        Icon(
                            Icons.Filled.VerticalSplit,
                            contentDescription = "عرض مقسّم مع الموقع",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                IconButton(onClick = onResetChat) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "مسح المحادثة المؤقتة")
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق المساعد")
                }
            }

            // Live Auto-Detected Questions Banner (Hero zero-screenshot workflow!)
            if (hasReadable) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clickable {
                            if (usableDetected?.questions?.isNotEmpty() == true) {
                                showDetectedPreview = !showDetectedPreview
                            }
                        },
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = when {
                                    detectedCount > 1 -> "تم التعرّف تلقائياً على $detectedCount أسئلة (بدون بيانات خاصة)"
                                    detectedCount == 1 -> "تم التعرّف تلقائياً على سؤال/مهمة (بدون بيانات خاصة)"
                                    else -> "تم قراءة محتوى الصفحة تلقائياً (${usableDetected?.content?.length ?: 0} حرف)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (showDetectedPreview && usableDetected?.questions?.isNotEmpty() == true) {
                            Spacer(Modifier.height(6.dp))
                            val qList = usableDetected.questions.take(12)
                            val reviewedCount = reviewedQuestionIndices.count { it in qList.indices }
                            Text(
                                text = "قائمة المراجعة: تم إنجاز $reviewedCount من ${qList.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { if (qList.isNotEmpty()) reviewedCount.toFloat() / qList.size.toFloat() else 0f },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(4.dp))
                            qList.forEachIndexed { idx, q ->
                                val isChecked = idx in reviewedQuestionIndices
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (isChecked) reviewedQuestionIndices.remove(idx)
                                            else reviewedQuestionIndices.add(idx)
                                        },
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            if (checked && idx !in reviewedQuestionIndices) {
                                                reviewedQuestionIndices.add(idx)
                                            } else if (!checked) {
                                                reviewedQuestionIndices.remove(idx)
                                            }
                                        },
                                    )
                                    Text(
                                        text = "${idx + 1}. $q",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(
                                            alpha = if (isChecked) 0.55f else 0.95f,
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = onSolveAllAutomatically,
                            enabled = !isLoading,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ai_website_solve_all_auto_button"),
                        ) {
                            Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (detectedCount > 1) "حل كل الأسئلة ($detectedCount) تلقائياً الآن" else "حل الصفحة تلقائياً الآن",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Task mode selector strip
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
                    )
                }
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
                        selected = false,
                        enabled = !isLoading,
                        onClick = onReadAndSolveNewChapter,
                        leadingIcon = {
                            Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = { Text("فصل جديد (مسح وحل)", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("ai_website_next_chapter_chip"),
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
                                            text = "صورة إضافية مرفقة",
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
                                            text = if (elapsed == 0) "جاري حل كل الأسئلة بدقة..." else "جاري التحليل والمراجعة... (${elapsed}ث)",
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
                                            text = ZkActions.strip(msg.text),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                                if (!msg.isUser && !msg.isStreaming && msg.text.isNotBlank()) {
                                    Row(modifier = Modifier.padding(top = 4.dp)) {
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(cleanAiTextForCopyOrSpeech(ZkActions.strip(msg.text))))
                                                onNotify("تم نسخ الحل")
                                            },
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ الحل", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onSpeak(cleanAiTextForCopyOrSpeech(ZkActions.strip(msg.text))) }) {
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

                if (lastCompletedReply != null) {
                    item(key = "completion_summary_${lastCompletedReply.id}") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_website_completion_card"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = if (detectedCount > 1) {
                                                "خلصت حل أسئلة الصفحة ($detectedCount)!"
                                            } else {
                                                "خلصت الحل!"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                    Text(
                                        text = "راجع الإجابات وتأكد منها قبل إرسالها بنفسك — ولما تخلص تقدر تنهي وتمسح الجلسة بضغطة واحدة.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        item {
                                            OutlinedButton(
                                                onClick = {
                                                    clipboard.setText(
                                                        AnnotatedString(cleanAiTextForCopyOrSpeech(lastCompletedReply.text)),
                                                    )
                                                    onNotify("تم نسخ كل الحلول دفعة واحدة")
                                                },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("ai_website_copy_all_button"),
                                            ) {
                                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("نسخ كل الحل", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                        if (extractedCodes.isNotEmpty()) {
                                            item {
                                                OutlinedButton(
                                                    onClick = {
                                                        clipboard.setText(AnnotatedString(extractedCodes.joinToString("\n\n")))
                                                        onNotify(
                                                            if (extractedCodes.size > 1) {
                                                                "تم نسخ ${extractedCodes.size} أكواد جاهزة للتشغيل"
                                                            } else {
                                                                "تم نسخ الكود جاهزاً للتشغيل"
                                                            },
                                                        )
                                                    },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("ai_website_copy_codes_button"),
                                                ) {
                                                    Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        if (extractedCodes.size > 1) "نسخ الأكواد (${extractedCodes.size})" else "نسخ الكود",
                                                        style = MaterialTheme.typography.labelMedium,
                                                    )
                                                }
                                            }
                                        }
                                        item {
                                            Button(
                                                onClick = { (onFinishAndWipeSession ?: onDismiss)() },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("ai_website_finish_wipe_button"),
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("إنهاء ومسح الجلسة", style = MaterialTheme.typography.labelMedium)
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

            // Context-aware quick prompts (zero screenshots needed!)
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
                                onSend(prompt, capturedSnapshots, taskMode)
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

            // Optional attached images preview (only shown if student explicitly attaches one)
            if (capturedSnapshots.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(capturedSnapshots) { idx, bmp ->
                        Box {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "صورة اختيارية ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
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
                                        contentDescription = "حذف الصورة ${idx + 1}",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Composer (screenshots are purely optional backup icons)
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
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onCaptureScreenOptional) {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = "التقاط صورة اختياري للصفحات المصوّرة",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = "إرفاق صورة اختياري من المعرض",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = {
                            Text(
                                text = if (hasReadable) "اكتب «حل» أو سؤالك..." else "اكتب سؤالك...",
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
                    val canSend = input.isNotBlank() || hasReadable || capturedSnapshots.isNotEmpty()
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
                                    onSend(toSend, capturedSnapshots, taskMode)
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
