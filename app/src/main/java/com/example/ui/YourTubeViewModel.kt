package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.YourTubeApplication
import com.example.data.model.AspectRatioMode
import com.example.data.model.ChannelItem
import com.example.data.model.GoogleAccountSummary
import com.example.data.model.PlaylistItem
import com.example.data.model.SponsorCategory
import com.example.data.model.SponsorSegment
import com.example.data.model.VideoItem
import com.example.data.model.VideoQualityCap
import com.example.data.network.DeviceCodeResponse
import com.example.data.preferences.UiScaleMode
import com.example.data.preferences.YourTubeSettings
import com.example.data.repository.DeviceAuthPollResult
import com.example.data.repository.HomeFeedResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SidebarSection {
    SEARCH,
    HOME,
    EXPLORE,
    SUBSCRIPTIONS,
    LIBRARY,
    HISTORY,
    WATCH_LATER,
    PLAYLISTS,
    SETTINGS
}

sealed interface NavDestination {
    data class Section(val section: SidebarSection) : NavDestination
    data class VideoDetails(val video: VideoItem) : NavDestination
    data class ChannelPage(val channelId: String) : NavDestination
    data class PlaylistDetails(val playlist: PlaylistItem) : NavDestination
    data class Player(
        val video: VideoItem,
        val queue: List<VideoItem>,
        val queueIndex: Int,
        val startPositionMs: Long
    ) : NavDestination
}

data class DeviceSignInState(
    val isActive: Boolean = false,
    val isLoadingCode: Boolean = false,
    val deviceCodeResponse: DeviceCodeResponse? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class YourTubeUiState(
    val backStack: List<NavDestination> = listOf(NavDestination.Section(SidebarSection.HOME)),
    val isHomeLoading: Boolean = true,
    val selectedHomeChip: String = "All",
    val homeFeed: HomeFeedResult? = null,
    val exploreShelves: Map<String, List<VideoItem>> = emptyMap(),
    val isExploreLoading: Boolean = false,
    val subscribedChannels: List<ChannelItem> = emptyList(),
    val subscriptionVideos: List<VideoItem> = emptyList(),
    val subscriptionsError: String? = null,
    val isSubscriptionsLoading: Boolean = false,
    val remotePlaylists: List<PlaylistItem> = emptyList(),
    val likedVideos: List<VideoItem> = emptyList(),
    val playlistsError: String? = null,
    val isPlaylistsLoading: Boolean = false,
    val searchQuery: String = "",
    val searchVideos: List<VideoItem> = emptyList(),
    val searchChannels: List<ChannelItem> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val relatedVideos: List<VideoItem> = emptyList(),
    val detailSponsorSegments: List<SponsorSegment> = emptyList(),
    val isDetailsLoading: Boolean = false,
    val activeChannel: ChannelItem? = null,
    val channelVideos: List<VideoItem> = emptyList(),
    val channelPlaylists: List<PlaylistItem> = emptyList(),
    val isChannelLoading: Boolean = false,
    val channelError: String? = null,
    val activePlaylistVideos: List<VideoItem> = emptyList(),
    val isPlaylistVideosLoading: Boolean = false,
    val activePlayerSponsorSegments: List<SponsorSegment> = emptyList(),
    val showAccountDialog: Boolean = false,
    val deviceSignInState: DeviceSignInState = DeviceSignInState(),
    val toastMessage: String? = null
) {
    val currentDestination: NavDestination
        get() = backStack.lastOrNull() ?: NavDestination.Section(SidebarSection.HOME)

    val activeSidebarSection: SidebarSection?
        get() = (currentDestination as? NavDestination.Section)?.section
}

class YourTubeViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as YourTubeApplication).container
    private val settingsRepo = container.settingsRepository
    private val authRepo = container.authRepository
    private val sponsorRepo = container.sponsorBlockRepository
    private val ytRepo = container.youTubeRepository

    private val _uiState = MutableStateFlow(YourTubeUiState())
    val uiState: StateFlow<YourTubeUiState> = _uiState.asStateFlow()

    val settings: StateFlow<YourTubeSettings> = settingsRepo.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = YourTubeSettings()
    )

    val accounts: StateFlow<List<GoogleAccountSummary>> = authRepo.accounts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val activeAccount: StateFlow<GoogleAccountSummary?> = authRepo.activeAccount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val watchHistory: StateFlow<List<VideoItem>> = ytRepo.watchHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val watchLater: StateFlow<List<VideoItem>> = ytRepo.watchLater.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val localPlaylists: StateFlow<List<PlaylistItem>> = ytRepo.localPlaylists.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val searchHistory: StateFlow<List<String>> = ytRepo.searchHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private var devicePollJob: Job? = null

    init {
        loadHomeFeed("All")
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun selectSidebarSection(section: SidebarSection) {
        _uiState.update {
            it.copy(backStack = listOf(NavDestination.Section(section)))
        }
        when (section) {
            SidebarSection.HOME -> if (_uiState.value.homeFeed == null) loadHomeFeed(_uiState.value.selectedHomeChip)
            SidebarSection.EXPLORE -> if (_uiState.value.exploreShelves.isEmpty()) loadExplore()
            SidebarSection.SUBSCRIPTIONS -> loadSubscriptions()
            SidebarSection.LIBRARY, SidebarSection.PLAYLISTS -> loadPlaylistsAndLiked()
            else -> Unit
        }
    }

    fun navigateBack(): Boolean {
        val state = _uiState.value
        if (state.showAccountDialog) {
            closeAccountDialog()
            return true
        }
        if (state.backStack.size > 1) {
            _uiState.update { it.copy(backStack = it.backStack.dropLast(1)) }
            return true
        }
        if (state.activeSidebarSection != SidebarSection.HOME) {
            selectSidebarSection(SidebarSection.HOME)
            return true
        }
        return false
    }

    fun openVideoDetails(video: VideoItem) {
        _uiState.update {
            it.copy(
                backStack = it.backStack + NavDestination.VideoDetails(video),
                relatedVideos = emptyList(),
                detailSponsorSegments = emptyList(),
                isDetailsLoading = true
            )
        }
        viewModelScope.launch {
            val related = ytRepo.fetchRelatedVideos(video)
            val allCats = SponsorCategory.entries.toSet()
            val segments = sponsorRepo.getSegmentsForVideo(video.id, allCats)
            _uiState.update {
                it.copy(
                    relatedVideos = related,
                    detailSponsorSegments = segments,
                    isDetailsLoading = false
                )
            }
        }
    }

    fun openChannelPage(channelId: String) {
        if (channelId.isBlank()) return
        _uiState.update {
            it.copy(
                backStack = it.backStack + NavDestination.ChannelPage(channelId),
                activeChannel = null,
                channelVideos = emptyList(),
                channelPlaylists = emptyList(),
                isChannelLoading = true,
                channelError = null
            )
        }
        viewModelScope.launch {
            val result = ytRepo.fetchChannelPage(channelId)
            result.onSuccess { page ->
                _uiState.update {
                    it.copy(
                        activeChannel = page.channel,
                        channelVideos = page.videos,
                        channelPlaylists = page.playlists,
                        isChannelLoading = false
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isChannelLoading = false,
                        channelError = err.message ?: "Unable to load channel"
                    )
                }
            }
        }
    }

    fun openPlaylistDetails(playlist: PlaylistItem) {
        _uiState.update {
            it.copy(
                backStack = it.backStack + NavDestination.PlaylistDetails(playlist),
                activePlaylistVideos = emptyList(),
                isPlaylistVideosLoading = true
            )
        }
        viewModelScope.launch {
            if (playlist.isLocalOnly) {
                ytRepo.observeLocalPlaylistVideos(playlist.id).collect { items ->
                    _uiState.update {
                        it.copy(activePlaylistVideos = items, isPlaylistVideosLoading = false)
                    }
                }
            } else {
                ytRepo.fetchPlaylistVideos(playlist)
                    .onSuccess { items ->
                        _uiState.update {
                            it.copy(activePlaylistVideos = items, isPlaylistVideosLoading = false)
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isPlaylistVideosLoading = false,
                                toastMessage = err.message ?: "Unable to load playlist"
                            )
                        }
                    }
            }
        }
    }

    fun playVideo(video: VideoItem, queue: List<VideoItem> = listOf(video)) {
        viewModelScope.launch {
            val normalizedQueue = if (queue.any { it.id == video.id }) queue else listOf(video) + queue
            val index = normalizedQueue.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
            val resumeMs = if (settings.value.resumePlaybackEnabled) {
                ytRepo.getResumePositionMs(video.id)
            } else 0L

            _uiState.update {
                it.copy(
                    backStack = it.backStack + NavDestination.Player(
                        video = video,
                        queue = normalizedQueue,
                        queueIndex = index,
                        startPositionMs = resumeMs
                    ),
                    activePlayerSponsorSegments = emptyList()
                )
            }
            loadSponsorSegmentsForPlayer(video.id)
        }
    }

    fun playNextInQueue() {
        val current = _uiState.value.currentDestination as? NavDestination.Player ?: return
        val nextIndex = current.queueIndex + 1
        if (nextIndex >= current.queue.size) {
            showToast("End of queue")
            return
        }
        switchQueueVideo(current, nextIndex)
    }

    fun playPreviousInQueue() {
        val current = _uiState.value.currentDestination as? NavDestination.Player ?: return
        val prevIndex = current.queueIndex - 1
        if (prevIndex < 0) {
            showToast("Already at first video")
            return
        }
        switchQueueVideo(current, prevIndex)
    }

    private fun switchQueueVideo(current: NavDestination.Player, targetIndex: Int) {
        val nextVideo = current.queue[targetIndex]
        viewModelScope.launch {
            val resumeMs = if (settings.value.resumePlaybackEnabled) {
                ytRepo.getResumePositionMs(nextVideo.id)
            } else 0L
            _uiState.update { state ->
                val updatedStack = state.backStack.dropLast(1) + NavDestination.Player(
                    video = nextVideo,
                    queue = current.queue,
                    queueIndex = targetIndex,
                    startPositionMs = resumeMs
                )
                state.copy(backStack = updatedStack, activePlayerSponsorSegments = emptyList())
            }
            loadSponsorSegmentsForPlayer(nextVideo.id)
        }
    }

    private fun loadSponsorSegmentsForPlayer(videoId: String) {
        viewModelScope.launch {
            val currentSettings = settings.value
            if (!currentSettings.sponsorBlockEnabled) return@launch
            val enabledCats = currentSettings.autoSkipCategories + currentSettings.manualSkipCategories
            val segments = sponsorRepo.getSegmentsForVideo(videoId, enabledCats)
            _uiState.update { it.copy(activePlayerSponsorSegments = segments) }
        }
    }

    fun savePlaybackProgress(video: VideoItem, positionMs: Long) {
        if (video.id.isBlank()) return
        viewModelScope.launch {
            ytRepo.recordPlaybackProgress(video, positionMs)
        }
    }

    fun submitSponsorSegment(videoId: String, startSec: Float, endSec: Float, category: SponsorCategory) {
        viewModelScope.launch {
            sponsorRepo.submitCommunitySegment(videoId, startSec, endSec, category)
                .onSuccess {
                    showToast("SponsorBlock segment submitted!")
                    loadSponsorSegmentsForPlayer(videoId)
                }
                .onFailure { err ->
                    showToast(err.message ?: "Failed to submit segment")
                }
        }
    }

    fun voteSponsorSegment(uuid: String, upvote: Boolean) {
        viewModelScope.launch {
            val ok = sponsorRepo.voteOnSegment(uuid, upvote)
            showToast(if (ok) "Vote recorded on SponsorBlock" else "Could not submit vote")
        }
    }

    fun loadHomeFeed(chip: String = _uiState.value.selectedHomeChip) {
        val categoryId = when (chip) {
            "Music" -> "10"
            "Gaming" -> "20"
            "Sports" -> "17"
            "Science & Tech" -> "28"
            "News" -> "25"
            else -> null
        }
        _uiState.update { it.copy(isHomeLoading = true, selectedHomeChip = chip) }
        viewModelScope.launch {
            val feed = ytRepo.loadHomeFeed(categoryId)
            _uiState.update { it.copy(homeFeed = feed, isHomeLoading = false) }
        }
    }

    fun loadExplore() {
        _uiState.update { it.copy(isExploreLoading = true) }
        viewModelScope.launch {
            val shelves = ytRepo.loadExploreFeed()
            _uiState.update { it.copy(exploreShelves = shelves, isExploreLoading = false) }
        }
    }

    fun loadSubscriptions() {
        _uiState.update { it.copy(isSubscriptionsLoading = true, subscriptionsError = null) }
        viewModelScope.launch {
            ytRepo.fetchSubscriptionsAndFeed()
                .onSuccess { (channels, videos) ->
                    _uiState.update {
                        it.copy(
                            subscribedChannels = channels,
                            subscriptionVideos = videos,
                            isSubscriptionsLoading = false
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSubscriptionsLoading = false,
                            subscriptionsError = err.message
                        )
                    }
                }
        }
    }

    fun loadPlaylistsAndLiked() {
        _uiState.update { it.copy(isPlaylistsLoading = true, playlistsError = null) }
        viewModelScope.launch {
            ytRepo.fetchUserPlaylistsAndLiked()
                .onSuccess { (playlists, liked) ->
                    _uiState.update {
                        it.copy(
                            remotePlaylists = playlists,
                            likedVideos = liked,
                            isPlaylistsLoading = false
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isPlaylistsLoading = false,
                            playlistsError = err.message
                        )
                    }
                }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun executeSearch(query: String = _uiState.value.searchQuery) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        _uiState.update { it.copy(searchQuery = trimmed, isSearching = true, searchError = null) }
        viewModelScope.launch {
            ytRepo.search(trimmed)
                .onSuccess { (videos, channels) ->
                    _uiState.update {
                        it.copy(
                            searchVideos = videos,
                            searchChannels = channels,
                            isSearching = false
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            searchError = err.message ?: "Search failed"
                        )
                    }
                }
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { ytRepo.clearSearchHistory() }
    }

    fun observeIsWatchLater(videoId: String) = ytRepo.observeIsWatchLater(videoId)

    fun toggleWatchLater(video: VideoItem, currentlySaved: Boolean) {
        viewModelScope.launch {
            ytRepo.toggleWatchLater(video, currentlySaved)
            showToast(if (currentlySaved) "Removed from Watch Later" else "Saved to Watch Later")
        }
    }

    fun saveVideoToFavoritesPlaylist(video: VideoItem) {
        viewModelScope.launch {
            ytRepo.addToLocalPlaylist("tv_favorites", "TV Favorites", video)
            showToast("Added to TV Favorites playlist")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            ytRepo.clearWatchHistory()
            showToast("Watch history cleared")
        }
    }

    // --- Account & OAuth 2.0 Device Flow ---
    fun openAccountDialog() {
        _uiState.update { it.copy(showAccountDialog = true) }
    }

    fun closeAccountDialog() {
        devicePollJob?.cancel()
        _uiState.update {
            it.copy(
                showAccountDialog = false,
                deviceSignInState = DeviceSignInState()
            )
        }
    }

    fun startDeviceSignIn() {
        devicePollJob?.cancel()
        _uiState.update {
            it.copy(
                deviceSignInState = DeviceSignInState(
                    isActive = true,
                    isLoadingCode = true,
                    statusMessage = "Requesting Google TV device code…"
                )
            )
        }
        devicePollJob = viewModelScope.launch {
            val codeResult = authRepo.startDeviceAuthorization()
            codeResult.onFailure { err ->
                _uiState.update {
                    it.copy(
                        deviceSignInState = DeviceSignInState(
                            isActive = true,
                            isLoadingCode = false,
                            errorMessage = err.message ?: "Unable to start device sign-in"
                        )
                    )
                }
                return@launch
            }

            val deviceResponse = codeResult.getOrThrow()
            _uiState.update {
                it.copy(
                    deviceSignInState = DeviceSignInState(
                        isActive = true,
                        isLoadingCode = false,
                        deviceCodeResponse = deviceResponse,
                        statusMessage = "Waiting for authorization…"
                    )
                )
            }

            when (val pollResult = authRepo.pollForDeviceToken(deviceResponse)) {
                is DeviceAuthPollResult.Success -> {
                    _uiState.update {
                        it.copy(
                            deviceSignInState = DeviceSignInState(),
                            toastMessage = "Signed in as ${pollResult.account.email}"
                        )
                    }
                    loadSubscriptions()
                    loadPlaylistsAndLiked()
                }
                is DeviceAuthPollResult.Expired -> {
                    _uiState.update {
                        it.copy(
                            deviceSignInState = it.deviceSignInState.copy(
                                errorMessage = "Code expired. Please request a new code."
                            )
                        )
                    }
                }
                is DeviceAuthPollResult.Error -> {
                    _uiState.update {
                        it.copy(
                            deviceSignInState = it.deviceSignInState.copy(
                                errorMessage = pollResult.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun cancelDeviceSignIn() {
        devicePollJob?.cancel()
        _uiState.update { it.copy(deviceSignInState = DeviceSignInState()) }
    }

    fun switchAccount(accountId: String) {
        viewModelScope.launch {
            authRepo.switchAccount(accountId)
            showToast("Account switched")
            loadSubscriptions()
            loadPlaylistsAndLiked()
        }
    }

    fun switchToGuest() {
        viewModelScope.launch {
            authRepo.switchToGuestMode()
            showToast("Switched to Guest mode")
        }
    }

    fun refreshActiveToken() {
        viewModelScope.launch {
            authRepo.refreshActiveToken()
                .onSuccess { showToast("OAuth token renewed for ${it.email}") }
                .onFailure { showToast(it.message ?: "Token refresh failed") }
        }
    }

    fun signOutAccount(accountId: String) {
        viewModelScope.launch {
            authRepo.signOut(accountId)
            showToast("Signed out and token revoked")
        }
    }

    // --- Settings ---
    fun setMaxQuality(cap: VideoQualityCap) {
        viewModelScope.launch { settingsRepo.setMaxQuality(cap) }
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        viewModelScope.launch { settingsRepo.setAspectRatio(mode) }
    }

    fun setRememberAspectRatio(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setRememberAspectRatio(enabled) }
    }

    fun setSponsorBlockEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setSponsorBlockEnabled(enabled) }
    }

    fun cycleSponsorCategory(category: SponsorCategory) {
        viewModelScope.launch { settingsRepo.cycleSponsorCategoryBehavior(category) }
    }

    fun setYouTubePremiumDeclared(declared: Boolean) {
        viewModelScope.launch { settingsRepo.setYouTubePremiumDeclared(declared) }
    }

    fun setSafeHardwareDecoder(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setSafeHardwareDecoder(enabled) }
    }

    fun setLowRamMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setLowRamMode(enabled) }
    }

    fun setResumePlayback(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setResumePlayback(enabled) }
    }

    fun setUiScaleMode(mode: UiScaleMode) {
        viewModelScope.launch { settingsRepo.setUiScaleMode(mode) }
    }
}
