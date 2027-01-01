package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessage
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.utils.SafeUrl

/**
 * Validates and extracts web URLs safely for the ephemeral "موقعي" preview.
 * Only HTTP/HTTPS links are allowed; dangerous schemes (javascript:, file:, content:, data:, intent:) are blocked.
 */
object AiWebsiteUrlHelper {
    private val HTTP_URL_REGEX = Regex(
        pattern = """https?://[^\s<>"{}|\\^`\[\]]+""",
        option = RegexOption.IGNORE_CASE,
    )
    private val BARE_DOMAIN_REGEX = Regex(
        pattern = """^(?:[a-zA-Z0-9-]+\.)+[a-zA-Z]{2,}(?:/[^\s<>"{}|\\^`\[\]]*)?$""",
    )
    private val OPEN_VERB_DOMAIN_REGEX = Regex(
        pattern = """(?:افتح(?:لي)?|افتح\s+لي|شغ[ّ]?ل|عايز\s+افتح|وديني|open)\s+(?:موقع|لينك|اللينك|رابط|الرابط|صفحة)?\s*([^\s<>"{}|\\^`\[\]]+)""",
        option = RegexOption.IGNORE_CASE,
    )
    private val OPEN_COMMAND_PREFIX_REGEX = Regex(
        pattern = """^(?:من\s+فضلك\s+|ممكن\s+|لو\s+سمحت\s+)?(?:افتح(?:لي)?|افتح\s+لي|شغ[ّ]?ل|عايز\s+افتح|وديني|open)\b""",
        option = RegexOption.IGNORE_CASE,
    )
    private val TRAILING_PUNCTUATION = charArrayOf('.', ',', '،', '؛', ';', ':', ')', ']', '}', '!', '؟', '?', '"', '\'')
    private val BLOCKED_SCHEMES = listOf("javascript:", "file:", "content:", "data:", "intent:", "about:", "blob:", "ftp:", "tel:", "mailto:")

    fun normalizeWebsiteUrl(raw: String?): String? {
        val cleaned = raw?.trim().orEmpty().trimEnd(*TRAILING_PUNCTUATION)
        if (cleaned.isEmpty() || cleaned.length > 2048) return null
        val lower = cleaned.lowercase()
        if (BLOCKED_SCHEMES.any { lower.startsWith(it) }) return null
        if (cleaned.any { it.isWhitespace() }) return null

        val candidate = when {
            lower.startsWith("https://") || lower.startsWith("http://") -> cleaned
            cleaned.contains("://") -> return null
            BARE_DOMAIN_REGEX.matches(cleaned) -> "https://$cleaned"
            else -> return null
        }

        val uri = SafeUrl.parseSafeHttpUri(candidate, requireHttps = false) ?: return null
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank() || !host.contains('.')) return null
        return uri.toString()
    }

    fun extractFirstUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val httpMatch = HTTP_URL_REGEX.find(text)?.value
        if (httpMatch != null) {
            normalizeWebsiteUrl(httpMatch)?.let { return it }
        }
        val verbMatch = OPEN_VERB_DOMAIN_REGEX.find(text)?.groupValues?.getOrNull(1)
        if (verbMatch != null) {
            normalizeWebsiteUrl(verbMatch)?.let { return it }
        }
        return null
    }

    fun isExplicitOpenLinkCommand(text: String?): Boolean {
        val clean = text?.trim().orEmpty()
        if (clean.isEmpty()) return false
        val extracted = extractFirstUrl(clean) ?: return false
        // Message is just a URL itself
        if (normalizeWebsiteUrl(clean) != null) return true
        // Or starts with an explicit "open this link" command
        return OPEN_COMMAND_PREFIX_REGEX.containsMatchIn(clean) && extracted.isNotBlank()
    }

    fun extractHostLabel(url: String): String {
        val host = SafeUrl.parseSafeHttpUri(url, requireHttps = false)?.host.orEmpty()
        return host.removePrefix("www.").ifBlank { url }
    }
}

@Suppress("DEPRECATION")
@Composable
fun AiWebsiteTab(
    initialUrl: String? = null,
    onConsumeInitialUrl: () -> Unit = {},
    solverMessages: List<ChatMessage>,
    isSolverLoading: Boolean,
    solverError: String?,
    fastMode: Boolean,
    onToggleFastMode: (Boolean) -> Unit,
    onSendSolverHelp: (userPrompt: String, pageTextSnippet: String?, screenshot: Bitmap?, siteHost: String) -> Unit,
    onCancelSolverStreaming: () -> Unit,
    onResetSolverChat: () -> Unit,
    onSpeak: (String) -> Unit,
    onSaveToVault: (title: String, body: String, subject: String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var urlInput by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }
    var activeUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            val normalized = AiWebsiteUrlHelper.normalizeWebsiteUrl(initialUrl)
            if (normalized != null) {
                urlInput = normalized
                inputError = null
                activeUrl = normalized
            } else {
                inputError = "الرابط ده غير صالح أو غير آمن. اكتب رابط يبدأ بـ https://"
            }
            onConsumeInitialUrl()
        }
    }

    fun openEnteredUrl(raw: String = urlInput) {
        val normalized = AiWebsiteUrlHelper.normalizeWebsiteUrl(raw)
        if (normalized == null) {
            inputError = "اكتب رابط موقع صحيح وآمن (مثل https://example.com) — روابط مثل javascript أو file غير مسموحة."
        } else {
            inputError = null
            urlInput = normalized
            activeUrl = normalized
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd),
                        ),
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Language,
                                    contentDescription = "موقعي",
                                    tint = Color(0xFF5EEAD4),
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "موقعي — معاينة خاصة مع AI",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = "افتح موقعك وسجّل بياناتك بحرية بدون تخزين",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.16f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = Color(0xFF99F6E4),
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "جلسة مؤقتة — الكاش والكوكيز وبيانات النماذج تُمسح عند الإغلاق",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "افتح رابط موقعك الآن",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = {
                            urlInput = it
                            if (inputError != null) inputError = null
                        },
                        label = { Text("رابط الموقع (URL)") },
                        placeholder = { Text("https://example.com") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        trailingIcon = {
                            if (urlInput.isNotEmpty()) {
                                IconButton(onClick = { urlInput = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "مسح الرابط")
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                        if (pasted.isNotEmpty()) {
                                            urlInput = pasted
                                            inputError = null
                                        } else {
                                            onNotify("الحافظة فارغة")
                                        }
                                    },
                                    modifier = Modifier.testTag("ai_website_paste_button"),
                                ) {
                                    Icon(Icons.Filled.ContentPaste, contentDescription = "لصق الرابط")
                                }
                            }
                        },
                        isError = inputError != null,
                        supportingText = inputError?.let { err -> { Text(err) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go,
                        ),
                        keyboardActions = KeyboardActions(onGo = { openEnteredUrl() }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_website_url_input"),
                    )

                    Button(
                        onClick = { openEnteredUrl() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("ai_website_open_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("فتح معاينة الموقع", fontWeight = FontWeight.Bold)
                    }

                    Text(
                        text = "ملاحظة: التطبيق لا يحفظ الرابط ولا أي بيانات تكتبها داخل الموقع على الإطلاق.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Feature overview cards
        item {
            Text(
                text = "إزاي الميزة بتساعدك؟",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        item {
            WebsiteFeatureTile(
                icon = Icons.Filled.Shield,
                iconTint = MaterialTheme.colorScheme.tertiary,
                title = "من غير تخزين تماماً",
                subtitle = "تصفح وسجّل بياناتك داخل الموقع براحتك؛ أول ما تقفل المعاينة أو تضغط «مسح الجلسة» بيتشال كل أثر للجلسة.",
            )
        }

        item {
            WebsiteFeatureTile(
                icon = Icons.Filled.PhotoCamera,
                iconTint = MaterialTheme.colorScheme.primary,
                title = "صوّر المسألة اللي واقفة معاك",
                subtitle = "وأنت جوه الموقع اضغط زر الذكاء الاصطناعي لالتقاط صورة المسألة الظاهرة قدامك وشرح الحل خطوة بخطوة (بعد ما تراجع الصورة بنفسك).",
            )
        }

        item {
            WebsiteFeatureTile(
                icon = Icons.Filled.AutoAwesome,
                iconTint = MaterialTheme.colorScheme.secondary,
                title = "قراءة نص السؤال فقط بدون بياناتك",
                subtitle = "لو حددت نص المسألة أو طلبت قراءة الصفحة، المساعد يقرأ نص السؤال فقط ويتجاهل تماماً أي حقول إدخال أو كلمات مرور.",
            )
        }
    }

    activeUrl?.let { url ->
        AiWebsitePreviewOverlay(
            initialUrl = url,
            solverMessages = solverMessages,
            isSolverLoading = isSolverLoading,
            solverError = solverError,
            fastMode = fastMode,
            onToggleFastMode = onToggleFastMode,
            onSendSolverHelp = onSendSolverHelp,
            onCancelSolverStreaming = onCancelSolverStreaming,
            onResetSolverChat = onResetSolverChat,
            onSpeak = onSpeak,
            onSaveToVault = onSaveToVault,
            onNotify = onNotify,
            onClose = {
                activeUrl = null
                onResetSolverChat()
            },
        )
    }
}

@Composable
private fun WebsiteFeatureTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = iconTint.copy(alpha = 0.14f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
