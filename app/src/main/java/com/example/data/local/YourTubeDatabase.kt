package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WatchHistoryEntity::class,
        WatchLaterEntity::class,
        LocalPlaylistEntity::class,
        LocalPlaylistVideoEntity::class,
        SearchHistoryEntity::class,
        GoogleAccountEntity::class,
        SponsorCacheEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class YourTubeDatabase : RoomDatabase() {
    abstract fun yourTubeDao(): YourTubeDao

    companion object {
        @Volatile
        private var INSTANCE: YourTubeDatabase? = null

        fun getInstance(context: Context): YourTubeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    YourTubeDatabase::class.java,
                    "yourtube_tv.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
