package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiRepository
import com.example.data.AiStudyMode
import com.example.data.ChatMessage
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.util.UUID

private data class PdfQuickAction(val label: String, val prompt: String)

private val PDF_QUICK_ACTIONS = listOf(
    PdfQuickAction(
        label = "لخّص الصفحة",
        prompt = "لخّص محتوى هذه الصفحة من الكتاب في نقاط واضحة ومنظمة مناسبة لمراجعة البكالوريا.",
    ),
    PdfQuickAction(
        label = "اشرح ببساطة",
        prompt = "اشرح المفاهيم الموجودة في هذه الصفحة بأسلوب سهل ومبسط مع أمثلة توضيحية.",
    ),
    PdfQuickAction(
        label = "أسئلة تدريبية",
        prompt = "استخرج 5 أسئلة تدريبية متوقعة (اختيار من متعدد مع الإجابة الصحيحة) من هذه الصفحة.",
    ),
    PdfQuickAction(
        label = "حل المسائل",
        prompt = "حل الأسئلة أو التمارين الموجودة في هذه الصفحة خطوة بخطوة مع توضيح القانون المستخدم.",
    ),
    PdfQuickAction(
        label = "أهم القوانين",
        prompt = "استخرج كل القوانين والتعريفات والمصطلحات المهمة من هذه الصفحة في قائمة مركزة للحفظ.",
    ),
    PdfQuickAction(
        label = "خريطة ذهنية",
        prompt = "رتب أفكار هذه الصفحة على شكل خريطة ذهنية نصية متدرجة تساعدني على التذكر السريع.",
    ),
    PdfQuickAction(
        label = "أسئلة مقالية",
        prompt = "اقترح 3 أسئلة مقالية بأسلوب امتحان البكالوريا من هذه الصفحة مع الإجابة النموذجية والنقاط الأساسية لكل سؤال.",
    ),
    PdfQuickAction(
        label = "ترجمة وشرح",
        prompt = "ترجم أي مصطلحات أو نصوص أجنبية في هذه الصفحة إلى العربية مع شرح مبسط لكل مصطلح.",
    ),
)

/**
 * In-reader AI companion bottom sheet powered directly by [AiRepository] (Firebase AI Logic).
 * Automatically attaches the currently displayed PDF page bitmap so Gemini can read, summarize,
 * explain, solve problems, and quiz the student on the exact page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfAiSheet(
    aiRepository: AiRepository,
    bookTitle: String,
    subject: String?,
    pageNumber: Int,
    pageCount: Int,
    pageBitmap: Bitmap?,
    onDismiss: () -> Unit,
    onContinueInFullAi: ((String) -> Unit)? = null,
    onSaveToVault: ((title: String, body: String, subject: String) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    val messages = remember { mutableStateListOf<ChatMessage>() }
    var draft by remember { mutableStateOf("") }
    var isStreaming by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var lastFailedPrompt by remember { mutableStateOf<String?>(null) }
    var streamJob by remember { mutableStateOf<Job?>(null) }
    var copiedMessageId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { streamJob?.cancel() }
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun sendPrompt(rawPrompt: String) {
        val clean = rawPrompt.trim()
        if (clean.isEmpty() || isStreaming) return
        errorText = null
        lastFailedPrompt = null

        val contextHeader = buildString {
            append("[صفحة $pageNumber")
            if (pageCount > 0) append("/$pageCount")
            append(" من «$bookTitle»")
            if (!subject.isNullOrBlank()) append(" - $subject")
            append("]")
        }
        val fullPrompt = "$contextHeader\n$clean"

        // Snapshot history before adding placeholder AI message
        val historySnapshot = messages.toList()
        val historyContent = historySnapshot
            .filter { it.text.isNotBlank() }
            .map { msg ->
                content(if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }
        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = clean,
            hasImage = pageBitmap != null,
        )
        val aiMsgId = UUID.randomUUID().toString()
        val aiPlaceholder = ChatMessage(
            id = aiMsgId,
            isUser = false,
            text = "",
        )
        messages.add(userMsg)
        messages.add(aiPlaceholder)
        draft = ""
        isStreaming = true

        val safeBitmapCopy = runCatching {
            pageBitmap?.takeIf { !it.isRecycled }?.let { bmp ->
                bmp.copy(Bitmap.Config.ARGB_8888, false)
            }
        }.getOrNull()

        streamJob?.cancel()
        streamJob = scope.launch {
            var latestText = ""
            try {
                aiRepository.streamChatReply(
                    history = historyContent,
                    userMessage = fullPrompt,
                    studyMode = AiStudyMode.EXPLAIN,
                    imageBitmap = safeBitmapCopy,
                    // الصورة بتروح للموديل القوي؛ السرعة هنا بتاكل دقة قراءة النص الممسوح.
                    fastMode = safeBitmapCopy == null,
                ).catch { err ->
                    throw err
                }.collect { accumulated ->
                    latestText = accumulated
                    val idx = messages.indexOfFirst { it.id == aiMsgId }
                    if (idx >= 0) {
                        messages[idx] = messages[idx].copy(text = accumulated)
                    }
                }
                if (latestText.isBlank()) {
                    messages.removeAll { it.id == aiMsgId }
                    errorText = "لم يصل رد من المساعد الذكي. جرّب المحاولة مرة أخرى."
                    lastFailedPrompt = clean
                }
            } catch (e: CancellationException) {
                val idx = messages.indexOfFirst { it.id == aiMsgId }
                if (idx >= 0 && messages[idx].text.isBlank()) {
                    messages.removeAt(idx)
                }
                throw e
            } catch (e: Exception) {
                val idx = messages.indexOfFirst { it.id == aiMsgId }
                if (idx >= 0 && messages[idx].text.isBlank()) {
                    messages.removeAt(idx)
                }
                errorText = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "حدث خطأ أثناء الاتصال بالمساعد الذكي."
                lastFailedPrompt = clean
            } finally {
                isStreaming = false
                runCatching { safeBitmapCopy?.recycle() }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            streamJob?.cancel()
            onDismiss()
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 640.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "المساعد الذكي للكتاب",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    val pct = if (pageCount > 0) ((pageNumber * 100) / pageCount).coerceIn(0, 100) else 0
                    Text(
                        text = "يقرأ صفحة $pageNumber${if (pageCount > 0) " من $pageCount ($pct%)" else ""} • $bookTitle",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            streamJob?.cancel()
                            messages.clear()
                            errorText = null
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "مسح محادثة القارئ",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق المساعد")
                }
            }

            // One-tap quick action chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(PDF_QUICK_ACTIONS) { action ->
                    AssistChip(
                        onClick = { sendPrompt(action.prompt) },
                        enabled = !isStreaming,
                        label = {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        modifier = Modifier.testTag("pdf_ai_chip_${action.label}"),
                    )
                }
            }

            HorizontalDivider()

            // Conversation list
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (messages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "اسألني أي شيء عن هذه الصفحة!",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "أستطيع قراءة الصفحة الحالية مباشرة: تلخيصها، شرح القوانين، حل المسائل خطوة بخطوة، أو عمل أسئلة اختبار لك.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            val isUser = msg.isUser
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(
                                        topStart = 18.dp,
                                        topEnd = 18.dp,
                                        bottomStart = if (isUser) 18.dp else 4.dp,
                                        bottomEnd = if (isUser) 4.dp else 18.dp,
                                    ),
                                    color = if (isUser) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    },
                                    border = if (!isUser) {
                                        BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                                    } else null,
                                    modifier = Modifier.fillMaxWidth(if (isUser) 0.86f else 0.96f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (isUser) {
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                        } else if (msg.text.isBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                )
                                                Text(
                                                    text = "جاري قراءة الصفحة وتحليلها...",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        } else {
                                            MarkdownText(
                                                text = msg.text,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                TextButton(
                                                    onClick = {
                                                        clipboard.setText(AnnotatedString(msg.text))
                                                        copiedMessageId = msg.id
                                                    },
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.ContentCopy,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (copiedMessageId == msg.id) "تم النسخ" else "نسخ",
                                                        style = MaterialTheme.typography.labelSmall,
                                                    )
                                                }
                                                if (onSaveToVault != null) {
                                                    TextButton(
                                                        onClick = {
                                                            onSaveToVault(
                                                                "$bookTitle - ص$pageNumber",
                                                                msg.text,
                                                                subject ?: "عام",
                                                            )
                                                        },
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Save,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(14.dp),
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("حفظ", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                                if (onContinueInFullAi != null) {
                                                    TextButton(
                                                        onClick = {
                                                            val handoff = "بخصوص «$bookTitle» (صفحة $pageNumber):\n${msg.text.take(600)}\nأكمل الشرح أو اعطني أسئلة إضافية."
                                                            onDismiss()
                                                            onContinueInFullAi(handoff)
                                                        },
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(14.dp),
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("المعلم الكامل", style = MaterialTheme.typography.labelSmall)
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

            // Error banner
            errorText?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        if (lastFailedPrompt != null) {
                            TextButton(onClick = { sendPrompt(lastFailedPrompt.orEmpty()) }) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("إعادة", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Composer
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 1000) draft = it },
                    placeholder = { Text("اسأل عن فقرة، قانون، أو سؤال في الصفحة...") },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pdf_ai_input"),
                )
                if (isStreaming) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("pdf_ai_stop_button"),
                        onClick = {
                            streamJob?.cancel()
                            isStreaming = false
                        },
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
                        color = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("pdf_ai_send_button"),
                        onClick = { if (draft.isNotBlank()) sendPrompt(draft) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "إرسال السؤال للمساعد الذكي",
                                tint = if (draft.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
