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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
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
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import org.json.JSONObject
import org.json.JSONTokener
import java.util.concurrent.atomic.AtomicBoolean

private const val MAX_CAPTURED_SHOTS = 3
private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

private data class ExtractedPagePayload(
    val text: String,
    val detectedLanguage: String?,
)

/**
 * Full-screen ephemeral WebView preview for coding and educational platforms ("موقعي").
 *
 * Security & zero-storage guarantees:
 * - Only HTTP/HTTPS navigation is allowed; javascript:, file:, content:, data:, intent: are blocked.
 * - Zero JS-to-Kotlin bridges (`addJavascriptInterface` is never called).
 * - File access, content access, mixed content, and popup windows are disabled.
 * - Cache mode is LOAD_NO_CACHE; form data and passwords are never saved.
 * - Read-only page extraction preserves `<pre>`/`<code>` indentation while strictly excluding all
 *   `<input>`, `<textarea>`, `<select>`, password fields, login forms, and editable elements.
 * - Never calls `CookieManager.flush()`, and guarantees teardown cleanup of visited origins only
 *   (leaving AdminWebScreen's separate session untouched).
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
        screenshots: List<Bitmap>,
        siteHost: String,
        mode: AiWebsiteTaskMode,
        detectedLanguage: String?,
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
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var pageTitle by remember { mutableStateOf("") }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var progress by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var sslError by remember { mutableStateOf(false) }
    var showSolverSheet by remember { mutableStateOf(false) }
    val capturedSnapshots = remember { mutableStateListOf<Bitmap>() }
    var extractedPageText by remember { mutableStateOf<String?>(null) }
    var detectedLanguage by remember { mutableStateOf<String?>(null) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val visitedOrigins = remember { mutableStateListOf<String>() }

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
        extractedPageText = null
        detectedLanguage = null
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

    /**
     * Extracts highlighted selection OR visible chapter/problem text while preserving `<pre>`/`<code>`
     * indentation and strictly removing all forms/inputs/passwords/editable fields.
     */
    fun readSafeStructuredPageContent(onResult: (ExtractedPagePayload?) -> Unit) {
        val view = webView ?: run {
            onResult(null)
            return
        }
        val js = """
            (function() {
                try {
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
                    }

                    var sel = (window.getSelection && window.getSelection().toString() || '').trim();
                    if (sel.length > 0) {
                        return JSON.stringify({ text: sel.slice(0, 12000), lang: lang });
                    }

                    var root = document.querySelector('main, article, [role="main"], .content, .problem-statement, .chapter') || document.body;
                    if (!root) return JSON.stringify({ text: '', lang: lang });

                    var clone = root.cloneNode(true);
                    // Remove login forms or anything containing password fields
                    var forms = clone.querySelectorAll('form');
                    for (var f = 0; f < forms.length; f++) {
                        if (forms[f].querySelector('input[type="password"], input[type="email"], input[autocomplete*="pass"]')) {
                            forms[f].remove();
                        }
                    }
                    var stripSel = 'script,style,noscript,svg,iframe,input,textarea,select,option,button,nav,footer,header,[type="password"],[type="email"],[contenteditable="true"],[aria-hidden="true"]';
                    var nodes = clone.querySelectorAll(stripSel);
                    for (var i = 0; i < nodes.length; i++) {
                        nodes[i].remove();
                    }

                    // Preserve exact newlines & indentation inside <pre>/<code> blocks
                    var pres = clone.querySelectorAll('pre');
                    for (var p = 0; p < pres.length; p++) {
                        var preText = pres[p].textContent || '';
                        pres[p].textContent = '\n```' + (lang || '') + '\n' + preText.replace(/\s+$/, '') + '\n```\n';
                    }

                    var rawText = (clone.innerText || clone.textContent || '');
                    var lines = rawText.split(/\r?\n/);
                    var cleaned = [];
                    var inFence = false;
                    for (var k = 0; k < lines.length; k++) {
                        var ln = lines[k];
                        if (ln.trim().indexOf('```') === 0) {
                            inFence = !inFence;
                            cleaned.push(ln.trim());
                        } else if (inFence) {
                            cleaned.push(ln);
                        } else {
                            var t = ln.replace(/\s+/g, ' ').trim();
                            if (t.length > 0) cleaned.push(t);
                        }
                    }
                    return JSON.stringify({ text: cleaned.join('\n').slice(0, 12000), lang: lang });
                } catch (e) {
                    return JSON.stringify({ text: '', lang: '' });
                }
            })();
        """.trimIndent()
        view.evaluateJavascript(js) { rawResult ->
            val payload = runCatching {
                if (rawResult.isNullOrBlank() || rawResult == "null") return@runCatching null
                val jsonString = JSONTokener(rawResult).nextValue() as? String ?: return@runCatching null
                val obj = JSONObject(jsonString)
                val text = obj.optString("text").trim()
                val lang = obj.optString("lang").trim().ifBlank { null }
                if (text.isBlank()) null else ExtractedPagePayload(text, lang)
            }.getOrNull()
            onResult(payload)
        }
    }

    fun launchQuickChapterSolve() {
        onSelectTaskMode(AiWebsiteTaskMode.SOLVE_CHAPTER)
        readSafeStructuredPageContent { payload ->
            if (payload != null) {
                extractedPageText = payload.text
                detectedLanguage = payload.detectedLanguage
                showSolverSheet = true
                onSendSolverHelp(
                    "حل جميع الأسئلة والمهام في هذا الفصل بالترتيب وبدقة عالية وتحقق من كل إجابة.",
                    payload.text,
                    capturedSnapshots.toList(),
                    AiWebsiteUrlHelper.extractHostLabel(currentUrl),
                    AiWebsiteTaskMode.SOLVE_CHAPTER,
                    payload.detectedLanguage,
                )
                capturedSnapshots.clear()
                extractedPageText = null
            } else {
                // Fallback to screenshot capture for canvas/image-heavy chapters
                val shot = captureVisiblePageBitmap()
                if (shot != null && capturedSnapshots.size < MAX_CAPTURED_SHOTS) {
                    capturedSnapshots.add(shot)
                }
                showSolverSheet = true
                onNotify("تم فتح وضع «حل الفصل» — راجع اللقطة أو أضف لقطات أخرى واضغط إرسال")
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
                                            text = "${AiWebsiteUrlHelper.extractHostLabel(currentUrl)} • بدون تخزين",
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

                        // Compact navigation, desktop mode, privacy badge & wipe bar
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
                                        text = if (isDesktopMode) "سطح مكتب • مؤقت" else "وضع مؤقت بدون حفظ",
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

                    // Dual floating actions: 1-tap "حل الفصل" + full AI Solver sheet
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 18.dp),
                    ) {
                        SmallFloatingActionButton(
                            onClick = { launchQuickChapterSolve() },
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.testTag("ai_website_quick_solve_chapter_fab"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MenuBook,
                                contentDescription = "حل الفصل كامل الآن",
                            )
                        }
                        ExtendedFloatingActionButton(
                            onClick = { showSolverSheet = true },
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "مساعد الذكاء الاصطناعي للموقع",
                                )
                            },
                            text = {
                                Text(
                                    text = if (capturedSnapshots.isNotEmpty()) "حل بالـ AI (${capturedSnapshots.size})" else "حل بالـ AI",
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
        }

        if (showSolverSheet) {
            AiWebsiteSolverSheet(
                siteHost = AiWebsiteUrlHelper.extractHostLabel(currentUrl),
                messages = solverMessages,
                isLoading = isSolverLoading,
                error = solverError,
                taskMode = taskMode,
                onSelectTaskMode = onSelectTaskMode,
                fastMode = fastMode,
                capturedSnapshots = capturedSnapshots.toList(),
                extractedPageText = extractedPageText,
                detectedLanguage = detectedLanguage,
                onToggleFastMode = onToggleFastMode,
                onCaptureScreen = {
                    if (capturedSnapshots.size >= MAX_CAPTURED_SHOTS) {
                        onNotify("وصلت للحد الأقصى (3 لقطات). احذف واحدة لإضافة غيرها.")
                    } else {
                        val bmp = captureVisiblePageBitmap()
                        if (bmp != null) {
                            capturedSnapshots.add(bmp)
                            onNotify("تم التقاط لقطة (${capturedSnapshots.size}/$MAX_CAPTURED_SHOTS) — راجعها قبل الإرسال")
                        } else {
                            onNotify("تعذر التقاط صورة الصفحة حالياً")
                        }
                    }
                },
                onRemoveSnapshot = { idx ->
                    if (idx in capturedSnapshots.indices) {
                        capturedSnapshots.removeAt(idx)
                    }
                },
                onReadPageText = {
                    readSafeStructuredPageContent { payload ->
                        if (payload != null) {
                            extractedPageText = payload.text
                            detectedLanguage = payload.detectedLanguage
                            val langHint = payload.detectedLanguage?.let { " (${it.uppercase()})" }.orEmpty()
                            onNotify("تم قراءة محتوى الصفحة$langHint بدون بيانات النماذج")
                        } else {
                            onNotify("مفيش نص ظاهر للقراءة. جرب تحديد السؤال أو التقاط صورة")
                        }
                    }
                },
                onClearPageText = {
                    extractedPageText = null
                    detectedLanguage = null
                },
                onAttachPhotoBitmap = { bmp ->
                    if (capturedSnapshots.size >= MAX_CAPTURED_SHOTS) {
                        onNotify("وصلت للحد الأقصى (3 صور).")
                    } else {
                        capturedSnapshots.add(bmp)
                    }
                },
                onSend = { prompt, pageText, shots, mode ->
                    onSendSolverHelp(
                        prompt,
                        pageText,
                        shots,
                        AiWebsiteUrlHelper.extractHostLabel(currentUrl),
                        mode,
                        detectedLanguage,
                    )
                    capturedSnapshots.clear()
                    extractedPageText = null
                },
                onRetry = onRetrySolverHelp,
                onCancelStreaming = onCancelSolverStreaming,
                onResetChat = {
                    capturedSnapshots.clear()
                    extractedPageText = null
                    detectedLanguage = null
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
            extractedPageText = null
            detectedLanguage = null
        }
    }
}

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
