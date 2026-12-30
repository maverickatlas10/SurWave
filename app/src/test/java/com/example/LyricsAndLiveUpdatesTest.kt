package com.example

import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LyricsCacheStore
import com.example.data.source.LrclibClient
import com.example.data.util.EmbeddedLyricsKind
import com.example.data.util.EmbeddedLyricsReader
import com.example.data.util.LocalLyricsMatcher
import com.example.data.util.LrcParser
import com.example.playback.SurWaveMediaNotificationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
class LyricsAndLiveUpdatesTest {

    private fun synchsafe(value: Int): ByteArray = byteArrayOf(
        ((value ushr 21) and 0x7F).toByte(),
        ((value ushr 14) and 0x7F).toByte(),
        ((value ushr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte()
    )

    private fun be32(value: Int): ByteArray = byteArrayOf(
        ((value ushr 24) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte()
    )

    private fun buildId3v23(frameId: String, payload: ByteArray): ByteArray {
        val frame = ByteArrayOutputStream().apply {
            write(frameId.toByteArray(StandardCharsets.ISO_8859_1))
            write(be32(payload.size))
            write(0); write(0) // flags
            write(payload)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            write("ID3".toByteArray(StandardCharsets.ISO_8859_1))
            write(3); write(0) // v2.3.0
            write(0) // flags
            write(synchsafe(frame.size))
            write(frame)
        }.toByteArray()
    }

    @Test
    fun embeddedId3Uslt_decodesUtf8BengaliAndUtf16English() {
        val bengali = "তোমার সুরে ভাসে আমার মন\nরাতের আকাশে তারা জ্বলে"
        val usltUtf8Payload = ByteArrayOutputStream().apply {
            write(3) // UTF-8
            write("ben".toByteArray(StandardCharsets.ISO_8859_1))
            write(0) // empty description terminator
            write(bengali.toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()
        val id3File = File.createTempFile("surwave_uslt_bn", ".mp3")
        id3File.writeBytes(buildId3v23("USLT", usltUtf8Payload))
        try {
            val result = id3File.inputStream().buffered().use { EmbeddedLyricsReader.readFromStream(it, "mp3") }
            assertNotNull("Expected USLT Bengali lyrics", result)
            assertEquals(EmbeddedLyricsKind.USLT, result!!.kind)
            assertTrue(result.text.contains("তোমার সুরে"))
            assertFalse(result.isSynchronized)
        } finally {
            id3File.delete()
        }

        val english = "Hello SurWave\nMusic fills the night"
        val usltUtf16Payload = ByteArrayOutputStream().apply {
            write(1) // UTF-16 with BOM
            write("eng".toByteArray(StandardCharsets.ISO_8859_1))
            write(0xFF); write(0xFE); write(0); write(0) // empty desc UTF-16LE + null
            write(0xFF); write(0xFE) // BOM
            write(english.toByteArray(StandardCharsets.UTF_16LE))
        }.toByteArray()
        val id3File16 = File.createTempFile("surwave_uslt_en", ".mp3")
        id3File16.writeBytes(buildId3v23("USLT", usltUtf16Payload))
        try {
            val result = id3File16.inputStream().buffered().use { EmbeddedLyricsReader.readFromStream(it, "mp3") }
            assertNotNull("Expected USLT UTF-16 lyrics", result)
            assertTrue(result!!.text.contains("Hello SurWave"))
        } finally {
            id3File16.delete()
        }
    }

    @Test
    fun embeddedId3Sylt_convertsTimestampsToSyncedLrc() {
        val syltPayload = ByteArrayOutputStream().apply {
            write(3) // UTF-8
            write("eng".toByteArray(StandardCharsets.ISO_8859_1))
            write(2) // ms timestamp format
            write(1) // lyrics content type
            write(0) // empty descriptor
            write("First line".toByteArray(StandardCharsets.UTF_8))
            write(0)
            write(be32(4_200))
            write("Second line".toByteArray(StandardCharsets.UTF_8))
            write(0)
            write(be32(12_500))
        }.toByteArray()
        val f = File.createTempFile("surwave_sylt", ".mp3")
        f.writeBytes(buildId3v23("SYLT", syltPayload))
        try {
            val result = f.inputStream().buffered().use { EmbeddedLyricsReader.readFromStream(it, "mp3") }
            assertNotNull("Expected SYLT lyrics", result)
            assertEquals(EmbeddedLyricsKind.SYLT, result!!.kind)
            assertTrue(result.isSynchronized)
            val parsed = LrcParser.parseWithMeta(result.text)
            assertTrue(parsed.isSynchronized)
            assertEquals(2, parsed.lines.size)
            assertEquals(4_200L, parsed.lines[0].timeMs)
            assertEquals("First line", parsed.lines[0].text)
            assertEquals(12_500L, parsed.lines[1].timeMs)
        } finally {
            f.delete()
        }
    }

    @Test
    fun embeddedFlacAndMp4Lyrics_decodeProperly() {
        // FLAC stream with block type 4 (Vorbis Comment) containing LYRICS=...
        val vendor = "SurWaveTest".toByteArray(StandardCharsets.UTF_8)
        val comment = "LYRICS=[00:01.00]Flac line one\n[00:05.00]Flac line two".toByteArray(StandardCharsets.UTF_8)
        fun le32(v: Int) = byteArrayOf(
            (v and 0xFF).toByte(),
            ((v ushr 8) and 0xFF).toByte(),
            ((v ushr 16) and 0xFF).toByte(),
            ((v ushr 24) and 0xFF).toByte()
        )
        val vorbisBlock = ByteArrayOutputStream().apply {
            write(le32(vendor.size))
            write(vendor)
            write(le32(1))
            write(le32(comment.size))
            write(comment)
        }.toByteArray()
        val flacBytes = ByteArrayOutputStream().apply {
            write("fLaC".toByteArray(StandardCharsets.ISO_8859_1))
            write(0x84) // last block flag + type 4
            write((vorbisBlock.size ushr 16) and 0xFF)
            write((vorbisBlock.size ushr 8) and 0xFF)
            write(vorbisBlock.size and 0xFF)
            write(vorbisBlock)
        }.toByteArray()
        val flacFile = File.createTempFile("surwave_flac", ".flac")
        flacFile.writeBytes(flacBytes)
        try {
            val res = flacFile.inputStream().buffered().use { EmbeddedLyricsReader.readFromStream(it, "flac") }
            assertNotNull("Expected FLAC Vorbis comment lyrics", res)
            assertTrue(res!!.isSynchronized)
            assertTrue(res.text.contains("Flac line one"))
        } finally {
            flacFile.delete()
        }

        // MP4 atom hierarchy: moov -> udta -> meta -> ilst -> ©lyr -> data
        fun box(type: String, body: ByteArray): ByteArray = ByteArrayOutputStream().apply {
            write(be32(body.size + 8))
            write(type.toByteArray(StandardCharsets.ISO_8859_1))
            write(body)
        }.toByteArray()
        val dataPayload = ByteArrayOutputStream().apply {
            write(be32(1)) // UTF-8 text type
            write(be32(0)) // locale
            write("M4A embedded lyrics line".toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()
        val lyrAtom = box("\u00A9lyr", box("data", dataPayload))
        val ilstAtom = box("ilst", lyrAtom)
        val metaBody = ByteArrayOutputStream().apply {
            write(be32(0)) // version + flags
            write(ilstAtom)
        }.toByteArray()
        val mp4Bytes = box("moov", box("udta", box("meta", metaBody)))
        val m4aFile = File.createTempFile("surwave_m4a", ".m4a")
        m4aFile.writeBytes(mp4Bytes)
        try {
            val res = m4aFile.inputStream().buffered().use { EmbeddedLyricsReader.readFromStream(it, "m4a") }
            assertNotNull("Expected M4A ©lyr lyrics", res)
            assertTrue(res!!.text.contains("M4A embedded lyrics line"))
        } finally {
            m4aFile.delete()
        }
    }

    @Test
    fun localLyricsMatcher_prefersLrcAndMatchesNormalizedNames() {
        val dir = File.createTempFile("surwave_lyrics_dir", "").apply { delete(); mkdirs() }
        try {
            LocalLyricsMatcher.clearCache()
            val audio = File(dir, "Midnight Echo [Official Video] (320kbps).mp3").apply { writeText("x") }
            val txtFile = File(dir, "Midnight Echo.txt").apply { writeText("Plain fallback lyrics") }
            val lrcFile = File(dir, "Midnight Echo.lrc").apply {
                writeText("[00:02.00]Synced winner line\n[00:08.00]Next line")
            }

            val found = LocalLyricsMatcher.findMatchingLyrics(
                audioFilePath = audio.absolutePath,
                folderPath = dir.absolutePath,
                title = "Midnight Echo",
                artist = "SurWave Artist"
            )
            assertNotNull("Expected local lyrics match", found)
            assertEquals("lrc", found!!.extension)
            assertTrue(found.isSynchronized)
            assertTrue(found.content.contains("Synced winner line"))

            // Delete .lrc and verify .txt fallback still resolves cleanly
            lrcFile.delete()
            LocalLyricsMatcher.clearCache()
            val fallback = LocalLyricsMatcher.findMatchingLyrics(
                audioFilePath = audio.absolutePath,
                folderPath = dir.absolutePath,
                title = "Midnight Echo",
                artist = "SurWave Artist"
            )
            assertNotNull(fallback)
            assertEquals("txt", fallback!!.extension)
            assertFalse(fallback.isSynchronized)
            assertTrue(txtFile.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun lrcParser_distinguishesSyncedVsPlainAndHandlesBengali() {
        val synced = LrcParser.parseWithMeta("[00:05.50]আমি বাংলায় গান গাই\n[00:12.00]দ্বিতীয় লাইন")
        assertTrue(synced.isSynchronized)
        assertEquals(2, synced.lines.size)
        assertEquals(0, LrcParser.activeLineIndex(synced.lines, 6_000L))
        assertEquals(1, LrcParser.activeLineIndex(synced.lines, 13_000L))

        val plain = LrcParser.parseWithMeta("First plain line\nSecond plain line\nThird plain line")
        assertFalse(plain.isSynchronized)
        assertEquals(3, plain.lines.size)
        assertEquals(listOf("First plain line", "Second plain line", "Third plain line"), plain.lines.map { it.text })

        val malformed = LrcParser.parseWithMeta("[xx:yy]Broken header\n   \n")
        assertFalse(malformed.isSynchronized)
    }

    @Test
    fun lrclibClient_parsesAndRanksExactMatchAboveWrongDuration() {
        val json = """
            [
              {
                "id": 101,
                "trackName": "Ocean Drive (Slowed Remix)",
                "artistName": "Other Artist",
                "albumName": "Remixes",
                "duration": 310.0,
                "syncedLyrics": "[00:01.00]Wrong remix"
              },
              {
                "id": 202,
                "trackName": "Ocean Drive",
                "artistName": "Duke Dumont",
                "albumName": "Blasé Boys Club",
                "duration": 206.0,
                "syncedLyrics": "[00:04.00]Exact match line"
              }
            ]
        """.trimIndent()
        val parsed = LrclibClient.parseSearchResults(
            jsonBody = json,
            targetTitle = "Ocean Drive",
            targetArtist = "Duke Dumont",
            targetDurationMs = 205_000L
        )
        assertEquals(2, parsed.size)
        assertEquals(202L, parsed.first().id)
        assertTrue(parsed.first().score > parsed[1].score)
        assertTrue(parsed.first().isSynchronized)
    }

    @Test
    fun lyricsCacheStore_roundTripsFoundAndMissEntries() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LyricsCacheStore(context)
        store.putFound("track_test_1", "[00:01.00]Cached lyric line", isSynchronized = true)
        val hit = store.get("track_test_1")
        assertNotNull(hit)
        assertFalse(hit!!.isMiss)
        assertTrue(hit.isSynchronized)
        assertEquals("[00:01.00]Cached lyric line", hit.content)

        store.putMiss("track_miss_1")
        val miss = store.get("track_miss_1")
        assertNotNull(miss)
        assertTrue(miss!!.isMiss)
    }

    @Test
    fun liveUpdatesMetadata_setsPromotedFlagOnlyOnApi36WhilePlaying() {
        val api36Playing = Bundle()
        assertTrue(
            SurWaveMediaNotificationProvider.applyLiveUpdateMetadata(
                api36Playing, isPlaying = true, sdkInt = 36
            )
        )
        assertTrue(api36Playing.getBoolean(SurWaveMediaNotificationProvider.EXTRA_REQUEST_PROMOTED_ONGOING))

        val api36Paused = Bundle().apply {
            putBoolean(SurWaveMediaNotificationProvider.EXTRA_REQUEST_PROMOTED_ONGOING, true)
        }
        assertFalse(
            SurWaveMediaNotificationProvider.applyLiveUpdateMetadata(
                api36Paused, isPlaying = false, sdkInt = 36
            )
        )
        assertFalse(api36Paused.containsKey(SurWaveMediaNotificationProvider.EXTRA_REQUEST_PROMOTED_ONGOING))

        val api35Playing = Bundle()
        assertFalse(
            SurWaveMediaNotificationProvider.applyLiveUpdateMetadata(
                api35Playing, isPlaying = true, sdkInt = 35
            )
        )
        assertFalse(api35Playing.containsKey(SurWaveMediaNotificationProvider.EXTRA_REQUEST_PROMOTED_ONGOING))
    }
}
