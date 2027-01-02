package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessage
import com.example.ui.components.MarkdownText
import com.example.ui.components.cleanAiTextForCopyOrSpeech

/**
 * Read-only bottom half panel for Split View inside "موقعي".
 * Keeps the external website visible above while displaying the AI solution and runnable code
 * below so students never have to close/reopen or forget code lines — without injecting or
 * auto-submitting anything into the external account.
 */
@Suppress("DEPRECATION")
@Composable
fun AiWebsiteSplitPanel(
    messages: List<ChatMessage>,
    isLoading: Boolean,
    detectedCount: Int,
    onSolveAll: () -> Unit,
    onSolveNewLesson: () -> Unit = onSolveAll,
    onCancelStreaming: () -> Unit = {},
    onExpandFull: () -> Unit,
    onFinishAndWipeSession: () -> Unit,
    onNotify: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val visibleMessages = remember(messages) {
        messages.filter { it.id != "website_welcome" && (!it.isUser || it.text.isNotBlank()) }
    }
    val latestReply = remember(messages, isLoading) {
        if (isLoading) null
        else messages.lastOrNull {
            !it.isUser && !it.isStreaming && it.id != "website_welcome" && it.text.isNotBlank()
        }
    }
    val extractedCodes = remember(latestReply?.id, latestReply?.text) {
        latestReply?.text?.let(::extractWebsiteCodeBlocks).orEmpty()
    }

    LaunchedEffect(visibleMessages.size, visibleMessages.lastOrNull()?.text?.length) {
        if (visibleMessages.isNotEmpty()) {
            listState.scrollToItem(visibleMessages.lastIndex)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))

            // Compact split header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoFixHigh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (detectedCount > 0) "عرض مقسّم • $detectedCount أسئلة" else "عرض مقسّم للحل والكود",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isLoading) {
                    IconButton(
                        onClick = onCancelStreaming,
                        modifier = Modifier.testTag("ai_website_split_stop_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Stop,
                            contentDescription = "إيقاف الرد",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    IconButton(
                        onClick = onSolveAll,
                        modifier = Modifier.testTag("ai_website_split_solve_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoFixHigh,
                            contentDescription = "حل كل الأسئلة تلقائياً",
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
                IconButton(
                    onClick = onExpandFull,
                    modifier = Modifier.testTag("ai_website_split_expand_button"),
                ) {
                    Icon(Icons.Filled.OpenInFull, contentDescription = "فتح المساعد بملء الشاشة")
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("ai_website_split_close_button"),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق العرض المقسّم")
                }
            }

            // Quick copy & finish strip
            if (latestReply != null) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(cleanAiTextForCopyOrSpeech(latestReply.text)))
                                onNotify("تم نسخ الحل بالكامل")
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("نسخ الحل", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (extractedCodes.isNotEmpty()) {
                        item {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(extractedCodes.joinToString("\n\n")))
                                    onNotify(
                                        if (extractedCodes.size > 1) "تم نسخ ${extractedCodes.size} أكواد"
                                        else "تم نسخ الكود",
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (extractedCodes.size > 1) "نسخ الأكواد (${extractedCodes.size})" else "نسخ الكود",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = onSolveNewLesson,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_website_split_next_lesson_button"),
                        ) {
                            Icon(
                                Icons.Filled.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "درس جديد (حل)",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = onFinishAndWipeSession,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "إنهاء ومسح",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            // Scrollable answers right next to the live website
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (visibleMessages.isEmpty()) {
                    item {
                        Text(
                            text = "اضغط أيقونة الحل التلقائي فوق عشان تظهر الإجابات والأكواد هنا وإنت شايف الصفحة قدامك.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                }
                items(visibleMessages, key = { it.id }) { msg ->
                    if (!msg.isUser) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                if (msg.isStreaming && msg.text.isBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Text(
                                            text = "جاري تجهيز الحل بسرعة...",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            }
                        }
                    }
                }
            }
        }
    }
}

private val WEBSITE_FENCED_CODE_REGEX = Regex("```[a-zA-Z0-9+#_-]*\\s*\\n([\\s\\S]*?)```")

internal fun extractWebsiteCodeBlocks(markdown: String): List<String> =
    WEBSITE_FENCED_CODE_REGEX.findAll(markdown)
        .map { it.groupValues[1].trim() }
        .filter { it.isNotEmpty() }
        .toList()
