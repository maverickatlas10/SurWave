package com.example

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.DiscardingTrackOutput
import androidx.test.core.app.ApplicationProvider
import com.example.playback.IndependentHudController
import com.example.playback.SurWaveVideoPlayerFactory
import com.example.playback.VideoSeekCoordinator
import com.example.playback.VideoSeekPrecision
import com.example.playback.VideoTapZoneResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@androidx.annotation.OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VideoSeekingAndOverlayTest {

    @Test
    fun seekCoordinator_accumulatesRapidDoubleTapsAndPreventsStaleOverwrite() {
        val coord = VideoSeekCoordinator()

        // Rapid triple forward double-tap while player position is STILL stuck at 20s
        val t1 = coord.accumulateDoubleTap(VideoSeekCoordinator.SIDE_RIGHT, 10, 20_000L, 120_000L, nowMs = 1_000L)
        assertEquals(30_000L, t1.targetMs)
        assertEquals(10, t1.displayedSeconds)

        val t2 = coord.accumulateDoubleTap(VideoSeekCoordinator.SIDE_RIGHT, 10, 20_000L, 120_000L, nowMs = 1_200L)
        assertEquals(40_000L, t2.targetMs)
        assertEquals(20, t2.displayedSeconds)

        val t3 = coord.accumulateDoubleTap(VideoSeekCoordinator.SIDE_RIGHT, 10, 20_000L, 120_000L, nowMs = 1_450L)
        assertEquals(50_000L, t3.targetMs)
        assertEquals(30, t3.displayedSeconds)

        // Stale polled position (20_200ms) within settle guard MUST be ignored
        assertFalse(coord.shouldApplyPolledPosition(nowMs = 1_650L, polledPosMs = 20_200L, isScrubbing = false, isHorizDragging = false))

        // Reversing direction during unsettled seek anchors to latest pending target (50s -> 40s), NOT stale 20s!
        val rev = coord.accumulateDoubleTap(VideoSeekCoordinator.SIDE_LEFT, 10, 20_000L, 120_000L, nowMs = 1_680L)
        assertTrue(rev.directionChanged)
        assertEquals(40_000L, rev.targetMs)
        assertEquals(10, rev.displayedSeconds)

        // Once decoder lands near target (within tolerance), polling unlocks immediately
        assertTrue(coord.shouldApplyPolledPosition(nowMs = 1_800L, polledPosMs = 39_600L, isScrubbing = false, isHorizDragging = false))

        // Boundary clamping reports actual skipped seconds (not misleading +10s past EOF or -10s past 0)
        coord.resetAll()
        val nearEnd = coord.accumulateDoubleTap(VideoSeekCoordinator.SIDE_RIGHT, 10, 116_000L, 120_000L, nowMs = 5_000L)
        assertEquals(120_000L, nearEnd.targetMs)
        assertEquals(4, nearEnd.displayedSeconds)

        coord.resetAll()
        val nearStart = coord.accumulateDoubleTap(VideoSeekCoordinator.SIDE_LEFT, 10, 3_000L, 120_000L, nowMs = 6_000L)
        assertEquals(0L, nearStart.targetMs)
        assertEquals(3, nearStart.displayedSeconds)
    }

    @Test
    fun seekCoordinator_neverOverwritesActiveTimelineDragOrHorizontalPreview() {
        val coord = VideoSeekCoordinator()
        assertFalse(coord.shouldApplyPolledPosition(nowMs = 5_000L, polledPosMs = 12_000L, isScrubbing = true, isHorizDragging = false))
        assertFalse(coord.shouldApplyPolledPosition(nowMs = 5_000L, polledPosMs = 12_000L, isScrubbing = false, isHorizDragging = true))
        assertTrue(coord.shouldApplyPolledPosition(nowMs = 5_000L, polledPosMs = 12_000L, isScrubbing = false, isHorizDragging = false))
    }

    @Test
    fun tapZoneResolver_splitsLeftCenterAndRightCleanly() {
        assertEquals(VideoTapZoneResolver.ZONE_LEFT, VideoTapZoneResolver.resolveZone(100f, 1000f))
        assertEquals(VideoTapZoneResolver.ZONE_CENTER, VideoTapZoneResolver.resolveZone(500f, 1000f))
        assertEquals(VideoTapZoneResolver.ZONE_RIGHT, VideoTapZoneResolver.resolveZone(900f, 1000f))
        assertEquals(VideoTapZoneResolver.ZONE_LEFT, VideoTapZoneResolver.resolveZone(0f, 1080f))
        assertEquals(VideoTapZoneResolver.ZONE_RIGHT, VideoTapZoneResolver.resolveZone(1080f, 1080f))
    }

    @Test
    fun independentHudController_hidesAfterExactOneSecondAndIsolatesBrightnessFromVolume() {
        val hud = IndependentHudController()
        assertEquals(1_000L, IndependentHudController.AUTO_HIDE_DELAY_MS)
        assertFalse(hud.brightnessVisible)
        assertFalse(hud.volumeVisible)

        // Start brightness drag -> stays visible while dragging, volume stays hidden
        hud.onBrightnessInteractionStart()
        assertTrue(hud.brightnessVisible)
        assertFalse(hud.volumeVisible)
        assertFalse(hud.shouldScheduleBrightnessHide())

        // Release brightness at t=1000 -> deadline is EXACTLY t=2000
        hud.onBrightnessInteractionEnd(nowMs = 1_000L)
        val bTok1 = hud.brightnessVersion
        assertTrue(hud.shouldScheduleBrightnessHide())
        assertEquals(2_000L, hud.brightnessHideDeadlineMs)

        // At t=1999 (1ms early), brightness MUST stay visible
        assertFalse(hud.onBrightnessHideTimerFired(bTok1, nowMs = 1_999L))
        assertTrue(hud.brightnessVisible)

        // Adjusting VOLUME at t=1500 MUST NOT touch brightness timer or version!
        val bDeadlineBefore = hud.brightnessHideDeadlineMs
        val bVersionBefore = hud.brightnessVersion
        hud.onVolumeInstantStep(nowMs = 1_500L)
        val vTok1 = hud.volumeVersion
        assertTrue(hud.volumeVisible)
        assertEquals(2_500L, hud.volumeHideDeadlineMs)
        assertEquals(bDeadlineBefore, hud.brightnessHideDeadlineMs)
        assertEquals(bVersionBefore, hud.brightnessVersion)

        // At t=2000, brightness hides cleanly while volume REMAINS visible until t=2500!
        assertTrue(hud.onBrightnessHideTimerFired(bTok1, nowMs = 2_000L))
        assertFalse(hud.brightnessVisible)
        assertTrue(hud.volumeVisible)

        // Restarting volume before t=2500 invalidates vTok1 and pushes deadline to t=3200
        hud.onVolumeInstantStep(nowMs = 2_200L)
        val vTok2 = hud.volumeVersion
        assertFalse(hud.onVolumeHideTimerFired(vTok1, nowMs = 2_500L))
        assertTrue(hud.volumeVisible)
        assertEquals(3_200L, hud.volumeHideDeadlineMs)

        // At t=3200, volume hides cleanly
        assertTrue(hud.onVolumeHideTimerFired(vTok2, nowMs = 3_200L))
        assertFalse(hud.volumeVisible)

        // cancelAll() clears both overlays and invalidates active timers
        hud.onBrightnessInstantStep(nowMs = 5_000L)
        hud.onVolumeInstantStep(nowMs = 5_000L)
        val staleB = hud.brightnessVersion
        val staleV = hud.volumeVersion
        hud.cancelAll()
        assertFalse(hud.brightnessVisible)
        assertFalse(hud.volumeVisible)
        assertFalse(hud.onBrightnessHideTimerFired(staleB, nowMs = 9_999L))
        assertFalse(hud.onVolumeHideTimerFired(staleV, nowMs = 9_999L))
    }

    @Test
    fun bufferingStateResolver_showsDuringBufferingAndClearsImmediatelyOnReadyOrPlaying() {
        val resolver = com.example.playback.VideoBufferingStateResolver
        assertEquals(androidx.media3.common.Player.STATE_IDLE, resolver.STATE_IDLE)
        assertEquals(androidx.media3.common.Player.STATE_BUFFERING, resolver.STATE_BUFFERING)
        assertEquals(androidx.media3.common.Player.STATE_READY, resolver.STATE_READY)
        assertEquals(androidx.media3.common.Player.STATE_ENDED, resolver.STATE_ENDED)

        // Buffering while not playing shows spinner immediately
        assertTrue(resolver.resolveOnPlaybackState(resolver.STATE_BUFFERING, isPlaying = false))
        assertTrue(resolver.reconcile(resolver.STATE_BUFFERING, isPlaying = false))

        // Playing or ready or first frame rendered MUST hide immediately
        assertFalse(resolver.resolveOnPlaybackState(resolver.STATE_READY, isPlaying = false))
        assertFalse(resolver.resolveOnPlaybackState(resolver.STATE_READY, isPlaying = true))
        assertFalse(resolver.resolveOnPlaybackState(resolver.STATE_BUFFERING, isPlaying = true))
        assertFalse(resolver.resolveOnPlaybackState(resolver.STATE_ENDED, isPlaying = false))
        assertFalse(resolver.resolveOnPlaybackState(resolver.STATE_IDLE, isPlaying = false))
        assertFalse(resolver.resolveOnIsPlayingChanged(currentBuffering = true, isPlaying = true))
        assertTrue(resolver.resolveOnIsPlayingChanged(currentBuffering = true, isPlaying = false))
        assertFalse(resolver.resolveOnFirstFrameRendered())
        assertFalse(resolver.reconcile(resolver.STATE_READY, isPlaying = true))
    }

    @Test
    fun videoPlayerFactory_configuresFastClosestSyncAndBalancedBackBuffer() {
        assertEquals(SeekParameters.CLOSEST_SYNC, SurWaveVideoPlayerFactory.resolveSeekParameters(VideoSeekPrecision.FAST))
        assertEquals(SeekParameters.PREVIOUS_SYNC, SurWaveVideoPlayerFactory.resolveSeekParameters(VideoSeekPrecision.BACKWARD_SYNC))
        assertEquals(SeekParameters.EXACT, SurWaveVideoPlayerFactory.resolveSeekParameters(VideoSeekPrecision.EXACT))
        assertEquals(15_000, SurWaveVideoPlayerFactory.BACK_BUFFER_MS)
        assertEquals(1_000, SurWaveVideoPlayerFactory.BUFFER_FOR_PLAYBACK_MS)
        assertEquals(1_500, SurWaveVideoPlayerFactory.BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS)
        assertNotNull(SurWaveVideoPlayerFactory.buildOptimizedLoadControl())

        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val player = SurWaveVideoPlayerFactory.create(ctx, preferSoftware = false)
        try {
            assertEquals(SeekParameters.CLOSEST_SYNC, player.seekParameters)
            assertEquals(10_000L, player.seekBackIncrement)
            assertEquals(10_000L, player.seekForwardIncrement)
        } finally {
            player.release()
        }
    }

    @Test
    fun realSampleVideos_extractSeekMapsAndResolveFastSyncPointsIfPresent() {
        val samples = listOf(
            File("/tmp/surwave_test/sample_long_gop.mp4"),
            File("/tmp/surwave_test/sample_with_subs.mkv")
        ).filter { it.exists() }
        if (samples.isEmpty()) return

        samples.forEach { file ->
            val result = parseSeekMapWithMedia3(file)
            val seekMap = result.seekMap
            assertNotNull("Expected valid SeekMap for ${file.name} (${result.debug})", seekMap)
            assertTrue("${file.name} must be seekable", seekMap!!.isSeekable)
            assertTrue("${file.name} duration should be ~60s", seekMap.durationUs >= 58_000_000L)

            // Verify rapid jump targets across long-GOP 5s keyframe boundaries
            listOf(0L, 10_000_000L, 20_000_000L, 30_000_000L, 55_000_000L).forEach { targetUs ->
                val pts = seekMap.getSeekPoints(targetUs)
                assertTrue(
                    "${file.name} seek point at ${targetUs / 1_000_000L}s must be valid",
                    pts.first.position >= 0L
                )
            }
        }
    }

    private data class ParseResult(val seekMap: SeekMap?, val debug: String)

    private fun parseSeekMapWithMedia3(file: File): ParseResult {
        val factory = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
        val uri = Uri.fromFile(file)
        val extractors = factory.createExtractors(uri, emptyMap())
        var foundSeekMap: SeekMap? = null

        val output = object : ExtractorOutput {
            override fun track(id: Int, type: Int): TrackOutput = DiscardingTrackOutput()
            override fun endTracks() = Unit
            override fun seekMap(seekMap: SeekMap) {
                foundSeekMap = seekMap
            }
        }

        val dataSource = FileDataSource()
        dataSource.open(DataSpec(uri))
        var chosenName = "none"
        var lastRes = -999
        var loops = 0
        var seeks = 0
        try {
            val length = file.length()
            var input = DefaultExtractorInput(dataSource, 0L, length)
            val chosen = extractors.firstOrNull { extractor ->
                input.resetPeekPosition()
                extractor.sniff(input)
            } ?: return ParseResult(null, "no extractor sniffed ${file.name} from ${extractors.map { it.javaClass.simpleName }}")
            chosenName = chosen.javaClass.simpleName
            input.resetPeekPosition()
            chosen.init(output)
            val posHolder = PositionHolder()
            while (foundSeekMap == null && loops < 4000) {
                val res = chosen.read(input, posHolder)
                lastRes = res
                if (res == Extractor.RESULT_END_OF_INPUT) break
                if (res == Extractor.RESULT_SEEK) {
                    seeks++
                    dataSource.close()
                    dataSource.open(DataSpec(uri, posHolder.position, C.LENGTH_UNSET.toLong()))
                    input = DefaultExtractorInput(dataSource, posHolder.position, length)
                }
                loops++
            }
            chosen.release()
        } finally {
            runCatching { dataSource.close() }
        }
        return ParseResult(foundSeekMap, "extractor=$chosenName loops=$loops seeks=$seeks lastRes=$lastRes")
    }
}
