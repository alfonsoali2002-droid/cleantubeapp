package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String,
    val positionSeconds: Long,
    val durationSeconds: Long,
    val watchedAtMillis: Long = System.currentTimeMillis()
)
