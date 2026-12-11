package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CleanTubeDao {
    @Query("SELECT * FROM watch_history ORDER BY watchedAtMillis DESC LIMIT 200")
    fun observeWatchHistory(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE videoId = :videoId LIMIT 1")
    suspend fun getHistoryItem(videoId: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(item: WatchHistoryEntity)

    @Query(
        "DELETE FROM watch_history WHERE videoId NOT IN " +
            "(SELECT videoId FROM watch_history ORDER BY watchedAtMillis DESC LIMIT 200)"
    )
    suspend fun pruneHistoryTo200()

    @Transaction
    suspend fun recordWatchAndPrune(item: WatchHistoryEntity) {
        upsertHistory(item)
        pruneHistoryTo200()
    }

    @Query("DELETE FROM watch_history WHERE videoId = :videoId")
    suspend fun deleteHistoryItem(videoId: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearHistory()

    @Query("SELECT * FROM playback_queue ORDER BY addedAtMillis ASC")
    fun observeQueue(): Flow<List<QueueItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: QueueItemEntity)

    @Query("DELETE FROM playback_queue WHERE id = :id")
    suspend fun removeFromQueue(id: Long)

    @Query("SELECT * FROM playback_queue ORDER BY addedAtMillis ASC LIMIT 1")
    suspend fun peekNextInQueue(): QueueItemEntity?

    @Query("DELETE FROM playback_queue")
    suspend fun clearQueue()
}
