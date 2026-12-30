package com.example.data.local

import android.content.Context
import com.example.data.model.Track
import com.example.data.model.VideoItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Fast, schema-independent persistent local library index stored in app-private filesDir.
 *
 * Enables instant cached-first Home Screen rendering on subsequent launches without waiting
 * for MediaStore IPC scanning and without touching the Room schema (preserving all user
 * playlists, favorites, play history, tag overrides, and lyrics).
 */
class LocalLibraryCache(context: Context) {

    data class CachedVideos(
        val videos: List<VideoItem>,
        val folderByVideoId: Map<String, String>
    )

    private val tracksFile = File(context.applicationContext.filesDir, "local_tracks_cache.json")
    private val videosFile = File(context.applicationContext.filesDir, "local_videos_cache.json")

    fun loadTracks(): List<Track> = runCatching {
        if (!tracksFile.exists()) return emptyList()
        val arr = JSONArray(tracksFile.readText(Charsets.UTF_8))
        val out = ArrayList<Track>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
            val title = o.optString("title")
            val artist = o.optString("artist")
            out.add(
                Track(
                    id = id,
                    title = title,
                    titleBn = title,
                    artist = artist,
                    artistBn = artist,
                    album = o.optString("album", "Single"),
                    albumArtist = o.optString("albumArtist", artist),
                    folderName = o.optString("folderName", "Music"),
                    folderPath = o.optString("folderPath", "/Music"),
                    durationMs = o.optLong("durationMs", 0L),
                    uri = o.optString("uri"),
                    artworkUri = o.optString("artworkUri").takeIf { it.isNotBlank() },
                    primaryGlowHex = o.optLong("pHex", 0xFFFA2D55L),
                    secondaryGlowHex = o.optLong("sHex", 0xFF7C5CFFL),
                    isDemo = false,
                    dateAddedSec = o.optLong("dateAddedSec", 0L),
                    genre = o.optString("genre", "Local Audio"),
                    formatLabel = o.optString("formatLabel", "MP3"),
                    filePath = o.optString("filePath")
                )
            )
        }
        out
    }.getOrDefault(emptyList())

    fun saveTracks(tracks: List<Track>) {
        runCatching {
            val arr = JSONArray()
            for (t in tracks) {
                if (t.isDemo) continue
                arr.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("artist", t.artist)
                        put("album", t.album)
                        put("albumArtist", t.albumArtist)
                        put("folderName", t.folderName)
                        put("folderPath", t.folderPath)
                        put("durationMs", t.durationMs)
                        put("uri", t.uri)
                        if (!t.artworkUri.isNullOrBlank()) put("artworkUri", t.artworkUri)
                        put("pHex", t.primaryGlowHex)
                        put("sHex", t.secondaryGlowHex)
                        put("dateAddedSec", t.dateAddedSec)
                        put("genre", t.genre)
                        put("formatLabel", t.formatLabel)
                        put("filePath", t.filePath)
                    }
                )
            }
            writeAtomic(tracksFile, arr.toString())
        }
    }

    fun loadVideos(): CachedVideos = runCatching {
        if (!videosFile.exists()) return CachedVideos(emptyList(), emptyMap())
        val root = JSONObject(videosFile.readText(Charsets.UTF_8))
        val arr = root.optJSONArray("videos") ?: JSONArray()
        val folders = HashMap<String, String>(arr.length())
        val out = ArrayList<VideoItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
            val folder = o.optString("folder", "Videos")
            folders[id] = folder
            out.add(
                VideoItem(
                    id = id,
                    title = o.optString("title"),
                    uri = o.optString("uri"),
                    durationMs = o.optLong("durationMs", 0L),
                    formatLabel = o.optString("formatLabel", "MP4"),
                    resolutionLabel = o.optString("resolutionLabel", ""),
                    thumbnailRes = null,
                    isDemo = false,
                    addedAt = o.optLong("addedAt", 0L)
                )
            )
        }
        CachedVideos(out, folders)
    }.getOrDefault(CachedVideos(emptyList(), emptyMap()))

    fun saveVideos(videos: List<VideoItem>, folderByVideoId: Map<String, String>) {
        runCatching {
            val arr = JSONArray()
            for (v in videos) {
                if (v.isDemo) continue
                arr.put(
                    JSONObject().apply {
                        put("id", v.id)
                        put("title", v.title)
                        put("uri", v.uri)
                        put("durationMs", v.durationMs)
                        put("formatLabel", v.formatLabel)
                        put("resolutionLabel", v.resolutionLabel)
                        put("addedAt", v.addedAt)
                        put("folder", folderByVideoId[v.id] ?: "Videos")
                    }
                )
            }
            val root = JSONObject().put("videos", arr)
            writeAtomic(videosFile, root.toString())
        }
    }

    private fun writeAtomic(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    companion object {
        /**
         * Fast change fingerprint avoiding disk writes & UI recomposition when MediaStore
         * returned the exact same library snapshot.
         */
        fun fingerprintTracks(tracks: List<Track>): Long {
            var h = tracks.size.toLong() * 31L
            for (t in tracks) {
                h = h * 31L + t.id.hashCode()
                h = h * 31L + t.durationMs
                h = h * 31L + t.dateAddedSec
                h = h * 31L + t.title.hashCode()
            }
            return h
        }

        fun fingerprintVideos(videos: List<VideoItem>): Long {
            var h = videos.size.toLong() * 31L
            for (v in videos) {
                h = h * 31L + v.id.hashCode()
                h = h * 31L + v.durationMs
                h = h * 31L + v.addedAt
            }
            return h
        }
    }
}
