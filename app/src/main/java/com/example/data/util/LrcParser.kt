package com.example.data.util

import com.example.data.model.LyricLine
import java.nio.charset.Charset

/**
 * Universal lyric parser supporting:
 * - Standard & Enhanced LRC (multiple timestamps per line, [offset:+/-ms], <mm:ss.xx> stripping)
 * - SRT (SubRip)
 * - WebVTT (.vtt)
 * - ASS / SSA (.ass / .ssa Dialogue lines)
 * - TTML / XML (<p begin=".." ...>)
 * - Plain text (.txt fallback)
 */
data class ParsedLyrics(
    val lines: List<LyricLine>,
    val isSynchronized: Boolean
)

object LrcParser {
    private val multiStampRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]""")
    private val offsetRegex = Regex("""\[offset:\s*([+-]?\d+)\s*\]""", RegexOption.IGNORE_CASE)
    private val wordTagRegex = Regex("""<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>""")
    private val srtTimeRegex = Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->""")
    private val vttShortTimeRegex = Regex("""(\d{1,2}):(\d{2})[.,](\d{1,3})\s*-->""")
    private val assDialogueRegex = Regex(
        """^Dialogue:\s*\d+,\s*(\d+):(\d{2}):(\d{2})[.:](\d{1,3}),[^,]*,[^,]*,[^,]*,[^,]*,[^,]*,[^,]*,[^,]*,(.*)$""",
        RegexOption.IGNORE_CASE
    )
    private val ttmlLineRegex = Regex(
        """<p[^>]*begin="(\d{1,2}):(\d{2}):(\d{2})(?:[.,](\d{1,3}))?"[^>]*>(.*?)</p>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val htmlTagRegex = Regex("""<[^>]+>|\{[^\}]*\}""")
    private val brTagRegex = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)

    fun decodeBytes(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        return when {
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> {
                val utf8 = String(bytes, Charsets.UTF_8)
                // Fallback if invalid UTF-8 replacement characters dominate (e.g. legacy Windows-1252 / Latin-1)
                val badCount = utf8.count { it == '\uFFFD' }
                if (badCount > 2 && badCount * 10 > utf8.length) {
                    String(bytes, Charset.forName("ISO-8859-1"))
                } else utf8
            }
        }
    }

    fun isSynchronized(raw: String): Boolean {
        val cleaned = raw.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return false
        if (cleaned.contains("<p ", ignoreCase = true) && cleaned.contains("begin=", ignoreCase = true)) {
            if (ttmlLineRegex.containsMatchIn(cleaned)) return true
        }
        if (cleaned.contains("Dialogue:", ignoreCase = true) &&
            cleaned.lineSequence().any { assDialogueRegex.containsMatchIn(it.trim()) }
        ) return true
        if (cleaned.contains("-->") &&
            (srtTimeRegex.containsMatchIn(cleaned) || vttShortTimeRegex.containsMatchIn(cleaned))
        ) return true
        return multiStampRegex.containsMatchIn(cleaned)
    }

    fun parseWithMeta(raw: String): ParsedLyrics {
        val cleaned = raw.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return ParsedLyrics(emptyList(), false)
        val synced = isSynchronized(cleaned)
        return ParsedLyrics(lines = parse(cleaned), isSynchronized = synced)
    }

    fun parse(raw: String): List<LyricLine> {
        val cleaned = raw.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return emptyList()

        // 1. TTML / XML
        if (cleaned.contains("<p ", ignoreCase = true) && cleaned.contains("begin=", ignoreCase = true)) {
            val ttmlLines = parseTtml(cleaned)
            if (ttmlLines.isNotEmpty()) return ttmlLines
        }

        // 2. ASS / SSA
        if (cleaned.contains("Dialogue:", ignoreCase = true)) {
            val assLines = parseAss(cleaned)
            if (assLines.isNotEmpty()) return assLines
        }

        // 3. SRT / WebVTT
        if (cleaned.contains("-->")) {
            val subLines = parseSrtOrVtt(cleaned)
            if (subLines.isNotEmpty()) return subLines
        }

        // 4. LRC / Enhanced LRC / Plain Text fallback
        return parseLrcOrPlain(cleaned)
    }

    private fun parseLrcOrPlain(raw: String): List<LyricLine> {
        val parsed = mutableListOf<LyricLine>()
        var untimedIndex = 0L
        var offsetMs = 0L

        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            offsetRegex.find(trimmed)?.let { om ->
                offsetMs = om.groupValues[1].toLongOrNull() ?: 0L
                return@forEach
            }

            val stamps = multiStampRegex.findAll(trimmed).toList()
            if (stamps.isNotEmpty()) {
                val lastEnd = stamps.last().range.last + 1
                val rawText = if (lastEnd <= trimmed.length) trimmed.substring(lastEnd) else ""
                val text = rawText.replace(wordTagRegex, "").trim()
                if (text.isNotEmpty()) {
                    stamps.forEach { m ->
                        val min = m.groupValues[1].toLongOrNull() ?: 0L
                        val sec = m.groupValues[2].toLongOrNull() ?: 0L
                        val ms = parseFractionMs(m.groupValues[3])
                        val time = (min * 60_000L + sec * 1_000L + ms + offsetMs).coerceAtLeast(0L)
                        parsed.add(LyricLine(timeMs = time, text = text))
                    }
                }
            } else if (!trimmed.startsWith("[")) {
                // Plain text fallback: space lines cleanly every 3.5 seconds
                parsed.add(LyricLine(timeMs = untimedIndex * 3_500L, text = trimmed))
                untimedIndex++
            }
        }
        return parsed.sortedBy { it.timeMs }
    }

    private fun parseSrtOrVtt(raw: String): List<LyricLine> {
        val lines = raw.replace("\r\n", "\n").replace("\r", "\n").split("\n")
        val result = mutableListOf<LyricLine>()
        var i = 0
        while (i < lines.size) {
            val l = lines[i].trim()
            val fullMatch = srtTimeRegex.find(l)
            val shortMatch = if (fullMatch == null) vttShortTimeRegex.find(l) else null
            val timeMs = when {
                fullMatch != null -> {
                    val h = fullMatch.groupValues[1].toLongOrNull() ?: 0L
                    val m = fullMatch.groupValues[2].toLongOrNull() ?: 0L
                    val s = fullMatch.groupValues[3].toLongOrNull() ?: 0L
                    val ms = parseFractionMs(fullMatch.groupValues[4])
                    h * 3_600_000L + m * 60_000L + s * 1_000L + ms
                }
                shortMatch != null -> {
                    val m = shortMatch.groupValues[1].toLongOrNull() ?: 0L
                    val s = shortMatch.groupValues[2].toLongOrNull() ?: 0L
                    val ms = parseFractionMs(shortMatch.groupValues[3])
                    m * 60_000L + s * 1_000L + ms
                }
                else -> null
            }

            if (timeMs != null) {
                i++
                val textParts = mutableListOf<String>()
                while (i < lines.size && lines[i].isNotBlank()) {
                    val clean = lines[i].replace(htmlTagRegex, "").trim()
                    if (clean.isNotEmpty()) textParts.add(clean)
                    i++
                }
                if (textParts.isNotEmpty()) {
                    result.add(LyricLine(timeMs = timeMs, text = textParts.joinToString(" ")))
                }
            }
            i++
        }
        return result.sortedBy { it.timeMs }
    }

    private fun parseAss(raw: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        raw.lineSequence().forEach { line ->
            val m = assDialogueRegex.find(line.trim()) ?: return@forEach
            val h = m.groupValues[1].toLongOrNull() ?: 0L
            val min = m.groupValues[2].toLongOrNull() ?: 0L
            val sec = m.groupValues[3].toLongOrNull() ?: 0L
            val ms = parseFractionMs(m.groupValues[4])
            val text = m.groupValues[5]
                .replace("\\N", " ")
                .replace("\\n", " ")
                .replace(htmlTagRegex, "")
                .trim()
            if (text.isNotEmpty()) {
                result.add(LyricLine(timeMs = h * 3_600_000L + min * 60_000L + sec * 1_000L + ms, text = text))
            }
        }
        return result.sortedBy { it.timeMs }
    }

    private fun parseTtml(raw: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        ttmlLineRegex.findAll(raw).forEach { m ->
            val h = m.groupValues[1].toLongOrNull() ?: 0L
            val min = m.groupValues[2].toLongOrNull() ?: 0L
            val sec = m.groupValues[3].toLongOrNull() ?: 0L
            val ms = parseFractionMs(m.groupValues[4])
            val text = m.groupValues[5]
                .replace(brTagRegex, " ")
                .replace(htmlTagRegex, "")
                .trim()
            if (text.isNotEmpty()) {
                result.add(LyricLine(timeMs = h * 3_600_000L + min * 60_000L + sec * 1_000L + ms, text = text))
            }
        }
        return result.sortedBy { it.timeMs }
    }

    private fun parseFractionMs(fracRaw: String): Long = when (fracRaw.length) {
        1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
        2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
        3 -> fracRaw.toLongOrNull() ?: 0L
        else -> 0L
    }

    fun toStandardLrc(lines: List<LyricLine>): String =
        lines.joinToString("\n") { "[${formatTimestamp(it.timeMs)}]${it.text}" }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var lo = 0
        var hi = lines.lastIndex
        var ans = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (positionMs >= lines[mid].timeMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    fun formatTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSec = safe / 1000L
        val min = totalSec / 60L
        val sec = totalSec % 60L
        val hundredths = (safe % 1000L) / 10L
        return "%02d:%02d.%02d".format(min, sec, hundredths)
    }
}
