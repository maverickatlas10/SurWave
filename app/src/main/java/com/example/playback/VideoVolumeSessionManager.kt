package com.example.playback

import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.ceil

/**
 * Computed speaker step + fine player gain so any 0..1 slider value produces
 * exact audible loudness even when the phone started at 0% (step 0).
 */
data class VideoVolumeOutput(
    val streamStep: Int,
    val playerGain: Float
)

data class VideoVolumeApplyResult(
    val appliedFraction: Float,
    val playerGain: Float,
    val systemOverrideActive: Boolean,
    val blockedBySystem: Boolean
)

/**
 * Abstraction over Android AudioManager so snapshot/override/restore rules
 * are 100% deterministic and unit-testable on JVM.
 */
interface SystemVolumeGateway {
    fun maxStep(): Int
    fun currentStep(): Int
    fun isVolumeFixed(): Boolean
    fun setStreamVolumeSilent(step: Int): Boolean
}

/**
 * Pure math for mapping a 0..1 video slider fraction to an integer hardware
 * STREAM_MUSIC step plus fractional ExoPlayer gain for smooth sub-step control.
 */
object VideoVolumeMath {
    const val MIN_FRACTION = 0.0f
    const val MAX_FRACTION = 1.0f

    fun clamp(value: Float): Float = value.coerceIn(MIN_FRACTION, MAX_FRACTION)

    fun deviceRatio(currentStep: Int, maxStep: Int): Float {
        if (maxStep <= 0) return MAX_FRACTION
        return (currentStep.toFloat() / maxStep.toFloat()).coerceIn(MIN_FRACTION, MAX_FRACTION)
    }

    fun calculateOutput(targetFraction: Float, maxStep: Int): VideoVolumeOutput {
        val clamped = clamp(targetFraction)
        if (maxStep <= 0) {
            return VideoVolumeOutput(streamStep = 0, playerGain = clamped)
        }
        if (clamped <= 0f) {
            return VideoVolumeOutput(streamStep = 0, playerGain = 0f)
        }
        if (clamped >= 1f) {
            return VideoVolumeOutput(streamStep = maxStep, playerGain = 1f)
        }
        val scaled = clamped * maxStep.toFloat()
        val step = ceil(scaled).toInt().coerceIn(1, maxStep)
        val gain = (scaled / step.toFloat()).coerceIn(0f, 1f)
        return VideoVolumeOutput(streamStep = step, playerGain = gain)
    }
}

/**
 * Single-session controller that snapshots the user's pre-video phone media volume
 * strictly once before the first override, applies silent temporary changes while
 * inside a video, and guarantees idempotent restoration on exit/switch/audio play.
 */
class VideoVolumeSessionController(private val gateway: SystemVolumeGateway) {

    @Volatile
    private var savedOriginalStep: Int? = null

    fun isOverrideActive(): Boolean = savedOriginalStep != null

    fun savedBaselineStep(): Int? = savedOriginalStep

    fun readDeviceFraction(): Float =
        VideoVolumeMath.deviceRatio(gateway.currentStep(), gateway.maxStep())

    fun applyVideoVolume(targetFraction: Float): VideoVolumeApplyResult {
        val clamped = VideoVolumeMath.clamp(targetFraction)
        val maxStep = gateway.maxStep()
        val currentStep = gateway.currentStep()

        // Fixed-volume outputs (e.g. certain HDMI/cast docks) cannot adjust STREAM_MUSIC.
        if (gateway.isVolumeFixed() || maxStep <= 0) {
            return VideoVolumeApplyResult(
                appliedFraction = clamped,
                playerGain = clamped,
                systemOverrideActive = false,
                blockedBySystem = clamped > 0f && currentStep == 0 && maxStep > 0
            )
        }

        val hadSnapshot = savedOriginalStep != null
        val baseline = savedOriginalStep ?: currentStep
        val output = VideoVolumeMath.calculateOutput(clamped, maxStep)

        // If user returns strictly to baseline without changing step, no override is needed.
        if (!hadSnapshot && output.streamStep == baseline) {
            return VideoVolumeApplyResult(
                appliedFraction = clamped,
                playerGain = output.playerGain,
                systemOverrideActive = false,
                blockedBySystem = false
            )
        }

        val ok = gateway.setStreamVolumeSilent(output.streamStep)
        if (!ok) {
            // Policy/DND refused changing STREAM_MUSIC; do not retain a false snapshot.
            return VideoVolumeApplyResult(
                appliedFraction = clamped,
                playerGain = clamped,
                systemOverrideActive = hadSnapshot,
                blockedBySystem = true
            )
        }

        if (!hadSnapshot) {
            savedOriginalStep = baseline
        }

        return VideoVolumeApplyResult(
            appliedFraction = clamped,
            playerGain = output.playerGain,
            systemOverrideActive = output.streamStep != savedOriginalStep,
            blockedBySystem = false
        )
    }

    /**
     * Restores the saved pre-video STREAM_MUSIC step silently (flags = 0).
     * Strictly idempotent: if no override was saved, never touches the device volume.
     */
    fun restoreBaseline(): Boolean {
        val original = savedOriginalStep ?: return false
        savedOriginalStep = null
        return gateway.setStreamVolumeSilent(original.coerceIn(0, gateway.maxStep().coerceAtLeast(0)))
    }
}

/**
 * Process-wide coordinator shared by VideoPlayerOverlay, FloatingVideoOverlayService,
 * SurWaveViewModel (audio start / video switch / close), and SurWavePlaybackService cleanup.
 */
object VideoVolumeSessionManager {

    private class AndroidSystemVolumeGateway(context: Context) : SystemVolumeGateway {
        private val audioManager = context.applicationContext
            .getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        override fun maxStep(): Int =
            runCatching { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0 }
                .getOrDefault(0)

        override fun currentStep(): Int =
            runCatching { audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0 }
                .getOrDefault(0)

        override fun isVolumeFixed(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return false
            return runCatching { audioManager?.isVolumeFixed ?: false }.getOrDefault(false)
        }

        override fun setStreamVolumeSilent(step: Int): Boolean {
            val am = audioManager ?: return false
            val max = maxStep()
            val safeStep = step.coerceIn(0, max.coerceAtLeast(0))
            return runCatching {
                // flags = 0 keeps the change completely silent (no system volume popup bar).
                am.setStreamVolume(AudioManager.STREAM_MUSIC, safeStep, 0)
                true
            }.getOrDefault(false)
        }
    }

    @Volatile
    private var controller: VideoVolumeSessionController? = null

    @Volatile
    private var lastSilentWriteElapsedMs: Long = 0L

    @Synchronized
    private fun ensureController(context: Context): VideoVolumeSessionController {
        val existing = controller
        if (existing != null) return existing
        return VideoVolumeSessionController(AndroidSystemVolumeGateway(context.applicationContext)).also {
            controller = it
        }
    }

    fun currentDeviceFraction(context: Context): Float =
        ensureController(context).readDeviceFraction()

    fun isOverrideActive(): Boolean = controller?.isOverrideActive() == true

    fun isRecentSilentWrite(windowMs: Long = 220L): Boolean =
        (android.os.SystemClock.elapsedRealtime() - lastSilentWriteElapsedMs) <= windowMs

    fun apply(
        context: Context,
        targetFraction: Float,
        player: ExoPlayer?
    ): VideoVolumeApplyResult {
        lastSilentWriteElapsedMs = android.os.SystemClock.elapsedRealtime()
        val result = ensureController(context).applyVideoVolume(targetFraction)
        player?.volume = result.playerGain
        return result
    }

    /**
     * Adjusts STREAM_MUSIC cleanly by +1 or -1 hardware step while preserving exact baseline
     * restoration on video exit and keeping the player synchronized with actual Android volume.
     */
    fun stepByHardwareKey(
        context: Context,
        direction: Int,
        player: ExoPlayer?
    ): VideoVolumeApplyResult {
        val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val max = runCatching { am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15 }.getOrDefault(15)
            .coerceAtLeast(1)
        val cur = runCatching { am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0 }.getOrDefault(0)
        val nextStep = (cur + if (direction >= 0) 1 else -1).coerceIn(0, max)
        val targetFrac = nextStep.toFloat() / max.toFloat()
        return apply(context, targetFrac, player)
    }

    fun restoreIfNeeded(context: Context, player: ExoPlayer? = null): Boolean {
        lastSilentWriteElapsedMs = android.os.SystemClock.elapsedRealtime()
        val restored = controller?.restoreBaseline() ?: false
        player?.volume = 1.0f
        return restored
    }
}
