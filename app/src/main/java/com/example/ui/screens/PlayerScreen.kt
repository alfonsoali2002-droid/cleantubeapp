package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AspectRatioMode
import com.example.data.model.PlaybackSourceType
import com.example.data.model.SponsorCategory
import com.example.data.model.SponsorSegment
import com.example.data.model.VideoItem
import com.example.data.preferences.YourTubeSettings
import com.example.data.repository.FormatUtils
import com.example.player.ExoPlayerController
import com.example.player.OfficialEmbedController
import com.example.player.SponsorBlockEvaluator
import com.example.player.SponsorEvalResult
import com.example.player.YouTubeOfficialEmbedView
import com.example.ui.components.TvActionButton
import com.example.ui.theme.YtTvCardSurface
import com.example.ui.theme.YtTvElevated
import com.example.ui.theme.YtTvFocusWhite
import com.example.ui.theme.YtTvRed
import com.example.ui.theme.YtTvSponsorGreen
import com.example.ui.theme.YtTvTextPrimary
import com.example.ui.theme.YtTvTextSecondary
import com.google.android.exoplayer2.ui.StyledPlayerView
import kotlinx.coroutines.delay

private enum class PlayerDrawerType {
    NONE, QUALITY, ASPECT_RATIO, SUBTITLES, AUDIO, SPONSORBLOCK
}

@Composable
fun PlayerScreen(
    video: VideoItem,
    startPositionMs: Long,
    queueIndex: Int,
    queueSize: Int,
    settings: YourTubeSettings,
    sponsorSegments: List<SponsorSegment>,
    onSaveProgress: (VideoItem, Long) -> Unit,
    onNextVideo: () -> Unit,
    onPrevVideo: () -> Unit,
    onSelectAspectRatio: (AspectRatioMode) -> Unit,
    onSubmitSponsorSegment: (String, Float, Float, SponsorCategory) -> Unit,
    onExitPlayer: () -> Unit
) {
    val context = LocalContext.current
    val isExoStream = video.sourceType == PlaybackSourceType.EXO_AUTHORIZED_STREAM && !video.streamUrl.isNullOrBlank()

    val exoController = remember { ExoPlayerController(context) }
    val exoState by exoController.state.collectAsStateWithLifecycle()

    val embedController = remember { OfficialEmbedController() }
    var embedIsPlaying by remember { mutableStateOf(true) }
    var embedIsBuffering by remember { mutableStateOf(true) }
    var embedPositionMs by remember { mutableLongStateOf(startPositionMs) }
    var embedDurationMs by remember { mutableLongStateOf(video.durationSeconds * 1000L) }
    var embedErrorCode by remember { mutableStateOf<Int?>(null) }

    var activeAspectRatio by remember(video.id, settings.rememberAspectRatio) {
        mutableStateOf(if (settings.rememberAspectRatio) settings.aspectRatio else AspectRatioMode.FIT)
    }

    val isPlaying = if (isExoStream) exoState.isPlaying else embedIsPlaying
    val isBuffering = if (isExoStream) exoState.isBuffering else embedIsBuffering
    val positionMs = if (isExoStream) exoState.positionMs else embedPositionMs
    val durationMs = if (isExoStream) {
        exoState.durationMs.takeIf { it > 0L } ?: (video.durationSeconds * 1000L)
    } else {
        embedDurationMs.takeIf { it > 0L } ?: (video.durationSeconds * 1000L)
    }

    var showOsd by remember { mutableStateOf(true) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var activeDrawer by remember { mutableStateOf(PlayerDrawerType.NONE) }
    var subtitlesEnabledOnEmbed by remember { mutableStateOf(false) }

    val sponsorEvaluator = remember(video.id) { SponsorBlockEvaluator() }
    var manualSkipPrompt by remember { mutableStateOf<SponsorSegment?>(null) }
    var autoSkipBannerText by remember { mutableStateOf<String?>(null) }

    // Community segment marker state (start/end timestamp capture)
    var markStartSec by remember(video.id) { mutableStateOf<Float?>(null) }
    var markCategory by remember { mutableStateOf(SponsorCategory.SPONSOR) }

    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val manualSkipFocusRequester = remember { FocusRequester() }

    fun touchOsd() {
        showOsd = true
        lastInteractionMs = System.currentTimeMillis()
    }

    fun performPlayPause() {
        touchOsd()
        if (isExoStream) exoController.togglePlayPause()
        else if (embedIsPlaying) embedController.pause() else embedController.play()
    }

    fun performSeekTo(targetMs: Long) {
        touchOsd()
        if (isExoStream) exoController.seekTo(targetMs)
        else {
            embedPositionMs = targetMs.coerceAtLeast(0L)
            embedController.seekTo(embedPositionMs)
        }
    }

    fun performSeekBy(deltaMs: Long) {
        performSeekTo((positionMs + deltaMs).coerceIn(0L, durationMs.coerceAtLeast(positionMs + deltaMs)))
    }

    // Prepare ExoPlayer 2.18.7 when playing an authorized stream
    LaunchedEffect(video.id, video.streamUrl) {
        embedErrorCode = null
        sponsorEvaluator.reset()
        manualSkipPrompt = null
        autoSkipBannerText = null
        if (isExoStream && video.streamUrl != null) {
            exoController.prepareAndPlay(
                streamUrl = video.streamUrl,
                startPositionMs = startPositionMs,
                qualityCap = settings.maxQualityCap,
                safeHardwareDecoder = settings.safeHardwareDecoder,
                lowRamMode = settings.lowRamMode
            )
        }
        touchOsd()
    }

    // Sync ExoPlayer clock & persist watch progress every 2 seconds
    LaunchedEffect(video.id, isExoStream) {
        var tick = 0
        while (true) {
            delay(350L)
            if (isExoStream) {
                exoController.syncClock()
            }
            tick++
            if (tick % 6 == 0 && positionMs > 1000L) {
                onSaveProgress(video, positionMs)
            }
        }
    }

    // Evaluate SponsorBlock segments dynamically
    LaunchedEffect(positionMs, sponsorSegments, settings.sponsorBlockEnabled) {
        when (
            val eval = sponsorEvaluator.evaluate(
                positionMs = positionMs,
                segments = sponsorSegments,
                sponsorBlockEnabled = settings.sponsorBlockEnabled,
                autoSkipCategories = settings.autoSkipCategories,
                manualSkipCategories = settings.manualSkipCategories
            )
        ) {
            is SponsorEvalResult.AutoSkip -> {
                manualSkipPrompt = null
                performSeekTo(eval.targetMs)
                autoSkipBannerText = "SponsorBlock: Skipped ${eval.segment.category.displayName}"
            }
            is SponsorEvalResult.PromptManualSkip -> {
                manualSkipPrompt = eval.segment
            }
            SponsorEvalResult.None -> {
                manualSkipPrompt = null
            }
        }
    }

    // Clear auto-skip banner after 3 seconds
    LaunchedEffect(autoSkipBannerText) {
        if (autoSkipBannerText != null) {
            delay(3000L)
            autoSkipBannerText = null
        }
    }

    // Auto-hide OSD after 5s when playing & no drawer open
    LaunchedEffect(showOsd, lastInteractionMs, isPlaying, activeDrawer) {
        if (showOsd && isPlaying && activeDrawer == PlayerDrawerType.NONE) {
            delay(5000L)
            if (System.currentTimeMillis() - lastInteractionMs >= 4800L) {
                showOsd = false
                runCatching { rootFocusRequester.requestFocus() }
            }
        }
    }

    // Auto-advance when video ends
    LaunchedEffect(exoState.isEnded) {
        if (isExoStream && exoState.isEnded && queueIndex + 1 < queueSize) {
            onNextVideo()
        }
    }

    // Release ExoPlayer & save final position on exit
    DisposableEffect(video.id) {
        onDispose {
            onSaveProgress(video, positionMs)
            exoController.release()
        }
    }

    BackHandler {
        when {
            activeDrawer != PlayerDrawerType.NONE -> activeDrawer = PlayerDrawerType.NONE
            showOsd -> {
                showOsd = false
                runCatching { rootFocusRequester.requestFocus() }
            }
            else -> {
                onSaveProgress(video, positionMs)
                onExitPlayer()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                        performPlayPause()
                        true
                    }
                    Key.MediaFastForward -> {
                        performSeekBy(10_000L)
                        true
                    }
                    Key.MediaRewind -> {
                        performSeekBy(-10_000L)
                        true
                    }
                    Key.MediaNext -> {
                        onNextVideo()
                        true
                    }
                    Key.MediaPrevious -> {
                        onPrevVideo()
                        true
                    }
                    Key.Menu -> {
                        touchOsd()
                        activeDrawer = if (activeDrawer == PlayerDrawerType.NONE) {
                            PlayerDrawerType.QUALITY
                        } else PlayerDrawerType.NONE
                        true
                    }
                    Key.DirectionCenter, Key.Enter -> {
                        if (!showOsd && activeDrawer == PlayerDrawerType.NONE) {
                            performPlayPause()
                            true
                        } else {
                            false
                        }
                    }
                    Key.DirectionLeft -> {
                        if (!showOsd && activeDrawer == PlayerDrawerType.NONE) {
                            performSeekBy(-10_000L)
                            true
                        } else false
                    }
                    Key.DirectionRight -> {
                        if (!showOsd && activeDrawer == PlayerDrawerType.NONE) {
                            performSeekBy(10_000L)
                            true
                        } else false
                    }
                    Key.DirectionUp, Key.DirectionDown -> {
                        if (!showOsd) {
                            touchOsd()
                            runCatching { playPauseFocusRequester.requestFocus() }
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .testTag("player_screen")
    ) {
        // 1. Video Surface Layer
        if (isExoStream) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val root = LayoutInflater.from(ctx).inflate(R.layout.layout_exoplayer_tv, null, false)
                    val playerView = root.findViewById<StyledPlayerView>(R.id.exo_styled_player_view)
                    exoController.attachPlayerView(playerView, activeAspectRatio)
                    root
                },
                update = { root ->
                    val playerView = root.findViewById<StyledPlayerView>(R.id.exo_styled_player_view)
                    exoController.attachPlayerView(playerView, activeAspectRatio)
                }
            )
        } else {
            YouTubeOfficialEmbedView(
                videoId = video.id,
                startPositionMs = startPositionMs,
                controller = embedController,
                onStateChanged = { p, b, e ->
                    embedIsPlaying = p
                    embedIsBuffering = b
                    if (e && queueIndex + 1 < queueSize) onNextVideo()
                },
                onProgressChanged = { pos, dur ->
                    embedPositionMs = pos
                    if (dur > 0L) embedDurationMs = dur
                },
                onEmbedError = { code -> embedErrorCode = code },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. Buffering or Error Overlay
        if (isBuffering) {
            CircularProgressIndicator(
                color = YtTvRed,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        val activeError = exoState.errorMessage ?: embedErrorCode?.let {
            "This YouTube video restricts embedded playback (Code $it). Open it in the official YouTube TV app instead."
        }
        if (activeError != null) {
            Surface(
                color = YtTvElevated.copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = activeError,
                        style = MaterialTheme.typography.titleMedium,
                        color = YtTvTextPrimary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!isExoStream) {
                            TvActionButton(
                                label = stringResource(R.string.player_open_official_yt),
                                icon = Icons.AutoMirrored.Filled.OpenInNew,
                                isPrimary = true,
                                onClick = {
                                    val intent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://www.youtube.com/watch?v=${video.id}")
                                    )
                                    runCatching { context.startActivity(intent) }
                                }
                            )
                        }
                        TvActionButton(
                            label = "Back",
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            onClick = onExitPlayer
                        )
                    }
                }
            }
        }

        // 3. SponsorBlock Auto-Skip Banner & Manual Skip Prompt
        autoSkipBannerText?.let { banner ->
            Surface(
                color = YtTvSponsorGreen,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(24.dp)
            ) {
                Text(
                    text = banner,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.Black,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        manualSkipPrompt?.let { seg ->
            Surface(
                color = YtTvElevated.copy(alpha = 0.95f),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(2.dp, YtTvSponsorGreen),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 32.dp, bottom = if (showOsd) 170.dp else 44.dp)
                    .focusRequester(manualSkipFocusRequester)
            ) {
                TvActionButton(
                    label = stringResource(R.string.player_skip_segment, seg.category.displayName),
                    icon = Icons.Filled.Shield,
                    isPrimary = true,
                    onClick = {
                        sponsorEvaluator.markHandled(seg.uuid)
                        performSeekTo(seg.endMs + 100L)
                        manualSkipPrompt = null
                    },
                    testTag = "manual_skip_sponsor_button"
                )
            }
        }

        // 4. Full TV OSD Controls Overlay
        if (showOsd) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.88f)
                            )
                        )
                    )
            ) {
                // Top Bar: Back + Title + Queue Indicator
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        TvActionButton(
                            label = "Back",
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            onClick = {
                                onSaveProgress(video, positionMs)
                                onExitPlayer()
                            }
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = video.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${video.channelTitle}  •  Queue ${queueIndex + 1}/$queueSize",
                                style = MaterialTheme.typography.bodyMedium,
                                color = YtTvTextSecondary
                            )
                        }
                    }
                }

                // Bottom OSD: Seekbar with SponsorBlock Markers + Transport & Track Buttons
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 22.dp)
                ) {
                    // Time & Seekbar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = FormatUtils.formatDurationMs(positionMs),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                        Text(
                            text = FormatUtils.formatDurationMs(durationMs),
                            style = MaterialTheme.typography.labelLarge,
                            color = YtTvTextSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    TvSponsorSeekBar(
                        positionMs = positionMs,
                        durationMs = durationMs,
                        segments = if (settings.sponsorBlockEnabled) sponsorSegments else emptyList(),
                        onSeekBy = { delta -> performSeekBy(delta) }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Primary Playback & Settings Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TvActionButton(
                                label = "Prev",
                                icon = Icons.Filled.SkipPrevious,
                                onClick = onPrevVideo
                            )
                            TvActionButton(
                                label = "-10s",
                                icon = Icons.Filled.FastRewind,
                                onClick = { performSeekBy(-10_000L) }
                            )
                            TvActionButton(
                                label = if (isPlaying) "Pause" else "Play",
                                icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                isPrimary = true,
                                onClick = { performPlayPause() },
                                modifier = Modifier.focusRequester(playPauseFocusRequester),
                                testTag = "player_play_pause_button"
                            )
                            TvActionButton(
                                label = "+10s",
                                icon = Icons.Filled.FastForward,
                                onClick = { performSeekBy(10_000L) }
                            )
                            TvActionButton(
                                label = "Next",
                                icon = Icons.Filled.SkipNext,
                                onClick = onNextVideo
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TvActionButton(
                                label = if (isExoStream) exoState.selectedQualityLabel else "Quality",
                                icon = Icons.Filled.HighQuality,
                                onClick = {
                                    touchOsd()
                                    activeDrawer = PlayerDrawerType.QUALITY
                                }
                            )
                            if (isExoStream) {
                                TvActionButton(
                                    label = activeAspectRatio.label,
                                    icon = Icons.Filled.AspectRatio,
                                    onClick = {
                                        touchOsd()
                                        activeDrawer = PlayerDrawerType.ASPECT_RATIO
                                    }
                                )
                                TvActionButton(
                                    label = "CC: ${exoState.selectedSubtitleLabel}",
                                    icon = Icons.Filled.ClosedCaption,
                                    onClick = {
                                        touchOsd()
                                        activeDrawer = PlayerDrawerType.SUBTITLES
                                    }
                                )
                                TvActionButton(
                                    label = "Audio",
                                    icon = Icons.Filled.Audiotrack,
                                    onClick = {
                                        touchOsd()
                                        activeDrawer = PlayerDrawerType.AUDIO
                                    }
                                )
                            } else {
                                TvActionButton(
                                    label = if (subtitlesEnabledOnEmbed) "CC On" else "CC Off",
                                    icon = Icons.Filled.ClosedCaption,
                                    onClick = {
                                        subtitlesEnabledOnEmbed = !subtitlesEnabledOnEmbed
                                        embedController.toggleSubtitles(subtitlesEnabledOnEmbed)
                                    }
                                )
                            }
                            TvActionButton(
                                label = "SB (${sponsorSegments.size})",
                                icon = Icons.Filled.Shield,
                                onClick = {
                                    touchOsd()
                                    activeDrawer = PlayerDrawerType.SPONSORBLOCK
                                }
                            )
                        }
                    }
                }
            }
        }

        // 5. In-Player Track / Quality / Aspect Ratio / SponsorBlock Drawer
        if (activeDrawer != PlayerDrawerType.NONE) {
            Surface(
                color = YtTvElevated.copy(alpha = 0.97f),
                shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(380.dp)
                    .fillMaxHeight()
                    .testTag("player_settings_drawer")
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (activeDrawer) {
                                PlayerDrawerType.QUALITY -> "Video Quality"
                                PlayerDrawerType.ASPECT_RATIO -> "Aspect Ratio"
                                PlayerDrawerType.SUBTITLES -> "Subtitles / CC"
                                PlayerDrawerType.AUDIO -> "Audio Track"
                                PlayerDrawerType.SPONSORBLOCK -> "SponsorBlock Segments"
                                PlayerDrawerType.NONE -> ""
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = YtTvTextPrimary
                        )
                        TvActionButton(label = "Close", onClick = { activeDrawer = PlayerDrawerType.NONE })
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        when (activeDrawer) {
                            PlayerDrawerType.QUALITY -> {
                                if (isExoStream) {
                                    item {
                                        DrawerOptionRow(
                                            label = "Auto (Cap: ${settings.maxQualityCap.label})",
                                            selected = exoState.selectedQualityLabel.startsWith("Auto"),
                                            onClick = {
                                                exoController.selectVideoQuality(null)
                                                activeDrawer = PlayerDrawerType.NONE
                                            }
                                        )
                                    }
                                    items(exoState.videoTracks, key = { it.id }) { track ->
                                        DrawerOptionRow(
                                            label = track.label,
                                            selected = track.isSelected,
                                            onClick = {
                                                exoController.selectVideoQuality(track)
                                                activeDrawer = PlayerDrawerType.NONE
                                            }
                                        )
                                    }
                                } else {
                                    items(listOf("hd1080" to "1080p", "hd720" to "720p", "large" to "480p", "medium" to "360p")) { (hint, label) ->
                                        DrawerOptionRow(
                                            label = label,
                                            selected = false,
                                            onClick = {
                                                embedController.setPlaybackQuality(hint)
                                                activeDrawer = PlayerDrawerType.NONE
                                            }
                                        )
                                    }
                                }
                            }

                            PlayerDrawerType.ASPECT_RATIO -> {
                                items(AspectRatioMode.entries) { mode ->
                                    DrawerOptionRow(
                                        label = mode.label,
                                        selected = mode == activeAspectRatio,
                                        onClick = {
                                            activeAspectRatio = mode
                                            exoController.applyAspectRatio(mode)
                                            onSelectAspectRatio(mode)
                                            activeDrawer = PlayerDrawerType.NONE
                                        }
                                    )
                                }
                            }

                            PlayerDrawerType.SUBTITLES -> {
                                item {
                                    DrawerOptionRow(
                                        label = "Off",
                                        selected = exoState.selectedSubtitleLabel == "Off",
                                        onClick = {
                                            exoController.selectSubtitleTrack(null)
                                            activeDrawer = PlayerDrawerType.NONE
                                        }
                                    )
                                }
                                items(exoState.subtitleTracks, key = { it.id }) { sub ->
                                    DrawerOptionRow(
                                        label = sub.label,
                                        selected = sub.isSelected,
                                        onClick = {
                                            exoController.selectSubtitleTrack(sub)
                                            activeDrawer = PlayerDrawerType.NONE
                                        }
                                    )
                                }
                            }

                            PlayerDrawerType.AUDIO -> {
                                if (exoState.audioTracks.isEmpty()) {
                                    item {
                                        Text(
                                            text = "Single default audio track",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = YtTvTextSecondary
                                        )
                                    }
                                } else {
                                    items(exoState.audioTracks, key = { it.id }) { audio ->
                                        DrawerOptionRow(
                                            label = audio.label,
                                            selected = audio.isSelected,
                                            onClick = {
                                                exoController.selectAudioTrack(audio)
                                                activeDrawer = PlayerDrawerType.NONE
                                            }
                                        )
                                    }
                                }
                            }

                            PlayerDrawerType.SPONSORBLOCK -> {
                                item {
                                    Surface(
                                        color = YtTvCardSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "Submit Community Segment",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = YtTvTextPrimary
                                            )
                                            Text(
                                                text = "Start: ${markStartSec?.let { FormatUtils.formatDurationMs((it * 1000).toLong()) } ?: "Not set"}  •  Category: ${markCategory.displayName}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = YtTvTextSecondary
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                TvActionButton(
                                                    label = "Mark Start",
                                                    onClick = { markStartSec = positionMs / 1000f }
                                                )
                                                TvActionButton(
                                                    label = "Mark End & Send",
                                                    isPrimary = markStartSec != null,
                                                    onClick = {
                                                        val start = markStartSec ?: return@TvActionButton
                                                        val end = positionMs / 1000f
                                                        onSubmitSponsorSegment(video.id, start, end, markCategory)
                                                        markStartSec = null
                                                    }
                                                )
                                            }
                                            TvActionButton(
                                                label = "Cycle Category: ${markCategory.displayName}",
                                                onClick = {
                                                    val entries = SponsorCategory.entries
                                                    val next = (entries.indexOf(markCategory) + 1) % entries.size
                                                    markCategory = entries[next]
                                                }
                                            )
                                        }
                                    }
                                }
                                items(sponsorSegments, key = { it.uuid }) { seg ->
                                    Surface(
                                        color = YtTvCardSurface,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(seg.category.color)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "${seg.category.displayName} (${FormatUtils.formatDurationMs(seg.startMs)}-${FormatUtils.formatDurationMs(seg.endMs)})",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = YtTvTextPrimary
                                                )
                                            }
                                            TvActionButton(
                                                label = "Jump",
                                                onClick = {
                                                    sponsorEvaluator.markHandled(seg.uuid)
                                                    performSeekTo(seg.endMs + 100L)
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            PlayerDrawerType.NONE -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvSponsorSeekBar(
    positionMs: Long,
    durationMs: Long,
    segments: List<SponsorSegment>,
    onSeekBy: (Long) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val safeDuration = durationMs.coerceAtLeast(1L).toFloat()
    val progress = (positionMs.toFloat() / safeDuration).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.DirectionLeft -> {
                        onSeekBy(-10_000L)
                        true
                    }
                    Key.DirectionRight -> {
                        onSeekBy(10_000L)
                        true
                    }
                    else -> false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (focused) 10.dp else 6.dp)
        ) {
            // Base track
            drawRect(
                color = Color.White.copy(alpha = 0.28f),
                size = size
            )

            // SponsorBlock segment markers
            segments.forEach { seg ->
                val startFrac = (seg.startMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                val endFrac = (seg.endMs.toFloat() / safeDuration).coerceIn(startFrac, 1f)
                val x = startFrac * size.width
                val w = ((endFrac - startFrac) * size.width).coerceAtLeast(4f)
                drawRect(
                    color = seg.category.color,
                    topLeft = Offset(x, 0f),
                    size = Size(w, size.height)
                )
            }

            // Playback progress bar
            drawRect(
                color = YtTvRed,
                topLeft = Offset.Zero,
                size = Size(progress * size.width, size.height)
            )

            // Playhead dot
            drawCircle(
                color = if (focused) YtTvFocusWhite else YtTvRed,
                radius = if (focused) size.height * 1.1f else size.height * 0.8f,
                center = Offset(progress * size.width, size.height / 2f)
            )
        }
    }
}

@Composable
private fun DrawerOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        color = when {
            focused -> YtTvFocusWhite
            selected -> YtTvRed.copy(alpha = 0.25f)
            else -> YtTvCardSurface
        },
        shape = RoundedCornerShape(10.dp),
        border = if (selected && !focused) BorderStroke(1.dp, YtTvRed) else null,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (focused) Color.Black else YtTvTextPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        )
    }
}
