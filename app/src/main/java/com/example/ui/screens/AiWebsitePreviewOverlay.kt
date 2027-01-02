package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebViewDatabase
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AiWebsiteTaskMode
import com.example.data.ChatMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.concurrent.atomic.AtomicBoolean

private const val MAX_CAPTURED_SHOTS = 3
private const val MAX_AUTO_VERIFY_ROUNDS = 3
private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

/**
 * بروتوكول «التنفيذ التلقائي داخل الصفحة»:
 * المساعد الذكي يضيف في آخر رده كتلة JSON بين علامتَي ZK_ACTIONS، والتطبيق يستخرجها
 * ويطبّقها مباشرة على عناصر الصفحة المفتوحة (كتابة الإجابات والكود + الضغط على زر التحقق)
 * بدل النسخ واللصق.
 */
internal object ZkActions {
    private val BLOCK_REGEX = Regex("<<ZK_ACTIONS>>([\\s\\S]*?)(?:<</ZK_ACTIONS>>|$)")
    private val FENCE_REGEX = Regex("```(?:json)?\\s*([\\s\\S]*?)\\s*```")

    fun extract(text: String): String? {
        val match = BLOCK_REGEX.find(text) ?: return null
        var body = match.groupValues[1].trim()
        if (body.isEmpty()) return null
        if (!body.startsWith("[")) {
            body = FENCE_REGEX.find(body)?.groupValues?.get(1)?.trim() ?: body
        }
        if (!body.startsWith("[")) {
            val start = body.indexOf('[')
            val end = body.lastIndexOf(']')
            if (start >= 0 && end > start) body = body.substring(start, end + 1)
        }
        if (!body.startsWith("[")) {
            val obj = runCatching { JSONObject(body) }.getOrNull()
            val arr = obj?.optJSONArray("actions") ?: obj?.optJSONArray("steps")
            if (arr != null) body = arr.toString()
        }
        return body.takeIf { it.startsWith("[") }
    }

    fun strip(text: String): String {
        var out = BLOCK_REGEX.replace(text, "").trim()
        val dangling = out.indexOf("<<ZK_ACTIONS>>")
        if (dangling >= 0) out = out.substring(0, dangling).trim()
        out = out.replace(Regex("```(?:json)?\\s*\\[\\s*\\]\\s*```"), "").trim()
        return out
    }
}

data class AutoDetectedPageInfo(
    val pageType: String,
    val isLoginPage: Boolean,
    val questionCount: Int,
    val questions: List<String>,
    val content: String,
    val detectedLanguage: String?,
    val signature: String,
)

/**
 * Full-screen ephemeral WebView preview for coding and educational platforms ("موقعي").
 *
 * Automatically scans read-only visible page content (zero screenshots needed!) to detect
 * questions, multiple-choice labels, and coding tasks while strictly excluding login pages,
 * `<input>`/`<textarea>`/`<select>` values, password fields, and editable areas.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AiWebsitePreviewOverlay(
    initialUrl: String,
    solverMessages: List<ChatMessage>,
    isSolverLoading: Boolean,
    solverError: String?,
    taskMode: AiWebsiteTaskMode,
    onSelectTaskMode: (AiWebsiteTaskMode) -> Unit,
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
    onRetrySolverHelp: () -> Unit,
    onCancelSolverStreaming: () -> Unit,
    onResetSolverChat: () -> Unit,
    onSpeak: (String) -> Unit,
    onSaveToVault: (title: String, body: String, subject: String) -> Unit,
    onNotify: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var defaultMobileUa by remember { mutableStateOf<String?>(null) }
    var isDesktopMode by remember { mutableStateOf(false) }
    var autoDetectEnabled by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var pageTitle by remember { mutableStateOf("") }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var progress by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var sslError by remember { mutableStateOf(false) }
    var showSolverSheet by remember { mutableStateOf(false) }
    var isSplitView by remember { mutableStateOf(false) }
    var autoDetected by remember { mutableStateOf<AutoDetectedPageInfo?>(null) }
    var lastScanSignature by remember { mutableStateOf("") }
    val capturedSnapshots = remember { mutableStateListOf<Bitmap>() }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val visitedOrigins = remember { mutableStateListOf<String>() }
    val platformKind = remember(currentUrl) { AiWebsiteUrlHelper.detectPlatformKind(currentUrl) }

    fun recordVisitedOrigin(url: String?) {
        val uri = runCatching { Uri.parse(url.orEmpty()) }.getOrNull() ?: return
        val scheme = uri.scheme?.lowercase() ?: return
        val host = uri.host?.lowercase() ?: return
        if (scheme != "http" && scheme != "https") return
        val portSuffix = if (uri.port != -1 && uri.port != 80 && uri.port != 443) ":${uri.port}" else ""
        val origin = "$scheme://$host$portSuffix"
        if (origin !in visitedOrigins) {
            visitedOrigins.add(origin)
        }
    }

    fun scanPageQuestions(forceUpdate: Boolean = false, onResult: ((AutoDetectedPageInfo?) -> Unit)? = null) {
        val view = webView ?: run {
            onResult?.invoke(null)
            return
        }
        view.evaluateJavascript(AUTO_QUESTION_SCANNER_JS) { rawResult ->
            val info = runCatching {
                if (rawResult.isNullOrBlank() || rawResult == "null") return@runCatching null
                val jsonString = JSONTokener(rawResult).nextValue() as? String ?: return@runCatching null
                val obj = JSONObject(jsonString)
                val isLogin = obj.optBoolean("isLoginPage", false)
                val pageType = obj.optString("pageType", "reading")
                val lang = obj.optString("lang").trim().ifBlank { null }
                val signature = obj.optString("signature")
                val content = if (isLogin) "" else obj.optString("content").trim()
                val arr = obj.optJSONArray("questions")
                val questions = buildList {
                    if (!isLogin && arr != null) {
                        for (i in 0 until arr.length()) {
                            val item = arr.optString(i).trim()
                            if (item.isNotEmpty()) add(item)
                        }
                    }
                }
                val qCount = if (isLogin) 0 else maxOf(obj.optInt("questionCount", 0), questions.size)
                AutoDetectedPageInfo(
                    pageType = pageType,
                    isLoginPage = isLogin,
                    questionCount = qCount,
                    questions = questions,
                    content = content,
                    detectedLanguage = lang,
                    signature = signature,
                )
            }.getOrNull()

            if (info != null && (forceUpdate || info.signature != lastScanSignature)) {
                lastScanSignature = info.signature
                autoDetected = if (info.isLoginPage) null else info
            }
            onResult?.invoke(info)
        }
    }

    val autoScope = rememberCoroutineScope()
    var autoApplyInPage by remember { mutableStateOf(true) }
    var autoVerifyRounds by remember { mutableIntStateOf(0) }
    val appliedMessageIds = remember { mutableStateListOf<String>() }

    fun buildFormMapThen(onReady: (String?) -> Unit) {
        val view = webView
        if (view == null) {
            onReady(null)
            return
        }
        view.evaluateJavascript(PAGE_FORM_MAP_JS) { raw ->
            val map = runCatching {
                (JSONTokener(raw.orEmpty()).nextValue() as? String)?.takeIf { it.length > 2 }
            }.getOrNull()
            onReady(map)
        }
    }

    fun submitSolverRequest(
        prompt: String,
        pageText: String?,
        questions: List<String>,
        shots: List<Bitmap>,
        mode: AiWebsiteTaskMode,
        language: String?,
    ) {
        val host = AiWebsiteUrlHelper.extractHostLabel(currentUrl)
        buildFormMapThen { formMap ->
            onSendSolverHelp(prompt, pageText, questions, shots, host, mode, language, formMap)
        }
    }

    fun scheduleAutoVerify() {
        if (!autoApplyInPage) return
        if (autoVerifyRounds >= MAX_AUTO_VERIFY_ROUNDS) return
        autoVerifyRounds += 1
        autoScope.launch {
            delay(2800L)
            scanPageQuestions(forceUpdate = true) { info ->
                if (info == null || info.isLoginPage) return@scanPageQuestions
                if (info.content.isBlank() && info.questions.isEmpty()) return@scanPageQuestions
                val followUp = buildString {
                    appendLine("تم تطبيق الحل تلقائياً في الصفحة. ده محتوى الصفحة الحالي بعد التطبيق:")
                    appendLine(info.content.take(6000))
                    if (info.questions.isNotEmpty()) {
                        appendLine("الأسئلة الظاهرة الآن:")
                        info.questions.take(12).forEachIndexed { index, q ->
                            appendLine("${index + 1}) ${q.take(300)}")
                        }
                    }
                    append("راجع النتيجة: لو فيه إجابات ناقصة أو غلط أو سؤال جديد، صحّح وحلّ وطبّق تلقائياً بكتلة ZK_ACTIONS جديدة. لو كل حاجة صح، اكتب «تم» فقط بدون أي كتلة.")
                }
                submitSolverRequest(
                    prompt = followUp,
                    pageText = info.content.ifBlank { null },
                    questions = info.questions,
                    shots = emptyList(),
                    mode = taskMode,
                    language = info.detectedLanguage,
                )
            }
        }
    }

    fun applyPlanToPage(planJson: String) {
        val view = webView ?: return
        val normalized = runCatching { JSONArray(planJson).toString() }.getOrNull()
        if (normalized == null) {
            onNotify("تعذّر تجهيز خطة الحل للتطبيق.")
            return
        }
        view.evaluateJavascript("($PAGE_APPLY_LIB_JS)($normalized)") { raw ->
            val obj = runCatching {
                val s = JSONTokener(raw.orEmpty()).nextValue() as? String
                if (s.isNullOrBlank()) null else JSONObject(s)
            }.getOrNull()
            val applied = obj?.optInt("applied", 0) ?: 0
            val failed = obj?.optJSONArray("failed")?.length() ?: 0
            val clicked = obj?.optInt("clicked", 0) ?: 0
            if (applied > 0) {
                onNotify(
                    if (failed > 0) {
                        "تم تطبيق الحل في الصفحة ($applied) — $failed عنصر محتاج مراجعة"
                    } else {
                        "تم تطبيق الحل في الصفحة تلقائياً ($applied) ✅"
                    },
                )
            } else {
                onNotify("مقدرتش أطبّق الحل تلقائياً — جرّب «حل تلقائي» مرة تانية.")
            }
            if (applied > 0 || clicked > 0) {
                scheduleAutoVerify()
            }
        }
    }

    // أول ما يخلص رد المساعد ويحتوي على خطة تنفيذ: نطبّقها فوراً على الصفحة (بدون نسخ ولصق)
    LaunchedEffect(solverMessages, isSolverLoading) {
        val last = solverMessages.lastOrNull() ?: return@LaunchedEffect
        if (isSolverLoading || last.isUser || last.isStreaming) return@LaunchedEffect
        if (!autoApplyInPage) return@LaunchedEffect
        if (last.id in appliedMessageIds) return@LaunchedEffect
        val plan = ZkActions.extract(last.text) ?: return@LaunchedEffect
        appliedMessageIds.add(last.id)
        applyPlanToPage(plan)
    }

    // Automatic background SPA-aware question detection (read-only, skips login screens)
    LaunchedEffect(webView, currentUrl, isLoading, autoDetectEnabled, showSolverSheet) {
        val view = webView ?: return@LaunchedEffect
        if (!autoDetectEnabled || isLoading || showSolverSheet) return@LaunchedEffect
        delay(1000L)
        scanPageQuestions(forceUpdate = false)
        while (autoDetectEnabled && !showSolverSheet && webView === view) {
            delay(3000L)
            if (!isLoading) {
                scanPageQuestions(forceUpdate = false)
            }
        }
    }

    fun wipeSession(view: WebView?, reloadInitial: Boolean) {
        if (view != null) {
            clearEphemeralWebViewSession(
                context = context,
                view = view,
                visitedOrigins = visitedOrigins.toList(),
                reloadUrl = if (reloadInitial) initialUrl else null,
            )
        }
        capturedSnapshots.clear()
        autoDetected = null
        lastScanSignature = ""
        onResetSolverChat()
        if (reloadInitial) {
            currentUrl = initialUrl
            loadError = null
            sslError = false
            onNotify("تم مسح بيانات الجلسة المؤقتة بنجاح")
        }
    }

    fun toggleDesktopMode() {
        val view = webView ?: return
        val next = !isDesktopMode
        isDesktopMode = next
        view.settings.userAgentString = if (next) DESKTOP_USER_AGENT else defaultMobileUa
        view.settings.useWideViewPort = true
        view.settings.loadWithOverviewMode = true
        loadError = null
        view.reload()
        onNotify(if (next) "تم تفعيل وضع سطح المكتب للمنصات البرمجية" else "تم العودة لوضع الهاتف")
    }

    val fileChooser = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val callback = pendingFileCallback
        pendingFileCallback = null
        if (callback == null) return@rememberLauncherForActivityResult
        if (result.resultCode != Activity.RESULT_OK) {
            callback.onReceiveValue(null)
            return@rememberLauncherForActivityResult
        }
        val data = result.data
        val clip = data?.clipData
        val uris: Array<Uri>? = when {
            clip != null && clip.itemCount > 0 -> Array(clip.itemCount) { i -> clip.getItemAt(i).uri }
            data?.data != null -> arrayOf(data.data!!)
            else -> null
        }
        callback.onReceiveValue(uris)
    }

    fun captureVisiblePageBitmap(): Bitmap? {
        val view = webView ?: return null
        if (view.width <= 0 || view.height <= 0) return null
        return runCatching {
            val raw = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(raw)
            view.draw(canvas)
            scaleBitmapForAi(raw, maxDimension = 1568)
        }.getOrNull()
    }

    fun triggerAutoSolve(resetPreviousContext: Boolean = false, openSheetOnlyIfEmpty: Boolean = false) {
        autoVerifyRounds = 0
        if (resetPreviousContext) {
            onResetSolverChat()
        }
        scanPageQuestions(forceUpdate = true) { info ->
            if (info == null || info.isLoginPage) {
                showSolverSheet = true
                if (info?.isLoginPage == true) {
                    onNotify("دي صفحة تسجيل دخول — لحماية بياناتك، التعرّف التلقائي بيتوقف هنا.")
                } else {
                    onNotify("مفيش نص ظاهر للأسئلة حالياً. تقدر تكتب سؤالك أو ترفق صورة اختيارياً.")
                }
                return@scanPageQuestions
            }

            val hasReadableContent = info.questions.isNotEmpty() || info.content.isNotBlank()
            val chosenMode = when {
                info.pageType == "coding" || platformKind == AiPlatformKind.QUREO -> AiWebsiteTaskMode.SOLVE_CHAPTER
                info.questionCount >= 2 || info.pageType == "quiz" || info.pageType == "chapter" -> AiWebsiteTaskMode.SOLVE_CHAPTER
                else -> taskMode
            }
            onSelectTaskMode(chosenMode)
            showSolverSheet = true

            if (openSheetOnlyIfEmpty && !hasReadableContent) {
                return@scanPageQuestions
            }

            if (hasReadableContent) {
                val prompt = when {
                    platformKind == AiPlatformKind.QUREO ->
                        "حل تلقائياً كل مهام وأسئلة هذا الفصل في كيريو بالأكواد الكاملة القابلة للتشغيل مع تتبع التنفيذ والشرح الواضح."
                    platformKind == AiPlatformKind.SPRIX_FINANCIAL ->
                        "حل تلقائياً كل أسئلة وتدريبات هذا الفصل في الثقافة المالية خطوة بخطوة مع توضيح الحسابات والنواتج النهائية."
                    info.questions.isNotEmpty() ->
                        "حل تلقائياً جميع الأسئلة المكتشفة (${info.questions.size}) بالترتيب وبدقة عالية وتحقق من كل إجابة."
                    else ->
                        "تعرّف على كل الأسئلة والمهام في هذه الصفحة وحلها جميعاً بالترتيب وبدقة عالية."
                }
                submitSolverRequest(
                    prompt = prompt,
                    pageText = info.content.ifBlank { null },
                    questions = info.questions,
                    shots = capturedSnapshots.toList(),
                    mode = chosenMode,
                    language = info.detectedLanguage,
                )
                capturedSnapshots.clear()
            } else {
                onNotify("لم يتم العثور على نص أسئلة قابل للقراءة في هذه الصفحة.")
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (showSolverSheet) {
                showSolverSheet = false
            } else {
                onClose()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BackHandler(enabled = true) {
            when {
                showSolverSheet -> showSolverSheet = false
                isSplitView -> isSplitView = false
                webView?.canGoBack() == true -> webView?.goBack()
                else -> onClose()
            }
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                // Top compact browser chrome
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier.testTag("ai_website_close_preview"),
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "إغلاق المعاينة ومسح الجلسة")
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = if (currentUrl.startsWith("https://", ignoreCase = true)) {
                                            Icons.Filled.Lock
                                        } else {
                                            Icons.Filled.Shield
                                        },
                                        contentDescription = null,
                                        tint = if (currentUrl.startsWith("https://", ignoreCase = true)) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pageTitle.ifBlank { AiWebsiteUrlHelper.extractHostLabel(currentUrl) },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${platformKind.badgeAr} • بدون تخزين",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = {
                                    loadError = null
                                    sslError = false
                                    webView?.reload()
                                },
                                modifier = Modifier.testTag("ai_website_refresh"),
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "إعادة تحميل")
                            }
                        }

                        // Compact navigation, desktop mode, auto-detect toggle, privacy wipe bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .padding(bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { webView?.goBack() },
                                    enabled = canGoBack,
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "الصفحة السابقة",
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { webView?.goForward() },
                                    enabled = canGoForward,
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "الصفحة التالية",
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { toggleDesktopMode() },
                                    modifier = Modifier.testTag("ai_website_desktop_toggle"),
                                ) {
                                    Icon(
                                        imageVector = if (isDesktopMode) Icons.Filled.DesktopWindows else Icons.Filled.PhoneAndroid,
                                        contentDescription = if (isDesktopMode) "وضع سطح المكتب مفعّل" else "تفعيل وضع سطح المكتب",
                                        tint = if (isDesktopMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        autoDetectEnabled = !autoDetectEnabled
                                        onNotify(
                                            if (autoDetectEnabled) "تم تفعيل التعرّف التلقائي على الأسئلة"
                                            else "تم إيقاف التعرّف التلقائي مؤقتاً",
                                        )
                                    },
                                    modifier = Modifier.testTag("ai_website_autodetect_toggle"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoFixHigh,
                                        contentDescription = "تبديل التعرّف التلقائي على الأسئلة",
                                        tint = if (autoDetectEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = if (autoDetectEnabled) "تلقائي • آمن" else "وضع مؤقت",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { wipeSession(webView, reloadInitial = true) },
                                modifier = Modifier.testTag("ai_website_wipe_session"),
                            ) {
                                Icon(
                                    Icons.Filled.DeleteSweep,
                                    contentDescription = "مسح الجلسة والبيانات المؤقتة",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        if (isLoading && progress < 100) {
                            LinearProgressIndicator(
                                progress = { progress / 100f },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { viewContext ->
                            WebView(viewContext).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                defaultMobileUa = settings.userAgentString
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.databaseEnabled = false
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                @Suppress("DEPRECATION")
                                settings.allowFileAccessFromFileURLs = false
                                @Suppress("DEPRECATION")
                                settings.allowUniversalAccessFromFileURLs = false
                                @Suppress("DEPRECATION")
                                settings.saveFormData = false
                                @Suppress("DEPRECATION")
                                settings.savePassword = false
                                settings.javaScriptCanOpenWindowsAutomatically = false
                                settings.setSupportMultipleWindows(false)
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    settings.safeBrowsingEnabled = true
                                }
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.setSupportZoom(true)
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                settings.cacheMode = WebSettings.LOAD_NO_CACHE

                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val uri = request?.url ?: return true
                                        val scheme = uri.scheme?.lowercase().orEmpty()
                                        if (scheme == "https" || scheme == "http") {
                                            recordVisitedOrigin(uri.toString())
                                            return false
                                        }
                                        onNotify("تم حظر رابط غير مدعوم أو غير آمن داخل المعاينة.")
                                        return true
                                    }

                                    override fun onReceivedSslError(
                                        view: WebView?,
                                        handler: SslErrorHandler?,
                                        error: SslError?,
                                    ) {
                                        handler?.cancel()
                                        sslError = true
                                        isLoading = false
                                        loadError = "شهادة الأمان (SSL) لهذا الموقع غير صالحة. تم إيقاف التحميل لحمايتك."
                                    }

                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        isLoading = true
                                        loadError = null
                                        sslError = false
                                        autoDetected = null
                                        lastScanSignature = ""
                                        if (!url.isNullOrBlank() && url != "about:blank") {
                                            currentUrl = url
                                            recordVisitedOrigin(url)
                                        }
                                        canGoBack = view?.canGoBack() == true
                                        canGoForward = view?.canGoForward() == true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        isLoading = false
                                        if (!url.isNullOrBlank() && url != "about:blank") {
                                            currentUrl = url
                                            recordVisitedOrigin(url)
                                        }
                                        pageTitle = view?.title.orEmpty()
                                        canGoBack = view?.canGoBack() == true
                                        canGoForward = view?.canGoForward() == true
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?,
                                    ) {
                                        if (request?.isForMainFrame == true && !sslError) {
                                            isLoading = false
                                            loadError = "تعذر تحميل الصفحة. تأكد من الإنترنت وصحة الرابط وجرب تاني."
                                        }
                                    }
                                }

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        progress = newProgress
                                    }

                                    override fun onReceivedTitle(view: WebView?, title: String?) {
                                        if (!title.isNullOrBlank()) {
                                            pageTitle = title
                                        }
                                    }

                                    override fun onShowFileChooser(
                                        webView: WebView?,
                                        filePathCallback: ValueCallback<Array<Uri>>?,
                                        fileChooserParams: WebChromeClient.FileChooserParams?,
                                    ): Boolean {
                                        pendingFileCallback?.onReceiveValue(null)
                                        pendingFileCallback = filePathCallback
                                        return try {
                                            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                                                addCategory(Intent.CATEGORY_OPENABLE)
                                                type = "*/*"
                                                putExtra(
                                                    Intent.EXTRA_ALLOW_MULTIPLE,
                                                    fileChooserParams?.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE,
                                                )
                                            }
                                            fileChooser.launch(intent)
                                            true
                                        } catch (_: Exception) {
                                            pendingFileCallback = null
                                            false
                                        }
                                    }
                                }

                                webView = this
                                recordVisitedOrigin(initialUrl)
                                loadUrl(initialUrl)
                            }
                        },
                        update = {},
                    )

                    if (loadError != null) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(44.dp),
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = loadError.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Spacer(Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (!sslError) {
                                        Button(
                                            onClick = {
                                                loadError = null
                                                webView?.reload()
                                            },
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Text("إعادة المحاولة")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = onClose,
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Text("رجوع")
                                    }
                                }
                            }
                        }
                    }

                    // Live auto-detected questions banner + zero-screenshot 1-tap solve FAB
                    val liveDetected = autoDetected
                    val hasAutoDetected = liveDetected != null &&
                        !liveDetected.isLoginPage &&
                        (liveDetected.questionCount > 0 || liveDetected.pageType == "coding")

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 18.dp),
                    ) {
                        AnimatedVisibility(
                            visible = !isSplitView && autoDetectEnabled && hasAutoDetected && loadError == null,
                            enter = fadeIn() + slideInVertically { it / 2 },
                            exit = fadeOut() + slideOutVertically { it / 2 },
                        ) {
                            val label = when {
                                liveDetected == null -> ""
                                liveDetected.questionCount > 1 -> "تم اكتشاف ${liveDetected.questionCount} أسئلة • حل الكل تلقائياً"
                                liveDetected.questionCount == 1 -> "تم اكتشاف سؤال • حل تلقائي الآن"
                                else -> "تم اكتشاف مهمة برمجية • حل تلقائي"
                            }
                            Surface(
                                onClick = { triggerAutoSolve(resetPreviousContext = false) },
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.tertiary,
                                shadowElevation = 5.dp,
                                modifier = Modifier.testTag("ai_website_auto_solve_pill"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoFixHigh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiary,
                                    )
                                }
                            }
                        }

                        if (!isSplitView) {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    scanPageQuestions(forceUpdate = true) {
                                        showSolverSheet = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = "حل كل الأسئلة تلقائياً بالذكاء الاصطناعي",
                                    )
                                },
                                text = {
                                    Text(
                                        text = if (hasAutoDetected && (liveDetected?.questionCount ?: 0) > 0) {
                                            "حل تلقائي (${liveDetected?.questionCount})"
                                        } else {
                                            "حل تلقائي بالـ AI"
                                        },
                                        fontWeight = FontWeight.Bold,
                                    )
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("ai_website_open_solver_fab"),
                            )
                        }
                    }
                }

                if (isSplitView && !showSolverSheet) {
                    AiWebsiteSplitPanel(
                        messages = solverMessages,
                        isLoading = isSolverLoading,
                        detectedCount = autoDetected?.takeIf { !it.isLoginPage }?.questionCount ?: 0,
                        onSolveAll = { triggerAutoSolve(resetPreviousContext = false) },
                        onExpandFull = {
                            isSplitView = false
                            showSolverSheet = true
                        },
                        onFinishAndWipeSession = {
                            isSplitView = false
                            showSolverSheet = false
                            wipeSession(webView, reloadInitial = false)
                            onNotify("تم إنهاء الجلسة ومسح البيانات المؤقتة بنجاح")
                            onClose()
                        },
                        onNotify = onNotify,
                        onClose = { isSplitView = false },
                        modifier = Modifier.weight(0.85f),
                    )
                }
            }
        }

        if (showSolverSheet) {
            AiWebsiteSolverSheet(
                siteHost = AiWebsiteUrlHelper.extractHostLabel(currentUrl),
                platformKind = platformKind,
                messages = solverMessages,
                isLoading = isSolverLoading,
                error = solverError,
                taskMode = taskMode,
                onSelectTaskMode = onSelectTaskMode,
                fastMode = fastMode,
                detectedInfo = autoDetected,
                capturedSnapshots = capturedSnapshots.toList(),
                onToggleFastMode = onToggleFastMode,
                onSolveAllAutomatically = { triggerAutoSolve(resetPreviousContext = false) },
                onReadAndSolveNewChapter = { triggerAutoSolve(resetPreviousContext = true) },
                onRefreshScan = {
                    scanPageQuestions(forceUpdate = true) { info ->
                        when {
                            info == null -> onNotify("تعذر فحص الصفحة حالياً.")
                            info.isLoginPage -> onNotify("دي صفحة تسجيل دخول — التعرّف التلقائي متوقف لحماية بياناتك.")
                            info.questionCount > 0 -> onNotify("تم اكتشاف ${info.questionCount} أسئلة تلقائياً بدون تصوير ✅")
                            info.content.isNotBlank() -> onNotify("تم قراءة محتوى الصفحة تلقائياً بدون تصوير ✅")
                            else -> onNotify("مفيش نص ظاهر للقراءة في هذه الصفحة.")
                        }
                    }
                },
                onCaptureScreenOptional = {
                    if (capturedSnapshots.size >= MAX_CAPTURED_SHOTS) {
                        onNotify("وصلت للحد الأقصى (3 لقطات).")
                    } else {
                        val bmp = captureVisiblePageBitmap()
                        if (bmp != null) {
                            capturedSnapshots.add(bmp)
                            onNotify("تم التقاط صورة اختيارية (${capturedSnapshots.size}/$MAX_CAPTURED_SHOTS)")
                        }
                    }
                },
                onRemoveSnapshot = { idx ->
                    if (idx in capturedSnapshots.indices) capturedSnapshots.removeAt(idx)
                },
                onAttachPhotoBitmap = { bmp ->
                    if (capturedSnapshots.size < MAX_CAPTURED_SHOTS) capturedSnapshots.add(bmp)
                },
                onSend = { prompt, shots, mode ->
                    // Always grab latest read-only page scan automatically if no manual shots were attached
                    autoVerifyRounds = 0
                    val activeInfo = autoDetected
                    if (activeInfo != null && !activeInfo.isLoginPage && (activeInfo.questions.isNotEmpty() || activeInfo.content.isNotBlank())) {
                        submitSolverRequest(
                            prompt = prompt,
                            pageText = activeInfo.content.ifBlank { null },
                            questions = activeInfo.questions,
                            shots = shots,
                            mode = mode,
                            language = activeInfo.detectedLanguage,
                        )
                        capturedSnapshots.clear()
                    } else {
                        scanPageQuestions(forceUpdate = true) { fresh ->
                            val usable = fresh?.takeIf { !it.isLoginPage }
                            submitSolverRequest(
                                prompt = prompt,
                                pageText = usable?.content?.ifBlank { null },
                                questions = usable?.questions.orEmpty(),
                                shots = shots,
                                mode = mode,
                                language = usable?.detectedLanguage,
                            )
                            capturedSnapshots.clear()
                        }
                    }
                },
                onRetry = onRetrySolverHelp,
                onCancelStreaming = onCancelSolverStreaming,
                onResetChat = {
                    capturedSnapshots.clear()
                    onResetSolverChat()
                },
                onSpeak = onSpeak,
                onSaveToVault = { clean ->
                    val title = clean.lineSequence()
                        .map { it.trim() }
                        .firstOrNull { it.isNotBlank() }
                        ?.take(55)
                        ?: "حل من موقعي"
                    onSaveToVault(title, clean, "مسائل موقعي")
                },
                onNotify = onNotify,
                onFinishAndWipeSession = {
                    isSplitView = false
                    showSolverSheet = false
                    wipeSession(webView, reloadInitial = false)
                    onNotify("تم إنهاء الجلسة ومسح البيانات المؤقتة بنجاح")
                    onClose()
                },
                onSwitchToSplitView = {
                    showSolverSheet = false
                    isSplitView = true
                },
                onDismiss = { showSolverSheet = false },
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            val view = webView
            webView = null
            if (view != null) {
                clearEphemeralWebViewSession(
                    context = context,
                    view = view,
                    visitedOrigins = visitedOrigins.toList(),
                    reloadUrl = null,
                    destroyAfter = true,
                )
            }
            capturedSnapshots.clear()
            autoDetected = null
        }
    }
}

private val AUTO_QUESTION_SCANNER_JS = """
    (function() {
        try {
            var pwInputs = document.querySelectorAll('input[type="password"]');
            var visiblePw = false;
            for (var pIdx = 0; pIdx < pwInputs.length; pIdx++) {
                var r = pwInputs[pIdx].getBoundingClientRect();
                if (r.width > 0 && r.height > 0) { visiblePw = true; break; }
            }

            var lang = '';
            var codeEl = document.querySelector('code[class*="language-"], pre[class*="language-"], code[class*="lang-"], [data-language], [data-lang]');
            if (codeEl) {
                var cls = codeEl.className || '';
                var m = cls.match(/(?:language|lang)-([a-zA-Z0-9+#]+)/);
                lang = (m && m[1]) || codeEl.getAttribute('data-language') || codeEl.getAttribute('data-lang') || '';
            }
            if (!lang) {
                var u = (location.href || '').toLowerCase();
                if (u.indexOf('python') !== -1) lang = 'python';
                else if (u.indexOf('cpp') !== -1 || u.indexOf('c++') !== -1) lang = 'cpp';
                else if (u.indexOf('javascript') !== -1 || u.indexOf('/js') !== -1) lang = 'javascript';
                else if (u.indexOf('/java') !== -1) lang = 'java';
                else if (u.indexOf('/sql') !== -1) lang = 'sql';
                else if (u.indexOf('/html') !== -1) lang = 'html';
                else if (u.indexOf('/css') !== -1) lang = 'css';
                else if (u.indexOf('qureo') !== -1) lang = 'javascript';
            }

            var sel = (window.getSelection && window.getSelection().toString() || '').trim();
            if (sel.length > 0 && !visiblePw) {
                return JSON.stringify({
                    pageType: 'selection',
                    isLoginPage: false,
                    questionCount: 1,
                    lang: lang,
                    signature: 'sel:' + sel.length + ':' + sel.slice(0, 40),
                    content: sel.slice(0, 12000),
                    questions: [sel.slice(0, 500)]
                });
            }

            var root = document.querySelector('main, article, [role="main"], .content, .problem-statement, .chapter, #__next, #root, #app') || document.body;
            if (!root) {
                return JSON.stringify({ pageType: 'empty', isLoginPage: visiblePw, questionCount: 0, lang: lang, signature: 'empty', content: '', questions: [] });
            }

            // If visible password field exists and page looks like a login screen, stop completely for safety
            if (visiblePw) {
                var quizNodes = root.querySelectorAll('[class*="question"], [class*="quiz"], [class*="problem"], [role="radiogroup"], pre');
                if (quizNodes.length === 0) {
                    return JSON.stringify({ pageType: 'login', isLoginPage: true, questionCount: 0, lang: '', signature: 'login:' + location.href, content: '', questions: [] });
                }
            }

            var clone = root.cloneNode(true);
            // Strip any login forms and all user input/password/editable elements (never read user-entered values)
            var forms = clone.querySelectorAll('form');
            for (var f = 0; f < forms.length; f++) {
                if (forms[f].querySelector('input[type="password"], input[autocomplete*="pass"], input[name*="pass" i]')) {
                    forms[f].remove();
                }
            }
            var stripSel = 'script,style,noscript,svg,iframe,input,textarea,select,option,[type="password"],[type="email"],[contenteditable="true"],[aria-hidden="true"]';
            var nodes = clone.querySelectorAll(stripSel);
            for (var i = 0; i < nodes.length; i++) {
                nodes[i].remove();
            }

            // Preserve exact code block indentation
            var pres = clone.querySelectorAll('pre');
            var hasCodeBlock = pres.length > 0;
            for (var p = 0; p < pres.length; p++) {
                var preText = pres[p].textContent || '';
                pres[p].textContent = '\n```' + (lang || '') + '\n' + preText.replace(/\s+$/, '') + '\n```\n';
            }

            // Auto-detect distinct question/task containers
            var qSelectors = '[class*="question"], [class*="quiz-item"], [class*="problem-statement"], [class*="exercise"], [class*="challenge"], [class*="task"], [role="radiogroup"], fieldset';
            var qEls = clone.querySelectorAll(qSelectors);
            var detected = [];
            var seen = {};
            for (var q = 0; q < qEls.length && detected.length < 25; q++) {
                var el = qEls[q];
                // Skip tiny labels or outer giant wrappers containing already-added nested questions
                var qt = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
                if (qt.length < 18 || qt.length > 1800) continue;
                var key = qt.slice(0, 80);
                if (seen[key]) continue;
                var dup = false;
                for (var d = 0; d < detected.length; d++) {
                    if (detected[d].indexOf(key) !== -1 || qt.indexOf(detected[d].slice(0, 60)) !== -1) {
                        dup = true;
                        break;
                    }
                }
                if (!dup) {
                    seen[key] = true;
                    detected.push(qt.slice(0, 500));
                }
            }

            // Build clean structured content
            var rawText = (clone.innerText || clone.textContent || '');
            var lines = rawText.split(/\r?\n/);
            var cleaned = [];
            var inFence = false;
            var qLineRegex = /^(?:\d{1,2}\s*[.)\-]|س\s*\d+|السؤال\s*\d*|Q\s*\d+|Problem\s*\d*|Task\s*\d*|Exercise\s*\d*|Challenge\s*\d*|تدريب\s*\d*|مثال\s*\d*)/i;
            for (var k = 0; k < lines.length; k++) {
                var ln = lines[k];
                if (ln.trim().indexOf('```') === 0) {
                    inFence = !inFence;
                    cleaned.push(ln.trim());
                } else if (inFence) {
                    cleaned.push(ln);
                } else {
                    var t = ln.replace(/\s+/g, ' ').trim();
                    if (t.length > 0) {
                        cleaned.push(t);
                        if (detected.length < 25 && (qLineRegex.test(t) || (t.length >= 16 && t.length <= 240 && /[?؟]$/.test(t)))) {
                            var lKey = t.slice(0, 65);
                            if (!seen[lKey]) {
                                seen[lKey] = true;
                                detected.push(t.slice(0, 500));
                            }
                        }
                    }
                }
            }

            var content = cleaned.join('\n').slice(0, 12000);
            var pageType = 'reading';
            if (hasCodeBlock) pageType = 'coding';
            if (detected.length >= 2) pageType = (hasCodeBlock ? 'coding' : 'quiz');
            else if (detected.length === 1 && !hasCodeBlock) pageType = 'chapter';

            var sig = (location.href || '') + '|' + content.length + '|' + detected.length + '|' + content.slice(0, 60);
            return JSON.stringify({
                pageType: pageType,
                isLoginPage: false,
                questionCount: detected.length,
                lang: lang,
                signature: sig,
                content: content,
                questions: detected
            });
        } catch (e) {
            return JSON.stringify({ pageType: 'error', isLoginPage: false, questionCount: 0, lang: '', signature: 'err', content: '', questions: [] });
        }
    })();
""".trimIndent()

/**
 * Read-only form map: enumerates the visible inputs / choices / editors / buttons of the page
 * and tags each with a stable data-zk-id so the AI can emit fill actions for the right element.
 * Never returns anything for pages that show a visible password field.
 */
private val PAGE_FORM_MAP_JS = """
(function() {
        try {
            function docList() {
                var arr = [document];
                var frames = document.querySelectorAll('iframe');
                for (var f = 0; f < frames.length; f++) {
                    try {
                        var d = frames[f].contentDocument;
                        if (d && arr.indexOf(d) === -1) arr.push(d);
                    } catch (e) {}
                }
                return arr;
            }
            var docs = docList();
            for (var pj = 0; pj < docs.length; pj++) {
                try {
                    var pws = docs[pj].querySelectorAll('input[type="password"]');
                    for (var pi = 0; pi < pws.length; pi++) {
                        var pr = pws[pi].getBoundingClientRect();
                        if (pr.width > 0 && pr.height > 0) return '';
                    }
                } catch (e) {}
            }
            function qAll(selector) {
                var res = [];
                for (var i = 0; i < docs.length; i++) {
                    try {
                        var list = docs[i].querySelectorAll(selector);
                        for (var j = 0; j < list.length; j++) res.push(list[j]);
                    } catch (e) {}
                }
                return res;
            }
            var out = { url: location.href, title: (document.title || '').slice(0, 120), fields: [], choices: [], buttons: [] };
            var index = {};
            var seq = 0;
            function oneLine(s, max) { return String(s || '').replace(/\s+/g, ' ').trim().slice(0, max || 160); }
            function visible(el) {
                if (!el || !el.getBoundingClientRect) return false;
                var r = el.getBoundingClientRect();
                if (r.width <= 1 || r.height <= 1) return false;
                try {
                    var w = el.ownerDocument && el.ownerDocument.defaultView ? el.ownerDocument.defaultView : window;
                    var st = w.getComputedStyle(el);
                    if (st && (st.display === 'none' || st.visibility === 'hidden' || st.opacity === '0')) return false;
                } catch (e) {}
                return true;
            }
            function labelOf(el) {
                var t = '';
                try {
                    var doc = el.ownerDocument || document;
                    var id = el.getAttribute('id');
                    if (id) {
                        var l = doc.querySelector('label[for="' + id.replace(/"/g, '') + '"]');
                        if (l) t = l.innerText || l.textContent || '';
                    }
                    if (!t && el.closest) {
                        var wrap = el.closest('label');
                        if (wrap) t = wrap.innerText || wrap.textContent || '';
                    }
                    if (!t) t = el.getAttribute('aria-label') || el.getAttribute('placeholder') || el.getAttribute('title') || '';
                    if (!t && el.parentElement && el.parentElement.childElementCount < 4) t = el.parentElement.innerText || '';
                } catch (e) {}
                return oneLine(t, 130);
            }
            function contextOf(el) {
                var node = el;
                var steps = 0;
                while (node && steps < 6) {
                    var txt = oneLine(node.innerText || node.textContent || '', 260);
                    if (txt.length >= 14) return txt;
                    node = node.parentElement;
                    steps += 1;
                }
                return '';
            }
            function prefixFor(kind) {
                if (kind === 'choice') return 'o';
                if (kind === 'check') return 'c';
                if (kind === 'code') return 'e';
                if (kind === 'button') return 'b';
                return 'f';
            }
            function register(el, kind) {
                var id = prefixFor(kind) + (seq + 1);
                seq += 1;
                try { el.setAttribute('data-zk-id', id); } catch (e) { return null; }
                index[id] = { kind: kind, label: labelOf(el), context: contextOf(el) };
                return id;
            }

            var inputs = qAll('input:not([type="hidden"]):not([type="password"]):not([type="email"]):not([type="submit"]):not([type="button"]):not([type="radio"]):not([type="checkbox"]):not([type="file"]):not([type="image"]):not([type="reset"]), textarea');
            for (var i = 0; i < inputs.length && out.fields.length < 50; i++) {
                var el = inputs[i];
                if (!visible(el)) continue;
                var kind = el.tagName === 'TEXTAREA' ? 'textarea' : 'text';
                var cls = (el.className || '') + ' ' + (el.getAttribute('name') || '');
                if (/code|editor|ace|monaco|cm/i.test(cls)) kind = 'code';
                var fid = register(el, kind);
                if (!fid) continue;
                var entry = { id: fid, kind: kind, label: index[fid].label, context: index[fid].context };
                var ph = el.getAttribute('placeholder') || '';
                if (ph) entry.placeholder = oneLine(ph, 80);
                var val = '';
                try { val = el.value || ''; } catch (e) {}
                if (val) entry.currentValue = oneLine(val, 200);
                out.fields.push(entry);
            }

            var selects = qAll('select');
            for (var s = 0; s < selects.length && out.fields.length < 60; s++) {
                var sel = selects[s];
                if (!visible(sel)) continue;
                var sid = register(sel, 'select');
                if (!sid) continue;
                var opts = [];
                for (var o = 0; o < sel.options.length && opts.length < 12; o++) {
                    opts.push(oneLine(sel.options[o].text || sel.options[o].value, 60));
                }
                out.fields.push({ id: sid, kind: 'select', label: index[sid].label, context: index[sid].context, options: opts });
            }

            var radios = qAll('input[type="radio"], [role="radio"]');
            var groupMap = {};
            for (var r = 0; r < radios.length && out.choices.length < 24; r++) {
                var radio = radios[r];
                if (!visible(radio)) continue;
                var gkey = '';
                try {
                    if (radio.name) gkey = 'n:' + radio.name;
                    else {
                        var holder = radio.closest ? radio.closest('fieldset, [role="radiogroup"], [class*="question"], [class*="quiz"], li, div') : null;
                        if (!holder) holder = radio.parentElement;
                        if (holder) {
                            if (!holder.getAttribute('data-zk-group')) {
                                seq += 1;
                                holder.setAttribute('data-zk-group', 'g' + seq);
                            }
                            gkey = 'd:' + holder.getAttribute('data-zk-group');
                        }
                    }
                } catch (e) {}
                if (!gkey) gkey = 'solo:' + r;
                if (!groupMap[gkey]) {
                    groupMap[gkey] = { context: contextOf(radio), options: [] };
                    out.choices.push(groupMap[gkey]);
                }
                var oid = register(radio, 'choice');
                if (!oid) continue;
                groupMap[gkey].options.push({ id: oid, label: oneLine(labelOf(radio) || radio.value || '', 110) });
            }

            var checks = qAll('input[type="checkbox"], [role="checkbox"]');
            for (var c = 0; c < checks.length && out.fields.length < 70; c++) {
                var cb = checks[c];
                if (!visible(cb)) continue;
                var cid = register(cb, 'check');
                if (!cid) continue;
                var cEntry = { id: cid, kind: 'check', label: index[cid].label, context: index[cid].context };
                try { cEntry.checked = !!cb.checked; } catch (e) {}
                out.fields.push(cEntry);
            }

            var editors = qAll('.CodeMirror, .cm-editor, .ace_editor, .monaco-editor');
            for (var ed = 0; ed < editors.length && out.fields.length < 80; ed++) {
                var host = editors[ed];
                if (!visible(host)) continue;
                var eid = register(host, 'code');
                if (!eid) continue;
                var edKind = 'code-editor';
                if (host.classList.contains('CodeMirror')) edKind = 'codemirror5';
                else if (host.classList.contains('cm-editor')) edKind = 'codemirror6';
                else if (host.classList.contains('ace_editor')) edKind = 'ace';
                else if (host.classList.contains('monaco-editor')) edKind = 'monaco';
                out.fields.push({ id: eid, kind: 'code', editor: edKind, label: index[eid].label, context: index[eid].context });
            }

            var btns = qAll('button, [role="button"], input[type="submit"], input[type="button"], a[class*="btn"], a[class*="button"]');
            for (var b = 0; b < btns.length && out.buttons.length < 40; b++) {
                var btn = btns[b];
                if (!visible(btn)) continue;
                var btxt = oneLine(btn.innerText || btn.value || btn.getAttribute('aria-label') || btn.getAttribute('title') || '', 60);
                if (!btxt) continue;
                var bid = register(btn, 'button');
                if (!bid) continue;
                out.buttons.push({ id: bid, text: btxt });
            }

            try { window.__zkFormIndex = index; } catch (e) {}
            var json = JSON.stringify(out);
            if (json.length > 7000) {
                out.fields = out.fields.slice(0, 40);
                out.buttons = out.buttons.slice(0, 25);
                json = JSON.stringify(out);
            }
            return json;
        } catch (err) {
            return '';
        }
    })();
""".trimIndent()

/**
 * Applies a JSON array of AI-generated actions onto the live page (fills inputs, writes code
 * into editors, picks choices, ticks checkboxes, clicks buttons) using React/Vue-friendly
 * native value setters + input/change events.
 */
private val PAGE_APPLY_LIB_JS = """
function(actions) {
        var applied = 0;
        var failed = 0;
        var clicked = 0;
        function docsList() {
            var arr = [document];
            var frames = document.querySelectorAll('iframe');
            for (var f = 0; f < frames.length; f++) {
                try {
                    var d = frames[f].contentDocument;
                    if (d && arr.indexOf(d) === -1) arr.push(d);
                } catch (e) {}
            }
            return arr;
        }
        var docs = docsList();
        function asText(v) { return (v === null || v === undefined) ? '' : String(v); }
        function qSel(selector) {
            for (var i = 0; i < docs.length; i++) {
                try {
                    var el = docs[i].querySelector(selector);
                    if (el) return el;
                } catch (e) {}
            }
            return null;
        }
        function findEl(id) {
            if (!id) return null;
            var safe = asText(id).replace(/"/g, '').replace(/\\/g, '');
            var el = qSel('[data-zk-id="' + safe + '"]');
            if (el) return el;
            var alt = safe.replace(/^[a-zA-Z]+/, '');
            if (alt) el = qSel('[data-zk-id="' + alt + '"]');
            return el;
        }
        function lookupByText(hint) {
            try {
                var index = window.__zkFormIndex || {};
                var h = asText(hint).toLowerCase();
                if (h.length < 2) return null;
                var keys = Object.keys(index);
                for (var i = 0; i < keys.length; i++) {
                    var meta = index[keys[i]] || {};
                    var lab = (meta.label || '').toLowerCase();
                    var ctx = (meta.context || '').toLowerCase();
                    if ((lab && lab.indexOf(h) !== -1) || (ctx && ctx.indexOf(h) !== -1)) return findEl(keys[i]);
                }
            } catch (e) {}
            return null;
        }
        function setNativeValue(el, value) {
            try {
                var w = (el.ownerDocument && el.ownerDocument.defaultView) ? el.ownerDocument.defaultView : window;
                if (el.tagName === 'TEXTAREA') {
                    var taDesc = Object.getOwnPropertyDescriptor(w.HTMLTextAreaElement.prototype, 'value');
                    if (taDesc && taDesc.set) taDesc.set.call(el, value); else el.value = value;
                } else if (el.tagName === 'INPUT') {
                    var inDesc = Object.getOwnPropertyDescriptor(w.HTMLInputElement.prototype, 'value');
                    if (inDesc && inDesc.set) inDesc.set.call(el, value); else el.value = value;
                } else {
                    el.value = value;
                }
            } catch (e) { try { el.value = value; } catch (e2) {} }
        }
        function fire(el, name) {
            try {
                var w = (el.ownerDocument && el.ownerDocument.defaultView) ? el.ownerDocument.defaultView : window;
                el.dispatchEvent(new w.Event(name, { bubbles: true, cancelable: true }));
            } catch (e) {
                try { var ev2 = document.createEvent('Event'); ev2.initEvent(name, true, true); el.dispatchEvent(ev2); } catch (e2) {}
            }
        }
        function typeInto(el, text) {
            try { el.focus(); } catch (e) {}
            setNativeValue(el, text);
            fire(el, 'input');
            fire(el, 'change');
            fire(el, 'keyup');
            fire(el, 'blur');
        }
        function fillCodeEditor(el, text) {
            try {
                if (el.classList && el.classList.contains('CodeMirror') && el.CodeMirror) {
                    el.CodeMirror.setValue(text);
                    if (el.CodeMirror.save) { try { el.CodeMirror.save(); } catch (e) {} }
                    try { el.CodeMirror.focus(); } catch (e) {}
                    return true;
                }
            } catch (e) {}
            try {
                if (el.classList && el.classList.contains('ace_editor')) {
                    if (window.ace && window.ace.edit) { window.ace.edit(el).setValue(text, -1); return true; }
                    if (el.env && el.env.editor) { el.env.editor.setValue(text, -1); return true; }
                }
            } catch (e) {}
            try {
                var cm6 = el.querySelector ? el.querySelector('.cm-content') : null;
                if (cm6) {
                    try { cm6.focus(); } catch (e) {}
                    var doc = cm6.ownerDocument || document;
                    var w = doc.defaultView || window;
                    var range = doc.createRange();
                    range.selectNodeContents(cm6);
                    var sel = w.getSelection();
                    sel.removeAllRanges();
                    sel.addRange(range);
                    var ok = false;
                    try { ok = doc.execCommand('insertText', false, text); } catch (e) { ok = false; }
                    if (!ok) {
                        cm6.textContent = text;
                        fire(cm6, 'input');
                    }
                    return true;
                }
            } catch (e) {}
            try {
                var mona = el.querySelector ? el.querySelector('textarea') : null;
                if (mona) {
                    try { mona.focus(); } catch (e) {}
                    setNativeValue(mona, text);
                    fire(mona, 'input');
                    return true;
                }
            } catch (e) {}
            var ta = el.querySelector ? el.querySelector('textarea') : null;
            if (ta) { typeInto(ta, text); return true; }
            if (el.tagName === 'TEXTAREA' || el.tagName === 'INPUT') { typeInto(el, text); return true; }
            return false;
        }
        function chooseOption(el) {
            try { el.scrollIntoView({ block: 'center' }); } catch (e) {}
            try { el.click(); } catch (e) {}
            try {
                if (el.tagName === 'INPUT') {
                    if (!el.checked) { el.checked = true; fire(el, 'change'); }
                    if (!el.checked) {
                        var lab = el.closest ? el.closest('label') : null;
                        if (lab) lab.click();
                    }
                } else {
                    el.setAttribute('aria-checked', 'true');
                }
            } catch (e) {}
            return true;
        }
        function chooseSelect(el, wanted) {
            var want = asText(wanted).trim();
            var found = false;
            try {
                var options = el.options || [];
                for (var i = 0; i < options.length; i++) {
                    var ot = asText(options[i].text || '').trim();
                    var ov = asText(options[i].value || '').trim();
                    if (!want || ot === want || ov === want || (want && (ot.indexOf(want) !== -1 || want.indexOf(ot) !== -1))) {
                        el.selectedIndex = i;
                        found = true;
                        break;
                    }
                }
            } catch (e) {}
            fire(el, 'input');
            fire(el, 'change');
            return found || want === '';
        }

        var list = [];
        try { list = (actions && actions.length !== undefined) ? actions : []; } catch (e) { list = []; }
        for (var i = 0; i < list.length; i++) {
            var act = list[i] || {};
            var type = asText(act.type || act.action || '').toLowerCase();
            var el = findEl(act.id || act.field || act.target);
            if (!el && (act.label || act.question || act.context)) {
                el = lookupByText(act.label || act.question || act.context);
            }
            if (!el) { failed += 1; continue; }
            var ok = false;
            try {
                if (type === 'click' || type === 'press' || type === 'submit' || type === 'tap') {
                    try { el.scrollIntoView({ block: 'center' }); } catch (e) {}
                    el.click();
                    clicked += 1;
                    ok = true;
                } else if (type === 'choose' || type === 'select' || type === 'pick' || type === 'radio' || type === 'option') {
                    if (el.tagName === 'SELECT') ok = chooseSelect(el, act.text || act.value || act.answer);
                    else ok = chooseOption(el);
                } else if (type === 'check' || type === 'checkbox' || type === 'toggle') {
                    var shouldCheck = act.checked !== false;
                    if (el.tagName === 'INPUT') {
                        if (el.checked !== shouldCheck) el.click();
                        if (el.checked !== shouldCheck) { el.checked = shouldCheck; fire(el, 'change'); }
                    } else {
                        el.click();
                    }
                    ok = true;
                } else if (type === 'code' || type === 'editor' || type === 'python' || type === 'javascript' || type === 'cpp' || type === 'html' || type === 'sql' || type === 'css' || type === 'java') {
                    var codeVal = act.text !== undefined ? act.text : (act.code !== undefined ? act.code : act.value);
                    ok = fillCodeEditor(el, asText(codeVal));
                } else {
                    var txt = act.text !== undefined ? act.text : (act.value !== undefined ? act.value : (act.answer !== undefined ? act.answer : ''));
                    if (el.tagName === 'SELECT') ok = chooseSelect(el, txt);
                    else if (el.classList && (el.classList.contains('CodeMirror') || el.classList.contains('cm-editor') || el.classList.contains('ace_editor') || el.classList.contains('monaco-editor'))) ok = fillCodeEditor(el, asText(txt));
                    else if (el.getAttribute && el.getAttribute('contenteditable') === 'true') {
                        try { el.focus(); el.textContent = asText(txt); fire(el, 'input'); ok = true; } catch (e) { ok = false; }
                    } else { typeInto(el, asText(txt)); ok = true; }
                }
            } catch (e) { ok = false; }
            if (ok) applied += 1; else failed += 1;
        }
        return JSON.stringify({ applied: applied, failed: failed, clicked: clicked });
    }
""".trimIndent()

private fun scaleBitmapForAi(source: Bitmap, maxDimension: Int): Bitmap {
    val maxSide = maxOf(source.width, source.height)
    if (maxSide <= maxDimension) return source
    val scale = maxDimension.toFloat() / maxSide.toFloat()
    val targetW = (source.width * scale).toInt().coerceAtLeast(1)
    val targetH = (source.height * scale).toInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
    if (scaled !== source) {
        source.recycle()
    }
    return scaled
}

/**
 * Clears localStorage, sessionStorage, cookies for visited origins only (preserving AdminWebScreen's
 * separate session on its own domain), plus WebView cache, history, and form data.
 */
private fun clearEphemeralWebViewSession(
    context: Context,
    view: WebView,
    visitedOrigins: List<String>,
    reloadUrl: String?,
    destroyAfter: Boolean = false,
) {
    val cleaned = AtomicBoolean(false)
    val finalizeCleanup = {
        if (cleaned.compareAndSet(false, true)) {
            try {
                val cookieManager = CookieManager.getInstance()
                visitedOrigins.forEach { origin ->
                    val host = runCatching { Uri.parse(origin).host.orEmpty() }.getOrDefault("")
                    val rawCookies = runCatching { cookieManager.getCookie(origin) }.getOrNull().orEmpty()
                    if (rawCookies.isNotBlank()) {
                        rawCookies.split(";").forEach { cookie ->
                            val name = cookie.substringBefore("=").trim()
                            if (name.isNotEmpty()) {
                                cookieManager.setCookie(origin, "$name=; Max-Age=0; path=/")
                                if (host.isNotBlank()) {
                                    cookieManager.setCookie(origin, "$name=; Max-Age=0; path=/; domain=$host")
                                    cookieManager.setCookie(origin, "$name=; Max-Age=0; path=/; domain=.$host")
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Best-effort cookie expiry for visited origins.
            }

            try {
                view.clearCache(true)
                view.clearFormData()
                view.clearHistory()
                view.clearSslPreferences()
            } catch (_: Exception) {
                // Ignore cleanup errors during teardown.
            }

            try {
                WebViewDatabase.getInstance(context).clearFormData()
            } catch (_: Exception) {
                // Ignore database cleanup errors.
            }

            if (destroyAfter) {
                try {
                    view.stopLoading()
                    view.loadUrl("about:blank")
                    (view.parent as? ViewGroup)?.removeView(view)
                    view.destroy()
                } catch (_: Exception) {
                    // Ignore if already destroyed.
                }
            } else if (!reloadUrl.isNullOrBlank()) {
                try {
                    view.loadUrl(reloadUrl)
                } catch (_: Exception) {
                    // Ignore reload error.
                }
            }
        }
    }

    val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    mainHandler.postDelayed({ finalizeCleanup() }, 250L)
    try {
        view.evaluateJavascript(
            "try { localStorage.clear(); sessionStorage.clear(); } catch(e) {}",
        ) {
            finalizeCleanup()
        }
    } catch (_: Exception) {
        finalizeCleanup()
    }
}
