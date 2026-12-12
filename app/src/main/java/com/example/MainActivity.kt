package com.example

import android.annotation.SuppressLint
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
    private var lastBackPressTimeMs: Long = 0L

    private val backCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (!handleCleanBackNavigation()) {
                handleDoubleBackExit()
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
                if (!handleCleanBackNavigation()) {
                    handleDoubleBackExit()
                }
            }
            return true
        }

        return super.dispatchKeyEvent(event)
    }

    @Suppress("DEPRECATION")
    @SuppressLint("GestureBackNavigation")
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!handleCleanBackNavigation()) {
            if (!handleDoubleBackExit()) {
                return
            }
            backCallback.isEnabled = false
            super.onBackPressed()
            backCallback.isEnabled = true
        }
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
     * Direct Back navigation:
     * - Closes settings if open.
     * - If playing a video (URL contains /watch or active playback), exits directly back to YouTube TV browse.
     * - If on a secondary browse/search/device page, navigates back cleanly instead of trapping in sidebar.
     * - Returns false when already on the main TV home browse screen so double-Back can exit cleanly.
     */
    private fun handleCleanBackNavigation(): Boolean {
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
    onBrowseUrlChanged: (String) -> Unit = {}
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
