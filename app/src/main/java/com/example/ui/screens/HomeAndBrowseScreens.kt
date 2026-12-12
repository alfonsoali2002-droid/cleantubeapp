package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ChannelItem
import com.example.data.model.PlaylistItem
import com.example.data.model.VideoItem
import com.example.data.repository.HomeFeedResult
import com.example.ui.SidebarSection
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvChannelCard
import com.example.ui.components.TvChipButton
import com.example.ui.components.TvPlaylistCard
import com.example.ui.components.TvVideoCard
import com.example.ui.components.YourTubeBrandHeader
import com.example.ui.theme.LocalTvMetrics
import com.example.ui.theme.YtTvCardSurface
import com.example.ui.theme.YtTvElevated
import com.example.ui.theme.YtTvFocusWhite
import com.example.ui.theme.YtTvInfoBlue
import com.example.ui.theme.YtTvRed
import com.example.ui.theme.YtTvTextPrimary
import com.example.ui.theme.YtTvTextSecondary

private val HOME_CHIPS = listOf("All", "Music", "Gaming", "Sports", "Science & Tech", "News")

@Composable
fun HomeScreen(
    isLoading: Boolean,
    selectedChip: String,
    feed: HomeFeedResult?,
    watchHistory: List<VideoItem>,
    onSelectChip: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit
) {
    val metrics = LocalTvMetrics.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 20.dp)
            .testTag("home_screen")
    ) {
        Column(modifier = Modifier.padding(horizontal = metrics.horizontalPadding)) {
            YourTubeBrandHeader(
                title = "YourTube TV",
                subtitle = if (feed?.isUsingApi == true) "YouTube Data API v3 • Live Feed" else "ExoPlayer 2.18.7 • Open Stream Mode",
                trailing = {
                    TvActionButton(
                        label = "Refresh",
                        icon = Icons.Filled.Refresh,
                        onClick = onRetry,
                        testTag = "home_refresh_button"
                    )
                }
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 14.dp)
            ) {
                items(HOME_CHIPS, key = { it }) { chip ->
                    TvChipButton(
                        label = chip,
                        selected = chip == selectedChip,
                        onClick = { onSelectChip(chip) }
                    )
                }
            }
        }

        if (isLoading && feed == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = YtTvRed)
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            if (!feed?.statusNotice.isNullOrBlank()) {
                item(key = "status_notice") {
                    Surface(
                        color = YtTvElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, YtTvInfoBlue.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = metrics.horizontalPadding)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = YtTvInfoBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = feed?.statusNotice.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = YtTvTextSecondary
                            )
                        }
                    }
                }
            }

            if (watchHistory.isNotEmpty()) {
                item(key = "continue_watching") {
                    VideoShelfRow(
                        title = "Continue Watching",
                        videos = watchHistory.take(10),
                        horizontalPadding = metrics.horizontalPadding,
                        onOpenVideo = { v -> onOpenVideo(v, watchHistory) }
                    )
                }
            }

            if (!feed?.featuredStreams.isNullOrEmpty()) {
                item(key = "exo_streams") {
                    VideoShelfRow(
                        title = "Authorized ExoPlayer 2.18.7 Streams (HLS / MP4)",
                        videos = feed!!.featuredStreams,
                        horizontalPadding = metrics.horizontalPadding,
                        onOpenVideo = { v -> onOpenVideo(v, feed.featuredStreams) }
                    )
                }
            }

            if (!feed?.primaryRow.isNullOrEmpty() && feed?.isUsingApi == true) {
                item(key = "trending_row") {
                    VideoShelfRow(
                        title = if (selectedChip == "All") "Trending on YouTube" else "$selectedChip Highlights",
                        videos = feed.primaryRow,
                        horizontalPadding = metrics.horizontalPadding,
                        onOpenVideo = { v -> onOpenVideo(v, feed.primaryRow) }
                    )
                }
            }

            if (!feed?.musicRow.isNullOrEmpty()) {
                item(key = "music_row") {
                    VideoShelfRow(
                        title = "Music",
                        videos = feed!!.musicRow,
                        horizontalPadding = metrics.horizontalPadding,
                        onOpenVideo = { v -> onOpenVideo(v, feed.musicRow) }
                    )
                }
            }

            if (!feed?.gamingRow.isNullOrEmpty()) {
                item(key = "gaming_row") {
                    VideoShelfRow(
                        title = "Gaming",
                        videos = feed!!.gamingRow,
                        horizontalPadding = metrics.horizontalPadding,
                        onOpenVideo = { v -> onOpenVideo(v, feed.gamingRow) }
                    )
                }
            }

            if (!feed?.techNewsRow.isNullOrEmpty()) {
                item(key = "tech_row") {
                    VideoShelfRow(
                        title = "Science & Technology",
                        videos = feed!!.techNewsRow,
                        horizontalPadding = metrics.horizontalPadding,
                        onOpenVideo = { v -> onOpenVideo(v, feed.techNewsRow) }
                    )
                }
            }
        }
    }
}

@Composable
fun VideoShelfRow(
    title: String,
    videos: List<VideoItem>,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    onOpenVideo: (VideoItem) -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = YtTvTextPrimary,
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 6.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(videos, key = { "${title}_${it.id}" }) { video ->
                TvVideoCard(
                    video = video,
                    onClick = { onOpenVideo(video) }
                )
            }
        }
    }
}

@Composable
fun ExploreScreen(
    isLoading: Boolean,
    shelves: Map<String, List<VideoItem>>,
    onRefresh: () -> Unit,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit
) {
    val metrics = LocalTvMetrics.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 20.dp)
            .testTag("explore_screen")
    ) {
        Box(modifier = Modifier.padding(horizontal = metrics.horizontalPadding)) {
            YourTubeBrandHeader(
                title = "Explore",
                subtitle = "Browse popular categories",
                trailing = {
                    TvActionButton(
                        label = "Reload",
                        icon = Icons.Filled.Refresh,
                        onClick = onRefresh
                    )
                }
            )
        }

        if (isLoading && shelves.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = YtTvRed)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                shelves.forEach { (title, list) ->
                    item(key = "explore_$title") {
                        VideoShelfRow(
                            title = title,
                            videos = list,
                            horizontalPadding = metrics.horizontalPadding,
                            onOpenVideo = { v -> onOpenVideo(v, list) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubscriptionsScreen(
    isLoading: Boolean,
    errorMessage: String?,
    channels: List<ChannelItem>,
    videos: List<VideoItem>,
    onOpenSignIn: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit
) {
    val metrics = LocalTvMetrics.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = metrics.horizontalPadding, vertical = 20.dp)
            .testTag("subscriptions_screen")
    ) {
        YourTubeBrandHeader(title = "Subscriptions", subtitle = "Latest uploads from your channels")

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = YtTvRed)
                }
            }
            !errorMessage.isNullOrBlank() -> {
                TvEmptyOrAuthCard(
                    title = "Sign in to view Subscriptions",
                    description = errorMessage,
                    actionLabel = "Sign in via google.com/device",
                    icon = Icons.Filled.AccountCircle,
                    onAction = onOpenSignIn
                )
            }
            channels.isEmpty() -> {
                TvEmptyOrAuthCard(
                    title = "No subscriptions found",
                    description = "Subscribe to channels on YouTube to see their latest TV uploads here.",
                    actionLabel = "Switch Account",
                    icon = Icons.Filled.AccountCircle,
                    onAction = onOpenSignIn
                )
            }
            else -> {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 18.dp)
                ) {
                    items(channels, key = { it.id }) { ch ->
                        TvChannelCard(channel = ch, onClick = { onOpenChannel(ch.id) })
                    }
                }
                if (videos.isNotEmpty()) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(metrics.gridColumns),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(videos, key = { it.id }) { video ->
                            TvVideoCard(video = video, onClick = { onOpenVideo(video, videos) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(
    history: List<VideoItem>,
    watchLater: List<VideoItem>,
    playlists: List<PlaylistItem>,
    likedVideos: List<VideoItem>,
    onNavigateSection: (SidebarSection) -> Unit,
    onOpenPlaylist: (PlaylistItem) -> Unit,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit
) {
    val metrics = LocalTvMetrics.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 20.dp)
            .testTag("library_screen"),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Box(modifier = Modifier.padding(horizontal = metrics.horizontalPadding)) {
                YourTubeBrandHeader(title = "Library", subtitle = "Your TV history, Watch Later, and playlists")
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = metrics.horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    LibrarySummaryTile(
                        title = "History",
                        countText = "${history.size} watched",
                        icon = Icons.Filled.History,
                        onClick = { onNavigateSection(SidebarSection.HISTORY) }
                    )
                }
                item {
                    LibrarySummaryTile(
                        title = "Watch Later",
                        countText = "${watchLater.size} saved",
                        icon = Icons.Filled.WatchLater,
                        onClick = { onNavigateSection(SidebarSection.WATCH_LATER) }
                    )
                }
                item {
                    LibrarySummaryTile(
                        title = "Playlists",
                        countText = "${playlists.size} lists",
                        icon = Icons.Filled.PlaylistPlay,
                        onClick = { onNavigateSection(SidebarSection.PLAYLISTS) }
                    )
                }
                item {
                    LibrarySummaryTile(
                        title = "Liked Videos",
                        countText = "${likedVideos.size} synced",
                        icon = Icons.Filled.ThumbUp,
                        onClick = { onNavigateSection(SidebarSection.PLAYLISTS) }
                    )
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                VideoShelfRow(
                    title = "Recent History",
                    videos = history.take(10),
                    horizontalPadding = metrics.horizontalPadding,
                    onOpenVideo = { v -> onOpenVideo(v, history) }
                )
            }
        }

        if (watchLater.isNotEmpty()) {
            item {
                VideoShelfRow(
                    title = "Watch Later",
                    videos = watchLater.take(10),
                    horizontalPadding = metrics.horizontalPadding,
                    onOpenVideo = { v -> onOpenVideo(v, watchLater) }
                )
            }
        }

        if (likedVideos.isNotEmpty()) {
            item {
                VideoShelfRow(
                    title = "Liked Videos",
                    videos = likedVideos.take(10),
                    horizontalPadding = metrics.horizontalPadding,
                    onOpenVideo = { v -> onOpenVideo(v, likedVideos) }
                )
            }
        }

        if (playlists.isNotEmpty()) {
            item {
                Column {
                    Text(
                        text = "Playlists",
                        style = MaterialTheme.typography.titleLarge,
                        color = YtTvTextPrimary,
                        modifier = Modifier.padding(horizontal = metrics.horizontalPadding, vertical = 6.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = metrics.horizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(playlists, key = { it.id }) { pl ->
                            TvPlaylistCard(playlist = pl, onClick = { onOpenPlaylist(pl) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibrarySummaryTile(
    title: String,
    countText: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        color = if (focused) YtTvElevated else YtTvCardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (focused) 2.5.dp else 1.dp, if (focused) YtTvFocusWhite else Color.Transparent),
        modifier = Modifier
            .width(210.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (focused) YtTvFocusWhite else YtTvRed,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = YtTvTextPrimary)
                Text(text = countText, style = MaterialTheme.typography.bodyMedium, color = YtTvTextSecondary)
            }
        }
    }
}

@Composable
fun VideoGridScreen(
    title: String,
    subtitle: String,
    videos: List<VideoItem>,
    emptyTitle: String,
    emptyDescription: String,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit
) {
    val metrics = LocalTvMetrics.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = metrics.horizontalPadding, vertical = 20.dp)
    ) {
        YourTubeBrandHeader(
            title = title,
            subtitle = subtitle,
            trailing = if (trailingActionLabel != null && onTrailingAction != null && videos.isNotEmpty()) {
                {
                    TvActionButton(
                        label = trailingActionLabel,
                        icon = Icons.Filled.DeleteSweep,
                        onClick = onTrailingAction
                    )
                }
            } else null
        )

        if (videos.isEmpty()) {
            TvEmptyOrAuthCard(
                title = emptyTitle,
                description = emptyDescription,
                actionLabel = null,
                icon = Icons.Filled.PlaylistPlay,
                onAction = {}
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(metrics.gridColumns),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(videos, key = { it.id }) { video ->
                    TvVideoCard(video = video, onClick = { onOpenVideo(video, videos) })
                }
            }
        }
    }
}

@Composable
fun PlaylistsScreen(
    isLoading: Boolean,
    playlists: List<PlaylistItem>,
    errorMessage: String?,
    onOpenPlaylist: (PlaylistItem) -> Unit,
    onOpenSignIn: () -> Unit
) {
    val metrics = LocalTvMetrics.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = metrics.horizontalPadding, vertical = 20.dp)
            .testTag("playlists_screen")
    ) {
        YourTubeBrandHeader(
            title = "Playlists",
            subtitle = "Synced YouTube playlists & local TV collections"
        )

        if (isLoading && playlists.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = YtTvRed)
            }
            return
        }

        if (!errorMessage.isNullOrBlank() && playlists.isEmpty()) {
            TvEmptyOrAuthCard(
                title = "Connect Google Account for YouTube Playlists",
                description = errorMessage,
                actionLabel = "Sign in via google.com/device",
                icon = Icons.Filled.PlaylistPlay,
                onAction = onOpenSignIn
            )
            return
        }

        if (playlists.isEmpty()) {
            TvEmptyOrAuthCard(
                title = "No playlists yet",
                description = "Add videos from Video Details to build a local TV Favorites list or sign in with Google.",
                actionLabel = null,
                icon = Icons.Filled.PlaylistPlay,
                onAction = {}
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(metrics.gridColumns),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(playlists, key = { it.id }) { pl ->
                    TvPlaylistCard(playlist = pl, onClick = { onOpenPlaylist(pl) })
                }
            }
        }
    }
}

@Composable
fun TvEmptyOrAuthCard(
    title: String,
    description: String,
    actionLabel: String?,
    icon: ImageVector,
    onAction: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(
            color = YtTvCardSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.width(520.dp)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = YtTvRed,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = YtTvTextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = YtTvTextSecondary
                )
                if (!actionLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    TvActionButton(
                        label = actionLabel,
                        isPrimary = true,
                        onClick = onAction
                    )
                }
            }
        }
    }
}
