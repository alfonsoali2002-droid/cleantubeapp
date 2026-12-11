package com.example.ui.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.view.ViewGroup
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.preferences.CleanTubeSettings
import com.example.data.preferences.InterfaceMode
import com.example.engine.AdBlockFilter
import com.example.engine.CleanTubeScripts
import com.example.engine.RefreshRateHelper
import com.example.ui.PlayerCommand
import kotlinx.coroutines.flow.SharedFlow
import java.io.ByteArrayInputStream

private const val TV_USER_AGENT =
    "Mozilla/5.0 (SMART-TV; Linux; Tizen 8.0) AppleWebKit/537.36 (KHTML, like Gecko) SamsungBrowser/7.0 Chrome/130.0.6723.116 TV Safari/537.36"

private const val MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.6723.116 Mobile Safari/537.36"

private class CleanTubeJsBridge(
    private val onAdBlockedCallback: (Int) -> Unit,
    private val onPlaybackStateCallback: (
        videoId: String,
        title: String,
        channel: String,
        positionSeconds: Long,
        durationSeconds: Long,
        isPlaying: Boolean,
        isEnded: Boolean
    ) -> Unit,
    private val onVideoEndedCallback: (String) -> Unit
) {
    @JavascriptInterface
    fun onAdBlocked(count: Int) {
        onAdBlockedCallback(count)
    }

    @JavascriptInterface
    fun onPlaybackState(
        videoId: String,
        title: String,
        channel: String,
        positionSeconds: Long,
        durationSeconds: Long,
        isPlaying: Boolean,
        isEnded: Boolean
    ) {
        onPlaybackStateCallback(
            videoId,
            title,
            channel,
            positionSeconds,
            durationSeconds,
            isPlaying,
            isEnded
        )
    }

    @JavascriptInterface
    fun onVideoEnded(videoId: String) {
        onVideoEndedCallback(videoId)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CleanTubeWebView(
    settings: CleanTubeSettings,
    commands: SharedFlow<PlayerCommand>,
    enableBackNavigation: Boolean,
    onAdBlocked: (Int) -> Unit,
    onPlaybackState: (
        videoId: String,
        title: String,
        channel: String,
        positionSeconds: Long,
        durationSeconds: Long,
        isPlaying: Boolean,
        isEnded: Boolean
    ) -> Unit,
    onVideoEnded: (String) -> Unit,
    onSwitchToMobileMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val latestSettings by rememberUpdatedState(settings)
    val latestOnAdBlocked by rememberUpdatedState(onAdBlocked)
    val latestOnPlaybackState by rememberUpdatedState(onPlaybackState)
    val latestOnVideoEnded by rememberUpdatedState(onVideoEnded)

    var lastInterfaceMode by remember { mutableStateOf(settings.interfaceMode) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var hasLoadedOnce by remember { mutableStateOf(false) }
    var loadErrorMessage by remember { mutableStateOf<String?>(null) }

    val webView = remember(context) {
        createConfiguredWebView(
            context = context,
            settingsProvider = { latestSettings },
            onAdBlocked = { latestOnAdBlocked(it) },
            onPlaybackState = { vid, title, chan, pos, dur, playing, ended ->
                latestOnPlaybackState(vid, title, chan, pos, dur, playing, ended)
            },
            onVideoEnded = { latestOnVideoEnded(it) },
            onProgressChanged = { progress ->
                loadProgress = progress
                if (progress >= 85) hasLoadedOnce = true
            },
            onLoadError = { message -> loadErrorMessage = message }
        )
    }

    // Update User-Agent when switching between YouTube TV Leanback & Mobile Clean Web
    LaunchedEffect(settings.interfaceMode) {
        val targetUa = when (settings.interfaceMode) {
            InterfaceMode.TV_LEANBACK -> TV_USER_AGENT
            InterfaceMode.MOBILE_CLEAN -> MOBILE_USER_AGENT
        }
        if (webView.settings.userAgentString != targetUa) {
            webView.settings.userAgentString = targetUa
        }
        if (lastInterfaceMode != settings.interfaceMode) {
            lastInterfaceMode = settings.interfaceMode
            loadErrorMessage = null
            webView.loadUrl(settings.interfaceMode.url)
        }
    }

    // Initial load once + safety timeout so loading splash never blocks player
    LaunchedEffect(webView) {
        if (webView.url == null) {
            webView.settings.userAgentString = when (settings.interfaceMode) {
                InterfaceMode.TV_LEANBACK -> TV_USER_AGENT
                InterfaceMode.MOBILE_CLEAN -> MOBILE_USER_AGENT
            }
            webView.loadUrl(settings.interfaceMode.url)
        }
        kotlinx.coroutines.delay(5000)
        hasLoadedOnce = true
    }

    // Handle commands from ViewModel / Phone Remote / History / Search
    LaunchedEffect(commands, webView) {
        commands.collect { cmd ->
            when (cmd) {
                is PlayerCommand.LoadUrl -> {
                    loadErrorMessage = null
                    webView.loadUrl(cmd.url)
                }
                is PlayerCommand.RunJs -> webView.evaluateJavascript(cmd.script, null)
                PlayerCommand.Reload -> {
                    loadErrorMessage = null
                    webView.reload()
                }
                is PlayerCommand.UpdateRefreshRate -> {
                    RefreshRateHelper.applyPreferredRefreshRate(activity, cmd.fps, cmd.enabled)
                }
            }
        }
    }

    BackHandler(enabled = enableBackNavigation && webView.canGoBack()) {
        webView.goBack()
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize()
        )

        AnimatedVisibility(
            visible = !hasLoadedOnce && loadErrorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "CleanTube",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (settings.interfaceMode == InterfaceMode.TV_LEANBACK) {
                            "Preparing Ad-Free YouTube TV Theater…"
                        } else {
                            "Preparing Ad-Free Mobile Web…"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    LinearProgressIndicator(
                        progress = { (loadProgress.coerceIn(12, 100)) / 100f },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .width(220.dp)
                            .height(4.dp)
                    )
                }
            }
        }

        if (hasLoadedOnce && loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.TopCenter)
            )
        }

        loadErrorMessage?.let { errorMsg ->
            Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Unable to load video feed",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                loadErrorMessage = null
                                webView.reload()
                            }
                        ) {
                            Text("Retry")
                        }
                        if (settings.interfaceMode == InterfaceMode.TV_LEANBACK) {
                            OutlinedButton(
                                onClick = {
                                    loadErrorMessage = null
                                    onSwitchToMobileMode()
                                }
                            ) {
                                Text("Use Mobile Web")
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
private fun createConfiguredWebView(
    context: Context,
    settingsProvider: () -> CleanTubeSettings,
    onAdBlocked: (Int) -> Unit,
    onPlaybackState: (String, String, String, Long, Long, Boolean, Boolean) -> Unit,
    onVideoEnded: (String) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onLoadError: (String?) -> Unit
): WebView {
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setBackgroundColor("#090B0F".toColorInt())
        isFocusable = true
        isFocusableInTouchMode = true

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = false
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }

        addJavascriptInterface(
            CleanTubeJsBridge(
                onAdBlockedCallback = onAdBlocked,
                onPlaybackStateCallback = onPlaybackState,
                onVideoEndedCallback = onVideoEnded
            ),
            "CleanTubeBridge"
        )

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                onProgressChanged(newProgress)
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.deny()
            }
        }

        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val s = settingsProvider()
                if (s.adBlockEnabled && AdBlockFilter.shouldBlock(request?.url)) {
                    onAdBlocked(1)
                    return WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        ByteArrayInputStream(ByteArray(0))
                    )
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val host = request?.url?.host?.lowercase() ?: return false
                return !(host.contains("youtube.com") || host.contains("youtu.be") || host.contains("google.com"))
            }

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                val host = url?.let { runCatching { it.toUri().host?.lowercase() }.getOrNull() }
                    ?: return false
                return !(host.contains("youtube.com") || host.contains("youtu.be") || host.contains("google.com"))
            }

            override fun onPageStarted(
                view: WebView?,
                url: String?,
                favicon: android.graphics.Bitmap?
            ) {
                super.onPageStarted(view, url, favicon)
                onLoadError(null)
                view?.evaluateJavascript(
                    CleanTubeScripts.buildBootstrapScript(settingsProvider()),
                    null
                )
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                view?.evaluateJavascript(
                    CleanTubeScripts.buildBootstrapScript(settingsProvider()),
                    null
                )
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    val desc = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                        error?.description?.toString()
                    } else null
                    onLoadError(desc ?: "Check your internet connection and try again.")
                }
            }

            @Suppress("DEPRECATION")
            @Deprecated("Deprecated in Java")
            override fun onReceivedError(
                view: WebView?,
                errorCode: Int,
                description: String?,
                failingUrl: String?
            ) {
                super.onReceivedError(view, errorCode, description, failingUrl)
                if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M &&
                    (failingUrl == null || failingUrl == view?.url)
                ) {
                    onLoadError(description ?: "Check your internet connection and try again.")
                }
            }
        }
    }
}
