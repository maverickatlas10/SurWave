package com.example.data.source

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.data.model.Track
import com.example.data.model.VideoItem
import java.io.File

enum class VideoPermissionState {
    NONE,
    LIMITED,
    FULL
}

data class VideoScanResult(
    val videos: List<VideoItem>,
    val folderByVideoId: Map<String, String>
)

class MediaStoreAudioScanner(private val context: Context) {

    companion object {
        fun resolveVideoPermissionState(
            sdkInt: Int,
            hasReadMediaVideo: Boolean,
            hasVisualUserSelected: Boolean,
            hasLegacyStorage: Boolean
        ): VideoPermissionState = when {
            sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> when {
                hasReadMediaVideo -> VideoPermissionState.FULL
                hasVisualUserSelected -> VideoPermissionState.LIMITED
                else -> VideoPermissionState.NONE
            }
            sdkInt >= Build.VERSION_CODES.TIRAMISU -> {
                if (hasReadMediaVideo) VideoPermissionState.FULL else VideoPermissionState.NONE
            }
            else -> {
                if (hasLegacyStorage) VideoPermissionState.FULL else VideoPermissionState.NONE
            }
        }

        fun computeVideoResolutionLabel(width: Int, height: Int): String {
            val shortSide = when {
                width > 0 && height > 0 -> minOf(width, height)
                width > 0 -> width
                height > 0 -> height
                else -> 0
            }
            return when {
                shortSide >= 2160 -> "4K"
                shortSide >= 1440 -> "2K"
                shortSide >= 1080 -> "1080P"
                shortSide >= 720 -> "720P"
                shortSide >= 480 -> "480P"
                shortSide >= 360 -> "360P"
                shortSide > 0 -> "${shortSide}P"
                else -> ""
            }
        }
    }

    private val supportedExtensions = setOf(
        "mp3", "mid", "midi", "wav", "flac", "ac3", "aac", "m4a",
        "ogg", "opus", "wma", "amr", "aiff", "aif", "mka", "3ga", "mp4a", "acc"
    )

    fun requiredAudioPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun requiredVideoPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun requiredVideoPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_VIDEO
        )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            requiredAudioPermission()
        ) == PackageManager.PERMISSION_GRANTED

    fun getVideoPermissionState(): VideoPermissionState {
        val hasFull = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_VIDEO
            ) == PackageManager.PERMISSION_GRANTED
        } else false

        val hasLimited = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
        } else false

        val hasLegacy = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        } else false

        return resolveVideoPermissionState(
            sdkInt = Build.VERSION.SDK_INT,
            hasReadMediaVideo = hasFull,
            hasVisualUserSelected = hasLimited,
            hasLegacyStorage = hasLegacy
        )
    }

    fun hasVideoPermission(): Boolean = getVideoPermissionState() != VideoPermissionState.NONE

    fun scanDeviceAudio(
        firstBatchSize: Int = 24,
        onFirstBatch: ((List<Track>) -> Unit)? = null
    ): List<Track> {
        if (!hasAudioPermission()) return emptyList()

        val tracks = ArrayList<Track>(128)
        var emittedFirstBatch = false
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.IS_MUSIC
        )

        // Include all audio formats (MP3, MIDI, WAV, FLAC, AC3, AAC, M4A, OGG, OPUS, etc.)
        val selection = "${MediaStore.Audio.Media.DURATION} >= 3000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        val albumArtBase = Uri.parse("content://media/external/audio/albumart")

        val palettePairs = listOf(
            0xFFFA2D55L to 0xFF7C5CFFL,
            0xFF00D4B4L to 0xFF3B82F6L,
            0xFFF2A93BL to 0xFFEF4444L,
            0xFF8B5CF6L to 0xFFEC4899L,
            0xFF14B8A6L to 0xFF6366F1L
        )

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val isMusicCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_MUSIC)

                while (cursor.moveToNext()) {
                    val filePath = cursor.getString(dataCol).orEmpty()
                    val ext = filePath.substringAfterLast('.', "").lowercase()
                    val mime = cursor.getString(mimeCol).orEmpty().lowercase()
                    val isMusic = cursor.getInt(isMusicCol) != 0

                    if (!isMusic && ext !in supportedExtensions && !mime.startsWith("audio/")) {
                        continue
                    }

                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: filePath.substringAfterLast('/').substringBeforeLast('.').ifBlank { continue }
                    val rawArtist = cursor.getString(artistCol).orEmpty()
                    val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist
                    val rawAlbum = cursor.getString(albumCol).orEmpty()
                    val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") "Single" else rawAlbum
                    val albumId = cursor.getLong(albumIdCol)
                    val duration = cursor.getLong(durationCol)
                    val slashIdx = filePath.lastIndexOf('/')
                    val folderPath = if (slashIdx > 0) filePath.substring(0, slashIdx) else "/Music"
                    val folderName = folderPath.substringAfterLast('/').ifBlank { "Music" }
                    val dateAdded = cursor.getLong(dateCol)

                    val formatLabel = when {
                        ext.isNotBlank() && ext.length <= 5 -> ext.uppercase()
                        mime.contains("flac") -> "FLAC"
                        mime.contains("midi") -> "MIDI"
                        mime.contains("wav") || mime.contains("x-wav") -> "WAV"
                        mime.contains("ac3") -> "AC3"
                        mime.contains("aac") -> "AAC"
                        mime.contains("mp4") || mime.contains("m4a") -> "M4A"
                        mime.contains("ogg") || mime.contains("opus") -> "OGG"
                        else -> "MP3"
                    }

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val artUri = ContentUris.withAppendedId(albumArtBase, albumId).toString()
                    val pair = palettePairs[(id.toInt() and Int.MAX_VALUE) % palettePairs.size]

                    tracks.add(
                        Track(
                            id = "local_$id",
                            title = title,
                            titleBn = title,
                            artist = artist,
                            artistBn = artist,
                            album = album,
                            albumArtist = artist,
                            folderName = folderName,
                            folderPath = folderPath,
                            durationMs = duration,
                            uri = contentUri.toString(),
                            artworkUri = artUri,
                            primaryGlowHex = pair.first,
                            secondaryGlowHex = pair.second,
                            isDemo = false,
                            dateAddedSec = dateAdded,
                            genre = "Local Audio",
                            formatLabel = formatLabel,
                            filePath = filePath
                        )
                    )
                    if (!emittedFirstBatch && onFirstBatch != null && tracks.size == firstBatchSize) {
                        emittedFirstBatch = true
                        onFirstBatch(tracks.toList())
                    }
                }
            }
        }
        return tracks
    }

    /**
     * Automatically scans ALL accessible device video folders via MediaStore once video permission
     * is granted (FULL on READ_MEDIA_VIDEO / legacy storage, or LIMITED selected items on Android 14+).
     */
    fun scanDeviceVideos(): List<VideoItem> = scanDeviceVideosWithFolders().videos

    fun scanDeviceVideosWithFolders(): VideoScanResult {
        if (!hasVideoPermission()) return VideoScanResult(emptyList(), emptyMap())

        val videos = mutableListOf<VideoItem>()
        val folderById = mutableMapOf<String, String>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projectionList = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Video.Media.RELATIVE_PATH)
        }
        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                collection,
                projectionList.toTypedArray(),
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol).orEmpty()
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.').ifBlank { "Video" }
                    val duration = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val mime = cursor.getString(mimeCol).orEmpty().lowercase()
                    val formatLabel = com.example.playback.SurWaveVideoPlayerFactory.resolveFormatLabel(displayName, mime)
                    val width = cursor.getInt(widthCol)
                    val height = cursor.getInt(heightCol)
                    val resolutionLabel = computeVideoResolutionLabel(width, height)
                    val bucketName = if (bucketCol >= 0) cursor.getString(bucketCol).orEmpty().trim() else ""
                    val relFolder = if (relPathCol >= 0) {
                        cursor.getString(relPathCol).orEmpty().trim('/').substringAfterLast('/')
                    } else ""
                    val folderName = bucketName.ifBlank { relFolder }.ifBlank { "Videos" }
                    val dateAdded = cursor.getLong(dateCol).coerceAtLeast(0L) * 1000L
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val videoId = "local_vid_$id"
                    folderById[videoId] = folderName
                    videos.add(
                        VideoItem(
                            id = videoId,
                            title = title,
                            uri = contentUri.toString(),
                            durationMs = duration,
                            formatLabel = formatLabel,
                            resolutionLabel = resolutionLabel,
                            thumbnailRes = null,
                            isDemo = false,
                            addedAt = if (dateAdded > 0L) dateAdded else System.currentTimeMillis()
                        )
                    )
                }
            }
        }
        return VideoScanResult(videos, folderById)
    }
}
