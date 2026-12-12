package com.example.ui.player

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.preferences.YourTubeTvSettings
import com.example.engine.AdBlockFilter
import com.example.engine.YourTubeTvScripts
import com.example.ui.TvWebCommand
import com.example.ui.theme.YtTvBackground
import com.example.ui.theme.YtTvCardSurface
import com.example.ui.theme.YtTvFocusWhite
import com.example.ui.theme.YtTvRed
import com.example.ui.theme.YtTvTextPrimary
import com.example.ui.theme.YtTvTextSecondary
import kotlinx.coroutines.flow.SharedFlow

private const val SMART_TV_USER_AGENT =
    "Mozilla/5.0 (SMART-TV; LINUX; Tizen 6.0) AppleWebKit/537.36 (KHTML, like Gecko) 85.0.4183.93/6.0 TV Safari/537.36"

private const val STANDARD_AUTH_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 11; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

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

fun isGoogleAuthOrDeviceUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull().orEmpty()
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

fun applyUserAgentForUrl(webView: WebView, url: String?) {
    val targetUa = if (isGoogleAuthOrDeviceUrl(url)) {
        STANDARD_AUTH_USER_AGENT
    } else {
        SMART_TV_USER_AGENT
    }
    if (webView.settings.userAgentString != targetUa) {
        webView.settings.userAgentString = targetUa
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
                    applyUserAgentForUrl(wv, YourTubeTvSettings.GOOGLE_DEVICE_URL)
                    wv.loadUrl(YourTubeTvSettings.GOOGLE_DEVICE_URL)
                }
                TvWebCommand.ReturnToTv -> {
                    loadError = null
                    applyUserAgentForUrl(wv, YourTubeTvSettings.YOUTUBE_TV_URL)
                    wv.loadUrl(YourTubeTvSettings.YOUTUBE_TV_URL)
                }
                TvWebCommand.ResetSignInSession -> {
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
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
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

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val target = request?.url?.toString() ?: return false
                            if (view != null) {
                                applyUserAgentForUrl(view, target)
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

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?
                        ): Boolean {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                isLoading = false
                                loadError = "WebView renderer restarted to free memory."
                                return true
                            }
                            return super.onRenderProcessGone(view, detail)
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
            CircularProgressIndicator(
                color = YtTvRed,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (loadError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(YtTvBackground),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = YtTvCardSurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.width(460.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.error_load_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = YtTvTextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = loadError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = YtTvTextSecondary
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TvErrorButton(
                                label = stringResource(R.string.action_retry),
                                isPrimary = true,
                                onClick = {
                                    loadError = null
                                    isLoading = true
                                    webViewRef?.loadUrl(YourTubeTvSettings.YOUTUBE_TV_URL)
                                }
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
