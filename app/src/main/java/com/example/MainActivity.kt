package com.example

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.YourTubeTvSettings
import com.example.engine.YourTubeTvScripts
import com.example.ui.PlayerViewModel
import com.example.ui.TvSettingsScreen
import com.example.ui.player.YourTubeTvWebView
import com.example.ui.player.applyUserAgentForUrl
import com.example.ui.player.isGoogleAuthOrDeviceUrl
import com.example.ui.player.isMainTvHomeUrl
import com.example.ui.player.isVideoWatchUrl
import com.example.ui.theme.YourTubeTheme

class MainActivity : ComponentActivity() {
    private val playerViewModel: PlayerViewModel by viewModels()
    private var attachedWebView: WebView? = null
    private var lastBrowseUrl: String = YourTubeTvSettings.YOUTUBE_TV_URL
    private var lastBackPressTimeMs: Long = 0L

    private val backCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (!handleTvBackNavigation()) {
                handleDoubleBackExit()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        onBackPressedDispatcher.addCallback(this, backCallback)

        setContent {
            YourTubeTheme {
                YourTubeTvScreen(
                    viewModel = playerViewModel,
                    onWebViewAttached = { attachedWebView = it },
                    onBrowseUrlChanged = { lastBrowseUrl = it }
                )
            }
        }
    }

    @SuppressLint("RestrictedApi", "GestureBackNavigation")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        if (keyCode == KeyEvent.KEYCODE_MENU ||
            keyCode == KeyEvent.KEYCODE_INFO ||
            keyCode == KeyEvent.KEYCODE_SETTINGS
        ) {
            if (event.action == KeyEvent.ACTION_UP && event.repeatCount == 0) {
                playerViewModel.toggleSettings()
            }
            return true
        }

        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP && event.repeatCount == 0) {
                if (!handleTvBackNavigation()) {
                    handleDoubleBackExit()
                }
            }
            return true
        }

        return super.dispatchKeyEvent(event)
    }

    private fun handleDoubleBackExit(): Boolean {
        val now = SystemClock.elapsedRealtime()
        return if (now - lastBackPressTimeMs <= 2000L) {
            lastBackPressTimeMs = 0L
            finish()
            true
        } else {
            lastBackPressTimeMs = now
            Toast.makeText(this, R.string.press_back_again_exit, Toast.LENGTH_SHORT).show()
            false
        }
    }

    /**
     * Deterministic TV remote Back-button handling:
     * 1. Closes settings overlay if open and restores WebView focus.
     * 2. If playing a video (/watch or active video ID), pauses playback and exits straight back to browse.
     * 3. If on a secondary browse/search/device page, skips /watch entries cleanly in history.
     * 4. Returns false on main YouTube TV home so double-Back can exit cleanly.
     */
    private fun handleTvBackNavigation(): Boolean {
        val state = playerViewModel.uiState.value
        if (state.showSettingsDialog) {
            lastBackPressTimeMs = 0L
            playerViewModel.closeSettings()
            attachedWebView?.requestFocus()
            return true
        }

        val webView = attachedWebView ?: return false
        val currentUrl = webView.url ?: lastBrowseUrl
        val isWatching = state.activeVideoId.isNotBlank() || isVideoWatchUrl(currentUrl)

        if (isWatching) {
            lastBackPressTimeMs = 0L
            webView.evaluateJavascript(YourTubeTvScripts.pauseAndExitPlaybackScript(), null)
            playerViewModel.exitVideoPlayback()
            val historyList = webView.copyBackForwardList()
            var targetSteps = 0
            for (idx in historyList.currentIndex - 1 downTo 0) {
                val itemUrl = historyList.getItemAtIndex(idx).url
                if (!isVideoWatchUrl(itemUrl) && itemUrl != currentUrl) {
                    targetSteps = idx - historyList.currentIndex
                    break
                }
            }
            if (targetSteps < 0 && webView.canGoBackOrForward(targetSteps)) {
                webView.goBackOrForward(targetSteps)
            } else {
                val fallback = lastBrowseUrl.takeIf { !isVideoWatchUrl(it) }
                    ?: YourTubeTvSettings.YOUTUBE_TV_URL
                applyUserAgentForUrl(webView, fallback)
                webView.loadUrl(fallback)
            }
            webView.postDelayed({
                webView.evaluateJavascript(YourTubeTvScripts.blurSidebarAndFocusContentScript(), null)
            }, 220L)
            return true
        }

        if (isMainTvHomeUrl(currentUrl)) {
            return false
        }

        lastBackPressTimeMs = 0L
        if (webView.canGoBack()) {
            val historyList = webView.copyBackForwardList()
            var targetSteps = 0
            for (idx in historyList.currentIndex - 1 downTo 0) {
                val itemUrl = historyList.getItemAtIndex(idx).url
                if (!isVideoWatchUrl(itemUrl) && itemUrl != currentUrl) {
                    targetSteps = idx - historyList.currentIndex
                    break
                }
            }
            if (targetSteps < 0 && webView.canGoBackOrForward(targetSteps)) {
                webView.goBackOrForward(targetSteps)
            } else {
                applyUserAgentForUrl(webView, YourTubeTvSettings.YOUTUBE_TV_URL)
                webView.loadUrl(YourTubeTvSettings.YOUTUBE_TV_URL)
            }
            webView.postDelayed({
                webView.evaluateJavascript(YourTubeTvScripts.blurSidebarAndFocusContentScript(), null)
            }, 220L)
            return true
        }

        if (isGoogleAuthOrDeviceUrl(currentUrl)) {
            applyUserAgentForUrl(webView, YourTubeTvSettings.YOUTUBE_TV_URL)
            webView.loadUrl(YourTubeTvSettings.YOUTUBE_TV_URL)
            return true
        }

        return false
    }
}

@Composable
fun YourTubeTvScreen(
    viewModel: PlayerViewModel,
    onWebViewAttached: (WebView?) -> Unit = {},
    onBrowseUrlChanged: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("yourtube_tv_root")
    ) {
        YourTubeTvWebView(
            settings = uiState.settings,
            commands = viewModel.commands,
            isActiveOnScreen = !uiState.showSettingsDialog,
            onWebViewAttached = onWebViewAttached,
            onBrowseUrlChanged = onBrowseUrlChanged,
            onVideoChanged = { viewModel.onVideoChanged(it) },
            onOpenSettings = { viewModel.openSettings() },
            modifier = Modifier.fillMaxSize()
        )

        if (uiState.showSettingsDialog) {
            TvSettingsScreen(
                settings = uiState.settings,
                onSelectQuality = { viewModel.setQualityCap(it) },
                onSelectAspectRatio = { viewModel.setAspectRatio(it) },
                onToggleRememberAspectRatio = { viewModel.setRememberAspectRatio(it) },
                onToggleEndScreenCards = { viewModel.setShowEndScreenCards(it) },
                onToggleAdFilter = { viewModel.setAdFilterEnabled(it) },
                onToggleSafeDecoder = { viewModel.setSafeHardwareDecoder(it) },
                onOpenDeviceSignIn = { viewModel.openDeviceSignIn() },
                onReturnToTv = { viewModel.returnToYouTubeTv() },
                onResetSignIn = { viewModel.resetSignInSession() },
                onDismiss = { viewModel.closeSettings() }
            )
        }
    }
}
