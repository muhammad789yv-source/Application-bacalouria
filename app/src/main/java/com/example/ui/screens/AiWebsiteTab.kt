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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiWebsiteTaskMode
import com.example.data.ChatMessage
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.utils.SafeUrl

const val QUREO_PLATFORM_URL = "https://me-portal.qureo.education/login"
const val SPRIX_FINANCIAL_URL = "https://egy.app.spx-learning-square.com/login"
const val MOE_UNIFIED_LOGIN_URL = "https://moe-register.emis.gov.eg/login"
const val EBI_FINANCIAL_URL = "https://ebi.gov.eg"
const val QUREO_EG_TELEGRAM_BOT_URL = "https://t.me/QureoegBOT"

enum class AiPlatformKind(val badgeAr: String, val helperHintAr: String) {
    QUREO(
        badgeAr = "كيريو • برمجة",
        helperHintAr = "مساعدك يحل الفصل ويكتب الكود الكامل ويطبّقه تلقائياً داخل الصفحة ويشرحه، ثم تنتقل للفصل التالي.",
    ),
    SPRIX_FINANCIAL(
        badgeAr = "سبركس • ثقافة مالية",
        helperHintAr = "مساعدك يحل أسئلة الفصل وحساباته المالية خطوة بخطوة مع شرح واضح لتراجعها وتكمل.",
    ),
    CODING_GENERIC(
        badgeAr = "منصة برمجية",
        helperHintAr = "مساعدك يجهز الكود والمنطق وتتبع التنفيذ ويطبّق الحل تلقائياً داخل الصفحة.",
    ),
    GENERAL(
        badgeAr = "معاينة خاصة",
        helperHintAr = "مساعدك يحل المسائل والفصول بدقة مع الحفاظ على خصوصيتك.",
    ),
}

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
        pattern = """(?:افتح(?:لي)?|افتح\s+لي|شغ[ّ]?ل|عايز\s+افتح|وديني|open)\s+(?:موقع|لينك|اللينك|رابط|الرابط|صفحة|منصة)?\s*([^\s<>"{}|\\^`\[\]]+)""",
        option = RegexOption.IGNORE_CASE,
    )
    private val OPEN_COMMAND_PREFIX_REGEX = Regex(
        pattern = """^(?:من\s+فضلك\s+|ممكن\s+|لو\s+سمحت\s+)?(?:افتح(?:لي)?|افتح\s+لي|شغ[ّ]?ل|عايز\s+افتح|وديني|ادخل|open)\b""",
        option = RegexOption.IGNORE_CASE,
    )
    private val TRAILING_PUNCTUATION = charArrayOf('.', ',', '،', '؛', ';', ':', ')', ']', '}', '!', '؟', '?', '"', '\'')
    private val BLOCKED_SCHEMES = listOf("javascript:", "file:", "content:", "data:", "intent:", "about:", "blob:", "ftp:", "tel:", "mailto:")

    private val QUREO_KEYWORDS = listOf("كيريو", "كويريو", "qureo", "tofas", "توفاس")
    private val SPRIX_KEYWORDS = listOf("سبركس", "سبريكس", "ستريك", "sprix", "الثقافة المالية", "الثقافه الماليه", "ثقافة مالية", "ثقافه ماليه")
    private val MOE_KEYWORDS = listOf("الحساب الموحد", "الحساب المدرسي", "بريد موحد")

    fun resolvePlatformShortcut(text: String?): String? {
        val lower = text?.trim()?.lowercase().orEmpty()
        if (lower.isEmpty()) return null
        return when {
            SPRIX_KEYWORDS.any { it in lower } -> SPRIX_FINANCIAL_URL
            QUREO_KEYWORDS.any { it in lower } -> QUREO_PLATFORM_URL
            MOE_KEYWORDS.any { it in lower } -> MOE_UNIFIED_LOGIN_URL
            else -> null
        }
    }

    fun detectPlatformKind(url: String?): AiPlatformKind {
        val host = SafeUrl.parseSafeHttpUri(url, requireHttps = false)?.host?.lowercase().orEmpty()
        return when {
            "qureo" in host -> AiPlatformKind.QUREO
            "spx-learning-square" in host || "sprix" in host || "ebi.gov.eg" in host -> AiPlatformKind.SPRIX_FINANCIAL
            listOf("programiz", "leetcode", "codeforces", "hackerrank", "replit", "w3schools", "geeksforgeeks", "freecodecamp", "developer.mozilla").any { it in host } ->
                AiPlatformKind.CODING_GENERIC
            else -> AiPlatformKind.GENERAL
        }
    }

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
        return resolvePlatformShortcut(text)
    }

    fun isExplicitOpenLinkCommand(text: String?): Boolean {
        val clean = text?.trim().orEmpty()
        if (clean.isEmpty()) return false
        val extracted = extractFirstUrl(clean) ?: return false
        if (normalizeWebsiteUrl(clean) != null) return true
        return OPEN_COMMAND_PREFIX_REGEX.containsMatchIn(clean) && extracted.isNotBlank()
    }

    fun extractHostLabel(url: String): String {
        val host = SafeUrl.parseSafeHttpUri(url, requireHttps = false)?.host.orEmpty()
        return host.removePrefix("www.").ifBlank { url }
    }
}

private data class PlatformPreset(
    val title: String,
    val subtitle: String,
    val url: String,
)

private val OFFICIAL_BACCALAUREATE_PRESETS = listOf(
    PlatformPreset("كيريو QUREO", "منصة البرمجة والذكاء الاصطناعي", QUREO_PLATFORM_URL),
    PlatformPreset("سبركس الثقافة المالية", "SPRIX • فصول وتمارين مالية", SPRIX_FINANCIAL_URL),
    PlatformPreset("الحساب المدرسي الموحد", "بيانات دخول كيريو وسبركس", MOE_UNIFIED_LOGIN_URL),
    PlatformPreset("التثقيف المالي EBI", "محتوى البنك المركزي", EBI_FINANCIAL_URL),
)

private val CODING_PLATFORM_PRESETS = listOf(
    PlatformPreset("Programiz", "محرر Python / C++ / JS", "https://www.programiz.com/python-programming/online-compiler/"),
    PlatformPreset("W3Schools", "تعلم الويب والبرمجة", "https://www.w3schools.com/"),
    PlatformPreset("LeetCode", "مسائل وخوارزميات", "https://leetcode.com/problemset/"),
    PlatformPreset("Codeforces", "مسابقات البرمجة", "https://codeforces.com/problemset"),
    PlatformPreset("HackerRank", "تحديات برمجية", "https://www.hackerrank.com/dashboard"),
    PlatformPreset("Replit", "مشاريع وأكواد", "https://replit.com/"),
    PlatformPreset("GeeksforGeeks", "شرح وحلول", "https://www.geeksforgeeks.org/"),
    PlatformPreset("MDN Docs", "مرجع HTML/CSS/JS", "https://developer.mozilla.org/en-US/"),
)

private val EDU_PLATFORM_PRESETS = listOf(
    PlatformPreset("بنك المعرفة المصري", "مناهج ومصادر", "https://www.ekb.eg/"),
    PlatformPreset("Khan Academy", "رياضيات وعلوم وبرمجة", "https://www.khanacademy.org/"),
    PlatformPreset("وزارة التربية", "منصات التعليم", "https://moe.gov.eg/"),
    PlatformPreset("Coursera", "كورسات جامعية", "https://www.coursera.org/"),
    PlatformPreset("freeCodeCamp", "تعلم برمجة عملي", "https://www.freecodecamp.org/"),
)

@Suppress("DEPRECATION")
@Composable
fun AiWebsiteTab(
    initialUrl: String? = null,
    onConsumeInitialUrl: () -> Unit = {},
    solverMessages: List<ChatMessage>,
    isSolverLoading: Boolean,
    solverError: String?,
    taskMode: AiWebsiteTaskMode = AiWebsiteTaskMode.SOLVE_PROBLEM,
    onSelectTaskMode: (AiWebsiteTaskMode) -> Unit = {},
    fastMode: Boolean,
    onToggleFastMode: (Boolean) -> Unit,
    onSendSolverHelp: (
        userPrompt: String,
        pageTextSnippet: String?,
        detectedQuestions: List<String>,
        screenshots: List<Bitmap>,
        siteHost: String,
        mode: AiWebsiteTaskMode,
        detectedLanguage: String?,
        formMapJson: String?,
    ) -> Unit,
    onRetrySolverHelp: () -> Unit = {},
    onCancelSolverStreaming: () -> Unit,
    onResetSolverChat: () -> Unit,
    onSpeak: (String) -> Unit,
    onSaveToVault: (title: String, body: String, subject: String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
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
                            modifier = Modifier.size(46.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Language,
                                    contentDescription = "موقعي",
                                    tint = Color(0xFF5EEAD4),
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "موقعي — مساعد المنصات والبرمجة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = "افتح أي منصة برمجية أو فصل دراسي وحله خطوة بخطوة",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f),
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.18f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = Color(0xFF99F6E4),
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "متاح للجميع • بدون تخزين",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.18f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Code,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "أكواد + فصول كاملة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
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
                        text = "افتح رابط الموقع أو المنصة",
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
                        placeholder = { Text("https://leetcode.com أو أي رابط درس") },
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
                        Text("فتح معاينة الموقع مع المساعد الذكي", fontWeight = FontWeight.Bold)
                    }

                    Text(
                        text = "التطبيق لا يحفظ الرابط ولا بيانات تسجيلك داخل الموقع؛ كل شيء مؤقت ويُمسح عند الإغلاق.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Featured official Egyptian Baccalaureate platforms (Qureo & Sprix Financial Literacy)
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Icon(
                    Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "منصات البكالوريا الرسمية (كيريو وسبركس)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FeaturedOfficialPlatformCard(
                    title = "منصة كيريو",
                    badge = "QUREO • برمجة",
                    subtitle = "اكتب الكود صح وافهمه خطوة بخطوة",
                    icon = Icons.Filled.Code,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_website_featured_qureo"),
                    onClick = { openEnteredUrl(QUREO_PLATFORM_URL) },
                )
                FeaturedOfficialPlatformCard(
                    title = "سبركس المالية",
                    badge = "SPRIX • ثقافة مالية",
                    subtitle = "حل الفصول والحسابات المالية بدقة",
                    icon = Icons.Filled.School,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_website_featured_sprix"),
                    onClick = { openEnteredUrl(SPRIX_FINANCIAL_URL) },
                )
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(OFFICIAL_BACCALAUREATE_PRESETS.drop(2)) { preset ->
                    PlatformPresetCard(
                        preset = preset,
                        icon = Icons.Filled.School,
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = { openEnteredUrl(preset.url) },
                    )
                }
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                onClick = {
                    SafeUrl.openExternalUrl(
                        context = context,
                        rawUrl = QUREO_EG_TELEGRAM_BOT_URL,
                        requireHttps = true,
                    ).onFailure {
                        onNotify("تعذر فتح تيليجرام. تأكد من تثبيت تطبيق تيليجرام أو وجود متصفح.")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_website_open_qureoegbot"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.OpenInNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "فتح بوت @QureoegBOT على تيليجرام",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "رابط خارجي يفتح في تيليجرام (غير مدمج وغير تابع للتطبيق)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.OpenInNew,
                        contentDescription = "فتح خارجي في تيليجرام",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Coding platforms quick access
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Icon(
                    Icons.Filled.Code,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "منصات برمجة وحل مسائل (فتح سريع)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CODING_PLATFORM_PRESETS) { preset ->
                    PlatformPresetCard(
                        preset = preset,
                        icon = Icons.Filled.Code,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { openEnteredUrl(preset.url) },
                    )
                }
            }
        }

        // Educational platforms quick access
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Icon(
                    Icons.Filled.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "منصات تعليمية ودراسية",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EDU_PLATFORM_PRESETS) { preset ->
                    PlatformPresetCard(
                        preset = preset,
                        icon = Icons.Filled.MenuBook,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = { openEnteredUrl(preset.url) },
                    )
                }
            }
        }

        // Feature overview cards
        item {
            Text(
                text = "مميزات المساعد المطوّر",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        item {
            WebsiteFeatureTile(
                icon = Icons.Filled.MenuBook,
                iconTint = MaterialTheme.colorScheme.primary,
                title = "حل الفصل كامل بضغطة واحدة",
                subtitle = "وأنت جوه أي درس أو فصل اضغط «حل الفصل» — يقرأ المحتوى ويحافظ على تنسيق الأكواد ويحل كل الأسئلة بالترتيب مع التحقق من النواتج.",
            )
        }
        item {
            WebsiteFeatureTile(
                icon = Icons.Filled.Code,
                iconTint = MaterialTheme.colorScheme.secondary,
                title = "تصحيح ونسخ الأكواد بدون أخطاء",
                subtitle = "يشرح الغلطة سطراً بسطر ويعطيك الكود الكامل قابل للتشغيل مع زر نسخ سريع وتتبع للتنفيذ (Dry Run) ووضع سطح المكتب للمنصات.",
            )
        }
        item {
            WebsiteFeatureTile(
                icon = Icons.Filled.AutoAwesome,
                iconTint = MaterialTheme.colorScheme.tertiary,
                title = "يتعرّف على كل الأسئلة تلقائياً بدون تصوير",
                subtitle = "أول ما تفتح أي فصل أو مسألة (مع تجاهل صفحات تسجيل الدخول وكلمات المرور)، بيظهر زر «حل الكل تلقائياً» ويحل كل الأسئلة بالترتيب بضغطة واحدة.",
            )
        }
    }

    activeUrl?.let { url ->
        AiWebsitePreviewOverlay(
            initialUrl = url,
            solverMessages = solverMessages,
            isSolverLoading = isSolverLoading,
            solverError = solverError,
            taskMode = taskMode,
            onSelectTaskMode = onSelectTaskMode,
            fastMode = fastMode,
            onToggleFastMode = onToggleFastMode,
            onSendSolverHelp = onSendSolverHelp,
            onRetrySolverHelp = onRetrySolverHelp,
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
private fun FeaturedOfficialPlatformCard(
    title: String,
    badge: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.16f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.82f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlatformPresetCard(
    preset: PlatformPreset,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .width(152.dp)
            .testTag("ai_website_preset_${preset.title.lowercase().replace(' ', '_')}"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = preset.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WebsiteFeatureTile(
    icon: ImageVector,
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
