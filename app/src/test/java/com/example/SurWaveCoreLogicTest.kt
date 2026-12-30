package com.example

import com.example.data.model.SortOption
import com.example.data.model.Track
import com.example.data.util.LibraryGrouper
import com.example.data.util.LrcParser
import com.example.data.util.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SurWaveCoreLogicTest {

    @Test
    fun lrcParser_parsesTimestampedBilingualLinesAndSorts() {
        val raw = """
            [00:12.50] মনের গভীরে সুর
            [00:04.20] Rain on glass
            [00:00.00]♪ Intro
        """.trimIndent()

        val lines = LrcParser.parse(raw)
        assertEquals(3, lines.size)
        assertEquals(0L, lines[0].timeMs)
        assertEquals(4_200L, lines[1].timeMs)
        assertEquals("Rain on glass", lines[1].text)
        assertEquals(12_500L, lines[2].timeMs)
        assertEquals("মনের গভীরে সুর", lines[2].text)

        assertEquals(0, LrcParser.activeLineIndex(lines, 1_000L))
        assertEquals(1, LrcParser.activeLineIndex(lines, 8_000L))
        assertEquals(2, LrcParser.activeLineIndex(lines, 15_000L))
    }

    @Test
    fun lrcParser_handlesPlainTextFallback() {
        val lines = LrcParser.parse("First line\nSecond line")
        assertEquals(2, lines.size)
        assertEquals(0L, lines[0].timeMs)
        assertEquals(3_500L, lines[1].timeMs)
    }

    @Test
    fun timeFormat_formatsDurationsAndCountdowns() {
        assertEquals("0:32", TimeFormat.formatDuration(32_000L))
        assertEquals("3:05", TimeFormat.formatDuration(185_000L))
        assertEquals("1:01:05", TimeFormat.formatDuration(3_665_000L))
        assertEquals("01:00", TimeFormat.formatCountdown(59_500L))
        assertEquals("00:05", TimeFormat.formatCountdown(4_200L))
    }

    @Test
    fun libraryGrouper_groupsSortsAndFiltersBilingually() {
        val sample = listOf(
            Track(
                id = "1",
                title = "Midnight Pulse",
                titleBn = "নিশিরাত স্পন্দন",
                artist = "Arjun Sen",
                artistBn = "অর্জুন সেন",
                album = "Nocturne",
                folderName = "Studio",
                folderPath = "/Music/Studio",
                durationMs = 32_000L,
                uri = "android.resource://app/1"
            ),
            Track(
                id = "2",
                title = "Monsoon Echo",
                titleBn = "বৃষ্টির প্রতিধ্বনি",
                artist = "Nila Rahman",
                artistBn = "নীলা রহমান",
                album = "Rainy",
                folderName = "LoFi",
                folderPath = "/Music/LoFi",
                durationMs = 45_000L,
                uri = "android.resource://app/2"
            )
        )

        assertEquals(2, LibraryGrouper.groupAlbums(sample).size)
        assertEquals(2, LibraryGrouper.groupArtists(sample).size)
        assertEquals(2, LibraryGrouper.groupFolders(sample).size)

        val byDuration = LibraryGrouper.sortTracks(sample, SortOption.DURATION)
        assertEquals("2", byDuration.first().id)

        val banglaSearch = LibraryGrouper.filterTracks(sample, "বৃষ্টি")
        assertEquals(1, banglaSearch.size)
        assertEquals("2", banglaSearch.first().id)

        val folderSearch = LibraryGrouper.filterTracks(sample, "studio")
        assertTrue(folderSearch.single().id == "1")
    }

    @Test
    fun eqPresets_interpolatesTenBandsSmoothly() {
        val ten = listOf(100, 200, 300, 400, 500, 600, 700, 800, 900, 1000)
        val five = com.example.data.model.EqPresets.interpolateToCount(ten, 5)
        assertEquals(5, five.size)
        assertEquals(100, five.first())
        assertEquals(1000, five.last())

        val normalized = com.example.data.model.EqPresets.normalizeToTen(listOf(0, 300, 600))
        assertEquals(10, normalized.size)
        assertEquals(0, normalized.first())
        assertEquals(600, normalized.last())
    }

    @Test
    fun audioFormatAndPlaytime_formatAccurately() {
        val hiRes = com.example.data.model.AudioFormatInfo(
            codecLabel = "FLAC",
            sampleRateHz = 96_000,
            bitrateBps = 1_411_000,
            channelCount = 2,
            isFloatPcm = true
        )
        assertTrue(hiRes.isHiRes)
        assertEquals("FLAC • 96 kHz • Hi-Res", hiRes.badgeText())
        assertEquals("45s", TimeFormat.formatPlaytime(45_000L))
        assertEquals("2m 05s".replace("05", "5"), TimeFormat.formatPlaytime(125_000L))
        assertEquals("1h 1m", TimeFormat.formatPlaytime(3_665_000L))
    }
}
