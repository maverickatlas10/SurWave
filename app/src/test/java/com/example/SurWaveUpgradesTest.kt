package com.example

import android.content.Context
import android.widget.RemoteViews
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AudioBookmarkStore
import com.example.data.local.QueuePersistenceStore
import com.example.data.local.SavedQueueSnapshot
import com.example.data.model.AudioBookmark
import com.example.data.model.LibraryFilterHelper
import com.example.data.model.RepeatModeState
import com.example.playback.LiquidCrystalCardRenderer
import com.example.playback.AlbumArtworkStyleHelper
import com.example.playback.SurWaveDspAudioProcessor
import com.example.playback.SurWaveWidgetProvider
import com.example.playback.SurWaveWidgetSnapshot
import com.example.playback.VideoPipController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SurWaveUpgradesTest {

    @Test
    fun libraryFilterHelper_filtersDurationAndFoldersIncludingSubfolders() {
        assertTrue(LibraryFilterHelper.shouldIncludeTrack(45_000L, "/Music/Rock", 30, emptySet()))
        assertFalse(LibraryFilterHelper.shouldIncludeTrack(12_000L, "/Music/Rock", 30, emptySet()))
        assertFalse(
            LibraryFilterHelper.shouldIncludeTrack(
                durationMs = 200_000L,
                folderPath = "/storage/emulated/0/WhatsApp/Media/WhatsApp Audio",
                minDurationSec = 0,
                excludedFolders = setOf("/storage/emulated/0/whatsapp")
            )
        )
        assertTrue(
            LibraryFilterHelper.shouldIncludeTrack(
                durationMs = 200_000L,
                folderPath = "/storage/emulated/0/Music/FLAC",
                minDurationSec = 0,
                excludedFolders = setOf("/storage/emulated/0/WhatsApp")
            )
        )
        assertEquals("C", LibraryFilterHelper.formatStereoBalanceLabel(0.01f))
        assertEquals("L 50%", LibraryFilterHelper.formatStereoBalanceLabel(-0.5f))
        assertEquals("R 75%", LibraryFilterHelper.formatStereoBalanceLabel(0.75f))
    }

    @Test
    fun audioBookmarkStore_roundTripsJsonAndDeduplicatesNearSamePosition() {
        val raw = AudioBookmarkStore.encodeBookmarksJson(
            mapOf(
                "t1" to listOf(
                    AudioBookmark("b2", "t1", 90_000L, "Bridge", 2L),
                    AudioBookmark("b1", "t1", 30_000L, "Chorus", 1L)
                )
            )
        )
        val parsed = AudioBookmarkStore.parseBookmarksJson(raw)
        assertEquals(2, parsed["t1"]?.size)
        assertEquals("Chorus", parsed["t1"]?.first()?.label)
        assertTrue(AudioBookmarkStore.isLongTrack(12 * 60_000L))
        assertFalse(AudioBookmarkStore.isLongTrack(4 * 60_000L))
    }

    @Test
    fun queuePersistenceStore_roundTripsAndPrunesDeletedTracks() {
        val snap = SavedQueueSnapshot(
            trackIds = listOf("a", "b", "c", "d"),
            activeIndex = 2,
            shuffleEnabled = true,
            shuffleOrder = listOf("c", "a", "d"),
            repeatMode = RepeatModeState.ALL,
            positionMs = 45_000L,
            savedAtMs = 1000L
        )
        val decoded = QueuePersistenceStore.decodeSnapshot(QueuePersistenceStore.encodeSnapshot(snap))
        assertNotNull(decoded)
        assertEquals(listOf("a", "b", "c", "d"), decoded!!.trackIds)
        assertEquals(2, decoded.activeIndex)
        assertEquals(RepeatModeState.ALL, decoded.repeatMode)

        val pruned = QueuePersistenceStore.pruneMissingTracks(decoded, setOf("b", "c", "d"))
        assertNotNull(pruned)
        assertEquals(listOf("b", "c", "d"), pruned!!.trackIds)
        assertEquals(1, pruned.activeIndex) // "c" shifted cleanly from index 2 to 1
        assertEquals(45_000L, pruned.positionMs)

        val allGone = QueuePersistenceStore.pruneMissingTracks(decoded, emptySet())
        assertNull(allGone)
    }

    @Test
    fun dspProcessor_monoDownmixAndStereoBalanceWorkWithoutEqEnabled() {
        val dsp = SurWaveDspAudioProcessor()
        dsp.updateOutputChannelParams(stereoBalance = 0.0, monoDownmix = true, loudnessNormEnabled = false)
        // Stereo frame: L = 0.6, R = 0.2 -> Mono should average to 0.4 on both channels
        val monoInput = FloatArray(256 * 2) { idx -> if (idx % 2 == 0) 0.6f else 0.2f }
        val monoOut = dsp.processFloatArrayForTest(48_000, 2, monoInput)
        val lastL = monoOut[monoOut.size - 2]
        val lastR = monoOut[monoOut.size - 1]
        assertTrue("Mono L/R should match: L=$lastL R=$lastR", abs(lastL - lastR) < 0.002f)
        assertTrue("Mono level should average ~0.4: got $lastL", abs(lastL - 0.4f) < 0.01f)

        // Stereo balance full Left -> R should attenuate close to 0 while L stays intact
        val balDsp = SurWaveDspAudioProcessor()
        balDsp.updateOutputChannelParams(stereoBalance = -1.0, monoDownmix = false, loudnessNormEnabled = false)
        val balInput = FloatArray(256 * 2) { 0.5f }
        val balOut = balDsp.processFloatArrayForTest(48_000, 2, balInput)
        val bl = balOut[balOut.size - 2]
        val br = balOut[balOut.size - 1]
        assertTrue("Left should remain near 0.5: got $bl", abs(bl - 0.5f) < 0.02f)
        assertTrue("Right should be attenuated near 0: got $br", abs(br) < 0.02f)
    }

    @Test
    fun dspProcessor_loudnessNormalizationStaysBoundedAndSafe() {
        val dsp = SurWaveDspAudioProcessor()
        dsp.updateOutputChannelParams(stereoBalance = 0.0, monoDownmix = false, loudnessNormEnabled = true)
        val hotInput = FloatArray(2048 * 2) { 0.95f }
        val out = dsp.processFloatArrayForTest(48_000, 2, hotInput)
        assertTrue("Output must never clip above 1.0", out.all { abs(it) <= 1.0f })
    }

    @Test
    fun videoPipController_clampsAspectRatioWithinAndroidLimits() {
        val wide = VideoPipController.computeSafeAspectRatio(5000, 1000)
        assertEquals(2.39f, wide.toFloat(), 0.02f)
        val tall = VideoPipController.computeSafeAspectRatio(1000, 5000)
        assertEquals(0.42f, tall.toFloat(), 0.02f)
        val standard = VideoPipController.computeSafeAspectRatio(1920, 1080)
        assertEquals(1.77f, standard.toFloat(), 0.02f)
    }

    @Test
    fun widgetProvider_buildsDynamicGlassRemoteViewsAcrossAllTiersAndThemesWithinBinderBudget() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val styled = AlbumArtworkStyleHelper.getOrCreateDefaultStyle()
        val thumb = LiquidCrystalCardRenderer.getOrRenderNotifThumb(styled)

        val expectedLayouts = mapOf(
            com.example.playback.WidgetSizeTier.COMPACT to R.layout.widget_surwave_compact,
            com.example.playback.WidgetSizeTier.STANDARD to R.layout.widget_liquid_crystal,
            com.example.playback.WidgetSizeTier.LARGE to R.layout.widget_surwave_large
        )

        expectedLayouts.forEach { (tier, layoutId) ->
            listOf(true, false).forEach { isDark ->
                val views: RemoteViews = SurWaveWidgetProvider.buildWidgetRemoteViews(
                    context = ctx,
                    snapshot = SurWaveWidgetSnapshot(
                        title = "Midnight Horizon",
                        artist = "SurWave Artist",
                        artworkUri = null,
                        isPlaying = true,
                        positionMs = 60_000L,
                        durationMs = 180_000L
                    ),
                    sizeTier = tier,
                    isDark = isDark
                )
                assertNotNull(views)
                assertEquals(layoutId, views.layoutId)

                val tokens = com.example.playback.WidgetGlassRenderer.computeThemeTokens(styled, isDark)
                val bg = com.example.playback.WidgetGlassRenderer.getOrRenderGlassBackdrop(styled, tier, isDark)
                val bar = com.example.playback.WidgetGlassRenderer.getOrRenderProgressBar(333, tokens)
                val disc = com.example.playback.WidgetGlassRenderer.getOrRenderPlayDisc(tokens)

                // Corners must remain cleanly masked transparent for launcher rounded cards
                assertEquals(0, android.graphics.Color.alpha(bg.getPixel(0, 0)))
                assertTrue("Backdrop cache should reuse identical instance", bg === com.example.playback.WidgetGlassRenderer.getOrRenderGlassBackdrop(styled, tier, isDark))

                val totalBytes = bg.allocationByteCount +
                    thumb.allocationByteCount +
                    bar.allocationByteCount +
                    disc.allocationByteCount
                assertTrue(
                    "Widget ${tier.name} (dark=$isDark) bitmap payload ($totalBytes) must stay <= 450 KB",
                    totalBytes <= 450_000
                )
            }
        }
    }

    @Test
    fun widgetGlassRenderer_adaptsSizeTiersAndThemeContrastAndUnknownDuration() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(
            com.example.playback.WidgetSizeTier.COMPACT,
            com.example.playback.WidgetSizeTier.resolve(260, 80)
        )
        assertEquals(
            com.example.playback.WidgetSizeTier.STANDARD,
            com.example.playback.WidgetSizeTier.resolve(280, 140)
        )
        assertEquals(
            com.example.playback.WidgetSizeTier.LARGE,
            com.example.playback.WidgetSizeTier.resolve(280, 220)
        )

        val styled = AlbumArtworkStyleHelper.getOrCreateDefaultStyle()
        val darkTokens = com.example.playback.WidgetGlassRenderer.computeThemeTokens(styled, isDark = true)
        val lightTokens = com.example.playback.WidgetGlassRenderer.computeThemeTokens(styled, isDark = false)
        assertTrue(
            "Dark theme title must be brighter than Light theme title",
            android.graphics.Color.red(darkTokens.titleColor) > android.graphics.Color.red(lightTokens.titleColor)
        )

        // Unknown duration & paused state should render cleanly without throwing
        val idleViews = SurWaveWidgetProvider.buildWidgetRemoteViews(
            context = ctx,
            snapshot = SurWaveWidgetSnapshot(
                title = "",
                artist = "",
                artworkUri = null,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L
            ),
            sizeTier = com.example.playback.WidgetSizeTier.STANDARD,
            isDark = true
        )
        assertNotNull(idleViews)
    }

    @Test
    fun widgetProvider_rootAndEqualizerIntentsDoNotCollide() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val rootIntent = SurWaveWidgetProvider.createOpenAppIntent(ctx, openEq = false)
        val eqIntent = SurWaveWidgetProvider.createOpenAppIntent(ctx, openEq = true)

        assertFalse(
            "Root and EQ intents must not match under Intent.filterEquals() to avoid PendingIntent collisions",
            rootIntent.filterEquals(eqIntent)
        )
        assertEquals(com.example.playback.PlaybackEngineBridge.ACTION_OPEN_EQUALIZER, eqIntent.action)
        assertTrue(eqIntent.getBooleanExtra(com.example.playback.PlaybackEngineBridge.EXTRA_OPEN_EQUALIZER, false))
        assertFalse(rootIntent.getBooleanExtra(com.example.playback.PlaybackEngineBridge.EXTRA_OPEN_EQUALIZER, false))
    }
}
