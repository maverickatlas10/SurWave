package com.example.data.util

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.util.Locale

enum class EmbeddedLyricsKind {
    SYLT,
    USLT,
    VORBIS_COMMENT,
    MP4_LYRICS
}

data class EmbeddedLyricsResult(
    val text: String,
    val isSynchronized: Boolean,
    val kind: EmbeddedLyricsKind
)

/**
 * Pure-Kotlin, zero-dependency, bounded-memory embedded lyrics reader supporting:
 *  - ID3v2.2 / v2.3 / v2.4: USLT, SYLT (converted to [mm:ss.xx] LRC), ULT
 *  - FLAC Vorbis Comments (LYRICS, SYNCEDLYRICS, UNSYNCEDLYRICS)
 *  - OGG Vorbis / OPUS Comment headers (LYRICS, SYNCEDLYRICS, UNSYNCEDLYRICS)
 *  - MP4 / M4A / ALAC atoms (moov -> udta -> meta -> ilst -> ©lyr -> data)
 *
 * Properly decodes UTF-8, UTF-16 (LE/BE with BOM), UTF-16BE, and ISO-8859-1 for Bengali & Unicode.
 */
object EmbeddedLyricsReader {

    private const val MAX_ID3_TAG_BYTES = 4 * 1024 * 1024       // 4 MB safety cap
    private const val MAX_SINGLE_FRAME_BYTES = 1024 * 1024      // 1 MB safety cap
    private const val MAX_VORBIS_BLOCK_BYTES = 1024 * 1024      // 1 MB safety cap
    private const val MAX_MP4_BOX_READ_BYTES = 2 * 1024 * 1024  // 2 MB safety cap
    private const val MAX_OGG_SCAN_BYTES = 512 * 1024           // 512 KB header scan cap

    private val LYRIC_VORBIS_KEYS = listOf(
        "SYNCEDLYRICS",
        "LYRICS",
        "UNSYNCEDLYRICS",
        "UNSYNCED LYRICS",
        "UNSYCHEDLYRICS"
    )

    fun readFromUri(context: Context, uriString: String, filePath: String = ""): EmbeddedLyricsResult? {
        if (uriString.isBlank() || uriString.startsWith("android.resource://")) return null
        val extHint = filePath.substringAfterLast('.', "").lowercase(Locale.US)
            .ifBlank { uriString.substringAfterLast('.', "").substringBefore('?').lowercase(Locale.US) }

        // Prefer direct File stream when readable (faster & supports seeking safely)
        if (filePath.isNotBlank()) {
            val f = File(filePath)
            if (f.exists() && f.isFile && f.canRead()) {
                val res = runCatching {
                    BufferedInputStream(FileInputStream(f), 16 * 1024).use { readFromStream(it, extHint) }
                }.getOrNull()
                if (res != null) return res
            }
        }

        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { raw ->
                BufferedInputStream(raw, 16 * 1024).use { readFromStream(it, extHint) }
            }
        }.getOrNull()
    }

    fun readFromBytes(bytes: ByteArray, extHint: String = ""): EmbeddedLyricsResult? =
        runCatching { readFromStream(bytes.inputStream(), extHint.lowercase(Locale.US)) }.getOrNull()

    fun readFromStream(stream: InputStream, extHint: String = ""): EmbeddedLyricsResult? {
        val header = ByteArray(12)
        val n = readUpTo(stream, header, 0, header.size)
        if (n < 4) return null

        // 1. ID3v2 header ("ID3") — common on MP3, WAV, AIFF, sometimes FLAC
        if (header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte() && n >= 10) {
            val id3Res = parseId3v2(header, n, stream)
            if (id3Res != null) return id3Res
            return null
        }

        // 2. FLAC ("fLaC")
        if (header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() &&
            header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte()
        ) {
            return parseFlacVorbisComments(header, n, stream)
        }

        // 3. OGG Vorbis / OPUS ("OggS")
        if (header[0] == 'O'.code.toByte() && header[1] == 'g'.code.toByte() &&
            header[2] == 'g'.code.toByte() && header[3] == 'S'.code.toByte()
        ) {
            return parseOggVorbisComments(header, n, stream)
        }

        // 4. MP4 / M4A / ALAC ("ftyp" at offset 4)
        if (n >= 8 &&
            header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() &&
            header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte()
        ) {
            return parseMp4Lyrics(header, n, stream)
        }

        // Extension-guided fallback for unusual MP4 containers without ftyp in first 8 bytes
        if (extHint in setOf("m4a", "mp4", "alac", "aac", "m4b", "3gp")) {
            return parseMp4Lyrics(header, n, stream)
        }
        return null
    }

    // -------------------------------------------------------------------------
    // ID3v2.2 / v2.3 / v2.4 (USLT, SYLT, ULT)
    // -------------------------------------------------------------------------
    private fun parseId3v2(header: ByteArray, headerRead: Int, stream: InputStream): EmbeddedLyricsResult? {
        val majorVersion = header[3].toInt() and 0xFF
        if (majorVersion !in 2..4) return null
        val flags = header[5].toInt() and 0xFF
        val unsyncGlobal = (flags and 0x80) != 0
        val hasExtendedHeader = (flags and 0x40) != 0
        val tagSize = readSynchsafeInt(header, 6)
        if (tagSize <= 0 || tagSize > MAX_ID3_TAG_BYTES) return null

        val extraHeaderBytes = (headerRead - 10).coerceAtLeast(0)
        val tagBytes = ByteArray(tagSize)
        if (extraHeaderBytes > 0) {
            System.arraycopy(header, 10, tagBytes, 0, minOf(extraHeaderBytes, tagSize))
        }
        if (extraHeaderBytes < tagSize) {
            readFullySafe(stream, tagBytes, extraHeaderBytes, tagSize - extraHeaderBytes)
        }

        val data = if (unsyncGlobal && majorVersion < 4) deUnsynchronize(tagBytes) else tagBytes
        var pos = 0

        if (hasExtendedHeader && data.size >= 10) {
            val extSize = if (majorVersion == 4) readSynchsafeInt(data, 0) else readBigEndianInt(data, 0) + 4
            if (extSize in 4..data.size) pos = extSize
        }

        var bestSynced: EmbeddedLyricsResult? = null
        var bestUnsynced: EmbeddedLyricsResult? = null

        while (pos < data.size) {
            if (data[pos] == 0.toByte()) break // padding

            val frameIdLen = if (majorVersion == 2) 3 else 4
            val frameHeaderLen = if (majorVersion == 2) 6 else 10
            if (pos + frameHeaderLen > data.size) break

            val frameId = String(data, pos, frameIdLen, Charsets.ISO_8859_1)
            val rawFrameSize = when (majorVersion) {
                2 -> readBigEndian24(data, pos + 3)
                3 -> readBigEndianInt(data, pos + 4)
                else -> readSynchsafeInt(data, pos + 4)
            }
            val frameFlags = if (majorVersion >= 3) {
                ((data[pos + 8].toInt() and 0xFF) shl 8) or (data[pos + 9].toInt() and 0xFF)
            } else 0

            pos += frameHeaderLen
            if (rawFrameSize <= 0 || rawFrameSize > MAX_SINGLE_FRAME_BYTES || pos + rawFrameSize > data.size) {
                break
            }

            if (frameId == "SYLT" || frameId == "USLT" || frameId == "ULT") {
                val frameSlice = data.copyOfRange(pos, pos + rawFrameSize)
                val frameUnsync = majorVersion == 4 && (frameFlags and 0x0002) != 0
                val payload = if (frameUnsync) deUnsynchronize(frameSlice) else frameSlice

                if (frameId == "SYLT") {
                    parseSyltFrame(payload)?.let { lrc ->
                        if (bestSynced == null) {
                            bestSynced = EmbeddedLyricsResult(
                                text = lrc,
                                isSynchronized = true,
                                kind = EmbeddedLyricsKind.SYLT
                            )
                        }
                    }
                } else {
                    parseUsltFrame(payload)?.let { txt ->
                        if (bestUnsynced == null) {
                            bestUnsynced = EmbeddedLyricsResult(
                                text = txt,
                                isSynchronized = LrcParser.isSynchronized(txt),
                                kind = EmbeddedLyricsKind.USLT
                            )
                        }
                    }
                }
            }
            pos += rawFrameSize
            if (bestSynced != null) break
        }
        return bestSynced ?: bestUnsynced
    }

    private fun parseUsltFrame(payload: ByteArray): String? {
        if (payload.size < 5) return null
        val encoding = payload[0].toInt() and 0xFF
        // Skip 3-byte ISO language code (payload[1..3])
        var idx = 4
        // Skip null-terminated content descriptor
        idx = skipNullTerminatedString(payload, idx, encoding)
        if (idx >= payload.size) return null
        val text = decodeId3Text(payload, idx, payload.size - idx, encoding)
            .replace("\u0000", "")
            .trim()
        return text.takeIf { it.isNotBlank() }
    }

    private fun parseSyltFrame(payload: ByteArray): String? {
        if (payload.size < 7) return null
        val encoding = payload[0].toInt() and 0xFF
        // payload[1..3] = language, payload[4] = timestamp format (1=MPEG frames, 2=ms), payload[5] = content type
        val timeFormat = payload[4].toInt() and 0xFF
        var idx = skipNullTerminatedString(payload, 6, encoding)
        if (idx >= payload.size) return null

        val lines = mutableListOf<Pair<Long, String>>()
        while (idx < payload.size) {
            val endText = findNullTerminator(payload, idx, encoding)
            if (endText < 0) break
            val rawPiece = decodeId3Text(payload, idx, endText - idx, encoding)
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .trim()
            val termLen = if (encoding == 1 || encoding == 2) 2 else 1
            val tsPos = endText + termLen
            if (tsPos + 4 > payload.size) break
            val rawTs = readBigEndianInt(payload, tsPos).toLong() and 0xFFFFFFFFL
            val timeMs = if (timeFormat == 2) rawTs else (rawTs * 26L) // fallback approx if MPEG frames
            idx = tsPos + 4
            if (rawPiece.isNotEmpty()) {
                lines.add(timeMs to rawPiece.replace('\n', ' '))
            }
        }
        if (lines.isEmpty()) return null
        return lines.sortedBy { it.first }
            .joinToString("\n") { (ms, txt) -> "[${LrcParser.formatTimestamp(ms)}]$txt" }
    }

    private fun findNullTerminator(buf: ByteArray, start: Int, encoding: Int): Int {
        var i = start
        if (encoding == 1 || encoding == 2) {
            while (i + 1 < buf.size) {
                if (buf[i] == 0.toByte() && buf[i + 1] == 0.toByte()) return i
                i += 2
            }
            return -1
        }
        while (i < buf.size) {
            if (buf[i] == 0.toByte()) return i
            i++
        }
        return -1
    }

    private fun skipNullTerminatedString(buf: ByteArray, start: Int, encoding: Int): Int {
        val term = findNullTerminator(buf, start, encoding)
        if (term < 0) return start
        return term + if (encoding == 1 || encoding == 2) 2 else 1
    }

    private fun decodeId3Text(buf: ByteArray, offset: Int, length: Int, encoding: Int): String {
        if (length <= 0 || offset < 0 || offset + length > buf.size) return ""
        return when (encoding) {
            0 -> String(buf, offset, length, Charsets.ISO_8859_1)
            1 -> decodeUtf16WithBom(buf, offset, length)
            2 -> String(buf, offset, length, Charsets.UTF_16BE)
            3 -> String(buf, offset, length, Charsets.UTF_8)
            else -> LrcParser.decodeBytes(buf.copyOfRange(offset, offset + length))
        }
    }

    private fun decodeUtf16WithBom(buf: ByteArray, offset: Int, length: Int): String {
        if (length >= 2) {
            val b0 = buf[offset]
            val b1 = buf[offset + 1]
            if (b0 == 0xFF.toByte() && b1 == 0xFE.toByte()) {
                return String(buf, offset + 2, length - 2, Charsets.UTF_16LE)
            }
            if (b0 == 0xFE.toByte() && b1 == 0xFF.toByte()) {
                return String(buf, offset + 2, length - 2, Charsets.UTF_16BE)
            }
        }
        return String(buf, offset, length, Charsets.UTF_16LE)
    }

    private fun deUnsynchronize(src: ByteArray): ByteArray {
        val out = ByteArray(src.size)
        var outLen = 0
        var i = 0
        while (i < src.size) {
            val b = src[i]
            out[outLen++] = b
            if (b == 0xFF.toByte() && i + 1 < src.size && src[i + 1] == 0x00.toByte()) {
                i += 2
            } else {
                i++
            }
        }
        return out.copyOf(outLen)
    }

    // -------------------------------------------------------------------------
    // FLAC Metadata Block 4: Vorbis Comment
    // -------------------------------------------------------------------------
    private fun parseFlacVorbisComments(header: ByteArray, headerRead: Int, stream: InputStream): EmbeddedLyricsResult? {
        val leftover = if (headerRead > 4) header.copyOfRange(4, headerRead) else ByteArray(0)
        var leftoverPos = 0

        fun readBytes(count: Int): ByteArray? {
            if (count < 0 || count > MAX_VORBIS_BLOCK_BYTES) return null
            val out = ByteArray(count)
            var filled = 0
            if (leftoverPos < leftover.size) {
                val copy = minOf(leftover.size - leftoverPos, count)
                System.arraycopy(leftover, leftoverPos, out, 0, copy)
                leftoverPos += copy
                filled += copy
            }
            if (filled < count) {
                if (!readFullySafe(stream, out, filled, count - filled)) return null
            }
            return out
        }

        fun skipBytes(count: Long): Boolean {
            var rem = count
            if (leftoverPos < leftover.size) {
                val skipFromLeft = minOf((leftover.size - leftoverPos).toLong(), rem).toInt()
                leftoverPos += skipFromLeft
                rem -= skipFromLeft
            }
            while (rem > 0L) {
                val skipped = stream.skip(rem)
                if (skipped > 0L) {
                    rem -= skipped
                } else {
                    if (stream.read() == -1) return false
                    rem--
                }
            }
            return true
        }

        var isLast = false
        var safetyCount = 0
        while (!isLast && safetyCount++ < 32) {
            val bh = readBytes(4) ?: return null
            isLast = (bh[0].toInt() and 0x80) != 0
            val blockType = bh[0].toInt() and 0x7F
            val blockLen = readBigEndian24(bh, 1)
            if (blockType == 4) { // VORBIS_COMMENT
                val block = readBytes(blockLen) ?: return null
                return parseVorbisCommentBlock(block, 0)
            } else {
                if (!skipBytes(blockLen.toLong())) return null
            }
        }
        return null
    }

    // -------------------------------------------------------------------------
    // OGG Vorbis / OPUS Vorbis Comment Header
    // -------------------------------------------------------------------------
    private fun parseOggVorbisComments(header: ByteArray, headerRead: Int, stream: InputStream): EmbeddedLyricsResult? {
        val buf = ByteArray(MAX_OGG_SCAN_BYTES)
        System.arraycopy(header, 0, buf, 0, minOf(headerRead, buf.size))
        val filled = headerRead + readUpTo(stream, buf, headerRead, buf.size - headerRead)

        // Locate "\u0003vorbis" or "OpusTags"
        val vorbisSig = byteArrayOf(0x03, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte())
        val opusSig = "OpusTags".toByteArray(Charsets.ISO_8859_1)

        val vorbisPos = indexOfSequence(buf, filled, vorbisSig)
        if (vorbisPos >= 0) {
            return parseVorbisCommentBlock(buf.copyOf(filled), vorbisPos + vorbisSig.size)
        }
        val opusPos = indexOfSequence(buf, filled, opusSig)
        if (opusPos >= 0) {
            return parseVorbisCommentBlock(buf.copyOf(filled), opusPos + opusSig.size)
        }
        return null
    }

    private fun parseVorbisCommentBlock(data: ByteArray, startOffset: Int): EmbeddedLyricsResult? {
        var pos = startOffset
        if (pos + 4 > data.size) return null
        val vendorLen = readLittleEndianInt(data, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > data.size) return null
        pos += vendorLen

        val userCommentCount = readLittleEndianInt(data, pos)
        pos += 4
        if (userCommentCount <= 0 || userCommentCount > 4096) return null

        val found = mutableMapOf<String, String>()
        for (i in 0 until userCommentCount) {
            if (pos + 4 > data.size) break
            val len = readLittleEndianInt(data, pos)
            pos += 4
            if (len < 0 || len > MAX_SINGLE_FRAME_BYTES || pos + len > data.size) break
            val entry = String(data, pos, len, Charsets.UTF_8)
            pos += len
            val eq = entry.indexOf('=')
            if (eq > 0) {
                val key = entry.substring(0, eq).uppercase(Locale.US).trim()
                val value = entry.substring(eq + 1).trim()
                if (key in LYRIC_VORBIS_KEYS && value.isNotBlank()) {
                    found.putIfAbsent(key, value)
                }
            }
        }
        val selected = LYRIC_VORBIS_KEYS.firstNotNullOfOrNull { found[it] } ?: return null
        return EmbeddedLyricsResult(
            text = selected,
            isSynchronized = LrcParser.isSynchronized(selected),
            kind = EmbeddedLyricsKind.VORBIS_COMMENT
        )
    }

    // -------------------------------------------------------------------------
    // MP4 / M4A / ALAC Atom Parser (moov -> udta -> meta -> ilst -> ©lyr)
    // -------------------------------------------------------------------------
    private fun parseMp4Lyrics(header: ByteArray, headerRead: Int, stream: InputStream): EmbeddedLyricsResult? {
        val leftover = if (headerRead > 0) header.copyOf(headerRead) else ByteArray(0)
        var leftoverPos = 0

        fun readBuffered(dest: ByteArray, len: Int): Boolean {
            var filled = 0
            if (leftoverPos < leftover.size) {
                val c = minOf(leftover.size - leftoverPos, len)
                System.arraycopy(leftover, leftoverPos, dest, 0, c)
                leftoverPos += c
                filled += c
            }
            if (filled < len && !readFullySafe(stream, dest, filled, len - filled)) return false
            return true
        }

        fun readBoxHeader(): Pair<String, Long>? {
            val hdr = ByteArray(8)
            if (!readBuffered(hdr, 8)) return null
            var size = readBigEndianInt(hdr, 0).toLong() and 0xFFFFFFFFL
            val type = String(hdr, 4, 4, Charsets.ISO_8859_1)
            if (size == 1L) {
                val ext = ByteArray(8)
                if (!readBuffered(ext, 8)) return null
                size = readBigEndianLong(ext, 0) - 16L
            } else {
                size -= 8L
            }
            if (size < 0L) return null
            return type to size
        }

        fun skipFully(bytes: Long): Boolean {
            var rem = bytes
            if (leftoverPos < leftover.size) {
                val s = minOf((leftover.size - leftoverPos).toLong(), rem).toInt()
                leftoverPos += s
                rem -= s
            }
            while (rem > 0L) {
                val skipped = stream.skip(rem)
                if (skipped > 0L) rem -= skipped
                else {
                    if (stream.read() == -1) return false
                    rem--
                }
            }
            return true
        }

        var boxCount = 0
        while (boxCount++ < 32) {
            val (type, payloadSize) = readBoxHeader() ?: return null
            if (type == "moov") {
                if (payloadSize <= 0L || payloadSize > MAX_MP4_BOX_READ_BYTES) {
                    // For very large moov atoms, walk children directly from stream!
                    return scanMp4ContainerStream(
                        if (leftoverPos < leftover.size) {
                            java.io.SequenceInputStream(
                                java.io.ByteArrayInputStream(leftover, leftoverPos, leftover.size - leftoverPos),
                                stream
                            )
                        } else stream,
                        payloadSize
                    )
                }
                val moovBytes = ByteArray(payloadSize.toInt())
                if (!readBuffered(moovBytes, moovBytes.size)) return null
                val raw = findMp4LyricsInBuffer(moovBytes, 0, moovBytes.size) ?: return null
                return EmbeddedLyricsResult(
                    text = raw,
                    isSynchronized = LrcParser.isSynchronized(raw),
                    kind = EmbeddedLyricsKind.MP4_LYRICS
                )
            } else {
                if (!skipFully(payloadSize)) return null
            }
        }
        return null
    }

    private fun scanMp4ContainerStream(stream: InputStream, containerSize: Long): EmbeddedLyricsResult? {
        var remaining = containerSize
        val hdr = ByteArray(8)
        while (remaining >= 8L) {
            if (!readFullySafe(stream, hdr, 0, 8)) return null
            remaining -= 8L
            val size = (readBigEndianInt(hdr, 0).toLong() and 0xFFFFFFFFL) - 8L
            val type = String(hdr, 4, 4, Charsets.ISO_8859_1)
            if (size < 0L || size > remaining) return null
            if (type == "udta" && size <= MAX_MP4_BOX_READ_BYTES) {
                val udta = ByteArray(size.toInt())
                if (!readFullySafe(stream, udta, 0, udta.size)) return null
                val raw = findMp4LyricsInBuffer(udta, 0, udta.size) ?: return null
                return EmbeddedLyricsResult(
                    text = raw,
                    isSynchronized = LrcParser.isSynchronized(raw),
                    kind = EmbeddedLyricsKind.MP4_LYRICS
                )
            } else {
                var skipRem = size
                while (skipRem > 0L) {
                    val s = stream.skip(skipRem)
                    if (s > 0L) skipRem -= s
                    else if (stream.read() == -1) return null else skipRem--
                }
                remaining -= size
            }
        }
        return null
    }

    private fun findMp4LyricsInBuffer(buf: ByteArray, start: Int, end: Int): String? {
        var pos = start
        while (pos + 8 <= end) {
            val boxSize = readBigEndianInt(buf, pos).toLong() and 0xFFFFFFFFL
            if (boxSize < 8L || pos + boxSize > end) break
            val typeBytes = buf.copyOfRange(pos + 4, pos + 8)
            val type = String(typeBytes, Charsets.ISO_8859_1)
            val payloadStart = pos + 8
            val payloadEnd = (pos + boxSize).toInt()

            // ©lyr atom: 0xA9, 'l', 'y', 'r'
            if (typeBytes[0] == 0xA9.toByte() &&
                typeBytes[1] == 'l'.code.toByte() &&
                typeBytes[2] == 'y'.code.toByte() &&
                typeBytes[3] == 'r'.code.toByte()
            ) {
                return extractMp4DataAtom(buf, payloadStart, payloadEnd)
            }
            when (type) {
                "udta", "ilst", "moov" -> {
                    findMp4LyricsInBuffer(buf, payloadStart, payloadEnd)?.let { return it }
                }
                "meta" -> {
                    // FullBox: 4 bytes version+flags before children
                    if (payloadStart + 4 <= payloadEnd) {
                        findMp4LyricsInBuffer(buf, payloadStart + 4, payloadEnd)?.let { return it }
                    }
                }
            }
            pos = payloadEnd
        }
        return null
    }

    private fun extractMp4DataAtom(buf: ByteArray, start: Int, end: Int): String? {
        var pos = start
        while (pos + 16 <= end) {
            val size = readBigEndianInt(buf, pos).toLong() and 0xFFFFFFFFL
            if (size < 16L || pos + size > end) break
            val type = String(buf, pos + 4, 4, Charsets.ISO_8859_1)
            if (type == "data") {
                val textStart = pos + 16 // 8 hdr + 4 type + 4 locale
                val textLen = (pos + size).toInt() - textStart
                if (textLen > 0) {
                    val str = String(buf, textStart, textLen, Charsets.UTF_8).trim()
                    if (str.isNotBlank()) return str
                }
            }
            pos += size.toInt()
        }
        return null
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------
    private fun indexOfSequence(haystack: ByteArray, len: Int, needle: ByteArray): Int {
        outer@ for (i in 0..(len - needle.size)) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun readUpTo(stream: InputStream, dest: ByteArray, offset: Int, maxLen: Int): Int {
        var total = 0
        while (total < maxLen) {
            val r = stream.read(dest, offset + total, maxLen - total)
            if (r < 0) break
            total += r
        }
        return total
    }

    private fun readFullySafe(stream: InputStream, dest: ByteArray, offset: Int, len: Int): Boolean {
        return try {
            readUpTo(stream, dest, offset, len) == len
        } catch (_: EOFException) {
            false
        }
    }

    private fun readSynchsafeInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0x7F) shl 21) or
            ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or
            (b[off + 3].toInt() and 0x7F)

    private fun readBigEndian24(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 16) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            (b[off + 2].toInt() and 0xFF)

    private fun readBigEndianInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun readBigEndianLong(b: ByteArray, off: Int): Long {
        var res = 0L
        for (i in 0 until 8) {
            res = (res shl 8) or (b[off + i].toLong() and 0xFFL)
        }
        return res
    }

    private fun readLittleEndianInt(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)
}
