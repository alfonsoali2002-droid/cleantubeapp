package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [WatchHistoryEntity::class, QueueItemEntity::class],
    version = 1,
    exportSchema = false
)
abstract class CleanTubeDatabase : RoomDatabase() {
    abstract fun cleanTubeDao(): CleanTubeDao

    companion object {
        @Volatile
        private var INSTANCE: CleanTubeDatabase? = null

        fun getInstance(context: Context): CleanTubeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CleanTubeDatabase::class.java,
                    "cleantube_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
