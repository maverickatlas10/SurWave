package com.example.data.util

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import com.example.data.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Lightweight, memory-bounded LRU thumbnail loader for local videos with zero extra dependencies.
 * Uses MediaStore's hardware-accelerated loadThumbnail() on Android 10+ and MediaMetadataRetriever
 * as a clean fallback on Android 7–9.
 */
object VideoThumbnailLoader {

    private const val TARGET_WIDTH = 480
    private const val TARGET_HEIGHT = 270
    private const val MAX_CONCURRENT_DECODES = 3

    private val decodeSemaphore = Semaphore(MAX_CONCURRENT_DECODES)

    private val cacheBytes: Int = run {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        (maxKb / 12).coerceIn(8 * 1024, 32 * 1024)
    }

    private val memoryCache = object : LruCache<String, Bitmap>(cacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun getCached(uriString: String): Bitmap? = memoryCache.get(cacheKey(uriString))

    private fun cacheKey(uriString: String): String = "$uriString@${TARGET_WIDTH}x$TARGET_HEIGHT"

    suspend fun load(context: Context, uriString: String): Bitmap? {
        if (uriString.isBlank() || uriString.startsWith("android.resource://")) return null
        val key = cacheKey(uriString)
        memoryCache.get(key)?.let { return it }

        return decodeSemaphore.withPermit {
            memoryCache.get(key)?.let { return@withPermit it }
            val appCtx = context.applicationContext
            val bitmap = withContext(Dispatchers.IO) {
                val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null
                decodeThumbnail(appCtx, uri)
            }
            if (bitmap != null && !bitmap.isRecycled) {
                memoryCache.put(key, bitmap)
            }
            bitmap
        }
    }

    private fun decodeThumbnail(context: Context, uri: Uri): Bitmap? {
        // Fast path on Android 10+ (hardware-cached MediaStore thumbnail)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val nativeThumb = runCatching {
                context.contentResolver.loadThumbnail(uri, Size(TARGET_WIDTH, TARGET_HEIGHT), null)
            }.getOrNull()
            if (nativeThumb != null) return nativeThumb
        }

        // Fallback via MediaMetadataRetriever (handles SAF document URIs and API 24–28)
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val rawFrame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    1_000_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    TARGET_WIDTH,
                    TARGET_HEIGHT
                )
            } else {
                retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } ?: retriever.frameAtTime
            rawFrame?.let { scaleDownIfNeeded(it) }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scaleDownIfNeeded(src: Bitmap): Bitmap {
        if (src.width <= TARGET_WIDTH * 2 && src.height <= TARGET_HEIGHT * 2) return src
        val ratio = minOf(
            TARGET_WIDTH.toFloat() / src.width.coerceAtLeast(1),
            TARGET_HEIGHT.toFloat() / src.height.coerceAtLeast(1)
        ).coerceAtMost(1f)
        val dstW = (src.width * ratio).toInt().coerceAtLeast(1)
        val dstH = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, dstW, dstH, true).also {
            if (it !== src) src.recycle()
        }
    }
}

/**
 * Pure helper models and functions for video folder grouping, metadata formatting,
 * and fast-scroll fraction mapping (unit-test friendly).
 */
data class VideoFolderSummary(
    val name: String,
    val count: Int,
    val previewVideo: VideoItem
)

object VideoLibraryHelpers {
    fun formatVideoMetaLine(resolutionLabel: String, durationText: String): String {
        val cleanRes = resolutionLabel.trim().takeIf { it.isNotBlank() && !it.equals("HD", ignoreCase = true) }
        val cleanDur = durationText.trim().takeIf { it.isNotBlank() && it != "0:00" }
        return when {
            cleanRes != null && cleanDur != null -> "$cleanRes | $cleanDur"
            cleanRes != null -> cleanRes
            cleanDur != null -> cleanDur
            else -> resolutionLabel.trim().ifBlank { "0:00" }
        }
    }

    fun inferFolderNameFromUri(uriString: String): String {
        val decoded = runCatching { Uri.decode(uriString) }.getOrDefault(uriString)
        val pathPart = decoded.substringAfterLast(':', decoded)
        val parent = pathPart.substringBeforeLast('/', "").substringAfterLast('/')
        return parent.takeIf { it.isNotBlank() && it.length <= 42 } ?: "Imported"
    }

    fun buildFolderSummaries(
        videos: List<VideoItem>,
        folderByVideoId: Map<String, String>
    ): List<VideoFolderSummary> {
        if (videos.isEmpty()) return emptyList()
        return videos.groupBy { video ->
            folderByVideoId[video.id]
                ?: if (video.isDemo) "Demo" else inferFolderNameFromUri(video.uri)
        }.entries
            .map { (name, items) ->
                VideoFolderSummary(
                    name = name,
                    count = items.size,
                    previewVideo = items.first()
                )
            }
            .sortedWith(compareByDescending<VideoFolderSummary> { it.count }.thenBy { it.name.lowercase() })
    }

    fun filterVideosByFolder(
        videos: List<VideoItem>,
        folderName: String?,
        folderByVideoId: Map<String, String>
    ): List<VideoItem> {
        if (folderName.isNullOrBlank()) return videos
        return videos.filter { video ->
            val resolved = folderByVideoId[video.id]
                ?: if (video.isDemo) "Demo" else inferFolderNameFromUri(video.uri)
            resolved == folderName
        }
    }

    fun fastScrollFractionToGridIndex(
        fraction: Float,
        totalItems: Int,
        headerOffset: Int = 1
    ): Int {
        if (totalItems <= 0) return 0
        val clamped = fraction.coerceIn(0f, 1f)
        return (headerOffset + (clamped * (totalItems - 1)).toInt())
            .coerceIn(0, (totalItems - 1 + headerOffset).coerceAtLeast(0))
    }
}
