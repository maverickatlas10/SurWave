package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AbRepeatState
import com.example.data.model.AudioFormatInfo
import com.example.data.model.LyricLine
import com.example.data.model.LyricsSource
import com.example.data.model.LyricsSyncOffset
import com.example.data.model.RepeatModeState
import com.example.data.model.Track
import com.example.data.util.LrcParser
import com.example.data.util.TimeFormat
import com.example.ui.PlayerUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LrcStudioDialog
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.CrimsonRose
import com.example.ui.theme.ElectricTeal
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SoftSilver
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.absoluteValue

/**
 * Lark Player Now Playing Studio matching Screenrecording_20261223_202121_d6bc21c0.mp4:
 * - Clean calm top bar (down arrow on left, vinyl view + stop on right — NO WAV/PCM square badge!)
 * - Smooth HorizontalPager across the queue: swipe left/right changes songs with parallax scale &
 *   smooth album-color background crossfade (NOT lyrics!)
 * - Title + Artist + Heart + More right below artwork
 * - Isolated positionMsFlow scrubber for silky 60/120fps scrolling & playback
 * - Bottom 3-item action bar: Left = Equalizer, Center = Lyrics / সঙ্গীত pill, Right = Queue
 */
@Composable
fun NowPlayingOverlay(
    playerState: PlayerUiState,
    positionMsFlow: StateFlow<Long>,
    @Suppress("UNUSED_PARAMETER") audioFormatInfo: AudioFormatInfo,
    lyrics: List<LyricLine>,
    rawLrc: String,
    abRepeat: AbRepeatState,
    isFavorite: Boolean,
    visualizerEnabled: Boolean,
    glowIntensity: Float,
    forceLandscapeVinyl: Boolean,
    onSetForceLandscapeVinyl: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStopPlayback: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onMarkAbRepeat: (Long) -> Unit,
    onSetAbRange: (Long, Long) -> Unit,
    onClearAbRepeat: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenVideos: () -> Unit,
    onOpenTrackOptions: (Track) -> Unit,
    onSaveLyrics: (String, String) -> Unit,
    onShowMessage: (String) -> Unit,
    lyricsSource: LyricsSource = LyricsSource.NONE,
    isLyricsSynced: Boolean = true,
    onOpenOnlineLyricsSearch: () -> Unit = {},
    lyricsOffsetMs: Long = 0L,
    onAdjustLyricsOffset: (Long) -> Unit = {},
    onResetLyricsOffset: () -> Unit = {},
    canCrossfade: Boolean = false,
    onTriggerManualCrossfade: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity

    LaunchedEffect(forceLandscapeVinyl) {
        activity?.requestedOrientation = if (forceLandscapeVinyl) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    BackHandler {
        if (forceLandscapeVinyl) onSetForceLandscapeVinyl(false) else onDismiss()
    }

    val track = playerState.currentTrack ?: return
    val queue = if (playerState.queue.isNotEmpty()) playerState.queue else listOf(track)
    val strings = LocalAppStrings.current

    // Smooth album-tinted dark background that crossfades as you swipe between tracks!
    val targetAccent = Color(track.primaryGlowHex)
    val targetSecondary = Color(track.secondaryGlowHex)
    val accent by animateColorAsState(targetAccent, tween(420), label = "np_accent")
    val secondaryAccent by animateColorAsState(targetSecondary, tween(420), label = "np_secondary")
    val baseBg = Color(0xFF121520)
    val topTintAlpha = (glowIntensity.coerceIn(0.25f, 1f) * 0.34f)
    val topColor by animateColorAsState(
        Color(
            red = accent.red * topTintAlpha + baseBg.red * (1f - topTintAlpha),
            green = accent.green * topTintAlpha + baseBg.green * (1f - topTintAlpha),
            blue = accent.blue * topTintAlpha + baseBg.blue * (1f - topTintAlpha),
            alpha = 1f
        ),
        tween(420),
        label = "np_top_tint"
    )

    var showLyricsView by remember { mutableStateOf(false) }
    var showLrcStudio by remember { mutableStateOf(false) }
    val dragScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dragOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = remember(density) { with(density) { 120.dp.toPx() } }

    LaunchedEffect(track.id) {
        dragOffsetY.snapTo(0f)
    }

    val lrcPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            val imported = runCatching {
                val bytes = context.contentResolver.openInputStream(it)?.use { stream -> stream.readBytes() }
                    ?: return@runCatching null
                val decoded = LrcParser.decodeBytes(bytes)
                val parsed = LrcParser.parse(decoded)
                if (parsed.isNotEmpty()) LrcParser.toStandardLrc(parsed) to parsed.size else null
            }.getOrNull()
            if (imported != null) {
                onSaveLyrics(track.id, imported.first)
                onShowMessage(strings.lyricsImportedToast(imported.second))
            } else {
                onShowMessage(strings.lyricsImportError)
            }
        }
    }

    val dragProgress = (dragOffsetY.value / (dismissThresholdPx * 3f)).coerceIn(0f, 1f)
    val sheetCornerDp = (dragProgress * 32f).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = dragOffsetY.value.coerceAtLeast(0f)
                alpha = 1f - (dragProgress * 0.28f)
            }
            .clip(RoundedCornerShape(topStart = sheetCornerDp, topEnd = sheetCornerDp))
            .background(
                Brush.verticalGradient(
                    0.0f to topColor,
                    0.55f to baseBg,
                    1.0f to Color(0xFF0C0E16)
                )
            )
            .pointerInput(showLyricsView) {
                if (!showLyricsView) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            dragScope.launch {
                                if (dragOffsetY.value >= dismissThresholdPx) {
                                    dragOffsetY.animateTo(
                                        targetValue = size.height.toFloat().coerceAtLeast(900f),
                                        animationSpec = tween(220)
                                    )
                                    onDismiss()
                                } else {
                                    dragOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            dragScope.launch {
                                dragOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                            }
                        },
                        onVerticalDrag = { _, dragAmount ->
                            val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                            dragScope.launch { dragOffsetY.snapTo(next) }
                        }
                    )
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLandscapeVinyl = forceLandscapeVinyl || (maxWidth > maxHeight && maxWidth >= 560.dp)

            if (isLandscapeVinyl) {
                HorizontalVinylTurntablePlayer(
                    track = track,
                    playerState = playerState,
                    positionMsFlow = positionMsFlow,
                    lyrics = lyrics,
                    isFavorite = isFavorite,
                    accent = accent,
                    secondaryAccent = secondaryAccent,
                    onExitLandscape = {
                        if (forceLandscapeVinyl) onSetForceLandscapeVinyl(false) else onDismiss()
                    },
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onSkipPrevious = onSkipPrevious,
                    onSeekTo = onSeekTo,
                    onToggleFavorite = { onToggleFavorite(track.id) },
                    onOpenMv = {
                        onSetForceLandscapeVinyl(false)
                        onOpenVideos()
                    },
                    onStop = onStopPlayback
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Clean calm top bar (NO WAV/PCM square badge!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("now_playing_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = strings.back,
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        if (canCrossfade) {
                            IconButton(
                                onClick = onTriggerManualCrossfade,
                                modifier = Modifier.testTag("np_manual_crossfade_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CompareArrows,
                                    contentDescription = strings.crossfadeTriggerNow,
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { onSetForceLandscapeVinyl(true) },
                            modifier = Modifier.testTag("np_vinyl_pill")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ScreenRotation,
                                contentDescription = strings.landscapeMode,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Center Area: Smooth toggle between Swipeable Song Carousel and Lyrics view
                    AnimatedContent(
                        targetState = showLyricsView,
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(160)) },
                        label = "np_center_switch",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) { lyricsMode ->
                        if (lyricsMode) {
                            SyncedLyricsPane(
                                track = track,
                                lyrics = lyrics,
                                lyricsSource = lyricsSource,
                                isSynchronized = isLyricsSynced,
                                positionMsFlow = positionMsFlow,
                                abRepeat = abRepeat,
                                accent = accent,
                                onSeekTo = onSeekTo,
                                onLoopLine = { start, end -> onSetAbRange(start, end) },
                                onClearAb = onClearAbRepeat,
                                onImportLrc = { lrcPicker.launch(arrayOf("*/*")) },
                                onOpenStudio = { showLrcStudio = true },
                                onSearchOnline = onOpenOnlineLyricsSearch,
                                lyricsOffsetMs = lyricsOffsetMs,
                                onAdjustLyricsOffset = onAdjustLyricsOffset,
                                onResetLyricsOffset = onResetLyricsOffset,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 22.dp)
                            )
                        } else {
                            SwipeableSongPlayerBody(
                                queue = queue,
                                currentTrack = track,
                                playerState = playerState,
                                positionMsFlow = positionMsFlow,
                                abRepeat = abRepeat,
                                isFavorite = isFavorite,
                                visualizerEnabled = visualizerEnabled,
                                accent = accent,
                                onSelectQueueIndex = onSelectQueueIndex,
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onOpenMore = { onOpenTrackOptions(track) },
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious,
                                onSeekTo = onSeekTo,
                                onToggleShuffle = onToggleShuffle,
                                onCycleRepeat = onCycleRepeat,
                                onMarkAbRepeat = onMarkAbRepeat,
                                onClearAbRepeat = onClearAbRepeat,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Bottom 3-Item Bar matching Lark Player video: Left = EQ | Center = Lyrics/Music pill | Right = Queue
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = onOpenEqualizer,
                            modifier = Modifier.testTag("np_eq_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = strings.equalizer,
                                tint = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (showLyricsView) accent.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(
                                1.dp,
                                if (showLyricsView) accent else Color.White.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier
                                .clickable { showLyricsView = !showLyricsView }
                                .testTag("np_center_lyrics_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (showLyricsView) Icons.Rounded.MusicNote else Icons.Rounded.Lyrics,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (showLyricsView) strings.nowPlaying else strings.lyricsTab,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }

                        IconButton(
                            onClick = onOpenQueue,
                            modifier = Modifier.testTag("np_queue_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = strings.queueTab,
                                tint = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLrcStudio) {
        LrcStudioDialogHost(
            trackTitle = track.title,
            initialLrc = rawLrc,
            positionMsFlow = positionMsFlow,
            isPlaying = playerState.isPlaying,
            onTogglePlayPause = onTogglePlayPause,
            onSeekTo = onSeekTo,
            onSave = { content ->
                onSaveLyrics(track.id, content)
                showLrcStudio = false
            },
            onExported = onShowMessage,
            onDismiss = { showLrcStudio = false }
        )
    }
}

@Composable
private fun SwipeableSongPlayerBody(
    queue: List<Track>,
    currentTrack: Track,
    playerState: PlayerUiState,
    positionMsFlow: StateFlow<Long>,
    abRepeat: AbRepeatState,
    isFavorite: Boolean,
    visualizerEnabled: Boolean,
    accent: Color,
    onSelectQueueIndex: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenMore: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onMarkAbRepeat: (Long) -> Unit,
    onClearAbRepeat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current

    val activeIndex = remember(queue, currentTrack.id) {
        queue.indexOfFirst { it.id == currentTrack.id }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = activeIndex, pageCount = { queue.size.coerceAtLeast(1) })
    var lastProgrammaticTarget by remember { mutableStateOf<Int?>(null) }

    // Keep pager aligned cleanly — instant jump when skipping > 1 track (e.g. Shuffle!) to eliminate lag
    LaunchedEffect(activeIndex, queue.size) {
        if (activeIndex in 0 until pagerState.pageCount && pagerState.currentPage != activeIndex) {
            lastProgrammaticTarget = activeIndex
            val delta = (pagerState.currentPage - activeIndex).absoluteValue
            if (delta > 1) {
                pagerState.scrollToPage(activeIndex)
            } else {
                pagerState.animateScrollToPage(activeIndex)
            }
            lastProgrammaticTarget = null
        }
    }

    // When user finishes swiping sideways to a new song page, play that song immediately (ignore programmatic jumps)
    LaunchedEffect(pagerState, queue) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                if (lastProgrammaticTarget == null && !pagerState.isScrollInProgress &&
                    settled != activeIndex && settled in queue.indices
                ) {
                    onSelectQueueIndex(settled)
                }
            }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        // Swipeable Song Artwork + Title Carousel (matches Screenrecording_20261223_202121_d6bc21c0.mp4!)
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 28.dp),
            pageSpacing = 14.dp,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("np_song_pager")
        ) { page ->
            val pageTrack = queue.getOrNull(page) ?: currentTrack
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
            val scale = 0.88f + (1f - pageOffset.coerceIn(0f, 1f)) * 0.12f
            val alpha = 0.52f + (1f - pageOffset.coerceIn(0f, 1f)) * 0.48f
            val isCurrentPage = pageTrack.id == currentTrack.id
            val pageAccent = Color(pageTrack.primaryGlowHex)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (visualizerEnabled && isCurrentPage && playerState.isPlaying) {
                        val pulse = rememberInfiniteTransition(label = "viz_halo")
                        val haloAlpha by pulse.animateFloat(
                            initialValue = 0.25f,
                            targetValue = 0.85f,
                            animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing), RepeatMode.Reverse),
                            label = "viz_alpha"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(3.dp, pageAccent.copy(alpha = haloAlpha), RoundedCornerShape(24.dp))
                        )
                    }
                    TrackArtwork(
                        artworkRes = pageTrack.artworkRes,
                        artworkUri = pageTrack.artworkUri,
                        fallbackColor = pageAccent,
                        contentDescription = pageTrack.localizedTitle(language),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (visualizerEnabled && isCurrentPage && playerState.isPlaying) 4.dp else 0.dp),
                        cornerRadius = 22.dp,
                        decodeSizePx = 512
                    )
                    if (visualizerEnabled && isCurrentPage) {
                        LightweightVisualizerBar(
                            isPlaying = playerState.isPlaying,
                            accent = pageAccent,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Title + Artist (left) and Heart + More (right) travel smoothly WITH each song card!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pageTrack.localizedTitle(language),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = pageTrack.localizedArtist(language),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("np_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (isFavorite && isCurrentPage) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = strings.favorites,
                            tint = if (isFavorite && isCurrentPage) CrimsonRose else Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenMore,
                        modifier = Modifier.testTag("now_playing_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = strings.options,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }

        // Isolated Animated Wave + Seek Scrubber + Time Row
        Box(modifier = Modifier.padding(horizontal = 24.dp)) {
            IsolatedSeekSection(
                positionMsFlow = positionMsFlow,
                durationMs = playerState.durationMs,
                isPlaying = playerState.isPlaying,
                accentColor = accent,
                abRepeat = abRepeat,
                shuffleEnabled = playerState.shuffleEnabled,
                repeatMode = playerState.repeatMode,
                onSeekTo = onSeekTo,
                onMarkAbRepeat = onMarkAbRepeat,
                onClearAbRepeat = onClearAbRepeat
            )
        }

        // Centered Transport Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleShuffle,
                modifier = Modifier.testTag("np_shuffle_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = strings.shuffleAll,
                    tint = if (playerState.shuffleEnabled) ElectricTeal else SoftSilver.copy(alpha = 0.65f),
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(
                onClick = onSkipPrevious,
                modifier = Modifier.size(56.dp).testTag("np_prev_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }

            Surface(
                shape = CircleShape,
                color = Color.White,
                modifier = Modifier
                    .size(72.dp)
                    .clickable(onClick = onTogglePlayPause)
                    .testTag("np_play_pause_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                        tint = Color(0xFF141724),
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            IconButton(
                onClick = onSkipNext,
                modifier = Modifier.size(56.dp).testTag("np_next_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }

            IconButton(
                onClick = onCycleRepeat,
                modifier = Modifier.testTag("np_repeat_button")
            ) {
                Icon(
                    imageVector = if (playerState.repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    tint = if (playerState.repeatMode != RepeatModeState.OFF) ElectricTeal else SoftSilver.copy(alpha = 0.65f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun LrcStudioDialogHost(
    trackTitle: String,
    initialLrc: String,
    positionMsFlow: StateFlow<Long>,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSave: (String) -> Unit,
    onExported: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val pos by positionMsFlow.collectAsStateWithLifecycle()
    LrcStudioDialog(
        trackTitle = trackTitle,
        initialLrc = initialLrc,
        currentPositionMs = pos,
        isPlaying = isPlaying,
        onTogglePlayPause = onTogglePlayPause,
        onSeekTo = onSeekTo,
        onSave = onSave,
        onExported = onExported,
        onDismiss = onDismiss
    )
}

@Composable
private fun IsolatedSeekSection(
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    isPlaying: Boolean,
    accentColor: Color,
    abRepeat: AbRepeatState,
    shuffleEnabled: Boolean,
    repeatMode: RepeatModeState,
    onSeekTo: (Long) -> Unit,
    onMarkAbRepeat: (Long) -> Unit,
    onClearAbRepeat: () -> Unit
) {
    val strings = LocalAppStrings.current
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }

    val duration = durationMs.coerceAtLeast(1L)
    val sliderPos = if (isScrubbing) scrubValue else (positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val shownMs = if (isScrubbing) (scrubValue * duration).toLong() else positionMs

    Column(modifier = Modifier.fillMaxWidth()) {
        // Translucent Gaussian-windowed animated liquid wave right above the progress timeline!
        LiquidTimelineWave(
            progress = sliderPos,
            isPlaying = isPlaying,
            accentColor = accentColor,
            onScrub = { frac ->
                isScrubbing = true
                scrubValue = frac
            },
            onScrubEnd = { frac ->
                onSeekTo((frac * duration).toLong())
                isScrubbing = false
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .testTag("np_seek_slider")
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = TimeFormat.formatDuration(shownMs),
                style = MaterialTheme.typography.labelMedium,
                color = SoftSilver
            )

            Surface(
                shape = RoundedCornerShape(50),
                color = if (abRepeat.startMs != null) SuccessGreen.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .clickable {
                        if (abRepeat.isActive) onClearAbRepeat()
                        else onMarkAbRepeat(positionMs)
                    }
                    .testTag("np_ab_pill")
            ) {
                val label = when {
                    abRepeat.isActive -> "A-B ${TimeFormat.formatDuration(abRepeat.startMs ?: 0L)}-${TimeFormat.formatDuration(abRepeat.endMs ?: 0L)}"
                    abRepeat.startMs != null -> strings.abSetB
                    else -> when (repeatMode) {
                        RepeatModeState.OFF -> if (shuffleEnabled) strings.shuffleAll else strings.abRepeat
                        RepeatModeState.ALL -> strings.playbackModeLoopAll
                        RepeatModeState.ONE -> strings.playbackModeLoopOne
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (abRepeat.startMs != null) SuccessGreen else SoftSilver,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Text(
                text = TimeFormat.formatDuration(duration),
                style = MaterialTheme.typography.labelMedium,
                color = SoftSilver
            )
        }
    }
}

/**
 * Multi-layered translucent Gaussian-windowed flowing sine wave directly above the timeline bar
 * (inspired by IMG_20261224_230208_83cfa4e3.jpg). Uses pre-allocated Path objects and stops
 * animating completely when paused to stay butter-smooth at 60/120fps.
 */
@Composable
private fun LiquidTimelineWave(
    progress: Float,
    isPlaying: Boolean,
    accentColor: Color,
    onScrub: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val phase = if (isPlaying) {
        val inf = rememberInfiniteTransition(label = "liquid_wave")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
            label = "lw_phase"
        ).value
    } else {
        0.85f
    }
    val ampFactor by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.0f,
        animationSpec = tween(320),
        label = "lw_amp"
    )
    val path1 = remember { Path() }
    val path2 = remember { Path() }
    val path3 = remember { Path() }
    var lastDragFrac by remember { mutableFloatStateOf(progress) }

    val waveBrush1 = remember(accentColor) {
        Brush.verticalGradient(
            0f to accentColor.copy(alpha = 0.62f),
            1f to accentColor.copy(alpha = 0.18f)
        )
    }
    val waveBrush2 = remember(accentColor) {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.42f),
            1f to accentColor.copy(alpha = 0.22f)
        )
    }

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    lastDragFrac = frac
                    onScrubEnd(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        lastDragFrac = frac
                        onScrub(frac)
                    },
                    onDragEnd = { onScrubEnd(lastDragFrac) },
                    onDragCancel = { onScrubEnd(lastDragFrac) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        lastDragFrac = frac
                        onScrub(frac)
                    }
                )
            }
    ) {
        val w = size.width
        val h = size.height
        val barHeight = 4.dp.toPx()
        val baselineY = h - barHeight - 2.dp.toPx()
        val maxWaveH = (baselineY - 4.dp.toPx()).coerceAtLeast(16f)
        val steps = 36
        val dx = w / steps
        val playX = (w * progress.coerceIn(0f, 1f))

        // Only draw flowing liquid waves while playing or smoothly settling down to a straight line
        if (ampFactor > 0.005f) {
            fun buildWave(target: Path, freq: Float, speedMul: Float, phaseShift: Float, ampMul: Float) {
                target.reset()
                target.moveTo(0f, baselineY)
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val centered = (t - 0.5f) * 2f
                    val env = kotlin.math.exp((-centered * centered * 3.1f).toDouble()).toFloat()
                    val s = kotlin.math.sin((t * Math.PI * freq + phase * speedMul + phaseShift).toDouble()).toFloat()
                    val s2 = kotlin.math.cos((t * Math.PI * (freq * 0.55f) - phase * 0.7f).toDouble()).toFloat()
                    val norm = ((s * 0.65f + s2 * 0.35f) * 0.5f + 0.5f).coerceIn(0f, 1f)
                    val y = baselineY - (maxWaveH * ampMul * ampFactor * env * (0.18f + 0.82f * norm))
                    target.lineTo(i * dx, y)
                }
                target.lineTo(w, baselineY)
                target.close()
            }

            buildWave(path1, freq = 5.2f, speedMul = 1.0f, phaseShift = 0f, ampMul = 0.92f)
            buildWave(path2, freq = 6.8f, speedMul = -1.0f, phaseShift = 1.4f, ampMul = 0.68f)
            buildWave(path3, freq = 8.4f, speedMul = 2.0f, phaseShift = 2.9f, ampMul = 0.48f)

            // Unplayed soft translucent wave silhouette
            drawPath(path1, color = Color.White.copy(alpha = 0.14f * ampFactor))
            drawPath(path2, color = accentColor.copy(alpha = 0.18f * ampFactor))
            drawPath(path3, color = Color.White.copy(alpha = 0.10f * ampFactor))

            // Played vibrant glowing wave slice
            if (playX > 1f) {
                clipRect(left = 0f, top = 0f, right = playX, bottom = baselineY) {
                    drawPath(path1, brush = waveBrush1, alpha = ampFactor)
                    drawPath(path2, brush = waveBrush2, alpha = ampFactor)
                    drawPath(path3, color = accentColor.copy(alpha = 0.50f * ampFactor))
                }
            }
        }

        // Crisp progress timeline bar right underneath the wave
        val barCenterY = h - barHeight / 2f
        drawLine(
            color = Color.White.copy(alpha = 0.24f),
            start = Offset(0f, barCenterY),
            end = Offset(w, barCenterY),
            strokeWidth = barHeight,
            cap = StrokeCap.Round
        )
        if (playX > 0f) {
            drawLine(
                color = accentColor,
                start = Offset(0f, barCenterY),
                end = Offset(playX, barCenterY),
                strokeWidth = barHeight,
                cap = StrokeCap.Round
            )
        }
        drawCircle(
            color = Color.White,
            radius = 5.5.dp.toPx(),
            center = Offset(playX.coerceIn(4f, w - 4f), barCenterY)
        )
    }
}

@Composable
private fun LightweightVisualizerBar(
    isPlaying: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "viz_bars")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "viz_phase"
    )
    Row(
        modifier = modifier.height(26.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom
    ) {
        repeat(16) { idx ->
            val wave = if (isPlaying) {
                val offset = (phase * 6.283f) + idx * 0.65f
                0.22f + 0.78f * kotlin.math.abs(kotlin.math.sin(offset))
            } else 0.16f
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((wave * 24f).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent.copy(alpha = 0.85f))
            )
        }
    }
}

@Composable
private fun SyncedLyricsPane(
    track: Track,
    lyrics: List<LyricLine>,
    lyricsSource: LyricsSource,
    isSynchronized: Boolean,
    positionMsFlow: StateFlow<Long>,
    abRepeat: AbRepeatState,
    accent: Color,
    onSeekTo: (Long) -> Unit,
    onLoopLine: (Long, Long) -> Unit,
    onClearAb: () -> Unit,
    onImportLrc: () -> Unit,
    onOpenStudio: () -> Unit,
    onSearchOnline: () -> Unit,
    lyricsOffsetMs: Long = 0L,
    onAdjustLyricsOffset: (Long) -> Unit = {},
    onResetLyricsOffset: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val activeIdx = remember(lyrics, positionMs, lyricsOffsetMs, isSynchronized) {
        if (isSynchronized) LrcParser.activeLineIndex(lyrics, positionMs + lyricsOffsetMs) else -1
    }

    var userScrolling by remember(track.id) { mutableStateOf(false) }

    LaunchedEffect(listState, track.id, isSynchronized) {
        if (!isSynchronized) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling) {
                    userScrolling = true
                }
            }
    }

    LaunchedEffect(activeIdx, userScrolling, isSynchronized) {
        if (isSynchronized && !userScrolling && activeIdx >= 0 && lyrics.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(index = (activeIdx - 2).coerceAtLeast(0)) }
        }
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.localizedTitle(language),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = track.localizedArtist(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (lyricsSource != LyricsSource.NONE && lyrics.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier.testTag("lyrics_source_badge")
                        ) {
                            Text(
                                text = lyricsSource.badgeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
            if (abRepeat.isActive) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SuccessGreen.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, SuccessGreen),
                    modifier = Modifier.clickable(onClick = onClearAb)
                ) {
                    Text(
                        text = strings.abClear,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.clickable(onClick = onImportLrc).testTag("import_lrc_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = ElectricTeal, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(strings.importLrc, style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = accent.copy(alpha = 0.25f),
                border = BorderStroke(1.dp, accent),
                modifier = Modifier.clickable(onClick = onOpenStudio).testTag("edit_lyrics_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(strings.editLyrics, style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }

        // Inline ±0.1s Lyrics Sync Offset Toolbar (saved per song)
        if (isSynchronized && lyrics.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.08f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (lyricsOffsetMs != 0L) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { onAdjustLyricsOffset(-LyricsSyncOffset.STEP_MS) },
                        modifier = Modifier.testTag("lyrics_offset_minus")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "-0.1s",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = lyricsOffsetMs != 0L) { onResetLyricsOffset() }
                            .testTag("lyrics_offset_reset")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = strings.lyricsOffsetResetHint,
                            tint = if (lyricsOffsetMs != 0L) accent else SoftSilver,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${strings.lyricsOffsetLabel} ${LyricsSyncOffset.formatLabel(lyricsOffsetMs)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (lyricsOffsetMs != 0L) Color.White else SoftSilver
                        )
                    }
                    IconButton(
                        onClick = { onAdjustLyricsOffset(LyricsSyncOffset.STEP_MS) },
                        modifier = Modifier.testTag("lyrics_offset_plus")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "+0.1s",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (lyrics.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Lyrics,
                        title = strings.noLyricsTitle,
                        subtitle = strings.noLyricsSubtitle,
                        actionLabel = strings.editLyrics,
                        onAction = onOpenStudio
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = onSearchOnline,
                        modifier = Modifier.testTag("empty_lyrics_search_online_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = ElectricTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.searchLyricsOnline,
                            color = ElectricTeal,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(lyrics, key = { idx, line -> "${idx}_${line.timeMs}" }) { idx, line ->
                        val isCurrent = isSynchronized && idx == activeIdx
                        val nextTime = lyrics.getOrNull(idx + 1)?.timeMs ?: (line.timeMs + 5_000L)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .let { base ->
                                    if (isSynchronized) base.clickable {
                                        userScrolling = false
                                        onSeekTo(line.timeMs)
                                    } else base
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = line.text,
                                style = when {
                                    isCurrent -> MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                                    !isSynchronized -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)
                                    else -> MaterialTheme.typography.titleLarge
                                },
                                color = when {
                                    isCurrent -> Color.White
                                    !isSynchronized -> Color.White.copy(alpha = 0.88f)
                                    else -> Color.White.copy(alpha = 0.42f)
                                },
                                textAlign = TextAlign.Start,
                                modifier = Modifier.weight(1f)
                            )
                            if (isCurrent) {
                                Surface(
                                    shape = CircleShape,
                                    color = accent.copy(alpha = 0.25f),
                                    modifier = Modifier
                                        .clickable { onLoopLine(line.timeMs, nextTime) }
                                        .padding(start = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Repeat,
                                        contentDescription = strings.abRepeat,
                                        tint = Color.White,
                                        modifier = Modifier.padding(8.dp).size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (isSynchronized && userScrolling && activeIdx >= 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                            .clickable {
                                userScrolling = false
                                coroutineScope.launch {
                                    runCatching {
                                        listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                                    }
                                }
                            }
                            .testTag("lyrics_resume_sync_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.lyricsResumeSync,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalVinylTurntablePlayer(
    track: Track,
    playerState: PlayerUiState,
    positionMsFlow: StateFlow<Long>,
    lyrics: List<LyricLine>,
    isFavorite: Boolean,
    accent: Color,
    secondaryAccent: Color,
    onExitLandscape: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenMv: () -> Unit,
    onStop: () -> Unit
) {
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val activeIdx = remember(lyrics, positionMs) {
        LrcParser.activeLineIndex(lyrics, positionMs)
    }

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && lyrics.isNotEmpty()) {
            runCatching { listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0)) }
        }
    }

    val infinite = rememberInfiniteTransition(label = "vinyl_spin")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
        label = "disc_angle"
    )
    val armAngle by animateFloatAsState(
        targetValue = if (playerState.isPlaying) 0f else -24f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "tonearm_angle"
    )

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.40f),
                        secondaryAccent.copy(alpha = 0.28f),
                        Color(0xFF141724)
                    )
                )
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight(0.92f)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate(if (playerState.isPlaying) spinAngle else 0f)
                ) {
                    val r = size.minDimension / 2f
                    if (r <= 0f || !r.isFinite()) return@Canvas
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF3E3572), Color(0xFF1B1633), Color(0xFF2B2452)),
                            center = center,
                            radius = r.coerceAtLeast(1f)
                        ),
                        radius = r,
                        center = center
                    )
                    for (step in listOf(0.88f, 0.78f, 0.68f, 0.58f)) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.14f),
                            radius = r * step,
                            center = center,
                            style = Stroke(width = 2.5f)
                        )
                    }
                    drawArc(
                        color = Color.White.copy(alpha = 0.18f),
                        startAngle = -35f,
                        sweepAngle = 70f,
                        useCenter = false,
                        style = Stroke(width = 16f, cap = StrokeCap.Round)
                    )
                }

                TrackArtwork(
                    artworkRes = track.artworkRes,
                    artworkUri = track.artworkUri,
                    fallbackColor = accent,
                    contentDescription = track.localizedTitle(language),
                    modifier = Modifier
                        .fillMaxSize(0.56f)
                        .clip(CircleShape)
                        .rotate(if (playerState.isPlaying) spinAngle else 0f),
                    cornerRadius = 180.dp
                )

                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.85f))
                )

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate(armAngle)
                ) {
                    val pivot = Offset(size.width * 0.86f, size.height * 0.12f)
                    val elbow = Offset(size.width * 0.84f, size.height * 0.44f)
                    val tip = Offset(size.width * 0.72f, size.height * 0.62f)
                    drawLine(Color.White, pivot, elbow, strokeWidth = 10f, cap = StrokeCap.Round)
                    drawLine(Color.White, elbow, tip, strokeWidth = 8f, cap = StrokeCap.Round)
                    drawCircle(Color.White, radius = 14f, center = pivot)
                }
            }

            IconButton(
                onClick = onExitLandscape,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .testTag("vinyl_exit_button")
            ) {
                Icon(Icons.Rounded.ScreenRotation, contentDescription = strings.back, tint = Color.White)
            }
        }

        Spacer(modifier = Modifier.width(20.dp))

        Column(
            modifier = Modifier
                .weight(1.1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.localizedTitle(language),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.localizedArtist(language),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.76f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onStop) {
                    Icon(Icons.Rounded.Stop, contentDescription = strings.stop, tint = Color.White.copy(alpha = 0.85f))
                }
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (lyrics.isEmpty()) {
                    item {
                        Text(
                            text = strings.noLyricsTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    }
                } else {
                    itemsIndexed(lyrics, key = { idx, line -> "v_${idx}_${line.timeMs}" }) { idx, line ->
                        val isCurrent = idx == activeIdx
                        Text(
                            text = line.text,
                            style = if (isCurrent) {
                                MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            } else {
                                MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp)
                            },
                            color = if (isCurrent) Color.White else Color.White.copy(alpha = 0.42f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSeekTo(line.timeMs) }
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = strings.favorites,
                        tint = if (isFavorite) CrimsonRose else Color.White
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.75f)),
                    modifier = Modifier.clickable(onClick = onOpenMv)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = "MV", tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("MV", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onSkipPrevious) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(32.dp))
                }
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.22f),
                    modifier = Modifier
                        .size(52.dp)
                        .clickable(onClick = onTogglePlayPause)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                IconButton(onClick = onSkipNext) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(32.dp))
                }
            }
        }
    }
}
