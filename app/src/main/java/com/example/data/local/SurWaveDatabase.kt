package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        HistoryEntity::class,
        LyricsEntity::class,
        TrackTagOverrideEntity::class,
        SavedVideoEntity::class,
        HiddenTrackEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class SurWaveDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao

    companion object {
        @Volatile
        private var instance: SurWaveDatabase? = null

        fun getInstance(context: Context): SurWaveDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SurWaveDatabase::class.java,
                    "surwave_music.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also {
                    instance = it
                }
            }
        }
    }
}
