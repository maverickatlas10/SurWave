package com.example.playback

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.example.data.model.EqPresets
import com.example.data.model.EqualizerState

/**
 * Unified, zero-conflict audio DSP controller routing directly into the in-process
 * 64-bit [SurWaveDspAudioProcessor] inside ExoPlayer's [DefaultAudioSink].
 *
 * Legacy platform audiofx (DynamicsProcessing / Equalizer / BassBoost / Virtualizer)
 * are intentionally NOT attached to avoid OEM DSP conflicts, 32-bit float dropouts,
 * double processing, clipping, and inconsistent frequency responses across devices.
 */
@OptIn(UnstableApi::class)
class AudioEffectsController {

    val dspProcessor = SurWaveDspAudioProcessor()

    @Volatile
    private var currentSessionId: Int = 0

    @Volatile
    private var currentState: EqualizerState = EqualizerState(
        bandFrequenciesHz = EqPresets.FREQUENCIES_10_HZ,
        minBandLevelMb = -1200,
        maxBandLevelMb = 1200,
        isHardwareSupported = true,
        outputDeviceName = "64-bit 10-Band DSP + Limiter"
    )

    fun attachToSession(audioSessionId: Int): EqualizerState {
        if (audioSessionId > 0) {
            currentSessionId = audioSessionId
        }
        dspProcessor.updateFromState(currentState)
        currentState = currentState.copy(
            bandFrequenciesHz = EqPresets.FREQUENCIES_10_HZ,
            minBandLevelMb = -1200,
            maxBandLevelMb = 1200,
            isHardwareSupported = true,
            outputDeviceName = dspProcessor.activeEncodingName
        )
        return currentState
    }

    fun applyState(state: EqualizerState) {
        val tenBandLevels = EqPresets.normalizeToTen(state.bandLevelsMb).map {
            it.coerceIn(-1200, 1200)
        }
        val normalized = state.copy(
            bandLevelsMb = tenBandLevels,
            bandFrequenciesHz = EqPresets.FREQUENCIES_10_HZ,
            minBandLevelMb = -1200,
            maxBandLevelMb = 1200,
            bassBoost = state.bassBoost.coerceIn(0, 1000),
            virtualizer = state.virtualizer.coerceIn(0, 1000),
            isHardwareSupported = true,
            outputDeviceName = dspProcessor.activeEncodingName
        )
        currentState = normalized
        dspProcessor.updateFromState(normalized)
    }

    fun getCurrentState(): EqualizerState = currentState

    fun applyOutputChannelSettings(
        stereoBalance: Float,
        monoDownmix: Boolean,
        loudnessNormEnabled: Boolean
    ) {
        dspProcessor.updateOutputChannelParams(
            stereoBalance = stereoBalance.toDouble(),
            monoDownmix = monoDownmix,
            loudnessNormEnabled = loudnessNormEnabled
        )
    }

    fun release() {
        // Keep user's EQ target parameters intact for seamless track/service restarts;
        // reset internal delay/filter buffers on ExoPlayer processor reset instead.
        currentSessionId = 0
    }
}
