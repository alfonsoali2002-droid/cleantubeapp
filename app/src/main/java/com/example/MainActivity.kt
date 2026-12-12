package com.example

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.NavDestination
import com.example.ui.SidebarSection
import com.example.ui.YourTubeViewModel
import com.example.ui.components.TvSidebar
import com.example.ui.screens.AccountSwitcherDialog
import com.example.ui.screens.ChannelPageScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.screens.VideoDetailsScreen
import com.example.ui.screens.VideoGridScreen
import com.example.ui.theme.YourTubeTheme
import com.example.ui.theme.YtTvBackground
import com.example.ui.theme.YtTvElevated
import com.example.ui.theme.YtTvTextPrimary
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: YourTubeViewModel by viewModels()
    private var lastBackPressMs = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val widthDp = maxWidth.value.toInt()
                YourTubeTheme(
                    availableWidthDp = widthDp,
                    uiScaleMode = settings.uiScaleMode,
                    isLowRam = settings.lowRamMode
                ) {
                    BackHandler {
                        if (!viewModel.navigateBack()) {
                            handleDoubleBackToExit()
                        }
                    }

                    YourTubeRootApp(
                        viewModel = viewModel,
                        uiState = uiState
                    )
                }
            }
        }
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP && event.repeatCount == 0) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_SETTINGS -> {
                    val current = viewModel.uiState.value.currentDestination
                    if (current !is NavDestination.Player) {
                        viewModel.selectSidebarSection(SidebarSection.SETTINGS)
                        return true
                    }
                }
                KeyEvent.KEYCODE_SEARCH -> {
                    viewModel.selectSidebarSection(SidebarSection.SEARCH)
                    return true
                }
                KeyEvent.KEYCODE_HOME -> {
                    viewModel.selectSidebarSection(SidebarSection.HOME)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun handleDoubleBackToExit() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBackPressMs <= 2000L) {
            finish()
        } else {
            lastBackPressMs = now
            Toast.makeText(this, R.string.press_back_again_exit, Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun YourTubeRootApp(
    viewModel: YourTubeViewModel,
    uiState: com.example.ui.YourTubeUiState
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val activeAccount by viewModel.activeAccount.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val watchLater by viewModel.watchLater.collectAsStateWithLifecycle()
    val localPlaylists by viewModel.localPlaylists.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()

    var sidebarExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.toastMessage) {
        if (uiState.toastMessage != null) {
            delay(2800L)
            viewModel.clearToast()
        }
    }

    val destination = uiState.currentDestination

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(YtTvBackground)
            .testTag("yourtube_root")
    ) {
        if (destination is NavDestination.Player) {
            PlayerScreen(
                video = destination.video,
                startPositionMs = destination.startPositionMs,
                queueIndex = destination.queueIndex,
                queueSize = destination.queue.size,
                settings = settings,
                sponsorSegments = uiState.activePlayerSponsorSegments,
                onSaveProgress = { v, pos -> viewModel.savePlaybackProgress(v, pos) },
                onNextVideo = { viewModel.playNextInQueue() },
                onPrevVideo = { viewModel.playPreviousInQueue() },
                onSelectAspectRatio = { viewModel.setAspectRatio(it) },
                onSubmitSponsorSegment = { id, start, end, cat ->
                    viewModel.submitSponsorSegment(id, start, end, cat)
                },
                onExitPlayer = { viewModel.navigateBack() }
            )
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                TvSidebar(
                    activeSection = uiState.activeSidebarSection,
                    activeAccount = activeAccount,
                    isExpanded = sidebarExpanded,
                    onSidebarFocusChanged = { sidebarExpanded = it },
                    onSelectSection = { viewModel.selectSidebarSection(it) },
                    onAccountClick = { viewModel.openAccountDialog() }
                )

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (destination) {
                        is NavDestination.Section -> when (destination.section) {
                            SidebarSection.HOME -> HomeScreen(
                                isLoading = uiState.isHomeLoading,
                                selectedChip = uiState.selectedHomeChip,
                                feed = uiState.homeFeed,
                                watchHistory = watchHistory,
                                onSelectChip = { viewModel.loadHomeFeed(it) },
                                onRetry = { viewModel.loadHomeFeed() },
                                onOpenVideo = { video, _ -> viewModel.openVideoDetails(video) }
                            )

                            SidebarSection.SEARCH -> SearchScreen(
                                query = uiState.searchQuery,
                                isSearching = uiState.isSearching,
                                errorMessage = uiState.searchError,
                                searchHistory = searchHistory,
                                videoResults = uiState.searchVideos,
                                channelResults = uiState.searchChannels,
                                onQueryChange = { viewModel.updateSearchQuery(it) },
                                onExecuteSearch = { viewModel.executeSearch(it) },
                                onClearHistory = { viewModel.clearSearchHistory() },
                                onVoiceUnavailable = {
                                    viewModel.showToast("Voice recognizer not installed on this TV box")
                                },
                                onOpenVideo = { video, _ -> viewModel.openVideoDetails(video) },
                                onOpenChannel = { chId -> viewModel.openChannelPage(chId) }
                            )

                            SidebarSection.EXPLORE -> ExploreScreen(
                                isLoading = uiState.isExploreLoading,
                                shelves = uiState.exploreShelves,
                                onRefresh = { viewModel.loadExplore() },
                                onOpenVideo = { video, _ -> viewModel.openVideoDetails(video) }
                            )

                            SidebarSection.SUBSCRIPTIONS -> SubscriptionsScreen(
                                isLoading = uiState.isSubscriptionsLoading,
                                errorMessage = uiState.subscriptionsError,
                                channels = uiState.subscribedChannels,
                                videos = uiState.subscriptionVideos,
                                onOpenSignIn = { viewModel.openAccountDialog() },
                                onOpenChannel = { chId -> viewModel.openChannelPage(chId) },
                                onOpenVideo = { video, _ -> viewModel.openVideoDetails(video) }
                            )

                            SidebarSection.LIBRARY -> LibraryScreen(
                                history = watchHistory,
                                watchLater = watchLater,
                                playlists = uiState.remotePlaylists + localPlaylists,
                                likedVideos = uiState.likedVideos,
                                onNavigateSection = { viewModel.selectSidebarSection(it) },
                                onOpenPlaylist = { pl -> viewModel.openPlaylistDetails(pl) },
                                onOpenVideo = { video, _ -> viewModel.openVideoDetails(video) }
                            )

                            SidebarSection.HISTORY -> VideoGridScreen(
                                title = "History",
                                subtitle = "Watch progress and resume timestamps stored locally",
                                videos = watchHistory,
                                emptyTitle = "No watch history yet",
                                emptyDescription = "Videos you play on YourTube appear here with resume support.",
                                trailingActionLabel = "Clear History",
                                onTrailingAction = { viewModel.clearHistory() },
                                onOpenVideo = { video, _ -> viewModel.openVideoDetails(video) }
                            )

                            SidebarSection.WATCH_LATER -> VideoGridScreen(
                                title = "Watch Later",
                                subtitle = "Saved videos for later viewing",
                                videos = watchLater,
                                emptyTitle = "Watch Later is empty",
                                emptyDescription = "Select Watch Later on any video's details screen to save it here.",
                                onOpenVideo = { video, _ -> viewModel.openVideoDetails(video) }
                            )

                            SidebarSection.PLAYLISTS -> PlaylistsScreen(
                                isLoading = uiState.isPlaylistsLoading,
                                playlists = uiState.remotePlaylists + localPlaylists,
                                errorMessage = uiState.playlistsError,
                                onOpenPlaylist = { pl -> viewModel.openPlaylistDetails(pl) },
                                onOpenSignIn = { viewModel.openAccountDialog() }
                            )

                            SidebarSection.SETTINGS -> SettingsScreen(
                                settings = settings,
                                activeAccount = activeAccount,
                                onSelectQuality = { viewModel.setMaxQuality(it) },
                                onSelectAspectRatio = { viewModel.setAspectRatio(it) },
                                onToggleRememberAspect = { viewModel.setRememberAspectRatio(it) },
                                onToggleResumePlayback = { viewModel.setResumePlayback(it) },
                                onToggleSafeDecoder = { viewModel.setSafeHardwareDecoder(it) },
                                onToggleSponsorBlock = { viewModel.setSponsorBlockEnabled(it) },
                                onCycleSponsorCategory = { viewModel.cycleSponsorCategory(it) },
                                onToggleYouTubePremium = { viewModel.setYouTubePremiumDeclared(it) },
                                onToggleLowRamMode = { viewModel.setLowRamMode(it) },
                                onSelectUiScale = { viewModel.setUiScaleMode(it) },
                                onOpenAccountSwitcher = { viewModel.openAccountDialog() }
                            )
                        }

                        is NavDestination.VideoDetails -> {
                            val isSaved by viewModel.observeIsWatchLater(destination.video.id)
                                .collectAsStateWithLifecycle(initialValue = false)
                            VideoDetailsScreen(
                                video = destination.video,
                                isInWatchLater = isSaved,
                                relatedVideos = uiState.relatedVideos,
                                sponsorSegments = uiState.detailSponsorSegments,
                                isLoading = uiState.isDetailsLoading,
                                onBack = { viewModel.navigateBack() },
                                onPlay = { v, q -> viewModel.playVideo(v, q) },
                                onToggleWatchLater = { viewModel.toggleWatchLater(destination.video, isSaved) },
                                onAddToPlaylist = { viewModel.saveVideoToFavoritesPlaylist(destination.video) },
                                onOpenChannel = { chId -> viewModel.openChannelPage(chId) },
                                onVoteSponsorSegment = { uuid, up -> viewModel.voteSponsorSegment(uuid, up) }
                            )
                        }

                        is NavDestination.ChannelPage -> ChannelPageScreen(
                            isLoading = uiState.isChannelLoading,
                            errorMessage = uiState.channelError,
                            channel = uiState.activeChannel,
                            videos = uiState.channelVideos,
                            playlists = uiState.channelPlaylists,
                            onBack = { viewModel.navigateBack() },
                            onOpenVideo = { video, _ -> viewModel.openVideoDetails(video) },
                            onOpenPlaylist = { pl -> viewModel.openPlaylistDetails(pl) }
                        )

                        is NavDestination.PlaylistDetails -> VideoGridScreen(
                            title = destination.playlist.title,
                            subtitle = destination.playlist.channelTitle,
                            videos = uiState.activePlaylistVideos,
                            emptyTitle = if (uiState.isPlaylistVideosLoading) "Loading playlist…" else "No videos in playlist",
                            emptyDescription = "This playlist currently has no playable entries.",
                            onOpenVideo = { video, queue -> viewModel.playVideo(video, queue) }
                        )

                        is NavDestination.Player -> Unit
                    }
                }
            }
        }

        if (uiState.showAccountDialog) {
            AccountSwitcherDialog(
                accounts = accounts,
                deviceSignInState = uiState.deviceSignInState,
                onStartDeviceSignIn = { viewModel.startDeviceSignIn() },
                onCancelDeviceSignIn = { viewModel.cancelDeviceSignIn() },
                onSwitchAccount = { viewModel.switchAccount(it) },
                onSwitchToGuest = { viewModel.switchToGuest() },
                onRefreshActiveToken = { viewModel.refreshActiveToken() },
                onSignOutAccount = { viewModel.signOutAccount(it) },
                onDismiss = { viewModel.closeAccountDialog() }
            )
        }

        uiState.toastMessage?.let { toast ->
            Surface(
                color = YtTvElevated,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = toast,
                    style = MaterialTheme.typography.labelLarge,
                    color = YtTvTextPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }
    }
}
