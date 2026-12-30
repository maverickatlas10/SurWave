package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val trackId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"]
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: String,
    val position: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "play_history")
data class HistoryEntity(
    @PrimaryKey val trackId: String,
    val lastPlayedAt: Long = System.currentTimeMillis(),
    val playCount: Int = 1
)

@Entity(tableName = "track_lyrics")
data class LyricsEntity(
    @PrimaryKey val trackId: String,
    val lrcContent: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "track_tags")
data class TrackTagOverrideEntity(
    @PrimaryKey val trackId: String,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val albumArtist: String? = null,
    val genre: String? = null,
    val coverUri: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_videos")
data class SavedVideoEntity(
    @PrimaryKey val id: String,
    val title: String,
    val uri: String,
    val durationMs: Long = 0L,
    val formatLabel: String = "MP4",
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "hidden_tracks")
data class HiddenTrackEntity(
    @PrimaryKey val trackId: String,
    val hiddenAt: Long = System.currentTimeMillis()
)

data class PlaylistWithTrackRefs(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "playlistId"
    )
    val trackRefs: List<PlaylistTrackEntity>
)
