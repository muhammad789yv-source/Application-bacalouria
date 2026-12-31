package com.example.ui.screens

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.net.http.SslError
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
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
 * Controller handle allowing the app's own unified Compose video controls
 * (play/pause, seekbar, ±10s, mute, speed, loop) to drive the YouTube IFrame Player API
 * without displaying YouTube's built-in control chrome.
 */
class YouTubePlayerController {
    internal var webView: WebView? = null

    fun play() {
        webView?.post {
            webView?.evaluateJavascript("if(window.ytPlay){window.ytPlay();}", null)
        }
    }

    fun pause() {
        webView?.post {
            webView?.evaluateJavascript("if(window.ytPause){window.ytPause();}", null)
        }
    }

    fun setMuted(muted: Boolean) {
        webView?.post {
            webView?.evaluateJavascript("if(window.ytSetMuted){window.ytSetMuted($muted);}", null)
        }
    }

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

    fun setQuality(qualityModeOrKey: String) {
        val safe = qualityModeOrKey.filter { it.isLetterOrDigit() || it == '_' }.ifBlank { QUALITY_MODE_MAX }
        webView?.post {
            webView?.evaluateJavascript("if(window.ytSetQuality){window.ytSetQuality('$safe');}", null)
        }
    }

    fun refreshQualityInfo() {
        webView?.post {
            webView?.evaluateJavascript("if(window.ytRefreshQuality){window.ytRefreshQuality();}", null)
        }
    }
}

private class YouTubeBridge(
    private val onReadyCallback: () -> Unit,
    private val onProgressCallback: (Long, Long, Float) -> Unit,
    private val onStateCallback: (Int) -> Unit,
    private val onErrorCallback: (Int) -> Unit,
    private val onQualityInfoCallback: (String, String) -> Unit,
) {
    @JavascriptInterface
    fun onReady() {
        onReadyCallback()
    }

    @JavascriptInterface
    fun onProgress(currentSec: Double, durationSec: Double, loadedFraction: Double) {
        if (currentSec.isFinite() && durationSec.isFinite() && currentSec >= 0.0 && durationSec >= 0.0) {
            val safeBuf = if (loadedFraction.isFinite()) loadedFraction.toFloat().coerceIn(0f, 1f) else 0f
            onProgressCallback((currentSec * 1000.0).toLong(), (durationSec * 1000.0).toLong(), safeBuf)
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

    @JavascriptInterface
    fun onQualityInfo(levelsCsv: String?, currentQuality: String?) {
        onQualityInfoCallback(levelsCsv.orEmpty(), currentQuality.orEmpty())
    }
}

/**
 * Chromeless YouTube IFrame Player API engine driven strictly by our app's own Compose controls.
 *
 * Security & Compliance:
 * - Never scrapes or extracts raw YouTube streams.
 * - Uses `controls: 0, fs: 0, modestbranding: 1, rel: 0, iv_load_policy: 3, disablekb: 1, playsinline: 1`
 *   plus `pointer-events: none` on the iframe so YouTube's built-in HUD never steals touches.
 * - Resolves Error 153 with HTTPS package origin + `strict-origin-when-cross-origin` Referer
 *   and automatic `youtube-nocookie.com` -> `youtube.com` fallback.
 */
@SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
@Composable
fun SandboxedYouTubePlayer(
    youtubeId: String,
    startSeconds: Int,
    playbackSpeed: Float,
    loopEnabled: Boolean,
    isMuted: Boolean,
    controller: YouTubePlayerController,
    onProgressUpdate: (positionMs: Long, durationMs: Long, bufferedFraction: Float) -> Unit,
    onPlaybackStateChanged: (isPlaying: Boolean, isBuffering: Boolean) -> Unit,
    onHasErrorChanged: (Boolean) -> Unit,
    onVideoEnded: () -> Unit,
    onOpenExternal: () -> Unit,
    modifier: Modifier = Modifier,
    selectedQualityId: String = QUALITY_MODE_MAX,
    onAvailableQualitiesChanged: (List<VideoQualityOption>) -> Unit = {},
    onActiveQualityChanged: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val safeVideoId = remember(youtubeId) {
        youtubeId.trim().takeIf { YouTubeUrlHelper.isValidVideoId(it) }
    }

    if (safeVideoId == null) {
        LaunchedEffect(Unit) { onHasErrorChanged(true) }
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

    var useStandardHost by remember(safeVideoId) { mutableStateOf(false) }
    var retryNonce by remember(safeVideoId) { mutableIntStateOf(0) }
    var isReady by remember(safeVideoId, useStandardHost, retryNonce) { mutableStateOf(false) }
    var fatalErrorCode by remember(safeVideoId, useStandardHost, retryNonce) { mutableStateOf<Int?>(null) }

    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    LaunchedEffect(fatalErrorCode) {
        onHasErrorChanged(fatalErrorCode != null)
    }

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
              user-select: none;
              -webkit-user-select: none;
            }
            #player, iframe {
              position: fixed;
              inset: 0;
              width: 100% !important;
              height: 100% !important;
              border: 0;
              pointer-events: none;
            }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script>
            var ytPlayer = null;
            var loopOn = ${if (loopEnabled) "true" else "false"};
            var qualityMode = '${selectedQualityId.filter { it.isLetterOrDigit() || it == '_' }.ifBlank { QUALITY_MODE_MAX }}';
            var progressTimer = null;
            var qualityTickCount = 0;
            var QUALITY_RANK = ['highres', 'hd2160', 'hd1440', 'hd1080', 'hd720', 'large', 'medium', 'small', 'tiny'];

            function sortQualityLevels(levels) {
              if (!Array.isArray(levels)) return [];
              return levels
                .filter(function(k) { return k && k !== 'auto' && k !== 'default'; })
                .sort(function(a, b) {
                  var ia = QUALITY_RANK.indexOf(a);
                  var ib = QUALITY_RANK.indexOf(b);
                  if (ia === -1) ia = 999;
                  if (ib === -1) ib = 999;
                  return ia - ib;
                });
            }

            function reportQuality() {
              try {
                if (!ytPlayer || !window.AndroidYT) return;
                var rawLevels = (typeof ytPlayer.getAvailableQualityLevels === 'function')
                  ? (ytPlayer.getAvailableQualityLevels() || []) : [];
                var levels = sortQualityLevels(rawLevels);
                var current = (typeof ytPlayer.getPlaybackQuality === 'function')
                  ? (ytPlayer.getPlaybackQuality() || '') : '';
                window.AndroidYT.onQualityInfo(levels.join(','), current);
              } catch (e) {}
            }

            function applyQualityMode(mode) {
              try {
                if (!ytPlayer) return;
                var rawLevels = (typeof ytPlayer.getAvailableQualityLevels === 'function')
                  ? (ytPlayer.getAvailableQualityLevels() || []) : [];
                var levels = sortQualityLevels(rawLevels);
                var target = 'default';
                if (mode === 'AUTO') {
                  target = 'default';
                } else if (mode === 'MAX') {
                  target = levels.length > 0 ? levels[0] : 'hd1080';
                } else if (mode && mode.indexOf('yt_') === 0) {
                  target = mode.substring(3);
                } else if (mode) {
                  target = mode;
                }
                if (typeof ytPlayer.setPlaybackQuality === 'function') {
                  ytPlayer.setPlaybackQuality(target);
                }
                if (typeof ytPlayer.setPlaybackQualityRange === 'function') {
                  if (target === 'default') {
                    ytPlayer.setPlaybackQualityRange('tiny', 'highres');
                  } else {
                    ytPlayer.setPlaybackQualityRange(target, target);
                  }
                }
              } catch (e) {}
            }

            function startPolling() {
              if (progressTimer) clearInterval(progressTimer);
              progressTimer = setInterval(function() {
                try {
                  if (ytPlayer && typeof ytPlayer.getCurrentTime === 'function') {
                    var t = ytPlayer.getCurrentTime() || 0;
                    var d = ytPlayer.getDuration() || 0;
                    var b = (typeof ytPlayer.getVideoLoadedFraction === 'function')
                      ? (ytPlayer.getVideoLoadedFraction() || 0) : 0;
                    if (window.AndroidYT && isFinite(t) && isFinite(d)) {
                      window.AndroidYT.onProgress(t, d, isFinite(b) ? b : 0);
                    }
                    qualityTickCount++;
                    if (qualityTickCount % 6 === 0) {
                      reportQuality();
                    }
                  }
                } catch (e) {}
              }, 350);
            }

            window.ytPlay = function() {
              try { if (ytPlayer) ytPlayer.playVideo(); } catch (e) {}
            };
            window.ytPause = function() {
              try { if (ytPlayer) ytPlayer.pauseVideo(); } catch (e) {}
            };
            window.ytSetMuted = function(muted) {
              try {
                if (!ytPlayer) return;
                if (muted) ytPlayer.mute(); else ytPlayer.unMute();
              } catch (e) {}
            };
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
            window.ytSetQuality = function(modeOrKey) {
              qualityMode = modeOrKey || 'MAX';
              applyQualityMode(qualityMode);
              setTimeout(reportQuality, 280);
              setTimeout(reportQuality, 1200);
            };
            window.ytRefreshQuality = function() {
              if (qualityMode === 'MAX') {
                applyQualityMode('MAX');
              }
              reportQuality();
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
                    controls: 0,
                    rel: 0,
                    modestbranding: 1,
                    iv_load_policy: 3,
                    cc_load_policy: 0,
                    disablekb: 1,
                    fs: 0,
                    start: $startParam,
                    origin: '$safeOrigin',
                    widget_referrer: '$safeOrigin',
                    enablejsapi: 1
                  },
                  events: {
                    onReady: function() {
                      try {
                        var iframe = ytPlayer.getIframe();
                        if (iframe) {
                          iframe.setAttribute('referrerpolicy', 'strict-origin-when-cross-origin');
                          iframe.setAttribute('allow', 'accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture');
                        }
                        ytPlayer.setPlaybackRate(${playbackSpeed.coerceIn(0.5f, 2.0f)});
                        if (${if (isMuted) "true" else "false"}) ytPlayer.mute(); else ytPlayer.unMute();
                        applyQualityMode(qualityMode);
                        ytPlayer.playVideo();
                      } catch (e) {}
                      if (window.AndroidYT) window.AndroidYT.onReady();
                      setTimeout(reportQuality, 350);
                      setTimeout(reportQuality, 1600);
                      startPolling();
                    },
                    onStateChange: function(event) {
                      if (window.AndroidYT) window.AndroidYT.onStateChange(event.data);
                      if (event.data === 1) {
                        if (qualityMode !== 'AUTO') {
                          applyQualityMode(qualityMode);
                        }
                        setTimeout(reportQuality, 300);
                      }
                      if (event.data === 0 && loopOn && ytPlayer) {
                        ytPlayer.seekTo(0, true);
                        ytPlayer.playVideo();
                      }
                    },
                    onPlaybackQualityChange: function(event) {
                      reportQuality();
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
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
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
                            onPlaybackStateChanged(true, false)
                        }
                    },
                    onProgressCallback = { posMs, durMs, buffered ->
                        post { onProgressUpdate(posMs, durMs, buffered) }
                    },
                    onStateCallback = { state ->
                        post {
                            when (state) {
                                1 -> onPlaybackStateChanged(true, false) // PLAYING
                                2 -> onPlaybackStateChanged(false, false) // PAUSED
                                3 -> onPlaybackStateChanged(true, true) // BUFFERING
                                0 -> { // ENDED
                                    if (!loopEnabled) {
                                        onPlaybackStateChanged(false, false)
                                        onVideoEnded()
                                    }
                                }
                                -1, 5 -> onPlaybackStateChanged(false, false) // UNSTARTED / CUED
                            }
                        }
                    },
                    onErrorCallback = { code ->
                        post {
                            if (!useStandardHost && (code == 153 || code == 150 || code == 101)) {
                                isReady = false
                                fatalErrorCode = null
                                useStandardHost = true
                            } else {
                                isReady = false
                                fatalErrorCode = code
                                onPlaybackStateChanged(false, false)
                            }
                        }
                    },
                    onQualityInfoCallback = { levelsCsv, currentKey ->
                        post {
                            val rawKeys = levelsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            if (rawKeys.isNotEmpty()) {
                                val options = VideoQualityHelper.buildYoutubeOptions(rawKeys)
                                onAvailableQualitiesChanged(options)
                            }
                            if (currentKey.isNotBlank() && currentKey != "unknown") {
                                val label = VideoQualityHelper.youtubeLabel(currentKey)
                                onActiveQualityChanged(label)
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
                    if (request.isForMainFrame) {
                        SafeUrl.openExternalUrl(context, uri.toString(), requireHttps = true)
                    }
                    return true
                }

                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?,
                ) {
                    handler?.cancel()
                    post {
                        fatalErrorCode = -2
                        onPlaybackStateChanged(false, false)
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame == true) {
                        post {
                            fatalErrorCode = -2
                            onPlaybackStateChanged(false, false)
                        }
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

    LaunchedEffect(isMuted, isReady) {
        if (isReady) controller.setMuted(isMuted)
    }

    LaunchedEffect(selectedQualityId, isReady) {
        if (isReady) controller.setQuality(selectedQualityId)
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

        fatalErrorCode?.let { errCode ->
            val errTitle = when (errCode) {
                153 -> "خطأ تهيئة تشغيل الفيديو (153)"
                101, 150 -> "المصدر منع التشغيل المضمّن داخل التطبيق"
                100 -> "الفيديو غير متاح أو تم حذفه"
                -2 -> "تعذر الاتصال بمصدر الفيديو"
                else -> "تعذر تشغيل الفيديو داخل المشغل (رمز $errCode)"
            }
            val errBody = when (errCode) {
                153 -> "جرّب إعادة المحاولة أو افتح الدرس مؤقتاً في المتصدر الخارجي للمتابعة من نفس الدقيقة."
                101, 150 -> "يمكنك فتح هذا الدرس مباشرة خارج التطبيق بضغطة واحدة."
                -2 -> "تأكد من اتصالك بالإنترنت ثم أعد المحاولة."
                else -> "يمكنك إعادة المحاولة أو فتح الرابط الخارجي."
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF0080D1A))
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
                            Text("فتح الرابط")
                        }
                    }
                }
            }
        }
    }
}
