package com.example.data.util

import com.example.data.model.AlbumGroup
import com.example.data.model.ArtistGroup
import com.example.data.model.FolderGroup
import com.example.data.model.GroupSortOption
import com.example.data.model.SortOption
import com.example.data.model.Track

object TimeFormat {
    fun formatDuration(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%d:%02d".format(minutes, seconds)
        }
    }

    fun formatPlaytime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }

    fun formatCountdown(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = (safe + 999L) / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%02d:%02d".format(minutes, seconds)
    }
}

object LibraryGrouper {
    fun groupAlbums(
        tracks: List<Track>,
        sortOption: GroupSortOption = GroupSortOption.A_TO_Z,
        ascending: Boolean = true,
        playCounts: Map<String, Int> = emptyMap()
    ): List<AlbumGroup> {
        val groups = tracks.groupBy { it.album.ifBlank { "Unknown Album" } }
            .map { (album, group) ->
                val lead = group.first()
                AlbumGroup(
                    name = album,
                    artist = lead.artist,
                    tracks = group,
                    artworkUri = group.firstOrNull { it.artworkUri != null }?.artworkUri,
                    artworkRes = group.firstOrNull { it.artworkRes != null }?.artworkRes,
                    primaryGlowHex = lead.primaryGlowHex,
                    secondaryGlowHex = lead.secondaryGlowHex
                )
            }
        val sorted = when (sortOption) {
            GroupSortOption.NEWEST -> groups.sortedByDescending { g -> g.tracks.maxOfOrNull { it.dateAddedSec } ?: 0L }
            GroupSortOption.MOST_PLAYED -> groups.sortedByDescending { g -> g.tracks.sumOf { playCounts[it.id] ?: 0 } }
            GroupSortOption.A_TO_Z -> groups.sortedBy { it.name.lowercase() }
            GroupSortOption.MOST_COUNT -> groups.sortedByDescending { it.tracks.size }
        }
        return if (ascending) sorted else sorted.reversed()
    }

    fun groupArtists(
        tracks: List<Track>,
        sortOption: GroupSortOption = GroupSortOption.A_TO_Z,
        ascending: Boolean = true,
        playCounts: Map<String, Int> = emptyMap()
    ): List<ArtistGroup> {
        val groups = tracks.groupBy { it.artist.ifBlank { "Unknown Artist" } }
            .map { (artist, group) ->
                val lead = group.first()
                ArtistGroup(
                    name = artist,
                    nameBn = lead.artistBn,
                    tracks = group,
                    albumCount = group.map { it.album }.distinct().size,
                    artworkUri = group.firstOrNull { it.artworkUri != null }?.artworkUri,
                    artworkRes = group.firstOrNull { it.artworkRes != null }?.artworkRes,
                    primaryGlowHex = lead.primaryGlowHex
                )
            }
        val sorted = when (sortOption) {
            GroupSortOption.NEWEST -> groups.sortedByDescending { g -> g.tracks.maxOfOrNull { it.dateAddedSec } ?: 0L }
            GroupSortOption.MOST_PLAYED -> groups.sortedByDescending { g -> g.tracks.sumOf { playCounts[it.id] ?: 0 } }
            GroupSortOption.A_TO_Z -> groups.sortedBy { it.name.lowercase() }
            GroupSortOption.MOST_COUNT -> groups.sortedByDescending { it.tracks.size }
        }
        return if (ascending) sorted else sorted.reversed()
    }

    fun groupFolders(tracks: List<Track>): List<FolderGroup> =
        tracks.groupBy { it.folderPath.ifBlank { "/Music" } }
            .map { (path, group) ->
                FolderGroup(
                    name = group.first().folderName.ifBlank { path.substringAfterLast('/') },
                    path = path,
                    tracks = group
                )
            }
            .sortedBy { it.name.lowercase() }

    fun sortTracks(tracks: List<Track>, sortOption: SortOption): List<Track> = when (sortOption) {
        SortOption.TITLE -> tracks.sortedBy { it.title.lowercase() }
        SortOption.ARTIST -> tracks.sortedBy { it.artist.lowercase() }
        SortOption.DURATION -> tracks.sortedByDescending { it.durationMs }
        SortOption.RECENT -> tracks.sortedByDescending { it.dateAddedSec }
    }

    fun filterTracks(tracks: List<Track>, query: String): List<Track> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return tracks
        return tracks.filter {
            it.title.lowercase().contains(q) ||
                it.titleBn.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.artistBn.lowercase().contains(q) ||
                it.album.lowercase().contains(q) ||
                it.folderName.lowercase().contains(q) ||
                it.genre.lowercase().contains(q)
        }
    }
}
