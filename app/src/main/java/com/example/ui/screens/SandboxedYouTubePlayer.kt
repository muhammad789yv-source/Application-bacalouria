package com.example.ui.screens

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.YouTubeUrlHelper
import com.example.utils.SafeUrl

/**
 * Controller handle allowing Compose controls (speed, loop, skip, bookmark jump, pause)
 * to drive the YouTube IFrame Player API safely without untrusted string interpolation.
 */
class YouTubePlayerController {
    internal var webView: WebView? = null

    fun seekToSeconds(seconds: Double) {
        val safe = seconds.coerceAtLeast(0.0)
        webView?.post {
            webView?.evaluateJavascript("if(window.ytSeekTo){window.ytSeekTo($safe);}", null)
        }
    }

    fun seekBySeconds(deltaSeconds: Double) {
        webView?.post {
            webView?.evaluateJavascript("if(window.ytSeekBy){window.ytSeekBy($deltaSeconds);}", null)
        }
    }

    fun setPlaybackRate(rate: Float) {
        val safe = rate.coerceIn(0.5f, 2.0f)
        webView?.post {
            webView?.evaluateJavascript("if(window.ytSetRate){window.ytSetRate($safe);}", null)
        }
    }

    fun setLoop(enabled: Boolean) {
        webView?.post {
            webView?.evaluateJavascript("if(window.ytSetLoop){window.ytSetLoop($enabled);}", null)
        }
    }

    fun pause() {
        webView?.post {
            webView?.evaluateJavascript("if(window.ytPause){window.ytPause();}", null)
        }
    }
}

private class YouTubeBridge(
    private val onReadyCallback: () -> Unit,
    private val onProgressCallback: (Long, Long) -> Unit,
    private val onStateCallback: (Int) -> Unit,
    private val onErrorCallback: (Int) -> Unit,
) {
    @JavascriptInterface
    fun onReady() {
        onReadyCallback()
    }

    @JavascriptInterface
    fun onProgress(currentSec: Double, durationSec: Double) {
        if (currentSec.isFinite() && durationSec.isFinite() && currentSec >= 0.0 && durationSec >= 0.0) {
            onProgressCallback((currentSec * 1000.0).toLong(), (durationSec * 1000.0).toLong())
        }
    }

    @JavascriptInterface
    fun onStateChange(state: Int) {
        onStateCallback(state)
    }

    @JavascriptInterface
    fun onError(code: Int) {
        onErrorCallback(code)
    }
}

/**
 * Hardened YouTube IFrame Player API wrapper that resolves Error 153 ("Video player configuration error")
 * by serving the embed inside an HTTPS app-package base URL with a strict-origin-when-cross-origin
 * Referer policy and matching `origin` parameter.
 *
 * Also supports automatic fallback from `youtube-nocookie.com` to `youtube.com`, resume playback,
 * speed/loop control, and safe link isolation.
 */
@SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
@Composable
fun SandboxedYouTubePlayer(
    youtubeId: String,
    startSeconds: Int,
    playbackSpeed: Float,
    loopEnabled: Boolean,
    controller: YouTubePlayerController,
    onProgressUpdate: (positionMs: Long, durationMs: Long) -> Unit,
    onVideoEnded: () -> Unit,
    onOpenExternal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val safeVideoId = remember(youtubeId) {
        youtubeId.trim().takeIf { YouTubeUrlHelper.isValidVideoId(it) }
    }

    if (safeVideoId == null) {
        Box(
            modifier = modifier.background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "معرّف فيديو يوتيوب غير صالح.",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }

    // Automatic host fallback (nocookie -> standard youtube.com) solves regional/embed Error 153/150 edge cases
    var useStandardHost by remember(safeVideoId) { mutableStateOf(false) }
    var retryNonce by remember(safeVideoId) { mutableIntStateOf(0) }
    var isReady by remember(safeVideoId, useStandardHost, retryNonce) { mutableStateOf(false) }
    var fatalErrorCode by remember(safeVideoId, useStandardHost, retryNonce) { mutableStateOf<Int?>(null) }

    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // App package origin strictly matches HTTPS format required by YouTube Error 153 policy
    val safeOrigin = remember(context) {
        val pkg = context.packageName.lowercase().filter { it.isLetterOrDigit() || it == '.' || it == '-' }
            .ifBlank { "baccalaureate.app" }
        "https://$pkg"
    }

    val embedHtml = remember(safeVideoId, useStandardHost, startSeconds, safeOrigin, retryNonce) {
        val host = if (useStandardHost) "https://www.youtube.com" else "https://www.youtube-nocookie.com"
        val startParam = startSeconds.coerceAtLeast(0)
        """
        <!DOCTYPE html>
        <html lang="ar">
        <head>
          <meta charset="utf-8"/>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no"/>
          <meta name="referrer" content="strict-origin-when-cross-origin"/>
          <style>
            html, body {
              margin: 0;
              padding: 0;
              width: 100%;
              height: 100%;
              background: #000;
              overflow: hidden;
            }
            #player, iframe {
              position: fixed;
              inset: 0;
              width: 100% !important;
              height: 100% !important;
              border: 0;
            }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script>
            var ytPlayer = null;
            var loopOn = ${if (loopEnabled) "true" else "false"};
            var progressTimer = null;

            function startPolling() {
              if (progressTimer) clearInterval(progressTimer);
              progressTimer = setInterval(function() {
                try {
                  if (ytPlayer && typeof ytPlayer.getCurrentTime === 'function') {
                    var t = ytPlayer.getCurrentTime() || 0;
                    var d = ytPlayer.getDuration() || 0;
                    if (window.AndroidYT && isFinite(t) && isFinite(d)) {
                      window.AndroidYT.onProgress(t, d);
                    }
                  }
                } catch (e) {}
              }, 1000);
            }

            window.ytSeekTo = function(sec) {
              try { if (ytPlayer) ytPlayer.seekTo(sec, true); } catch (e) {}
            };
            window.ytSeekBy = function(delta) {
              try {
                if (ytPlayer) {
                  var cur = ytPlayer.getCurrentTime() || 0;
                  var dur = ytPlayer.getDuration() || 0;
                  var target = Math.max(0, cur + delta);
                  if (dur > 0) target = Math.min(dur, target);
                  ytPlayer.seekTo(target, true);
                }
              } catch (e) {}
            };
            window.ytSetRate = function(rate) {
              try { if (ytPlayer) ytPlayer.setPlaybackRate(rate); } catch (e) {}
            };
            window.ytSetLoop = function(enabled) {
              loopOn = !!enabled;
            };
            window.ytPause = function() {
              try { if (ytPlayer) ytPlayer.pauseVideo(); } catch (e) {}
            };

            function onYouTubeIframeAPIReady() {
              try {
                ytPlayer = new YT.Player('player', {
                  host: '$host',
                  videoId: '$safeVideoId',
                  width: '100%',
                  height: '100%',
                  playerVars: {
                    autoplay: 1,
                    playsinline: 1,
                    rel: 0,
                    modestbranding: 1,
                    fs: 1,
                    start: $startParam,
                    origin: '$safeOrigin',
                    widget_referrer: '$safeOrigin',
                    enablejsapi: 1
                  },
                  events: {
                    onReady: function(event) {
                      try {
                        var iframe = ytPlayer.getIframe();
                        if (iframe) {
                          iframe.setAttribute('referrerpolicy', 'strict-origin-when-cross-origin');
                          iframe.setAttribute('allow', 'accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share');
                          iframe.setAttribute('allowfullscreen', 'true');
                        }
                        ytPlayer.setPlaybackRate(${playbackSpeed.coerceIn(0.5f, 2.0f)});
                      } catch (e) {}
                      if (window.AndroidYT) window.AndroidYT.onReady();
                      startPolling();
                    },
                    onStateChange: function(event) {
                      if (window.AndroidYT) window.AndroidYT.onStateChange(event.data);
                      if (event.data === 0 && loopOn && ytPlayer) {
                        ytPlayer.seekTo(0, true);
                        ytPlayer.playVideo();
                      }
                    },
                    onError: function(event) {
                      if (window.AndroidYT) window.AndroidYT.onError(event.data || 153);
                    }
                  }
                });
              } catch (e) {
                if (window.AndroidYT) window.AndroidYT.onError(153);
              }
            }

            // Load YouTube IFrame API asynchronously
            var tag = document.createElement('script');
            tag.src = 'https://www.youtube.com/iframe_api';
            tag.onerror = function() {
              if (window.AndroidYT) window.AndroidYT.onError(-2);
            };
            var firstScript = document.getElementsByTagName('script')[0];
            firstScript.parentNode.insertBefore(tag, firstScript);
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    val webView = remember(context, safeVideoId, useStandardHost, retryNonce) {
        WebView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                allowFileAccess = false
                allowContentAccess = false
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                useWideViewPort = true
                loadWithOverviewMode = true
                cacheMode = WebSettings.LOAD_DEFAULT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    safeBrowsingEnabled = true
                }
            }
            addJavascriptInterface(
                YouTubeBridge(
                    onReadyCallback = {
                        post {
                            isReady = true
                            fatalErrorCode = null
                        }
                    },
                    onProgressCallback = { posMs, durMs ->
                        post { onProgressUpdate(posMs, durMs) }
                    },
                    onStateCallback = { state ->
                        if (state == 0 && !loopEnabled) {
                            post { onVideoEnded() }
                        }
                    },
                    onErrorCallback = { code ->
                        post {
                            // Auto-fallback from youtube-nocookie to standard youtube.com once for Error 153 / 150
                            if (!useStandardHost && (code == 153 || code == 150 || code == 101)) {
                                useStandardHost = true
                            } else {
                                fatalErrorCode = code
                            }
                        }
                    },
                ),
                "AndroidYT",
            )
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val uri = request?.url ?: return true
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    if (scheme != "https") return true
                    val host = uri.host?.lowercase().orEmpty()
                    if (YouTubeUrlHelper.isAllowedEmbedHost(host) || host == context.packageName.lowercase()) {
                        return false
                    }
                    SafeUrl.openExternalUrl(context, uri.toString(), requireHttps = true)
                    return true
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame == true) {
                        post { fatalErrorCode = -2 }
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    customView = view
                    customViewCallback = callback
                }

                override fun onHideCustomView() {
                    customViewCallback?.onCustomViewHidden()
                    customView = null
                    customViewCallback = null
                }
            }
            loadDataWithBaseURL(
                "$safeOrigin/",
                embedHtml,
                "text/html",
                "UTF-8",
                null,
            )
        }
    }

    LaunchedEffect(webView) {
        controller.webView = webView
    }

    LaunchedEffect(playbackSpeed, isReady) {
        if (isReady) controller.setPlaybackRate(playbackSpeed)
    }

    LaunchedEffect(loopEnabled, isReady) {
        if (isReady) controller.setLoop(loopEnabled)
    }

    DisposableEffect(webView) {
        onDispose {
            if (controller.webView === webView) controller.webView = null
            customViewCallback?.onCustomViewHidden()
            webView.removeJavascriptInterface("AndroidYT")
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
    }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize(),
        )

        customView?.let { fsView ->
            AndroidView(
                factory = { fsView },
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            )
        }

        if (!isReady && fatalErrorCode == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Color.White)
            }
        }

        fatalErrorCode?.let { errCode ->
            val errTitle = when (errCode) {
                153 -> "خطأ تهيئة مشغل يوتيوب (153)"
                101, 150 -> "صاحب القناة منع التضمين داخل التطبيقات"
                100 -> "الفيديو غير متاح أو تم حذفه"
                -2 -> "تعذر الاتصال بخوادم يوتيوب"
                else -> "تعذر تشغيل الفيديو داخل المشغل (رمز $errCode)"
            }
            val errBody = when (errCode) {
                153 -> "جرّب إعادة التحميل أو افتح الدرس مباشرة في تطبيق يوتيوب للمتابعة من نفس الدقيقة."
                101, 150 -> "هذا الدرس يعمل مباشرة في تطبيق يوتيوب الرسمي بضغطة واحدة."
                -2 -> "تأكد من اتصالك بالإنترنت ثم أعد المحاولة."
                else -> "يمكنك إعادة المحاولة أو فتح الفيديو في يوتيوب."
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xE6080D1A))
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = null,
                        tint = Color(0xFFFCD34D),
                        modifier = Modifier.size(34.dp),
                    )
                    Text(
                        text = errTitle,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = errBody,
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                fatalErrorCode = null
                                useStandardHost = !useStandardHost
                                retryNonce++
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إعادة المحاولة")
                        }
                        Button(onClick = onOpenExternal) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("فتح في يوتيوب")
                        }
                    }
                }
            }
        }
    }
}
