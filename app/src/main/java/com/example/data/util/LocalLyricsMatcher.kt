package com.example.data.util

import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class LocalLyricsMatch(
    val file: File,
    val content: String,
    val extension: String,
    val isSynchronized: Boolean
)

/**
 * Intelligent, directory-cached local lyrics file matcher supporting:
 *  - .lrc (highest priority), .srt, .vtt, .ass, .ssa, .ttml, .txt
 *  - Audio directory + Lyrics/ subfolder
 *  - Exact stem match, normalized stem match (strips tags like [Official], (320kbps)),
 *    Artist - Title / Title - Artist, and Title-only fuzzy match.
 *
 * Directory listings are cached per folder with a TTL so switching songs never re-scans folders repeatedly.
 */
object LocalLyricsMatcher {

    private const val DIR_CACHE_TTL_MS = 45_000L
    private const val MAX_LYRICS_FILE_BYTES = 512 * 1024L // 512 KB cap

    private val SUPPORTED_EXTENSIONS = listOf("lrc", "srt", "vtt", "ass", "ssa", "ttml", "txt")
    private val EXT_PRIORITY = mapOf(
        "lrc" to 0,
        "srt" to 1,
        "vtt" to 2,
        "ass" to 3,
        "ssa" to 3,
        "ttml" to 4,
        "txt" to 5
    )

    private val NOISE_TAG_REGEX = Regex(
        """(\[[^\]]*]|\((?:official|lyric|lyrics|audio|video|hd|hq|4k|320\s*kbps|128\s*kbps|mp3|flac|m4a|mv|full\s*song|original|remaster|remastered|feat\.?[^)]*|ft\.?[^)]*)[^)]*\))""",
        RegexOption.IGNORE_CASE
    )
    private val NON_ALNUM_UNICODE_REGEX = Regex("""[^\p{L}\p{M}\p{N}]+""")

    private data class CachedDir(val timestampMs: Long, val files: List<File>)

    private val dirCache = ConcurrentHashMap<String, CachedDir>()

    fun clearCache() = dirCache.clear()

    fun findMatchingLyrics(
        audioFilePath: String,
        folderPath: String,
        title: String,
        artist: String
    ): LocalLyricsMatch? {
        val dirCandidates = buildList {
            if (audioFilePath.isNotBlank()) {
                runCatching { File(audioFilePath).parentFile }.getOrNull()?.let { add(it) }
            }
            if (folderPath.isNotBlank()) {
                add(File(folderPath))
            }
        }.distinctBy { it.absolutePath }

        val allLyricsFiles = mutableListOf<File>()
        for (dir in dirCandidates) {
            allLyricsFiles.addAll(getCachedLyricsFiles(dir))
            // Check Lyrics/ subfolder if present (case-insensitive)
            val subLyrics = File(dir, "Lyrics")
            if (subLyrics.isDirectory) {
                allLyricsFiles.addAll(getCachedLyricsFiles(subLyrics))
            }
            val subLyricsLower = File(dir, "lyrics")
            if (subLyricsLower.isDirectory && subLyricsLower.absolutePath != subLyrics.absolutePath) {
                allLyricsFiles.addAll(getCachedLyricsFiles(subLyricsLower))
            }
        }
        if (allLyricsFiles.isEmpty()) return null

        val stem = audioFilePath.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')
        val bestFile = pickBestCandidate(allLyricsFiles.distinctBy { it.absolutePath }, stem, title, artist)
            ?: return null

        return readLyricsFile(bestFile)
    }

    /**
     * Pure matching helper exposed for JVM unit testing without Android framework dependencies.
     */
    fun pickBestCandidate(
        candidates: List<File>,
        audioStem: String,
        title: String,
        artist: String
    ): File? {
        val cleanStem = audioStem.trim()
        val normStem = normalizeForMatch(cleanStem)
        val normTitle = normalizeForMatch(title)
        val normArtist = normalizeForMatch(artist).takeUnless { it == "unknown artist" || it == "unknown" }.orEmpty()

        val normArtistTitle = if (normArtist.isNotEmpty() && normTitle.isNotEmpty()) "$normArtist $normTitle" else ""
        val normTitleArtist = if (normArtist.isNotEmpty() && normTitle.isNotEmpty()) "$normTitle $normArtist" else ""

        var best: File? = null
        var bestScore = 0
        var bestExtPrio = Int.MAX_VALUE

        for (file in candidates) {
            val ext = file.extension.lowercase(Locale.US)
            val extPrio = EXT_PRIORITY[ext] ?: continue
            val candStem = file.nameWithoutExtension.trim()
            val normCand = normalizeForMatch(candStem)
            if (normCand.isEmpty()) continue

            val score = when {
                cleanStem.isNotEmpty() && candStem.equals(cleanStem, ignoreCase = true) -> 100
                normStem.isNotEmpty() && normCand == normStem -> 92
                normArtistTitle.isNotEmpty() && (normCand == normArtistTitle || normCand == normTitleArtist) -> 85
                normTitle.length >= 2 && normCand == normTitle -> 78
                normStem.length >= 4 && (normCand.contains(normStem) || normStem.contains(normCand)) -> {
                    val ratio = minOf(normCand.length, normStem.length).toDouble() /
                        maxOf(normCand.length, normStem.length).toDouble()
                    if (ratio >= 0.72) 68 else 0
                }
                normTitle.length >= 4 && normCand.contains(normTitle) &&
                    (normArtist.isEmpty() || normCand.contains(normArtist)) -> 64
                else -> 0
            }

            if (score > bestScore || (score == bestScore && score > 0 && extPrio < bestExtPrio)) {
                best = file
                bestScore = score
                bestExtPrio = extPrio
            }
        }
        return best
    }

    fun normalizeForMatch(input: String): String {
        val stripped = input
            .replace(NOISE_TAG_REGEX, " ")
            .replace('_', ' ')
            .replace('-', ' ')
            .replace('.', ' ')
            .lowercase(Locale.US)
        return stripped
            .replace(NON_ALNUM_UNICODE_REGEX, " ")
            .trim()
            .replace(Regex("""\s+"""), " ")
    }

    private fun getCachedLyricsFiles(dir: File): List<File> {
        val key = dir.absolutePath
        val now = System.currentTimeMillis()
        val cached = dirCache[key]
        if (cached != null && now - cached.timestampMs < DIR_CACHE_TTL_MS) {
            return cached.files
        }
        val listed = runCatching {
            if (!dir.exists() || !dir.isDirectory || !dir.canRead()) emptyList()
            else dir.listFiles { f ->
                f.isFile &&
                    f.extension.lowercase(Locale.US) in SUPPORTED_EXTENSIONS &&
                    f.length() in 1L..MAX_LYRICS_FILE_BYTES
            }?.toList().orEmpty()
        }.getOrDefault(emptyList())
        dirCache[key] = CachedDir(now, listed)
        return listed
    }

    private fun readLyricsFile(file: File): LocalLyricsMatch? = runCatching {
        if (!file.exists() || !file.canRead() || file.length() > MAX_LYRICS_FILE_BYTES) return null
        val bytes = file.readBytes()
        val decoded = LrcParser.decodeBytes(bytes).trim()
        if (decoded.isBlank()) return null
        LocalLyricsMatch(
            file = file,
            content = decoded,
            extension = file.extension.lowercase(Locale.US),
            isSynchronized = LrcParser.isSynchronized(decoded)
        )
    }.getOrNull()
}
