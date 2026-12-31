package com.example.playback

import kotlin.math.abs

/**
 * Result of a left/right double-tap seek operation.
 * [displayedSeconds] always matches the actual clamped skip from the origin position.
 */
data class DoubleTapSeekResult(
    val targetMs: Long,
    val displayedSeconds: Int,
    val side: Int,
    val directionChanged: Boolean
)

/**
 * Coordinates rapid double-tap seeks, timeline drag commits, and stale-position guarding
 * so rapid consecutive seeks always accumulate deterministically without fighting ExoPlayer's
 * asynchronous seek callbacks.
 *
 * Pure Kotlin (no Android dependencies) for deterministic JVM unit testing.
 */
class VideoSeekCoordinator(
    private val settleGuardMs: Long = SEEK_SETTLE_GUARD_MS,
    private val settleToleranceMs: Long = SEEK_SETTLE_TOLERANCE_MS
) {
    companion object {
        const val SEEK_SETTLE_GUARD_MS = 650L
        const val SEEK_SETTLE_TOLERANCE_MS = 1_200L
        const val DOUBLE_TAP_RESET_MS = 850L
        const val SIDE_LEFT = -1
        const val SIDE_NONE = 0
        const val SIDE_RIGHT = 1
    }

    var doubleTapSide: Int = SIDE_NONE
        private set
    var doubleTapAccumSec: Int = 0
        private set
    private var doubleTapOriginMs: Long = 0L
    private var doubleTapLastWallMs: Long = 0L

    var pendingSeekTargetMs: Long? = null
        private set
    var lastSeekCommitWallMs: Long = 0L
        private set
    var seekGeneration: Long = 0L
        private set

    fun recordSeekCommit(targetMs: Long, nowMs: Long): Long {
        val safeTarget = targetMs.coerceAtLeast(0L)
        pendingSeekTargetMs = safeTarget
        lastSeekCommitWallMs = nowMs
        seekGeneration++
        return seekGeneration
    }

    /**
     * Computes the exact accumulated target for left (-1) or right (+1) double-taps.
     * - First tap starts from [currentPlayerPosMs].
     * - Repeated same-side taps within [DOUBLE_TAP_RESET_MS] accumulate from the latest
     *   pending target (e.g., +10s -> +20s -> +30s) rather than stale player positions.
     * - Safe clamping at 0 ms and [durationMs].
     */
    fun accumulateDoubleTap(
        side: Int,
        stepSec: Int,
        currentPlayerPosMs: Long,
        durationMs: Long,
        nowMs: Long
    ): DoubleTapSeekResult {
        val normalizedSide = if (side >= 0) SIDE_RIGHT else SIDE_LEFT
        val safeStepSec = stepSec.coerceIn(5, 60)
        val safeDur = durationMs.coerceAtLeast(0L)
        val maxBound = if (safeDur > 0L) safeDur else Long.MAX_VALUE
        val currentSafe = currentPlayerPosMs.coerceIn(0L, maxBound)

        val sameActiveBurst =
            doubleTapSide == normalizedSide &&
                (nowMs - doubleTapLastWallMs) <= DOUBLE_TAP_RESET_MS &&
                pendingSeekTargetMs != null

        val directionChanged = doubleTapSide != SIDE_NONE && doubleTapSide != normalizedSide

        val hasFreshPending = pendingSeekTargetMs != null &&
            (nowMs - lastSeekCommitWallMs) <= settleGuardMs
        val baseMs = if (sameActiveBurst) {
            pendingSeekTargetMs ?: currentSafe
        } else {
            val anchor = if (hasFreshPending) (pendingSeekTargetMs ?: currentSafe) else currentSafe
            doubleTapOriginMs = anchor
            anchor
        }

        val deltaMs = (normalizedSide * safeStepSec).toLong() * 1_000L
        val targetMs = if (safeDur > 0L) {
            (baseMs + deltaMs).coerceIn(0L, safeDur)
        } else {
            (baseMs + deltaMs).coerceAtLeast(0L)
        }

        val actualSkippedSec = if (safeDur > 0L) {
            (abs(targetMs - doubleTapOriginMs) / 1_000L).toInt()
        } else {
            if (sameActiveBurst) doubleTapAccumSec + safeStepSec else safeStepSec
        }

        // If user is already at the exact boundary (e.g. 0:00 rewinding or end forwarding),
        // show the actual delta (0s) instead of falsely claiming a larger skip.
        val displayedSec = actualSkippedSec.coerceAtLeast(0)

        doubleTapSide = normalizedSide
        doubleTapAccumSec = displayedSec
        doubleTapLastWallMs = nowMs
        recordSeekCommit(targetMs, nowMs)

        return DoubleTapSeekResult(
            targetMs = targetMs,
            displayedSeconds = displayedSec,
            side = normalizedSide,
            directionChanged = directionChanged
        )
    }

    /**
     * Returns true when polled [polledPosMs] should update the displayed seekbar position.
     * Prevents stale pre-seek decoder positions from overwriting a freshly requested target.
     */
    fun shouldApplyPolledPosition(
        nowMs: Long,
        polledPosMs: Long,
        isScrubbing: Boolean,
        isHorizDragging: Boolean
    ): Boolean {
        if (isScrubbing || isHorizDragging) return false
        val target = pendingSeekTargetMs ?: return true
        val elapsed = nowMs - lastSeekCommitWallMs
        if (elapsed >= settleGuardMs) {
            pendingSeekTargetMs = null
            return true
        }
        // Decoder reached the requested area early — unlock immediately so playback stays smooth.
        if (abs(polledPosMs - target) <= settleToleranceMs) {
            pendingSeekTargetMs = null
            return true
        }
        return false
    }

    fun resetDoubleTap() {
        doubleTapSide = SIDE_NONE
        doubleTapAccumSec = 0
        doubleTapLastWallMs = 0L
        doubleTapOriginMs = 0L
    }

    fun resetAll() {
        resetDoubleTap()
        pendingSeekTargetMs = null
        lastSeekCommitWallMs = 0L
        seekGeneration = 0L
    }
}

/**
 * Resolves a screen X coordinate into left (rewind), center (play/pause), or right (forward)
 * double-tap zones.
 */
object VideoTapZoneResolver {
    const val ZONE_LEFT = -1
    const val ZONE_CENTER = 0
    const val ZONE_RIGHT = 1

    fun resolveZone(xPx: Float, widthPx: Float): Int {
        val w = widthPx.coerceAtLeast(1f)
        val frac = (xPx / w).coerceIn(0f, 1f)
        return when {
            frac < 0.34f -> ZONE_LEFT
            frac > 0.66f -> ZONE_RIGHT
            else -> ZONE_CENTER
        }
    }
}

/**
 * Independent lifecycle-safe visibility and 1-second inactivity timer controller for the
 * Brightness and Volume video player overlays.
 *
 * Guarantees:
 * - Both overlays start hidden and never appear merely because playback controls are visible.
 * - Brightness interactions never affect the Volume timer, and vice versa.
 * - Holding/dragging keeps only that overlay visible until release, then hides it after EXACTLY
 *   [AUTO_HIDE_DELAY_MS] (1000 ms) of inactivity.
 * - Monotonic tokens prevent stale callbacks from closing a newly restarted overlay.
 */
class IndependentHudController(
    val autoHideDelayMs: Long = AUTO_HIDE_DELAY_MS
) {
    companion object {
        const val AUTO_HIDE_DELAY_MS = 1_000L
    }

    var brightnessVisible: Boolean = false
        private set
    var brightnessAdjusting: Boolean = false
        private set
    var brightnessHideDeadlineMs: Long = 0L
        private set
    var brightnessVersion: Long = 0L
        private set

    var volumeVisible: Boolean = false
        private set
    var volumeAdjusting: Boolean = false
        private set
    var volumeHideDeadlineMs: Long = 0L
        private set
    var volumeVersion: Long = 0L
        private set

    // === Brightness (strictly isolated from Volume) ===

    fun onBrightnessInteractionStart() {
        brightnessVisible = true
        brightnessAdjusting = true
        brightnessHideDeadlineMs = 0L
        brightnessVersion++
    }

    fun onBrightnessInteractionUpdate() {
        brightnessVisible = true
        brightnessAdjusting = true
        brightnessHideDeadlineMs = 0L
    }

    fun onBrightnessInteractionEnd(nowMs: Long) {
        if (!brightnessVisible) return
        brightnessAdjusting = false
        brightnessHideDeadlineMs = nowMs + autoHideDelayMs
        brightnessVersion++
    }

    fun onBrightnessInstantStep(nowMs: Long) {
        brightnessVisible = true
        brightnessAdjusting = false
        brightnessHideDeadlineMs = nowMs + autoHideDelayMs
        brightnessVersion++
    }

    fun shouldScheduleBrightnessHide(): Boolean =
        brightnessVisible && !brightnessAdjusting && brightnessHideDeadlineMs > 0L

    fun onBrightnessHideTimerFired(token: Long, nowMs: Long): Boolean {
        if (token != brightnessVersion || brightnessAdjusting || !brightnessVisible) return false
        if (brightnessHideDeadlineMs > 0L && nowMs < brightnessHideDeadlineMs) return false
        brightnessVisible = false
        brightnessHideDeadlineMs = 0L
        return true
    }

    // === Volume (strictly isolated from Brightness) ===

    fun onVolumeInteractionStart() {
        volumeVisible = true
        volumeAdjusting = true
        volumeHideDeadlineMs = 0L
        volumeVersion++
    }

    fun onVolumeInteractionUpdate() {
        volumeVisible = true
        volumeAdjusting = true
        volumeHideDeadlineMs = 0L
    }

    fun onVolumeInteractionEnd(nowMs: Long) {
        if (!volumeVisible) return
        volumeAdjusting = false
        volumeHideDeadlineMs = nowMs + autoHideDelayMs
        volumeVersion++
    }

    fun onVolumeInstantStep(nowMs: Long) {
        volumeVisible = true
        volumeAdjusting = false
        volumeHideDeadlineMs = nowMs + autoHideDelayMs
        volumeVersion++
    }

    fun shouldScheduleVolumeHide(): Boolean =
        volumeVisible && !volumeAdjusting && volumeHideDeadlineMs > 0L

    fun onVolumeHideTimerFired(token: Long, nowMs: Long): Boolean {
        if (token != volumeVersion || volumeAdjusting || !volumeVisible) return false
        if (volumeHideDeadlineMs > 0L && nowMs < volumeHideDeadlineMs) return false
        volumeVisible = false
        volumeHideDeadlineMs = 0L
        return true
    }

    fun cancelAll() {
        brightnessVisible = false
        brightnessAdjusting = false
        brightnessHideDeadlineMs = 0L
        brightnessVersion++

        volumeVisible = false
        volumeAdjusting = false
        volumeHideDeadlineMs = 0L
        volumeVersion++
    }
}

/**
 * Lightweight process-wide bridge allowing MainActivity's hardware Volume Up/Down key events
 * to drive the active VideoPlayerOverlay's volume state and 1-second overlay directly.
 * Cleared immediately when the video player leaves screen.
 */
object VideoHardwareKeyBridge {
    @Volatile
    private var volumeStepHandler: ((direction: Int) -> Boolean)? = null

    fun attachVolumeKeyHandler(handler: (direction: Int) -> Boolean) {
        volumeStepHandler = handler
    }

    fun detachVolumeKeyHandler() {
        volumeStepHandler = null
    }

    fun dispatchVolumeKey(direction: Int): Boolean =
        volumeStepHandler?.invoke(direction) ?: false
}

/**
 * Pure Kotlin helper keeping the video buffering indicator strictly synchronized with
 * real ExoPlayer state (never stuck true once a video is ready, playing, or rendering frames).
 */
object VideoBufferingStateResolver {
    const val STATE_IDLE = 1
    const val STATE_BUFFERING = 2
    const val STATE_READY = 3
    const val STATE_ENDED = 4

    fun resolveOnPlaybackState(playbackState: Int, isPlaying: Boolean): Boolean =
        playbackState == STATE_BUFFERING && !isPlaying

    fun resolveOnIsPlayingChanged(currentBuffering: Boolean, isPlaying: Boolean): Boolean =
        if (isPlaying) false else currentBuffering

    fun resolveOnFirstFrameRendered(): Boolean = false

    fun reconcile(playbackState: Int, isPlaying: Boolean): Boolean =
        playbackState == STATE_BUFFERING && !isPlaying
}
