package com.example.ui.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import com.example.R
import com.example.data.preferences.CleanTubeSettings
import com.example.engine.AdBlockFilter
import com.example.engine.CleanTubeScripts
import com.example.ui.PlayerCommand
import kotlinx.coroutines.flow.SharedFlow
import java.io.ByteArrayInputStream

private const val TV_USER_AGENT =
    "Mozilla/5.0 (SMART-TV; Linux; Tizen 8.0) AppleWebKit/537.36 (KHTML, like Gecko) SamsungBrowser/7.0 Chrome/130.0.6723.116 TV Safari/537.36"

private const val AUTH_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 11; SHIELD Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.6099.230 Safari/537.36"

private fun isVideoWatchUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    return url.contains("/watch") || url.contains("v=") || url.contains("/shorts/")
}

private fun isGoogleAuthOrDeviceUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val uri = runCatching { url.toUri() }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    val path = uri.encodedPath?.lowercase().orEmpty()
    return host.contains("accounts.google.") ||
        host.contains("accounts.youtube.") ||
        (host.endsWith("google.com") && path.startsWith("/device")) ||
        host.endsWith("yt.be") ||
        (host.contains("youtube.com") && path.startsWith("/activate"))
}

private fun isAllowedInAppHost(host: String): Boolean {
    val h = host.lowercase()
    return h.contains("youtube.com") ||
        h.contains("youtu.be") ||
        h == "yt.be" ||
        h.endsWith(".yt.be") ||
        h.contains("google.com") ||
        h.contains("accounts.google.") ||
        h.contains("gstatic.com") ||
        h.contains("googleapis.com") ||
        h.contains("googleusercontent.com")
}

private class CleanTubeJsBridge(
    private val onVideoChangedCallback: (String) -> Unit
) {
    @JavascriptInterface
    fun onVideoChanged(videoId: String) {
        onVideoChangedCallback(videoId)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CleanTubeWebView(
    settings: CleanTubeSettings,
    commands: SharedFlow<PlayerCommand>,
    enableBackNavigation: Boolean,
    activeVideoId: String,
    onVideoChanged: (String) -> Unit,
    onExitVideoPlayback: () -> Unit,
    onToggleSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val latestSettings by rememberUpdatedState(settings)
    val latestEnableBack by rememberUpdatedState(enableBackNavigation)
    val latestActiveVideoId by rememberUpdatedState(activeVideoId)
    val latestOnVideoChanged by rememberUpdatedState(onVideoChanged)
    val latestOnExitVideoPlayback by rememberUpdatedState(onExitVideoPlayback)
    val latestOnToggleSettings by rememberUpdatedState(onToggleSettings)

    var lastBrowseUrl by remember { mutableStateOf(CleanTubeSettings.YOUTUBE_TV_URL) }
    var currentPageUrl by remember { mutableStateOf(CleanTubeSettings.YOUTUBE_TV_URL) }
    var loadErrorMessage by remember { mutableStateOf<String?>(null) }
    var rendererDead by remember { mutableStateOf(false) }
    var webViewGeneration by remember { mutableIntStateOf(0) }

    val webView = remember(context, webViewGeneration) {
        createConfiguredWebView(
            context = context,
            settingsProvider = { latestSettings },
            onVideoChanged = { latestOnVideoChanged(it) },
            onUrlVisited = { url ->
                if (!url.isNullOrBlank()) {
                    currentPageUrl = url
                    if (!isVideoWatchUrl(url) && !isGoogleAuthOrDeviceUrl(url)) {
                        lastBrowseUrl = url
                    }
                }
            },
            onLoadError = { message -> loadErrorMessage = message },
            onRendererGone = { message ->
                rendererDead = true
                loadErrorMessage = message
            }
        )
    }

    val canNavigateBackCleanly = {
        val current = webView.url ?: currentPageUrl
        latestActiveVideoId.isNotBlank() ||
            isVideoWatchUrl(current) ||
            isGoogleAuthOrDeviceUrl(current) ||
            webView.canGoBack()
    }

    val performCleanBack: () -> Unit = {
        val current = webView.url ?: currentPageUrl
        if (latestActiveVideoId.isNotBlank() || isVideoWatchUrl(current)) {
            webView.evaluateJavascript(CleanTubeScripts.pauseAndExitPlaybackScript(), null)
            latestOnExitVideoPlayback()
            val historyList = webView.copyBackForwardList()
            var targetSteps = 0
            for (idx in historyList.currentIndex - 1 downTo 0) {
                val itemUrl = historyList.getItemAtIndex(idx).url
                if (!isVideoWatchUrl(itemUrl)) {
                    targetSteps = idx - historyList.currentIndex
                    break
                }
            }
            if (targetSteps < 0 && webView.canGoBackOrForward(targetSteps)) {
                webView.goBackOrForward(targetSteps)
            } else {
                val fallback = lastBrowseUrl.takeIf { !isVideoWatchUrl(it) }
                    ?: CleanTubeSettings.YOUTUBE_TV_URL
                applyUserAgentForUrl(webView, fallback)
                webView.loadUrl(fallback)
            }
            webView.postDelayed({
                webView.evaluateJavascript(CleanTubeScripts.blurSidebarAndFocusContentScript(), null)
            }, 220L)
        } else if (webView.canGoBack()) {
            webView.goBack()
            webView.postDelayed({
                webView.evaluateJavascript(CleanTubeScripts.blurSidebarAndFocusContentScript(), null)
            }, 220L)
        } else if (isGoogleAuthOrDeviceUrl(current)) {
            applyUserAgentForUrl(webView, CleanTubeSettings.YOUTUBE_TV_URL)
            webView.loadUrl(CleanTubeSettings.YOUTUBE_TV_URL)
        }
    }

    // Re-focus WebView whenever Settings dialog closes so D-pad remote keys go straight to YouTube TV
    LaunchedEffect(enableBackNavigation, webView) {
        if (enableBackNavigation && !webView.hasFocus()) {
            webView.requestFocus()
        }
    }

    // Handle hardware TV remote keys directly on WebView (Menu -> Settings, Back -> Clean Exit)
    DisposableEffect(webView) {
        webView.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_MENU ||
                keyCode == KeyEvent.KEYCODE_INFO ||
                keyCode == KeyEvent.KEYCODE_SETTINGS
            ) {
                if (event.action == KeyEvent.ACTION_UP) {
                    latestOnToggleSettings()
                }
                true
            } else if (keyCode == KeyEvent.KEYCODE_BACK &&
                latestEnableBack &&
                canNavigateBackCleanly()
            ) {
                if (event.action == KeyEvent.ACTION_UP) {
                    performCleanBack()
                }
                true
            } else {
                false
            }
        }
        onDispose {
            webView.setOnKeyListener(null)
        }
    }

    // Live-sync config changes (quality, aspect ratio, end-screen cards, safe decoder)
    LaunchedEffect(
        settings.qualityCap,
        settings.aspectRatio,
        settings.rememberAspectRatio,
        settings.showEndScreenCards,
        settings.safeVideoDecoder
    ) {
        if (webView.url != null) {
            webView.evaluateJavascript(CleanTubeScripts.buildBootstrapScript(settings), null)
        }
    }

    // Initial load into YouTube TV
    LaunchedEffect(webView) {
        if (webView.url == null) {
            val initialUrl = currentPageUrl.takeIf { it.isNotBlank() } ?: CleanTubeSettings.YOUTUBE_TV_URL
            applyUserAgentForUrl(webView, initialUrl)
            webView.loadUrl(initialUrl)
            webView.requestFocus()
        }
    }

    // Handle explicit ViewModel commands
    LaunchedEffect(commands, webView) {
        commands.collect { cmd ->
            when (cmd) {
                is PlayerCommand.LoadUrl -> {
                    loadErrorMessage = null
                    applyUserAgentForUrl(webView, cmd.url)
                    webView.loadUrl(cmd.url)
                    webView.requestFocus()
                }
                is PlayerCommand.RunJs -> webView.evaluateJavascript(cmd.script, null)
                PlayerCommand.Reload -> {
                    loadErrorMessage = null
                    webView.reload()
                }
                PlayerCommand.ResetAuthCookies -> {
                    loadErrorMessage = null
                    val cm = CookieManager.getInstance()
                    cm.removeAllCookies {
                        cm.flush()
                        applyUserAgentForUrl(webView, CleanTubeSettings.GOOGLE_DEVICE_URL)
                        webView.loadUrl(CleanTubeSettings.GOOGLE_DEVICE_URL)
                        webView.requestFocus()
                    }
                }
            }
        }
    }

    BackHandler(enabled = enableBackNavigation && (activeVideoId.isNotBlank() || isVideoWatchUrl(currentPageUrl) || isGoogleAuthOrDeviceUrl(currentPageUrl) || webView.canGoBack())) {
        performCleanBack()
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    Box(modifier = modifier) {
        key(webViewGeneration) {
            AndroidView(
                factory = {
                    webView.also { it.requestFocus() }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        loadErrorMessage?.let { errorMsg ->
            Surface(
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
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
                        text = stringResource(R.string.error_load_title),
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
                                if (rendererDead) {
                                    rendererDead = false
                                    webViewGeneration++
                                } else {
                                    webView.reload()
                                }
                            }
                        ) {
                            Text(stringResource(R.string.action_retry))
                        }
                        OutlinedButton(
                            onClick = {
                                loadErrorMessage = null
                                applyUserAgentForUrl(webView, CleanTubeSettings.YOUTUBE_TV_URL)
                                webView.loadUrl(CleanTubeSettings.YOUTUBE_TV_URL)
                            }
                        ) {
                            Text(stringResource(R.string.action_return_tv))
                        }
                    }
                }
            }
        }
    }
}

private fun applyUserAgentForUrl(webView: WebView, url: String?) {
    val targetUa = if (isGoogleAuthOrDeviceUrl(url)) AUTH_USER_AGENT else TV_USER_AGENT
    if (webView.settings.userAgentString != targetUa) {
        webView.settings.userAgentString = targetUa
    }
}

@SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
private fun createConfiguredWebView(
    context: Context,
    settingsProvider: () -> CleanTubeSettings,
    onVideoChanged: (String) -> Unit,
    onUrlVisited: (String?) -> Unit,
    onLoadError: (String?) -> Unit,
    onRendererGone: (String) -> Unit
): WebView {
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setBackgroundColor("#090B0F".toColorInt())
        setLayerType(View.LAYER_TYPE_NONE, null)
        setInitialScale(0)
        isFocusable = true
        isFocusableInTouchMode = true

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(this, true)

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = false
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = TV_USER_AGENT
        }

        addJavascriptInterface(
            CleanTubeJsBridge(onVideoChangedCallback = onVideoChanged),
            "CleanTubeBridge"
        )

        webChromeClient = object : WebChromeClient() {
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
                val uri = request?.url ?: return false
                val host = uri.host ?: return false
                if (!isAllowedInAppHost(host)) return true
                view?.let { applyUserAgentForUrl(it, uri.toString()) }
                return false
            }

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                val host = url?.let { runCatching { it.toUri().host }.getOrNull() } ?: return false
                if (!isAllowedInAppHost(host)) return true
                view?.let { applyUserAgentForUrl(it, url) }
                return false
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                onUrlVisited(url)
                if (!isGoogleAuthOrDeviceUrl(url)) {
                    view?.evaluateJavascript(
                        CleanTubeScripts.buildBootstrapScript(settingsProvider()),
                        null
                    )
                }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                onUrlVisited(url)
                onLoadError(null)
                view?.let { applyUserAgentForUrl(it, url) }
                if (!isGoogleAuthOrDeviceUrl(url)) {
                    view?.evaluateJavascript(
                        CleanTubeScripts.buildBootstrapScript(settingsProvider()),
                        null
                    )
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                onUrlVisited(url)
                CookieManager.getInstance().flush()
                if (!isGoogleAuthOrDeviceUrl(url)) {
                    view?.evaluateJavascript(
                        CleanTubeScripts.buildBootstrapScript(settingsProvider()),
                        null
                    )
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    val desc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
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
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M &&
                    (failingUrl == null || failingUrl == view?.url)
                ) {
                    onLoadError(description ?: "Check your internet connection and try again.")
                }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                val crashed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    detail?.didCrash() ?: false
                } else {
                    false
                }
                onRendererGone(
                    if (crashed) {
                        "Video renderer restarted. Tap Retry to reload."
                    } else {
                        "Video renderer was reclaimed due to low memory. Tap Retry to continue."
                    }
                )
                return true
            }
        }
    }
}
