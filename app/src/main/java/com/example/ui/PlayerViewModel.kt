package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CleanTubeDatabase
import com.example.data.local.QueueItemEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.preferences.CleanTubeSettings
import com.example.data.preferences.InterfaceMode
import com.example.data.preferences.QualityCap
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.SidebarMenuItem
import com.example.data.preferences.VideoAspectRatio
import com.example.data.repository.CleanTubeRepository
import com.example.engine.CleanTubeScripts
import com.example.engine.SponsorBlockClient
import com.example.engine.SponsorSegment
import com.example.engine.YouTubeUrlParser
import com.example.remote.PhoneRemoteServer
import com.example.remote.RemoteCommand
import com.example.remote.RemoteStatusSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ControlSheet {
    NONE,
    SEARCH_AND_CONTROLS,
    HISTORY_AND_QUEUE,
    PHONE_REMOTE,
    ENGINE_SETTINGS
}

data class NowPlayingState(
    val videoId: String = "",
    val title: String = "CleanTube Theater",
    val channel: String = "Ad-Free TV Mode",
    val positionSeconds: Long = 0L,
    val durationSeconds: Long = 0L,
    val isPlaying: Boolean = false
)

data class RemoteServerState(
    val isRunning: Boolean = false,
    val url: String? = null,
    val lastCommand: String? = null
)

sealed interface PlayerCommand {
    data class LoadUrl(val url: String) : PlayerCommand
    data class RunJs(val script: String) : PlayerCommand
    data object Reload : PlayerCommand
    data class UpdateRefreshRate(val fps: Float, val enabled: Boolean) : PlayerCommand
}

data class CleanTubeUiState(
    val settings: CleanTubeSettings = CleanTubeSettings(),
    val history: List<WatchHistoryEntity> = emptyList(),
    val filteredHistory: List<WatchHistoryEntity> = emptyList(),
    val queue: List<QueueItemEntity> = emptyList(),
    val nowPlaying: NowPlayingState = NowPlayingState(),
    val remoteServer: RemoteServerState = RemoteServerState(),
    val activeSheet: ControlSheet = ControlSheet.NONE,
    val searchQuery: String = "",
    val historyFilter: String = "",
    val hudPinned: Boolean = true,
    val statusBanner: String? = null,
    val aspectRatioOverlayLabel: String? = null
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = CleanTubeRepository(
        dao = CleanTubeDatabase.getInstance(application).cleanTubeDao(),
        settingsDataStore = SettingsDataStore(application)
    )
    private val sponsorBlockClient = SponsorBlockClient()

    private val _nowPlaying = MutableStateFlow(NowPlayingState())
    private val _remoteServer = MutableStateFlow(RemoteServerState())
    private val _activeSheet = MutableStateFlow(ControlSheet.NONE)
    private val _searchQuery = MutableStateFlow("")
    private val _historyFilter = MutableStateFlow("")
    private val _hudPinned = MutableStateFlow(true)
    private val _statusBanner = MutableStateFlow<String?>(null)
    private val _aspectRatioOverlayLabel = MutableStateFlow<String?>(null)

    private val _commands = MutableSharedFlow<PlayerCommand>(extraBufferCapacity = 32)
    val commands: SharedFlow<PlayerCommand> = _commands.asSharedFlow()

    private var currentSponsorSegments: List<SponsorSegment> = emptyList()
    private var loadedSponsorVideoId: String = ""
    private var lastRefreshRateVideoId: String = ""
    private var lastAspectResetVideoId: String = ""
    private var skippedSegmentKeys = mutableSetOf<String>()
    private var aspectOverlayClearJob: Job? = null

    // Filter watch history off the main UI thread so scrolling/filtering never stutters audio
    private val filteredHistoryFlow = combine(
        repository.watchHistory,
        _historyFilter
    ) { history, filter ->
        val f = filter.trim()
        val filtered = if (f.isEmpty()) {
            history
        } else {
            history.filter {
                it.title.contains(f, ignoreCase = true) ||
                    it.channelName.contains(f, ignoreCase = true)
            }
        }
        history to filtered
    }.flowOn(Dispatchers.Default)

    private data class PlaybackDataSlice(
        val settings: CleanTubeSettings,
        val history: List<WatchHistoryEntity>,
        val filteredHistory: List<WatchHistoryEntity>,
        val queue: List<QueueItemEntity>,
        val nowPlaying: NowPlayingState,
        val remoteServer: RemoteServerState
    )

    private data class OverlayControlsSlice(
        val activeSheet: ControlSheet,
        val searchQuery: String,
        val historyFilter: String,
        val hudPinned: Boolean,
        val statusBanner: String?
    )

    private val playbackDataFlow = combine(
        repository.settings,
        filteredHistoryFlow,
        repository.queue,
        _nowPlaying,
        _remoteServer
    ) { settings, historyPair, queue, nowPlaying, remoteServer ->
        PlaybackDataSlice(
            settings = settings,
            history = historyPair.first,
            filteredHistory = historyPair.second,
            queue = queue,
            nowPlaying = nowPlaying,
            remoteServer = remoteServer
        )
    }

    private val overlayControlsFlow = combine(
        _activeSheet,
        _searchQuery,
        _historyFilter,
        _hudPinned,
        _statusBanner
    ) { activeSheet, searchQuery, historyFilter, hudPinned, statusBanner ->
        OverlayControlsSlice(
            activeSheet = activeSheet,
            searchQuery = searchQuery,
            historyFilter = historyFilter,
            hudPinned = hudPinned,
            statusBanner = statusBanner
        )
    }

    val uiState: StateFlow<CleanTubeUiState> = combine(
        playbackDataFlow,
        overlayControlsFlow,
        _aspectRatioOverlayLabel
    ) { data, controls, aspectRatioOverlayLabel ->
        CleanTubeUiState(
            settings = data.settings,
            history = data.history,
            filteredHistory = data.filteredHistory,
            queue = data.queue,
            nowPlaying = data.nowPlaying,
            remoteServer = data.remoteServer,
            activeSheet = controls.activeSheet,
            searchQuery = controls.searchQuery,
            historyFilter = controls.historyFilter,
            hudPinned = controls.hudPinned,
            statusBanner = controls.statusBanner,
            aspectRatioOverlayLabel = aspectRatioOverlayLabel
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CleanTubeUiState()
    )

    private val remoteServer = PhoneRemoteServer(
        scope = viewModelScope,
        statusProvider = {
            val s = uiState.value
            RemoteStatusSnapshot(
                title = s.nowPlaying.title,
                channel = s.nowPlaying.channel,
                videoId = s.nowPlaying.videoId,
                isPlaying = s.nowPlaying.isPlaying,
                positionSeconds = s.nowPlaying.positionSeconds,
                durationSeconds = s.nowPlaying.durationSeconds,
                adsBlocked = s.settings.adsBlockedTotal,
                queueCount = s.queue.size
            )
        },
        onCommand = ::handleRemoteCommand,
        onStateChanged = { running, url, lastCmd ->
            _remoteServer.update {
                it.copy(
                    isRunning = running,
                    url = url,
                    lastCommand = lastCmd ?: it.lastCommand
                )
            }
        }
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val initial = repository.settings.first()
            if (!initial.rememberAspectRatio && initial.aspectRatio != VideoAspectRatio.FIT) {
                repository.setAspectRatio(VideoAspectRatio.FIT)
            }
            repository.settings
                .map { it.phoneRemoteEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    if (enabled) remoteServer.start() else remoteServer.stop()
                }
        }
    }

    override fun onCleared() {
        remoteServer.stop()
        super.onCleared()
    }

    fun openSheet(sheet: ControlSheet) {
        _activeSheet.value = sheet
        if (sheet == ControlSheet.PHONE_REMOTE) {
            remoteServer.refreshAddress()
        }
    }

    fun closeSheet() {
        _activeSheet.value = ControlSheet.NONE
    }

    fun toggleHudPinned() {
        _hudPinned.update { !it }
    }

    fun setHudPinned(pinned: Boolean) {
        _hudPinned.value = pinned
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateHistoryFilter(filter: String) {
        _historyFilter.value = filter
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(message: String) {
        _statusBanner.value = message
    }

    fun submitSearchOrUrl(input: String, enqueueInsteadOfPlay: Boolean = false) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        val mode = uiState.value.settings.interfaceMode
        val videoId = YouTubeUrlParser.extractVideoId(trimmed)

        if (videoId != null) {
            if (enqueueInsteadOfPlay) {
                viewModelScope.launch(Dispatchers.IO) {
                    repository.enqueueVideo(videoId = videoId, addedBy = "Search")
                    _statusBanner.value = "Added video to Up Next queue"
                }
            } else {
                playVideoById(videoId, resumeFromHistory = true)
            }
        } else {
            val url = YouTubeUrlParser.buildSearchUrl(trimmed, mode)
            _commands.tryEmit(PlayerCommand.LoadUrl(url))
            _activeSheet.value = ControlSheet.NONE
        }
    }

    fun playVideoById(
        videoId: String,
        resumeFromHistory: Boolean = true,
        explicitResumeSeconds: Long? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val resumeSec = explicitResumeSeconds ?: if (resumeFromHistory) {
                repository.getHistoryItem(videoId)?.positionSeconds ?: 0L
            } else {
                0L
            }
            val mode = uiState.value.settings.interfaceMode
            val url = YouTubeUrlParser.buildWatchUrl(videoId, mode, resumeSec)
            _commands.tryEmit(PlayerCommand.LoadUrl(url))
            _activeSheet.value = ControlSheet.NONE
        }
    }

    fun togglePlayPause() {
        _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.togglePlayPauseScript()))
    }

    fun submitJsCommand(script: String) {
        _commands.tryEmit(PlayerCommand.RunJs(script))
    }

    fun seekBy(seconds: Int) {
        _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.seekBySecondsScript(seconds)))
    }

    fun exitVideoPlayback() {
        _nowPlaying.value = NowPlayingState()
        _hudPinned.value = true
    }

    fun playNextInQueue() {
        viewModelScope.launch(Dispatchers.IO) {
            val next = repository.popNextQueuedVideo()
            if (next != null) {
                playVideoById(next.videoId, resumeFromHistory = false)
            } else {
                _statusBanner.value = "Up Next queue is empty"
            }
        }
    }

    fun removeFromQueue(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.removeFromQueue(id) }
    }

    fun deleteHistoryItem(videoId: String) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteHistoryItem(videoId) }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearHistory()
            _statusBanner.value = "Local watch history cleared"
        }
    }

    fun onAdBlockedFromEngine(count: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.incrementAdsBlocked(count.coerceAtLeast(1))
        }
    }

    fun onPlaybackStateFromEngine(
        videoId: String,
        title: String,
        channel: String,
        positionSeconds: Long,
        durationSeconds: Long,
        isPlaying: Boolean,
        isEnded: Boolean
    ) {
        _nowPlaying.value = NowPlayingState(
            videoId = videoId,
            title = title.ifBlank { if (videoId.isBlank()) "CleanTube Theater" else "Playing Video" },
            channel = channel.ifBlank { if (videoId.isBlank()) "Ad-Free TV Mode" else "YouTube" },
            positionSeconds = positionSeconds,
            durationSeconds = durationSeconds,
            isPlaying = isPlaying
        )

        if (videoId.isNotBlank() && positionSeconds > 0) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.recordWatchProgress(
                    videoId = videoId,
                    title = title,
                    channelName = channel,
                    positionSeconds = positionSeconds,
                    durationSeconds = durationSeconds
                )
            }
        }

        // Load SponsorBlock segments once per video off main thread
        if (videoId.isNotBlank() && videoId != loadedSponsorVideoId && uiState.value.settings.sponsorBlockEnabled) {
            loadedSponsorVideoId = videoId
            skippedSegmentKeys.clear()
            currentSponsorSegments = emptyList()
            viewModelScope.launch(Dispatchers.IO) {
                currentSponsorSegments = sponsorBlockClient.fetchSkipSegments(videoId)
            }
        }

        // Auto-skip sponsor segments cleanly
        if (uiState.value.settings.sponsorBlockEnabled && isPlaying && currentSponsorSegments.isNotEmpty()) {
            val pos = positionSeconds.toDouble()
            val match = currentSponsorSegments.firstOrNull { seg ->
                val key = "${videoId}_${seg.startSeconds}_${seg.endSeconds}"
                key !in skippedSegmentKeys && pos >= seg.startSeconds && pos < seg.endSeconds - 1.0
            }
            if (match != null) {
                val key = "${videoId}_${match.startSeconds}_${match.endSeconds}"
                skippedSegmentKeys.add(key)
                _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.seekToSecondsScript(match.endSeconds)))
                _statusBanner.value = "Skipped ${match.category} segment"
                viewModelScope.launch(Dispatchers.IO) { repository.incrementSponsorsSkipped(1) }
            }
        }

        // Match refresh rate on Android 5+ once when playback starts for a video
        if (isPlaying && videoId.isNotBlank() && videoId != lastRefreshRateVideoId && uiState.value.settings.matchRefreshRate) {
            lastRefreshRateVideoId = videoId
            _commands.tryEmit(PlayerCommand.UpdateRefreshRate(60f, true))
        }

        // Only reset aspect ratio between videos if "Keep Full-Screen Aspect Ratio" is turned off
        if (videoId.isNotBlank() && videoId != lastAspectResetVideoId) {
            lastAspectResetVideoId = videoId
            val currentSettings = uiState.value.settings
            if (!currentSettings.rememberAspectRatio && currentSettings.aspectRatio != VideoAspectRatio.FIT) {
                viewModelScope.launch(Dispatchers.IO) {
                    repository.setAspectRatio(VideoAspectRatio.FIT)
                    val updated = currentSettings.copy(aspectRatio = VideoAspectRatio.FIT)
                    _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
                }
            }
        }

        if (isEnded) {
            onVideoEndedFromEngine()
        }
    }

    fun onVideoEndedFromEngine() {
        viewModelScope.launch(Dispatchers.IO) {
            val next = repository.popNextQueuedVideo()
            if (next != null) {
                playVideoById(next.videoId, resumeFromHistory = false)
            }
        }
    }

    // Engine & UI Settings actions
    fun setAdBlockEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setAdBlockEnabled(enabled)
            _commands.tryEmit(PlayerCommand.Reload)
        }
    }

    fun setSponsorBlockEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { repository.setSponsorBlockEnabled(enabled) }
    }

    fun setInterfaceMode(mode: InterfaceMode) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setInterfaceMode(mode)
            _commands.tryEmit(PlayerCommand.LoadUrl(mode.url))
        }
    }

    fun setQualityCap(cap: QualityCap) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setQualityCap(cap)
            val updated = uiState.value.settings.copy(qualityCap = cap)
            _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
            _statusBanner.value = when (cap) {
                QualityCap.AUTO -> "Quality set to Auto (1080p max)"
                QualityCap.HD_1080P -> "Quality locked to 1080p Full HD"
                QualityCap.HD_720P -> "Quality locked to 720p HD"
                QualityCap.SD_480P -> "Quality locked to 480p"
                QualityCap.SD_360P -> "Quality locked to 360p"
            }
        }
    }

    fun setAudioSyncOffsetMs(offsetMs: Int) {
        val snapped = CleanTubeSettings.clampAndSnapAudioSyncMs(offsetMs)
        viewModelScope.launch(Dispatchers.IO) {
            repository.setAudioSyncOffsetMs(snapped)
            val updated = uiState.value.settings.copy(audioSyncOffsetMs = snapped)
            _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
        }
    }

    fun setLockLiveQuality(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setLockLiveQuality(enabled)
            val updated = uiState.value.settings.copy(lockLiveQuality = enabled)
            _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
        }
    }

    fun cycleAspectRatio() {
        val next = uiState.value.settings.aspectRatio.next()
        setAspectRatio(next)
    }

    fun setAspectRatio(ratio: VideoAspectRatio) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setAspectRatio(ratio)
            val updated = uiState.value.settings.copy(aspectRatio = ratio)
            _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
            showAspectRatioLabel(ratio.label)
        }
    }

    fun setRememberAspectRatio(remember: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setRememberAspectRatio(remember)
            val updated = uiState.value.settings.copy(rememberAspectRatio = remember)
            _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
        }
    }

    fun setShowEndScreenCards(show: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setShowEndScreenCards(show)
            val updated = uiState.value.settings.copy(showEndScreenCards = show)
            _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
        }
    }

    private fun showAspectRatioLabel(label: String) {
        _aspectRatioOverlayLabel.value = label
        aspectOverlayClearJob?.cancel()
        aspectOverlayClearJob = viewModelScope.launch {
            delay(1800)
            _aspectRatioOverlayLabel.value = null
        }
    }

    fun setSidebarItemVisible(item: SidebarMenuItem, visible: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setSidebarItemVisible(item, visible)
            val currentHidden = uiState.value.settings.hiddenSidebarItems.toMutableSet()
            if (visible) currentHidden.remove(item) else currentHidden.add(item)
            val updated = uiState.value.settings.copy(hiddenSidebarItems = currentHidden)
            _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.buildBootstrapScript(updated)))
        }
    }

    fun navigateToSidebarItem(item: SidebarMenuItem) {
        val mode = uiState.value.settings.interfaceMode
        val url = when (item) {
            SidebarMenuItem.HOME -> mode.url
            SidebarMenuItem.SHORTS -> if (mode == InterfaceMode.TV_LEANBACK) "https://www.youtube.com/tv#/shorts" else "https://m.youtube.com/shorts"
            SidebarMenuItem.SUBSCRIPTIONS -> if (mode == InterfaceMode.TV_LEANBACK) "https://www.youtube.com/tv#/subscriptions" else "https://m.youtube.com/feed/subscriptions"
            SidebarMenuItem.HISTORY -> if (mode == InterfaceMode.TV_LEANBACK) "https://www.youtube.com/tv#/history" else "https://m.youtube.com/feed/history"
            SidebarMenuItem.PLAYLISTS -> if (mode == InterfaceMode.TV_LEANBACK) "https://www.youtube.com/tv#/playlists" else "https://m.youtube.com/feed/playlists"
            SidebarMenuItem.WATCH_LATER -> if (mode == InterfaceMode.TV_LEANBACK) "https://www.youtube.com/tv#/playlist?list=WL" else "https://m.youtube.com/playlist?list=WL"
            SidebarMenuItem.LIKED_VIDEOS -> if (mode == InterfaceMode.TV_LEANBACK) "https://www.youtube.com/tv#/playlist?list=LL" else "https://m.youtube.com/playlist?list=LL"
            SidebarMenuItem.EXPLORE -> if (mode == InterfaceMode.TV_LEANBACK) "https://www.youtube.com/tv#/explore" else "https://m.youtube.com/feed/explore"
        }
        _commands.tryEmit(PlayerCommand.LoadUrl(url))
        _activeSheet.value = ControlSheet.NONE
    }

    fun setForceSdr(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setForceSdr(enabled)
            _commands.tryEmit(PlayerCommand.Reload)
        }
    }

    fun setMatchRefreshRate(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setMatchRefreshRate(enabled)
            _commands.tryEmit(PlayerCommand.UpdateRefreshRate(if (enabled) 60f else 0f, enabled))
        }
    }

    fun setPhoneRemoteEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { repository.setPhoneRemoteEnabled(enabled) }
    }

    fun goHomeUrl() {
        exitVideoPlayback()
        _commands.tryEmit(PlayerCommand.LoadUrl(uiState.value.settings.interfaceMode.url))
        _activeSheet.value = ControlSheet.NONE
    }

    private fun handleRemoteCommand(cmd: RemoteCommand) {
        when (cmd) {
            is RemoteCommand.Search -> submitSearchOrUrl(cmd.query, enqueueInsteadOfPlay = false)
            is RemoteCommand.PlayNow -> submitSearchOrUrl(cmd.input, enqueueInsteadOfPlay = false)
            is RemoteCommand.Enqueue -> {
                val vid = YouTubeUrlParser.extractVideoId(cmd.input)
                if (vid != null) {
                    viewModelScope.launch(Dispatchers.IO) {
                        repository.enqueueVideo(vid, addedBy = "Phone Remote")
                        _statusBanner.value = "Phone Remote queued video"
                    }
                } else {
                    submitSearchOrUrl(cmd.input, enqueueInsteadOfPlay = false)
                }
            }
            RemoteCommand.TogglePlayPause -> togglePlayPause()
            is RemoteCommand.SeekDelta -> seekBy(cmd.seconds)
            RemoteCommand.NextVideo -> playNextInQueue()
            RemoteCommand.ToggleMute -> {
                _commands.tryEmit(PlayerCommand.RunJs(CleanTubeScripts.toggleMuteScript()))
            }
            is RemoteCommand.DpadKey -> {
                _commands.tryEmit(
                    PlayerCommand.RunJs(
                        CleanTubeScripts.dispatchRemoteKeyScript(cmd.keyCode, cmd.keyName)
                    )
                )
            }
        }
    }
}
