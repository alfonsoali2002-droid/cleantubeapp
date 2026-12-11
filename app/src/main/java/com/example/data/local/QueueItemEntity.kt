package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "playback_queue")
data class QueueItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String,
    val addedBy: String = "Local",
    val addedAtMillis: Long = System.currentTimeMillis()
)
