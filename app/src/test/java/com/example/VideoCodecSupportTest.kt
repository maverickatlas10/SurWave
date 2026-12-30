package com.example

import com.example.playback.SurWaveVideoPlayerFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoCodecSupportTest {

    @Test
    fun supportedExtensions_coverAllRequiredAndLegacyContainers() {
        val required = listOf(
            "mkv", "mev", "mp4", "avi", "mov", "qt", "wmv", "webm",
            "mpeg", "mpg", "mpeg2", "mpg2", "mpe", "mpv", "mpeg4", "m2v", "m4v", "m2p",
            "ts", "m2ts", "mts", "trp", "tp", "mxf", "asf", "divx", "xvid", "vob",
            "tod", "mod", "dv", "flv", "3gp", "3gp2", "rm", "rmvb"
        )
        required.forEach { ext ->
            assertTrue("Expected .$ext to be supported", ext in SurWaveVideoPlayerFactory.SUPPORTED_VIDEO_EXTENSIONS)
        }
    }

    @Test
    fun resolveFormatLabel_mapsContainersAndMimeTypesAccurately() {
        assertEquals("MKV", SurWaveVideoPlayerFactory.resolveFormatLabel("movie.mkv", ""))
        assertEquals("MEV", SurWaveVideoPlayerFactory.resolveFormatLabel("clip.mev", ""))
        assertEquals("MP4", SurWaveVideoPlayerFactory.resolveFormatLabel("clip.mp4", "video/mp4"))
        assertEquals("AVI", SurWaveVideoPlayerFactory.resolveFormatLabel("legacy.avi", ""))
        assertEquals("AVI", SurWaveVideoPlayerFactory.resolveFormatLabel("old.divx", ""))
        assertEquals("AVI", SurWaveVideoPlayerFactory.resolveFormatLabel("film.xvid", ""))
        assertEquals("MOV", SurWaveVideoPlayerFactory.resolveFormatLabel("cam.mov", "video/quicktime"))
        assertEquals("MOV", SurWaveVideoPlayerFactory.resolveFormatLabel("clip.qt", ""))
        assertEquals("WMV", SurWaveVideoPlayerFactory.resolveFormatLabel("win.wmv", ""))
        assertEquals("WMV", SurWaveVideoPlayerFactory.resolveFormatLabel("stream.asf", ""))
        assertEquals("WEBM", SurWaveVideoPlayerFactory.resolveFormatLabel("web.webm", "video/webm"))
        assertEquals("MPEG-2", SurWaveVideoPlayerFactory.resolveFormatLabel("dvd.vob", ""))
        assertEquals("MPEG-2", SurWaveVideoPlayerFactory.resolveFormatLabel("tv.mpg", ""))
        assertEquals("MPEG-2", SurWaveVideoPlayerFactory.resolveFormatLabel("old.mpe", ""))
        assertEquals("MPEG-4", SurWaveVideoPlayerFactory.resolveFormatLabel("hd.m4v", ""))
        assertEquals("TS", SurWaveVideoPlayerFactory.resolveFormatLabel("rec.ts", ""))
        assertEquals("TS", SurWaveVideoPlayerFactory.resolveFormatLabel("dvr.trp", ""))
        assertEquals("M2TS", SurWaveVideoPlayerFactory.resolveFormatLabel("bd.m2ts", ""))
        assertEquals("M2TS", SurWaveVideoPlayerFactory.resolveFormatLabel("cam.mts", ""))
        assertEquals("3GP", SurWaveVideoPlayerFactory.resolveFormatLabel("old.3gp2", ""))
        assertEquals("TS", SurWaveVideoPlayerFactory.resolveFormatLabel("noext", "video/mp2t"))
        assertEquals("WMV", SurWaveVideoPlayerFactory.resolveFormatLabel("noext", "video/x-ms-wmv"))
        assertEquals("RMVB", SurWaveVideoPlayerFactory.resolveFormatLabel("noext", "application/vnd.rn-realmedia-vbr"))
    }
}
