package com.example.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

interface YouTubeApiService {

    @GET("videos")
    suspend fun getPopularVideos(
        @Query("part") part: String = "snippet,contentDetails,statistics",
        @Query("chart") chart: String = "mostPopular",
        @Query("regionCode") regionCode: String = "US",
        @Query("videoCategoryId") videoCategoryId: String? = null,
        @Query("maxResults") maxResults: Int = 20,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") apiKey: String
    ): YtVideoListResponse

    @GET("videos")
    suspend fun getVideosById(
        @Query("part") part: String = "snippet,contentDetails,statistics",
        @Query("id") ids: String,
        @Query("key") apiKey: String? = null,
        @Header("Authorization") bearerToken: String? = null
    ): YtVideoListResponse

    @GET("videos")
    suspend fun getLikedVideos(
        @Query("part") part: String = "snippet,contentDetails,statistics",
        @Query("myRating") myRating: String = "like",
        @Query("maxResults") maxResults: Int = 20,
        @Header("Authorization") bearerToken: String
    ): YtVideoListResponse

    @GET("search")
    suspend fun search(
        @Query("part") part: String = "snippet",
        @Query("q") query: String? = null,
        @Query("type") type: String = "video",
        @Query("channelId") channelId: String? = null,
        @Query("order") order: String = "relevance",
        @Query("maxResults") maxResults: Int = 20,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") apiKey: String
    ): YtSearchListResponse

    @GET("channels")
    suspend fun getChannels(
        @Query("part") part: String = "snippet,statistics,brandingSettings",
        @Query("id") ids: String,
        @Query("key") apiKey: String? = null,
        @Header("Authorization") bearerToken: String? = null
    ): YtChannelListResponse

    @GET("subscriptions")
    suspend fun getMySubscriptions(
        @Query("part") part: String = "snippet,contentDetails",
        @Query("mine") mine: Boolean = true,
        @Query("maxResults") maxResults: Int = 25,
        @Header("Authorization") bearerToken: String
    ): YtSubscriptionListResponse

    @GET("playlists")
    suspend fun getMyPlaylists(
        @Query("part") part: String = "snippet,contentDetails",
        @Query("mine") mine: Boolean = true,
        @Query("maxResults") maxResults: Int = 25,
        @Header("Authorization") bearerToken: String
    ): YtPlaylistListResponse

    @GET("playlists")
    suspend fun getChannelPlaylists(
        @Query("part") part: String = "snippet,contentDetails",
        @Query("channelId") channelId: String,
        @Query("maxResults") maxResults: Int = 15,
        @Query("key") apiKey: String
    ): YtPlaylistListResponse

    @GET("playlistItems")
    suspend fun getPlaylistItems(
        @Query("part") part: String = "snippet,contentDetails",
        @Query("playlistId") playlistId: String,
        @Query("maxResults") maxResults: Int = 25,
        @Query("key") apiKey: String? = null,
        @Header("Authorization") bearerToken: String? = null
    ): YtPlaylistItemListResponse
}

@JsonClass(generateAdapter = true)
data class YtThumbnails(
    val default: YtThumbnail? = null,
    val medium: YtThumbnail? = null,
    val high: YtThumbnail? = null,
    val standard: YtThumbnail? = null,
    val maxres: YtThumbnail? = null
) {
    fun bestUrl(): String =
        high?.url ?: medium?.url ?: standard?.url ?: maxres?.url ?: default?.url.orEmpty()
}

@JsonClass(generateAdapter = true)
data class YtThumbnail(
    val url: String = ""
)

@JsonClass(generateAdapter = true)
data class YtVideoListResponse(
    val nextPageToken: String? = null,
    val items: List<YtVideoResource> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YtVideoResource(
    val id: String = "",
    val snippet: YtVideoSnippet? = null,
    val contentDetails: YtVideoContentDetails? = null,
    val statistics: YtVideoStatistics? = null
)

@JsonClass(generateAdapter = true)
data class YtVideoSnippet(
    val publishedAt: String = "",
    val channelId: String = "",
    val title: String = "",
    val description: String = "",
    val channelTitle: String = "",
    val liveBroadcastContent: String = "none",
    val thumbnails: YtThumbnails? = null
)

@JsonClass(generateAdapter = true)
data class YtVideoContentDetails(
    val duration: String = ""
)

@JsonClass(generateAdapter = true)
data class YtVideoStatistics(
    val viewCount: String = "0",
    val likeCount: String = "0"
)

@JsonClass(generateAdapter = true)
data class YtSearchListResponse(
    val nextPageToken: String? = null,
    val items: List<YtSearchResult> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YtSearchResult(
    val id: YtSearchId = YtSearchId(),
    val snippet: YtVideoSnippet? = null
)

@JsonClass(generateAdapter = true)
data class YtSearchId(
    val kind: String = "",
    val videoId: String? = null,
    val channelId: String? = null,
    val playlistId: String? = null
)

@JsonClass(generateAdapter = true)
data class YtChannelListResponse(
    val items: List<YtChannelResource> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YtChannelResource(
    val id: String = "",
    val snippet: YtChannelSnippet? = null,
    val statistics: YtChannelStatistics? = null,
    val brandingSettings: YtChannelBranding? = null
)

@JsonClass(generateAdapter = true)
data class YtChannelSnippet(
    val title: String = "",
    val description: String = "",
    val customUrl: String = "",
    val thumbnails: YtThumbnails? = null
)

@JsonClass(generateAdapter = true)
data class YtChannelStatistics(
    val subscriberCount: String = "0",
    val videoCount: String = "0"
)

@JsonClass(generateAdapter = true)
data class YtChannelBranding(
    val image: YtBrandingImage? = null
)

@JsonClass(generateAdapter = true)
data class YtBrandingImage(
    val bannerExternalUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class YtSubscriptionListResponse(
    val items: List<YtSubscriptionResource> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YtSubscriptionResource(
    val id: String = "",
    val snippet: YtSubscriptionSnippet? = null
)

@JsonClass(generateAdapter = true)
data class YtSubscriptionSnippet(
    val title: String = "",
    val description: String = "",
    val resourceId: YtResourceId? = null,
    val thumbnails: YtThumbnails? = null
)

@JsonClass(generateAdapter = true)
data class YtResourceId(
    val channelId: String = "",
    val videoId: String = ""
)

@JsonClass(generateAdapter = true)
data class YtPlaylistListResponse(
    val items: List<YtPlaylistResource> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YtPlaylistResource(
    val id: String = "",
    val snippet: YtPlaylistSnippet? = null,
    val contentDetails: YtPlaylistContentDetails? = null
)

@JsonClass(generateAdapter = true)
data class YtPlaylistSnippet(
    val title: String = "",
    val description: String = "",
    val channelTitle: String = "",
    val thumbnails: YtThumbnails? = null
)

@JsonClass(generateAdapter = true)
data class YtPlaylistContentDetails(
    val itemCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class YtPlaylistItemListResponse(
    val items: List<YtPlaylistItemResource> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YtPlaylistItemResource(
    val id: String = "",
    val snippet: YtPlaylistItemSnippet? = null,
    val contentDetails: YtPlaylistItemContentDetails? = null
)

@JsonClass(generateAdapter = true)
data class YtPlaylistItemSnippet(
    val title: String = "",
    val description: String = "",
    val channelId: String = "",
    val channelTitle: String = "",
    val videoOwnerChannelTitle: String? = null,
    val videoOwnerChannelId: String? = null,
    val publishedAt: String = "",
    val thumbnails: YtThumbnails? = null,
    val resourceId: YtResourceId? = null
)

@JsonClass(generateAdapter = true)
data class YtPlaylistItemContentDetails(
    val videoId: String = ""
)
