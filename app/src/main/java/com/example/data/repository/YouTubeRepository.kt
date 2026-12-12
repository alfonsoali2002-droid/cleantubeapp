package com.example.data.repository

import com.example.data.local.LocalPlaylistEntity
import com.example.data.local.LocalPlaylistVideoEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.local.WatchLaterEntity
import com.example.data.local.YourTubeDao
import com.example.data.model.ChannelItem
import com.example.data.model.PlaybackSourceType
import com.example.data.model.PlaylistItem
import com.example.data.model.VideoItem
import com.example.data.network.YouTubeApiService
import com.example.data.network.YourTubeConfig
import com.example.data.network.YtVideoResource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class HomeFeedResult(
    val isUsingApi: Boolean,
    val statusNotice: String?,
    val featuredStreams: List<VideoItem>,
    val primaryRow: List<VideoItem>,
    val musicRow: List<VideoItem>,
    val gamingRow: List<VideoItem>,
    val techNewsRow: List<VideoItem>
)

data class ChannelPageResult(
    val channel: ChannelItem,
    val videos: List<VideoItem>,
    val playlists: List<PlaylistItem>
)

class YouTubeRepository(
    private val dao: YourTubeDao,
    private val api: YouTubeApiService,
    private val authRepository: GoogleAuthRepository
) {

    val watchHistory: Flow<List<VideoItem>> = dao.observeWatchHistory().map { list ->
        list.map {
            VideoItem(
                id = it.videoId,
                title = it.title,
                channelId = it.channelId,
                channelTitle = it.channelTitle,
                thumbnailUrl = it.thumbnailUrl,
                durationText = it.durationText,
                durationSeconds = it.durationSeconds,
                streamUrl = it.streamUrl,
                sourceType = if (!it.streamUrl.isNullOrBlank()) {
                    PlaybackSourceType.EXO_AUTHORIZED_STREAM
                } else {
                    PlaybackSourceType.YOUTUBE_OFFICIAL_EMBED
                },
                resumePositionMs = it.lastPositionMs
            )
        }
    }

    val watchLater: Flow<List<VideoItem>> = dao.observeWatchLater().map { list ->
        list.map {
            VideoItem(
                id = it.videoId,
                title = it.title,
                channelId = it.channelId,
                channelTitle = it.channelTitle,
                thumbnailUrl = it.thumbnailUrl,
                durationText = it.durationText,
                durationSeconds = it.durationSeconds,
                streamUrl = it.streamUrl,
                sourceType = if (!it.streamUrl.isNullOrBlank()) {
                    PlaybackSourceType.EXO_AUTHORIZED_STREAM
                } else {
                    PlaybackSourceType.YOUTUBE_OFFICIAL_EMBED
                }
            )
        }
    }

    val localPlaylists: Flow<List<PlaylistItem>> = dao.observeLocalPlaylists().map { list ->
        list.map { entity ->
            PlaylistItem(
                id = entity.playlistId,
                title = entity.title,
                description = entity.description,
                thumbnailUrl = entity.thumbnailUrl,
                itemCount = dao.getPlaylistVideoCount(entity.playlistId),
                channelTitle = "Local TV Library",
                isLocalOnly = true
            )
        }
    }

    val searchHistory: Flow<List<String>> = dao.observeSearchHistory().map { list ->
        list.map { it.query }
    }

    fun observeIsWatchLater(videoId: String): Flow<Boolean> = dao.observeIsInWatchLater(videoId)

    suspend fun getResumePositionMs(videoId: String): Long {
        return dao.getHistoryItem(videoId)?.lastPositionMs ?: 0L
    }

    suspend fun recordPlaybackProgress(video: VideoItem, positionMs: Long) {
        dao.upsertWatchHistory(
            WatchHistoryEntity(
                videoId = video.id,
                title = video.title,
                channelId = video.channelId,
                channelTitle = video.channelTitle,
                thumbnailUrl = video.thumbnailUrl,
                durationText = video.durationText,
                durationSeconds = video.durationSeconds,
                lastPositionMs = positionMs.coerceAtLeast(0L),
                watchedAtMs = System.currentTimeMillis(),
                streamUrl = video.streamUrl
            )
        )
    }

    suspend fun clearWatchHistory() = dao.clearWatchHistory()

    suspend fun toggleWatchLater(video: VideoItem, currentlySaved: Boolean) {
        if (currentlySaved) {
            dao.removeFromWatchLater(video.id)
        } else {
            dao.upsertWatchLater(
                WatchLaterEntity(
                    videoId = video.id,
                    title = video.title,
                    channelId = video.channelId,
                    channelTitle = video.channelTitle,
                    thumbnailUrl = video.thumbnailUrl,
                    durationText = video.durationText,
                    durationSeconds = video.durationSeconds,
                    addedAtMs = System.currentTimeMillis(),
                    streamUrl = video.streamUrl
                )
            )
        }
    }

    suspend fun addToLocalPlaylist(playlistId: String, playlistTitle: String, video: VideoItem) {
        dao.upsertLocalPlaylist(
            LocalPlaylistEntity(
                playlistId = playlistId,
                title = playlistTitle,
                description = "Saved on this TV",
                thumbnailUrl = video.thumbnailUrl,
                createdAtMs = System.currentTimeMillis()
            )
        )
        dao.upsertPlaylistVideo(
            LocalPlaylistVideoEntity(
                playlistId = playlistId,
                videoId = video.id,
                title = video.title,
                channelId = video.channelId,
                channelTitle = video.channelTitle,
                thumbnailUrl = video.thumbnailUrl,
                durationText = video.durationText,
                durationSeconds = video.durationSeconds,
                addedAtMs = System.currentTimeMillis(),
                streamUrl = video.streamUrl
            )
        )
    }

    suspend fun loadHomeFeed(categoryId: String? = null): HomeFeedResult {
        val apiKey = YourTubeConfig.youtubeApiKey
        val openShowcase = openAuthorizedStreams()

        if (apiKey.isEmpty()) {
            return HomeFeedResult(
                isUsingApi = false,
                statusNotice = "YouTube Data API v3 key not set in Secrets. Showing open authorized ExoPlayer 2.18.7 HLS/DASH TV streams.",
                featuredStreams = openShowcase,
                primaryRow = openShowcase,
                musicRow = openShowcase.reversed(),
                gamingRow = openShowcase,
                techNewsRow = openShowcase.shuffled()
            )
        }

        return try {
            val primary = api.getPopularVideos(
                videoCategoryId = categoryId,
                maxResults = 16,
                apiKey = apiKey
            ).items.map { it.toVideoItem() }

            val music = runCatching {
                api.getPopularVideos(videoCategoryId = "10", maxResults = 12, apiKey = apiKey)
                    .items.map { it.toVideoItem() }
            }.getOrDefault(emptyList())

            val gaming = runCatching {
                api.getPopularVideos(videoCategoryId = "20", maxResults = 12, apiKey = apiKey)
                    .items.map { it.toVideoItem() }
            }.getOrDefault(emptyList())

            val tech = runCatching {
                api.getPopularVideos(videoCategoryId = "28", maxResults = 12, apiKey = apiKey)
                    .items.map { it.toVideoItem() }
            }.getOrDefault(emptyList())

            HomeFeedResult(
                isUsingApi = true,
                statusNotice = null,
                featuredStreams = openShowcase,
                primaryRow = primary,
                musicRow = music,
                gamingRow = gaming,
                techNewsRow = tech
            )
        } catch (e: Exception) {
            HomeFeedResult(
                isUsingApi = false,
                statusNotice = "YouTube API request error: ${e.message ?: "Check network or API quota"}. Showing open ExoPlayer streams.",
                featuredStreams = openShowcase,
                primaryRow = openShowcase,
                musicRow = emptyList(),
                gamingRow = emptyList(),
                techNewsRow = emptyList()
            )
        }
    }

    suspend fun loadExploreFeed(): Map<String, List<VideoItem>> {
        val apiKey = YourTubeConfig.youtubeApiKey
        if (apiKey.isEmpty()) {
            return mapOf(
                "Authorized 4K / HD ExoPlayer Showcase" to openAuthorizedStreams()
            )
        }
        val categories = listOf(
            "Trending Now" to null,
            "Music" to "10",
            "Gaming" to "20",
            "Sports" to "17",
            "Science & Tech" to "28",
            "News & Politics" to "25"
        )
        val result = linkedMapOf<String, List<VideoItem>>()
        for ((label, catId) in categories) {
            val videos = runCatching {
                api.getPopularVideos(videoCategoryId = catId, maxResults = 12, apiKey = apiKey)
                    .items.map { it.toVideoItem() }
            }.getOrDefault(emptyList())
            if (videos.isNotEmpty()) {
                result[label] = videos
            }
        }
        return result
    }

    suspend fun search(
        query: String,
        saveToHistory: Boolean = true
    ): Result<Pair<List<VideoItem>, List<ChannelItem>>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return Result.success(emptyList<VideoItem>() to emptyList())

        if (saveToHistory) {
            dao.upsertSearchQuery(SearchHistoryEntity(trimmed, System.currentTimeMillis()))
        }

        val apiKey = YourTubeConfig.youtubeApiKey
        if (apiKey.isEmpty()) {
            val filtered = openAuthorizedStreams().filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.channelTitle.contains(trimmed, ignoreCase = true)
            }
            return Result.success(filtered to emptyList())
        }

        return runCatching {
            val videoSearch = api.search(
                query = trimmed,
                type = "video",
                maxResults = 18,
                apiKey = apiKey
            )
            val videoIds = videoSearch.items.mapNotNull { it.id.videoId }.distinct()
            val enrichedVideos = if (videoIds.isNotEmpty()) {
                api.getVideosById(
                    ids = videoIds.joinToString(","),
                    apiKey = apiKey
                ).items.map { it.toVideoItem() }
            } else {
                emptyList()
            }

            val channelSearch = api.search(
                query = trimmed,
                type = "channel",
                maxResults = 6,
                apiKey = apiKey
            )
            val channelIds = channelSearch.items.mapNotNull { it.id.channelId }.distinct()
            val channels = if (channelIds.isNotEmpty()) {
                api.getChannels(
                    ids = channelIds.joinToString(","),
                    apiKey = apiKey
                ).items.map { res ->
                    ChannelItem(
                        id = res.id,
                        title = res.snippet?.title.orEmpty(),
                        handle = res.snippet?.customUrl.orEmpty(),
                        description = res.snippet?.description.orEmpty(),
                        avatarUrl = res.snippet?.thumbnails?.bestUrl().orEmpty(),
                        bannerUrl = res.brandingSettings?.image?.bannerExternalUrl.orEmpty(),
                        subscriberCountText = FormatUtils.formatSubscribers(
                            res.statistics?.subscriberCount.orEmpty()
                        ),
                        videoCountText = "${res.statistics?.videoCount.orEmpty()} videos"
                    )
                }
            } else {
                emptyList()
            }

            enrichedVideos to channels
        }
    }

    suspend fun clearSearchHistory() = dao.clearSearchHistory()

    suspend fun fetchRelatedVideos(video: VideoItem): List<VideoItem> {
        if (video.streamUrl != null) {
            return openAuthorizedStreams().filter { it.id != video.id }
        }
        val apiKey = YourTubeConfig.youtubeApiKey
        if (apiKey.isEmpty()) return openAuthorizedStreams()

        return runCatching {
            val searchResp = api.search(
                query = video.title.take(40),
                type = "video",
                maxResults = 10,
                apiKey = apiKey
            )
            val ids = searchResp.items
                .mapNotNull { it.id.videoId }
                .filter { it != video.id }
                .distinct()
            if (ids.isEmpty()) emptyList()
            else api.getVideosById(ids = ids.joinToString(","), apiKey = apiKey)
                .items.map { it.toVideoItem() }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchChannelPage(channelId: String): Result<ChannelPageResult> {
        val apiKey = YourTubeConfig.youtubeApiKey
        if (apiKey.isEmpty()) {
            val matching = openAuthorizedStreams().filter { it.channelId == channelId }
            val channel = ChannelItem(
                id = channelId,
                title = matching.firstOrNull()?.channelTitle ?: "Open Media Channel",
                handle = "@openmedia",
                description = "Authorized open-licensed adaptive HLS/DASH channel for ExoPlayer 2.18.7.",
                subscriberCountText = "Open Broadcast"
            )
            return Result.success(ChannelPageResult(channel, matching, emptyList()))
        }

        return runCatching {
            val channelRes = api.getChannels(ids = channelId, apiKey = apiKey).items.firstOrNull()
                ?: throw IllegalStateException("Channel not found.")

            val searchResp = api.search(
                channelId = channelId,
                type = "video",
                order = "date",
                maxResults = 16,
                apiKey = apiKey
            )
            val ids = searchResp.items.mapNotNull { it.id.videoId }.distinct()
            val videos = if (ids.isNotEmpty()) {
                api.getVideosById(ids = ids.joinToString(","), apiKey = apiKey)
                    .items.map { it.toVideoItem() }
            } else emptyList()

            val playlists = runCatching {
                api.getChannelPlaylists(channelId = channelId, apiKey = apiKey).items.map { p ->
                    PlaylistItem(
                        id = p.id,
                        title = p.snippet?.title.orEmpty(),
                        description = p.snippet?.description.orEmpty(),
                        thumbnailUrl = p.snippet?.thumbnails?.bestUrl().orEmpty(),
                        itemCount = p.contentDetails?.itemCount ?: 0,
                        channelTitle = p.snippet?.channelTitle.orEmpty()
                    )
                }
            }.getOrDefault(emptyList())

            val channel = ChannelItem(
                id = channelRes.id,
                title = channelRes.snippet?.title.orEmpty(),
                handle = channelRes.snippet?.customUrl.orEmpty(),
                description = channelRes.snippet?.description.orEmpty(),
                avatarUrl = channelRes.snippet?.thumbnails?.bestUrl().orEmpty(),
                bannerUrl = channelRes.brandingSettings?.image?.bannerExternalUrl.orEmpty(),
                subscriberCountText = FormatUtils.formatSubscribers(
                    channelRes.statistics?.subscriberCount.orEmpty()
                ),
                videoCountText = "${channelRes.statistics?.videoCount.orEmpty()} videos"
            )

            ChannelPageResult(channel, videos, playlists)
        }
    }

    suspend fun fetchSubscriptionsAndFeed(): Result<Pair<List<ChannelItem>, List<VideoItem>>> {
        val bearer = authRepository.getValidBearerToken()
            ?: return Result.failure(IllegalStateException("Sign in with your Google account to view Subscriptions."))
        val apiKey = YourTubeConfig.youtubeApiKey

        return runCatching {
            val subs = api.getMySubscriptions(bearerToken = bearer).items.mapNotNull { sub ->
                val chId = sub.snippet?.resourceId?.channelId ?: return@mapNotNull null
                ChannelItem(
                    id = chId,
                    title = sub.snippet.title,
                    description = sub.snippet.description,
                    avatarUrl = sub.snippet.thumbnails?.bestUrl().orEmpty(),
                    isSubscribed = true
                )
            }

            val latestVideos = mutableListOf<VideoItem>()
            if (apiKey.isNotEmpty()) {
                for (channel in subs.take(4)) {
                    val searchResp = runCatching {
                        api.search(
                            channelId = channel.id,
                            type = "video",
                            order = "date",
                            maxResults = 4,
                            apiKey = apiKey
                        )
                    }.getOrNull() ?: continue
                    val ids = searchResp.items.mapNotNull { it.id.videoId }
                    if (ids.isNotEmpty()) {
                        runCatching {
                            api.getVideosById(ids = ids.joinToString(","), apiKey = apiKey)
                                .items.map { it.toVideoItem() }
                        }.getOrNull()?.let { latestVideos.addAll(it) }
                    }
                }
            }

            subs to latestVideos
        }
    }

    suspend fun fetchUserPlaylistsAndLiked(): Result<Pair<List<PlaylistItem>, List<VideoItem>>> {
        val bearer = authRepository.getValidBearerToken()
            ?: return Result.failure(IllegalStateException("Sign in with Google to sync your YouTube playlists."))

        return runCatching {
            val playlists = api.getMyPlaylists(bearerToken = bearer).items.map { p ->
                PlaylistItem(
                    id = p.id,
                    title = p.snippet?.title.orEmpty(),
                    description = p.snippet?.description.orEmpty(),
                    thumbnailUrl = p.snippet?.thumbnails?.bestUrl().orEmpty(),
                    itemCount = p.contentDetails?.itemCount ?: 0,
                    channelTitle = p.snippet?.channelTitle.orEmpty(),
                    isLocalOnly = false
                )
            }

            val liked = runCatching {
                api.getLikedVideos(bearerToken = bearer).items.map { it.toVideoItem() }
            }.getOrDefault(emptyList())

            playlists to liked
        }
    }

    suspend fun fetchPlaylistVideos(playlist: PlaylistItem): Result<List<VideoItem>> {
        if (playlist.isLocalOnly) {
            return Result.success(emptyList())
        }
        val bearer = authRepository.getValidBearerToken()
        val apiKey = YourTubeConfig.youtubeApiKey.ifEmpty { null }
        if (bearer == null && apiKey == null) {
            return Result.failure(IllegalStateException("API key or Google Sign-In required."))
        }

        return runCatching {
            val itemsResp = api.getPlaylistItems(
                playlistId = playlist.id,
                apiKey = if (bearer == null) apiKey else null,
                bearerToken = bearer
            )
            val videoIds = itemsResp.items
                .mapNotNull { it.contentDetails?.videoId ?: it.snippet?.resourceId?.videoId }
                .filter { it.isNotBlank() }
                .distinct()

            if (videoIds.isEmpty()) return@runCatching emptyList()

            api.getVideosById(
                ids = videoIds.joinToString(","),
                apiKey = if (bearer == null) apiKey else null,
                bearerToken = bearer
            ).items.map { it.toVideoItem() }
        }
    }

    fun observeLocalPlaylistVideos(playlistId: String): Flow<List<VideoItem>> {
        return dao.observePlaylistVideos(playlistId).map { list ->
            list.map {
                VideoItem(
                    id = it.videoId,
                    title = it.title,
                    channelId = it.channelId,
                    channelTitle = it.channelTitle,
                    thumbnailUrl = it.thumbnailUrl,
                    durationText = it.durationText,
                    durationSeconds = it.durationSeconds,
                    streamUrl = it.streamUrl,
                    sourceType = if (!it.streamUrl.isNullOrBlank()) {
                        PlaybackSourceType.EXO_AUTHORIZED_STREAM
                    } else {
                        PlaybackSourceType.YOUTUBE_OFFICIAL_EMBED
                    }
                )
            }
        }
    }

    private fun YtVideoResource.toVideoItem(): VideoItem {
        val durationSec = FormatUtils.parseIsoDurationToSeconds(contentDetails?.duration.orEmpty())
        val isLive = snippet?.liveBroadcastContent.equals("live", ignoreCase = true)
        return VideoItem(
            id = id,
            title = snippet?.title.orEmpty(),
            channelId = snippet?.channelId.orEmpty(),
            channelTitle = snippet?.channelTitle.orEmpty(),
            thumbnailUrl = snippet?.thumbnails?.bestUrl()
                ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg",
            durationText = if (isLive) "LIVE" else FormatUtils.formatDurationSeconds(durationSec),
            durationSeconds = durationSec,
            viewCountText = FormatUtils.formatViewCount(statistics?.viewCount.orEmpty()),
            publishedAtText = FormatUtils.formatRelativeDate(snippet?.publishedAt.orEmpty()),
            description = snippet?.description.orEmpty(),
            isLive = isLive,
            streamUrl = null,
            sourceType = PlaybackSourceType.YOUTUBE_OFFICIAL_EMBED
        )
    }

    /**
     * Openly licensed adaptive HLS/DASH/MP4 streams (Google ExoPlayer / Blender / Apple test media)
     * so ExoPlayer 2.18.7 hardware decoding, quality track switching, audio tracks, WebVTT subtitles,
     * aspect ratio modes, and SponsorBlock can be used immediately without unauthorized stream extraction.
     */
    fun openAuthorizedStreams(): List<VideoItem> = listOf(
        VideoItem(
            id = "exo_tears_of_steel_hls",
            title = "Tears of Steel (4K / Adaptive HLS Multi-Quality)",
            channelId = "open_blender",
            channelTitle = "Blender Foundation • ExoPlayer HLS",
            thumbnailUrl = "https://storage.googleapis.com/exoplayer-test-media-1/gen-3/screens/dash-vod-single-segment/film-banner.jpg",
            durationText = "12:14",
            durationSeconds = 734L,
            viewCountText = "Adaptive HLS",
            publishedAtText = "Open License",
            description = "Authorized adaptive HLS master playlist with selectable video resolutions for testing ExoPlayer 2.18.7 track selection and TV hardware decoding.",
            streamUrl = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
            sourceType = PlaybackSourceType.EXO_AUTHORIZED_STREAM
        ),
        VideoItem(
            id = "exo_bipbop_multitrack",
            title = "Apple BipBop Advanced (Multi-Audio & Closed Captions HLS)",
            channelId = "open_hls_ref",
            channelTitle = "HLS Reference Broadcast • ExoPlayer",
            thumbnailUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerBlazes.jpg",
            durationText = "30:00",
            durationSeconds = 1800L,
            viewCountText = "Multi-Track HLS",
            publishedAtText = "Open License",
            description = "Official HLS multi-angle, multi-audio, and WebVTT subtitle reference stream for testing audio track and caption switching on Android TV.",
            streamUrl = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8",
            sourceType = PlaybackSourceType.EXO_AUTHORIZED_STREAM
        ),
        VideoItem(
            id = "exo_big_buck_bunny",
            title = "Big Buck Bunny (60fps Blender Open Movie)",
            channelId = "open_blender",
            channelTitle = "Blender Foundation • ExoPlayer MP4",
            thumbnailUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/images/BigBuckBunny.jpg",
            durationText = "9:56",
            durationSeconds = 596L,
            viewCountText = "1080p Hardware Codec",
            publishedAtText = "Open License",
            description = "Classic open-source animated short film hosted on Google Cloud Storage for fast playback startup and Android 6.0 MediaCodec testing.",
            streamUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            sourceType = PlaybackSourceType.EXO_AUTHORIZED_STREAM
        ),
        VideoItem(
            id = "exo_sintel",
            title = "Sintel (Blender Open Fantasy Short)",
            channelId = "open_blender",
            channelTitle = "Blender Foundation • ExoPlayer MP4",
            thumbnailUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/images/Sintel.jpg",
            durationText = "14:48",
            durationSeconds = 888L,
            viewCountText = "Full HD Stream",
            publishedAtText = "Open License",
            description = "Open-source cinema short by Blender Institute, ideal for testing seekbar scrubbing, resume playback, and aspect ratios.",
            streamUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            sourceType = PlaybackSourceType.EXO_AUTHORIZED_STREAM
        ),
        VideoItem(
            id = "exo_elephants_dream",
            title = "Elephants Dream (Open Source Cinema)",
            channelId = "open_blender",
            channelTitle = "Blender Foundation • ExoPlayer MP4",
            thumbnailUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/images/ElephantsDream.jpg",
            durationText = "10:53",
            durationSeconds = 653L,
            viewCountText = "HD Stream",
            publishedAtText = "Open License",
            description = "The world's first open movie made entirely with open source graphics software.",
            streamUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            sourceType = PlaybackSourceType.EXO_AUTHORIZED_STREAM
        )
    )
}
