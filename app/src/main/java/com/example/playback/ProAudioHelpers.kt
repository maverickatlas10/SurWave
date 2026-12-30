package com.example.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure, unit-testable equal-power crossfade math (cos² + sin² = 1.0) so perceived loudness
 * stays balanced across track transitions with zero middle dip.
 */
object EqualPowerCrossfade {
    const val MIN_DURATION_SEC = 0
    const val MAX_DURATION_SEC = 8
    const val DEFAULT_MANUAL_TRIGGER_SEC = 3

    /**
     * Returns (outgoingGain, incomingGain) in [0f..1f] for normalized progress [0f..1f].
     */
    fun computeGains(progress: Float): Pair<Float, Float> {
        val p = progress.coerceIn(0f, 1f).toDouble()
        val angle = p * (PI / 2.0)
        return cos(angle).toFloat().coerceIn(0f, 1f) to sin(angle).toFloat().coerceIn(0f, 1f)
    }

    fun effectiveManualDurationSec(configuredSec: Int): Int {
        val safe = configuredSec.coerceIn(MIN_DURATION_SEC, MAX_DURATION_SEC)
        return if (safe == 0) DEFAULT_MANUAL_TRIGGER_SEC else safe
    }

    fun shouldAutoCrossfade(
        durationSec: Int,
        positionMs: Long,
        totalDurationMs: Long,
        repeatOne: Boolean,
        abRepeatActive: Boolean,
        sleepEndOfTrack: Boolean
    ): Boolean {
        val safeSec = durationSec.coerceIn(MIN_DURATION_SEC, MAX_DURATION_SEC)
        if (safeSec <= 0 || repeatOne || abRepeatActive || sleepEndOfTrack) return false
        val fadeMs = safeSec * 1_000L
        if (totalDurationMs <= fadeMs + 2_000L) return false
        val remainingMs = totalDurationMs - positionMs.coerceAtLeast(0L)
        return remainingMs in 150L..fadeMs
    }
}

/**
 * Zero-glitch two-tier Adaptive Battery Audio Buffer policy:
 * - Screen ON or recent EQ slider interaction -> LOW_LATENCY (32-frame DSP stride, 35–75 ms PCM ring)
 * - Screen OFF and EQ idle -> BATTERY_SAVER (256-frame DSP stride immediately, 180–250 ms PCM ring on next configure)
 */
object AdaptiveBufferPolicy {
    enum class BufferTier {
        LOW_LATENCY,
        BATTERY_SAVER
    }

    const val LOW_LATENCY_MIN_US = 35_000
    const val LOW_LATENCY_MAX_US = 75_000
    const val BATTERY_SAVER_MIN_US = 180_000
    const val BATTERY_SAVER_MAX_US = 250_000

    const val DSP_STRIDE_ACTIVE = 32
    const val DSP_STRIDE_BATTERY = 256
    const val RECENT_EQ_TOUCH_WINDOW_MS = 4_000L

    fun resolveTier(
        enabled: Boolean,
        screenInteractive: Boolean,
        lastEqTouchMs: Long,
        nowMs: Long
    ): BufferTier {
        if (!enabled || screenInteractive) return BufferTier.LOW_LATENCY
        if (lastEqTouchMs > 0L && (nowMs - lastEqTouchMs) in 0L..RECENT_EQ_TOUCH_WINDOW_MS) {
            return BufferTier.LOW_LATENCY
        }
        return BufferTier.BATTERY_SAVER
    }

    fun dspControlStride(tier: BufferTier): Int = when (tier) {
        BufferTier.LOW_LATENCY -> DSP_STRIDE_ACTIVE
        BufferTier.BATTERY_SAVER -> DSP_STRIDE_BATTERY
    }

    fun pcmBufferDurationUs(tier: BufferTier): Pair<Int, Int> = when (tier) {
        BufferTier.LOW_LATENCY -> LOW_LATENCY_MIN_US to LOW_LATENCY_MAX_US
        BufferTier.BATTERY_SAVER -> BATTERY_SAVER_MIN_US to BATTERY_SAVER_MAX_US
    }
}

/**
 * Smooth perceptual 10-second sleep timer fade-out curve and extension constant.
 */
object SleepTimerFade {
    const val FADE_OUT_MS = 10_000L
    const val SHAKE_EXTEND_MS = 5L * 60_000L

    fun computeFadeGain(remainingMs: Long, fadeWindowMs: Long = FADE_OUT_MS): Float {
        if (fadeWindowMs <= 0L || remainingMs >= fadeWindowMs) return 1.0f
        if (remainingMs <= 0L) return 0.0f
        val linear = (remainingMs.toFloat() / fadeWindowMs.toFloat()).coerceIn(0f, 1f)
        // Perceptual curve eases loudness softly without an abrupt tail cutoff
        return linear.pow(1.6f).coerceIn(0.05f, 1.0f)
    }
}

/**
 * Pure high-pass gravity-filtered double-peak accelerometer shake detector.
 * Registered ONLY while a sleep timer countdown is actively running (zero idle sensor drain).
 */
class ShakeToExtendDetector(
    private val thresholdMps2: Float = 13.5f,
    private val peakWindowMs: Long = 700L,
    private val cooldownMs: Long = 4_000L,
    private val minPeaks: Int = 2
) {
    private var gravityX = 0f
    private var gravityY = 0f
    private var gravityZ = 0f
    private var initialized = false

    private var peakCount = 0
    private var firstPeakMs = 0L
    private var lastTriggerMs = 0L
    private var lastSampleAbove = false

    fun reset() {
        gravityX = 0f
        gravityY = 0f
        gravityZ = 0f
        initialized = false
        peakCount = 0
        firstPeakMs = 0L
        lastTriggerMs = 0L
        lastSampleAbove = false
    }

    /**
     * Feeds a raw accelerometer sample (m/s² including gravity). Returns true only on a
     * confirmed deliberate double-peak shake outside the cooldown window.
     */
    fun onSample(x: Float, y: Float, z: Float, timestampMs: Long): Boolean {
        if (!initialized) {
            gravityX = x
            gravityY = y
            gravityZ = z
            initialized = true
            return false
        }
        if (lastTriggerMs > 0L && (timestampMs - lastTriggerMs) < cooldownMs) {
            return false
        }

        val alpha = 0.8f
        gravityX = alpha * gravityX + (1f - alpha) * x
        gravityY = alpha * gravityY + (1f - alpha) * y
        gravityZ = alpha * gravityZ + (1f - alpha) * z

        val lx = x - gravityX
        val ly = y - gravityY
        val lz = z - gravityZ
        val linearAccel = sqrt(lx * lx + ly * ly + lz * lz)

        val isAbove = linearAccel >= thresholdMps2
        val isRisingEdge = isAbove && !lastSampleAbove
        lastSampleAbove = isAbove

        if (!isRisingEdge) return false

        if (peakCount == 0 || (timestampMs - firstPeakMs) > peakWindowMs) {
            peakCount = 1
            firstPeakMs = timestampMs
            return false
        }

        peakCount++
        if (peakCount >= minPeaks) {
            peakCount = 0
            firstPeakMs = 0L
            lastTriggerMs = timestampMs
            lastSampleAbove = false
            return true
        }
        return false
    }
}
