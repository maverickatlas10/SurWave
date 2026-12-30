package com.example.playback

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaStyleNotificationHelper
import com.example.MainActivity
import com.example.R
import com.example.data.model.NotificationStyleMode
import com.example.data.util.TimeFormat
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference

/**
 * Dual-mode Media3 notification provider built strictly on public Android APIs under a single
 * notification ID (2048) and channel (surwave_playback_v2):
 *
 * 1. LIQUID_CRYSTAL (default): Edge-to-edge custom RemoteViews frosted glass card featuring
 *    blurred flowing album artwork, subtle chromatic prism rim, rounded square cover art,
 *    waveform accent, progress bar with timestamps, and 5 real controls
 *    (EQ, Previous, circular frosted-glass Play/Pause, Next, Audio Output). Works on Android 13+.
 *
 * 2. SYSTEM_MEDIA: Standard MediaStyleNotificationHelper.MediaStyle player for native
 *    Android 13–16 / Vivo OriginOS 6 lock-screen carousel and interactive seekbar integration.
 */
@OptIn(UnstableApi::class)
class SurWaveMediaNotificationProvider(
    context: Context,
    private val channelId: String,
    private val smallIconResId: Int,
    private val onArtworkLoaded: ((mediaId: String, artworkBytes: ByteArray) -> Unit)? = null
) : MediaNotification.Provider {

    private val appContext = context.applicationContext
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pendingArtworkKey = AtomicReference<String?>(null)

    @Volatile
    private var lastActionFactory: MediaNotification.ActionFactory? = null

    @Volatile
    private var lastChangedCallback: MediaNotification.Provider.Callback? = null

    companion object {
        const val TAG = "SurWaveNotif"
        const val NOTIFICATION_ID = 2048
        const val LEGACY_NOTIFICATION_ID = 1001
        const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"

        private const val REQ_CODE_EQUALIZER = 2101
        private const val REQ_CODE_AUDIO_OUTPUT = 2102
        private const val REQ_CODE_STOP_DISMISS = 2103
        private const val REQ_CODE_CONTENT = 2104
        private const val REQ_CODE_PREV = 2105
        private const val REQ_CODE_PLAY_PAUSE = 2106
        private const val REQ_CODE_NEXT = 2107

        fun applyLiveUpdateMetadata(
            extras: Bundle,
            isPlaying: Boolean,
            sdkInt: Int = Build.VERSION.SDK_INT
        ): Boolean {
            if (sdkInt >= 36 && isPlaying) {
                extras.putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true)
                return true
            }
            extras.remove(EXTRA_REQUEST_PROMOTED_ONGOING)
            return false
        }

        fun applyDynamicColorStyle(
            notification: Notification,
            accentArgb: Int,
            tintArgb: Int,
            sdkInt: Int = Build.VERSION.SDK_INT
        ) {
            if (sdkInt >= 36) {
                notification.color = accentArgb
                notification.extras.putBoolean(Notification.EXTRA_COLORIZED, false)
            } else {
                notification.color = tintArgb
                notification.extras.putBoolean(Notification.EXTRA_COLORIZED, true)
            }
        }

        fun computeProgressPermille(positionMs: Long, durationMs: Long): Int {
            if (durationMs <= 0L) return 0
            return ((positionMs.coerceIn(0L, durationMs) * 1000L) / durationMs).toInt().coerceIn(0, 1000)
        }

        fun canPostPromotedUpdates(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < 36) return false
            return runCatching {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return false
                val method = nm.javaClass.getMethod("canPostPromotedNotifications")
                (method.invoke(nm) as? Boolean) ?: false
            }.getOrDefault(false)
        }

        private fun readHasPromotableCharacteristics(notification: Notification): Boolean? {
            if (Build.VERSION.SDK_INT < 36) return null
            return runCatching {
                val method = notification.javaClass.getMethod("hasPromotableCharacteristics")
                method.invoke(notification) as? Boolean
            }.getOrNull()
        }

        private fun readIsPromotedOngoing(notification: Notification): Boolean? {
            if (Build.VERSION.SDK_INT < 36) return null
            return runCatching {
                val flagField = Notification::class.java.getField("FLAG_PROMOTED_ONGOING")
                val flag = flagField.getInt(null)
                (notification.flags and flag) != 0
            }.getOrNull()
        }
    }

    override fun createNotification(
        mediaSession: MediaSession,
        customLayout: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        onNotificationChangedCallback: MediaNotification.Provider.Callback
    ): MediaNotification {
        lastActionFactory = actionFactory
        lastChangedCallback = onNotificationChangedCallback
        val notification = buildNotificationForCurrentMode(
            mediaSession = mediaSession,
            actionFactory = actionFactory,
            onNotificationChangedCallback = onNotificationChangedCallback
        )
        return MediaNotification(NOTIFICATION_ID, notification)
    }

    /**
     * Re-publishes the single active notification (ID 2048) cleanly when the user toggles style
     * or when the battery-aware progress ticker updates the Liquid Crystal progress bar.
     */
    fun refreshActiveNotification(mediaSession: MediaSession, progressOnly: Boolean = false) {
        val cb = lastChangedCallback ?: return
        val factory = lastActionFactory
        if (progressOnly && PlaybackEngineBridge.notificationStyleMode != NotificationStyleMode.LIQUID_CRYSTAL) {
            return
        }
        val player = mediaSession.player
        val currentItem = runCatching { player.currentMediaItem }.getOrNull() ?: return
        val metadata = runCatching { currentItem.mediaMetadata }.getOrNull() ?: runCatching { player.mediaMetadata }.getOrNull()
        val artworkUriStr = metadata?.artworkUri?.toString()
        val title = extractTitle(metadata)
        val artist = extractArtist(metadata)
        val posMs = runCatching { player.currentPosition }.getOrDefault(0L)
        val durMs = extractDurationMs(metadata, player)
        val playing = runCatching { player.isPlaying }.getOrDefault(false)

        syncWidgetAndTile(
            title = title,
            artist = artist,
            artworkUriStr = artworkUriStr,
            playing = playing,
            posMs = posMs,
            durMs = durMs,
            updateTile = !progressOnly
        )

        val notification = if (PlaybackEngineBridge.notificationStyleMode == NotificationStyleMode.LIQUID_CRYSTAL) {
            val styled = getImmediateOrDefaultStyle(artworkUriStr)
            buildLiquidCrystalNotification(
                mediaSession = mediaSession,
                title = title,
                artist = artist,
                positionMs = posMs,
                durationMs = durMs,
                isPlaying = playing,
                styled = styled
            )
        } else if (factory != null) {
            buildNotificationForCurrentMode(mediaSession, factory, cb)
        } else {
            return
        }
        cb.onNotificationChanged(MediaNotification(NOTIFICATION_ID, notification))
    }

    private fun syncWidgetAndTile(
        title: String,
        artist: String,
        artworkUriStr: String?,
        playing: Boolean,
        posMs: Long,
        durMs: Long,
        updateTile: Boolean
    ) {
        runCatching {
            SurWaveWidgetProvider.updateAllWidgets(
                appContext,
                SurWaveWidgetSnapshot(
                    title = title,
                    artist = artist,
                    artworkUri = artworkUriStr,
                    isPlaying = playing,
                    positionMs = posMs,
                    durationMs = durMs
                )
            )
            if (updateTile && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                android.service.quicksettings.TileService.requestListeningState(
                    appContext,
                    android.content.ComponentName(appContext, SurWaveTileService::class.java)
                )
            }
        }
    }

    private fun buildNotificationForCurrentMode(
        mediaSession: MediaSession,
        actionFactory: MediaNotification.ActionFactory,
        onNotificationChangedCallback: MediaNotification.Provider.Callback
    ): Notification {
        val player = mediaSession.player
        val currentItem = runCatching { player.currentMediaItem }.getOrNull()
        val metadata = runCatching { currentItem?.mediaMetadata ?: player.mediaMetadata }.getOrNull()
        val mediaId = currentItem?.mediaId.orEmpty()
        val isPlaying = runCatching { player.isPlaying }.getOrDefault(false)
        val artworkUriStr = metadata?.artworkUri?.toString()
        val title = extractTitle(metadata)
        val artist = extractArtist(metadata)
        val album = metadata?.albumTitle?.toString()?.takeIf { it.isNotBlank() }
        val positionMs = runCatching { player.currentPosition }.getOrDefault(0L)
        val durationMs = extractDurationMs(metadata, player)

        val styled = resolveStyledArtworkImmediateOrQueue(
            artworkUriStr = artworkUriStr,
            mediaId = mediaId,
            mediaSession = mediaSession,
            actionFactory = actionFactory,
            onNotificationChangedCallback = onNotificationChangedCallback
        )

        val mode = PlaybackEngineBridge.notificationStyleMode
        val notification = if (mode == NotificationStyleMode.LIQUID_CRYSTAL) {
            buildLiquidCrystalNotification(
                mediaSession = mediaSession,
                title = title,
                artist = artist,
                positionMs = positionMs,
                durationMs = durationMs,
                isPlaying = isPlaying,
                styled = styled
            )
        } else {
            buildSystemMediaNotification(
                mediaSession = mediaSession,
                actionFactory = actionFactory,
                title = title,
                artist = artist,
                album = album,
                isPlaying = isPlaying,
                styled = styled
            )
        }

        PlaybackEngineBridge.updateLiveNotificationDiagnostics(
            LiveNotificationDiagnostics(
                hasPromotableCharacteristics = readHasPromotableCharacteristics(notification),
                isPromotedOngoing = readIsPromotedOngoing(notification),
                isPlaying = isPlaying,
                dynamicColorArgb = styled.dynamicAccentArgb
            )
        )

        syncWidgetAndTile(
            title = title,
            artist = artist,
            artworkUriStr = artworkUriStr,
            playing = isPlaying,
            posMs = positionMs,
            durMs = durationMs,
            updateTile = true
        )

        runCatching {
            Log.d(TAG, "Published mode=$mode id=$NOTIFICATION_ID playing=$isPlaying title='$title'")
        }
        return notification
    }

    private fun getImmediateOrDefaultStyle(artworkUriStr: String?): StyledArtworkResult {
        if (artworkUriStr.isNullOrBlank()) return AlbumArtworkStyleHelper.getOrCreateDefaultStyle()
        return AlbumArtworkStyleHelper.getCached(artworkUriStr)
            ?: AlbumArtworkStyleHelper.getOrCreateDefaultStyle()
    }

    private fun resolveStyledArtworkImmediateOrQueue(
        artworkUriStr: String?,
        mediaId: String,
        mediaSession: MediaSession,
        actionFactory: MediaNotification.ActionFactory,
        onNotificationChangedCallback: MediaNotification.Provider.Callback
    ): StyledArtworkResult {
        if (artworkUriStr.isNullOrBlank()) {
            return AlbumArtworkStyleHelper.getOrCreateDefaultStyle()
        }
        AlbumArtworkStyleHelper.getCached(artworkUriStr)?.let { return it }

        if (pendingArtworkKey.getAndSet(artworkUriStr) != artworkUriStr) {
            ioScope.launch {
                val loaded = runCatching {
                    AlbumArtworkStyleHelper.loadAndStyle(appContext, artworkUriStr)
                }.getOrElse {
                    AlbumArtworkStyleHelper.getOrCreateDefaultStyle()
                }
                // Pre-render Liquid Crystal frosted glass backdrops off the main thread right away
                if (PlaybackEngineBridge.notificationStyleMode == NotificationStyleMode.LIQUID_CRYSTAL) {
                    runCatching {
                        LiquidCrystalCardRenderer.getOrRenderExpandedBackdrop(loaded)
                        LiquidCrystalCardRenderer.getOrRenderCompactBackdrop(loaded)
                    }
                }
                withContext(Dispatchers.Main.immediate) {
                    if (pendingArtworkKey.get() == artworkUriStr) {
                        pendingArtworkKey.compareAndSet(artworkUriStr, null)
                    }
                    val bytes = loaded.compactJpegBytes
                    if (bytes != null && mediaId.isNotBlank()) {
                        runCatching { onArtworkLoaded?.invoke(mediaId, bytes) }
                    }
                    val player = mediaSession.player
                    val nowItem = runCatching { player.currentMediaItem }.getOrNull()
                    if (nowItem?.mediaMetadata?.artworkUri?.toString() != artworkUriStr) {
                        return@withContext
                    }
                    val nowMeta = runCatching { nowItem.mediaMetadata }.getOrNull()
                    val nowPlaying = runCatching { player.isPlaying }.getOrDefault(false)
                    val refreshed = if (PlaybackEngineBridge.notificationStyleMode == NotificationStyleMode.LIQUID_CRYSTAL) {
                        buildLiquidCrystalNotification(
                            mediaSession = mediaSession,
                            title = extractTitle(nowMeta),
                            artist = extractArtist(nowMeta),
                            positionMs = runCatching { player.currentPosition }.getOrDefault(0L),
                            durationMs = extractDurationMs(nowMeta, player),
                            isPlaying = nowPlaying,
                            styled = loaded
                        )
                    } else {
                        buildSystemMediaNotification(
                            mediaSession = mediaSession,
                            actionFactory = actionFactory,
                            title = extractTitle(nowMeta),
                            artist = extractArtist(nowMeta),
                            album = nowMeta?.albumTitle?.toString()?.takeIf { it.isNotBlank() },
                            isPlaying = nowPlaying,
                            styled = loaded
                        )
                    }
                    PlaybackEngineBridge.updateLiveNotificationDiagnostics(
                        LiveNotificationDiagnostics(
                            hasPromotableCharacteristics = readHasPromotableCharacteristics(refreshed),
                            isPromotedOngoing = readIsPromotedOngoing(refreshed),
                            isPlaying = nowPlaying,
                            dynamicColorArgb = loaded.dynamicAccentArgb
                        )
                    )
                    onNotificationChangedCallback.onNotificationChanged(
                        MediaNotification(NOTIFICATION_ID, refreshed)
                    )
                }
            }
        }
        return AlbumArtworkStyleHelper.getOrCreateDefaultStyle()
    }

    /**
     * Custom frosted Liquid Crystal prism-glass RemoteViews notification (Android 13+ compatible).
     */
    private fun buildLiquidCrystalNotification(
        mediaSession: MediaSession,
        title: String,
        artist: String,
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
        styled: StyledArtworkResult
    ): Notification {
        val contentIntent = createContentIntent(mediaSession)
        val eqIntent = createEqualizerPendingIntent()
        val outputIntent = createAudioOutputPendingIntent()
        val prevIntent = createServiceActionIntent(PlaybackEngineBridge.ACTION_PREV_TRACK, REQ_CODE_PREV)
        val playPauseIntent = createServiceActionIntent(PlaybackEngineBridge.ACTION_PLAY_PAUSE, REQ_CODE_PLAY_PAUSE)
        val nextIntent = createServiceActionIntent(PlaybackEngineBridge.ACTION_NEXT_TRACK, REQ_CODE_NEXT)
        val stopDeleteIntent = createServiceActionIntent(PlaybackEngineBridge.ACTION_STOP_PLAYBACK, REQ_CODE_STOP_DISMISS)

        val expandedBackdrop = LiquidCrystalCardRenderer.getOrRenderExpandedBackdrop(styled)
        val compactBackdrop = LiquidCrystalCardRenderer.getOrRenderCompactBackdrop(styled)
        val thumbBitmap = LiquidCrystalCardRenderer.getOrRenderNotifThumb(styled)
        val playPauseIconRes = if (isPlaying) R.drawable.ic_lc_pause else R.drawable.ic_lc_play

        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(0L)
        val progress = computeProgressPermille(safePos, safeDur)
        val elapsedText = TimeFormat.formatDuration(safePos)
        val durationText = TimeFormat.formatDuration(safeDur)

        val progressOrbBitmap = LiquidCrystalCardRenderer.getOrRenderProgressOrbBar(progress)

        val expanded = RemoteViews(appContext.packageName, R.layout.notification_liquid_crystal_expanded).apply {
            setImageViewBitmap(R.id.lc_bg_expanded, expandedBackdrop)
            if (!thumbBitmap.isRecycled) {
                setImageViewBitmap(R.id.lc_artwork, thumbBitmap)
            }
            setTextViewText(R.id.lc_title, title)
            setTextViewText(R.id.lc_artist, artist)
            setImageViewResource(R.id.lc_btn_play_pause, playPauseIconRes)
            setTextViewText(R.id.lc_elapsed, elapsedText)
            setTextViewText(R.id.lc_duration, durationText)
            setImageViewBitmap(R.id.lc_progress_orb, progressOrbBitmap)

            setOnClickPendingIntent(R.id.lc_btn_eq, eqIntent)
            setOnClickPendingIntent(R.id.lc_btn_prev, prevIntent)
            setOnClickPendingIntent(R.id.lc_btn_play_pause, playPauseIntent)
            setOnClickPendingIntent(R.id.lc_btn_next, nextIntent)
            setOnClickPendingIntent(R.id.lc_btn_output, outputIntent)
        }

        val compact = RemoteViews(appContext.packageName, R.layout.notification_liquid_crystal_compact).apply {
            setImageViewBitmap(R.id.lc_bg_compact, compactBackdrop)
            if (!thumbBitmap.isRecycled) {
                setImageViewBitmap(R.id.lc_compact_artwork, thumbBitmap)
            }
            setTextViewText(R.id.lc_compact_title, title)
            setTextViewText(R.id.lc_compact_artist, artist)
            setImageViewResource(R.id.lc_compact_play_pause, playPauseIconRes)

            setOnClickPendingIntent(R.id.lc_compact_play_pause, playPauseIntent)
            setOnClickPendingIntent(R.id.lc_compact_next, nextIntent)
        }

        // Use CATEGORY_SERVICE (NOT CATEGORY_TRANSPORT) and skip setLargeIcon/MediaStyle so
        // Android 13–16 & OriginOS SystemUI render our full edge-to-edge Liquid Crystal card
        // without hijacking it into the default system media player template.
        val builder = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(smallIconResId)
            .setContentTitle(title)
            .setContentText(artist)
            .setContentIntent(contentIntent)
            .setDeleteIntent(stopDeleteIntent)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setColor(styled.dynamicAccentArgb)
            .setColorized(false)
            .setCustomContentView(compact)
            .setCustomBigContentView(expanded)
            .setCustomHeadsUpContentView(compact)

        val notification = builder.build()
        notification.visibility = Notification.VISIBILITY_PUBLIC
        notification.category = Notification.CATEGORY_SERVICE
        if (isPlaying) {
            notification.flags = notification.flags or Notification.FLAG_ONGOING_EVENT
        }
        return notification
    }

    /**
     * Native MediaStyle notification for Android 13–16 / OriginOS 6 system lock-screen carousel.
     */
    private fun buildSystemMediaNotification(
        mediaSession: MediaSession,
        actionFactory: MediaNotification.ActionFactory,
        title: String,
        artist: String,
        album: String?,
        isPlaying: Boolean,
        styled: StyledArtworkResult
    ): Notification {
        val prevAction = actionFactory.createMediaAction(
            mediaSession,
            IconCompat.createWithResource(appContext, R.drawable.ic_lc_prev),
            "Previous",
            Player.COMMAND_SEEK_TO_PREVIOUS
        )
        val playPauseAction = actionFactory.createMediaAction(
            mediaSession,
            IconCompat.createWithResource(
                appContext,
                if (isPlaying) R.drawable.ic_lc_pause else R.drawable.ic_lc_play
            ),
            if (isPlaying) "Pause" else "Play",
            Player.COMMAND_PLAY_PAUSE
        )
        val nextAction = actionFactory.createMediaAction(
            mediaSession,
            IconCompat.createWithResource(appContext, R.drawable.ic_lc_next),
            "Next",
            Player.COMMAND_SEEK_TO_NEXT
        )
        val eqAction = NotificationCompat.Action.Builder(
            R.drawable.ic_notif_eq,
            appContext.getString(R.string.equalizer_action_label),
            createEqualizerPendingIntent()
        ).build()
        val outputAction = NotificationCompat.Action.Builder(
            R.drawable.ic_notif_output,
            appContext.getString(R.string.audio_output_action_label),
            createAudioOutputPendingIntent()
        ).build()

        val mediaStyle = MediaStyleNotificationHelper.MediaStyle(mediaSession)
            .setShowActionsInCompactView(0, 1, 2)

        val builder = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(smallIconResId)
            .setContentTitle(title)
            .setContentText(artist)
            .setContentIntent(createContentIntent(mediaSession))
            .setDeleteIntent(createServiceActionIntent(PlaybackEngineBridge.ACTION_STOP_PLAYBACK, REQ_CODE_STOP_DISMISS))
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setStyle(mediaStyle)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(eqAction)
            .addAction(outputAction)

        if (!album.isNullOrBlank()) {
            builder.setSubText(album)
        }
        val artBitmap: Bitmap? = styled.roundedGlassBitmap.takeIf { !it.isRecycled }
        if (artBitmap != null) {
            builder.setLargeIcon(artBitmap)
        }

        val notification = builder.build()
        notification.visibility = Notification.VISIBILITY_PUBLIC
        notification.category = Notification.CATEGORY_TRANSPORT
        if (isPlaying) {
            notification.flags = notification.flags or Notification.FLAG_ONGOING_EVENT
        }
        applyDynamicColorStyle(
            notification = notification,
            accentArgb = styled.dynamicAccentArgb,
            tintArgb = styled.translucentCardTintArgb,
            sdkInt = Build.VERSION.SDK_INT
        )
        if (Build.VERSION.SDK_INT >= 36) {
            applyLiveUpdateMetadata(
                extras = notification.extras,
                isPlaying = isPlaying,
                sdkInt = Build.VERSION.SDK_INT
            )
        }
        return notification
    }

    private fun extractTitle(metadata: androidx.media3.common.MediaMetadata?): String =
        metadata?.title?.toString()?.takeIf { it.isNotBlank() }
            ?: metadata?.displayTitle?.toString()?.takeIf { it.isNotBlank() }
            ?: appContext.getString(R.string.app_name)

    private fun extractArtist(metadata: androidx.media3.common.MediaMetadata?): String =
        metadata?.artist?.toString()?.takeIf { it.isNotBlank() }
            ?: metadata?.albumArtist?.toString()?.takeIf { it.isNotBlank() }
            ?: "Unknown Artist"

    private fun extractDurationMs(
        metadata: androidx.media3.common.MediaMetadata?,
        player: Player
    ): Long {
        val playerDur = runCatching { player.duration }.getOrDefault(0L)
        if (playerDur > 0L) return playerDur
        return metadata?.durationMs?.coerceAtLeast(0L) ?: 0L
    }

    private fun createContentIntent(mediaSession: MediaSession): PendingIntent =
        mediaSession.sessionActivity ?: PendingIntent.getActivity(
            appContext,
            REQ_CODE_CONTENT,
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun createEqualizerPendingIntent(): PendingIntent = PendingIntent.getActivity(
        appContext,
        REQ_CODE_EQUALIZER,
        Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(PlaybackEngineBridge.EXTRA_OPEN_EQUALIZER, true)
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun createAudioOutputPendingIntent(): PendingIntent {
        val outputIntent = AudioOutputRouter.resolveOutputSelectorIntent(appContext)
            ?: Intent(android.provider.Settings.ACTION_SOUND_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        return PendingIntent.getActivity(
            appContext,
            REQ_CODE_AUDIO_OUTPUT,
            outputIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun createServiceActionIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            appContext,
            requestCode,
            Intent(appContext, SurWavePlaybackService::class.java).apply {
                this.action = action
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    override fun handleCustomCommand(
        session: MediaSession,
        action: String,
        extras: Bundle
    ): Boolean = when (action) {
        PlaybackEngineBridge.ACTION_OPEN_AUDIO_OUTPUT -> {
            AudioOutputRouter.openNativeAudioOutputSelector(appContext)
        }
        PlaybackEngineBridge.ACTION_OPEN_EQUALIZER -> {
            runCatching {
                val intent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(PlaybackEngineBridge.EXTRA_OPEN_EQUALIZER, true)
                }
                appContext.startActivity(intent)
                true
            }.getOrDefault(false)
        }
        else -> false
    }

    fun release() {
        lastActionFactory = null
        lastChangedCallback = null
        ioScope.cancel()
    }
}
