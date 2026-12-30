package com.example.data.repository

import android.content.Context
import com.example.data.local.LyricsCacheStore
import com.example.data.model.LrclibCandidate
import com.example.data.model.LyricsSource
import com.example.data.model.ResolvedLyrics
import com.example.data.model.Track
import com.example.data.source.LrclibClient
import com.example.data.util.EmbeddedLyricsKind
import com.example.data.util.EmbeddedLyricsReader
import com.example.data.util.LocalLyricsMatcher
import com.example.data.util.LrcParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections

/**
 * Multi-source, cached, non-blocking lyrics resolution engine.
 * Priority:
 *  1. In-memory LRU cache (invalidated when custom lyrics are edited/saved)
 *  2. User-saved Room custom lyrics (LyricsSource.CUSTOM)
 *  3. Embedded tags: ID3v2 SYLT/USLT/ULT, FLAC/OGG/OPUS Vorbis Comments, MP4 ©lyr
 *  4. Adjacent local files: .lrc > .srt/.vtt/.ass/.ssa/.ttml > .txt (directory-cached)
 *  5. Built-in demo lyrics (LyricsSource.DEMO)
 *  6. Cached online LRCLIB lyrics (LyricsSource.ONLINE_LRCLIB)
 *  7. Optional automatic online LRCLIB lookup (strict metadata verification, cached locally)
 */
class LyricsResolver(
    private val context: Context,
    private val onlineCache: LyricsCacheStore = LyricsCacheStore(context)
) {
    private val memoryCache: MutableMap<String, ResolvedLyrics> =
        Collections.synchronizedMap(object : LinkedHashMap<String, ResolvedLyrics>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ResolvedLyrics>?): Boolean =
                size > 128
        })

    fun invalidateTrack(trackId: String) {
        memoryCache.remove(trackId)
    }

    fun clearAllCaches() {
        memoryCache.clear()
        LocalLyricsMatcher.clearCache()
    }

    suspend fun resolveLocalFirst(
        track: Track,
        customLrcFromDb: String?
    ): ResolvedLyrics = withContext(Dispatchers.IO) {
        // 1. Custom Room lyrics always win immediately
        if (!customLrcFromDb.isNullOrBlank()) {
            val parsed = LrcParser.parseWithMeta(customLrcFromDb)
            val resolved = ResolvedLyrics(
                lines = parsed.lines,
                rawText = customLrcFromDb,
                isSynchronized = parsed.isSynchronized,
                source = LyricsSource.CUSTOM
            )
            memoryCache[track.id] = resolved
            return@withContext resolved
        }

        // 2. Fast in-memory LRU hit (only if non-custom)
        memoryCache[track.id]?.let { cached ->
            if (cached.source != LyricsSource.CUSTOM) return@withContext cached
        }

        // 3. Built-in demo lyrics
        if (track.isDemo && track.defaultLyricsLrc.isNotBlank()) {
            val parsed = LrcParser.parseWithMeta(track.defaultLyricsLrc)
            val resolved = ResolvedLyrics(
                lines = parsed.lines,
                rawText = track.defaultLyricsLrc,
                isSynchronized = parsed.isSynchronized,
                source = LyricsSource.DEMO
            )
            memoryCache[track.id] = resolved
            return@withContext resolved
        }

        // 4. Embedded metadata tags (ID3v2 SYLT/USLT/ULT, FLAC/OGG/OPUS Vorbis, MP4 ©lyr)
        EmbeddedLyricsReader.readFromUri(context, track.uri, track.filePath)?.let { emb ->
            val parsed = LrcParser.parseWithMeta(emb.text)
            if (parsed.lines.isNotEmpty()) {
                val src = when (emb.kind) {
                    EmbeddedLyricsKind.SYLT -> LyricsSource.EMBEDDED_SYLT
                    EmbeddedLyricsKind.USLT -> LyricsSource.EMBEDDED_USLT
                    EmbeddedLyricsKind.VORBIS_COMMENT, EmbeddedLyricsKind.MP4_LYRICS -> LyricsSource.EMBEDDED_TAG
                }
                val resolved = ResolvedLyrics(
                    lines = parsed.lines,
                    rawText = emb.text,
                    isSynchronized = emb.isSynchronized || parsed.isSynchronized,
                    source = src
                )
                memoryCache[track.id] = resolved
                return@withContext resolved
            }
        }

        // 5. Local external lyrics files (.lrc, .srt, .vtt, .ass, .ssa, .ttml, .txt)
        LocalLyricsMatcher.findMatchingLyrics(
            audioFilePath = track.filePath,
            folderPath = track.folderPath,
            title = track.title,
            artist = track.artist
        )?.let { local ->
            val parsed = LrcParser.parseWithMeta(local.content)
            if (parsed.lines.isNotEmpty()) {
                val src = when (local.extension) {
                    "lrc" -> LyricsSource.LOCAL_LRC
                    "txt" -> LyricsSource.LOCAL_TXT
                    else -> LyricsSource.LOCAL_SUBTITLE
                }
                val resolved = ResolvedLyrics(
                    lines = parsed.lines,
                    rawText = local.content,
                    isSynchronized = local.isSynchronized || parsed.isSynchronized,
                    source = src
                )
                memoryCache[track.id] = resolved
                return@withContext resolved
            }
        }

        // 6. Cached online LRCLIB lyrics (works offline!)
        onlineCache.get(track.id)?.let { cachedOnline ->
            if (!cachedOnline.isMiss && cachedOnline.content.isNotBlank()) {
                val parsed = LrcParser.parseWithMeta(cachedOnline.content)
                if (parsed.lines.isNotEmpty()) {
                    val resolved = ResolvedLyrics(
                        lines = parsed.lines,
                        rawText = cachedOnline.content,
                        isSynchronized = cachedOnline.isSynchronized || parsed.isSynchronized,
                        source = LyricsSource.ONLINE_LRCLIB
                    )
                    memoryCache[track.id] = resolved
                    return@withContext resolved
                }
            }
        }

        ResolvedLyrics()
    }

    /**
     * Optional background LRCLIB fetch when offline sources found nothing.
     * Skips demo tracks, offline devices, and recently missed tracks (24h TTL).
     */
    suspend fun tryFetchOnlineIfMissing(track: Track): ResolvedLyrics? = withContext(Dispatchers.IO) {
        if (track.isDemo) return@withContext null
        val cached = onlineCache.get(track.id)
        if (cached != null) {
            if (cached.isMiss || cached.content.isBlank()) return@withContext null
            val parsed = LrcParser.parseWithMeta(cached.content)
            if (parsed.lines.isNotEmpty()) {
                return@withContext ResolvedLyrics(
                    lines = parsed.lines,
                    rawText = cached.content,
                    isSynchronized = cached.isSynchronized || parsed.isSynchronized,
                    source = LyricsSource.ONLINE_LRCLIB
                )
            }
        }
        if (!LrclibClient.isNetworkAvailable(context)) return@withContext null

        val match = LrclibClient.fetchBestAutomaticMatch(
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = track.durationMs
        )
        if (match == null || match.bestContent.isBlank()) {
            onlineCache.putMiss(track.id)
            return@withContext null
        }

        val content = match.bestContent
        val parsed = LrcParser.parseWithMeta(content)
        if (parsed.lines.isEmpty()) {
            onlineCache.putMiss(track.id)
            return@withContext null
        }
        onlineCache.putFound(track.id, content, match.isSynchronized || parsed.isSynchronized)
        val resolved = ResolvedLyrics(
            lines = parsed.lines,
            rawText = content,
            isSynchronized = match.isSynchronized || parsed.isSynchronized,
            source = LyricsSource.ONLINE_LRCLIB
        )
        memoryCache[track.id] = resolved
        resolved
    }

    suspend fun searchOnlineManual(
        query: String,
        targetTrack: Track
    ): List<LrclibCandidate> = withContext(Dispatchers.IO) {
        if (!LrclibClient.isNetworkAvailable(context)) return@withContext emptyList()
        LrclibClient.search(
            query = query,
            targetTitle = targetTrack.title,
            targetArtist = targetTrack.artist,
            targetDurationMs = targetTrack.durationMs
        )
    }

    fun isNetworkAvailable(): Boolean = LrclibClient.isNetworkAvailable(context)

    fun getCachedOnlineFoundTrackIds(): Set<String> = onlineCache.getFoundTrackIds()

    /**
     * Lightweight background check for local lyrics badge indexing.
     * Checks directory-cached sidecar files first (zero audio I/O), then bounded header-only embedded tags.
     */
    suspend fun hasLocalEmbeddedOrSidecarLyrics(track: Track): Boolean = withContext(Dispatchers.IO) {
        if (track.isDemo) return@withContext track.defaultLyricsLrc.isNotBlank()
        // Check in-memory LRU cache first
        memoryCache[track.id]?.let { cached ->
            if (cached.source != LyricsSource.CUSTOM && cached.source != LyricsSource.ONLINE_LRCLIB) {
                if (cached.lines.isNotEmpty()) return@withContext true
            }
        }
        // 1. Fast directory-cached local sidecar match (.lrc, .srt, .vtt, .ass, .ssa, .ttml, .txt)
        val hasSidecar = runCatching {
            LocalLyricsMatcher.findMatchingLyrics(
                audioFilePath = track.filePath,
                folderPath = track.folderPath,
                title = track.title,
                artist = track.artist
            ) != null
        }.getOrDefault(false)
        if (hasSidecar) return@withContext true

        // 2. Bounded header-only embedded tag check (ID3v2 SYLT/USLT/ULT, FLAC/OGG/OPUS, MP4 ©lyr)
        runCatching {
            EmbeddedLyricsReader.readFromUri(context, track.uri, track.filePath)?.text?.isNotBlank() == true
        }.getOrDefault(false)
    }

    fun cacheManualOnlineSelection(trackId: String, content: String, isSynchronized: Boolean) {
        onlineCache.putFound(trackId, content, isSynchronized)
        memoryCache.remove(trackId)
    }
}
