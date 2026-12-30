package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    // Favorites
    @Query("SELECT trackId FROM favorites ORDER BY addedAt DESC")
    fun observeFavoriteIds(): Flow<List<String>>

    @Query("SELECT trackId FROM favorites")
    suspend fun getAllFavoriteIds(): List<String>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE trackId = :trackId)")
    suspend fun isFavorite(trackId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE trackId = :trackId")
    suspend fun removeFavorite(trackId: String)

    // Playlists
    @Transaction
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistWithTrackRefs>>

    @Transaction
    @Query("SELECT * FROM playlists ORDER BY createdAt ASC")
    suspend fun getAllPlaylistsOnce(): List<PlaylistWithTrackRefs>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrack(ref: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun nextPlaylistPosition(playlistId: Long): Int

    // History & Play Count
    @Query("SELECT * FROM play_history ORDER BY lastPlayedAt DESC LIMIT 100")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM play_history WHERE trackId = :trackId")
    suspend fun getHistory(trackId: String): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entity: HistoryEntity)

    // Custom Lyrics
    @Query("SELECT lrcContent FROM track_lyrics WHERE trackId = :trackId")
    fun observeLyrics(trackId: String): Flow<String?>

    @Query("SELECT trackId FROM track_lyrics")
    fun observeTrackIdsWithCustomLyrics(): Flow<List<String>>

    @Query("SELECT * FROM track_lyrics")
    suspend fun getAllLyricsOnce(): List<LyricsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveLyrics(entity: LyricsEntity)

    @Query("DELETE FROM track_lyrics WHERE trackId = :trackId")
    suspend fun deleteLyrics(trackId: String)

    // Permanent Tag Overrides
    @Query("SELECT * FROM track_tags")
    fun observeTagOverrides(): Flow<List<TrackTagOverrideEntity>>

    @Query("SELECT * FROM track_tags WHERE trackId = :trackId")
    suspend fun getTagOverride(trackId: String): TrackTagOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTagOverride(entity: TrackTagOverrideEntity)

    // Saved Videos
    @Query("SELECT * FROM saved_videos ORDER BY addedAt DESC")
    fun observeSavedVideos(): Flow<List<SavedVideoEntity>>

    @Query("SELECT uri FROM saved_videos")
    suspend fun getAllSavedVideoUris(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedVideo(video: SavedVideoEntity)

    @Query("DELETE FROM saved_videos WHERE id = :id")
    suspend fun deleteSavedVideo(id: String)

    // Hidden Tracks
    @Query("SELECT trackId FROM hidden_tracks ORDER BY hiddenAt DESC")
    fun observeHiddenTrackIds(): Flow<List<String>>

    @Query("SELECT trackId FROM hidden_tracks")
    suspend fun getAllHiddenTrackIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun hideTrack(entity: HiddenTrackEntity)

    @Query("DELETE FROM hidden_tracks WHERE trackId = :trackId")
    suspend fun unhideTrack(trackId: String)

    @Query("DELETE FROM hidden_tracks")
    suspend fun clearAllHidden()
}
