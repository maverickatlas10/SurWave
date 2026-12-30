package com.example.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-precision 64-bit Transposed Direct Form II biquad filter following
 * Robert Bristow-Johnson's Audio EQ Cookbook.
 *
 * All math runs in IEEE-754 Double to eliminate quantization noise and limit-cycle
 * instability at low frequencies (31 Hz @ 48 kHz / 96 kHz).
 */
class BiquadCoeffs(
    @JvmField var b0: Double = 1.0,
    @JvmField var b1: Double = 0.0,
    @JvmField var b2: Double = 0.0,
    @JvmField var a1: Double = 0.0,
    @JvmField var a2: Double = 0.0
) {
    fun setIdentity() {
        b0 = 1.0
        b1 = 0.0
        b2 = 0.0
        a1 = 0.0
        a2 = 0.0
    }

    fun setPeakingEq(sampleRate: Double, centerHz: Double, gainDb: Double, q: Double) {
        if (sampleRate <= 0.0 || kotlin.math.abs(gainDb) < 1e-4) {
            setIdentity()
            return
        }
        val fc = centerHz.coerceIn(10.0, sampleRate * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * fc / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.1))

        val rawB0 = 1.0 + alpha * a
        val rawB1 = -2.0 * cosW0
        val rawB2 = 1.0 - alpha * a
        val rawA0 = 1.0 + alpha / a
        val rawA1 = -2.0 * cosW0
        val rawA2 = 1.0 - alpha / a

        val invA0 = 1.0 / rawA0
        b0 = rawB0 * invA0
        b1 = rawB1 * invA0
        b2 = rawB2 * invA0
        a1 = rawA1 * invA0
        a2 = rawA2 * invA0
    }

    fun setLowShelf(sampleRate: Double, cutoffHz: Double, gainDb: Double, q: Double = 0.70710678) {
        if (sampleRate <= 0.0 || kotlin.math.abs(gainDb) < 1e-4) {
            setIdentity()
            return
        }
        val fc = cutoffHz.coerceIn(10.0, sampleRate * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * fc / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q.coerceAtLeast(0.1))
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val rawB0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val rawB1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
        val rawB2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val rawA0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        val rawA1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
        val rawA2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha

        val invA0 = 1.0 / rawA0
        b0 = rawB0 * invA0
        b1 = rawB1 * invA0
        b2 = rawB2 * invA0
        a1 = rawA1 * invA0
        a2 = rawA2 * invA0
    }

    fun setHighShelf(sampleRate: Double, cutoffHz: Double, gainDb: Double, q: Double = 0.70710678) {
        if (sampleRate <= 0.0 || kotlin.math.abs(gainDb) < 1e-4) {
            setIdentity()
            return
        }
        val fc = cutoffHz.coerceIn(10.0, sampleRate * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * fc / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q.coerceAtLeast(0.1))
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val rawB0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val rawB1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
        val rawB2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val rawA0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        val rawA1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
        val rawA2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha

        val invA0 = 1.0 / rawA0
        b0 = rawB0 * invA0
        b1 = rawB1 * invA0
        b2 = rawB2 * invA0
        a1 = rawA1 * invA0
        a2 = rawA2 * invA0
    }

    fun setHighPass(sampleRate: Double, cutoffHz: Double, q: Double = 0.70710678) {
        if (sampleRate <= 0.0) {
            setIdentity()
            return
        }
        val fc = cutoffHz.coerceIn(10.0, sampleRate * 0.45)
        val w0 = 2.0 * PI * fc / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.1))

        val rawB0 = (1.0 + cosW0) * 0.5
        val rawB1 = -(1.0 + cosW0)
        val rawB2 = (1.0 + cosW0) * 0.5
        val rawA0 = 1.0 + alpha
        val rawA1 = -2.0 * cosW0
        val rawA2 = 1.0 - alpha

        val invA0 = 1.0 / rawA0
        b0 = rawB0 * invA0
        b1 = rawB1 * invA0
        b2 = rawB2 * invA0
        a1 = rawA1 * invA0
        a2 = rawA2 * invA0
    }

    fun setLowPass(sampleRate: Double, cutoffHz: Double, q: Double = 0.70710678) {
        if (sampleRate <= 0.0) {
            setIdentity()
            return
        }
        val fc = cutoffHz.coerceIn(10.0, sampleRate * 0.45)
        val w0 = 2.0 * PI * fc / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.1))

        val rawB0 = (1.0 - cosW0) * 0.5
        val rawB1 = 1.0 - cosW0
        val rawB2 = (1.0 - cosW0) * 0.5
        val rawA0 = 1.0 + alpha
        val rawA1 = -2.0 * cosW0
        val rawA2 = 1.0 - alpha

        val invA0 = 1.0 / rawA0
        b0 = rawB0 * invA0
        b1 = rawB1 * invA0
        b2 = rawB2 * invA0
        a1 = rawA1 * invA0
        a2 = rawA2 * invA0
    }

    /**
     * Exact squared magnitude response |H(e^(jw))|^2 at [freqHz].
     * Used for analytical peak-headroom calculation without any guesswork.
     */
    fun magnitudeSquaredAt(sampleRate: Double, freqHz: Double): Double {
        val w = 2.0 * PI * freqHz / sampleRate
        return magnitudeSquaredPrecomputed(cos(w), sin(w), cos(2.0 * w), sin(2.0 * w))
    }

    /**
     * Zero-trig squared magnitude response using precomputed unit-circle terms.
     * Eliminates sin/cos overhead inside the audio thread headroom sweep.
     */
    fun magnitudeSquaredPrecomputed(
        cosW: Double,
        sinW: Double,
        cos2W: Double,
        sin2W: Double
    ): Double {
        val numRe = b0 + b1 * cosW + b2 * cos2W
        val numIm = -(b1 * sinW + b2 * sin2W)
        val denRe = 1.0 + a1 * cosW + a2 * cos2W
        val denIm = -(a1 * sinW + a2 * sin2W)

        val numMag2 = numRe * numRe + numIm * numIm
        val denMag2 = (denRe * denRe + denIm * denIm).coerceAtLeast(1e-18)
        return numMag2 / denMag2
    }
}

/**
 * Per-channel Transposed Direct Form II state pair for one biquad section.
 */
class BiquadState(
    @JvmField var z1: Double = 0.0,
    @JvmField var z2: Double = 0.0
) {
    fun reset() {
        z1 = 0.0
        z2 = 0.0
    }

    @Suppress("NOTHING_TO_INLINE")
    inline fun process(x: Double, c: BiquadCoeffs): Double {
        val y = c.b0 * x + z1
        var nz1 = c.b1 * x - c.a1 * y + z2
        var nz2 = c.b2 * x - c.a2 * y
        if (nz1 > -1e-24 && nz1 < 1e-24) nz1 = 0.0
        if (nz2 > -1e-24 && nz2 < 1e-24) nz2 = 0.0
        z1 = nz1
        z2 = nz2
        return y
    }
}
