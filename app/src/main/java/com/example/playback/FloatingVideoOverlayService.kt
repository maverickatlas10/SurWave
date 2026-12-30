package com.example.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.MainActivity
import com.example.data.local.VideoResumeStore
import com.example.data.model.VideoAbRepeatState
import com.example.data.model.VideoItem
import kotlin.math.abs

/**
 * In-memory handoff state between full-screen VideoPlayerOverlay and FloatingVideoOverlayService.
 * Avoids Intent Binder size limits when passing large video queues and preserves exact playback state.
 */
data class FloatingVideoHandoff(
    val queue: List<VideoItem>,
    val currentIndex: Int,
    val startPositionMs: Long,
    val playbackSpeed: Float = 1.0f,
    val loopEnabled: Boolean = false,
    val abRepeat: VideoAbRepeatState = VideoAbRepeatState(),
    val accentColorInt: Int = Color.parseColor("#FA2D55"),
    val isPlaying: Boolean = true
)

object FloatingVideoBridge {
    @Volatile
    var pendingStartHandoff: FloatingVideoHandoff? = null

    @Volatile
    var pendingExpandHandoff: FloatingVideoHandoff? = null

    @Volatile
    var isRunning: Boolean = false

    fun canDrawOverlays(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }

    fun start(context: Context, handoff: FloatingVideoHandoff) {
        pendingStartHandoff = handoff
        val intent = Intent(context, FloatingVideoOverlayService::class.java).apply {
            action = FloatingVideoOverlayService.ACTION_START
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stop(context: Context) {
        if (!isRunning) return
        val intent = Intent(context, FloatingVideoOverlayService::class.java).apply {
            action = FloatingVideoOverlayService.ACTION_CLOSE
        }
        runCatching { context.startService(intent) }
    }
}

@OptIn(UnstableApi::class)
class FloatingVideoOverlayService : Service() {

    companion object {
        const val ACTION_START = "com.example.action.FLOATING_VIDEO_START"
        const val ACTION_CLOSE = "com.example.action.FLOATING_VIDEO_CLOSE"
        const val ACTION_EXPAND = "com.example.action.FLOATING_VIDEO_EXPAND"
        const val EXTRA_EXPAND_FROM_FLOATING = "extra_expand_from_floating"
        private const val CHANNEL_ID = "surwave_floating_video"
        private const val NOTIFICATION_ID = 4402
        private const val AUTO_HIDE_MS = 3_000L
        private const val TICK_MS = 350L
        private const val SAVE_INTERVAL_MS = 3_000L
    }

    private lateinit var windowManager: WindowManager
    private var rootView: FrameLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var playerView: PlayerView? = null
    private var controlsOverlay: FrameLayout? = null
    private var playPauseBtn: ImageButton? = null
    private var prevBtn: ImageButton? = null
    private var nextBtn: ImageButton? = null
    private var progressBar: ProgressBar? = null

    private var exoPlayer: ExoPlayer? = null
    private var queue: List<VideoItem> = emptyList()
    private var currentIndex: Int = 0
    private var playbackSpeed: Float = 1.0f
    private var loopEnabled: Boolean = false
    private var abRepeat: VideoAbRepeatState = VideoAbRepeatState()
    private var accentColorInt: Int = Color.parseColor("#FA2D55")

    private val handler = Handler(Looper.getMainLooper())
    private var controlsVisible: Boolean = true
    private var lastSaveWallMs: Long = 0L
    private var sizeTierIndex: Int = 1 // 0 = 220dp, 1 = 272dp, 2 = 328dp
    private val widthTiersDp = intArrayOf(220, 272, 328)

    private val hideControlsRunnable = Runnable {
        if (exoPlayer?.isPlaying == true) {
            controlsVisible = false
            controlsOverlay?.animate()?.alpha(0f)?.setDuration(180L)?.withEndAction {
                if (!controlsVisible) controlsOverlay?.visibility = View.GONE
            }?.start()
        }
    }

    private val tickerRunnable = object : Runnable {
        override fun run() {
            val player = exoPlayer ?: return
            val pos = player.currentPosition.coerceAtLeast(0L)
            val dur = player.duration.coerceAtLeast(0L)

            // A-B Repeat looping inside floating window too
            abRepeat.shouldLoopBack(pos)?.let { a ->
                player.seekTo(a)
            }

            if (dur > 0L) {
                progressBar?.max = 1000
                progressBar?.progress = ((pos.toFloat() / dur.toFloat()) * 1000f).toInt().coerceIn(0, 1000)
            }

            val now = System.currentTimeMillis()
            if (now - lastSaveWallMs >= SAVE_INTERVAL_MS) {
                persistCurrentPosition()
                lastSaveWallMs = now
            }

            handler.postDelayed(this, TICK_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CLOSE -> {
                persistCurrentPosition()
                VideoVolumeSessionManager.restoreIfNeeded(this, exoPlayer)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_EXPAND -> {
                expandToFullScreen()
                return START_NOT_STICKY
            }
            else -> {
                if (!FloatingVideoBridge.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val handoff = FloatingVideoBridge.pendingStartHandoff ?: run {
                    stopSelf()
                    return START_NOT_STICKY
                }
                FloatingVideoBridge.pendingStartHandoff = null
                queue = handoff.queue
                currentIndex = handoff.currentIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
                playbackSpeed = handoff.playbackSpeed.coerceIn(0.5f, 2.0f)
                loopEnabled = handoff.loopEnabled
                abRepeat = handoff.abRepeat
                accentColorInt = handoff.accentColorInt

                if (queue.isEmpty()) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                startForegroundSafe(queue[currentIndex].title)
                FloatingVideoBridge.isRunning = true
                setupOrReplaceOverlayView()
                startPlayback(queue[currentIndex], handoff.startPositionMs, handoff.isPlaying)
                showControlsAndScheduleHide()
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundSafe(title: String) {
        val notification = buildNotification(title)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Floating Video Player",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Controls for SurWave floating video window"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun buildNotification(title: String): Notification {
        val expandIntent = Intent(this, FloatingVideoOverlayService::class.java).apply {
            action = ACTION_EXPAND
        }
        val expandPending = PendingIntent.getService(
            this, 10, expandIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val closeIntent = Intent(this, FloatingVideoOverlayService::class.java).apply {
            action = ACTION_CLOSE
        }
        val closePending = PendingIntent.getService(
            this, 11, closeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText("Floating video playback active")
            .setContentIntent(expandPending)
            .setOngoing(true)
            .setSilent(true)
            .addAction(android.R.drawable.ic_menu_view, "Expand", expandPending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Close", closePending)
            .build()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun setupOrReplaceOverlayView() {
        removeOverlayView()

        val initialWidth = dp(widthTiersDp[sizeTierIndex])
        val initialHeight = (initialWidth * 9f / 16f).toInt()
        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val dm = resources.displayMetrics
        val params = WindowManager.LayoutParams(
            initialWidth,
            initialHeight,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (dm.widthPixels - initialWidth - dp(16)).coerceAtLeast(dp(8))
            y = (dm.heightPixels / 5).coerceAtLeast(dp(48))
        }
        layoutParams = params

        val container = FrameLayout(this).apply {
            clipToOutline = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(Color.BLACK)
                setStroke(dp(1), Color.argb(95, 255, 255, 255))
            }
            elevation = dp(12).toFloat()
        }

        val pv = PlayerView(this).apply {
            useController = false
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        playerView = pv
        container.addView(pv, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))

        // Bottom thin accent progress bar always visible
        val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progress = 0
            progressDrawable.setColorFilter(accentColorInt, android.graphics.PorterDuff.Mode.SRC_IN)
        }
        progressBar = pb
        container.addView(pb, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            dp(3),
            Gravity.BOTTOM
        ))

        // Auto-hiding mini control overlay
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(115, 0, 0, 0))
            alpha = 1f
        }
        controlsOverlay = overlay

        // Top row: Expand (left), Resize (right-1), Close (right)
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(2), dp(4), dp(2))
        }
        val expandBtn = miniIconButton(android.R.drawable.ic_menu_crop, "Expand") {
            expandToFullScreen()
        }
        val spacer = View(this)
        val resizeBtn = miniIconButton(android.R.drawable.ic_menu_zoom, "Resize") {
            cycleWindowSize()
            showControlsAndScheduleHide()
        }
        val closeBtn = miniIconButton(android.R.drawable.ic_menu_close_clear_cancel, "Close") {
            persistCurrentPosition()
            stopSelf()
        }
        topRow.addView(expandBtn, LinearLayout.LayoutParams(dp(36), dp(36)))
        topRow.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        topRow.addView(resizeBtn, LinearLayout.LayoutParams(dp(36), dp(36)))
        topRow.addView(closeBtn, LinearLayout.LayoutParams(dp(36), dp(36)))
        overlay.addView(topRow, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP
        ))

        // Center row: Prev / Play-Pause / Next
        val centerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val pBtn = miniIconButton(android.R.drawable.ic_media_previous, "Previous") {
            playAdjacent(-1)
            showControlsAndScheduleHide()
        }
        val ppBtn = miniIconButton(android.R.drawable.ic_media_pause, "Play or Pause") {
            exoPlayer?.let { p ->
                if (p.isPlaying) {
                    p.pause()
                    persistCurrentPosition()
                } else {
                    p.play()
                }
            }
            updatePlayPauseIcon()
            showControlsAndScheduleHide()
        }.apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(145, 0, 0, 0))
                setStroke(dp(1), Color.argb(90, 255, 255, 255))
            }
        }
        val nBtn = miniIconButton(android.R.drawable.ic_media_next, "Next") {
            playAdjacent(1)
            showControlsAndScheduleHide()
        }
        prevBtn = pBtn
        playPauseBtn = ppBtn
        nextBtn = nBtn

        centerRow.addView(pBtn, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) })
        centerRow.addView(ppBtn, LinearLayout.LayoutParams(dp(48), dp(48)))
        centerRow.addView(nBtn, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginStart = dp(10) })
        overlay.addView(centerRow, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ))

        container.addView(overlay, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))

        // Drag anywhere + single-tap to toggle controls
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            val lp = layoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = lp.x
                    initialY = lp.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - initialTouchX
                    val dy = event.rawY - initialTouchY
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    val dm2 = resources.displayMetrics
                    lp.x = (initialX + dx.toInt()).coerceIn(0, (dm2.widthPixels - lp.width).coerceAtLeast(0))
                    lp.y = (initialY + dy.toInt()).coerceIn(dp(20), (dm2.heightPixels - lp.height - dp(24)).coerceAtLeast(dp(20)))
                    runCatching { windowManager.updateViewLayout(container, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        if (controlsVisible) {
                            hideControlsImmediately()
                        } else {
                            showControlsAndScheduleHide()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        rootView = container
        runCatching { windowManager.addView(container, params) }
    }

    private fun miniIconButton(iconRes: Int, contentDesc: String, onClick: () -> Unit): ImageButton =
        ImageButton(this).apply {
            setImageResource(iconRes)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            contentDescription = contentDesc
            setOnClickListener { onClick() }
        }

    private fun cycleWindowSize() {
        sizeTierIndex = (sizeTierIndex + 1) % widthTiersDp.size
        val lp = layoutParams ?: return
        val container = rootView ?: return
        val dm = resources.displayMetrics
        val newW = dp(widthTiersDp[sizeTierIndex]).coerceAtMost(dm.widthPixels - dp(16))
        val newH = (newW * 9f / 16f).toInt()
        lp.width = newW
        lp.height = newH
        lp.x = lp.x.coerceIn(0, (dm.widthPixels - lp.width).coerceAtLeast(0))
        lp.y = lp.y.coerceIn(dp(20), (dm.heightPixels - lp.height - dp(24)).coerceAtLeast(dp(20)))
        runCatching { windowManager.updateViewLayout(container, lp) }
    }

    private fun startPlayback(
        video: VideoItem,
        startPositionMs: Long,
        shouldPlay: Boolean,
        preferSoftware: Boolean = false
    ) {
        exoPlayer?.release()
        val player = SurWaveVideoPlayerFactory.create(this, preferSoftware = preferSoftware).apply {
            setMediaItem(MediaItem.fromUri(video.uri))
            repeatMode = if (loopEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            setPlaybackSpeed(playbackSpeed)
            prepare()
            if (startPositionMs > 0L) seekTo(startPositionMs)
            playWhenReady = shouldPlay
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    updatePlayPauseIcon()
                    if (!isPlaying) {
                        persistCurrentPosition()
                        showControlsAndScheduleHide()
                    } else {
                        scheduleHideControls()
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED && !loopEnabled) {
                        val v = queue.getOrNull(currentIndex)
                        if (v != null) VideoResumeStore.clearPosition(this@FloatingVideoOverlayService, v.id)
                        if (currentIndex + 1 < queue.size) {
                            playAdjacent(1)
                        } else {
                            updatePlayPauseIcon()
                            showControlsAndScheduleHide()
                        }
                    }
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    if (!preferSoftware) {
                        val resumeAt = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: startPositionMs
                        handler.post {
                            startPlayback(video, resumeAt, shouldPlay, preferSoftware = true)
                        }
                    }
                }
            })
        }
        exoPlayer = player
        playerView?.player = player
        updatePlayPauseIcon()
        updateNavButtonsState()
        updateNotification(video.title)
        handler.removeCallbacks(tickerRunnable)
        handler.post(tickerRunnable)
    }

    private fun playAdjacent(delta: Int) {
        if (queue.size <= 1) return
        persistCurrentPosition()
        val targetIdx = currentIndex + delta
        if (targetIdx !in queue.indices) return
        currentIndex = targetIdx
        abRepeat = VideoAbRepeatState()
        val nextVideo = queue[currentIndex]
        val resumePos = VideoResumeStore.getResumePosition(this, nextVideo.id)
        startPlayback(nextVideo, resumePos, true)
    }

    private fun updatePlayPauseIcon() {
        val playing = exoPlayer?.isPlaying == true
        playPauseBtn?.setImageResource(
            if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        )
    }

    private fun updateNavButtonsState() {
        val hasPrev = currentIndex > 0
        val hasNext = currentIndex + 1 < queue.size
        prevBtn?.alpha = if (hasPrev) 1f else 0.35f
        prevBtn?.isEnabled = hasPrev
        nextBtn?.alpha = if (hasNext) 1f else 0.35f
        nextBtn?.isEnabled = hasNext
    }

    private fun updateNotification(title: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification(title))
    }

    private fun showControlsAndScheduleHide() {
        controlsVisible = true
        handler.removeCallbacks(hideControlsRunnable)
        controlsOverlay?.apply {
            visibility = View.VISIBLE
            animate().alpha(1f).setDuration(150L).start()
        }
        scheduleHideControls()
    }

    private fun scheduleHideControls() {
        handler.removeCallbacks(hideControlsRunnable)
        if (exoPlayer?.isPlaying == true) {
            handler.postDelayed(hideControlsRunnable, AUTO_HIDE_MS)
        }
    }

    private fun hideControlsImmediately() {
        controlsVisible = false
        handler.removeCallbacks(hideControlsRunnable)
        controlsOverlay?.animate()?.alpha(0f)?.setDuration(150L)?.withEndAction {
            if (!controlsVisible) controlsOverlay?.visibility = View.GONE
        }?.start()
    }

    private fun persistCurrentPosition() {
        val player = exoPlayer ?: return
        val v = queue.getOrNull(currentIndex) ?: return
        VideoResumeStore.savePosition(this, v.id, player.currentPosition, player.duration)
    }

    private fun expandToFullScreen() {
        val player = exoPlayer
        val pos = player?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val playing = player?.isPlaying ?: true
        persistCurrentPosition()

        FloatingVideoBridge.pendingExpandHandoff = FloatingVideoHandoff(
            queue = queue,
            currentIndex = currentIndex,
            startPositionMs = pos,
            playbackSpeed = playbackSpeed,
            loopEnabled = loopEnabled,
            abRepeat = abRepeat,
            accentColorInt = accentColorInt,
            isPlaying = playing
        )

        // Release overlay player & restore phone volume BEFORE launching MainActivity!
        VideoVolumeSessionManager.restoreIfNeeded(this, exoPlayer)
        releasePlayerAndOverlay()

        val activityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_EXPAND_FROM_FLOATING, true)
        }
        startActivity(activityIntent)
        stopSelf()
    }

    private fun removeOverlayView() {
        rootView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        rootView = null
        playerView = null
        controlsOverlay = null
        playPauseBtn = null
        prevBtn = null
        nextBtn = null
        progressBar = null
    }

    private fun releasePlayerAndOverlay() {
        handler.removeCallbacks(tickerRunnable)
        handler.removeCallbacks(hideControlsRunnable)
        exoPlayer?.release()
        exoPlayer = null
        removeOverlayView()
        FloatingVideoBridge.isRunning = false
    }

    override fun onDestroy() {
        persistCurrentPosition()
        VideoVolumeSessionManager.restoreIfNeeded(this, exoPlayer)
        releasePlayerAndOverlay()
        super.onDestroy()
    }
}
