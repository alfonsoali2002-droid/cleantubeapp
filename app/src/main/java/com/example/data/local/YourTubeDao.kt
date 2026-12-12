package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val channelId: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val durationText: String,
    val durationSeconds: Long,
    val lastPositionMs: Long,
    val watchedAtMs: Long,
    val streamUrl: String? = null
)

@Entity(tableName = "watch_later")
data class WatchLaterEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val channelId: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val durationText: String,
    val durationSeconds: Long,
    val addedAtMs: Long,
    val streamUrl: String? = null
)

@Entity(tableName = "local_playlists")
data class LocalPlaylistEntity(
    @PrimaryKey val playlistId: String,
    val title: String,
    val description: String,
    val thumbnailUrl: String,
    val createdAtMs: Long
)

@Entity(tableName = "local_playlist_videos", primaryKeys = ["playlistId", "videoId"])
data class LocalPlaylistVideoEntity(
    val playlistId: String,
    val videoId: String,
    val title: String,
    val channelId: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val durationText: String,
    val durationSeconds: Long,
    val addedAtMs: Long,
    val streamUrl: String? = null
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAtMs: Long
)

@Entity(tableName = "google_accounts")
data class GoogleAccountEntity(
    @PrimaryKey val accountId: String,
    val email: String,
    val displayName: String,
    val avatarUrl: String,
    val encryptedAccessToken: String,
    val encryptedRefreshToken: String,
    val expiresAtMs: Long,
    val isActive: Boolean,
    val isPremiumDeclared: Boolean = false
)

@Entity(tableName = "sponsor_cache")
data class SponsorCacheEntity(
    @PrimaryKey val videoId: String,
    val segmentsJson: String,
    val fetchedAtMs: Long
)

@Dao
interface YourTubeDao {
    // Watch History
    @Query("SELECT * FROM watch_history ORDER BY watchedAtMs DESC LIMIT 100")
    fun observeWatchHistory(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE videoId = :videoId LIMIT 1")
    suspend fun getHistoryItem(videoId: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchHistory(entity: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE videoId = :videoId")
    suspend fun deleteHistoryItem(videoId: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearWatchHistory()

    // Watch Later
    @Query("SELECT * FROM watch_later ORDER BY addedAtMs DESC")
    fun observeWatchLater(): Flow<List<WatchLaterEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM watch_later WHERE videoId = :videoId)")
    fun observeIsInWatchLater(videoId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchLater(entity: WatchLaterEntity)

    @Query("DELETE FROM watch_later WHERE videoId = :videoId")
    suspend fun removeFromWatchLater(videoId: String)

    // Local Playlists
    @Query("SELECT * FROM local_playlists ORDER BY createdAtMs DESC")
    fun observeLocalPlaylists(): Flow<List<LocalPlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocalPlaylist(playlist: LocalPlaylistEntity)

    @Query("SELECT * FROM local_playlist_videos WHERE playlistId = :playlistId ORDER BY addedAtMs DESC")
    fun observePlaylistVideos(playlistId: String): Flow<List<LocalPlaylistVideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylistVideo(item: LocalPlaylistVideoEntity)

    @Query("SELECT COUNT(*) FROM local_playlist_videos WHERE playlistId = :playlistId")
    suspend fun getPlaylistVideoCount(playlistId: String): Int

    // Search History
    @Query("SELECT * FROM search_history ORDER BY searchedAtMs DESC LIMIT 12")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchQuery(entity: SearchHistoryEntity)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    // Google Accounts
    @Query("SELECT * FROM google_accounts ORDER BY isActive DESC, email ASC")
    fun observeAccounts(): Flow<List<GoogleAccountEntity>>

    @Query("SELECT * FROM google_accounts WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveAccount(): GoogleAccountEntity?

    @Query("SELECT * FROM google_accounts WHERE accountId = :accountId LIMIT 1")
    suspend fun getAccountById(accountId: String): GoogleAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: GoogleAccountEntity)

    @Query("UPDATE google_accounts SET isActive = 0")
    suspend fun deactivateAllAccounts()

    @Query("UPDATE google_accounts SET isActive = CASE WHEN accountId = :accountId THEN 1 ELSE 0 END")
    suspend fun setActiveAccount(accountId: String)

    @Query("DELETE FROM google_accounts WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: String)

    // SponsorBlock Cache
    @Query("SELECT * FROM sponsor_cache WHERE videoId = :videoId LIMIT 1")
    suspend fun getSponsorCache(videoId: String): SponsorCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSponsorCache(cache: SponsorCacheEntity)

    @Query("DELETE FROM sponsor_cache WHERE fetchedAtMs < :olderThanMs")
    suspend fun pruneSponsorCache(olderThanMs: Long)
}
