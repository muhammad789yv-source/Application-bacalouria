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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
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
import com.example.data.ChatMessage
import org.json.JSONTokener

/**
 * Full-screen ephemeral WebView preview for the student's own site ("موقعي").
 *
 * Security & zero-storage guarantees:
 * - Only HTTP/HTTPS navigation is allowed; javascript:, file:, content:, data:, intent: are blocked.
 * - Zero JS-to-Kotlin bridges (`addJavascriptInterface` is never called).
 * - File access, content access, mixed content, and popup windows are disabled.
 * - Cache mode is LOAD_NO_CACHE; form data and passwords are never saved.
 * - Never calls `CookieManager.flush()`, and on close/clear it wipes localStorage/sessionStorage,
 *   expires cookies for every origin visited during this session (leaving AdminWebScreen untouched),
 *   and clears WebView cache, history, and form data.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AiWebsitePreviewOverlay(
    initialUrl: String,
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
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var pageTitle by remember { mutableStateOf("") }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var progress by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var sslError by remember { mutableStateOf(false) }
    var showSolverSheet by remember { mutableStateOf(false) }
    var capturedSnapshot by remember { mutableStateOf<Bitmap?>(null) }
    var extractedPageText by remember { mutableStateOf<String?>(null) }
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
        capturedSnapshot = null
        extractedPageText = null
        onResetSolverChat()
        if (reloadInitial) {
            currentUrl = initialUrl
            loadError = null
            sslError = false
            onNotify("تم مسح بيانات الجلسة المؤقتة بنجاح")
        }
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
            scaleBitmapForAi(raw, maxDimension = 1280)
        }.getOrNull()
    }

    fun readSafeNonFormText(onResult: (String?) -> Unit) {
        val view = webView ?: run {
            onResult(null)
            return
        }
        // Only reads highlighted selection OR visible text after stripping form/password fields
        val js = """
            (function() {
                try {
                    var sel = (window.getSelection && window.getSelection().toString() || '').trim();
                    if (sel.length > 0) return sel.slice(0, 4500);
                    if (!document.body) return '';
                    var clone = document.body.cloneNode(true);
                    var removeSel = 'script,style,noscript,svg,iframe,input,textarea,select,option,button,[type="password"],[contenteditable="true"]';
                    var nodes = clone.querySelectorAll(removeSel);
                    for (var i = 0; i < nodes.length; i++) {
                        nodes[i].remove();
                    }
                    var text = (clone.innerText || clone.textContent || '').replace(/\s+/g, ' ').trim();
                    return text.slice(0, 4500);
                } catch (e) {
                    return '';
                }
            })();
        """.trimIndent()
        view.evaluateJavascript(js) { rawResult ->
            val decoded = runCatching {
                if (rawResult.isNullOrBlank() || rawResult == "null") ""
                else (JSONTokener(rawResult).nextValue() as? String).orEmpty()
            }.getOrDefault("").trim()
            onResult(decoded.ifBlank { null })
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

                        // Compact navigation & privacy wipe bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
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
                                        text = "وضع مؤقت بدون حفظ",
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

                    // Floating AI Problem Solver trigger
                    ExtendedFloatingActionButton(
                        onClick = { showSolverSheet = true },
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "مساعد الذكاء الاصطناعي للموقع",
                            )
                        },
                        text = { Text("حل مسألة بالـ AI", fontWeight = FontWeight.Bold) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 18.dp)
                            .testTag("ai_website_open_solver_fab"),
                    )
                }
            }
        }

        if (showSolverSheet) {
            AiWebsiteSolverSheet(
                siteHost = AiWebsiteUrlHelper.extractHostLabel(currentUrl),
                messages = solverMessages,
                isLoading = isSolverLoading,
                error = solverError,
                fastMode = fastMode,
                capturedSnapshot = capturedSnapshot,
                extractedPageText = extractedPageText,
                onToggleFastMode = onToggleFastMode,
                onCaptureScreen = {
                    val bmp = captureVisiblePageBitmap()
                    if (bmp != null) {
                        capturedSnapshot = bmp
                        onNotify("تم التقاط لقطة مؤقتة — راجعها قبل الإرسال")
                    } else {
                        onNotify("تعذر التقاط صورة الصفحة حالياً")
                    }
                },
                onClearSnapshot = { capturedSnapshot = null },
                onReadPageText = {
                    readSafeNonFormText { text ->
                        if (!text.isNullOrBlank()) {
                            extractedPageText = text
                            onNotify("تم قراءة نص السؤال فقط بدون بيانات النماذج")
                        } else {
                            onNotify("مفيش نص ظاهر للقراءة. جرب تحديد السؤال أو تصويره")
                        }
                    }
                },
                onClearPageText = { extractedPageText = null },
                onAttachPhotoBitmap = { bmp -> capturedSnapshot = bmp },
                onSend = { prompt, pageText, bitmap ->
                    onSendSolverHelp(
                        prompt,
                        pageText,
                        bitmap,
                        AiWebsiteUrlHelper.extractHostLabel(currentUrl),
                    )
                    capturedSnapshot = null
                    extractedPageText = null
                },
                onCancelStreaming = onCancelSolverStreaming,
                onResetChat = onResetSolverChat,
                onSpeak = onSpeak,
                onSaveToVault = { clean ->
                    val title = clean.lineSequence()
                        .map { it.trim() }
                        .firstOrNull { it.isNotBlank() }
                        ?.take(55)
                        ?: "حل مسألة من موقعي"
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
            capturedSnapshot = null
            extractedPageText = null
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
    val cleaned = java.util.concurrent.atomic.AtomicBoolean(false)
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
