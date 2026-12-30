package com.example.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.data.model.EqPresets
import com.example.data.model.EqualizerState
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Immutable parameter snapshot written atomically by the UI/service thread
 * and read lock-free inside the real-time ExoPlayer audio rendering thread.
 */
data class DspTargetParams(
    val enabled: Boolean = false,
    val bandGainsDb: DoubleArray = DoubleArray(10) { 0.0 },
    val bassBoostStrength: Double = 0.0,  // 0.0 .. 1.0
    val virtualizerStrength: Double = 0.0, // 0.0 .. 1.0
    val stereoBalance: Double = 0.0,       // -1.0 (full L) .. 0.0 (center) .. +1.0 (full R)
    val monoDownmix: Boolean = false,
    val loudnessNormEnabled: Boolean = false
) {
    val isEffectivelyFlat: Boolean
        get() = bassBoostStrength <= 1e-4 &&
            virtualizerStrength <= 1e-4 &&
            bandGainsDb.all { abs(it) <= 1e-3 }

    val hasPostChannelProcessing: Boolean
        get() = monoDownmix || abs(stereoBalance) > 1e-3 || loudnessNormEnabled

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DspTargetParams) return false
        return enabled == other.enabled &&
            bassBoostStrength == other.bassBoostStrength &&
            virtualizerStrength == other.virtualizerStrength &&
            stereoBalance == other.stereoBalance &&
            monoDownmix == other.monoDownmix &&
            loudnessNormEnabled == other.loudnessNormEnabled &&
            bandGainsDb.contentEquals(other.bandGainsDb)
    }

    override fun hashCode(): Int {
        var result = enabled.hashCode()
        result = 31 * result + bandGainsDb.contentHashCode()
        result = 31 * result + bassBoostStrength.hashCode()
        result = 31 * result + virtualizerStrength.hashCode()
        result = 31 * result + stereoBalance.hashCode()
        result = 31 * result + monoDownmix.hashCode()
        result = 31 * result + loudnessNormEnabled.hashCode()
        return result
    }
}

/**
 * Studio-grade, device-independent 10-band biquad DSP audio engine plugged directly
 * into ExoPlayer's [DefaultAudioSink].
 *
 * Processing graph (64-bit Double internal precision, zero allocations per audio buffer):
 *   Input PCM (16-bit Int or 32-bit Float)
 *     -> Analytical Headroom Preamp (proportional to measured worst-case curve peak)
 *     -> 10-Band Equalizer (31 Hz–16 kHz peaking Q=1.85 graphic bands for exact center-frequency gain)
 *     -> Tight Bass Boost (24 Hz rumble HPF + 90 Hz low-shelf 0..+9 dB, 40–150 Hz focus)
 *     -> Stereo 3D Surround (HPF'd Mid-Side widening keeping bass & vocals centered
 *                            + subtle decorrelated Haas-safe stereo ambience diffuser)
 *     -> Stereo-linked Soft-Knee Peak Limiter (-0.5 dBFS ceiling, unity below threshold)
 *     -> Smooth 18 ms Wet/Dry Bypass Crossfade (zero clicks/pops when toggling EQ ON/OFF)
 *     -> Output PCM (matching input encoding — no unnecessary resampling or conversion!)
 */
@OptIn(UnstableApi::class)
class SurWaveDspAudioProcessor : BaseAudioProcessor() {

    companion object {
        const val BAND_COUNT = 10
        const val MIN_GAIN_DB = -12.0
        const val MAX_GAIN_DB = 12.0
        const val PEAKING_Q = 1.85       // Tight ~0.77-octave bell for clean 10-band isolation with minimal bleed
        const val SHELF_Q = 0.78         // Crisp Butterworth shelf slope for 31 Hz & 16 kHz end bands
        const val BASS_SHELF_HZ = 90.0
        const val BASS_SHELF_Q = 0.78
        const val BASS_RUMBLE_HPF_HZ = 24.0
        const val BASS_MAX_BOOST_DB = 9.0
        const val SURROUND_HPF_HZ = 220.0
        const val SURROUND_AMBIENCE_HPF_HZ = 420.0
        const val SURROUND_AMBIENCE_LPF_HZ = 6200.0
        const val LIMITER_CEILING = 0.966050879 // -0.3 dBFS transparent safety guard
        const val CONTROL_BLOCK_FRAMES = 32     // 0.67 ms @ 48 kHz for instant audible slider response
        const val PARAM_SMOOTH_MS = 2.5         // Fast click/pop-free transition
        const val BYPASS_FADE_MS = 10.0         // Crisp pop-free EQ ON/OFF crossfade
        const val LIMITER_RELEASE_MS = 90.0
        const val LIMITER_ATTACK_MS = 0.8
        const val MAX_CHANNELS = 8
        private val FREQUENCIES_HZ = EqPresets.FREQUENCIES_10_HZ.map { it.toDouble() }.toDoubleArray()
        private val HEADROOM_SWEEP_FREQS: DoubleArray = run {
            val pts = ArrayList<Double>(42)
            val minLog = ln(20.0)
            val maxLog = ln(20_000.0)
            for (idx in 0 until 24) {
                pts.add(exp(minLog + (maxLog - minLog) * idx / 23.0))
            }
            // Include every exact EQ band center frequency so no narrow peak is underestimated
            for (hz in FREQUENCIES_HZ) pts.add(hz)
            pts.sort()
            pts.toDoubleArray()
        }
        private val HEADROOM_SWEEP_POINTS = HEADROOM_SWEEP_FREQS.size

        /**
         * Gentle safety headroom that prevents severe clipping while preserving natural loudness
         * and letting boosted bands genuinely rise (single +9 dB band -> only -1.5 dB global trim,
         * single +12 dB band -> only -2.25 dB trim; soft-knee limiter handles peaks transparently).
         */
        fun computeGentlePreampDb(maxGainDb: Double): Double =
            if (maxGainDb > 3.0) -min((maxGainDb - 3.0) * 0.25, 2.5) else 0.0
        private const val INT16_SCALE = 32768.0
        private const val INT16_INV_SCALE = 1.0 / 32768.0
        private const val INT16_MAX_SAMPLE = 32767.0
        private const val INT16_MIN_SAMPLE = -32768.0
    }

    @Volatile
    private var targetParams: DspTargetParams = DspTargetParams()

    // Cached audio stream configuration
    private var sampleRateHz: Double = 48_000.0
    private var channelCount: Int = 2
    private var encoding: Int = C.ENCODING_PCM_16BIT

    // Smoothed live DSP parameters (audio thread only)
    private val currentBandGainsDb = DoubleArray(BAND_COUNT) { 0.0 }
    private var currentBassStrength = 0.0
    private var currentVirtStrength = 0.0
    private var currentPreampLinear = 1.0
    private var currentWetMix = 0.0
    private var currentBalance = 0.0
    private var currentLoudnessGain = 1.0
    private var rmsEnergy = 0.04 // ~0.2 RMS (-14 dBFS) initial neutral seed
    private var rmsCoeff = 0.0005
    private var loudnessGainSmoothCoeff = 0.0002

    // Pre-allocated biquad coefficient banks (audio thread only)
    private val eqCoeffs = Array(BAND_COUNT) { BiquadCoeffs() }
    private val bassHpfCoeffs = BiquadCoeffs()
    private val bassShelfCoeffs = BiquadCoeffs()
    private val sideHpfCoeffs = BiquadCoeffs()
    private val ambHpfCoeffs = BiquadCoeffs()
    private val ambLpfCoeffs = BiquadCoeffs()

    // Precomputed unit-circle trig tables for the 64-point log headroom sweep (zero trig on audio thread)
    private val sweepCosW = DoubleArray(HEADROOM_SWEEP_POINTS)
    private val sweepSinW = DoubleArray(HEADROOM_SWEEP_POINTS)
    private val sweepCos2W = DoubleArray(HEADROOM_SWEEP_POINTS)
    private val sweepSin2W = DoubleArray(HEADROOM_SWEEP_POINTS)
    private var sweepValidCount = 0

    // Pre-allocated per-channel filter state banks (audio thread only)
    private val eqStates = Array(BAND_COUNT) { Array(MAX_CHANNELS) { BiquadState() } }
    private val bassHpfStates = Array(MAX_CHANNELS) { BiquadState() }
    private val bassShelfStates = Array(MAX_CHANNELS) { BiquadState() }
    private val sideHpfState = BiquadState()
    private val ambHpfL = BiquadState()
    private val ambHpfR = BiquadState()
    private val ambLpfL = BiquadState()
    private val ambLpfR = BiquadState()

    // Stereo ambience decorrelation delay lines (Haas-safe short delays, zero allocation per frame)
    private var delayBufL = DoubleArray(1)
    private var delayBufR = DoubleArray(1)
    private var delayWritePosL = 0
    private var delayWritePosR = 0
    private var delayLenL = 1
    private var delayLenR = 1

    // Stereo-linked limiter envelope state
    private var limiterGain = 1.0
    private var limiterAttackCoeff = 0.0
    private var limiterReleaseCoeff = 0.0
    private var paramSmoothCoeff = 0.0
    private var bypassFadeStep = 0.002

    // Pre-allocated per-frame scratch buffers (max 8 channels)
    private val frameDry = DoubleArray(MAX_CHANNELS)
    private val frameWet = DoubleArray(MAX_CHANNELS)
    private val frameOut = DoubleArray(MAX_CHANNELS)

    // Diagnostics snapshot (read safely by UI / tests)
    @Volatile
    var lastHeadroomDb: Double = 0.0
        private set

    @Volatile
    var lastPeakBeforeLimiter: Double = 0.0
        private set

    @Volatile
    var lastPeakAfterLimiter: Double = 0.0
        private set

    @Volatile
    var lastLimiterMinGain: Double = 1.0
        private set

    @Volatile
    var activeSampleRateHz: Int = 48_000
        private set

    @Volatile
    var activeEncodingName: String = "PCM 64-bit DSP"
        private set

    @Volatile
    var processedFrameCount: Long = 0L
        private set

    @Volatile
    var lastControlApplyLatencyMs: Double = 0.0
        private set

    @Volatile
    private var lastTargetWriteNanos: Long = 0L

    private var framesSinceControlUpdate = CONTROL_BLOCK_FRAMES
    private var lastAppliedTarget: DspTargetParams? = null
    private var targetPreampLinear = 1.0
    private var targetHeadroomDb = 0.0

    /**
     * Thread-safe update from UI / ViewModel / Service. Zero locking, zero blocking.
     */
    fun updateFromState(state: EqualizerState) {
        val prev = targetParams
        val norm = EqPresets.normalizeToTen(state.bandLevelsMb)
        val gainsDb = DoubleArray(BAND_COUNT) { idx ->
            (norm[idx] / 100.0).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        }
        val bass = (state.bassBoost.coerceIn(0, 1000)) / 1000.0
        val virt = (state.virtualizer.coerceIn(0, 1000)) / 1000.0
        lastTargetWriteNanos = System.nanoTime()
        targetParams = DspTargetParams(
            enabled = state.enabled,
            bandGainsDb = gainsDb,
            bassBoostStrength = bass,
            virtualizerStrength = virt,
            stereoBalance = prev.stereoBalance,
            monoDownmix = prev.monoDownmix,
            loudnessNormEnabled = prev.loudnessNormEnabled
        )
    }

    fun updateOutputChannelParams(
        stereoBalance: Double,
        monoDownmix: Boolean,
        loudnessNormEnabled: Boolean
    ) {
        val prev = targetParams
        val safeBal = stereoBalance.coerceIn(-1.0, 1.0)
        val snappedBal = if (abs(safeBal) < 0.03) 0.0 else safeBal
        lastTargetWriteNanos = System.nanoTime()
        targetParams = prev.copy(
            stereoBalance = snappedBal,
            monoDownmix = monoDownmix,
            loudnessNormEnabled = loudnessNormEnabled
        )
    }

    fun getTargetParams(): DspTargetParams = targetParams

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val supportedEncoding = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        if (!supportedEncoding || inputAudioFormat.channelCount !in 1..MAX_CHANNELS) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }

        sampleRateHz = inputAudioFormat.sampleRate.toDouble().coerceAtLeast(8_000.0)
        channelCount = inputAudioFormat.channelCount
        encoding = inputAudioFormat.encoding
        activeSampleRateHz = inputAudioFormat.sampleRate
        activeEncodingName = if (encoding == C.ENCODING_PCM_FLOAT) {
            "32-bit Float • 64-bit DSP"
        } else {
            "16-bit PCM • 64-bit DSP"
        }

        configureCoefficientsAndBuffers()
        // Same encoding, sample rate, and channel count — zero unnecessary conversion or resampling!
        return inputAudioFormat
    }

    @Volatile
    var adaptiveControlStride: Int = CONTROL_BLOCK_FRAMES

    fun readSharedTargetParams(): DspTargetParams = targetParams

    fun writeSharedTargetParams(params: DspTargetParams) {
        targetParams = params
        lastTargetWriteNanos = System.nanoTime()
    }

    private fun configureCoefficientsAndBuffers() {
        val blockRate = sampleRateHz / CONTROL_BLOCK_FRAMES.toDouble()
        paramSmoothCoeff = 1.0 - exp(-1.0 / (blockRate * (PARAM_SMOOTH_MS / 1000.0)).coerceAtLeast(1.0))
        bypassFadeStep = 1.0 / (sampleRateHz * (BYPASS_FADE_MS / 1000.0)).coerceAtLeast(1.0)
        limiterAttackCoeff = exp(-1.0 / (sampleRateHz * (LIMITER_ATTACK_MS / 1000.0)).coerceAtLeast(1.0))
        limiterReleaseCoeff = exp(-1.0 / (sampleRateHz * (LIMITER_RELEASE_MS / 1000.0)).coerceAtLeast(1.0))
        rmsCoeff = 1.0 - exp(-1.0 / (sampleRateHz * 0.40).coerceAtLeast(1.0))
        loudnessGainSmoothCoeff = 1.0 - exp(-1.0 / (sampleRateHz * 0.25).coerceAtLeast(1.0))

        // Static helper filters
        bassHpfCoeffs.setHighPass(sampleRateHz, BASS_RUMBLE_HPF_HZ, 0.70710678)
        sideHpfCoeffs.setHighPass(sampleRateHz, SURROUND_HPF_HZ, 0.70710678)
        ambHpfCoeffs.setHighPass(sampleRateHz, SURROUND_AMBIENCE_HPF_HZ, 0.70710678)
        ambLpfCoeffs.setLowPass(sampleRateHz, SURROUND_AMBIENCE_LPF_HZ, 0.70710678)

        // Precompute unit-circle trig terms for headroom sweep at current sampleRateHz
        val maxAllowedFreq = sampleRateHz * 0.48
        var valid = 0
        for (idx in 0 until HEADROOM_SWEEP_POINTS) {
            val f = HEADROOM_SWEEP_FREQS[idx]
            if (f >= maxAllowedFreq) break
            val w = 2.0 * PI * f / sampleRateHz
            sweepCosW[idx] = cos(w)
            sweepSinW[idx] = sin(w)
            sweepCos2W[idx] = cos(2.0 * w)
            sweepSin2W[idx] = sin(2.0 * w)
            valid++
        }
        sweepValidCount = valid

        // Short decorrelated stereo ambience delays (6.5 ms L, 9.7 ms R — prime ratio avoids comb flutter)
        delayLenL = (sampleRateHz * 0.0065).toInt().coerceAtLeast(8)
        delayLenR = (sampleRateHz * 0.0097).toInt().coerceAtLeast(12)
        delayBufL = DoubleArray(delayLenL)
        delayBufR = DoubleArray(delayLenR)
        delayWritePosL = 0
        delayWritePosR = 0

        // Snap immediately to target parameters when stream starts/reconfigures (no fade-in pop on play start!)
        val target = targetParams
        for (i in 0 until BAND_COUNT) {
            currentBandGainsDb[i] = target.bandGainsDb[i]
        }
        currentBassStrength = target.bassBoostStrength
        currentVirtStrength = target.virtualizerStrength
        currentBalance = target.stereoBalance
        currentLoudnessGain = 1.0
        rmsEnergy = 0.04
        currentWetMix = if (target.enabled && !target.isEffectivelyFlat) 1.0 else 0.0
        recomputeDynamicFiltersAndHeadroom()
        currentPreampLinear = targetPreampLinear
        lastAppliedTarget = target
        framesSinceControlUpdate = 0
        resetFilterStates()
    }

    private fun resetFilterStates() {
        for (b in 0 until BAND_COUNT) {
            for (c in 0 until MAX_CHANNELS) eqStates[b][c].reset()
        }
        for (c in 0 until MAX_CHANNELS) {
            bassHpfStates[c].reset()
            bassShelfStates[c].reset()
        }
        sideHpfState.reset()
        ambHpfL.reset()
        ambHpfR.reset()
        ambLpfL.reset()
        ambLpfR.reset()
        delayBufL.fill(0.0)
        delayBufR.fill(0.0)
        delayWritePosL = 0
        delayWritePosR = 0
        limiterGain = 1.0
    }

    /**
     * Computes exact biquad coefficients for all 10 bands + Bass Boost, then evaluates the
     * combined magnitude response across 64 log-spaced frequencies to derive accurate,
     * minimal headroom preamp compensation (zero guesswork, zero unnecessary volume drop!).
     */
    private fun recomputeDynamicFiltersAndHeadroom() {
        for (i in 0 until BAND_COUNT) {
            eqCoeffs[i].setPeakingEq(sampleRateHz, FREQUENCIES_HZ[i], currentBandGainsDb[i], PEAKING_Q)
        }
        val bassDb = currentBassStrength * BASS_MAX_BOOST_DB
        bassShelfCoeffs.setLowShelf(sampleRateHz, BASS_SHELF_HZ, bassDb, BASS_SHELF_Q)

        // Evaluate exact peak gain of combined EQ + Bass Boost chain with zero trig calls
        var maxGainDb = 0.0
        val count = sweepValidCount
        for (idx in 0 until count) {
            val cw = sweepCosW[idx]
            val sw = sweepSinW[idx]
            val c2w = sweepCos2W[idx]
            val s2w = sweepSin2W[idx]
            var magSq = 1.0
            for (b in 0 until BAND_COUNT) {
                magSq *= eqCoeffs[b].magnitudeSquaredPrecomputed(cw, sw, c2w, s2w)
            }
            if (currentBassStrength > 1e-4) {
                magSq *= bassHpfCoeffs.magnitudeSquaredPrecomputed(cw, sw, c2w, s2w)
                magSq *= bassShelfCoeffs.magnitudeSquaredPrecomputed(cw, sw, c2w, s2w)
            }
            if (magSq > 1.0) {
                val db = 10.0 * log10(magSq)
                if (db > maxGainDb) maxGainDb = db
            }
        }

        // Gentle safety headroom: prevents harsh clipping while letting boosted bands genuinely rise!
        val preampDb = computeGentlePreampDb(maxGainDb)
        targetHeadroomDb = preampDb
        lastHeadroomDb = preampDb
        targetPreampLinear = 10.0.pow(preampDb / 20.0)
    }

    /**
     * Pure analytical headroom preamp estimate (dB, <= 0.0) for the given [state], safe to call on UI thread.
     */
    fun estimateHeadroomDb(state: EqualizerState, srHz: Double = sampleRateHz): Double {
        if (!state.enabled) return 0.0
        val norm = EqPresets.normalizeToTen(state.bandLevelsMb)
        val bassDb = (state.bassBoost.coerceIn(0, 1000) / 1000.0) * BASS_MAX_BOOST_DB
        val tmpCoeffs = Array(BAND_COUNT) { i ->
            val gainDb = (norm[i] / 100.0).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
            BiquadCoeffs().also { c ->
                c.setPeakingEq(srHz, FREQUENCIES_HZ[i], gainDb, PEAKING_Q)
            }
        }
        val tmpBassHpf = BiquadCoeffs().apply { setHighPass(srHz, BASS_RUMBLE_HPF_HZ, 0.70710678) }
        val tmpBassShelf = BiquadCoeffs().apply { setLowShelf(srHz, BASS_SHELF_HZ, bassDb, BASS_SHELF_Q) }
        val maxAllowedFreq = srHz * 0.48
        var maxGainDb = 0.0
        for (idx in 0 until HEADROOM_SWEEP_POINTS) {
            val f = HEADROOM_SWEEP_FREQS[idx]
            if (f >= maxAllowedFreq) break
            val w = 2.0 * PI * f / srHz
            val cw = cos(w)
            val sw = sin(w)
            val c2w = cos(2.0 * w)
            val s2w = sin(2.0 * w)
            var magSq = 1.0
            for (b in 0 until BAND_COUNT) {
                magSq *= tmpCoeffs[b].magnitudeSquaredPrecomputed(cw, sw, c2w, s2w)
            }
            if (bassDb > 1e-3) {
                magSq *= tmpBassHpf.magnitudeSquaredPrecomputed(cw, sw, c2w, s2w)
                magSq *= tmpBassShelf.magnitudeSquaredPrecomputed(cw, sw, c2w, s2w)
            }
            if (magSq > 1.0) {
                val db = 10.0 * log10(magSq)
                if (db > maxGainDb) maxGainDb = db
            }
        }
        return computeGentlePreampDb(maxGainDb)
    }

    /**
     * Exact analytical frequency response curve (in dB) across [freqsHz] for testing/verification.
     */
    fun computeResponseCurveDb(freqsHz: DoubleArray, includeHeadroom: Boolean = true): DoubleArray =
        DoubleArray(freqsHz.size) { idx -> computeTheoreticalGainDb(freqsHz[idx], includeHeadroom) }

    /**
     * Exact analytical frequency response magnitude (in dB) of the active EQ + Bass Boost + Preamp
     * curve at [freqHz]. Exposed for unit testing and calibration verification.
     */
    fun computeTheoreticalGainDb(freqHz: Double, includeHeadroom: Boolean = true): Double {
        val target = targetParams
        if (!target.enabled) return 0.0
        val tmpCoeffs = Array(BAND_COUNT) { i ->
            BiquadCoeffs().also { c ->
                c.setPeakingEq(sampleRateHz, FREQUENCIES_HZ[i], target.bandGainsDb[i], PEAKING_Q)
            }
        }
        val tmpBassHpf = BiquadCoeffs().apply { setHighPass(sampleRateHz, BASS_RUMBLE_HPF_HZ, 0.70710678) }
        val tmpBassShelf = BiquadCoeffs().apply {
            setLowShelf(sampleRateHz, BASS_SHELF_HZ, target.bassBoostStrength * BASS_MAX_BOOST_DB, BASS_SHELF_Q)
        }
        var magSq = 1.0
        for (c in tmpCoeffs) magSq *= c.magnitudeSquaredAt(sampleRateHz, freqHz)
        if (target.bassBoostStrength > 1e-4) {
            magSq *= tmpBassHpf.magnitudeSquaredAt(sampleRateHz, freqHz)
            magSq *= tmpBassShelf.magnitudeSquaredAt(sampleRateHz, freqHz)
        }
        val rawDb = 10.0 * log10(magSq.coerceAtLeast(1e-18))
        val preampDb = if (includeHeadroom) targetHeadroomDb else 0.0
        return rawDb + preampDb
    }

    private fun updateControlBlockIfNeeded(target: DspTargetParams) {
        val changed = target != lastAppliedTarget
        var needsRecompute = false

        for (i in 0 until BAND_COUNT) {
            val diff = target.bandGainsDb[i] - currentBandGainsDb[i]
            if (abs(diff) > 0.005) {
                currentBandGainsDb[i] += diff * paramSmoothCoeff
                if (abs(target.bandGainsDb[i] - currentBandGainsDb[i]) <= 0.01) {
                    currentBandGainsDb[i] = target.bandGainsDb[i]
                }
                needsRecompute = true
            }
        }

        val bassDiff = target.bassBoostStrength - currentBassStrength
        if (abs(bassDiff) > 0.0005) {
            currentBassStrength += bassDiff * paramSmoothCoeff
            if (abs(target.bassBoostStrength - currentBassStrength) <= 0.001) {
                currentBassStrength = target.bassBoostStrength
            }
            needsRecompute = true
        }

        val virtDiff = target.virtualizerStrength - currentVirtStrength
        if (abs(virtDiff) > 0.0005) {
            currentVirtStrength += virtDiff * paramSmoothCoeff
            if (abs(target.virtualizerStrength - currentVirtStrength) <= 0.001) {
                currentVirtStrength = target.virtualizerStrength
            }
        }

        if (needsRecompute || changed) {
            recomputeDynamicFiltersAndHeadroom()
            if (changed) {
                val writeNs = lastTargetWriteNanos
                if (writeNs > 0L) {
                    lastControlApplyLatencyMs = ((System.nanoTime() - writeNs) / 1_000_000.0).coerceAtLeast(0.0)
                }
            }
            lastAppliedTarget = target
        }

        val preampDiff = targetPreampLinear - currentPreampLinear
        if (abs(preampDiff) > 0.0002) {
            currentPreampLinear += preampDiff * paramSmoothCoeff
        } else {
            currentPreampLinear = targetPreampLinear
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val frameSize = bytesPerSample * channelCount
        val frameCount = remaining / frameSize
        if (frameCount <= 0) return

        var target = targetParams
        var targetWet = if (target.enabled && !target.isEffectivelyFlat) 1.0 else 0.0

        // Fast bit-transparent bypass when EQ & post channel tools are all inactive and settled!
        if (targetWet == 0.0 && currentWetMix <= 1e-5 && !target.hasPostChannelProcessing && abs(currentBalance) <= 1e-3 && abs(currentLoudnessGain - 1.0) <= 1e-3) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val out = replaceOutputBuffer(frameCount * frameSize)
        val chCount = channelCount
        val isFloat = encoding == C.ENCODING_PCM_FLOAT
        var peakPreLim = 0.0
        var peakPostLim = 0.0
        var minLimGain = 1.0

        for (f in 0 until frameCount) {
            val activeStride = if (targetParams !== lastAppliedTarget) {
                CONTROL_BLOCK_FRAMES
            } else {
                adaptiveControlStride.coerceIn(CONTROL_BLOCK_FRAMES, AdaptiveBufferPolicy.DSP_STRIDE_BATTERY)
            }
            if (framesSinceControlUpdate >= activeStride) {
                // Re-read volatile targetParams every 32 frames (active) or 256 frames (idle screen-off battery saver)
                target = targetParams
                targetWet = if (target.enabled && !target.isEffectivelyFlat) 1.0 else 0.0
                updateControlBlockIfNeeded(target)
                framesSinceControlUpdate = 0
            }
            framesSinceControlUpdate++

            // Smooth bypass crossfade (eliminates clicks/pops on ON/OFF toggle)
            if (currentWetMix < targetWet) {
                currentWetMix = min(targetWet, currentWetMix + bypassFadeStep)
            } else if (currentWetMix > targetWet) {
                currentWetMix = max(targetWet, currentWetMix - bypassFadeStep)
            }
            val wet = currentWetMix
            val dry = 1.0 - wet

            // 1. Read frame & apply headroom preamp
            val preamp = currentPreampLinear
            for (c in 0 until chCount) {
                val sample = if (isFloat) {
                    inputBuffer.float.toDouble()
                } else {
                    inputBuffer.short.toDouble() * INT16_INV_SCALE
                }
                frameDry[c] = sample
                var s = sample * preamp

                // 2. 10-band biquad EQ chain (direct double precision)
                for (b in 0 until BAND_COUNT) {
                    s = eqStates[b][c].process(s, eqCoeffs[b])
                }

                // 3. Dedicated Bass Boost (24 Hz rumble guard + 90 Hz low-shelf)
                if (currentBassStrength > 1e-4) {
                    s = bassHpfStates[c].process(s, bassHpfCoeffs)
                    s = bassShelfStates[c].process(s, bassShelfCoeffs)
                }
                frameWet[c] = s
            }

            // 4. Stereo 3D Surround (Mid-Side widening with HPF + decorrelated ambience)
            if (chCount >= 2 && currentVirtStrength > 1e-4) {
                val v = currentVirtStrength
                val lIn = frameWet[0]
                val rIn = frameWet[1]
                val mid = 0.5 * (lIn + rIn)
                val side = 0.5 * (lIn - rIn)

                // High-pass only the extra width component -> bass stays rock-solid center!
                val sideHigh = sideHpfState.process(side, sideHpfCoeffs)
                val widenedSide = side + sideHigh * (v * 0.55)

                // Subtle Haas-safe decorrelated ambience diffuser (band-limited 420Hz–6.2kHz)
                val ambInL = ambLpfL.process(ambHpfL.process(lIn, ambHpfCoeffs), ambLpfCoeffs)
                val ambInR = ambLpfR.process(ambHpfR.process(rIn, ambHpfCoeffs), ambLpfCoeffs)
                val delayedR = delayBufR[delayWritePosR]
                val delayedL = delayBufL[delayWritePosL]
                delayBufL[delayWritePosL] = ambInL
                delayBufR[delayWritePosR] = ambInR
                delayWritePosL = (delayWritePosL + 1) % delayLenL
                delayWritePosR = (delayWritePosR + 1) % delayLenR

                val ambMix = v * 0.085
                frameWet[0] = (mid + widenedSide) + (delayedR - delayedL * 0.35) * ambMix
                frameWet[1] = (mid - widenedSide) + (delayedL - delayedR * 0.35) * ambMix
            }

            // 5. Stereo-linked Peak Limiter (-0.5 dBFS ceiling, unity below threshold!)
            var framePeak = 0.0
            for (c in 0 until chCount) {
                val p = abs(frameWet[c])
                if (p > framePeak) framePeak = p
            }
            if (framePeak > peakPreLim) peakPreLim = framePeak

            val desiredLimGain = if (framePeak > LIMITER_CEILING) {
                LIMITER_CEILING / framePeak
            } else {
                1.0
            }
            limiterGain = if (desiredLimGain < limiterGain) {
                limiterAttackCoeff * limiterGain + (1.0 - limiterAttackCoeff) * desiredLimGain
            } else {
                limiterReleaseCoeff * limiterGain + (1.0 - limiterReleaseCoeff) * desiredLimGain
            }
            if (limiterGain < minLimGain) minLimGain = limiterGain

            // 6. Crossfade dry/wet -> Mono downmix -> Stereo balance -> Loudness norm -> Soft ceiling
            for (c in 0 until chCount) {
                val limited = frameWet[c] * limiterGain
                val safeWet = softCeiling(limited)
                frameOut[c] = frameDry[c] * dry + safeWet * wet
            }

            if (chCount >= 2 && target.monoDownmix) {
                val mono = 0.5 * (frameOut[0] + frameOut[1])
                frameOut[0] = mono
                frameOut[1] = mono
            }

            val balDiff = target.stereoBalance - currentBalance
            if (abs(balDiff) > 0.0005) {
                currentBalance += balDiff * paramSmoothCoeff
            } else {
                currentBalance = target.stereoBalance
            }
            if (chCount >= 2 && abs(currentBalance) > 1e-3) {
                val b = currentBalance.coerceIn(-1.0, 1.0)
                val lGain = if (b > 0.0) 1.0 - b else 1.0
                val rGain = if (b < 0.0) 1.0 + b else 1.0
                frameOut[0] *= lGain
                frameOut[1] *= rGain
            }

            val targetNormGain: Double
            if (target.loudnessNormEnabled) {
                var energySum = 0.0
                for (c in 0 until chCount) {
                    energySum += frameOut[c] * frameOut[c]
                }
                val frameEnergy = energySum / chCount.toDouble()
                rmsEnergy += (frameEnergy - rmsEnergy) * rmsCoeff
                val rms = kotlin.math.sqrt(rmsEnergy.coerceAtLeast(1e-8))
                // Target ~ -14 dBFS (0.20 RMS), gentle clamp 0.5x (-6 dB) .. 2.0x (+6 dB), quiet floor gate
                targetNormGain = if (rms < 0.015) 1.0 else (0.20 / rms).coerceIn(0.5, 2.0)
            } else {
                targetNormGain = 1.0
            }
            currentLoudnessGain += (targetNormGain - currentLoudnessGain) * loudnessGainSmoothCoeff

            for (c in 0 until chCount) {
                val normed = if (abs(currentLoudnessGain - 1.0) > 1e-4) {
                    softCeiling(frameOut[c] * currentLoudnessGain)
                } else {
                    frameOut[c]
                }
                val absOut = abs(normed)
                if (absOut > peakPostLim) peakPostLim = absOut

                if (isFloat) {
                    out.putFloat(normed.coerceIn(-1.0, 1.0).toFloat())
                } else {
                    val quantized = (normed * INT16_SCALE).coerceIn(INT16_MIN_SAMPLE, INT16_MAX_SAMPLE).toInt().toShort()
                    out.putShort(quantized)
                }
            }
        }

        processedFrameCount += frameCount.toLong()
        lastPeakBeforeLimiter = peakPreLim
        lastPeakAfterLimiter = peakPostLim
        lastLimiterMinGain = minLimGain
        out.flip()
    }

    /**
     * Only engages beyond -0.5 dBFS (0.944): strictly transparent below ceiling,
     * smoothly rounds extreme transients above ceiling so output never hard-clips.
     */
    private fun softCeiling(sample: Double): Double {
        val absS = abs(sample)
        if (absS <= LIMITER_CEILING) return sample
        val head = 1.0 - LIMITER_CEILING
        val excess = (absS - LIMITER_CEILING) / head
        val compressed = LIMITER_CEILING + head * tanh(excess)
        return if (sample >= 0.0) compressed else -compressed
    }

    /**
     * Convenience test helper to process a raw float buffer offline with exact same DSP loop
     * (used by Robolectric sine-wave & frequency-sweep verification tests).
     */
    fun processFloatArrayForTest(
        sampleRate: Int,
        channels: Int,
        input: FloatArray
    ): FloatArray {
        val fmt = AudioFormat(sampleRate, channels, C.ENCODING_PCM_FLOAT)
        configure(fmt)
        flush()
        val inBuf = ByteBuffer.allocateDirect(input.size * 4).order(java.nio.ByteOrder.nativeOrder())
        input.forEach { inBuf.putFloat(it) }
        inBuf.flip()
        queueInput(inBuf)
        val outBuf = output
        val out = FloatArray(outBuf.remaining() / 4)
        var i = 0
        while (outBuf.hasRemaining() && i < out.size) {
            out[i++] = outBuf.float
        }
        return out
    }

    override fun onFlush() {
        resetFilterStates()
        val target = targetParams
        for (i in 0 until BAND_COUNT) currentBandGainsDb[i] = target.bandGainsDb[i]
        currentBassStrength = target.bassBoostStrength
        currentVirtStrength = target.virtualizerStrength
        currentBalance = target.stereoBalance
        currentLoudnessGain = 1.0
        rmsEnergy = 0.04
        currentWetMix = if (target.enabled && !target.isEffectivelyFlat) 1.0 else 0.0
        recomputeDynamicFiltersAndHeadroom()
        currentPreampLinear = targetPreampLinear
        lastAppliedTarget = target
        framesSinceControlUpdate = 0
    }

    override fun onReset() {
        resetFilterStates()
        lastAppliedTarget = null
    }
}
