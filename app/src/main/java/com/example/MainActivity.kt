package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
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
import com.example.ui.PlayerViewModel
import com.example.ui.TvSettingsDialog
import com.example.ui.player.CleanTubeWebView
import com.example.ui.theme.CleanTubeTheme

class MainActivity : ComponentActivity() {
    private val playerViewModel: PlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            CleanTubeTheme(darkTheme = true) {
                CleanTubeScreen(viewModel = playerViewModel)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU ||
            keyCode == KeyEvent.KEYCODE_INFO ||
            keyCode == KeyEvent.KEYCODE_SETTINGS
        ) {
            playerViewModel.toggleSettings()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}

@Composable
fun CleanTubeScreen(viewModel: PlayerViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("cleantube_tv_root")
    ) {
        CleanTubeWebView(
            settings = uiState.settings,
            commands = viewModel.commands,
            enableBackNavigation = !uiState.showSettingsDialog,
            activeVideoId = uiState.activeVideoId,
            onVideoChanged = { viewModel.onVideoChanged(it) },
            onExitVideoPlayback = { viewModel.exitVideoPlayback() },
            onToggleSettings = { viewModel.toggleSettings() },
            modifier = Modifier.fillMaxSize()
        )

        if (uiState.showSettingsDialog) {
            TvSettingsDialog(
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
