package com.example.data.repository

import com.example.data.local.CleanTubeDao
import com.example.data.local.QueueItemEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.preferences.CleanTubeSettings
import com.example.data.preferences.InterfaceMode
import com.example.data.preferences.QualityCap
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.SidebarMenuItem
import com.example.data.preferences.VideoAspectRatio
import kotlinx.coroutines.flow.Flow

class CleanTubeRepository(
    private val dao: CleanTubeDao,
    private val settingsDataStore: SettingsDataStore
) {
    val watchHistory: Flow<List<WatchHistoryEntity>> = dao.observeWatchHistory()
    val queue: Flow<List<QueueItemEntity>> = dao.observeQueue()
    val settings: Flow<CleanTubeSettings> = settingsDataStore.settingsFlow

    suspend fun getHistoryItem(videoId: String): WatchHistoryEntity? = dao.getHistoryItem(videoId)

    suspend fun recordWatchProgress(
        videoId: String,
        title: String,
        channelName: String,
        positionSeconds: Long,
        durationSeconds: Long
    ) {
        if (videoId.isBlank()) return
        val existing = dao.getHistoryItem(videoId)
        val cleanTitle = title.ifBlank { existing?.title ?: "Video $videoId" }
        val cleanChannel = channelName.ifBlank { existing?.channelName ?: "YouTube" }
        val item = WatchHistoryEntity(
            videoId = videoId,
            title = cleanTitle,
            channelName = cleanChannel,
            thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            positionSeconds = positionSeconds.coerceAtLeast(0L),
            durationSeconds = durationSeconds.coerceAtLeast(0L),
            watchedAtMillis = System.currentTimeMillis()
        )
        dao.recordWatchAndPrune(item)
    }

    suspend fun deleteHistoryItem(videoId: String) = dao.deleteHistoryItem(videoId)

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun enqueueVideo(
        videoId: String,
        title: String = "",
        channelName: String = "",
        addedBy: String = "Local"
    ) {
        if (videoId.isBlank()) return
        dao.enqueue(
            QueueItemEntity(
                videoId = videoId,
                title = title.ifBlank { "Queued Video ($videoId)" },
                channelName = channelName.ifBlank { "YouTube" },
                thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                addedBy = addedBy
            )
        )
    }

    suspend fun popNextQueuedVideo(): QueueItemEntity? {
        val next = dao.peekNextInQueue() ?: return null
        dao.removeFromQueue(next.id)
        return next
    }

    suspend fun removeFromQueue(id: Long) = dao.removeFromQueue(id)

    suspend fun clearQueue() = dao.clearQueue()

    suspend fun setAdBlockEnabled(enabled: Boolean) = settingsDataStore.setAdBlockEnabled(enabled)
    suspend fun setSponsorBlockEnabled(enabled: Boolean) =
        settingsDataStore.setSponsorBlockEnabled(enabled)
    suspend fun setInterfaceMode(mode: InterfaceMode) = settingsDataStore.setInterfaceMode(mode)
    suspend fun setQualityCap(cap: QualityCap) = settingsDataStore.setQualityCap(cap)
    suspend fun setAspectRatio(ratio: VideoAspectRatio) = settingsDataStore.setAspectRatio(ratio)
    suspend fun setRememberAspectRatio(remember: Boolean) =
        settingsDataStore.setRememberAspectRatio(remember)
    suspend fun setShowEndScreenCards(show: Boolean) =
        settingsDataStore.setShowEndScreenCards(show)
    suspend fun setSidebarItemVisible(item: SidebarMenuItem, visible: Boolean) =
        settingsDataStore.setSidebarItemVisible(item, visible)
    suspend fun setAudioSyncOffsetMs(offsetMs: Int) =
        settingsDataStore.setAudioSyncOffsetMs(offsetMs)
    suspend fun setLockLiveQuality(enabled: Boolean) =
        settingsDataStore.setLockLiveQuality(enabled)
    suspend fun setForceSdr(enabled: Boolean) = settingsDataStore.setForceSdr(enabled)
    suspend fun setMatchRefreshRate(enabled: Boolean) =
        settingsDataStore.setMatchRefreshRate(enabled)
    suspend fun setPhoneRemoteEnabled(enabled: Boolean) =
        settingsDataStore.setPhoneRemoteEnabled(enabled)
    suspend fun incrementAdsBlocked(count: Int = 1) = settingsDataStore.incrementAdsBlocked(count)
    suspend fun incrementSponsorsSkipped(count: Int = 1) =
        settingsDataStore.incrementSponsorsSkipped(count)
}
