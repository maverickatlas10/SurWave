package com.example

import android.media.AudioDeviceInfo
import com.example.data.model.AudioOutputBucket
import com.example.data.model.DeviceEqProfile
import com.example.data.model.EqPresets
import com.example.data.model.EqualizerState
import com.example.data.model.LyricLine
import com.example.data.model.LyricsSyncOffset
import com.example.data.util.LrcParser
import com.example.playback.AdaptiveBufferPolicy
import com.example.playback.AudioOutputRouter
import com.example.playback.EqualPowerCrossfade
import com.example.playback.ShakeToExtendDetector
import com.example.playback.SleepTimerFade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProAudioFeaturesTest {

    @Test
    fun deviceEqProfile_roundTripSerialization_andMalformedFallback() {
        val original = EqualizerState(
            enabled = true,
            presetId = "bass_booster",
            bandLevelsMb = listOf(400, 350, 200, 100, 0, -50, 50, 100, 150, 200),
            bassBoost = 450,
            virtualizer = 250
        )
        val profile = DeviceEqProfile.fromEqualizerState(original)
        val encoded = profile.serialize()
        val decoded = DeviceEqProfile.deserialize(encoded)
        assertNotNull(decoded)
        assertEquals(profile, decoded)

        val restored = decoded!!.toEqualizerState(original)
        assertEquals(true, restored.enabled)
        assertEquals("bass_booster", restored.presetId)
        assertEquals(EqPresets.normalizeToTen(original.bandLevelsMb), restored.bandLevelsMb)
        assertEquals(450, restored.bassBoost)
        assertEquals(250, restored.virtualizer)

        assertNull(DeviceEqProfile.deserialize(""))
        assertNull(DeviceEqProfile.deserialize("corrupt|data"))
    }

    @Test
    fun audioOutputRouter_classifiesPriorityCorrectly() {
        assertEquals(
            AudioOutputBucket.SPEAKER,
            AudioOutputRouter.classifyDeviceTypes(emptyList())
        )
        assertEquals(
            AudioOutputBucket.SPEAKER,
            AudioOutputRouter.classifyDeviceTypes(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))
        )
        assertEquals(
            AudioOutputBucket.WIRED,
            AudioOutputRouter.classifyDeviceTypes(
                listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
            )
        )
        assertEquals(
            AudioOutputBucket.WIRED,
            AudioOutputRouter.classifyDeviceTypes(listOf(AudioDeviceInfo.TYPE_USB_HEADSET))
        )
        assertEquals(
            AudioOutputBucket.BLUETOOTH,
            AudioOutputRouter.classifyDeviceTypes(
                listOf(AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
            )
        )
        assertEquals(
            AudioOutputBucket.BLUETOOTH,
            AudioOutputRouter.classifyDeviceTypes(listOf(AudioDeviceInfo.TYPE_BLE_HEADSET))
        )
    }

    @Test
    fun equalPowerCrossfade_gainsMaintainConstantPower() {
        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { progress ->
            val (outGain, inGain) = EqualPowerCrossfade.computeGains(progress)
            val totalPower = outGain * outGain + inGain * inGain
            assertEquals("Expected constant power at $progress", 1.0f, totalPower, 0.001f)
        }
        val (startOut, startIn) = EqualPowerCrossfade.computeGains(0f)
        assertEquals(1f, startOut, 0.001f)
        assertEquals(0f, startIn, 0.001f)

        val (endOut, endIn) = EqualPowerCrossfade.computeGains(1f)
        assertEquals(0f, endOut, 0.001f)
        assertEquals(1f, endIn, 0.001f)

        assertEquals(3, EqualPowerCrossfade.effectiveManualDurationSec(0))
        assertEquals(6, EqualPowerCrossfade.effectiveManualDurationSec(6))
        assertEquals(8, EqualPowerCrossfade.effectiveManualDurationSec(12))
    }

    @Test
    fun equalPowerCrossfade_autoTriggerGuards() {
        assertTrue(
            EqualPowerCrossfade.shouldAutoCrossfade(
                durationSec = 4,
                positionMs = 176_000L,
                totalDurationMs = 180_000L,
                repeatOne = false,
                abRepeatActive = false,
                sleepEndOfTrack = false
            )
        )
        assertFalse(
            EqualPowerCrossfade.shouldAutoCrossfade(
                durationSec = 0, // gapless
                positionMs = 176_000L,
                totalDurationMs = 180_000L,
                repeatOne = false,
                abRepeatActive = false,
                sleepEndOfTrack = false
            )
        )
        assertFalse(
            EqualPowerCrossfade.shouldAutoCrossfade(
                durationSec = 4,
                positionMs = 176_000L,
                totalDurationMs = 180_000L,
                repeatOne = true,
                abRepeatActive = false,
                sleepEndOfTrack = false
            )
        )
        assertFalse(
            EqualPowerCrossfade.shouldAutoCrossfade(
                durationSec = 4,
                positionMs = 176_000L,
                totalDurationMs = 180_000L,
                repeatOne = false,
                abRepeatActive = true,
                sleepEndOfTrack = false
            )
        )
        assertFalse(
            EqualPowerCrossfade.shouldAutoCrossfade(
                durationSec = 4,
                positionMs = 176_000L,
                totalDurationMs = 180_000L,
                repeatOne = false,
                abRepeatActive = false,
                sleepEndOfTrack = true
            )
        )
        assertFalse(
            EqualPowerCrossfade.shouldAutoCrossfade(
                durationSec = 4,
                positionMs = 5_000L,
                totalDurationMs = 6_000L, // too short
                repeatOne = false,
                abRepeatActive = false,
                sleepEndOfTrack = false
            )
        )
    }

    @Test
    fun lyricsSyncOffset_clampsFormatsAndShiftsActiveLine() {
        assertEquals(LyricsSyncOffset.MAX_OFFSET_MS, LyricsSyncOffset.clamp(25_000L))
        assertEquals(-LyricsSyncOffset.MAX_OFFSET_MS, LyricsSyncOffset.clamp(-25_000L))
        assertEquals(300L, LyricsSyncOffset.step(200L, LyricsSyncOffset.STEP_MS))
        assertEquals("0.0s", LyricsSyncOffset.formatLabel(0L))
        assertEquals("+0.3s", LyricsSyncOffset.formatLabel(300L))
        assertEquals("-1.2s", LyricsSyncOffset.formatLabel(-1200L))

        val lines = listOf(
            LyricLine(0L, "Intro"),
            LyricLine(5_000L, "Verse 1"),
            LyricLine(10_000L, "Chorus")
        )
        assertEquals(1, LrcParser.activeLineIndex(lines, 5_200L))
        assertEquals(0, LrcParser.activeLineIndex(lines, 5_200L - 400L))
        assertEquals(2, LrcParser.activeLineIndex(lines, 9_800L + 300L))
    }

    @Test
    fun adaptiveBufferPolicy_switchesBetweenLowLatencyAndBatterySaver() {
        assertEquals(
            AdaptiveBufferPolicy.BufferTier.LOW_LATENCY,
            AdaptiveBufferPolicy.resolveTier(
                enabled = false,
                screenInteractive = false,
                lastEqTouchMs = 0L,
                nowMs = 10_000L
            )
        )
        assertEquals(
            AdaptiveBufferPolicy.BufferTier.LOW_LATENCY,
            AdaptiveBufferPolicy.resolveTier(
                enabled = true,
                screenInteractive = true,
                lastEqTouchMs = 0L,
                nowMs = 10_000L
            )
        )
        assertEquals(
            AdaptiveBufferPolicy.BufferTier.LOW_LATENCY,
            AdaptiveBufferPolicy.resolveTier(
                enabled = true,
                screenInteractive = false,
                lastEqTouchMs = 7_500L, // within 4s window
                nowMs = 10_000L
            )
        )
        assertEquals(
            AdaptiveBufferPolicy.BufferTier.BATTERY_SAVER,
            AdaptiveBufferPolicy.resolveTier(
                enabled = true,
                screenInteractive = false,
                lastEqTouchMs = 5_000L, // idle past 4s window
                nowMs = 10_000L
            )
        )
        assertEquals(32, AdaptiveBufferPolicy.dspControlStride(AdaptiveBufferPolicy.BufferTier.LOW_LATENCY))
        assertEquals(256, AdaptiveBufferPolicy.dspControlStride(AdaptiveBufferPolicy.BufferTier.BATTERY_SAVER))
    }

    @Test
    fun sleepTimerFade_producesSmoothMonotonicPerceptualCurve() {
        assertEquals(1.0f, SleepTimerFade.computeFadeGain(15_000L), 0.001f)
        assertEquals(1.0f, SleepTimerFade.computeFadeGain(10_000L), 0.001f)
        val mid = SleepTimerFade.computeFadeGain(5_000L)
        assertTrue("Expected perceptual mid fade ~0.33, got $mid", mid in 0.28f..0.38f)
        assertEquals(0.0f, SleepTimerFade.computeFadeGain(0L), 0.001f)
        assertEquals(0.0f, SleepTimerFade.computeFadeGain(-500L), 0.001f)
        assertTrue(SleepTimerFade.computeFadeGain(8_000L) > SleepTimerFade.computeFadeGain(3_000L))
    }

    @Test
    fun shakeToExtendDetector_rejectsNoiseAndTriggersOnDoublePeakWithCooldown() {
        val detector = ShakeToExtendDetector()
        // First sample seeds gravity baseline; steady gravity never triggers
        assertFalse(detector.onSample(0f, 9.81f, 0f, 1_000L))
        assertFalse(detector.onSample(0f, 9.81f, 0f, 1_100L))
        assertFalse(detector.onSample(0f, 9.81f, 0f, 1_200L))

        // Single sharp bump should not trigger
        assertFalse(detector.onSample(22f, 9.81f, 0f, 2_000L))
        assertFalse(detector.onSample(0f, 9.81f, 0f, 2_100L))
        assertFalse(detector.onSample(0f, 9.81f, 0f, 2_900L))

        // Two deliberate peaks within 700ms trigger once
        assertFalse(detector.onSample(22f, 9.81f, 0f, 4_000L))
        assertFalse(detector.onSample(0f, 9.81f, 0f, 4_120L))
        assertTrue(detector.onSample(-24f, 9.81f, 0f, 4_260L))

        // Immediate follow-up peaks blocked by 4s cooldown
        assertFalse(detector.onSample(26f, 9.81f, 0f, 4_400L))
        assertFalse(detector.onSample(0f, 9.81f, 0f, 4_520L))
        assertFalse(detector.onSample(26f, 9.81f, 0f, 4_650L))

        // After cooldown expires, deliberate shake triggers again
        assertFalse(detector.onSample(26f, 9.81f, 0f, 9_000L))
        assertFalse(detector.onSample(0f, 9.81f, 0f, 9_120L))
        assertTrue(detector.onSample(-26f, 9.81f, 0f, 9_260L))
    }
}
