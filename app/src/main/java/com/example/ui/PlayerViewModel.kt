package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.CleanTubeSettings
import com.example.data.preferences.QualityCap
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.VideoAspectRatio
import com.example.engine.CleanTubeScripts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PlayerCommand {
    data class LoadUrl(val url: String) : PlayerCommand
    data class RunJs(val script: String) : PlayerCommand
    data object Reload : PlayerCommand
    data object ResetAuthCookies : PlayerCommand
}

data class CleanTubeUiState(
    val settings: CleanTubeSettings = CleanTubeSettings(),
    val showSettingsDialog: Boolean = false,
    val activeVideoId: String = ""
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsDataStore = SettingsDataStore(application)

    private val _showSettingsDialog = MutableStateFlow(false)
    private val _activeVideoId = MutableStateFlow("")
    private var lastAspectResetVideoId: String = ""

    private val _commands = MutableSharedFlow<PlayerCommand>(extraBufferCapacity = 16)
    val commands: SharedFlow<PlayerCommand> = _commands.asSharedFlow()

    val uiState: StateFlow<CleanTubeUiState> = combine(
        settingsDataStore.settingsFlow,
        _showSettingsDialog,
        _activeVideoId
    ) { settings, showSettings, activeVideoId ->
        CleanTubeUiState(
            settings = settings,
            showSettingsDialog = showSettings,
            activeVideoId = activeVideoId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CleanTubeUiState()
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val initial = settingsDataStore.settingsFlow.first()
            if (!initial.rememberAspectRatio && initial.aspectRatio != VideoAspectRatio.FIT) {
                settingsDataStore.setAspectRatio(VideoAspectRatio.FIT)
            }
        }
    }

    fun openSettings() {
        _showSettingsDialog.value = true
    }

    fun closeSettings() {
        _showSettingsDialog.value = false
    }

    fun toggleSettings() {
        _showSettingsDialog.value = !_showSettingsDialog.value
    }

    fun onVideoChanged(videoId: String) {
        _activeVideoId.value = videoId
        if (videoId.isNotBlank() && videoId != lastAspectResetVideoId) {
            lastAspectResetVideoId = videoId
            val current = uiState.value.settings
            if (!current.rememberAspectRatio && current.aspectRatio != VideoAspectRatio.FIT) {
                viewModelScope.launch(Dispatchers.IO) {
                    settingsDataStore.setAspectRatio(VideoAspectRatio.FIT)
                    val updated = current.copy(aspectRatio = VideoAspectRatio.FIT)
                    _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
                }
            }
        }
    }

    fun exitVideoPlayback() {
        _activeVideoId.value = ""
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsDataStore.setAdBlockEnabled(enabled)
            _commands.tryEmit(PlayerCommand.Reload)
        }
    }

    fun setQualityCap(cap: QualityCap) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsDataStore.setQualityCap(cap)
            val updated = uiState.value.settings.copy(qualityCap = cap)
            _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
        }
    }

    fun setAspectRatio(ratio: VideoAspectRatio) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsDataStore.setAspectRatio(ratio)
            val updated = uiState.value.settings.copy(aspectRatio = ratio)
            _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
        }
    }

    fun setRememberAspectRatio(remember: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsDataStore.setRememberAspectRatio(remember)
            val updated = uiState.value.settings.copy(rememberAspectRatio = remember)
            _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
        }
    }

    fun setShowEndScreenCards(show: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsDataStore.setShowEndScreenCards(show)
            val updated = uiState.value.settings.copy(showEndScreenCards = show)
            _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
        }
    }

    fun setSafeVideoDecoder(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsDataStore.setSafeVideoDecoder(enabled)
            val updated = uiState.value.settings.copy(safeVideoDecoder = enabled)
            _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
        }
    }

    fun openDeviceSignIn() {
        _showSettingsDialog.value = false
        _commands.tryEmit(PlayerCommand.LoadUrl(CleanTubeSettings.GOOGLE_DEVICE_URL))
    }

    fun returnToYouTubeTv() {
        _showSettingsDialog.value = false
        _commands.tryEmit(PlayerCommand.LoadUrl(CleanTubeSettings.YOUTUBE_TV_URL))
    }

    fun resetSignInSession() {
        _showSettingsDialog.value = false
        _commands.tryEmit(PlayerCommand.ResetAuthCookies)
    }
}
