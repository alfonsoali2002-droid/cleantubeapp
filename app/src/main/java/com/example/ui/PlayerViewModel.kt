package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.YourTubeApplication
import com.example.data.preferences.TvAspectRatio
import com.example.data.preferences.TvQualityCap
import com.example.data.preferences.YourTubeTvSettings
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface TvWebCommand {
    data object ReloadTv : TvWebCommand
    data object OpenDeviceSignIn : TvWebCommand
    data object ReturnToTv : TvWebCommand
    data object ResetSignInSession : TvWebCommand
    data object ApplySettings : TvWebCommand
}

data class YourTubeTvUiState(
    val settings: YourTubeTvSettings = YourTubeTvSettings(),
    val showSettingsDialog: Boolean = false,
    val activeVideoId: String = ""
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = (application as YourTubeApplication).settingsRepository

    private val _uiState = MutableStateFlow(YourTubeTvUiState())
    val uiState: StateFlow<YourTubeTvUiState> = _uiState.asStateFlow()

    private val _commands = MutableSharedFlow<TvWebCommand>(extraBufferCapacity = 8)
    val commands: SharedFlow<TvWebCommand> = _commands.asSharedFlow()

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { loaded ->
                _uiState.update { it.copy(settings = loaded) }
                _commands.tryEmit(TvWebCommand.ApplySettings)
            }
        }
    }

    fun toggleSettings() {
        _uiState.update { it.copy(showSettingsDialog = !it.showSettingsDialog) }
    }

    fun openSettings() {
        _uiState.update { it.copy(showSettingsDialog = true) }
    }

    fun closeSettings() {
        _uiState.update { it.copy(showSettingsDialog = false) }
    }

    fun onVideoChanged(videoId: String) {
        _uiState.update { it.copy(activeVideoId = videoId) }
    }

    fun exitVideoPlayback() {
        _uiState.update { it.copy(activeVideoId = "") }
    }

    fun setAdFilterEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAdFilterEnabled(enabled) }
    }

    fun setQualityCap(cap: TvQualityCap) {
        viewModelScope.launch { settingsRepo.setQualityCap(cap) }
    }

    fun setAspectRatio(ratio: TvAspectRatio) {
        viewModelScope.launch { settingsRepo.setAspectRatio(ratio) }
    }

    fun setRememberAspectRatio(remember: Boolean) {
        viewModelScope.launch { settingsRepo.setRememberAspectRatio(remember) }
    }

    fun setShowEndScreenCards(show: Boolean) {
        viewModelScope.launch { settingsRepo.setShowEndScreenCards(show) }
    }

    fun setSafeHardwareDecoder(safe: Boolean) {
        viewModelScope.launch { settingsRepo.setSafeHardwareDecoder(safe) }
    }

    fun openDeviceSignIn() {
        closeSettings()
        _commands.tryEmit(TvWebCommand.OpenDeviceSignIn)
    }

    fun returnToYouTubeTv() {
        closeSettings()
        _commands.tryEmit(TvWebCommand.ReturnToTv)
    }

    fun resetSignInSession() {
        closeSettings()
        _commands.tryEmit(TvWebCommand.ResetSignInSession)
    }

    fun reloadTv() {
        _commands.tryEmit(TvWebCommand.ReloadTv)
    }
}
