package com.example.ui.screens

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.local.VideoResumeStore
import com.example.data.model.VideoAbRepeatState
import com.example.data.model.VideoItem
import com.example.data.model.VideoScaleMode
import com.example.data.model.VideoTechMeta
import com.example.data.util.TimeFormat
import com.example.playback.FloatingVideoBridge
import com.example.playback.FloatingVideoHandoff
import com.example.playback.IndependentHudController
import com.example.playback.SurWaveVideoPlayerFactory
import com.example.playback.VideoHardwareKeyBridge
import com.example.playback.VideoSeekCoordinator
import com.example.playback.VideoSeekPrecision
import com.example.playback.VideoTapZoneResolver
import com.example.playback.VideoVolumeMath
import com.example.playback.VideoVolumeSessionManager
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SurWave
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Full-screen immersive Video Player redesigned to match the user's reference screenshot:
 * - Edge-to-edge full-screen playback (system bars auto-hidden on open, restored on exit)
 * - Top bar: Back, Title + real metadata subtitle, CC, Settings, Three-dot Menu
 * - Persistent vertical sliders removed: Brightness (left) & Volume (right) overlays start
 *   hidden and appear strictly when adjusted, each hiding independently after exactly 1 second.
 * - Center: Previous Video / Play-Pause / Next Video circular buttons
 * - Bottom: Tabular timestamps + A-B highlighted seekbar + Lock, A→B, Scale (7 modes), Fullscreen/Rotate, PiP
 * - Fast CLOSEST_SYNC seeking + 15s keyframe back-buffer + coalesced double-tap accumulation
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VideoPlayerOverlay(
    video: VideoItem,
    videoQueue: List<VideoItem> = listOf(video),
    initialPositionMs: Long = -1L,
    initialSpeed: Float = 1.0f,
    initialLoopEnabled: Boolean? = null,
    initialAbRepeat: VideoAbRepeatState = VideoAbRepeatState(),
    seekIntervalSeconds: Int = 10,
    onSelectVideo: (VideoItem) -> Unit = {},
    onChangeSeekInterval: (Int) -> Unit = {},
    onPlayAsAudio: (VideoItem, Long) -> Unit = { _, _ -> },
    onShowMessage: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    val accent = palette.accent
    val lifecycleOwner = LocalLifecycleOwner.current
    val inPipMode by com.example.playback.VideoPipController.isInPipMode.collectAsStateWithLifecycle()

    val resolvedQueue = remember(videoQueue, video) {
        if (videoQueue.any { it.id == video.id }) videoQueue else listOf(video) + videoQueue
    }
    val currentIndex = remember(resolvedQueue, video.id) {
        resolvedQueue.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
    }
    val hasPrev = currentIndex > 0
    val hasNext = currentIndex + 1 < resolvedQueue.size

    var isLandscape by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(false) }
    var userInteractionTick by remember { mutableIntStateOf(0) }

    // Independent Brightness & Volume HUD state controller (default HIDDEN, exact 1s independent auto-hide)
    val hudController = remember { IndependentHudController() }
    var brightnessOverlayVisible by remember { mutableStateOf(false) }
    var brightnessHudVersion by remember { mutableLongStateOf(0L) }
    var volumeOverlayVisible by remember { mutableStateOf(false) }
    var volumeHudVersion by remember { mutableLongStateOf(0L) }

    fun syncBrightnessHud() {
        brightnessOverlayVisible = hudController.brightnessVisible
        brightnessHudVersion = hudController.brightnessVersion
    }

    fun syncVolumeHud() {
        volumeOverlayVisible = hudController.volumeVisible
        volumeHudVersion = hudController.volumeVersion
    }

    // Coalesced rapid seeking & double-tap accumulator
    val seekCoordinator = remember(video.id) { VideoSeekCoordinator() }

    var baseSpeed by remember(video.id) { mutableFloatStateOf(initialSpeed.coerceIn(0.5f, 2.0f)) }
    var isHolding2x by remember { mutableStateOf(false) }
    var scaleMode by remember { mutableStateOf(VideoResumeStore.getScaleMode(context)) }
    var showScaleBadge by remember { mutableStateOf(false) }
    var scaleBadgeTick by remember { mutableIntStateOf(0) }
    var loopEnabled by remember(video.id) {
        mutableStateOf(initialLoopEnabled ?: VideoResumeStore.getLoopEnabled(context))
    }
    var abRepeat by remember(video.id) { mutableStateOf(initialAbRepeat) }

    // Player-scoped state shared directly by the single ExoPlayer listener and LaunchedEffect switch block.
    // Never key these on video.id while DisposableEffect(exoPlayer) stays attached, or listener callbacks
    // mutate a discarded MutableState and leave isBuffering/metadata stuck after switching videos.
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(video.durationMs) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubMs by remember { mutableLongStateOf(0L) }

    // Real video dimensions & metadata
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var pixelWidthHeightRatio by remember { mutableFloatStateOf(1f) }
    var techMeta by remember { mutableStateOf(VideoTechMeta(formatLabel = video.formatLabel)) }

    // Double-tap seek feedback (accumulated accurately via seekCoordinator)
    var doubleTapSide by remember(video.id) { mutableIntStateOf(0) }
    var doubleTapAccumSec by remember(video.id) { mutableIntStateOf(0) }
    var doubleTapTick by remember(video.id) { mutableIntStateOf(0) }

    // Horizontal scrub preview
    var horizDragDeltaMs by remember { mutableLongStateOf(0L) }
    var horizDragBaseMs by remember { mutableLongStateOf(0L) }
    var showHorizPreview by remember { mutableStateOf(false) }

    // Brightness (per-window) & Volume (separate in-video session via VideoVolumeSessionManager:
    // starts matched to phone volume, produces real audible sound even from 0%, and restores baseline on exit!)
    var brightnessFrac by remember {
        mutableFloatStateOf(activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f)
    }
    var volumeFrac by remember(video.id) {
        mutableFloatStateOf(VideoVolumeSessionManager.currentDeviceFraction(context))
    }
    var volumeOverrideActive by remember(video.id) { mutableStateOf(false) }
    var shownVolumeBlockToast by remember(video.id) { mutableStateOf(false) }

    // Secondary sheets & dialogs
    var showTracksSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showMoreMenuSheet by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showOverlayPermDialog by remember { mutableStateOf(false) }
    var tracks by remember { mutableStateOf(Tracks.EMPTY) }
    var waitingForOverlayGrant by remember { mutableStateOf(false) }
    var handingOffToFloating by remember { mutableStateOf(false) }

    // Save initial window brightness so exiting or backgrounding restores the phone's exact setting
    val originalWindowBrightness = remember {
        activity?.window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
    var brightnessAdjusted by remember { mutableStateOf(false) }

    fun restoreWindowBrightness() {
        if (!brightnessAdjusted) return
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = originalWindowBrightness
            win.attributes = lp
        }
    }

    fun applyBrightness(next: Float) {
        val clamped = next.coerceIn(0f, 1f)
        brightnessFrac = clamped
        brightnessAdjusted = true
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = if (clamped <= 0.005f) 0.0f else clamped
            win.attributes = lp
        }
    }

    // Automatic one-shot fallback to FFmpeg software-preferred decoding when a hardware codec fails
    var useSoftwareFallback by remember(video.id) { mutableStateOf(false) }
    var fallbackResumePosMs by remember(video.id) { mutableLongStateOf(-1L) }

    // Hardened ExoPlayer instance powered by NextLib NextRenderersFactory (FFmpeg video + audio + subtitle)
    val exoPlayer = remember(useSoftwareFallback) {
        com.example.playback.SurWaveVideoPlayerFactory.create(context, preferSoftware = useSoftwareFallback)
    }

    fun applyVolume(next: Float) {
        val result = VideoVolumeSessionManager.apply(context, next, exoPlayer)
        volumeFrac = result.appliedFraction
        volumeOverrideActive = result.systemOverrideActive
        if (result.blockedBySystem && !shownVolumeBlockToast) {
            shownVolumeBlockToast = true
            onShowMessage(strings.videoVolumeSystemBlocked)
        }
    }

    fun resetVideoVolumeToDeviceDefault() {
        VideoVolumeSessionManager.restoreIfNeeded(context, exoPlayer)
        volumeOverrideActive = false
        volumeFrac = VideoVolumeSessionManager.currentDeviceFraction(context)
    }

    fun performSeek(targetMs: Long, precision: VideoSeekPrecision = VideoSeekPrecision.FAST) {
        val safeDur = durationMs.coerceAtLeast(0L)
        val clamped = if (safeDur > 0L) targetMs.coerceIn(0L, safeDur) else targetMs.coerceAtLeast(0L)
        val params = SurWaveVideoPlayerFactory.resolveSeekParameters(precision)
        exoPlayer.setSeekParameters(params)
        seekCoordinator.recordSeekCommit(clamped, SystemClock.elapsedRealtime())
        exoPlayer.seekTo(clamped)
        positionMs = clamped
        if (precision != VideoSeekPrecision.FAST) {
            exoPlayer.setSeekParameters(SurWaveVideoPlayerFactory.resolveSeekParameters(VideoSeekPrecision.FAST))
        }
    }

    // Full-screen immersive bars + restore original device brightness & native volume on pause/stop/exit
    DisposableEffect(activity, view, lifecycleOwner) {
        val window = activity?.window
        val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    hudController.cancelAll()
                    syncBrightnessHud()
                    syncVolumeHud()
                    restoreWindowBrightness()
                    resetVideoVolumeToDeviceDefault()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (brightnessAdjusted && window != null) {
                        val lp = window.attributes
                        lp.screenBrightness = if (brightnessFrac <= 0.005f) 0.0f else brightnessFrac
                        window.attributes = lp
                    }
                    // Ensure returning to the video always starts aligned with the phone's current media volume
                    resetVideoVolumeToDeviceDefault()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            hudController.cancelAll()
            syncBrightnessHud()
            syncVolumeHud()
            controller?.show(WindowInsetsCompat.Type.systemBars())
            restoreWindowBrightness()
            resetVideoVolumeToDeviceDefault()
        }
    }

    // Hardware volume buttons + external STREAM_MUSIC changes synced directly to the 1-second Volume overlay
    DisposableEffect(context, exoPlayer) {
        VideoHardwareKeyBridge.attachVolumeKeyHandler { direction ->
            val result = VideoVolumeSessionManager.stepByHardwareKey(context, direction, exoPlayer)
            volumeFrac = result.appliedFraction
            volumeOverrideActive = result.systemOverrideActive
            if (result.blockedBySystem && !shownVolumeBlockToast) {
                shownVolumeBlockToast = true
                onShowMessage(strings.videoVolumeSystemBlocked)
            }
            hudController.onVolumeInstantStep(SystemClock.elapsedRealtime())
            syncVolumeHud()
            true
        }

        val volumeReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != "android.media.VOLUME_CHANGED_ACTION") return
                val streamType = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
                if (streamType != AudioManager.STREAM_MUSIC) return
                // Ignore silent writes performed by SurWave's own vertical volume swipe
                if (VideoVolumeSessionManager.isRecentSilentWrite()) return
                val freshFrac = VideoVolumeSessionManager.currentDeviceFraction(context)
                volumeFrac = freshFrac
                volumeOverrideActive = VideoVolumeSessionManager.isOverrideActive()
                exoPlayer.volume = 1.0f
                hudController.onVolumeInstantStep(SystemClock.elapsedRealtime())
                syncVolumeHud()
            }
        }
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        runCatching {
            ContextCompat.registerReceiver(context, volumeReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }

        onDispose {
            VideoHardwareKeyBridge.detachVolumeKeyHandler()
            runCatching { context.unregisterReceiver(volumeReceiver) }
        }
    }

    // Keep screen awake ONLY while video is actively playing; allow auto-sleep when paused or closed
    DisposableEffect(activity, view, isPlaying) {
        val window = activity?.window
        if (isPlaying) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            view.keepScreenOn = true
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            view.keepScreenOn = false
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            view.keepScreenOn = false
        }
    }

    // Read real file size & bitrate off the main thread
    LaunchedEffect(video.uri) {
        val loaded = withContext(Dispatchers.IO) {
            var sizeBytes = 0L
            var bitrate = 0L
            var w = 0
            var h = 0
            runCatching {
                val uri = Uri.parse(video.uri)
                context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst() && !c.isNull(0)) sizeBytes = c.getLong(0)
                }
                if (sizeBytes <= 0L && uri.scheme == "file") {
                    uri.path?.let { p -> sizeBytes = java.io.File(p).length() }
                }
                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(context, uri)
                    bitrate = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
                    w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                } finally {
                    runCatching { mmr.release() }
                }
            }
            VideoTechMeta(width = w, height = h, bitrateBps = bitrate, fileSizeBytes = sizeBytes, formatLabel = video.formatLabel)
        }
        techMeta = loaded
        if (videoWidth == 0 && loaded.width > 0) videoWidth = loaded.width
        if (videoHeight == 0 && loaded.height > 0) videoHeight = loaded.height
    }

    val latestVideoId by androidx.compose.runtime.rememberUpdatedState(video.id)
    val latestHasNext by androidx.compose.runtime.rememberUpdatedState(hasNext)
    val latestQueue by androidx.compose.runtime.rememberUpdatedState(resolvedQueue)
    val latestIndex by androidx.compose.runtime.rememberUpdatedState(currentIndex)
    val latestLoop by androidx.compose.runtime.rememberUpdatedState(loopEnabled)
    val latestOnSelectVideo by androidx.compose.runtime.rememberUpdatedState(onSelectVideo)

    fun persistNow() {
        VideoResumeStore.savePosition(context, latestVideoId, exoPlayer.currentPosition, exoPlayer.duration)
    }

    LaunchedEffect(video.id, video.uri, exoPlayer) {
        val startMs = when {
            fallbackResumePosMs >= 0L -> fallbackResumePosMs.also { fallbackResumePosMs = -1L }
            initialPositionMs >= 0L -> initialPositionMs
            else -> VideoResumeStore.getResumePosition(context, video.id)
        }
        seekCoordinator.resetAll()
        doubleTapSide = 0
        doubleTapAccumSec = 0
        isBuffering = true
        seekCoordinator.recordSeekCommit(startMs.coerceAtLeast(0L), SystemClock.elapsedRealtime())
        positionMs = startMs.coerceAtLeast(0L)
        durationMs = video.durationMs
        videoWidth = 0
        videoHeight = 0
        pixelWidthHeightRatio = 1f
        techMeta = VideoTechMeta(formatLabel = video.formatLabel)
        tracks = Tracks.EMPTY
        isPlaying = true
        exoPlayer.stop()
        exoPlayer.setSeekParameters(SurWaveVideoPlayerFactory.resolveSeekParameters(VideoSeekPrecision.FAST))
        exoPlayer.setMediaItem(MediaItem.fromUri(video.uri))
        exoPlayer.repeatMode = if (loopEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        exoPlayer.setPlaybackSpeed(baseSpeed)
        // Always start every new video matched 1:1 with the phone's current STREAM_MUSIC volume
        resetVideoVolumeToDeviceDefault()
        exoPlayer.prepare()
        if (startMs > 0L) exoPlayer.seekTo(startMs)
        exoPlayer.playWhenReady = true
    }

    // Listener + clean release & resume persistence
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                isBuffering = com.example.playback.VideoBufferingStateResolver.resolveOnIsPlayingChanged(
                    currentBuffering = isBuffering,
                    isPlaying = playing
                )
                if (!playing) persistNow()
            }

            override fun onRenderedFirstFrame() {
                isBuffering = com.example.playback.VideoBufferingStateResolver.resolveOnFirstFrameRendered()
            }

            override fun onTracksChanged(t: Tracks) {
                tracks = t
                val vFmt = t.groups.firstOrNull { it.type == C.TRACK_TYPE_VIDEO }?.let { g ->
                    if (g.length > 0) g.getTrackFormat(0) else null
                }
                if (vFmt != null) {
                    val fmtBitrate = vFmt.bitrate.takeIf { it > 0 }?.toLong() ?: techMeta.bitrateBps
                    techMeta = techMeta.copy(
                        width = if (vFmt.width > 0) vFmt.width else techMeta.width,
                        height = if (vFmt.height > 0) vFmt.height else techMeta.height,
                        bitrateBps = fmtBitrate
                    )
                }
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.width > 0 && size.height > 0) {
                    videoWidth = size.width
                    videoHeight = size.height
                    pixelWidthHeightRatio = if (size.pixelWidthHeightRatio > 0f) size.pixelWidthHeightRatio else 1f
                    techMeta = techMeta.copy(width = size.width, height = size.height)
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = com.example.playback.VideoBufferingStateResolver.resolveOnPlaybackState(
                    playbackState = state,
                    isPlaying = exoPlayer.isPlaying
                )
                if (exoPlayer.duration > 0L) durationMs = exoPlayer.duration
                if (state == Player.STATE_ENDED && !latestLoop) {
                    VideoResumeStore.clearPosition(context, latestVideoId)
                    if (latestHasNext) {
                        val nextIdx = latestIndex + 1
                        latestQueue.getOrNull(nextIdx)?.let { latestOnSelectVideo(it) }
                    }
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                isBuffering = false
                if (!useSoftwareFallback) {
                    fallbackResumePosMs = exoPlayer.currentPosition.coerceAtLeast(positionMs).coerceAtLeast(0L)
                    useSoftwareFallback = true
                    return
                }
                val msg = error.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "This device lacks a decoder for ${video.formatLabel}"
                onShowMessage(msg)
            }
        }
        exoPlayer.addListener(listener)
        com.example.playback.VideoPipController.isVideoActive = true
        activity?.let { com.example.playback.VideoPipController.syncAutoEnterParams(it) }
        onDispose {
            com.example.playback.VideoPipController.isVideoActive = false
            activity?.let { com.example.playback.VideoPipController.syncAutoEnterParams(it) }
            exoPlayer.removeListener(listener)
            resetVideoVolumeToDeviceDefault()
            if (!handingOffToFloating) {
                persistNow()
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            exoPlayer.release()
        }
    }

    // Progress ticker + A-B Repeat check + periodic resume persistence
    LaunchedEffect(exoPlayer, abRepeat) {
        var tickCount = 0
        while (true) {
            val cur = exoPlayer.currentPosition.coerceAtLeast(0L)
            isBuffering = com.example.playback.VideoBufferingStateResolver.reconcile(
                playbackState = exoPlayer.playbackState,
                isPlaying = exoPlayer.isPlaying
            )
            abRepeat.shouldLoopBack(cur)?.let { loopStart ->
                performSeek(loopStart, VideoSeekPrecision.EXACT)
            } ?: run {
                val now = SystemClock.elapsedRealtime()
                if (seekCoordinator.shouldApplyPolledPosition(now, cur, isScrubbing, showHorizPreview)) {
                    positionMs = cur
                    if (exoPlayer.duration > 0L) durationMs = exoPlayer.duration
                }
            }
            tickCount++
            if (tickCount >= 12) { // ~3s
                tickCount = 0
                if (exoPlayer.isPlaying) persistNow()
            }
            delay(250L)
        }
    }

    // Auto-hide general playback controls after 2 seconds while playing (completely separate from Brightness/Volume timers)
    val anySheetOpen = showTracksSheet || showSettingsSheet || showMoreMenuSheet || showInfoDialog || showOverlayPermDialog
    LaunchedEffect(controlsVisible, userInteractionTick, isPlaying, anySheetOpen, isScrubbing) {
        if (controlsVisible && isPlaying && !anySheetOpen && !isScrubbing) {
            delay(2000L)
            controlsVisible = false
        }
    }

    // Independent Brightness overlay 1-second auto-hide timer (cancelled/restarted solely by Brightness interactions)
    LaunchedEffect(brightnessHudVersion) {
        val token = brightnessHudVersion
        if (hudController.shouldScheduleBrightnessHide()) {
            val deadline = hudController.brightnessHideDeadlineMs
            while (true) {
                val rem = deadline - SystemClock.elapsedRealtime()
                if (rem <= 0L) break
                delay(rem)
            }
            if (hudController.onBrightnessHideTimerFired(token, SystemClock.elapsedRealtime())) {
                brightnessOverlayVisible = false
            }
        }
    }

    // Independent Volume overlay 1-second auto-hide timer (cancelled/restarted solely by Volume interactions)
    LaunchedEffect(volumeHudVersion) {
        val token = volumeHudVersion
        if (hudController.shouldScheduleVolumeHide()) {
            val deadline = hudController.volumeHideDeadlineMs
            while (true) {
                val rem = deadline - SystemClock.elapsedRealtime()
                if (rem <= 0L) break
                delay(rem)
            }
            if (hudController.onVolumeHideTimerFired(token, SystemClock.elapsedRealtime())) {
                volumeOverlayVisible = false
            }
        }
    }

    LaunchedEffect(doubleTapTick) {
        if (doubleTapSide != 0) {
            delay(VideoSeekCoordinator.DOUBLE_TAP_RESET_MS)
            seekCoordinator.resetDoubleTap()
            doubleTapSide = 0
            doubleTapAccumSec = 0
        }
    }

    LaunchedEffect(scaleBadgeTick) {
        if (showScaleBadge) {
            delay(1100L)
            showScaleBadge = false
        }
    }

    // Helper: hand off cleanly to system overlay floating window
    fun launchFloatingWindow() {
        if (!FloatingVideoBridge.canDrawOverlays(context)) {
            waitingForOverlayGrant = true
            showOverlayPermDialog = true
            return
        }
        persistNow()
        resetVideoVolumeToDeviceDefault()
        handingOffToFloating = true
        val handoff = FloatingVideoHandoff(
            queue = resolvedQueue,
            currentIndex = currentIndex,
            startPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
            playbackSpeed = baseSpeed,
            loopEnabled = loopEnabled,
            abRepeat = abRepeat,
            accentColorInt = accent.toArgb(),
            isPlaying = exoPlayer.isPlaying
        )
        FloatingVideoBridge.start(context, handoff)
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDismiss()
    }

    // Helper: enter native Android Picture-in-Picture (zero overlay permission needed!)
    fun launchNativePip() {
        val act = activity ?: return
        persistNow()
        val vs = exoPlayer.videoSize
        val entered = com.example.playback.VideoPipController.enterPipIfSupported(
            activity = act,
            width = if (vs.width > 0) vs.width else 16,
            height = if (vs.height > 0) vs.height else 9
        )
        if (!entered) {
            onShowMessage(strings.pipNotSupportedMsg)
        } else {
            controlsVisible = false
        }
    }

    // Overlay settings permission return launcher
    val overlayPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (waitingForOverlayGrant) {
            waitingForOverlayGrant = false
            if (FloatingVideoBridge.canDrawOverlays(context)) {
                launchFloatingWindow()
            }
        }
    }

    // External subtitle file picker (.SRT / .VTT / .ASS / .SSA / .TTML)
    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                var displayName = "sub.srt"
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) displayName = c.getString(0) ?: displayName
                }
                val ext = displayName.substringAfterLast('.', "srt").lowercase()
                val mime = when (ext) {
                    "vtt" -> MimeTypes.TEXT_VTT
                    "ass", "ssa" -> MimeTypes.TEXT_SSA
                    "ttml", "xml" -> MimeTypes.APPLICATION_TTML
                    else -> MimeTypes.APPLICATION_SUBRIP
                }
                val curPos = exoPlayer.currentPosition
                val wasPlaying = exoPlayer.isPlaying
                val subConfig = MediaItem.SubtitleConfiguration.Builder(uri)
                    .setMimeType(mime)
                    .setLanguage("en")
                    .setLabel(displayName.substringBeforeLast('.').ifBlank { "External Subtitle" })
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                val newItem = MediaItem.Builder()
                    .setUri(video.uri)
                    .setSubtitleConfigurations(listOf(subConfig))
                    .build()
                exoPlayer.setMediaItem(newItem, curPos)
                exoPlayer.prepare()
                exoPlayer.playWhenReady = wasPlaying
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .build()
                onShowMessage(strings.subtitleLoadedToast)
            }.onFailure {
                onShowMessage(strings.subtitleLoadError)
            }
        }
    }

    BackHandler {
        if (isLocked) {
            controlsVisible = true
            userInteractionTick++
        } else {
            persistNow()
            resetVideoVolumeToDeviceDefault()
            restoreWindowBrightness()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            onDismiss()
        }
    }

    // Map all 7 scaling modes accurately
    val exoResizeMode = when (scaleMode) {
        VideoScaleMode.FIT, VideoScaleMode.ORIGINAL -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        VideoScaleMode.FILL, VideoScaleMode.STRETCH, VideoScaleMode.RATIO_16_9, VideoScaleMode.RATIO_4_3 ->
            AspectRatioFrameLayout.RESIZE_MODE_FILL
        VideoScaleMode.CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    }
    val videoFrameModifier = when (scaleMode) {
        VideoScaleMode.RATIO_16_9 -> Modifier.fillMaxWidth().aspectRatio(16f / 9f)
        VideoScaleMode.RATIO_4_3 -> Modifier.fillMaxWidth().aspectRatio(4f / 3f)
        VideoScaleMode.ORIGINAL -> {
            if (videoWidth > 0 && videoHeight > 0) {
                val ratio = ((videoWidth * pixelWidthHeightRatio) / videoHeight.toFloat()).coerceIn(0.3f, 4f)
                Modifier.aspectRatio(ratio)
            } else {
                Modifier.fillMaxSize()
            }
        }
        VideoScaleMode.FIT, VideoScaleMode.FILL, VideoScaleMode.CROP, VideoScaleMode.STRETCH -> Modifier.fillMaxSize()
    }

    val metadataSubtitle = remember(techMeta, video.resolutionLabel, video.formatLabel) {
        techMeta.formatSummaryLine(video.resolutionLabel, video.formatLabel)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        // Video Surface wrapped in exact 7-mode scaling container; always keep PlayerView bound to active exoPlayer
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = exoResizeMode
                }
            },
            update = { pv ->
                if (pv.player !== exoPlayer) {
                    pv.player = exoPlayer
                }
                pv.resizeMode = exoResizeMode
            },
            modifier = videoFrameModifier
        )

        // Full-screen gesture capture layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLocked, seekIntervalSeconds, baseSpeed, durationMs) {
                    detectTapGestures(
                        onTap = {
                            controlsVisible = !controlsVisible
                            userInteractionTick++
                        },
                        onDoubleTap = { offset ->
                            if (isLocked) return@detectTapGestures
                            when (VideoTapZoneResolver.resolveZone(offset.x, size.width.toFloat())) {
                                VideoTapZoneResolver.ZONE_CENTER -> {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                }
                                VideoTapZoneResolver.ZONE_LEFT, VideoTapZoneResolver.ZONE_RIGHT -> {
                                    val side = if (offset.x > size.width / 2f) {
                                        VideoSeekCoordinator.SIDE_RIGHT
                                    } else {
                                        VideoSeekCoordinator.SIDE_LEFT
                                    }
                                    val now = SystemClock.elapsedRealtime()
                                    val res = seekCoordinator.accumulateDoubleTap(
                                        side = side,
                                        stepSec = seekIntervalSeconds,
                                        currentPlayerPosMs = exoPlayer.currentPosition,
                                        durationMs = durationMs,
                                        nowMs = now
                                    )
                                    exoPlayer.setSeekParameters(
                                        SurWaveVideoPlayerFactory.resolveSeekParameters(VideoSeekPrecision.FAST)
                                    )
                                    exoPlayer.seekTo(res.targetMs)
                                    positionMs = res.targetMs
                                    doubleTapAccumSec = res.displayedSeconds
                                    doubleTapSide = res.side
                                    doubleTapTick++
                                }
                            }
                        },
                        onPress = {
                            if (isLocked) return@detectTapGestures
                            val holdJob = kotlinx.coroutines.withTimeoutOrNull(360L) {
                                tryAwaitRelease()
                            }
                            if (holdJob == null) {
                                isHolding2x = true
                                exoPlayer.setPlaybackSpeed(2.0f)
                                tryAwaitRelease()
                                isHolding2x = false
                                exoPlayer.setPlaybackSpeed(baseSpeed)
                            }
                        }
                    )
                }
                .pointerInput(isLocked, durationMs) {
                    if (isLocked) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = {
                            horizDragBaseMs = seekCoordinator.pendingSeekTargetMs ?: exoPlayer.currentPosition
                            horizDragDeltaMs = 0L
                            showHorizPreview = true
                        },
                        onDragEnd = {
                            if (showHorizPreview) {
                                val target = (horizDragBaseMs + horizDragDeltaMs).coerceIn(0L, durationMs.coerceAtLeast(1L))
                                performSeek(target, VideoSeekPrecision.FAST)
                            }
                            showHorizPreview = false
                            horizDragDeltaMs = 0L
                        },
                        onDragCancel = {
                            showHorizPreview = false
                            horizDragDeltaMs = 0L
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val pxPerScreen = size.width.toFloat().coerceAtLeast(1f)
                            horizDragDeltaMs += ((dragAmount / pxPerScreen) * 120_000f).toLong()
                        }
                    )
                }
                .pointerInput(isLocked) {
                    if (isLocked) return@pointerInput
                    var dragIsLeft = false
                    var startBrightness = 0.5f
                    var startVolume = 1.0f
                    var accumFrac = 0f
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            dragIsLeft = offset.x < size.width / 2f
                            accumFrac = 0f
                            startBrightness = activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: brightnessFrac
                            startVolume = volumeFrac
                            if (dragIsLeft) {
                                hudController.onBrightnessInteractionStart()
                                syncBrightnessHud()
                            } else {
                                hudController.onVolumeInteractionStart()
                                syncVolumeHud()
                            }
                        },
                        onDragEnd = {
                            val now = SystemClock.elapsedRealtime()
                            if (dragIsLeft) {
                                hudController.onBrightnessInteractionEnd(now)
                                syncBrightnessHud()
                            } else {
                                hudController.onVolumeInteractionEnd(now)
                                syncVolumeHud()
                            }
                        },
                        onDragCancel = {
                            val now = SystemClock.elapsedRealtime()
                            if (dragIsLeft) {
                                hudController.onBrightnessInteractionEnd(now)
                                syncBrightnessHud()
                            } else {
                                hudController.onVolumeInteractionEnd(now)
                                syncVolumeHud()
                            }
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            accumFrac += (-dragAmount / (h * 0.65f))
                            if (dragIsLeft) {
                                applyBrightness(startBrightness + accumFrac)
                                hudController.onBrightnessInteractionUpdate()
                                syncBrightnessHud()
                            } else {
                                applyVolume(startVolume + accumFrac)
                                hudController.onVolumeInteractionUpdate()
                                syncVolumeHud()
                            }
                        }
                    )
                }
        )

        // Buffering indicator shows immediately on switch/buffering and disappears instantaneously once ready/playing
        AnimatedVisibility(
            visible = isBuffering && !inPipMode && !showHorizPreview,
            enter = EnterTransition.None,
            exit = ExitTransition.None,
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.56f),
                modifier = Modifier.size(56.dp).testTag("video_buffering_indicator")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = accent,
                        trackColor = Color.White.copy(alpha = 0.22f),
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }

        // Double-tap seek feedback ripple
        AnimatedVisibility(
            visible = doubleTapSide == -1,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 76.dp)
        ) {
            SeekRipplePill(isForward = false, seconds = doubleTapAccumSec)
        }
        AnimatedVisibility(
            visible = doubleTapSide == 1,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 76.dp)
        ) {
            SeekRipplePill(isForward = true, seconds = doubleTapAccumSec)
        }

        // 2× Speed badge while holding
        AnimatedVisibility(
            visible = isHolding2x,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.8f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.holdSpeed2x, color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Rounded.FastForward, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Scaling mode transient badge
        AnimatedVisibility(
            visible = showScaleBadge,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.74f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
            ) {
                Text(
                    text = scaleModeLabel(scaleMode, strings),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                )
            }
        }

        // Horizontal scrub preview card
        AnimatedVisibility(
            visible = showHorizPreview,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val previewMs = (horizDragBaseMs + horizDragDeltaMs).coerceIn(0L, durationMs.coerceAtLeast(1L))
            val deltaSec = (horizDragDeltaMs / 1000L).toInt()
            val deltaText = if (deltaSec >= 0) "+${deltaSec}s" else "${deltaSec}s"
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.76f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = TimeFormat.formatDuration(previewMs),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(text = deltaText, style = MaterialTheme.typography.labelLarge, color = accent)
                }
            }
        }

        // Locked Screen Overlay (unlock button only)
        if (isLocked) {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 24.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .clickable {
                            isLocked = false
                            controlsVisible = true
                            userInteractionTick++
                        }
                        .testTag("video_unlock_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = strings.tapToUnlock, tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.tapToUnlock, color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        } else if (!inPipMode) {
            // === TOP BAR (Back, Title + metadata, CC, Settings, Three-Dot Menu) ===
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.74f), Color.Transparent))
                        )
                        .displayCutoutPadding()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            persistNow()
                            resetVideoVolumeToDeviceDefault()
                            restoreWindowBrightness()
                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            onDismiss()
                        },
                        modifier = Modifier.testTag("video_close_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back, tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (metadataSubtitle.isNotBlank()) {
                            Text(
                                text = metadataSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            userInteractionTick++
                            showTracksSheet = true
                        },
                        modifier = Modifier.testTag("video_tracks_button")
                    ) {
                        Icon(Icons.Rounded.ClosedCaption, contentDescription = strings.videoTracksLabel, tint = Color.White)
                    }
                    IconButton(
                        onClick = {
                            userInteractionTick++
                            showSettingsSheet = true
                        },
                        modifier = Modifier.testTag("video_settings_button")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = strings.videoSettingsLabel, tint = Color.White)
                    }
                    IconButton(
                        onClick = {
                            userInteractionTick++
                            showMoreMenuSheet = true
                        },
                        modifier = Modifier.testTag("video_more_menu_button")
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = strings.moreOptionsLabel, tint = Color.White)
                    }
                }
            }

            // === LEFT VERTICAL BRIGHTNESS OVERLAY (strictly gesture-triggered, independent 1s auto-hide) ===
            AnimatedVisibility(
                visible = brightnessOverlayVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .displayCutoutPadding()
                    .padding(start = 16.dp)
            ) {
                VideoVerticalPillSlider(
                    icon = Icons.Rounded.BrightnessHigh,
                    contentDescription = strings.brightnessLabel,
                    fraction = brightnessFrac,
                    accent = accent,
                    showPercent = true,
                    testTag = "video_brightness_slider",
                    onDragStart = {
                        hudController.onBrightnessInteractionStart()
                        syncBrightnessHud()
                    },
                    onDragEnd = {
                        hudController.onBrightnessInteractionEnd(SystemClock.elapsedRealtime())
                        syncBrightnessHud()
                    },
                    onFractionChange = {
                        applyBrightness(it)
                        hudController.onBrightnessInteractionUpdate()
                        syncBrightnessHud()
                    }
                )
            }

            // === RIGHT VERTICAL VOLUME OVERLAY (strictly gesture/key-triggered, independent 1s auto-hide) ===
            AnimatedVisibility(
                visible = volumeOverlayVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .displayCutoutPadding()
                    .padding(end = 16.dp)
            ) {
                VideoVerticalPillSlider(
                    icon = if (volumeFrac <= 0.001f) {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = strings.volumeLabel,
                    fraction = volumeFrac,
                    accent = accent,
                    showPercent = true,
                    highlightValue = volumeOverrideActive,
                    testTag = "video_volume_slider",
                    onDragStart = {
                        hudController.onVolumeInteractionStart()
                        syncVolumeHud()
                    },
                    onDragEnd = {
                        hudController.onVolumeInteractionEnd(SystemClock.elapsedRealtime())
                        syncVolumeHud()
                    },
                    onFractionChange = {
                        applyVolume(it)
                        hudController.onVolumeInteractionUpdate()
                        syncVolumeHud()
                    }
                )
            }

            // === CENTER: PREVIOUS / PLAY-PAUSE / NEXT VIDEO (hidden while scaling label shows!) ===
            AnimatedVisibility(
                visible = controlsVisible && !showScaleBadge,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.48f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = if (hasPrev) 0.28f else 0.12f)),
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .clickable(enabled = hasPrev) {
                                persistNow()
                                resetVideoVolumeToDeviceDefault()
                                onSelectVideo(resolvedQueue[currentIndex - 1])
                                userInteractionTick++
                            }
                            .testTag("video_prev_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = strings.previousVideoLabel,
                                tint = Color.White.copy(alpha = if (hasPrev) 1f else 0.35f),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f)),
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                userInteractionTick++
                            }
                            .testTag("video_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.48f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = if (hasNext) 0.28f else 0.12f)),
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .clickable(enabled = hasNext) {
                                persistNow()
                                resetVideoVolumeToDeviceDefault()
                                onSelectVideo(resolvedQueue[currentIndex + 1])
                                userInteractionTick++
                            }
                            .testTag("video_next_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = strings.nextVideoLabel,
                                tint = Color.White.copy(alpha = if (hasNext) 1f else 0.35f),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }

            // === BOTTOM: SEEKBAR + LOCK, A→B, SCALE, FULLSCREEN/ROTATE, FLOATING WINDOW ===
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))
                        )
                        .displayCutoutPadding()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val safeDur = durationMs.coerceAtLeast(1L)
                    val shownMs = if (isScrubbing) scrubMs else positionMs
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = TimeFormat.formatDuration(shownMs),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        VideoSeekBarWithAb(
                            positionMs = shownMs,
                            durationMs = safeDur,
                            abRepeat = abRepeat,
                            accent = accent,
                            onSeekPreview = { target ->
                                isScrubbing = true
                                scrubMs = target
                                userInteractionTick++
                            },
                            onSeekCommit = { target ->
                                performSeek(target, VideoSeekPrecision.FAST)
                                scrubMs = target
                                isScrubbing = false
                                userInteractionTick++
                            },
                            onSeekCancel = {
                                isScrubbing = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = TimeFormat.formatDuration(safeDur),
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left: Lock + A→B Pill
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VideoCircularIconButton(
                                icon = Icons.Rounded.Lock,
                                contentDescription = strings.screenLockedLabel,
                                testTag = "video_lock_button",
                                onClick = {
                                    isLocked = true
                                    controlsVisible = true
                                    userInteractionTick++
                                }
                            )

                            val abLabel = when {
                                abRepeat.isActive -> "A⇄B"
                                abRepeat.hasPointAOnly -> "A→?"
                                else -> "A→B"
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (abRepeat.isActive || abRepeat.hasPointAOnly) {
                                    accent.copy(alpha = 0.28f)
                                } else {
                                    Color.Black.copy(alpha = 0.46f)
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (abRepeat.isActive || abRepeat.hasPointAOnly) {
                                        accent.copy(alpha = 0.9f)
                                    } else {
                                        Color.White.copy(alpha = 0.26f)
                                    }
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        abRepeat = abRepeat.nextStep(exoPlayer.currentPosition, safeDur)
                                        userInteractionTick++
                                    }
                                    .testTag("video_ab_repeat_button")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = abLabel,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }

                        // Right: Scale Mode (7 modes) + Fullscreen/Rotate + Floating Window
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VideoCircularIconButton(
                                icon = Icons.Rounded.FitScreen,
                                contentDescription = strings.screenScalingLabel,
                                active = scaleMode != VideoScaleMode.FIT,
                                accent = accent,
                                testTag = "video_scale_cycle_button",
                                onClick = {
                                    scaleMode = scaleMode.next()
                                    VideoResumeStore.saveScaleMode(context, scaleMode)
                                    showScaleBadge = true
                                    scaleBadgeTick++
                                    userInteractionTick++
                                }
                            )
                            VideoCircularIconButton(
                                icon = if (isLandscape) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = strings.fullscreenLabel,
                                active = isLandscape,
                                accent = accent,
                                testTag = "video_fullscreen_button",
                                onClick = {
                                    isLandscape = !isLandscape
                                    activity?.requestedOrientation = if (isLandscape) {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    } else {
                                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                    }
                                    userInteractionTick++
                                }
                            )
                            VideoCircularIconButton(
                                icon = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = strings.nativePipLabel,
                                accent = accent,
                                testTag = "video_native_pip_button",
                                onClick = { launchNativePip() }
                            )
                        }
                    }
                }
            }
        }
    }

    // === AUDIO TRACKS & SUBTITLES (CC) SHEET ===
    if (showTracksSheet) {
        val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
        val textDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)

        ModalBottomSheet(
            onDismissRequest = { showTracksSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.sheetBg,
            contentColor = palette.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(strings.videoTracksLabel, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Audiotrack, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.audioTrackLabel, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                }
                if (audioGroups.isEmpty()) {
                    Text("Default Audio", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                } else {
                    audioGroups.forEachIndexed { gIdx, group ->
                        for (tIdx in 0 until group.length) {
                            val fmt = group.getTrackFormat(tIdx)
                            val label = fmt.label ?: fmt.language?.uppercase() ?: "Audio Track ${gIdx + 1}"
                            TrackPickRow(label = label, selected = group.isTrackSelected(tIdx), accent = accent) {
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, tIdx))
                                    .build()
                                showTracksSheet = false
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ClosedCaption, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.subtitleTrackLabel, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                }
                TrackPickRow(label = strings.subtitlesOff, selected = textDisabled || textGroups.isEmpty(), accent = accent) {
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                    showTracksSheet = false
                }
                textGroups.forEachIndexed { gIdx, group ->
                    for (tIdx in 0 until group.length) {
                        val fmt = group.getTrackFormat(tIdx)
                        val label = fmt.label ?: fmt.language?.uppercase() ?: "Subtitle ${gIdx + 1}"
                        TrackPickRow(label = label, selected = !textDisabled && group.isTrackSelected(tIdx), accent = accent) {
                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, tIdx))
                                .build()
                            showTracksSheet = false
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        showTracksSheet = false
                        subtitlePicker.launch(arrayOf("*/*"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("video_load_subtitle_button")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = palette.onAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.loadSubtitleFile, color = palette.onAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    // === SETTINGS SHEET (Speed, Seek Interval, ALL 7 Scaling Modes) ===
    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.sheetBg,
            contentColor = palette.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(strings.videoSettingsLabel, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.seekIntervalLabel, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            val active = seekIntervalSeconds == sec
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) accent else palette.glassSurface,
                                modifier = Modifier.weight(1f).clickable { onChangeSeekInterval(sec) }.testTag("video_seek_interval_$sec")
                            ) {
                                Text(
                                    text = "${sec}s",
                                    color = if (active) palette.onAccent else palette.textPrimary,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(vertical = 11.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.playbackSpeed, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                            val active = kotlin.math.abs(baseSpeed - sp) < 0.01f
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) accent else palette.glassSurface,
                                modifier = Modifier.weight(1f).clickable {
                                    baseSpeed = sp
                                    exoPlayer.setPlaybackSpeed(sp)
                                }
                            ) {
                                Text(
                                    text = "${sp}x",
                                    color = if (active) palette.onAccent else palette.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.screenScalingLabel, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        VideoScaleMode.entries.forEach { mode ->
                            val active = scaleMode == mode
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) accent else palette.glassSurface,
                                border = BorderStroke(1.dp, if (active) accent else palette.divider),
                                modifier = Modifier
                                    .clickable {
                                        scaleMode = mode
                                        VideoResumeStore.saveScaleMode(context, mode)
                                        showScaleBadge = true
                                        scaleBadgeTick++
                                    }
                                    .testTag("video_scale_option_${mode.code}")
                            ) {
                                Text(
                                    text = scaleModeLabel(mode, strings),
                                    color = if (active) palette.onAccent else palette.textPrimary,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // === THREE-DOT MORE MENU SHEET ===
    if (showMoreMenuSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreMenuSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.sheetBg,
            contentColor = palette.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(strings.moreOptionsLabel, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                Spacer(modifier = Modifier.height(2.dp))

                VideoMenuActionRow(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    title = strings.nativePipLabel,
                    accent = accent
                ) {
                    showMoreMenuSheet = false
                    launchNativePip()
                }

                VideoMenuActionRow(
                    icon = androidx.compose.material.icons.Icons.Rounded.MusicNote,
                    title = strings.playAsAudioLabel,
                    accent = accent
                ) {
                    showMoreMenuSheet = false
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    persistNow()
                    resetVideoVolumeToDeviceDefault()
                    restoreWindowBrightness()
                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    onPlayAsAudio(video, pos)
                }

                VideoMenuActionRow(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    title = strings.floatingWindowLabel,
                    accent = accent
                ) {
                    showMoreMenuSheet = false
                    launchFloatingWindow()
                }

                VideoMenuActionRow(
                    icon = if (loopEnabled) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    title = strings.loopVideoLabel,
                    trailing = if (loopEnabled) "ON" else "OFF",
                    accent = accent,
                    isActive = loopEnabled
                ) {
                    loopEnabled = !loopEnabled
                    exoPlayer.repeatMode = if (loopEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                    VideoResumeStore.saveLoopEnabled(context, loopEnabled)
                }

                VideoMenuActionRow(
                    icon = Icons.Rounded.AspectRatio,
                    title = strings.screenScalingLabel,
                    trailing = scaleModeLabel(scaleMode, strings),
                    accent = accent
                ) {
                    showMoreMenuSheet = false
                    showSettingsSheet = true
                }

                val abTrailing = when {
                    abRepeat.isActive -> "${TimeFormat.formatDuration(abRepeat.pointAMs!!)} - ${TimeFormat.formatDuration(abRepeat.pointBMs!!)}"
                    abRepeat.hasPointAOnly -> "A: ${TimeFormat.formatDuration(abRepeat.pointAMs!!)}"
                    else -> "OFF"
                }
                VideoMenuActionRow(
                    icon = Icons.Rounded.Repeat,
                    title = when {
                        abRepeat.isActive -> strings.abClearLabel
                        abRepeat.hasPointAOnly -> strings.abSetPointB
                        else -> strings.abSetPointA
                    },
                    trailing = abTrailing,
                    accent = accent,
                    isActive = abRepeat.isActive || abRepeat.hasPointAOnly
                ) {
                    abRepeat = abRepeat.nextStep(exoPlayer.currentPosition, durationMs.coerceAtLeast(1L))
                    showMoreMenuSheet = false
                }

                VideoMenuActionRow(
                    icon = Icons.Rounded.ScreenRotation,
                    title = strings.orientationLabel,
                    trailing = if (isLandscape) "Landscape" else "Portrait",
                    accent = accent
                ) {
                    isLandscape = !isLandscape
                    activity?.requestedOrientation = if (isLandscape) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }
                    showMoreMenuSheet = false
                }

                VideoMenuActionRow(
                    icon = Icons.Rounded.RestartAlt,
                    title = strings.resetResumeLabel,
                    accent = accent
                ) {
                    VideoResumeStore.clearPosition(context, video.id)
                    seekCoordinator.resetDoubleTap()
                    doubleTapSide = 0
                    doubleTapAccumSec = 0
                    performSeek(0L, VideoSeekPrecision.BACKWARD_SYNC)
                    onShowMessage(strings.resumeResetToast)
                    showMoreMenuSheet = false
                }

                VideoMenuActionRow(
                    icon = Icons.Rounded.Info,
                    title = strings.videoInfoLabel,
                    accent = accent
                ) {
                    showMoreMenuSheet = false
                    showInfoDialog = true
                }
            }
        }
    }

    // === VIDEO INFO DIALOG ===
    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            containerColor = palette.sheetBg,
            title = { Text(strings.videoInfoLabel, color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoLine(label = "Title", value = video.title)
                    InfoLine(label = strings.formatLabel, value = techMeta.formatLabel.ifBlank { video.formatLabel })
                    InfoLine(
                        label = strings.resolutionLabel,
                        value = if (techMeta.width > 0 && techMeta.height > 0) "${techMeta.width} × ${techMeta.height}" else video.resolutionLabel
                    )
                    val br = VideoTechMeta.formatBitrate(techMeta.bitrateBps)
                    if (br.isNotEmpty()) InfoLine(label = strings.bitrateLabel, value = br)
                    val sz = VideoTechMeta.formatBytes(techMeta.fileSizeBytes)
                    if (sz.isNotEmpty()) InfoLine(label = strings.fileSizeLabel, value = sz)
                    InfoLine(label = "Duration", value = TimeFormat.formatDuration(durationMs))
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text(strings.closeLabel, color = accent)
                }
            }
        )
    }

    // === SYSTEM OVERLAY PERMISSION DIALOG ===
    if (showOverlayPermDialog) {
        AlertDialog(
            onDismissRequest = {
                waitingForOverlayGrant = false
                showOverlayPermDialog = false
            },
            containerColor = palette.sheetBg,
            title = { Text(strings.overlayPermissionTitle, color = palette.textPrimary) },
            text = { Text(strings.overlayPermissionMessage, color = palette.textSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        showOverlayPermDialog = false
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        overlayPermLauncher.launch(intent)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                ) {
                    Text(strings.grantPermissionLabel, color = palette.onAccent)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        waitingForOverlayGrant = false
                        showOverlayPermDialog = false
                    }
                ) {
                    Text(strings.cancel, color = palette.textPrimary)
                }
            }
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val palette = SurWave.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Backwards-compatible delegate forwarding to [VideoVolumeMath] and [VideoVolumeSessionManager].
 */
object VideoVolumeIsolation {
    const val DEVICE_MATCH_GAIN: Float = VideoVolumeMath.MAX_FRACTION
    const val MIN_GAIN: Float = VideoVolumeMath.MIN_FRACTION
    const val MAX_GAIN: Float = VideoVolumeMath.MAX_FRACTION

    fun clamp(value: Float): Float = VideoVolumeMath.clamp(value)
    fun resetGain(): Float = DEVICE_MATCH_GAIN
}
