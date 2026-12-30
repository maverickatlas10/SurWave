package com.example

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.example.data.model.EqPresets
import com.example.data.model.EqualizerState
import com.example.playback.SurWaveDspAudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

class DspAudioProcessorTest {

    private val sampleRate = 48_000
    private val channels = 2

    private fun sineStereo(freqHz: Double, frames: Int, amplitude: Float = 0.25f): FloatArray {
        val out = FloatArray(frames * channels)
        for (i in 0 until frames) {
            val s = (sin(2.0 * PI * freqHz * i / sampleRate) * amplitude).toFloat()
            out[i * 2] = s
            out[i * 2 + 1] = s
        }
        return out
    }

    private fun multiToneStereo(frames: Int, amplitude: Float = 0.95f): FloatArray {
        val freqs = doubleArrayOf(35.0, 80.0, 250.0, 1000.0, 4000.0, 12000.0)
        val out = FloatArray(frames * channels)
        for (i in 0 until frames) {
            var sum = 0.0
            for (f in freqs) {
                sum += sin(2.0 * PI * f * i / sampleRate)
            }
            val s = (sum / freqs.size * amplitude).toFloat()
            out[i * 2] = s
            out[i * 2 + 1] = s
        }
        return out
    }

    private fun rms(samples: FloatArray, startFrame: Int = samples.size / 4): Double {
        var sumSq = 0.0
        val startIdx = (startFrame * channels).coerceIn(0, samples.size)
        val count = (samples.size - startIdx).coerceAtLeast(1)
        for (i in startIdx until samples.size) {
            val v = samples[i].toDouble()
            sumSq += v * v
        }
        return sqrt(sumSq / count)
    }

    private fun sideRms(samples: FloatArray, startFrame: Int = samples.size / 4): Double {
        var sumSq = 0.0
        val totalFrames = samples.size / channels
        val start = startFrame.coerceIn(0, totalFrames)
        var count = 0
        for (f in start until totalFrames) {
            val l = samples[f * 2].toDouble()
            val r = samples[f * 2 + 1].toDouble()
            val side = 0.5 * (l - r)
            sumSq += side * side
            count++
        }
        return sqrt(sumSq / count.coerceAtLeast(1))
    }

    private fun midRms(samples: FloatArray, startFrame: Int = samples.size / 4): Double {
        var sumSq = 0.0
        val totalFrames = samples.size / channels
        val start = startFrame.coerceIn(0, totalFrames)
        var count = 0
        for (f in start until totalFrames) {
            val l = samples[f * 2].toDouble()
            val r = samples[f * 2 + 1].toDouble()
            val mid = 0.5 * (l + r)
            sumSq += mid * mid
            count++
        }
        return sqrt(sumSq / count.coerceAtLeast(1))
    }

    private fun dbDiff(outRms: Double, inRms: Double): Double =
        20.0 * log10((outRms / inRms.coerceAtLeast(1e-12)).coerceAtLeast(1e-12))

    private fun assertFiniteAndUnclipped(samples: FloatArray, label: String) {
        var maxPeak = 0f
        for (s in samples) {
            assertFalse("$label produced NaN", s.isNaN())
            assertFalse("$label produced Inf", s.isInfinite())
            val a = abs(s)
            if (a > maxPeak) maxPeak = a
        }
        assertTrue("$label clipped with peak=$maxPeak", maxPeak <= 1.0f)
    }

    @Test
    fun disabledEq_isBitExactBypass() {
        val dsp = SurWaveDspAudioProcessor()
        dsp.updateFromState(
            EqualizerState(
                enabled = false,
                bandLevelsMb = List(10) { 1200 },
                bassBoost = 1000,
                virtualizer = 1000
            )
        )
        val input = sineStereo(1000.0, frames = 4096, amplitude = 0.5f)
        val output = dsp.processFloatArrayForTest(sampleRate, channels, input)
        assertEquals(input.size, output.size)
        for (i in input.indices) {
            assertEquals("Bypass sample mismatch at $i", input[i], output[i], 0f)
        }
    }

    @Test
    fun normalPreset_isUnityFlatAcrossFullSpectrum() {
        val normal = EqPresets.ALL.first { it.id == "normal" }
        assertTrue("Normal preset must be flat zeros", normal.bandLevelsMb.all { it == 0 })
        assertEquals(0, normal.bassBoost)
        assertEquals(0, normal.virtualizer)

        val dsp = SurWaveDspAudioProcessor()
        dsp.updateFromState(
            EqualizerState(
                enabled = true,
                presetId = "normal",
                bandLevelsMb = normal.bandLevelsMb,
                bassBoost = 0,
                virtualizer = 0
            )
        )
        val testFreqs = listOf(31.0, 63.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
        for (f in testFreqs) {
            val input = sineStereo(f, frames = 8192, amplitude = 0.25f)
            val output = dsp.processFloatArrayForTest(sampleRate, channels, input)
            val diff = dbDiff(rms(output), rms(input))
            assertTrue("Normal preset shifted ${f}Hz by ${diff}dB", abs(diff) < 0.05)
        }
    }

    @Test
    fun allTenBands_boostAndCutAccuratelyAtCenterFrequencies() {
        val freqs = EqPresets.FREQUENCIES_10_HZ
        assertEquals(10, freqs.size)
        for (bandIdx in freqs.indices) {
            val centerHz = freqs[bandIdx].toDouble()
            val input = sineStereo(centerHz, frames = 12_000, amplitude = 0.15f)
            val inRms = rms(input, startFrame = 4_000)

            // Boost +9 dB: MUST produce genuine POSITIVE gain at the target band (not canceled to 0 dB!)
            val boostBands = MutableList(10) { 0 }.apply { set(bandIdx, 900) }
            val dspBoost = SurWaveDspAudioProcessor()
            dspBoost.updateFromState(EqualizerState(enabled = true, presetId = "custom", bandLevelsMb = boostBands))
            val boostCenter = dspBoost.processFloatArrayForTest(sampleRate, channels, input)
            assertFiniteAndUnclipped(boostCenter, "Band $bandIdx boost")
            val absBoostDb = dbDiff(rms(boostCenter, 4_000), inRms)
            assertTrue(
                "Band $bandIdx ($centerHz Hz) absolute boost must be genuinely audible (>= +5.0 dB), got ${absBoostDb}dB",
                absBoostDb >= 5.0
            )
            val refHz = if (centerHz < 1000.0) 8000.0 else 63.0
            val refIn = sineStereo(refHz, frames = 12_000, amplitude = 0.15f)
            val boostRef = dspBoost.processFloatArrayForTest(sampleRate, channels, refIn)
            val relativeBoostDb = absBoostDb - dbDiff(rms(boostRef, 4_000), rms(refIn, 4_000))
            assertTrue(
                "Band $bandIdx ($centerHz Hz) relative boost too weak: ${relativeBoostDb}dB",
                relativeBoostDb in 4.0..10.5
            )

            // Cut -9 dB (0 dB headroom shift when purely subtractive)
            val cutBands = MutableList(10) { 0 }.apply { set(bandIdx, -900) }
            val dspCut = SurWaveDspAudioProcessor()
            dspCut.updateFromState(EqualizerState(enabled = true, presetId = "custom", bandLevelsMb = cutBands))
            val cutOut = dspCut.processFloatArrayForTest(sampleRate, channels, input)
            assertFiniteAndUnclipped(cutOut, "Band $bandIdx cut")
            val cutDb = dbDiff(rms(cutOut, 4_000), inRms)
            assertTrue(
                "Band $bandIdx ($centerHz Hz) cut out of spec: ${cutDb}dB",
                cutDb in -10.5..-4.0
            )
        }
    }

    @Test
    fun allSixteenPresets_produceFiniteNonClippingAudibleOutput() {
        assertEquals(16, EqPresets.ALL.size)
        val input = multiToneStereo(frames = 8_192, amplitude = 0.70f)
        for (preset in EqPresets.ALL) {
            val dsp = SurWaveDspAudioProcessor()
            dsp.updateFromState(
                EqualizerState(
                    enabled = true,
                    presetId = preset.id,
                    bandLevelsMb = preset.bandLevelsMb,
                    bassBoost = preset.bassBoost,
                    virtualizer = preset.virtualizer
                )
            )
            val out = dsp.processFloatArrayForTest(sampleRate, channels, input)
            assertFiniteAndUnclipped(out, "Preset ${preset.id}")
            assertTrue("Preset ${preset.id} became silent", rms(out) > 0.01)
        }
    }

    @Test
    fun bassBoost_focusesOnLowEndWithoutOverboostingMidrange() {
        val dsp = SurWaveDspAudioProcessor()
        dsp.updateFromState(EqualizerState(enabled = true, bassBoost = 1000))
        val bassIn = sineStereo(80.0, frames = 12_000, amplitude = 0.15f)
        val midIn = sineStereo(1000.0, frames = 12_000, amplitude = 0.15f)

        val bassOut = dsp.processFloatArrayForTest(sampleRate, channels, bassIn)
        val midOut = dsp.processFloatArrayForTest(sampleRate, channels, midIn)
        assertFiniteAndUnclipped(bassOut, "BassBoost 80Hz")
        assertFiniteAndUnclipped(midOut, "BassBoost 1kHz")

        val relBassDb = dbDiff(rms(bassOut, 4_000), rms(bassIn, 4_000)) -
            dbDiff(rms(midOut, 4_000), rms(midIn, 4_000))
        assertTrue("Expected clear bass focus over 1kHz, got ${relBassDb}dB", relBassDb >= 3.5)
    }

    @Test
    fun vocalAndTrebleBoosters_targetIntendedRanges() {
        val vocalPreset = EqPresets.ALL.first { it.id == "vocal_booster" }
        val treblePreset = EqPresets.ALL.first { it.id == "treble_booster" }

        val dspVocal = SurWaveDspAudioProcessor().apply {
            updateFromState(
                EqualizerState(
                    enabled = true,
                    presetId = vocalPreset.id,
                    bandLevelsMb = vocalPreset.bandLevelsMb,
                    bassBoost = vocalPreset.bassBoost,
                    virtualizer = vocalPreset.virtualizer
                )
            )
        }
        val dspTreble = SurWaveDspAudioProcessor().apply {
            updateFromState(
                EqualizerState(
                    enabled = true,
                    presetId = treblePreset.id,
                    bandLevelsMb = treblePreset.bandLevelsMb,
                    bassBoost = treblePreset.bassBoost,
                    virtualizer = treblePreset.virtualizer
                )
            )
        }

        val lowIn = sineStereo(63.0, frames = 12_000, amplitude = 0.15f)
        val vocalIn = sineStereo(1500.0, frames = 12_000, amplitude = 0.15f)
        val highIn = sineStereo(10_000.0, frames = 12_000, amplitude = 0.15f)

        val vocalBoostOverLow =
            dbDiff(rms(dspVocal.processFloatArrayForTest(sampleRate, channels, vocalIn), 4_000), rms(vocalIn, 4_000)) -
                dbDiff(rms(dspVocal.processFloatArrayForTest(sampleRate, channels, lowIn), 4_000), rms(lowIn, 4_000))
        assertTrue("Vocal Booster should lift 1.5kHz over 63Hz, got ${vocalBoostOverLow}dB", vocalBoostOverLow >= 3.5)

        val trebleBoostOverLow =
            dbDiff(rms(dspTreble.processFloatArrayForTest(sampleRate, channels, highIn), 4_000), rms(highIn, 4_000)) -
                dbDiff(rms(dspTreble.processFloatArrayForTest(sampleRate, channels, lowIn), 4_000), rms(lowIn, 4_000))
        assertTrue("Treble Booster should lift 10kHz over 63Hz, got ${trebleBoostOverLow}dB", trebleBoostOverLow >= 4.0)
    }

    @Test
    fun surround3D_widensStereoMidHighWhilePreservingCenterBass() {
        val frames = 12_000
        // Stereo decorrelated signal at 1 kHz (slightly panned L/R)
        val wideIn = FloatArray(frames * channels)
        for (i in 0 until frames) {
            wideIn[i * 2] = (sin(2.0 * PI * 1000.0 * i / sampleRate) * 0.25).toFloat()
            wideIn[i * 2 + 1] = (sin(2.0 * PI * 1000.0 * i / sampleRate + 0.9) * 0.20).toFloat()
        }
        val subBassMonoIn = sineStereo(60.0, frames = frames, amplitude = 0.25f)

        val dsp = SurWaveDspAudioProcessor()
        dsp.updateFromState(EqualizerState(enabled = true, virtualizer = 1000))
        val wideOut = dsp.processFloatArrayForTest(sampleRate, channels, wideIn)
        val subOut = dsp.processFloatArrayForTest(sampleRate, channels, subBassMonoIn)

        assertFiniteAndUnclipped(wideOut, "3D Surround 1kHz")
        assertFiniteAndUnclipped(subOut, "3D Surround 60Hz")

        val sideIn = sideRms(wideIn, 4_000)
        val sideOut = sideRms(wideOut, 4_000)
        assertTrue("3D Surround should increase stereo width (in=$sideIn, out=$sideOut)", sideOut > sideIn * 1.15)

        val subMidRatio = midRms(subOut, 4_000) / midRms(subBassMonoIn, 4_000)
        val subSide = sideRms(subOut, 4_000)
        assertTrue("Sub-bass center energy dropped unexpectedly (ratio=$subMidRatio)", subMidRatio in 0.85..1.15)
        assertTrue("Sub-bass should stay phase-safe center (side=$subSide)", subSide < 0.01)
    }

    @Test
    fun extremeMaxBoost_plusBassAndSurround_neverClipsOrProducesNaN() {
        val dsp = SurWaveDspAudioProcessor()
        dsp.updateFromState(
            EqualizerState(
                enabled = true,
                presetId = "custom",
                bandLevelsMb = List(10) { 1200 },
                bassBoost = 1000,
                virtualizer = 1000
            )
        )
        val input = multiToneStereo(frames = 16_000, amplitude = 0.95f)
        val output = dsp.processFloatArrayForTest(sampleRate, channels, input)
        assertFiniteAndUnclipped(output, "Extreme +12dB stress test")
        assertTrue("Headroom compensation should engage under extreme boost", dsp.lastHeadroomDb < -2.0)
        assertTrue("Limiter peak output must stay <= 1.0", dsp.lastPeakAfterLimiter <= 1.0)
    }

    @Test
    fun pcm16Bit_processing_andSmoothBypassRestoration_workCleanly() {
        val dsp = SurWaveDspAudioProcessor()
        dsp.configure(AudioFormat(sampleRate, channels, C.ENCODING_PCM_16BIT))
        dsp.flush()

        val frames = 4096
        val pcmBytes = ByteBuffer.allocateDirect(frames * channels * 2).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val s = (sin(2.0 * PI * 440.0 * i / sampleRate) * 14000.0).toInt().toShort()
            pcmBytes.putShort(s)
            pcmBytes.putShort(s)
        }
        pcmBytes.flip()

        // Enable EQ boost
        dsp.updateFromState(EqualizerState(enabled = true, bandLevelsMb = List(10) { 600 }, bassBoost = 500))
        dsp.queueInput(pcmBytes)
        val eqOut = dsp.output
        assertTrue("Expected PCM16 processed bytes", eqOut.remaining() == frames * channels * 2)

        // Flush simulates track switch: target params MUST persist cleanly!
        dsp.flush()
        assertEquals(true, dsp.getTargetParams().enabled)
        assertEquals(0.5, dsp.getTargetParams().bassBoostStrength, 1e-4)

        // Disable EQ and process several blocks so 18 ms bypass crossfade settles completely to dry
        dsp.updateFromState(EqualizerState(enabled = false))
        var finalOut: ShortArray = ShortArray(0)
        repeat(6) {
            pcmBytes.rewind()
            dsp.queueInput(pcmBytes)
            val o = dsp.output
            finalOut = ShortArray(o.remaining() / 2)
            for (k in finalOut.indices) finalOut[k] = o.short
        }
        pcmBytes.rewind()
        for (k in finalOut.indices) {
            assertEquals("Expected exact dry restoration after bypass fade at $k", pcmBytes.short, finalOut[k])
        }
    }

    @Test
    fun allTenBands_workAccuratelyAt44100And96000Hz() {
        val freqs = EqPresets.FREQUENCIES_10_HZ
        for (sr in listOf(44_100, 96_000)) {
            val frames = if (sr >= 96_000) 20_000 else 12_000
            val settle = frames / 3
            for (bandIdx in freqs.indices) {
                val centerHz = freqs[bandIdx].toDouble()
                val input = FloatArray(frames * channels).also { arr ->
                    for (i in 0 until frames) {
                        val s = (sin(2.0 * PI * centerHz * i / sr) * 0.15).toFloat()
                        arr[i * 2] = s
                        arr[i * 2 + 1] = s
                    }
                }
                val refHz = if (centerHz < 1000.0) 8000.0 else 63.0
                val refIn = FloatArray(frames * channels).also { arr ->
                    for (i in 0 until frames) {
                        val s = (sin(2.0 * PI * refHz * i / sr) * 0.15).toFloat()
                        arr[i * 2] = s
                        arr[i * 2 + 1] = s
                    }
                }

                val boostBands = MutableList(10) { 0 }.apply { set(bandIdx, 900) }
                val dsp = SurWaveDspAudioProcessor()
                dsp.updateFromState(EqualizerState(enabled = true, presetId = "custom", bandLevelsMb = boostBands))
                val outCenter = dsp.processFloatArrayForTest(sr, channels, input)
                val outRef = dsp.processFloatArrayForTest(sr, channels, refIn)
                assertFiniteAndUnclipped(outCenter, "SR=$sr Band $bandIdx")
                assertFiniteAndUnclipped(outRef, "SR=$sr Ref $bandIdx")

                val relDb = dbDiff(rms(outCenter, settle), rms(input, settle)) -
                    dbDiff(rms(outRef, settle), rms(refIn, settle))
                assertTrue(
                    "SR=$sr Band $bandIdx ($centerHz Hz) relative boost out of range: ${relDb}dB",
                    relDb in 4.0..10.5
                )
            }
        }
    }

    @Test
    fun computeResponseCurveDb_andEstimateHeadroom_useGentleNonCancelingPreamp() {
        val dsp = SurWaveDspAudioProcessor()
        val state = EqualizerState(
            enabled = true,
            presetId = "custom",
            bandLevelsMb = List(10) { if (it == 5) 900 else 0 } // +9 dB at 1 kHz
        )
        dsp.updateFromState(state)
        val probeFreqs = doubleArrayOf(63.0, 250.0, 1000.0, 4000.0, 16000.0)
        val rawCurve = dsp.computeResponseCurveDb(probeFreqs, includeHeadroom = false)
        val headroomEstimate = dsp.estimateHeadroomDb(state, 48_000.0)
        assertTrue("1 kHz peak should be near +9 dB raw, got ${rawCurve[2]}", rawCurve[2] in 8.2..9.8)
        assertTrue("1 kHz must be sharply isolated from 250 Hz (${rawCurve[1]} dB)", rawCurve[2] - rawCurve[1] >= 7.5)
        assertTrue("1 kHz must be sharply isolated from 4 kHz (${rawCurve[3]} dB)", rawCurve[2] - rawCurve[3] >= 7.5)
        assertTrue(
            "Gentle safety headroom should stay around -1.5 dB (preserving natural loudness!), got $headroomEstimate",
            headroomEstimate in -2.1..-1.0
        )
    }

    @Test
    fun controlLatency_updatesWithin32FramesAndPreservesHighIsolation() {
        val dsp = SurWaveDspAudioProcessor()
        dsp.configure(AudioFormat(sampleRate, channels, C.ENCODING_PCM_16BIT))
        assertEquals(32, SurWaveDspAudioProcessor.CONTROL_BLOCK_FRAMES)
        assertTrue(SurWaveDspAudioProcessor.PEAKING_Q >= 1.8)
        // Verify 1 kHz +12 dB gives clearly positive net gain (+9 dB range) over unity
        val state = EqualizerState(enabled = true, presetId = "custom", bandLevelsMb = List(10) { if (it == 5) 1200 else 0 })
        dsp.updateFromState(state)
        val tone1k = sineStereo(1000.0, frames = 12_000, amplitude = 0.12f)
        val out1k = dsp.processFloatArrayForTest(sampleRate, channels, tone1k)
        val gain1kDb = dbDiff(rms(out1k, 4_000), rms(tone1k, 4_000))
        assertTrue("1 kHz +12 dB must deliver >= +8.5 dB real gain, got ${gain1kDb}dB", gain1kDb >= 8.5)
        assertTrue("processedFrameCount must track frames", dsp.processedFrameCount >= 12_000L)
        assertTrue("control pickup latency must be finite & non-negative", dsp.lastControlApplyLatencyMs >= 0.0)
        assertFiniteAndUnclipped(out1k, "1kHz +12dB")
    }

    @Test
    fun fftFrequencyResponse_measuresAllTenBandsAndNeighborIsolation() {
        val n = 16_384 // 48000 / 16384 = 2.93 Hz resolution
        val settleFrames = 4_096
        val totalFrames = settleFrames + n
        val freqs = EqPresets.FREQUENCIES_10_HZ

        // Deterministic broadband multisine at all 10 EQ center frequencies (equal amplitude)
        val inputMono = DoubleArray(totalFrames)
        val inputStereo = FloatArray(totalFrames * channels)
        for (i in 0 until totalFrames) {
            var s = 0.0
            for (f in freqs) {
                s += sin(2.0 * PI * f.toDouble() * i / sampleRate)
            }
            val sample = (s / freqs.size * 0.35).toFloat()
            inputMono[i] = sample.toDouble()
            inputStereo[i * 2] = sample
            inputStereo[i * 2 + 1] = sample
        }

        val inMag = fftMagnitudesDb(inputMono, settleFrames, n)
        val report = StringBuilder("FFT_10BAND_MEASURED(N=$n,sr=$sampleRate):\n")

        for (bandIdx in freqs.indices) {
            val centerHz = freqs[bandIdx].toDouble()
            val boostBands = MutableList(10) { 0 }.apply { set(bandIdx, 900) }
            val dspBoost = SurWaveDspAudioProcessor()
            dspBoost.updateFromState(EqualizerState(enabled = true, presetId = "custom", bandLevelsMb = boostBands))
            val outBoost = dspBoost.processFloatArrayForTest(sampleRate, channels, inputStereo)
            assertFiniteAndUnclipped(outBoost, "FFT Boost $centerHz Hz")
            val boostLeft = DoubleArray(totalFrames) { outBoost[it * 2].toDouble() }
            val boostMag = fftMagnitudesDb(boostLeft, settleFrames, n)

            val cutBands = MutableList(10) { 0 }.apply { set(bandIdx, -900) }
            val dspCut = SurWaveDspAudioProcessor()
            dspCut.updateFromState(EqualizerState(enabled = true, presetId = "custom", bandLevelsMb = cutBands))
            val outCut = dspCut.processFloatArrayForTest(sampleRate, channels, inputStereo)
            assertFiniteAndUnclipped(outCut, "FFT Cut $centerHz Hz")
            val cutLeft = DoubleArray(totalFrames) { outCut[it * 2].toDouble() }
            val cutMag = fftMagnitudesDb(cutLeft, settleFrames, n)

            val targetBin = freqToBin(centerHz, sampleRate, n)
            val boostDb = boostMag[targetBin] - inMag[targetBin]
            val cutDb = cutMag[targetBin] - inMag[targetBin]

            val lowNeighborDb = if (bandIdx > 0) {
                val b = freqToBin(freqs[bandIdx - 1].toDouble(), sampleRate, n)
                boostMag[b] - inMag[b]
            } else 0.0
            val highNeighborDb = if (bandIdx < freqs.lastIndex) {
                val b = freqToBin(freqs[bandIdx + 1].toDouble(), sampleRate, n)
                boostMag[b] - inMag[b]
            } else 0.0

            val refIdx = if (bandIdx < 5) 8 else 1
            val refBin = freqToBin(freqs[refIdx].toDouble(), sampleRate, n)
            val refDb = boostMag[refBin] - inMag[refBin]
            val isolationDb = boostDb - refDb

            report.append(
                String.format(
                    "  %5dHz: +9dB->%+.2fdB | -9dB->%+.2fdB | nL=%+.2f nH=%+.2f | iso=%.2fdB\n",
                    freqs[bandIdx], boostDb, cutDb, lowNeighborDb, highNeighborDb, isolationDb
                )
            )

            assertTrue("FFT Band $centerHz Hz +9dB boost too low: ${boostDb}dB", boostDb >= 5.5)
            assertTrue("FFT Band $centerHz Hz -9dB cut out of spec: ${cutDb}dB", cutDb in -10.5..-6.0)
            assertTrue("FFT Band $centerHz Hz isolation from far band too weak: ${isolationDb}dB", isolationDb >= 6.5)
        }
        println(report.toString())
    }

    @Test
    fun midBufferSliderChange_updatesProcessedAudioQuicklyWithoutRestarting() {
        val dsp = SurWaveDspAudioProcessor()
        dsp.configure(AudioFormat(sampleRate, channels, C.ENCODING_PCM_FLOAT))
        dsp.flush()

        val tone = sineStereo(1000.0, frames = 2_048, amplitude = 0.15f)
        val buf = ByteBuffer.allocateDirect(tone.size * 4).order(ByteOrder.nativeOrder())
        tone.forEach { buf.putFloat(it) }
        buf.flip()

        // First buffer flat
        dsp.updateFromState(EqualizerState(enabled = true, bandLevelsMb = List(10) { 0 }))
        dsp.queueInput(buf)
        val flatOut = dsp.output
        val flatSamples = FloatArray(flatOut.remaining() / 4) { flatOut.float }

        // Immediately drag 1 kHz slider to +12 dB mid-stream without flush/restart
        dsp.updateFromState(EqualizerState(enabled = true, bandLevelsMb = List(10) { if (it == 5) 1200 else 0 }))
        buf.rewind()
        dsp.queueInput(buf)
        val boostedOut = dsp.output
        val boostedSamples = FloatArray(boostedOut.remaining() / 4) { boostedOut.float }

        assertFiniteAndUnclipped(boostedSamples, "Mid-stream +12dB")
        val firstQuarterGain = dbDiff(rms(boostedSamples.copyOfRange(0, 512), 0), rms(flatSamples.copyOfRange(0, 512), 0))
        val lastHalfGain = dbDiff(rms(boostedSamples, 1_024), rms(flatSamples, 1_024))
        assertTrue("Expected audible lift already inside first 5 ms ($firstQuarterGain dB)", firstQuarterGain >= 1.5)
        assertTrue("Expected full steady boost by 42 ms ($lastHalfGain dB)", lastHalfGain >= 7.5)
        println(String.format("MID_STREAM_LATENCY: first5ms=%+.2fdB, steady42ms=%+.2fdB, pickup=%.3fms", firstQuarterGain, lastHalfGain, dsp.lastControlApplyLatencyMs))
    }

    @Test
    fun silenceDecay_remainsFiniteZeroNoiseFloor() {
        val dsp = SurWaveDspAudioProcessor()
        dsp.updateFromState(EqualizerState(enabled = true, bandLevelsMb = List(10) { 900 }, bassBoost = 700, virtualizer = 600))
        val impulseThenSilence = FloatArray(8_192 * channels)
        impulseThenSilence[0] = 0.5f
        impulseThenSilence[1] = 0.5f
        val out = dsp.processFloatArrayForTest(sampleRate, channels, impulseThenSilence)
        assertFiniteAndUnclipped(out, "Impulse decay")
        val tailRms = rms(out, 6_000)
        assertTrue("Expected clean silent tail (< -80 dBFS), got rms=$tailRms", tailRms < 1e-4)
    }

    private fun freqToBin(freqHz: Double, sr: Int, n: Int): Int =
        ((freqHz * n) / sr).toInt().coerceIn(0, n / 2)

    /** Pure Kotlin Hann-windowed Cooley-Tukey Radix-2 FFT returning magnitude spectrum in dB. */
    private fun fftMagnitudesDb(signal: DoubleArray, offset: Int, n: Int): DoubleArray {
        val re = DoubleArray(n)
        val im = DoubleArray(n)
        for (i in 0 until n) {
            val w = 0.5 * (1.0 - kotlin.math.cos(2.0 * PI * i / (n - 1)))
            re[i] = signal[offset + i] * w
        }
        // Bit-reversal permutation
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = kotlin.math.cos(ang)
            val wLenIm = sin(ang)
            var i = 0
            while (i < n) {
                var wRe = 1.0
                var wIm = 0.0
                for (k in 0 until len / 2) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + len / 2] * wRe - im[i + k + len / 2] * wIm
                    val vIm = re[i + k + len / 2] * wIm + im[i + k + len / 2] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + len / 2] = uRe - vRe
                    im[i + k + len / 2] = uIm - vIm
                    val nextRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextRe
                }
                i += len
            }
            len = len shl 1
        }
        return DoubleArray(n / 2 + 1) { idx ->
            val mag = sqrt(re[idx] * re[idx] + im[idx] * im[idx]).coerceAtLeast(1e-12)
            20.0 * log10(mag)
        }
    }
}
