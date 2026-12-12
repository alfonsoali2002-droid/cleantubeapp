package com.example.ui.player

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.preferences.YourTubeTvSettings
import com.example.engine.AdBlockFilter
import com.example.engine.YourTubeTvScripts
import com.example.ui.TvWebCommand
import com.example.ui.theme.YourTubeTheme
import com.example.ui.theme.YtTvBackground
import com.example.ui.theme.YtTvCardSurface
import com.example.ui.theme.YtTvFocusWhite
import com.example.ui.theme.YtTvRed
import com.example.ui.theme.YtTvTextPrimary
import com.example.ui.theme.YtTvTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

private const val SMART_TV_USER_AGENT =
    "Mozilla/5.0 (SMART-TV; LINUX; Tizen 6.0) AppleWebKit/537.36 (KHTML, like Gecko) 85.0.4183.93/6.0 TV Safari/537.36"

private const val STANDARD_AUTH_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 11; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

private const val PAGE_LOAD_TIMEOUT_MS = 18_000L

private fun likelyHasHardwareDrm(): Boolean {
    val fingerprint = Build.FINGERPRINT.lowercase()
    val hardware = Build.HARDWARE.lowercase()
    val product = Build.PRODUCT.lowercase()
    val isEmulator = fingerprint.contains("generic") ||
        fingerprint.contains("emulator") ||
        hardware.contains("goldfish") ||
        hardware.contains("ranchu") ||
        product.contains("sdk") ||
        product.contains("emulator")
    return !isEmulator
}

private fun extractHostLower(url: String): String {
    val schemeEnd = url.indexOf("://")
    if (schemeEnd <= 0) return ""
    val afterScheme = schemeEnd + 3
    val pathStart = url.indexOf('/', startIndex = afterScheme)
    val queryStart = url.indexOf('?', startIndex = afterScheme)
    val end = when {
        pathStart != -1 && queryStart != -1 -> minOf(pathStart, queryStart)
        pathStart != -1 -> pathStart
        queryStart != -1 -> queryStart
        else -> url.length
    }
    return url.substring(afterScheme, end).substringBefore(':').lowercase()
}

fun isGoogleAuthOrDeviceUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val host = extractHostLower(url)
    return host.contains("accounts.google.") ||
        (host.contains("google.") && url.contains("/device"))
}

fun isMainTvHomeUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return true
    if (isVideoWatchUrl(url) || isGoogleAuthOrDeviceUrl(url)) return false
    return url.contains("youtube.com/tv") &&
        !url.contains("/search") &&
        !url.contains("#/search")
}

fun isVideoWatchUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    return url.contains("/watch") || url.contains("?v=") || url.contains("&v=")
}

fun applyUserAgentForUrl(webView: WebView, url: String?): Boolean {
    val targetUa = if (isGoogleAuthOrDeviceUrl(url)) {
        STANDARD_AUTH_USER_AGENT
    } else {
        SMART_TV_USER_AGENT
    }
    return if (webView.settings.userAgentString != targetUa) {
        webView.settings.userAgentString = targetUa
        true
    } else {
        false
    }
}

class YourTubeTvBridge(
    private val onVideoChangedCallback: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onVideoChanged(videoId: String) {
        mainHandler.post { onVideoChangedCallback(videoId) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YourTubeTvWebView(
    settings: YourTubeTvSettings,
    commands: SharedFlow<TvWebCommand>,
    isActiveOnScreen: Boolean,
    onWebViewAttached: (WebView?) -> Unit,
    onBrowseUrlChanged: (String) -> Unit,
    onVideoChanged: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (LocalInspectionMode.current) {
        Box(
            modifier = modifier
                .background(YtTvBackground)
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = YtTvTextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.preview_webview_placeholder),
                    style = MaterialTheme.typography.bodyMedium,
                    color = YtTvTextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val latestSettings by rememberUpdatedState(settings)
    val latestOnVideoChanged by rememberUpdatedState(onVideoChanged)
    val latestOnBrowseUrlChanged by rememberUpdatedState(onBrowseUrlChanged)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    val hasWidevineDrm = remember { likelyHasHardwareDrm() }

    val jsBridge = remember {
        YourTubeTvBridge { vid -> latestOnVideoChanged(vid) }
    }

    LaunchedEffect(isLoading, loadError) {
        if (isLoading && loadError == null) {
            delay(PAGE_LOAD_TIMEOUT_MS)
            if (isLoading && loadError == null) {
                isLoading = false
                loadError = context.getString(R.string.error_timeout_message)
            }
        }
    }

    LaunchedEffect(commands, webViewRef) {
        commands.collect { cmd ->
            val wv = webViewRef ?: return@collect
            when (cmd) {
                TvWebCommand.ReloadTv -> {
                    loadError = null
                    isLoading = true
                    wv.reload()
                }
                TvWebCommand.OpenDeviceSignIn -> {
                    loadError = null
                    isLoading = true
                    applyUserAgentForUrl(wv, YourTubeTvSettings.GOOGLE_DEVICE_URL)
                    wv.loadUrl(YourTubeTvSettings.GOOGLE_DEVICE_URL)
                }
                TvWebCommand.ReturnToTv -> {
                    loadError = null
                    isLoading = true
                    applyUserAgentForUrl(wv, YourTubeTvSettings.YOUTUBE_TV_URL)
                    wv.loadUrl(YourTubeTvSettings.YOUTUBE_TV_URL)
                }
                TvWebCommand.ResetSignInSession -> {
                    loadError = null
                    isLoading = true
                    CookieManager.getInstance().removeAllCookies {
                        CookieManager.getInstance().flush()
                        applyUserAgentForUrl(wv, YourTubeTvSettings.YOUTUBE_TV_URL)
                        wv.loadUrl(YourTubeTvSettings.YOUTUBE_TV_URL)
                    }
                }
                TvWebCommand.ApplySettings -> {
                    wv.evaluateJavascript(
                        YourTubeTvScripts.buildRuntimePatchScript(latestSettings),
                        null
                    )
                }
            }
        }
    }

    LaunchedEffect(isActiveOnScreen, webViewRef) {
        if (isActiveOnScreen) {
            webViewRef?.requestFocus()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onWebViewAttached(null)
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                removeJavascriptInterface("YourTubeBridge")
                removeAllViews()
                destroy()
            }
            webViewRef = null
        }
    }

    Box(modifier = modifier.background(YtTvBackground)) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("yourtube_tv_webview"),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(Color.BLACK)
                    isFocusable = true
                    isFocusableInTouchMode = true

                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    this.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        userAgentString = SMART_TV_USER_AGENT
                    }

                    addJavascriptInterface(jsBridge, "YourTubeBridge")

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            if (newProgress >= 85) {
                                isLoading = false
                            }
                        }

                        override fun onPermissionRequest(request: PermissionRequest?) {
                            if (request == null) return
                            val resources = request.resources ?: emptyArray()
                            if (resources.contains(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID) && hasWidevineDrm) {
                                request.grant(arrayOf(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID))
                            } else {
                                request.deny()
                            }
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            val emeGuard = YourTubeTvScripts.buildEarlyEmeGuardScript(hasWidevineDrm)
                            if (emeGuard.isNotEmpty()) {
                                view?.evaluateJavascript(emeGuard, null)
                            }
                        }

                        override fun onPageCommitVisible(view: WebView?, url: String?) {
                            super.onPageCommitVisible(view, url)
                            isLoading = false
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString()
                            if (latestSettings.adFilterEnabled && AdBlockFilter.shouldBlockUrl(reqUrl)) {
                                return AdBlockFilter.emptyBlockedResponse()
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            url: String?
                        ): Boolean {
                            if (view != null && url != null && applyUserAgentForUrl(view, url)) {
                                view.loadUrl(url)
                                return true
                            }
                            return false
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val target = request?.url?.toString() ?: return false
                            if (view != null && applyUserAgentForUrl(view, target)) {
                                view.loadUrl(target)
                                return true
                            }
                            return false
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            isLoading = false
                            if (!url.isNullOrBlank() && !isVideoWatchUrl(url) && !isGoogleAuthOrDeviceUrl(url)) {
                                latestOnBrowseUrlChanged(url)
                            }
                            val emeGuard = YourTubeTvScripts.buildEarlyEmeGuardScript(hasWidevineDrm)
                            if (emeGuard.isNotEmpty()) {
                                view?.evaluateJavascript(emeGuard, null)
                            }
                            view?.evaluateJavascript(
                                YourTubeTvScripts.buildRuntimePatchScript(latestSettings),
                                null
                            )
                        }

                        override fun doUpdateVisitedHistory(
                            view: WebView?,
                            url: String?,
                            isReload: Boolean
                        ) {
                            super.doUpdateVisitedHistory(view, url, isReload)
                            if (!url.isNullOrBlank() && !isVideoWatchUrl(url) && !isGoogleAuthOrDeviceUrl(url)) {
                                latestOnBrowseUrlChanged(url)
                            }
                            view?.evaluateJavascript(
                                YourTubeTvScripts.buildRuntimePatchScript(latestSettings),
                                null
                            )
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                isLoading = false
                                loadError = error?.description?.toString() ?: "Network unavailable"
                            }
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?
                        ) {
                            val status = errorResponse?.statusCode ?: 0
                            if (request?.isForMainFrame == true && status >= 400) {
                                isLoading = false
                                loadError = ctx.getString(R.string.error_http_status, status)
                            }
                        }
                    }

                    webViewRef = this
                    onWebViewAttached(this)
                    requestFocus()
                    loadUrl(YourTubeTvSettings.YOUTUBE_TV_URL)
                }
            }
        )

        if (isLoading && loadError == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = YtTvRed)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.loading_youtube_tv),
                    style = MaterialTheme.typography.bodyMedium,
                    color = YtTvTextSecondary
                )
            }
        }

        if (loadError != null) {
            TvLoadErrorOverlay(
                errorMessage = loadError.orEmpty(),
                onRetry = {
                    loadError = null
                    isLoading = true
                    val target = YourTubeTvSettings.YOUTUBE_TV_URL
                    webViewRef?.let { wv ->
                        applyUserAgentForUrl(wv, target)
                        wv.loadUrl(target)
                    }
                },
                onOpenSettings = onOpenSettings
            )
        }
    }
}

@Composable
private fun TvLoadErrorOverlay(
    errorMessage: String,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(YtTvBackground)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = YtTvCardSurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.error_load_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = YtTvTextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = YtTvTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvErrorButton(
                        label = stringResource(R.string.action_retry),
                        isPrimary = true,
                        onClick = onRetry
                    )
                    TvErrorButton(
                        label = stringResource(R.string.nav_settings),
                        isPrimary = false,
                        onClick = onOpenSettings
                    )
                }
            }
        }
    }
}

@Composable
private fun TvErrorButton(
    label: String,
    isPrimary: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        color = when {
            focused -> YtTvFocusWhite
            isPrimary -> YtTvRed
            else -> YtTvBackground
        },
        shape = RoundedCornerShape(20.dp),
        border = if (focused) BorderStroke(2.dp, YtTvRed) else null,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (focused) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )
    }
}

@Preview(device = "spec:width=1280dp,height=720dp,dpi=213")
@Composable
private fun YourTubeTvWebViewPreview() {
    YourTubeTheme {
        YourTubeTvWebView(
            settings = YourTubeTvSettings(),
            commands = remember { MutableSharedFlow() },
            isActiveOnScreen = true,
            onWebViewAttached = {},
            onBrowseUrlChanged = {},
            onVideoChanged = {},
            onOpenSettings = {},
            modifier = Modifier.fillMaxSize()
        )
    }
}
