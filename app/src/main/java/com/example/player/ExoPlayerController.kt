package com.example.player

import android.content.Context
import com.example.data.model.AspectRatioMode
import com.example.data.model.TrackOption
import com.example.data.model.VideoQualityCap
import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.DefaultLoadControl
import com.google.android.exoplayer2.DefaultRenderersFactory
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.PlaybackException
import com.google.android.exoplayer2.Player
import com.google.android.exoplayer2.Tracks
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector
import com.google.android.exoplayer2.trackselection.TrackSelectionOverride
import com.google.android.exoplayer2.ui.AspectRatioFrameLayout
import com.google.android.exoplayer2.ui.StyledPlayerView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ExoRuntimeState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isEnded: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val errorMessage: String? = null,
    val videoTracks: List<TrackOption> = emptyList(),
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val selectedQualityLabel: String = "Auto",
    val selectedAudioLabel: String = "Default",
    val selectedSubtitleLabel: String = "Off"
)

class ExoPlayerController(private val context: Context) {

    private val _state = MutableStateFlow(ExoRuntimeState())
    val state: StateFlow<ExoRuntimeState> = _state.asStateFlow()

    private var trackSelector: DefaultTrackSelector? = null
    private var exoPlayer: ExoPlayer? = null
    private var boundView: StyledPlayerView? = null
    private var currentQualityCap: VideoQualityCap = VideoQualityCap.FHD_1080

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    isEnded = playbackState == Player.STATE_ENDED,
                    durationMs = exoPlayer?.duration?.coerceAtLeast(0L) ?: it.durationMs
                )
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            extractTrackOptions(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = "Playback error (${error.errorCodeName}): ${error.localizedMessage ?: "Unsupported or unreachable stream"}"
                )
            }
        }
    }

    fun attachPlayerView(view: StyledPlayerView, aspectRatioMode: AspectRatioMode) {
        boundView = view
        view.player = exoPlayer
        applyAspectRatioToView(view, aspectRatioMode)
    }

    fun prepareAndPlay(
        streamUrl: String,
        startPositionMs: Long,
        qualityCap: VideoQualityCap,
        safeHardwareDecoder: Boolean,
        lowRamMode: Boolean
    ) {
        currentQualityCap = qualityCap
        if (exoPlayer == null) {
            buildPlayer(qualityCap, safeHardwareDecoder, lowRamMode)
        } else {
            applyQualityCap(qualityCap)
        }

        val player = exoPlayer ?: return
        boundView?.player = player
        _state.update {
            ExoRuntimeState(
                isBuffering = true,
                positionMs = startPositionMs.coerceAtLeast(0L)
            )
        }

        val mediaItem = MediaItem.fromUri(streamUrl)
        player.setMediaItem(mediaItem)
        if (startPositionMs > 1500L) {
            player.seekTo(startPositionMs)
        }
        player.prepare()
        player.playWhenReady = true
    }

    private fun buildPlayer(
        qualityCap: VideoQualityCap,
        safeHardwareDecoder: Boolean,
        lowRamMode: Boolean
    ) {
        val selector = DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setMaxVideoSize(
                        if (qualityCap == VideoQualityCap.AUTO) Int.MAX_VALUE else qualityCap.maxHeight * 16 / 9,
                        qualityCap.maxHeight
                    )
                    .setForceHighestSupportedBitrate(false)
            )
        }
        trackSelector = selector

        val loadControl = if (lowRamMode) {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(12_000, 28_000, 1_500, 3_000)
                .setTargetBufferBytes(16 * 1024 * 1024)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        } else {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(20_000, 45_000, 2_000, 4_000)
                .build()
        }

        val renderersFactory = DefaultRenderersFactory(context).apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
            setEnableDecoderFallback(safeHardwareDecoder)
        }

        exoPlayer = ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(selector)
            .setLoadControl(loadControl)
            .build()
            .apply {
                addListener(listener)
            }
    }

    fun syncClock() {
        val player = exoPlayer ?: return
        _state.update {
            it.copy(
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.coerceAtLeast(0L),
                bufferedMs = player.bufferedPosition.coerceAtLeast(0L),
                isPlaying = player.isPlaying
            )
        }
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun play() {
        exoPlayer?.play()
    }

    fun pause() {
        exoPlayer?.pause()
    }

    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        val clamped = positionMs.coerceIn(0L, player.duration.coerceAtLeast(positionMs))
        player.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        val player = exoPlayer ?: return
        seekTo((player.currentPosition + deltaMs).coerceAtLeast(0L))
    }

    fun applyAspectRatio(mode: AspectRatioMode) {
        boundView?.let { applyAspectRatioToView(it, mode) }
    }

    private fun applyAspectRatioToView(view: StyledPlayerView, mode: AspectRatioMode) {
        view.resizeMode = when (mode) {
            AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            AspectRatioMode.RATIO_16_9 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
            AspectRatioMode.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
        }
    }

    fun applyQualityCap(cap: VideoQualityCap) {
        currentQualityCap = cap
        val selector = trackSelector ?: return
        selector.setParameters(
            selector.buildUponParameters()
                .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                .setMaxVideoSize(
                    if (cap == VideoQualityCap.AUTO) Int.MAX_VALUE else cap.maxHeight * 16 / 9,
                    cap.maxHeight
                )
        )
        _state.update { it.copy(selectedQualityLabel = "Auto (${cap.label})") }
    }

    fun selectVideoQuality(option: TrackOption?) {
        val selector = trackSelector ?: return
        val player = exoPlayer ?: return
        if (option == null) {
            applyQualityCap(currentQualityCap)
            return
        }
        val groups = player.currentTracks.groups
        val targetGroup = groups.getOrNull(option.groupIndex) ?: return
        selector.setParameters(
            selector.buildUponParameters()
                .setOverrideForType(
                    TrackSelectionOverride(targetGroup.mediaTrackGroup, listOf(option.trackIndex))
                )
        )
        _state.update { it.copy(selectedQualityLabel = option.label) }
    }

    fun selectAudioTrack(option: TrackOption) {
        val selector = trackSelector ?: return
        val player = exoPlayer ?: return
        val targetGroup = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        selector.setParameters(
            selector.buildUponParameters()
                .setOverrideForType(
                    TrackSelectionOverride(targetGroup.mediaTrackGroup, listOf(option.trackIndex))
                )
        )
        _state.update { it.copy(selectedAudioLabel = option.label) }
    }

    fun selectSubtitleTrack(option: TrackOption?) {
        val selector = trackSelector ?: return
        val player = exoPlayer ?: return
        if (option == null) {
            selector.setParameters(
                selector.buildUponParameters()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            )
            _state.update { it.copy(selectedSubtitleLabel = "Off") }
            return
        }
        val targetGroup = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        selector.setParameters(
            selector.buildUponParameters()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(
                    TrackSelectionOverride(targetGroup.mediaTrackGroup, listOf(option.trackIndex))
                )
        )
        _state.update { it.copy(selectedSubtitleLabel = option.label) }
    }

    private fun extractTrackOptions(tracks: Tracks) {
        val videoList = mutableListOf<TrackOption>()
        val audioList = mutableListOf<TrackOption>()
        val textList = mutableListOf<TrackOption>()
        var selectedSub = "Off"
        var selectedAudio = "Default"
        var selectedVideo = "Auto"

        tracks.groups.forEachIndexed { groupIdx, group ->
            val mediaGroup = group.mediaTrackGroup
            for (trackIdx in 0 until mediaGroup.length) {
                if (!group.isTrackSupported(trackIdx)) continue
                val format = mediaGroup.getFormat(trackIdx)
                val isSelected = group.isTrackSelected(trackIdx)

                when (group.type) {
                    C.TRACK_TYPE_VIDEO -> {
                        val height = format.height
                        if (height > 0) {
                            val fpsLabel = if (format.frameRate > 35f) "60" else ""
                            val label = "${height}p$fpsLabel"
                            videoList.add(
                                TrackOption(
                                    id = "v_${groupIdx}_$trackIdx",
                                    groupIndex = groupIdx,
                                    trackIndex = trackIdx,
                                    label = label,
                                    width = format.width,
                                    height = height,
                                    bitrate = format.bitrate,
                                    isSelected = isSelected
                                )
                            )
                            if (isSelected) selectedVideo = label
                        }
                    }

                    C.TRACK_TYPE_AUDIO -> {
                        val lang = format.language ?: "und"
                        val ch = if (format.channelCount > 2) " ${format.channelCount}ch" else ""
                        val label = (format.label ?: lang.uppercase()) + ch
                        audioList.add(
                            TrackOption(
                                id = "a_${groupIdx}_$trackIdx",
                                groupIndex = groupIdx,
                                trackIndex = trackIdx,
                                label = label,
                                language = lang,
                                bitrate = format.bitrate,
                                isSelected = isSelected
                            )
                        )
                        if (isSelected) selectedAudio = label
                    }

                    C.TRACK_TYPE_TEXT -> {
                        val lang = format.language ?: "cc"
                        val label = format.label ?: lang.uppercase()
                        textList.add(
                            TrackOption(
                                id = "t_${groupIdx}_$trackIdx",
                                groupIndex = groupIdx,
                                trackIndex = trackIdx,
                                label = label,
                                language = lang,
                                isSelected = isSelected
                            )
                        )
                        if (isSelected) selectedSub = label
                    }
                }
            }
        }

        _state.update {
            it.copy(
                videoTracks = videoList.distinctBy { opt -> opt.label }.sortedByDescending { opt -> opt.height },
                audioTracks = audioList,
                subtitleTracks = textList,
                selectedQualityLabel = selectedVideo,
                selectedAudioLabel = selectedAudio,
                selectedSubtitleLabel = selectedSub
            )
        }
    }

    fun release() {
        boundView?.player = null
        boundView = null
        exoPlayer?.removeListener(listener)
        exoPlayer?.release()
        exoPlayer = null
        trackSelector = null
    }
}
