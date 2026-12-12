package com.example

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.ImageLoader
import com.example.data.preferences.InterfaceMode
import com.example.ui.ControlSheet
import com.example.ui.PlayerViewModel
import com.example.ui.components.CleanTubeHud
import com.example.ui.player.CleanTubeWebView
import com.example.ui.sheets.CleanTubeOverlayContainer
import com.example.ui.theme.CleanTubeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val playerViewModel: PlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Coil.setImageLoader(
            ImageLoader.Builder(applicationContext)
                .dispatcher(Dispatchers.IO)
                .crossfade(false)
                .build()
        )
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
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_INFO) {
            val current = playerViewModel.uiState.value.activeSheet
            if (current == ControlSheet.NONE) {
                playerViewModel.openSheet(ControlSheet.SEARCH_AND_CONTROLS)
            } else {
                playerViewModel.closeSheet()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}

@Composable
fun CleanTubeScreen(viewModel: PlayerViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val voiceUnavailableText = stringResource(R.string.voice_unavailable)

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim()
            if (!spoken.isNullOrEmpty()) {
                viewModel.updateSearchQuery(spoken)
                viewModel.submitSearchOrUrl(spoken)
            }
        }
    }

    val launchVoiceSearch: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search CleanTube")
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            voiceLauncher.launch(intent)
        } else {
            scope.launch { snackbarHostState.showSnackbar(voiceUnavailableText) }
        }
    }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding().padding(bottom = 12.dp)
            )
        }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            CleanTubeWebView(
                settings = uiState.settings,
                commands = viewModel.commands,
                enableBackNavigation = uiState.activeSheet == ControlSheet.NONE,
                isWatchingVideo = uiState.nowPlaying.videoId.isNotBlank(),
                onExitVideoPlayback = { viewModel.exitVideoPlayback() },
                onAdBlocked = { count -> viewModel.onAdBlockedFromEngine(count) },
                onPlaybackState = { vid, title, chan, pos, dur, playing, ended ->
                    viewModel.onPlaybackStateFromEngine(vid, title, chan, pos, dur, playing, ended)
                },
                onVideoEnded = { viewModel.onVideoEndedFromEngine() },
                onSwitchToMobileMode = {
                    viewModel.setInterfaceMode(InterfaceMode.MOBILE_CLEAN)
                },
                modifier = Modifier.fillMaxSize()
            )

            CleanTubeHud(
                uiState = uiState,
                onOpenSheet = { viewModel.openSheet(it) },
                onVoiceSearch = launchVoiceSearch,
                onCycleAspectRatio = { viewModel.cycleAspectRatio() },
                onToggleHudPinned = { viewModel.toggleHudPinned() },
                onSetHudPinned = { viewModel.setHudPinned(it) },
                modifier = Modifier.align(Alignment.TopCenter)
            )

            CleanTubeOverlayContainer(
                uiState = uiState,
                viewModel = viewModel,
                onVoiceSearch = launchVoiceSearch,
                onRunJs = { js ->
                    scope.launch {
                        viewModel.submitJsCommand(js)
                    }
                },
                onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )

            // Brief on-screen label shown whenever the video Aspect Ratio changes (lightweight fade, zero shadow)
            AnimatedVisibility(
                visible = uiState.aspectRatioOverlayLabel != null,
                enter = fadeIn(animationSpec = tween(150)),
                exit = fadeOut(animationSpec = tween(150)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier.testTag("aspect_ratio_overlay_label")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AspectRatio,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "${stringResource(R.string.label_aspect_ratio)}: ${uiState.aspectRatioOverlayLabel.orEmpty()}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
