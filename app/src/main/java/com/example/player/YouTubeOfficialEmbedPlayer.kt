package com.example.player

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

class YouTubeIFrameBridge(
    private val onState: (isPlaying: Boolean, isBuffering: Boolean, isEnded: Boolean) -> Unit,
    private val onProgress: (positionMs: Long, durationMs: Long) -> Unit,
    private val onEmbedError: (errorCode: Int) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onPlayerState(stateCode: Int) {
        mainHandler.post {
            when (stateCode) {
                1 -> onState(true, false, false)   // PLAYING
                2 -> onState(false, false, false)  // PAUSED
                3 -> onState(false, true, false)   // BUFFERING
                0 -> onState(false, false, true)   // ENDED
            }
        }
    }

    @JavascriptInterface
    fun onTimeUpdate(currentSeconds: Double, durationSeconds: Double) {
        mainHandler.post {
            onProgress(
                (currentSeconds * 1000.0).toLong().coerceAtLeast(0L),
                (durationSeconds * 1000.0).toLong().coerceAtLeast(0L)
            )
        }
    }

    @JavascriptInterface
    fun onPlayerError(code: Int) {
        mainHandler.post { onEmbedError(code) }
    }
}

class OfficialEmbedController {
    internal var webView: WebView? = null

    fun play() {
        webView?.evaluateJavascript("if(window.ytPlayer && ytPlayer.playVideo) ytPlayer.playVideo();", null)
    }

    fun pause() {
        webView?.evaluateJavascript("if(window.ytPlayer && ytPlayer.pauseVideo) ytPlayer.pauseVideo();", null)
    }

    fun seekTo(ms: Long) {
        val sec = (ms / 1000.0).coerceAtLeast(0.0)
        webView?.evaluateJavascript("if(window.ytPlayer && ytPlayer.seekTo) ytPlayer.seekTo($sec, true);", null)
    }

    fun setPlaybackQuality(qualityHint: String) {
        webView?.evaluateJavascript("if(window.ytPlayer && ytPlayer.setPlaybackQuality) ytPlayer.setPlaybackQuality('$qualityHint');", null)
    }

    fun toggleSubtitles(enabled: Boolean) {
        val script = if (enabled) {
            "if(window.ytPlayer && ytPlayer.loadModule) ytPlayer.loadModule('captions');"
        } else {
            "if(window.ytPlayer && ytPlayer.unloadModule) ytPlayer.unloadModule('captions');"
        }
        webView?.evaluateJavascript(script, null)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeOfficialEmbedView(
    videoId: String,
    startPositionMs: Long,
    controller: OfficialEmbedController,
    onStateChanged: (isPlaying: Boolean, isBuffering: Boolean, isEnded: Boolean) -> Unit,
    onProgressChanged: (positionMs: Long, durationMs: Long) -> Unit,
    onEmbedError: (errorCode: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestState by rememberUpdatedState(onStateChanged)
    val latestProgress by rememberUpdatedState(onProgressChanged)
    val latestError by rememberUpdatedState(onEmbedError)

    val bridge = remember {
        YouTubeIFrameBridge(
            onState = { p, b, e -> latestState(p, b, e) },
            onProgress = { pos, dur -> latestProgress(pos, dur) },
            onEmbedError = { code -> latestError(code) }
        )
    }

    val startSec = remember(videoId) { (startPositionMs / 1000L).toInt().coerceAtLeast(0) }

    val htmlPayload = remember(videoId, startSec) {
        buildYouTubeIFrameHtml(videoId = videoId, startSec = startSec)
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.webView?.apply {
                stopLoading()
                loadUrl("about:blank")
                removeJavascriptInterface("YourTubeBridge")
                removeAllViews()
                destroy()
            }
            controller.webView = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(Color.BLACK)
                isFocusable = false
                isFocusableInTouchMode = false
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    cacheMode = WebSettings.LOAD_DEFAULT
                    useWideViewPort = true
                    loadWithOverviewMode = true
                }
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            latestError(-1)
                        }
                    }
                }
                addJavascriptInterface(bridge, "YourTubeBridge")
                controller.webView = this
                loadDataWithBaseURL("https://www.youtube.com", htmlPayload, "text/html", "UTF-8", null)
            }
        }
    )

    LaunchedEffect(videoId) {
        controller.webView?.loadDataWithBaseURL(
            "https://www.youtube.com",
            htmlPayload,
            "text/html",
            "UTF-8",
            null
        )
    }
}

private fun buildYouTubeIFrameHtml(videoId: String, startSec: Int): String {
    val safeVideoId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
          <style>
            html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000000; overflow: hidden; }
            #player { width: 100%; height: 100%; }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script src="https://www.youtube.com/iframe_api"></script>
          <script>
            var ytPlayer = null;
            var pollTimer = null;
            function onYouTubeIframeAPIReady() {
              ytPlayer = new YT.Player('player', {
                videoId: '$safeVideoId',
                playerVars: {
                  autoplay: 1,
                  controls: 0,
                  rel: 0,
                  modestbranding: 1,
                  fs: 0,
                  playsinline: 1,
                  start: $startSec
                },
                events: {
                  onReady: function(e) {
                    e.target.playVideo();
                    if (pollTimer) clearInterval(pollTimer);
                    pollTimer = setInterval(function() {
                      if (ytPlayer && ytPlayer.getCurrentTime && ytPlayer.getDuration) {
                        YourTubeBridge.onTimeUpdate(ytPlayer.getCurrentTime() || 0, ytPlayer.getDuration() || 0);
                      }
                    }, 500);
                  },
                  onStateChange: function(e) {
                    YourTubeBridge.onPlayerState(e.data);
                  },
                  onError: function(e) {
                    YourTubeBridge.onPlayerError(e.data || -1);
                  }
                }
              });
            }
          </script>
        </body>
        </html>
    """.trimIndent()
}
