package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.TelegramVideoRef
import com.example.utils.SafeUrl

/**
 * In-app cookie-enabled WebView player for Telegram channel posts when a direct MP4 URL
 * cannot be extracted (for example, private channels `t.me/c/...` or embed-only posts).
 * Private channels require the student to sign in to Telegram with an authorized member
 * account inside this view; cookies are persisted by Android WebView so they only log in once.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SandboxedTelegramWebPlayer(
    telegramRef: TelegramVideoRef,
    onOpenExternal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var useFullWeb by remember(telegramRef.normalizedUrl) { mutableStateOf(telegramRef.isPrivate) }
    var isLoading by remember(telegramRef.normalizedUrl) { mutableStateOf(true) }
    var loadError by remember(telegramRef.normalizedUrl) { mutableStateOf<String?>(null) }
    var reloadNonce by remember(telegramRef.normalizedUrl) { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val targetUrl = remember(telegramRef, useFullWeb) {
        if (useFullWeb) telegramRef.webUrl else telegramRef.embedUrl
    }

    fun isAllowedTelegramUri(uri: Uri?): Boolean {
        if (uri == null) return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        return scheme == "https" && (
            host == "t.me" ||
                host.endsWith(".t.me") ||
                host == "telegram.me" ||
                host == "telegram.org" ||
                host.endsWith(".telegram.org") ||
                host.endsWith(".telesco.pe")
            )
    }

    val safeTargetUrl = remember(targetUrl) {
        targetUrl.takeIf { isAllowedTelegramUri(SafeUrl.parseSafeHttpUri(it, requireHttps = true)) }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                runCatching {
                    (parent as? ViewGroup)?.removeView(this)
                    stopLoading()
                    loadUrl("about:blank")
                    destroy()
                }
            }
            webViewRef = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (loadError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = loadError ?: "تعذر تحميل فيديو تيليجرام.",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            loadError = null
                            isLoading = true
                            reloadNonce++
                        },
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إعادة المحاولة")
                    }
                    OutlinedButton(onClick = onOpenExternal) {
                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("فتح في تيليجرام", color = Color.White)
                    }
                }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setBackgroundColor(android.graphics.Color.BLACK)
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            builtInZoomControls = false
                            displayZoomControls = false
                            allowFileAccess = false
                            allowContentAccess = false
                            @Suppress("DEPRECATION")
                            allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            allowUniversalAccessFromFileURLs = false
                            javaScriptCanOpenWindowsAutomatically = false
                            setSupportMultipleWindows(false)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                safeBrowsingEnabled = true
                            }
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        }
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val uri = request?.url ?: return true
                                return if (isAllowedTelegramUri(uri)) {
                                    false
                                } else {
                                    if (request.isForMainFrame && SafeUrl.isSafeHttpUrl(uri.toString())) {
                                        onOpenExternal()
                                    }
                                    true
                                }
                            }

                            override fun onReceivedSslError(
                                view: WebView?,
                                handler: SslErrorHandler?,
                                error: SslError?,
                            ) {
                                handler?.cancel()
                                isLoading = false
                                loadError = "تعذر التحقق من شهادة الأمان لموقع تيليجرام. تم إلغاء الاتصال لحمايتك."
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                isLoading = true
                                loadError = null
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                CookieManager.getInstance().flush()
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    isLoading = false
                                    loadError = "تعذر الاتصال بصفحة تيليجرام. تأكد من الإنترنت أو جرّب فتح الرابط مباشرة."
                                }
                            }
                        }
                        webViewRef = this
                        if (safeTargetUrl != null) {
                            loadUrl(safeTargetUrl)
                        } else {
                            isLoading = false
                            loadError = "رابط تيليجرام غير آمن أو غير مدعوم."
                        }
                    }
                },
                update = { view ->
                    val currentLoaded = view.tag as? Pair<String, Int>
                    val target = safeTargetUrl ?: return@AndroidView
                    val desired = target to reloadNonce
                    if (currentLoaded != desired) {
                        view.tag = desired
                        isLoading = true
                        loadError = null
                        view.loadUrl(target)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("telegram_web_player_view"),
            )
        }

        if (isLoading && loadError == null) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp),
            )
        }

        // Compact non-blocking top bar with honest private-channel notice & mode switch
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (telegramRef.isPrivate) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            tint = Color(0xFFFCD34D),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = if (telegramRef.isPrivate) "قناة خاصة • سجّل دخول تيليجرام" else "مشغل تيليجرام المدمج",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!telegramRef.isPrivate) {
                    Surface(
                        onClick = { useFullWeb = !useFullWeb },
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier.testTag("telegram_switch_mode_chip"),
                    ) {
                        Text(
                            text = if (useFullWeb) "وضع مبسّط" else "عرض كامل",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                IconButton(
                    onClick = {
                        loadError = null
                        isLoading = true
                        reloadNonce++
                    },
                    modifier = Modifier.testTag("telegram_reload_button"),
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "تحديث مشغل تيليجرام",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onOpenExternal,
                    modifier = Modifier.testTag("telegram_open_external_button"),
                ) {
                    Icon(
                        Icons.Filled.OpenInBrowser,
                        contentDescription = "فتح في تطبيق تيليجرام",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
