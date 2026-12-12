package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ChannelItem
import com.example.data.model.PlaybackSourceType
import com.example.data.model.PlaylistItem
import com.example.data.model.SponsorSegment
import com.example.data.model.VideoItem
import com.example.data.repository.FormatUtils
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvChipButton
import com.example.ui.components.TvPlaylistCard
import com.example.ui.components.TvVideoCard
import com.example.ui.theme.LocalTvMetrics
import com.example.ui.theme.YtTvCardSurface
import com.example.ui.theme.YtTvElevated
import com.example.ui.theme.YtTvRed
import com.example.ui.theme.YtTvSponsorGreen
import com.example.ui.theme.YtTvTextMuted
import com.example.ui.theme.YtTvTextPrimary
import com.example.ui.theme.YtTvTextSecondary

@Composable
fun VideoDetailsScreen(
    video: VideoItem,
    isInWatchLater: Boolean,
    relatedVideos: List<VideoItem>,
    sponsorSegments: List<SponsorSegment>,
    isLoading: Boolean,
    onBack: () -> Unit,
    onPlay: (VideoItem, List<VideoItem>) -> Unit,
    onToggleWatchLater: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onVoteSponsorSegment: (String, Boolean) -> Unit
) {
    val metrics = LocalTvMetrics.current
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 20.dp)
            .testTag("video_details_screen"),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = metrics.horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(380.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(YtTvCardSurface)
                ) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = video.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    if (video.durationText.isNotBlank()) {
                        Surface(
                            color = if (video.isLive) YtTvRed else Color.Black.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = video.durationText,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvActionButton(
                            label = "Back",
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            onClick = onBack,
                            testTag = "details_back_button"
                        )
                        Surface(
                            color = if (video.sourceType == PlaybackSourceType.EXO_AUTHORIZED_STREAM) {
                                YtTvSponsorGreen.copy(alpha = 0.16f)
                            } else YtTvElevated,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                text = if (video.sourceType == PlaybackSourceType.EXO_AUTHORIZED_STREAM) {
                                    "ExoPlayer 2.18.7 Native Stream"
                                } else {
                                    "Official YouTube Embed Player"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (video.sourceType == PlaybackSourceType.EXO_AUTHORIZED_STREAM) {
                                    YtTvSponsorGreen
                                } else YtTvTextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = YtTvTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    val meta = listOfNotNull(
                        video.channelTitle.takeIf { it.isNotBlank() },
                        video.viewCountText.takeIf { it.isNotBlank() },
                        video.publishedAtText.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")

                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyLarge,
                        color = YtTvTextSecondary
                    )

                    if (video.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = video.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = YtTvTextMuted,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            TvActionButton(
                                label = "Play",
                                icon = Icons.Filled.PlayArrow,
                                isPrimary = true,
                                onClick = { onPlay(video, listOf(video) + relatedVideos) },
                                testTag = "details_play_button"
                            )
                        }
                        item {
                            TvActionButton(
                                label = if (isInWatchLater) "Saved" else "Watch Later",
                                icon = if (isInWatchLater) Icons.Filled.Check else Icons.Filled.WatchLater,
                                onClick = onToggleWatchLater,
                                testTag = "details_watch_later_button"
                            )
                        }
                        item {
                            TvActionButton(
                                label = "Save to List",
                                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                                onClick = onAddToPlaylist
                            )
                        }
                        if (video.channelId.isNotBlank()) {
                            item {
                                TvActionButton(
                                    label = "Channel",
                                    icon = Icons.Filled.AccountCircle,
                                    onClick = { onOpenChannel(video.channelId) },
                                    testTag = "details_channel_button"
                                )
                            }
                        }
                        if (video.sourceType == PlaybackSourceType.YOUTUBE_OFFICIAL_EMBED) {
                            item {
                                TvActionButton(
                                    label = "YouTube App",
                                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                                    onClick = {
                                        val intent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://www.youtube.com/watch?v=${video.id}")
                                        )
                                        runCatching { context.startActivity(intent) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (sponsorSegments.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = metrics.horizontalPadding)) {
                    Text(
                        text = "SponsorBlock Community Segments (${sponsorSegments.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = YtTvTextPrimary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(sponsorSegments, key = { it.uuid }) { seg ->
                            Surface(
                                color = YtTvCardSurface,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(seg.category.color)
                                    )
                                    Text(
                                        text = "${seg.category.displayName} (${FormatUtils.formatDurationMs(seg.startMs)} - ${FormatUtils.formatDurationMs(seg.endMs)})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = YtTvTextPrimary
                                    )
                                    TvActionButton(
                                        label = "Up",
                                        icon = Icons.Filled.ThumbUp,
                                        onClick = { onVoteSponsorSegment(seg.uuid, true) }
                                    )
                                    TvActionButton(
                                        label = "Down",
                                        icon = Icons.Filled.ThumbDown,
                                        onClick = { onVoteSponsorSegment(seg.uuid, false) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = YtTvRed)
                }
            } else if (relatedVideos.isNotEmpty()) {
                VideoShelfRow(
                    title = "Up Next & Related",
                    videos = relatedVideos,
                    horizontalPadding = metrics.horizontalPadding,
                    onOpenVideo = { next -> onPlay(next, relatedVideos) }
                )
            }
        }
    }
}

@Composable
fun ChannelPageScreen(
    isLoading: Boolean,
    errorMessage: String?,
    channel: ChannelItem?,
    videos: List<VideoItem>,
    playlists: List<PlaylistItem>,
    onBack: () -> Unit,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit,
    onOpenPlaylist: (PlaylistItem) -> Unit
) {
    val metrics = LocalTvMetrics.current
    var selectedTab by remember { mutableStateOf("Videos") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = metrics.horizontalPadding, vertical = 20.dp)
            .testTag("channel_page_screen")
    ) {
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = YtTvRed)
            }
            return
        }

        if (!errorMessage.isNullOrBlank() || channel == null) {
            TvEmptyOrAuthCard(
                title = "Channel Unavailable",
                description = errorMessage ?: "Unable to load channel details.",
                actionLabel = "Go Back",
                icon = Icons.Filled.AccountCircle,
                onAction = onBack
            )
            return
        }

        // Channel Header
        Surface(
            color = YtTvCardSurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (channel.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = channel.avatarUrl,
                        contentDescription = channel.title,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(YtTvRed),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = channel.title.take(1).uppercase(),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = YtTvTextPrimary
                    )
                    val meta = listOfNotNull(
                        channel.handle.takeIf { it.isNotBlank() },
                        channel.subscriberCountText.takeIf { it.isNotBlank() },
                        channel.videoCountText.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = YtTvTextSecondary
                    )
                    if (channel.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = channel.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = YtTvTextMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                TvActionButton(
                    label = "Back",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = onBack
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvChipButton(
                label = "Videos (${videos.size})",
                selected = selectedTab == "Videos",
                onClick = { selectedTab = "Videos" }
            )
            TvChipButton(
                label = "Playlists (${playlists.size})",
                selected = selectedTab == "Playlists",
                onClick = { selectedTab = "Playlists" }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (selectedTab == "Videos") {
            LazyVerticalGrid(
                columns = GridCells.Fixed(metrics.gridColumns),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(videos, key = { it.id }) { video ->
                    TvVideoCard(video = video, onClick = { onOpenVideo(video, videos) })
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(metrics.gridColumns),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(playlists, key = { it.id }) { pl ->
                    TvPlaylistCard(playlist = pl, onClick = { onOpenPlaylist(pl) })
                }
            }
        }
    }
}
