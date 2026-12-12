package com.example

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.KeyEvent
import android.webkit.WebView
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
import com.example.data.preferences.CleanTubeSettings
import com.example.engine.CleanTubeScripts
import com.example.ui.PlayerViewModel
import com.example.ui.TvSettingsScreen
import com.example.ui.player.CleanTubeWebView
import com.example.ui.player.applyUserAgentForUrl
import com.example.ui.player.isGoogleAuthOrDeviceUrl
import com.example.ui.player.isMainTvHomeUrl
import com.example.ui.player.isVideoWatchUrl
import com.example.ui.theme.CleanTubeTheme

class MainActivity : ComponentActivity() {
    private val playerViewModel: PlayerViewModel by viewModels()
    private var attachedWebView: WebView? = null
    private var lastBrowseUrl: String = CleanTubeSettings.YOUTUBE_TV_URL
    private val backCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (!handleCleanBackNavigation()) {
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
                isEnabled = true
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        onBackPressedDispatcher.addCallback(this, backCallback)

        setContent {
            CleanTubeTheme(darkTheme = true) {
                CleanTubeScreen(
                    viewModel = playerViewModel,
                    onWebViewAttached = { attachedWebView = it },
                    onBrowseUrlChanged = { lastBrowseUrl = it },
                    onBackPressed = { handleBackOrClose() }
                )
            }
        }
    }

    @SuppressLint("GestureBackNavigation")
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU ||
            keyCode == KeyEvent.KEYCODE_INFO ||
            keyCode == KeyEvent.KEYCODE_SETTINGS
        ) {
            playerViewModel.toggleSettings()
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    @SuppressLint("GestureBackNavigation")
    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            handleBackOrClose()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    @Suppress("DEPRECATION")
    @SuppressLint("GestureBackNavigation")
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!handleCleanBackNavigation()) {
            backCallback.isEnabled = false
            super.onBackPressed()
            backCallback.isEnabled = true
        }
    }

    private fun handleBackOrClose() {
        if (!handleCleanBackNavigation()) {
            finish()
        }
    }

    /**
     * Direct Back navigation:
     * - Closes settings if open.
     * - Exits video playback directly to browse/home without triggering YouTube's sidebar or history loops.
     * - Closes the screen directly when on the main TV home screen.
     */
    private fun handleCleanBackNavigation(): Boolean {
        val state = playerViewModel.uiState.value
        if (state.showSettingsDialog) {
            playerViewModel.closeSettings()
            attachedWebView?.requestFocus()
            return true
        }

        val webView = attachedWebView ?: return false
        val currentUrl = webView.url ?: lastBrowseUrl
        val isWatching = state.activeVideoId.isNotBlank() || isVideoWatchUrl(currentUrl)

        if (isWatching) {
            webView.evaluateJavascript(CleanTubeScripts.pauseAndExitPlaybackScript(), null)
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
                    ?: CleanTubeSettings.YOUTUBE_TV_URL
                applyUserAgentForUrl(webView, fallback)
                webView.loadUrl(fallback)
            }
            webView.postDelayed({
                webView.evaluateJavascript(CleanTubeScripts.blurSidebarAndFocusContentScript(), null)
            }, 220L)
            return true
        }

        if (isMainTvHomeUrl(currentUrl)) {
            return false
        }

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
                applyUserAgentForUrl(webView, CleanTubeSettings.YOUTUBE_TV_URL)
                webView.loadUrl(CleanTubeSettings.YOUTUBE_TV_URL)
            }
            webView.postDelayed({
                webView.evaluateJavascript(CleanTubeScripts.blurSidebarAndFocusContentScript(), null)
            }, 220L)
            return true
        }

        if (isGoogleAuthOrDeviceUrl(currentUrl)) {
            applyUserAgentForUrl(webView, CleanTubeSettings.YOUTUBE_TV_URL)
            webView.loadUrl(CleanTubeSettings.YOUTUBE_TV_URL)
            return true
        }

        return false
    }
}

@Composable
fun CleanTubeScreen(
    viewModel: PlayerViewModel,
    onWebViewAttached: (WebView?) -> Unit = {},
    onBrowseUrlChanged: (String) -> Unit = {},
    onBackPressed: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("cleantube_tv_root")
    ) {
        CleanTubeWebView(
            settings = uiState.settings,
            commands = viewModel.commands,
            isActiveOnScreen = !uiState.showSettingsDialog,
            onWebViewAttached = onWebViewAttached,
            onBrowseUrlChanged = onBrowseUrlChanged,
            onVideoChanged = { viewModel.onVideoChanged(it) },
            onToggleSettings = { viewModel.toggleSettings() },
            onBackPressed = onBackPressed,
            modifier = Modifier.fillMaxSize()
        )

        if (uiState.showSettingsDialog) {
            TvSettingsScreen(
                settings = uiState.settings,
                onSelectQuality = { viewModel.setQualityCap(it) },
                onSelectAspectRatio = { viewModel.setAspectRatio(it) },
                onToggleRememberAspectRatio = { viewModel.setRememberAspectRatio(it) },
                onToggleEndScreenCards = { viewModel.setShowEndScreenCards(it) },
                onToggleAdBlock = { viewModel.setAdBlockEnabled(it) },
                onToggleSafeDecoder = { viewModel.setSafeVideoDecoder(it) },
                onOpenDeviceSignIn = { viewModel.openDeviceSignIn() },
                onReturnToTv = { viewModel.returnToYouTubeTv() },
                onResetSignIn = { viewModel.resetSignInSession() },
                onDismiss = { viewModel.closeSettings() }
            )
        }
    }
}
