package com.example.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import com.example.data.model.AudioOutputBucket
import com.example.data.model.DeviceEqProfile
import com.example.data.model.EqPresets
import com.example.data.model.NotificationStyleMode
import com.example.data.model.RepeatModeState
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.SurWaveApp
import com.example.data.model.AudioFormatInfo
import com.example.data.model.EqualizerState
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Shared singleton bridge for audio effects, Hi-Res stream metadata, playtime tracking & sleep timer
 * coordinated between the Media3 service and the UI ViewModel.
 */
object PlaybackEngineBridge {
    const val CHANNEL_ID = "surwave_playback_v3"
    const val LEGACY_CHANNEL_ID = "surwave_playback_channel"
    const val LEGACY_CHANNEL_ID_V2 = "surwave_playback_v2"
    const val EXTRA_OPEN_EQUALIZER = "com.example.surwave.EXTRA_OPEN_EQUALIZER"
    const val ACTION_STOP_PLAYBACK = "com.example.surwave.ACTION_STOP_PLAYBACK"
    const val ACTION_OPEN_EQUALIZER = "com.example.surwave.ACTION_OPEN_EQUALIZER"
    const val ACTION_OPEN_AUDIO_OUTPUT = "com.example.surwave.ACTION_OPEN_AUDIO_OUTPUT"
    const val ACTION_PREV_TRACK = "com.example.surwave.ACTION_PREV_TRACK"
    const val ACTION_PLAY_PAUSE = "com.example.surwave.ACTION_PLAY_PAUSE"
    const val ACTION_NEXT_TRACK = "com.example.surwave.ACTION_NEXT_TRACK"
    const val PLAYTIME_FLUSH_THRESHOLD_MS = 30_000L
    val CMD_STOP_PLAYBACK = SessionCommand(ACTION_STOP_PLAYBACK, Bundle.EMPTY)
    val CMD_OPEN_EQUALIZER = SessionCommand(ACTION_OPEN_EQUALIZER, Bundle.EMPTY)
    val CMD_OPEN_AUDIO_OUTPUT = SessionCommand(ACTION_OPEN_AUDIO_OUTPUT, Bundle.EMPTY)

    fun shouldFlushPlaytime(accumulatedMs: Long): Boolean =
        accumulatedMs >= PLAYTIME_FLUSH_THRESHOLD_MS

    val audioEffects = AudioEffectsController()

    private val _sleepRemainingMs = MutableStateFlow(0L)
    val sleepRemainingMs: StateFlow<Long> = _sleepRemainingMs.asStateFlow()

    private val _sleepEndOfTrack = MutableStateFlow(false)
    val sleepEndOfTrack: StateFlow<Boolean> = _sleepEndOfTrack.asStateFlow()

    private val _eqHardwareInfo = MutableStateFlow(EqualizerState())
    val eqHardwareInfo: StateFlow<EqualizerState> = _eqHardwareInfo.asStateFlow()

    private val _audioFormatInfo = MutableStateFlow(AudioFormatInfo())
    val audioFormatInfo: StateFlow<AudioFormatInfo> = _audioFormatInfo.asStateFlow()

    private val _playbackErrorMessage = MutableStateFlow<String?>(null)
    val playbackErrorMessage: StateFlow<String?> = _playbackErrorMessage.asStateFlow()

    private val _liveNotificationDiagnostics = MutableStateFlow(LiveNotificationDiagnostics())
    val liveNotificationDiagnostics: StateFlow<LiveNotificationDiagnostics> =
        _liveNotificationDiagnostics.asStateFlow()

    private val _activeOutputRoute = MutableStateFlow("Phone Speaker")
    val activeOutputRoute: StateFlow<String> = _activeOutputRoute.asStateFlow()

    private val _activeOutputBucket = MutableStateFlow(AudioOutputBucket.SPEAKER)
    val activeOutputBucket: StateFlow<AudioOutputBucket> = _activeOutputBucket.asStateFlow()

    private val _activeBufferTier = MutableStateFlow(AdaptiveBufferPolicy.BufferTier.LOW_LATENCY)
    val activeBufferTier: StateFlow<AdaptiveBufferPolicy.BufferTier> = _activeBufferTier.asStateFlow()

    private val _autoEqSwitchedMessage = MutableStateFlow<String?>(null)
    val autoEqSwitchedMessage: StateFlow<String?> = _autoEqSwitchedMessage.asStateFlow()

    private val _sleepExtendedEvent = MutableStateFlow<Long>(0L)
    val sleepExtendedEvent: StateFlow<Long> = _sleepExtendedEvent.asStateFlow()

    val deviceEqProfiles: ConcurrentHashMap<AudioOutputBucket, DeviceEqProfile> = ConcurrentHashMap()

    @Volatile
    var currentAudioSessionId: Int = 0

    @Volatile
    var stopOnTaskRemove: Boolean = true

    @Volatile
    var hiResFloatEnabled: Boolean = true

    @Volatile
    var notificationStyleMode: NotificationStyleMode = NotificationStyleMode.SYSTEM_MEDIA

    @Volatile
    var autoEqPerDeviceEnabled: Boolean = true

    @Volatile
    var crossfadeDurationSec: Int = 0

    @Volatile
    var crossfadeOnManualSkip: Boolean = true

    @Volatile
    var adaptiveAudioBufferEnabled: Boolean = true

    @Volatile
    var sleepTimerShakeToExtend: Boolean = true

    @Volatile
    var stereoBalance: Float = 0f

    @Volatile
    var monoAudioEnabled: Boolean = false

    @Volatile
    var skipSilenceEnabled: Boolean = false

    @Volatile
    var loudnessNormEnabled: Boolean = false

    @Volatile
    var abRepeatActive: Boolean = false

    @Volatile
    var lastEqTouchWallMs: Long = 0L

    private var notifRefreshCallback: (() -> Unit)? = null
    private var crossfadeTriggerCallback: ((Int?, Int?) -> Unit)? = null
    private var bufferPolicyRefreshCallback: (() -> Unit)? = null
    private var skipSilenceCallback: ((Boolean) -> Unit)? = null

    internal fun bindNotificationRefresh(onRefresh: () -> Unit) {
        notifRefreshCallback = onRefresh
    }

    internal fun unbindNotificationRefresh() {
        notifRefreshCallback = null
    }

    fun requestNotificationRefresh() {
        notifRefreshCallback?.invoke()
    }

    internal fun bindCrossfadeTrigger(onTrigger: (durationSecOverride: Int?, targetIndex: Int?) -> Unit) {
        crossfadeTriggerCallback = onTrigger
    }

    internal fun unbindCrossfadeTrigger() {
        crossfadeTriggerCallback = null
    }

    fun triggerCrossfade(durationSecOverride: Int? = null, targetIndex: Int? = null): Boolean {
        val cb = crossfadeTriggerCallback ?: return false
        cb.invoke(durationSecOverride, targetIndex)
        return true
    }

    internal fun bindBufferPolicyRefresh(onRefresh: () -> Unit) {
        bufferPolicyRefreshCallback = onRefresh
    }

    internal fun unbindBufferPolicyRefresh() {
        bufferPolicyRefreshCallback = null
    }

    fun notifyEqInteraction() {
        lastEqTouchWallMs = SystemClock.elapsedRealtime()
        bufferPolicyRefreshCallback?.invoke()
    }

    fun refreshBufferPolicy() {
        bufferPolicyRefreshCallback?.invoke()
    }

    internal fun bindSkipSilenceCallback(onSkipSilence: (Boolean) -> Unit) {
        skipSilenceCallback = onSkipSilence
    }

    internal fun unbindSkipSilenceCallback() {
        skipSilenceCallback = null
    }

    fun applyOutputChannelSettings(
        balance: Float,
        mono: Boolean,
        loudnessNorm: Boolean
    ) {
        stereoBalance = balance.coerceIn(-1f, 1f)
        monoAudioEnabled = mono
        loudnessNormEnabled = loudnessNorm
        audioEffects.applyOutputChannelSettings(stereoBalance, monoAudioEnabled, loudnessNormEnabled)
    }

    fun applySkipSilence(enabled: Boolean) {
        skipSilenceEnabled = enabled
        skipSilenceCallback?.invoke(enabled)
    }

    internal fun updateSleepRemaining(ms: Long) {
        _sleepRemainingMs.value = ms.coerceAtLeast(0L)
    }

    internal fun updateSleepEndOfTrack(enabled: Boolean) {
        _sleepEndOfTrack.value = enabled
    }

    internal fun updateEqHardwareInfo(state: EqualizerState) {
        _eqHardwareInfo.value = state
    }

    internal fun updateAudioFormatInfo(info: AudioFormatInfo) {
        _audioFormatInfo.value = info
    }

    internal fun emitPlaybackError(message: String?) {
        _playbackErrorMessage.value = message
    }

    internal fun updateLiveNotificationDiagnostics(diagnostics: LiveNotificationDiagnostics) {
        if (_liveNotificationDiagnostics.value != diagnostics) {
            _liveNotificationDiagnostics.value = diagnostics
        }
    }

    internal fun updateActiveOutputRoute(route: String) {
        if (_activeOutputRoute.value != route) {
            _activeOutputRoute.value = route
        }
    }

    internal fun updateActiveOutputBucket(bucket: AudioOutputBucket) {
        if (_activeOutputBucket.value != bucket) {
            _activeOutputBucket.value = bucket
        }
    }

    internal fun updateActiveBufferTier(tier: AdaptiveBufferPolicy.BufferTier) {
        if (_activeBufferTier.value != tier) {
            _activeBufferTier.value = tier
        }
    }

    internal fun emitAutoEqSwitchedMessage(message: String?) {
        _autoEqSwitchedMessage.value = message
    }

    fun clearAutoEqSwitchedMessage() {
        _autoEqSwitchedMessage.value = null
    }

    internal fun emitSleepExtendedEvent() {
        _sleepExtendedEvent.value = System.currentTimeMillis()
    }

    fun clearPlaybackError() {
        _playbackErrorMessage.value = null
    }

    private var timerStarter: ((Long, Boolean) -> Unit)? = null
    private var timerCanceller: (() -> Unit)? = null

    internal fun bindTimerCallbacks(
        onStart: (durationMs: Long, endOfTrack: Boolean) -> Unit,
        onCancel: () -> Unit
    ) {
        timerStarter = onStart
        timerCanceller = onCancel
    }

    internal fun unbindTimerCallbacks() {
        timerStarter = null
        timerCanceller = null
    }

    fun startSleepTimer(durationMs: Long, endOfTrack: Boolean = false) {
        timerStarter?.invoke(durationMs, endOfTrack)
    }

    fun cancelSleepTimer() {
        timerCanceller?.invoke()
    }
}

class SurWavePlaybackService : MediaLibraryService() {

    private var mediaSession: MediaLibrarySession? = null
    private var player: ExoPlayer? = null
    private var notificationProvider: SurWaveMediaNotificationProvider? = null
    private var audioDeviceCallback: AudioDeviceCallback? = null
    private var screenStateReceiver: BroadcastReceiver? = null
    private var shakeListener: SensorEventListener? = null
    private val shakeDetector = ShakeToExtendDetector()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sleepTimerJob: Job? = null
    @Volatile
    private var sleepEndWallMs: Long = 0L
    private var playtimeJob: Job? = null
    private var notifProgressJob: Job? = null
    private var crossfadeWatcherJob: Job? = null
    private var crossfadeAnimJob: Job? = null
    private var crossfadeOutgoingPlayer: ExoPlayer? = null
    @Volatile
    private var isCrossfading: Boolean = false
    private var lastAutoCrossfadeMediaId: String? = null
    private var accumulatedPlaytimeMs: Long = 0L
    private var currentBucket: AudioOutputBucket = AudioOutputBucket.SPEAKER

    private companion object {
        const val ROOT_ID = "surwave_root"
        const val TAG = "SurWaveAudio"
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        runCatching { ensureNotificationChannel() }
            .onFailure { Log.e(TAG, "Failed to configure notification channel: ${it.message}") }
        runCatching {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.cancel(SurWaveMediaNotificationProvider.LEGACY_NOTIFICATION_ID)
        }

        try {
            val provider = SurWaveMediaNotificationProvider(
                context = this,
                channelId = PlaybackEngineBridge.CHANNEL_ID,
                smallIconResId = R.drawable.ic_stat_surwave,
                onArtworkLoaded = { mediaId, bytes ->
                    enrichCurrentMetadataArtwork(mediaId, bytes)
                }
            )
            notificationProvider = provider
            setMediaNotificationProvider(provider)
            Log.i(TAG, "SurWaveMediaNotificationProvider registered (id=${SurWaveMediaNotificationProvider.NOTIFICATION_ID}, ch=${PlaybackEngineBridge.CHANNEL_ID})")
        } catch (err: Throwable) {
            Log.e(TAG, "CRITICAL: Failed to register SurWaveMediaNotificationProvider", err)
        }
        registerAudioDeviceCallback()
        registerScreenStateReceiver()

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        // Pre-restore persisted EQ, device profiles & audio settings synchronously for frame #0
        runCatching {
            val bootPrefs = (application as SurWaveApp).repository.preferences.readBootSnapshot()
            PlaybackEngineBridge.notificationStyleMode = bootPrefs.notificationStyleMode
            PlaybackEngineBridge.autoEqPerDeviceEnabled = bootPrefs.autoEqPerDeviceEnabled
            PlaybackEngineBridge.crossfadeDurationSec = bootPrefs.crossfadeDurationSec
            PlaybackEngineBridge.crossfadeOnManualSkip = bootPrefs.crossfadeOnManualSkip
            PlaybackEngineBridge.adaptiveAudioBufferEnabled = bootPrefs.adaptiveAudioBufferEnabled
            PlaybackEngineBridge.sleepTimerShakeToExtend = bootPrefs.sleepTimerShakeToExtend
            PlaybackEngineBridge.skipSilenceEnabled = bootPrefs.skipSilenceEnabled
            PlaybackEngineBridge.applyOutputChannelSettings(
                balance = bootPrefs.stereoBalance,
                mono = bootPrefs.monoAudioEnabled,
                loudnessNorm = bootPrefs.loudnessNormEnabled
            )
            PlaybackEngineBridge.deviceEqProfiles.clear()
            PlaybackEngineBridge.deviceEqProfiles.putAll(bootPrefs.deviceEqProfiles)

            val initialBucket = AudioOutputRouter.resolveActiveOutputBucket(this)
            currentBucket = initialBucket
            PlaybackEngineBridge.updateActiveOutputBucket(initialBucket)
            val bucketProfile = if (bootPrefs.autoEqPerDeviceEnabled) {
                bootPrefs.deviceEqProfiles[initialBucket]
            } else null

            val bootEq = if (bucketProfile != null) {
                bucketProfile.toEqualizerState(
                    EqualizerState(
                        isHardwareSupported = true,
                        outputDeviceName = PlaybackEngineBridge.audioEffects.dspProcessor.activeEncodingName
                    )
                )
            } else {
                EqualizerState(
                    enabled = bootPrefs.eqEnabled,
                    presetId = bootPrefs.eqPresetId,
                    bandLevelsMb = bootPrefs.eqBands,
                    minBandLevelMb = -1200,
                    maxBandLevelMb = 1200,
                    bassBoost = bootPrefs.bassBoost,
                    virtualizer = bootPrefs.virtualizer,
                    isHardwareSupported = true,
                    outputDeviceName = PlaybackEngineBridge.audioEffects.dspProcessor.activeEncodingName
                )
            }
            PlaybackEngineBridge.audioEffects.applyState(bootEq)
            PlaybackEngineBridge.updateEqHardwareInfo(bootEq)
        }
        applyAdaptiveBufferPolicyNow()

        // High-Resolution Audio Renderer with true 64-bit in-process DSP AudioProcessor (works on BOTH Float & 16-bit PCM!)
        val dspProcessor = PlaybackEngineBridge.audioEffects.dspProcessor
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                val useFloat = PlaybackEngineBridge.hiResFloatEnabled
                val (minBufUs, maxBufUs) = AdaptiveBufferPolicy.pcmBufferDurationUs(
                    PlaybackEngineBridge.activeBufferTier.value
                )
                val bufferProvider = DefaultAudioTrackBufferSizeProvider.Builder()
                    .setMinPcmBufferDurationUs(minBufUs)
                    .setMaxPcmBufferDurationUs(maxBufUs)
                    .build()
                return runCatching {
                    DefaultAudioSink.Builder(context)
                        .setEnableFloatOutput(useFloat)
                        .setEnableAudioTrackPlaybackParams(true)
                        .setAudioTrackBufferSizeProvider(bufferProvider)
                        .setAudioProcessors(arrayOf(dspProcessor))
                        .build()
                }.getOrElse {
                    DefaultAudioSink.Builder(context)
                        .setEnableFloatOutput(false)
                        .setEnableAudioTrackPlaybackParams(true)
                        .setAudioTrackBufferSizeProvider(bufferProvider)
                        .setAudioProcessors(arrayOf(dspProcessor))
                        .build()
                }
            }
        }.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)

        val exoPlayer = runCatching {
            ExoPlayer.Builder(this, renderersFactory)
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .setSeekBackIncrementMs(10_000L)
                .setSeekForwardIncrementMs(10_000L)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build()
        }.getOrElse {
            ExoPlayer.Builder(this, renderersFactory)
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .setSeekBackIncrementMs(10_000L)
                .setSeekForwardIncrementMs(10_000L)
                .build()
        }

        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val sessionId = exoPlayer.audioSessionId
                    if (sessionId > 0) {
                        PlaybackEngineBridge.currentAudioSessionId = sessionId
                        val info = PlaybackEngineBridge.audioEffects.attachToSession(sessionId)
                        PlaybackEngineBridge.updateEqHardwareInfo(info)
                        runCatching {
                            val dsp = PlaybackEngineBridge.audioEffects.dspProcessor
                            Log.i(
                                TAG,
                                "READY sessionId=$sessionId sr=${dsp.activeSampleRateHz}Hz " +
                                    "framesProcessed=${dsp.processedFrameCount} eqEnabled=${info.enabled}"
                            )
                        }
                    }
                    syncWidgetSnapshotNow(exoPlayer)
                    if (exoPlayer.isPlaying) {
                        startNotifProgressTicker()
                    }
                } else if (playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_ENDED) {
                    syncWidgetSnapshotNow(exoPlayer)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                extractAudioFormatInfo(tracks)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncWidgetSnapshotNow(exoPlayer)
                if (isPlaying) {
                    if (sleepTimerJob == null && !isCrossfading && exoPlayer.volume < 1f) {
                        exoPlayer.volume = 1f
                    }
                    startPlaytimeTracker()
                    startNotifProgressTicker()
                    startCrossfadeWatcher()
                } else {
                    stopPlaytimeTracker(flush = true)
                    stopNotifProgressTicker()
                    stopCrossfadeWatcher()
                    if (isCrossfading) {
                        cancelActiveCrossfade()
                    }
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                    reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT ||
                    reason == Player.DISCONTINUITY_REASON_SKIP ||
                    reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
                ) {
                    syncWidgetSnapshotNow(exoPlayer)
                    if (PlaybackEngineBridge.notificationStyleMode == NotificationStyleMode.LIQUID_CRYSTAL) {
                        refreshNotificationForStyleOrProgress(progressOnly = true)
                    }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                lastAutoCrossfadeMediaId = null
                if (accumulatedPlaytimeMs >= 5_000L) {
                    flushPlaytime()
                }
                if (sleepTimerJob == null && !isCrossfading && exoPlayer.volume < 1f) {
                    exoPlayer.volume = 1f
                }
                if (PlaybackEngineBridge.sleepEndOfTrack.value &&
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                ) {
                    exoPlayer.pause()
                    PlaybackEngineBridge.updateSleepEndOfTrack(false)
                }
                syncWidgetSnapshotNow(exoPlayer)
                val artUri = mediaItem?.mediaMetadata?.artworkUri?.toString()
                val nextIdx = exoPlayer.nextMediaItemIndex
                val nextArtUri = if (nextIdx != C.INDEX_UNSET && nextIdx < exoPlayer.mediaItemCount) {
                    exoPlayer.getMediaItemAt(nextIdx).mediaMetadata.artworkUri?.toString()
                } else null
                if (!artUri.isNullOrBlank() || !nextArtUri.isNullOrBlank()) {
                    val warmLiquidGlass =
                        PlaybackEngineBridge.notificationStyleMode == NotificationStyleMode.LIQUID_CRYSTAL
                    val warmWidget = SurWaveWidgetProvider.hasInstalledWidgets(this@SurWavePlaybackService)
                    val isDark = SurWaveWidgetProvider.resolveIsDark(this@SurWavePlaybackService)
                    serviceScope.launch(Dispatchers.IO) {
                        if (!artUri.isNullOrBlank()) {
                            runCatching {
                                val styled = AlbumArtworkStyleHelper.loadAndStyle(this@SurWavePlaybackService, artUri)
                                if (warmLiquidGlass) {
                                    LiquidCrystalCardRenderer.getOrRenderExpandedBackdrop(styled)
                                    LiquidCrystalCardRenderer.getOrRenderCompactBackdrop(styled)
                                }
                                if (warmWidget) {
                                    WidgetGlassRenderer.getOrRenderGlassBackdrop(styled, WidgetSizeTier.STANDARD, isDark)
                                    serviceScope.launch {
                                        if (player?.currentMediaItem?.mediaMetadata?.artworkUri?.toString() == artUri) {
                                            syncWidgetSnapshotNow()
                                        }
                                    }
                                }
                            }
                        }
                        if (!nextArtUri.isNullOrBlank() && nextArtUri != artUri) {
                            runCatching {
                                val nextStyled = AlbumArtworkStyleHelper.loadAndStyle(this@SurWavePlaybackService, nextArtUri)
                                if (warmLiquidGlass) {
                                    LiquidCrystalCardRenderer.getOrRenderExpandedBackdrop(nextStyled)
                                    LiquidCrystalCardRenderer.getOrRenderCompactBackdrop(nextStyled)
                                }
                                if (warmWidget) {
                                    WidgetGlassRenderer.getOrRenderGlassBackdrop(nextStyled, WidgetSizeTier.STANDARD, isDark)
                                }
                            }
                        }
                    }
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId > 0) {
                    PlaybackEngineBridge.currentAudioSessionId = audioSessionId
                    val info = PlaybackEngineBridge.audioEffects.attachToSession(audioSessionId)
                    PlaybackEngineBridge.updateEqHardwareInfo(info)
                    runCatching {
                        Log.i(
                            TAG,
                            "sessionId=$audioSessionId sr=${PlaybackEngineBridge.audioEffects.dspProcessor.activeSampleRateHz}Hz " +
                                "eqEnabled=${info.enabled} mode=${info.outputDeviceName}"
                        )
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val isAudioSinkError =
                    error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED
                if (isAudioSinkError && PlaybackEngineBridge.hiResFloatEnabled) {
                    // Gracefully fall back from 32-bit float PCM to standard PCM on incompatible devices
                    PlaybackEngineBridge.hiResFloatEnabled = false
                    val app = application as SurWaveApp
                    app.appScope.launch {
                        runCatching { app.repository.setHiResFloatOutput(false) }
                    }
                    PlaybackEngineBridge.emitPlaybackError("Switched to standard audio output for compatibility")
                    runCatching {
                        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        exoPlayer.prepare()
                        if (pos > 0L) exoPlayer.seekTo(pos)
                        exoPlayer.play()
                    }
                    return
                }
                PlaybackEngineBridge.emitPlaybackError(
                    error.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Could not play this audio file"
                )
            }
        })

        // Pre-apply persisted equalizer, Hi-Res, shuffle, repeat, playback speed & stop-on-close preferences
        serviceScope.launch {
            runCatching {
                val prefs = (application as SurWaveApp).repository.preferences.prefsFlow.first()
                PlaybackEngineBridge.stopOnTaskRemove = prefs.stopOnTaskRemove
                PlaybackEngineBridge.hiResFloatEnabled = prefs.hiResFloatOutput
                PlaybackEngineBridge.notificationStyleMode = prefs.notificationStyleMode
                PlaybackEngineBridge.autoEqPerDeviceEnabled = prefs.autoEqPerDeviceEnabled
                PlaybackEngineBridge.crossfadeDurationSec = prefs.crossfadeDurationSec
                PlaybackEngineBridge.crossfadeOnManualSkip = prefs.crossfadeOnManualSkip
                PlaybackEngineBridge.adaptiveAudioBufferEnabled = prefs.adaptiveAudioBufferEnabled
                PlaybackEngineBridge.sleepTimerShakeToExtend = prefs.sleepTimerShakeToExtend
                PlaybackEngineBridge.skipSilenceEnabled = prefs.skipSilenceEnabled
                PlaybackEngineBridge.applyOutputChannelSettings(
                    balance = prefs.stereoBalance,
                    mono = prefs.monoAudioEnabled,
                    loudnessNorm = prefs.loudnessNormEnabled
                )
                PlaybackEngineBridge.deviceEqProfiles.putAll(prefs.deviceEqProfiles)
                applyAdaptiveBufferPolicyNow()
                PlaybackEngineBridge.bindSkipSilenceCallback { enabled ->
                    serviceScope.launch { exoPlayer.skipSilenceEnabled = enabled }
                }
                exoPlayer.skipSilenceEnabled = prefs.skipSilenceEnabled
                exoPlayer.shuffleModeEnabled = prefs.shuffleEnabled
                exoPlayer.repeatMode = when (prefs.repeatMode) {
                    RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
                    RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
                    RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
                }
                exoPlayer.setPlaybackSpeed(prefs.playbackSpeed.coerceIn(0.5f, 2.0f))
                val bucketProfile = if (prefs.autoEqPerDeviceEnabled) {
                    PlaybackEngineBridge.deviceEqProfiles[currentBucket]
                } else null
                val eqState = if (bucketProfile != null) {
                    bucketProfile.toEqualizerState(
                        EqualizerState(
                            isHardwareSupported = true,
                            outputDeviceName = PlaybackEngineBridge.audioEffects.dspProcessor.activeEncodingName
                        )
                    )
                } else {
                    EqualizerState(
                        enabled = prefs.eqEnabled,
                        presetId = prefs.eqPresetId,
                        bandLevelsMb = prefs.eqBands,
                        minBandLevelMb = -1200,
                        maxBandLevelMb = 1200,
                        bassBoost = prefs.bassBoost,
                        virtualizer = prefs.virtualizer,
                        isHardwareSupported = true,
                        outputDeviceName = PlaybackEngineBridge.audioEffects.dspProcessor.activeEncodingName
                    )
                }
                PlaybackEngineBridge.audioEffects.applyState(eqState)
                PlaybackEngineBridge.updateEqHardwareInfo(eqState)
            }
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val equalizerButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(R.drawable.ic_notif_eq)
            .setDisplayName(getString(R.string.equalizer_action_label))
            .setSessionCommand(PlaybackEngineBridge.CMD_OPEN_EQUALIZER)
            .setSlots(CommandButton.SLOT_BACK_SECONDARY, CommandButton.SLOT_OVERFLOW)
            .build()

        val audioOutputButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(R.drawable.ic_notif_output)
            .setDisplayName(getString(R.string.audio_output_action_label))
            .setSessionCommand(PlaybackEngineBridge.CMD_OPEN_AUDIO_OUTPUT)
            .setSlots(CommandButton.SLOT_FORWARD_SECONDARY, CommandButton.SLOT_OVERFLOW)
            .build()

        val stopButton = CommandButton.Builder(CommandButton.ICON_STOP)
            .setDisplayName(getString(R.string.stop_action_label))
            .setSessionCommand(PlaybackEngineBridge.CMD_STOP_PLAYBACK)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

        val callback = object : MediaLibrarySession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(PlaybackEngineBridge.CMD_OPEN_EQUALIZER)
                    .add(PlaybackEngineBridge.CMD_OPEN_AUDIO_OUTPUT)
                    .add(PlaybackEngineBridge.CMD_STOP_PLAYBACK)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
            }

            override fun onGetLibraryRoot(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                params: LibraryParams?
            ): ListenableFuture<LibraryResult<MediaItem>> {
                val root = MediaItem.Builder()
                    .setMediaId(ROOT_ID)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(getString(R.string.app_name))
                            .setIsBrowsable(true)
                            .setIsPlayable(false)
                            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                            .build()
                    )
                    .build()
                return Futures.immediateFuture(LibraryResult.ofItem(root, params))
            }

            override fun onGetChildren(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                parentId: String,
                page: Int,
                pageSize: Int,
                params: LibraryParams?
            ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                if (parentId != ROOT_ID) {
                    return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.of(), params))
                }
                val p = session.player
                val count = p.mediaItemCount.coerceAtMost(50)
                val items = if (count > 0) {
                    (0 until count).map { p.getMediaItemAt(it) }
                } else {
                    emptyList()
                }
                return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
            }

            override fun onPlaybackResumption(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo
            ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                val p = mediaSession.player
                val current = p.currentMediaItem
                return if (current != null) {
                    val items = (0 until p.mediaItemCount).map { p.getMediaItemAt(it) }
                    Futures.immediateFuture(
                        MediaSession.MediaItemsWithStartPosition(
                            items,
                            p.currentMediaItemIndex.coerceAtLeast(0),
                            p.currentPosition.coerceAtLeast(0L)
                        )
                    )
                } else {
                    super.onPlaybackResumption(mediaSession, controller)
                }
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                return when (customCommand.customAction) {
                    PlaybackEngineBridge.ACTION_OPEN_EQUALIZER -> {
                        openEqualizerWithoutInterrupting()
                        Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    PlaybackEngineBridge.ACTION_OPEN_AUDIO_OUTPUT -> {
                        val opened = AudioOutputRouter.openNativeAudioOutputSelector(this@SurWavePlaybackService)
                        Futures.immediateFuture(
                            SessionResult(
                                if (opened) SessionResult.RESULT_SUCCESS else SessionResult.RESULT_ERROR_NOT_SUPPORTED
                            )
                        )
                    }
                    PlaybackEngineBridge.ACTION_STOP_PLAYBACK -> {
                        stopCompletelyAndDismiss()
                        Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    else -> super.onCustomCommand(session, controller, customCommand, args)
                }
            }
        }

        val customButtons = ImmutableList.of(equalizerButton, audioOutputButton, stopButton)
        mediaSession = runCatching {
            MediaLibrarySession.Builder(this, exoPlayer, callback)
                .setId("surwave_main_media_session")
                .setSessionActivity(sessionActivityIntent)
                .setCustomLayout(customButtons)
                .build()
        }.getOrElse {
            MediaLibrarySession.Builder(this, exoPlayer, callback)
                .setId("surwave_session_${System.currentTimeMillis()}")
                .setSessionActivity(sessionActivityIntent)
                .build()
        }
        runCatching { Log.i(TAG, "MediaLibrarySession initialized id=${mediaSession?.id}") }

        player = exoPlayer

        PlaybackEngineBridge.bindTimerCallbacks(
            onStart = { durationMs, endOfTrack -> startSleepCountdown(durationMs, endOfTrack) },
            onCancel = { cancelSleepCountdown() }
        )
        PlaybackEngineBridge.bindNotificationRefresh {
            refreshNotificationForStyleOrProgress(progressOnly = false)
        }
        PlaybackEngineBridge.bindCrossfadeTrigger { durationOverride, targetIdx ->
            val secs = durationOverride
                ?: EqualPowerCrossfade.effectiveManualDurationSec(PlaybackEngineBridge.crossfadeDurationSec)
            performCrossfadeTransition(durationSec = secs, targetIndex = targetIdx)
        }
        PlaybackEngineBridge.bindBufferPolicyRefresh {
            applyAdaptiveBufferPolicyNow()
        }
    }

    @OptIn(UnstableApi::class)
    private fun extractAudioFormatInfo(tracks: Tracks) {
        val audioGroup = tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
        if (audioGroup == null || audioGroup.length == 0) return
        val format = audioGroup.getTrackFormat(0)
        val mime = format.sampleMimeType.orEmpty()
        val codecLabel = when {
            mime.contains("flac", true) -> "FLAC"
            mime.contains("raw", true) || mime.contains("pcm", true) -> "WAV PCM"
            mime.contains("alac", true) -> "ALAC"
            mime.contains("ac3", true) || mime.contains("eac3", true) -> "AC3"
            mime.contains("mp4a", true) || mime.contains("aac", true) -> "AAC"
            mime.contains("opus", true) -> "OPUS"
            mime.contains("vorbis", true) -> "OGG"
            mime.contains("mpeg", true) -> "MP3"
            mime.contains("amr", true) -> "AMR"
            else -> mime.substringAfter('/').uppercase().take(6).ifBlank { "AUDIO" }
        }
        PlaybackEngineBridge.updateAudioFormatInfo(
            AudioFormatInfo(
                codecLabel = codecLabel,
                sampleRateHz = format.sampleRate.coerceAtLeast(0),
                bitrateBps = format.bitrate.coerceAtLeast(0),
                channelCount = format.channelCount.coerceAtLeast(0),
                isFloatPcm = PlaybackEngineBridge.hiResFloatEnabled
            )
        )
    }

    private fun startPlaytimeTracker() {
        if (playtimeJob?.isActive == true) return
        playtimeJob = serviceScope.launch {
            while (player?.isPlaying == true) {
                delay(5_000L)
                if (player?.isPlaying == true) {
                    accumulatedPlaytimeMs += 5_000L
                    if (PlaybackEngineBridge.shouldFlushPlaytime(accumulatedPlaytimeMs)) {
                        flushPlaytime()
                    }
                }
            }
        }
    }

    private fun stopPlaytimeTracker(flush: Boolean = true) {
        playtimeJob?.cancel()
        playtimeJob = null
        if (flush) {
            flushPlaytime()
        }
    }

    private fun flushPlaytime() {
        val pending = accumulatedPlaytimeMs
        if (pending <= 0L) return
        accumulatedPlaytimeMs = 0L
        val app = application as SurWaveApp
        app.appScope.launch {
            runCatching { app.repository.addPlaytimeMs(pending) }
        }
    }

    private fun syncWidgetSnapshotNow(
        playerOverride: Player? = null,
        forceIdle: Boolean = false
    ) {
        if (!SurWaveWidgetProvider.hasInstalledWidgets(this)) return
        val p = playerOverride ?: player
        val currentItem = if (forceIdle) null else runCatching { p?.currentMediaItem }.getOrNull()
        if (forceIdle || p == null || currentItem == null) {
            val prev = SurWaveWidgetProvider.getLastSnapshot(this)
            SurWaveWidgetProvider.updateAllWidgets(
                this,
                prev.copy(
                    isPlaying = false,
                    positionMs = if (forceIdle) 0L else prev.positionMs
                )
            )
            return
        }
        val meta = currentItem.mediaMetadata
        val title = meta.title?.toString()?.takeIf { it.isNotBlank() }
            ?: meta.displayTitle?.toString()?.takeIf { it.isNotBlank() }
            ?: getString(R.string.app_name)
        val artist = meta.artist?.toString()?.takeIf { it.isNotBlank() }
            ?: meta.albumArtist?.toString()?.takeIf { it.isNotBlank() }
            ?: "Unknown Artist"
        val artUri = meta.artworkUri?.toString()
        val posMs = runCatching { p.currentPosition }.getOrDefault(0L).coerceAtLeast(0L)
        val rawDur = runCatching { p.duration }.getOrDefault(0L)
        val durMs = if (rawDur > 0L) rawDur else (meta.durationMs?.coerceAtLeast(0L) ?: 0L)
        val playingNow = runCatching { p.isPlaying && p.playbackState == Player.STATE_READY }
            .getOrDefault(false)
        SurWaveWidgetProvider.updateAllWidgets(
            this,
            SurWaveWidgetSnapshot(
                title = title,
                artist = artist,
                artworkUri = artUri,
                isPlaying = playingNow,
                positionMs = posMs,
                durationMs = durMs
            )
        )
    }

    private fun startNotifProgressTicker() {
        val needsLiquid = PlaybackEngineBridge.notificationStyleMode == NotificationStyleMode.LIQUID_CRYSTAL
        val needsWidget = SurWaveWidgetProvider.hasInstalledWidgets(this)
        if (!needsLiquid && !needsWidget) {
            stopNotifProgressTicker()
            return
        }
        if (notifProgressJob?.isActive == true) return
        notifProgressJob = serviceScope.launch {
            val pm = getSystemService(PowerManager::class.java)
            while (player?.isPlaying == true) {
                val liquid = PlaybackEngineBridge.notificationStyleMode == NotificationStyleMode.LIQUID_CRYSTAL
                val widget = SurWaveWidgetProvider.hasInstalledWidgets(this@SurWavePlaybackService)
                if (!liquid && !widget) break
                delay(if (liquid) 1_000L else 2_000L)
                if (player?.isPlaying == true && pm?.isInteractive != false) {
                    if (liquid) {
                        refreshNotificationForStyleOrProgress(progressOnly = true)
                    } else if (widget) {
                        syncWidgetSnapshotNow()
                    }
                }
            }
        }
    }

    private fun stopNotifProgressTicker() {
        notifProgressJob?.cancel()
        notifProgressJob = null
    }

    private fun refreshNotificationForStyleOrProgress(progressOnly: Boolean) {
        val session = mediaSession ?: return
        runCatching {
            notificationProvider?.refreshActiveNotification(session, progressOnly)
        }.onFailure { err ->
            Log.w(TAG, "Unable to refresh active notification: ${err.message}")
        }
        if (!progressOnly) {
            val needsTicker = player?.isPlaying == true &&
                (PlaybackEngineBridge.notificationStyleMode == NotificationStyleMode.LIQUID_CRYSTAL ||
                    SurWaveWidgetProvider.hasInstalledWidgets(this))
            if (needsTicker) {
                startNotifProgressTicker()
            } else {
                stopNotifProgressTicker()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            PlaybackEngineBridge.ACTION_STOP_PLAYBACK -> {
                stopCompletelyAndDismiss()
                return START_NOT_STICKY
            }
            PlaybackEngineBridge.ACTION_OPEN_AUDIO_OUTPUT -> {
                AudioOutputRouter.openNativeAudioOutputSelector(this)
            }
            PlaybackEngineBridge.ACTION_PREV_TRACK -> {
                player?.let { p ->
                    if (p.currentPosition > 3_000L) {
                        p.seekTo(0L)
                    } else if (p.hasPreviousMediaItem()) {
                        p.seekToPreviousMediaItem()
                    } else {
                        p.seekTo(0L)
                    }
                    syncWidgetSnapshotNow(p)
                    refreshNotificationForStyleOrProgress(progressOnly = false)
                }
            }
            PlaybackEngineBridge.ACTION_PLAY_PAUSE -> {
                player?.let { p ->
                    if (p.isPlaying) {
                        p.pause()
                    } else {
                        if (p.playbackState == Player.STATE_ENDED) p.seekTo(0L)
                        p.play()
                    }
                    syncWidgetSnapshotNow(p)
                    refreshNotificationForStyleOrProgress(progressOnly = false)
                }
            }
            PlaybackEngineBridge.ACTION_NEXT_TRACK -> {
                player?.let { p ->
                    if (p.hasNextMediaItem()) {
                        p.seekToNextMediaItem()
                    } else if (p.mediaItemCount > 0) {
                        p.seekToNext()
                    }
                    syncWidgetSnapshotNow(p)
                    refreshNotificationForStyleOrProgress(progressOnly = false)
                }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun enrichCurrentMetadataArtwork(mediaId: String, bytes: ByteArray) {
        val p = player ?: return
        val idx = p.currentMediaItemIndex
        if (idx < 0 || idx >= p.mediaItemCount) return
        val current = p.getMediaItemAt(idx)
        if (current.mediaId != mediaId) return
        if (current.mediaMetadata.artworkData != null) return
        runCatching {
            val updatedMeta = current.mediaMetadata.buildUpon()
                .setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                .build()
            val updatedItem = current.buildUpon()
                .setMediaMetadata(updatedMeta)
                .build()
            p.replaceMediaItem(idx, updatedItem)
        }.onFailure { err ->
            Log.w(TAG, "Unable to update artworkData on active MediaItem: ${err.message}")
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            // Remove obsolete channels from prior versions so stale OEM settings never apply
            runCatching {
                listOf(PlaybackEngineBridge.LEGACY_CHANNEL_ID, "surwave_playback_v2").forEach { oldId ->
                    if (manager.getNotificationChannel(oldId) != null) {
                        manager.deleteNotificationChannel(oldId)
                    }
                }
            }
            if (manager.getNotificationChannel(PlaybackEngineBridge.CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    PlaybackEngineBridge.CHANNEL_ID,
                    getString(R.string.media_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.media_channel_description)
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun stopCompletelyAndDismiss() {
        cancelSleepCountdown()
        stopPlaytimeTracker(flush = true)
        stopNotifProgressTicker()
        stopCrossfadeWatcher()
        cancelActiveCrossfade()
        player?.let { p ->
            p.playWhenReady = false
            p.pause()
            p.stop()
            p.clearMediaItems()
        }
        runCatching {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.cancel(SurWaveMediaNotificationProvider.LEGACY_NOTIFICATION_ID)
            nm?.cancel(SurWaveMediaNotificationProvider.NOTIFICATION_ID)
        }
        PlaybackEngineBridge.updateAudioFormatInfo(AudioFormatInfo())
        PlaybackEngineBridge.updateLiveNotificationDiagnostics(LiveNotificationDiagnostics())
        syncWidgetSnapshotNow(forceIdle = true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun startCrossfadeWatcher() {
        if (crossfadeWatcherJob?.isActive == true) return
        crossfadeWatcherJob = serviceScope.launch {
            while (player?.isPlaying == true) {
                val p = player ?: break
                val durSec = PlaybackEngineBridge.crossfadeDurationSec
                if (durSec > 0 && !isCrossfading && p.hasNextMediaItem()) {
                    val curItem = p.currentMediaItem
                    val curId = curItem?.mediaId
                    val shouldStart = EqualPowerCrossfade.shouldAutoCrossfade(
                        durationSec = durSec,
                        positionMs = p.currentPosition,
                        totalDurationMs = p.duration,
                        repeatOne = p.repeatMode == Player.REPEAT_MODE_ONE,
                        abRepeatActive = PlaybackEngineBridge.abRepeatActive,
                        sleepEndOfTrack = PlaybackEngineBridge.sleepEndOfTrack.value
                    )
                    if (shouldStart && curId != null && curId != lastAutoCrossfadeMediaId) {
                        lastAutoCrossfadeMediaId = curId
                        performCrossfadeTransition(durationSec = durSec, targetIndex = null)
                    }
                }
                delay(300L)
            }
        }
    }

    private fun stopCrossfadeWatcher() {
        crossfadeWatcherJob?.cancel()
        crossfadeWatcherJob = null
    }

    @OptIn(UnstableApi::class)
    private fun performCrossfadeTransition(durationSec: Int, targetIndex: Int?) {
        val mainPlayer = player ?: return
        val fadeMs = (durationSec.coerceIn(1, EqualPowerCrossfade.MAX_DURATION_SEC)) * 1_000L
        val nextIdx = targetIndex ?: mainPlayer.nextMediaItemIndex
        if (nextIdx == C.INDEX_UNSET || nextIdx !in 0 until mainPlayer.mediaItemCount) {
            return
        }
        val outgoingItem = mainPlayer.currentMediaItem ?: run {
            mainPlayer.seekToDefaultPosition(nextIdx)
            mainPlayer.play()
            return
        }
        val outgoingPos = mainPlayer.currentPosition.coerceAtLeast(0L)
        val outgoingSpeed = mainPlayer.playbackParameters.speed.coerceIn(0.5f, 2.0f)

        cancelActiveCrossfade()
        isCrossfading = true

        // Build transient outgoing player with matching 10-band DSP parameters so tone stays seamless
        val sharedParams = PlaybackEngineBridge.audioEffects.dspProcessor.readSharedTargetParams()
        val outgoingDsp = SurWaveDspAudioProcessor().apply {
            writeSharedTargetParams(sharedParams)
        }
        val outgoingFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(false)
                .setEnableAudioTrackPlaybackParams(true)
                .setAudioProcessors(arrayOf(outgoingDsp))
                .build()
        }.setEnableDecoderFallback(true)

        val outPlayer = runCatching {
            ExoPlayer.Builder(this, outgoingFactory)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .setUsage(C.USAGE_MEDIA)
                        .build(),
                    false // Do NOT steal audio focus from primary player
                )
                .build()
        }.getOrNull()

        if (outPlayer == null) {
            isCrossfading = false
            mainPlayer.seekToDefaultPosition(nextIdx)
            mainPlayer.volume = 1f
            mainPlayer.play()
            return
        }

        crossfadeOutgoingPlayer = outPlayer
        runCatching {
            outPlayer.setMediaItem(outgoingItem, outgoingPos)
            outPlayer.setPlaybackSpeed(outgoingSpeed)
            outPlayer.volume = 1f
            outPlayer.prepare()
            outPlayer.play()
        }

        // Advance primary MediaSession player immediately so Notification / Lyrics / Seekbar stay in sync
        mainPlayer.volume = 0f
        mainPlayer.seekToDefaultPosition(nextIdx)
        mainPlayer.play()

        crossfadeAnimJob = serviceScope.launch {
            try {
                val tickMs = 25L
                val startWall = SystemClock.elapsedRealtime()
                while (true) {
                    val elapsed = SystemClock.elapsedRealtime() - startWall
                    val progress = (elapsed.toFloat() / fadeMs.toFloat()).coerceIn(0f, 1f)
                    val (outGain, inGain) = EqualPowerCrossfade.computeGains(progress)
                    // Keep Sleep Timer 10s fade-out ceiling respected even during a crossfade
                    val sleepScale = if (sleepEndWallMs > 0L) {
                        val rem = (sleepEndWallMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                        SleepTimerFade.computeFadeGain(rem)
                    } else 1f
                    outPlayer.volume = (outGain * sleepScale).coerceIn(0f, 1f)
                    mainPlayer.volume = (inGain * sleepScale).coerceIn(0f, 1f)
                    if (progress >= 1f) break
                    delay(tickMs)
                }
            } finally {
                val sleepScale = if (sleepEndWallMs > 0L) {
                    val rem = (sleepEndWallMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                    SleepTimerFade.computeFadeGain(rem)
                } else 1f
                mainPlayer.volume = sleepScale.coerceIn(0f, 1f)
                releaseOutgoingPlayer()
                isCrossfading = false
            }
        }
    }

    private fun cancelActiveCrossfade() {
        crossfadeAnimJob?.cancel()
        crossfadeAnimJob = null
        releaseOutgoingPlayer()
        isCrossfading = false
        if (sleepTimerJob == null) {
            player?.volume = 1f
        }
    }

    private fun releaseOutgoingPlayer() {
        val out = crossfadeOutgoingPlayer ?: return
        crossfadeOutgoingPlayer = null
        runCatching {
            out.playWhenReady = false
            out.stop()
            out.release()
        }
    }

    private fun startSleepCountdown(durationMs: Long, endOfTrack: Boolean) {
        sleepTimerJob?.cancel()
        unregisterShakeSensor()
        if (endOfTrack) {
            sleepEndWallMs = 0L
            PlaybackEngineBridge.updateSleepRemaining(0L)
            PlaybackEngineBridge.updateSleepEndOfTrack(true)
            return
        }
        PlaybackEngineBridge.updateSleepEndOfTrack(false)
        sleepEndWallMs = SystemClock.elapsedRealtime() + durationMs.coerceAtLeast(1_000L)
        if (PlaybackEngineBridge.sleepTimerShakeToExtend) {
            registerShakeSensor()
        }
        sleepTimerJob = serviceScope.launch {
            while (true) {
                val remaining = (sleepEndWallMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                PlaybackEngineBridge.updateSleepRemaining(remaining)
                if (remaining <= 0L) break
                val targetVol = SleepTimerFade.computeFadeGain(remaining, SleepTimerFade.FADE_OUT_MS)
                if (!isCrossfading) {
                    player?.let { p ->
                        p.volume = targetVol
                    }
                }
                delay(250L)
            }
            unregisterShakeSensor()
            sleepEndWallMs = 0L
            PlaybackEngineBridge.updateSleepRemaining(0L)
            player?.let { p ->
                p.pause()
                p.volume = 1f
            }
        }
    }

    private fun cancelSleepCountdown() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepEndWallMs = 0L
        unregisterShakeSensor()
        PlaybackEngineBridge.updateSleepRemaining(0L)
        PlaybackEngineBridge.updateSleepEndOfTrack(false)
        if (!isCrossfading) {
            player?.volume = 1f
        }
    }

    private fun registerShakeSensor() {
        if (shakeListener != null) return
        val sm = getSystemService(SensorManager::class.java) ?: return
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        shakeDetector.reset()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null || sleepEndWallMs <= 0L || !PlaybackEngineBridge.sleepTimerShakeToExtend) return
                val triggered = shakeDetector.onSample(
                    x = event.values[0],
                    y = event.values[1],
                    z = event.values[2],
                    timestampMs = SystemClock.elapsedRealtime()
                )
                if (triggered) {
                    extendSleepTimerByShake()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        runCatching {
            sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            shakeListener = listener
        }
    }

    private fun unregisterShakeSensor() {
        val listener = shakeListener ?: return
        shakeListener = null
        runCatching {
            getSystemService(SensorManager::class.java)?.unregisterListener(listener)
        }
        shakeDetector.reset()
    }

    private fun extendSleepTimerByShake() {
        if (sleepEndWallMs <= 0L) return
        sleepEndWallMs += SleepTimerFade.SHAKE_EXTEND_MS
        val remaining = (sleepEndWallMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        PlaybackEngineBridge.updateSleepRemaining(remaining)
        if (!isCrossfading) {
            player?.volume = 1f
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(90L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)?.vibrate(
                    VibrationEffect.createOneShot(90L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)?.vibrate(90L)
            }
        }
        PlaybackEngineBridge.emitSleepExtendedEvent()
    }

    private fun applyAdaptiveBufferPolicyNow() {
        val pm = getSystemService(PowerManager::class.java)
        val interactive = pm?.isInteractive != false
        val tier = AdaptiveBufferPolicy.resolveTier(
            enabled = PlaybackEngineBridge.adaptiveAudioBufferEnabled,
            screenInteractive = interactive,
            lastEqTouchMs = PlaybackEngineBridge.lastEqTouchWallMs,
            nowMs = SystemClock.elapsedRealtime()
        )
        PlaybackEngineBridge.updateActiveBufferTier(tier)
        PlaybackEngineBridge.audioEffects.dspProcessor.adaptiveControlStride =
            AdaptiveBufferPolicy.dspControlStride(tier)
    }

    private fun registerScreenStateReceiver() {
        if (screenStateReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_ON -> {
                        applyAdaptiveBufferPolicyNow()
                        syncWidgetSnapshotNow()
                        if (player?.isPlaying == true) {
                            startNotifProgressTicker()
                        }
                    }
                    Intent.ACTION_SCREEN_OFF -> {
                        applyAdaptiveBufferPolicyNow()
                        stopNotifProgressTicker()
                    }
                }
            }
        }
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
            registerReceiver(receiver, filter)
            screenStateReceiver = receiver
        }
    }

    private fun unregisterScreenStateReceiver() {
        val r = screenStateReceiver ?: return
        screenStateReceiver = null
        runCatching { unregisterReceiver(r) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        VideoVolumeSessionManager.restoreIfNeeded(this)
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || currentPlayer.mediaItemCount == 0) {
            stopCompletelyAndDismiss()
        } else if (PlaybackEngineBridge.stopOnTaskRemove && !currentPlayer.isPlaying) {
            // Keep paused notification session alive when user pauses from lock screen/notification
            super.onTaskRemoved(rootIntent)
        }
    }

    private fun openEqualizerWithoutInterrupting() {
        runCatching {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(PlaybackEngineBridge.EXTRA_OPEN_EQUALIZER, true)
            }
            startActivity(intent)
        }.onFailure { err ->
            Log.w(TAG, "Unable to open Equalizer from notification: ${err.message}")
        }
    }

    private fun registerAudioDeviceCallback() {
        val am = getSystemService(AudioManager::class.java) ?: return
        currentBucket = AudioOutputRouter.resolveActiveOutputBucket(this)
        PlaybackEngineBridge.updateActiveOutputBucket(currentBucket)
        PlaybackEngineBridge.updateActiveOutputRoute(AudioOutputRouter.describeActiveOutputRoute(this))
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                handleOutputDeviceChange()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                handleOutputDeviceChange()
            }
        }
        runCatching {
            am.registerAudioDeviceCallback(cb, Handler(Looper.getMainLooper()))
            audioDeviceCallback = cb
        }
    }

    private fun handleOutputDeviceChange() {
        val route = AudioOutputRouter.describeActiveOutputRoute(this)
        val newBucket = AudioOutputRouter.resolveActiveOutputBucket(this)
        PlaybackEngineBridge.updateActiveOutputRoute(route)
        val bucketChanged = newBucket != currentBucket
        currentBucket = newBucket
        PlaybackEngineBridge.updateActiveOutputBucket(newBucket)
        if (!bucketChanged || !PlaybackEngineBridge.autoEqPerDeviceEnabled) return

        val savedProfile = PlaybackEngineBridge.deviceEqProfiles[newBucket]
        val app = application as SurWaveApp
        if (savedProfile != null) {
            val nextEq = savedProfile.toEqualizerState(PlaybackEngineBridge.audioEffects.getCurrentState())
            PlaybackEngineBridge.audioEffects.applyState(nextEq)
            PlaybackEngineBridge.updateEqHardwareInfo(nextEq)
            PlaybackEngineBridge.notifyEqInteraction()
            val presetLabel = EqPresets.ALL.firstOrNull { it.id == savedProfile.presetId }?.nameEn
                ?: savedProfile.presetId.replaceFirstChar { it.uppercase() }
            PlaybackEngineBridge.emitAutoEqSwitchedMessage("EQ: ${newBucket.labelEn} • $presetLabel")
            app.appScope.launch {
                runCatching { app.repository.saveEqualizer(nextEq) }
            }
        } else {
            // First time connecting this device bucket: seed it with current EQ profile
            val seed = DeviceEqProfile.fromEqualizerState(PlaybackEngineBridge.audioEffects.getCurrentState())
            PlaybackEngineBridge.deviceEqProfiles[newBucket] = seed
            app.appScope.launch {
                runCatching { app.repository.saveDeviceEqProfile(newBucket, seed) }
            }
        }
    }

    private fun unregisterAudioDeviceCallback() {
        val cb = audioDeviceCallback ?: return
        audioDeviceCallback = null
        runCatching {
            getSystemService(AudioManager::class.java)?.unregisterAudioDeviceCallback(cb)
        }
    }

    override fun onDestroy() {
        VideoVolumeSessionManager.restoreIfNeeded(this)
        unregisterAudioDeviceCallback()
        unregisterScreenStateReceiver()
        unregisterShakeSensor()
        PlaybackEngineBridge.unbindTimerCallbacks()
        PlaybackEngineBridge.unbindNotificationRefresh()
        PlaybackEngineBridge.unbindCrossfadeTrigger()
        PlaybackEngineBridge.unbindBufferPolicyRefresh()
        PlaybackEngineBridge.updateLiveNotificationDiagnostics(LiveNotificationDiagnostics())
        sleepTimerJob?.cancel()
        stopPlaytimeTracker(flush = true)
        stopNotifProgressTicker()
        stopCrossfadeWatcher()
        cancelActiveCrossfade()
        notificationProvider?.release()
        notificationProvider = null
        PlaybackEngineBridge.audioEffects.release()
        mediaSession?.run {
            player.playWhenReady = false
            player.stop()
            player.release()
            release()
        }
        mediaSession = null
        player = null
        serviceScope.cancel()
        super.onDestroy()
    }
}
