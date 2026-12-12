package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.WatchLater
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ChannelItem
import com.example.data.model.GoogleAccountSummary
import com.example.data.model.PlaybackSourceType
import com.example.data.model.PlaylistItem
import com.example.data.model.VideoItem
import com.example.ui.SidebarSection
import com.example.ui.theme.LocalTvMetrics
import com.example.ui.theme.YtTvCardSurface
import com.example.ui.theme.YtTvChipSurface
import com.example.ui.theme.YtTvElevated
import com.example.ui.theme.YtTvFocusWhite
import com.example.ui.theme.YtTvRailSurface
import com.example.ui.theme.YtTvRed
import com.example.ui.theme.YtTvSponsorGreen
import com.example.ui.theme.YtTvTextMuted
import com.example.ui.theme.YtTvTextPrimary
import com.example.ui.theme.YtTvTextSecondary

private data class SidebarItemSpec(
    val section: SidebarSection,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val SIDEBAR_ITEMS = listOf(
    SidebarItemSpec(SidebarSection.SEARCH, R.string.nav_search, Icons.Filled.Search, Icons.Outlined.Search, "nav_search"),
    SidebarItemSpec(SidebarSection.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    SidebarItemSpec(SidebarSection.EXPLORE, R.string.nav_explore, Icons.Filled.Explore, Icons.Outlined.Explore, "nav_explore"),
    SidebarItemSpec(SidebarSection.SUBSCRIPTIONS, R.string.nav_subscriptions, Icons.Filled.Subscriptions, Icons.Outlined.Subscriptions, "nav_subscriptions"),
    SidebarItemSpec(SidebarSection.LIBRARY, R.string.nav_library, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_library"),
    SidebarItemSpec(SidebarSection.HISTORY, R.string.nav_history, Icons.Filled.History, Icons.Outlined.History, "nav_history"),
    SidebarItemSpec(SidebarSection.WATCH_LATER, R.string.nav_watch_later, Icons.Filled.WatchLater, Icons.Outlined.WatchLater, "nav_watch_later"),
    SidebarItemSpec(SidebarSection.PLAYLISTS, R.string.nav_playlists, Icons.Filled.PlaylistPlay, Icons.Outlined.PlaylistPlay, "nav_playlists")
)

@Composable
fun TvSidebar(
    activeSection: SidebarSection?,
    activeAccount: GoogleAccountSummary?,
    isExpanded: Boolean,
    onSidebarFocusChanged: (Boolean) -> Unit,
    onSelectSection: (SidebarSection) -> Unit,
    onAccountClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = LocalTvMetrics.current
    val targetWidth = if (isExpanded) 232.dp else 74.dp
    val railWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = tween(durationMillis = if (metrics.isLowRam) 0 else 150),
        label = "sidebar_width"
    )

    Column(
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(YtTvRailSurface)
            .onFocusChanged { onSidebarFocusChanged(it.hasFocus) }
            .padding(vertical = 18.dp, horizontal = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Brand + Active Account row
            TvAccountRailButton(
                account = activeAccount,
                expanded = isExpanded,
                onClick = onAccountClick
            )

            Spacer(modifier = Modifier.height(10.dp))

            SIDEBAR_ITEMS.forEach { item ->
                val isSelected = activeSection == item.section
                TvSidebarNavItem(
                    label = stringResource(item.labelRes),
                    icon = if (isSelected) item.selectedIcon else item.unselectedIcon,
                    selected = isSelected,
                    expanded = isExpanded,
                    testTag = item.testTag,
                    onClick = { onSelectSection(item.section) }
                )
            }
        }

        // Settings pinned at bottom just like YouTube TV
        TvSidebarNavItem(
            label = stringResource(R.string.nav_settings),
            icon = if (activeSection == SidebarSection.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
            selected = activeSection == SidebarSection.SETTINGS,
            expanded = isExpanded,
            testTag = "nav_settings",
            onClick = { onSelectSection(SidebarSection.SETTINGS) }
        )
    }
}

@Composable
private fun TvAccountRailButton(
    account: GoogleAccountSummary?,
    expanded: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) YtTvFocusWhite else Color.Transparent)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .testTag("nav_account_button")
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (account != null && account.avatarUrl.isNotBlank()) {
            AsyncImage(
                model = account.avatarUrl,
                contentDescription = stringResource(R.string.cd_account_avatar),
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (account != null) YtTvRed else YtTvChipSurface),
                contentAlignment = Alignment.Center
            ) {
                if (account != null) {
                    Text(
                        text = account.displayName.take(1).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.AccountCircle,
                        contentDescription = stringResource(R.string.cd_account_avatar),
                        tint = if (focused) Color.Black else YtTvTextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (expanded) {
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = account?.displayName ?: stringResource(R.string.account_guest_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (focused) Color.Black else YtTvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = account?.email ?: stringResource(R.string.account_sign_in),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (focused) Color.DarkGray else YtTvTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TvSidebarNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    expanded: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }

    val bgColor = when {
        focused -> YtTvFocusWhite
        selected -> YtTvChipSurface
        else -> Color.Transparent
    }
    val contentColor = when {
        focused -> Color.Black
        selected -> YtTvTextPrimary
        else -> YtTvTextSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
            if (selected && !focused && !expanded) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(3.dp)
                        .height(18.dp)
                        .background(YtTvRed, RoundedCornerShape(2.dp))
                )
            }
        }
        if (expanded) {
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TvVideoCard(
    video: VideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "video_card_${video.id}"
) {
    val metrics = LocalTvMetrics.current
    var focused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (focused && !metrics.isLowRam) 1.04f else 1f,
        animationSpec = tween(durationMillis = if (metrics.isLowRam) 0 else 110),
        label = "card_scale"
    )

    Column(
        modifier = modifier
            .width(metrics.cardWidth)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(YtTvCardSurface)
                .border(
                    width = if (focused) 3.dp else 0.dp,
                    color = if (focused) YtTvFocusWhite else Color.Transparent,
                    shape = RoundedCornerShape(12.dp)
                )
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            // Source indicator pill for native ExoPlayer 2.18.7 HLS/DASH streams
            if (video.sourceType == PlaybackSourceType.EXO_AUTHORIZED_STREAM) {
                Surface(
                    color = YtTvSponsorGreen.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "EXO HD",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.Black,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }

            if (video.durationText.isNotBlank()) {
                Surface(
                    color = if (video.isLive) YtTvRed else Color.Black.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = video.durationText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (video.resumePositionMs > 1000L && video.durationSeconds > 0L) {
                val fraction = ((video.resumePositionMs / 1000f) / video.durationSeconds.toFloat())
                    .coerceIn(0.05f, 1f)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction)
                            .background(YtTvRed)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = video.title,
            style = MaterialTheme.typography.titleMedium,
            color = if (focused) YtTvFocusWhite else YtTvTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        val metaLine = listOfNotNull(
            video.channelTitle.takeIf { it.isNotBlank() },
            video.viewCountText.takeIf { it.isNotBlank() },
            video.publishedAtText.takeIf { it.isNotBlank() }
        ).joinToString(" • ")

        if (metaLine.isNotBlank()) {
            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodyMedium,
                color = YtTvTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TvChannelCard(
    channel: ChannelItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    Surface(
        color = if (focused) YtTvElevated else YtTvCardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (focused) 2.5.dp else 1.dp, if (focused) YtTvFocusWhite else Color.Transparent),
        modifier = modifier
            .width(200.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .testTag("channel_card_${channel.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (channel.avatarUrl.isNotBlank()) {
                AsyncImage(
                    model = channel.avatarUrl,
                    contentDescription = channel.title,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(YtTvRed),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = channel.title.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = channel.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = YtTvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (channel.subscriberCountText.isNotBlank()) {
                    Text(
                        text = channel.subscriberCountText,
                        style = MaterialTheme.typography.labelSmall,
                        color = YtTvTextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun TvPlaylistCard(
    playlist: PlaylistItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = LocalTvMetrics.current
    var focused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .width(metrics.cardWidth)
            .clip(RoundedCornerShape(14.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .testTag("playlist_card_${playlist.id}")
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(YtTvCardSurface)
                .border(
                    width = if (focused) 3.dp else 0.dp,
                    color = if (focused) YtTvFocusWhite else Color.Transparent,
                    shape = RoundedCornerShape(12.dp)
                )
        ) {
            if (playlist.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = playlist.thumbnailUrl,
                    contentDescription = playlist.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(72.dp)
                    .background(Color.Black.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = playlist.itemCount.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Icon(
                        imageVector = Icons.Filled.PlaylistPlay,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = playlist.title,
            style = MaterialTheme.typography.titleMedium,
            color = if (focused) YtTvFocusWhite else YtTvTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = playlist.channelTitle.ifBlank { "${playlist.itemCount} videos" },
            style = MaterialTheme.typography.bodyMedium,
            color = YtTvTextSecondary,
            maxLines = 1
        )
    }
}

@Composable
fun TvChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "chip_$label"
) {
    var focused by remember { mutableStateOf(false) }
    val bgColor by animateColorAsState(
        targetValue = when {
            focused -> YtTvFocusWhite
            selected -> Color(0xFFE5E5E5)
            else -> YtTvChipSurface
        },
        animationSpec = tween(durationMillis = 80),
        label = "chip_bg"
    )
    val textColor = if (focused || selected) Color.Black else YtTvTextPrimary

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(20.dp),
        border = if (focused) BorderStroke(2.dp, YtTvRed) else null,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
        )
    }
}

@Composable
fun TvActionButton(
    label: String,
    icon: ImageVector? = null,
    isPrimary: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "action_$label"
) {
    var focused by remember { mutableStateOf(false) }
    val bgColor = when {
        focused -> YtTvFocusWhite
        isPrimary -> YtTvRed
        else -> YtTvChipSurface
    }
    val fgColor = when {
        focused -> Color.Black
        else -> Color.White
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fgColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun YourTubeBrandHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(width = 34.dp, height = 24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(YtTvRed),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = YtTvTextPrimary
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = YtTvTextMuted
                    )
                }
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}
