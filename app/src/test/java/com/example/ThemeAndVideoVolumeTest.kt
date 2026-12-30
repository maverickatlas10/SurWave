package com.example

import com.example.data.model.BuiltInWallpapers
import com.example.data.model.WallpaperCategory
import com.example.playback.SystemVolumeGateway
import com.example.playback.VideoVolumeMath
import com.example.playback.VideoVolumeSessionController
import com.example.ui.screens.VideoVolumeIsolation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeAndVideoVolumeTest {

    private class FakeVolumeGateway(
        var step: Int,
        val max: Int = 15,
        var fixed: Boolean = false,
        var allowWrite: Boolean = true
    ) : SystemVolumeGateway {
        var writeCount = 0
        val writes = mutableListOf<Int>()

        override fun maxStep(): Int = max
        override fun currentStep(): Int = step
        override fun isVolumeFixed(): Boolean = fixed
        override fun setStreamVolumeSilent(step: Int): Boolean {
            if (!allowWrite) return false
            writeCount++
            writes.add(step)
            this.step = step
            return true
        }
    }

    @Test
    fun builtInWallpapers_haveUniqueIdsAndValidResourceUris() {
        val all = BuiltInWallpapers.ALL
        assertTrue("Built-in wallpaper list must include extra wallpapers", all.size >= 5)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        all.forEach { wall ->
            val uri = wall.toUriString("com.aistudio.surwave.qmvrkx")
            assertEquals("android.resource://com.aistudio.surwave.qmvrkx/drawable/${wall.resName}", uri)
            assertTrue(wall.titleEn.isNotBlank())
            assertTrue(wall.titleBn.isNotBlank())
        }
    }

    @Test
    fun builtInWallpapers_categoriesAreNonEmpty() {
        BuiltInWallpapers.CATEGORIES.forEach { category ->
            val items = BuiltInWallpapers.filter(category)
            assertTrue("Category $category must not be empty", items.isNotEmpty())
            if (category != WallpaperCategory.ALL) {
                assertTrue(items.all { it.category == category })
            }
        }
    }

    @Test
    fun videoVolumeIsolation_clampsAndResetsToDeviceDefault() {
        assertEquals(0.0f, VideoVolumeIsolation.clamp(-0.5f), 0.0001f)
        assertEquals(0.35f, VideoVolumeIsolation.clamp(0.35f), 0.0001f)
        assertEquals(1.0f, VideoVolumeIsolation.clamp(1.8f), 0.0001f)
        assertEquals(1.0f, VideoVolumeIsolation.resetGain(), 0.0001f)
        assertEquals(VideoVolumeIsolation.DEVICE_MATCH_GAIN, VideoVolumeIsolation.resetGain(), 0.0001f)
    }

    @Test
    fun videoVolumeMath_producesExactEffectiveLoudnessAcrossAllSteps() {
        val max = 15
        val zero = VideoVolumeMath.calculateOutput(0f, max)
        assertEquals(0, zero.streamStep)
        assertEquals(0f, zero.playerGain, 0.0001f)

        val full = VideoVolumeMath.calculateOutput(1f, max)
        assertEquals(15, full.streamStep)
        assertEquals(1f, full.playerGain, 0.0001f)

        listOf(0.01f, 0.10f, 0.35f, 0.50f, 0.75f, 0.92f).forEach { target ->
            val out = VideoVolumeMath.calculateOutput(target, max)
            assertTrue("Audible target $target must raise stream step >= 1", out.streamStep >= 1)
            val effective = (out.streamStep.toFloat() / max.toFloat()) * out.playerGain
            assertEquals("Effective loudness must match $target", target, effective, 0.0005f)
        }
    }

    @Test
    fun videoVolumeSessionController_playsAudiblyFromZeroAndRestoresExactBaseline() {
        val gateway = FakeVolumeGateway(step = 0, max = 15)
        val controller = VideoVolumeSessionController(gateway)

        // Video opens matched to muted phone (0%)
        assertEquals(0f, controller.readDeviceFraction(), 0.0001f)
        assertFalse(controller.isOverrideActive())

        // Drag up to 50% -> raises hardware step cleanly & saves original 0 once
        val r1 = controller.applyVideoVolume(0.50f)
        assertTrue(r1.systemOverrideActive)
        assertFalse(r1.blockedBySystem)
        assertEquals(0, controller.savedBaselineStep())
        assertEquals(8, gateway.step)
        assertEquals(7.5f / 8f, r1.playerGain, 0.0005f)

        // Drag again to 80% -> MUST keep original baseline 0 (never overwrite with 8!)
        val r2 = controller.applyVideoVolume(0.80f)
        assertTrue(r2.systemOverrideActive)
        assertEquals(0, controller.savedBaselineStep())
        assertEquals(12, gateway.step)

        // Exit / new video / song start -> restores phone back to exact 0%
        assertTrue(controller.restoreBaseline())
        assertEquals(0, gateway.step)
        assertFalse(controller.isOverrideActive())
        assertNull(controller.savedBaselineStep())

        // Calling restore again is strictly idempotent (no extra write)
        val writesBefore = gateway.writeCount
        assertFalse(controller.restoreBaseline())
        assertEquals(writesBefore, gateway.writeCount)
    }

    @Test
    fun videoVolumeSessionController_restoresLouderBaselineAfterMutingInVideo() {
        val gateway = FakeVolumeGateway(step = 11, max = 15)
        val controller = VideoVolumeSessionController(gateway)

        val muted = controller.applyVideoVolume(0f)
        assertTrue(muted.systemOverrideActive)
        assertEquals(0, gateway.step)
        assertEquals(11, controller.savedBaselineStep())

        assertTrue(controller.restoreBaseline())
        assertEquals(11, gateway.step)
    }

    @Test
    fun videoVolumeSessionController_handlesFixedVolumeAndDndBlockGracefully() {
        val fixedGateway = FakeVolumeGateway(step = 0, max = 15, fixed = true)
        val fixedController = VideoVolumeSessionController(fixedGateway)
        val fixedRes = fixedController.applyVideoVolume(0.6f)
        assertTrue(fixedRes.blockedBySystem)
        assertFalse(fixedRes.systemOverrideActive)
        assertEquals(0, fixedGateway.writeCount)

        val dndGateway = FakeVolumeGateway(step = 0, max = 15, allowWrite = false)
        val dndController = VideoVolumeSessionController(dndGateway)
        val dndRes = dndController.applyVideoVolume(0.6f)
        assertTrue(dndRes.blockedBySystem)
        assertNull(dndController.savedBaselineStep())
        assertFalse(dndController.restoreBaseline())
    }
}
