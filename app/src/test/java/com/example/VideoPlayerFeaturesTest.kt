package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.local.VideoResumeStore
import com.example.data.model.VideoAbRepeatState
import com.example.data.model.VideoScaleMode
import com.example.data.model.VideoTechMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VideoPlayerFeaturesTest {

    @Test
    fun videoScaleModes_cycleThroughAllSevenModes() {
        assertEquals(7, VideoScaleMode.entries.size)
        val seen = mutableListOf<VideoScaleMode>()
        var current = VideoScaleMode.FIT
        repeat(7) {
            seen.add(current)
            current = current.next()
        }
        assertEquals(
            listOf(
                VideoScaleMode.FIT,
                VideoScaleMode.FILL,
                VideoScaleMode.CROP,
                VideoScaleMode.STRETCH,
                VideoScaleMode.RATIO_16_9,
                VideoScaleMode.RATIO_4_3,
                VideoScaleMode.ORIGINAL
            ),
            seen
        )
        assertEquals(VideoScaleMode.FIT, current)
        assertEquals(VideoScaleMode.RATIO_16_9, VideoScaleMode.fromCode("16_9"))
        assertEquals(VideoScaleMode.FIT, VideoScaleMode.fromCode("unknown"))
    }

    @Test
    fun abRepeatState_cyclesAndLoopsAccurately() {
        var state = VideoAbRepeatState()
        assertFalse(state.isActive)
        assertNull(state.shouldLoopBack(10_000L))

        // Tap 1: set A at 10s
        state = state.nextStep(10_000L, 120_000L)
        assertEquals(10_000L, state.pointAMs)
        assertTrue(state.hasPointAOnly)
        assertFalse(state.isActive)

        // Tap 2: set B at 25s
        state = state.nextStep(25_000L, 120_000L)
        assertTrue(state.isActive)
        assertEquals(10_000L, state.pointAMs)
        assertEquals(25_000L, state.pointBMs)
        assertNull(state.shouldLoopBack(24_999L))
        assertEquals(10_000L, state.shouldLoopBack(25_000L))
        assertEquals(10_000L, state.shouldLoopBack(30_000L))

        // Tap 3: clear
        state = state.nextStep(18_000L, 120_000L)
        assertFalse(state.isActive)
        assertNull(state.pointAMs)
        assertNull(state.pointBMs)

        // Auto-swap when user sets B earlier than A
        val swapped = VideoAbRepeatState().nextStep(40_000L, 120_000L).nextStep(15_000L, 120_000L)
        assertEquals(15_000L, swapped.pointAMs)
        assertEquals(40_000L, swapped.pointBMs)
    }

    @Test
    fun videoTechMeta_formatsRealValuesWithoutFakePlaceholders() {
        val full = VideoTechMeta(
            width = 3840,
            height = 2160,
            bitrateBps = 18_500_000L,
            fileSizeBytes = 1_288_490_188L,
            formatLabel = "MP4"
        )
        assertEquals("4K", full.resolutionBadge)
        assertEquals("4K • 18.5Mbps • 1.20 GB", full.formatSummaryLine())

        val partial = VideoTechMeta(formatLabel = "MKV")
        assertEquals("MKV", partial.formatSummaryLine(fallbackFormat = "MKV"))
    }

    @Test
    fun videoResumeStore_persistsResumesAndClearsNearEnd() {
        val app = ApplicationProvider.getApplicationContext<SurWaveApp>()
        val key = "test_video_42"
        VideoResumeStore.clearPosition(app, key)
        assertEquals(0L, VideoResumeStore.getResumePosition(app, key))

        // Mid-video position persists
        VideoResumeStore.savePosition(app, key, positionMs = 45_000L, durationMs = 120_000L)
        assertEquals(45_000L, VideoResumeStore.getResumePosition(app, key))

        // Near-end position auto-clears so replay starts fresh
        VideoResumeStore.savePosition(app, key, positionMs = 118_500L, durationMs = 120_000L)
        assertEquals(0L, VideoResumeStore.getResumePosition(app, key))

        // Very early position (<1.5s) does not save
        VideoResumeStore.savePosition(app, key, positionMs = 800L, durationMs = 120_000L)
        assertEquals(0L, VideoResumeStore.getResumePosition(app, key))

        // Scale mode and loop persistence
        VideoResumeStore.saveScaleMode(app, VideoScaleMode.RATIO_4_3)
        assertEquals(VideoScaleMode.RATIO_4_3, VideoResumeStore.getScaleMode(app))
        VideoResumeStore.saveLoopEnabled(app, true)
        assertTrue(VideoResumeStore.getLoopEnabled(app))
    }

    @Test
    fun seekBarMapping_andVideoPermissionSelection_areAccurate() {
        val dur = 200_000L
        assertEquals(0L, com.example.ui.screens.fractionToSeekMs(0f, 320f, 10f, dur))
        assertEquals(0L, com.example.ui.screens.fractionToSeekMs(10f, 320f, 10f, dur))
        assertEquals(100_000L, com.example.ui.screens.fractionToSeekMs(160f, 320f, 10f, dur))
        assertEquals(200_000L, com.example.ui.screens.fractionToSeekMs(310f, 320f, 10f, dur))
        assertEquals(200_000L, com.example.ui.screens.fractionToSeekMs(999f, 320f, 10f, dur))

        val app = ApplicationProvider.getApplicationContext<SurWaveApp>()
        val scanner = com.example.data.source.MediaStoreAudioScanner(app)
        assertEquals(android.Manifest.permission.READ_MEDIA_VIDEO, scanner.requiredVideoPermission())
        assertTrue(scanner.requiredVideoPermissions().contains(android.Manifest.permission.READ_MEDIA_VIDEO))
        assertTrue(scanner.requiredVideoPermissions().contains(android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED))
    }

    @Test
    fun videoLibraryHelpers_andPartialPermissions_workCorrectly() {
        // 3-state permission resolution across Android versions
        assertEquals(
            com.example.data.source.VideoPermissionState.FULL,
            com.example.data.source.MediaStoreAudioScanner.resolveVideoPermissionState(
                sdkInt = 34, hasReadMediaVideo = true, hasVisualUserSelected = true, hasLegacyStorage = false
            )
        )
        assertEquals(
            com.example.data.source.VideoPermissionState.LIMITED,
            com.example.data.source.MediaStoreAudioScanner.resolveVideoPermissionState(
                sdkInt = 34, hasReadMediaVideo = false, hasVisualUserSelected = true, hasLegacyStorage = false
            )
        )
        assertEquals(
            com.example.data.source.VideoPermissionState.NONE,
            com.example.data.source.MediaStoreAudioScanner.resolveVideoPermissionState(
                sdkInt = 34, hasReadMediaVideo = false, hasVisualUserSelected = false, hasLegacyStorage = false
            )
        )
        assertEquals(
            com.example.data.source.VideoPermissionState.FULL,
            com.example.data.source.MediaStoreAudioScanner.resolveVideoPermissionState(
                sdkInt = 33, hasReadMediaVideo = true, hasVisualUserSelected = false, hasLegacyStorage = false
            )
        )
        assertEquals(
            com.example.data.source.VideoPermissionState.FULL,
            com.example.data.source.MediaStoreAudioScanner.resolveVideoPermissionState(
                sdkInt = 31, hasReadMediaVideo = false, hasVisualUserSelected = false, hasLegacyStorage = true
            )
        )

        // Orientation-aware resolution label (shorter side for portrait & landscape clips)
        assertEquals("4K", com.example.data.source.MediaStoreAudioScanner.computeVideoResolutionLabel(3840, 2160))
        assertEquals("1080P", com.example.data.source.MediaStoreAudioScanner.computeVideoResolutionLabel(1080, 1920))
        assertEquals("720P", com.example.data.source.MediaStoreAudioScanner.computeVideoResolutionLabel(1280, 720))
        assertEquals("360P", com.example.data.source.MediaStoreAudioScanner.computeVideoResolutionLabel(640, 360))
        assertEquals("240P", com.example.data.source.MediaStoreAudioScanner.computeVideoResolutionLabel(240, 426))

        // Metadata line formatting
        assertEquals(
            "1080P | 4:43",
            com.example.data.util.VideoLibraryHelpers.formatVideoMetaLine("1080P", "4:43")
        )
        assertEquals(
            "0:26",
            com.example.data.util.VideoLibraryHelpers.formatVideoMetaLine("HD", "0:26")
        )

        // Folder grouping and active folder filtering
        val v1 = com.example.data.model.VideoItem("v1", "Clip 1", "content://media/1", 10_000L, "MP4", "1080P")
        val v2 = com.example.data.model.VideoItem("v2", "Clip 2", "content://media/2", 20_000L, "MP4", "720P")
        val v3 = com.example.data.model.VideoItem("v3", "Clip 3", "content://media/3", 30_000L, "MP4", "480P")
        val folderMap = mapOf("v1" to "Camera", "v2" to "Camera", "v3" to "WhatsApp Video")

        val folders = com.example.data.util.VideoLibraryHelpers.buildFolderSummaries(listOf(v1, v2, v3), folderMap)
        assertEquals(2, folders.size)
        assertEquals("Camera", folders[0].name)
        assertEquals(2, folders[0].count)
        assertEquals("WhatsApp Video", folders[1].name)

        val camOnly = com.example.data.util.VideoLibraryHelpers.filterVideosByFolder(listOf(v1, v2, v3), "Camera", folderMap)
        assertEquals(listOf("v1", "v2"), camOnly.map { it.id })
        assertEquals(3, com.example.data.util.VideoLibraryHelpers.filterVideosByFolder(listOf(v1, v2, v3), null, folderMap).size)

        // Fast-scroll mapping
        assertEquals(1, com.example.data.util.VideoLibraryHelpers.fastScrollFractionToGridIndex(0f, 54, headerOffset = 1))
        assertEquals(54, com.example.data.util.VideoLibraryHelpers.fastScrollFractionToGridIndex(1f, 54, headerOffset = 1))
        assertEquals(27, com.example.data.util.VideoLibraryHelpers.fastScrollFractionToGridIndex(0.5f, 54, headerOffset = 1))
    }
}
