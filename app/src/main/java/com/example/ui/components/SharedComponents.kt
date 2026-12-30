package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.data.model.CustomBgStyle
import com.example.data.model.LibraryDensity
import com.example.data.model.PlaylistSummary
import com.example.data.model.Track
import com.example.data.util.TimeFormat
import com.example.ui.theme.CrimsonRose
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ElectricTeal
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurWave
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Lightweight GPU-friendly tinted background (replaces heavy per-frame radial Canvas redraws
 * to keep scrolling locked at 60/120fps on all devices!). Supports custom gallery theme photos.
 */
@Composable
fun AmbientAuraBackground(
    primaryColor: Color,
    secondaryColor: Color,
    intensity: Float,
    modifier: Modifier = Modifier,
    forceDark: Boolean = false,
    customBgUri: String? = null,
    customBgOpacity: Float = 0.60f,
    customBgStyle: CustomBgStyle = CustomBgStyle.WALLPAPER,
    content: @Composable () -> Unit
) {
    val palette = SurWave.colors
    val isDark = forceDark || palette.isDark
    val baseColor = if (forceDark) Color(0xFF0E090E) else palette.background
    val orbScale = intensity.coerceIn(0.15f, 1f)
    val orb1Color = primaryColor.copy(alpha = (if (isDark) 0.42f else 0.20f) * orbScale)
    val orb2Color = secondaryColor.copy(alpha = (if (isDark) 0.24f else 0.14f) * orbScale)
    val specularOrb = if (isDark) Color.White.copy(alpha = 0.08f * orbScale) else Color.White.copy(alpha = 0.55f)

    val orb3Color = primaryColor.copy(alpha = (if (isDark) 0.28f else 0.11f) * orbScale)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
            .drawWithCache {
                if (size.width <= 0f || size.height <= 0f || !size.maxDimension.isFinite()) {
                    return@drawWithCache onDrawBehind {}
                }
                val c1 = Offset(size.width * 0.18f, size.height * 0.12f)
                val r1 = (size.maxDimension * 0.62f).coerceAtLeast(1f)
                val b1 = Brush.radialGradient(
                    colors = listOf(orb1Color, Color.Transparent),
                    center = c1,
                    radius = r1
                )
                val c2 = Offset(size.width * 0.88f, size.height * 0.46f)
                val r2 = (size.maxDimension * 0.55f).coerceAtLeast(1f)
                val b2 = Brush.radialGradient(
                    colors = listOf(orb2Color, Color.Transparent),
                    center = c2,
                    radius = r2
                )
                val c3 = Offset(size.width * 0.35f, size.height * 0.90f)
                val r3 = (size.maxDimension * 0.58f).coerceAtLeast(1f)
                val b3 = Brush.radialGradient(
                    colors = listOf(orb3Color, Color.Transparent),
                    center = c3,
                    radius = r3
                )
                val c4 = Offset(size.width * 0.72f, size.height * 0.22f)
                val r4 = (size.minDimension * 0.65f).coerceAtLeast(1f)
                val b4 = Brush.radialGradient(
                    colors = listOf(specularOrb, Color.Transparent),
                    center = c4,
                    radius = r4
                )
                onDrawBehind {
                    drawCircle(brush = b1, radius = r1, center = c1)
                    drawCircle(brush = b2, radius = r2, center = c2)
                    drawCircle(brush = b3, radius = r3, center = c3)
                    drawCircle(brush = b4, radius = r4, center = c4)
                }
            }
    ) {
        if (!customBgUri.isNullOrBlank() && !forceDark) {
            val context = LocalContext.current
            val imgAlpha = customBgOpacity.coerceIn(0f, 1f)
            val request = remember(customBgUri) {
                ImageRequest.Builder(context)
                    .data(customBgUri)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .crossfade(false)
                    .build()
            }
            if (customBgStyle == CustomBgStyle.SPOTLIGHT) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            alpha = imgAlpha
                        }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0.0f to Color.Transparent,
                                    0.38f to Color.Black.copy(alpha = 0.40f),
                                    1.0f to Color.Black
                                ),
                                blendMode = BlendMode.DstIn
                            )
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.0f to Color.Black,
                                    0.55f to Color.Black.copy(alpha = 0.72f),
                                    1.0f to Color.Transparent
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                ) {
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = imgAlpha,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        content()
    }
}

private fun Color.compositeOverFallback(background: Color): Color {
    val a = this.alpha
    return Color(
        red = this.red * a + background.red * (1f - a),
        green = this.green * a + background.green * (1f - a),
        blue = this.blue * a + background.blue * (1f - a),
        alpha = 1f
    )
}

@Composable
fun GlassSurfaceBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    containerColor: Color = SurWave.colors.glassSurface,
    borderColor: Color = SurWave.colors.glassBorder,
    content: @Composable () -> Unit
) {
    val palette = SurWave.colors
    val crystalBorder = remember(palette.glassBorderBright, palette.glassBorderFade, borderColor) {
        Brush.linearGradient(
            colors = listOf(
                palette.glassBorderBright,
                borderColor.copy(alpha = (borderColor.alpha * 0.7f).coerceIn(0.04f, 0.4f)),
                palette.glassBorderFade,
                palette.glassBorderBright.copy(alpha = palette.glassBorderBright.alpha * 0.65f)
            )
        )
    }
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, crystalBorder),
        tonalElevation = 0.dp
    ) {
        content()
    }
}

/**
 * Fast cached artwork renderer using Coil AsyncImage (avoids SubcomposeAsyncImage overhead during scroll).
 */
@Composable
fun TrackArtwork(
    @DrawableRes artworkRes: Int?,
    artworkUri: String?,
    fallbackColor: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    decodeSizePx: Int = 192
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val context = LocalContext.current

    when {
        artworkRes != null -> {
            Image(
                painter = painterResource(id = artworkRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .clip(shape)
                    .background(fallbackColor.copy(alpha = 0.22f))
            )
        }
        !artworkUri.isNullOrBlank() -> {
            val request = remember(artworkUri, decodeSizePx) {
                ImageRequest.Builder(context)
                    .data(artworkUri)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .allowRgb565(true)
                    .size(decodeSizePx)
                    .crossfade(false)
                    .build()
            }
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            listOf(fallbackColor.copy(alpha = 0.42f), Color(0xFF1F2230))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(22.dp)
                )
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        else -> {
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            listOf(fallbackColor.copy(alpha = 0.72f), Color(0xFF1B1E2B))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = contentDescription,
                    tint = Color.White.copy(alpha = 0.86f),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun PlayingWaveBars(
    isPlaying: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val heights: List<Float> = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "wave_bars")
        val bar1 by transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
            label = "b1"
        )
        val bar2 by transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
            label = "b2"
        )
        val bar3 by transition.animateFloat(
            initialValue = 0.4f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
            label = "b3"
        )
        listOf(bar1, bar2, bar3)
    } else {
        listOf(0.35f, 0.6f, 0.4f)
    }

    Row(
        modifier = modifier.height(18.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(16.dp)
                    .graphicsLayer {
                        scaleY = fraction.coerceIn(0.15f, 1f)
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .clip(RoundedCornerShape(2.dp))
                    .background(tint)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackListRow(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    density: LibraryDensity = LibraryDensity.MEDIUM,
    hasLyrics: Boolean = track.hasBuiltInLyrics,
    isMultiSelectMode: Boolean = false,
    isSelected: Boolean = false,
    showActions: Boolean = true,
    onLongClick: (() -> Unit)? = null
) {
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val palette = SurWave.colors

    val artSize = when (density) {
        LibraryDensity.SMALL -> 44.dp
        LibraryDensity.MEDIUM -> 52.dp
        LibraryDensity.BIG -> 60.dp
    }
    val vertPad = when (density) {
        LibraryDensity.SMALL -> 5.dp
        LibraryDensity.MEDIUM -> 8.dp
        LibraryDensity.BIG -> 11.dp
    }

    val titleColor = when {
        isSelected -> SuccessGreen
        isActive -> palette.accentText
        else -> palette.textPrimary
    }
    val bgColor = when {
        isSelected -> SuccessGreen.copy(alpha = if (palette.isDark) 0.16f else 0.12f)
        isActive -> palette.accent.copy(alpha = if (palette.isDark) 0.12f else 0.08f)
        else -> Color.Transparent
    }
    val rowShape = TrackRowShape
    val badgeShape = LyricsBadgeShape
    val artCorner = if (density == LibraryDensity.SMALL) 9.dp else 12.dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(bgColor)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 10.dp, end = if (showActions || isMultiSelectMode) 2.dp else 12.dp, top = vertPad, bottom = vertPad)
            .testTag("track_row_${track.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(artSize)) {
            TrackArtwork(
                artworkRes = track.artworkRes,
                artworkUri = track.artworkUri,
                fallbackColor = Color(track.primaryGlowHex),
                contentDescription = track.localizedTitle(language),
                modifier = Modifier.fillMaxSize(),
                cornerRadius = artCorner,
                decodeSizePx = 144
            )
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SuccessGreen.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
            } else if (isActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.52f)),
                    contentAlignment = Alignment.Center
                ) {
                    PlayingWaveBars(isPlaying = isPlaying, tint = palette.accent)
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.localizedTitle(language),
                style = if (density == LibraryDensity.SMALL) MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                else MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hasLyrics) {
                    LyricsTagBadge(
                        text = strings.lyricsBadge,
                        isActive = isActive && !isSelected,
                        shape = badgeShape,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("lyrics_badge_${track.id}")
                    )
                }
                Text(
                    text = "${track.localizedArtist(language)} • ${track.formatLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isMultiSelectMode) {
            Box(
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) SuccessGreen else Color.Transparent)
                    .border(2.dp, if (isSelected) SuccessGreen else palette.textMuted, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        } else if (showActions) {
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("fav_button_${track.id}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = strings.favorites,
                    tint = if (isFavorite) CrimsonRose else palette.textMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.testTag("more_button_${track.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = strings.options,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun MiniPlayerBar(
    track: Track,
    queue: List<Track> = listOf(track),
    isPlaying: Boolean,
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    onOpenNowPlaying: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit = {},
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onStopClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    val safeQueue = remember(queue, track) { if (queue.isNotEmpty()) queue else listOf(track) }
    val activeIdx = remember(safeQueue, track.id) {
        safeQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = activeIdx, pageCount = { safeQueue.size })
    var lastProgrammaticTarget by remember { mutableStateOf<Int?>(null) }

    // Keep pager synced cleanly — instant jump when skipping > 1 track (e.g. Shuffle!) to avoid lag
    LaunchedEffect(activeIdx, safeQueue.size) {
        if (activeIdx in 0 until safeQueue.size && pagerState.currentPage != activeIdx) {
            lastProgrammaticTarget = activeIdx
            val delta = kotlin.math.abs(pagerState.currentPage - activeIdx)
            if (delta > 1) {
                pagerState.scrollToPage(activeIdx)
            } else {
                pagerState.animateScrollToPage(activeIdx)
            }
            lastProgrammaticTarget = null
        }
    }
    // Switch track when user swipes horizontally inside the mini player bar (ignore programmatic jumps)
    LaunchedEffect(pagerState, safeQueue) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                if (lastProgrammaticTarget == null && !pagerState.isScrollInProgress &&
                    page in safeQueue.indices && page != activeIdx
                ) {
                    onSelectQueueIndex(page)
                }
            }
    }

    var verticalDragSum by remember { mutableFloatStateOf(0f) }
    val crystalBorder = remember(palette.glassBorderBright, palette.glassBorderFade) {
        Brush.linearGradient(
            colors = listOf(
                palette.glassBorderBright,
                palette.glassBorderFade,
                palette.glassBorderBright.copy(alpha = palette.glassBorderBright.alpha * 0.55f)
            )
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { verticalDragSum = 0f },
                    onDragEnd = {
                        if (verticalDragSum < -48f) {
                            onOpenNowPlaying()
                        }
                        verticalDragSum = 0f
                    },
                    onDragCancel = { verticalDragSum = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        verticalDragSum += dragAmount
                    }
                )
            }
            .clickable(onClick = onOpenNowPlaying)
            .testTag("mini_player_bar"),
        shape = RoundedCornerShape(24.dp),
        color = palette.miniPlayerBg,
        border = BorderStroke(1.dp, crystalBorder),
        tonalElevation = 0.dp
    ) {
        Column {
            // Isolated progress line — ONLY this tiny Box recomposes on playback ticks!
            IsolatedMiniProgressBar(
                positionMsFlow = positionMsFlow,
                durationMs = durationMs,
                accentColor = palette.accent,
                trackColor = palette.divider
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 2.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Swipeable horizontal song carousel right inside the Mini Player!
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f)
                ) { page ->
                    val item = safeQueue.getOrNull(page) ?: track
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 2.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtwork(
                            artworkRes = item.artworkRes,
                            artworkUri = item.artworkUri,
                            fallbackColor = Color(item.primaryGlowHex),
                            contentDescription = item.localizedTitle(language),
                            modifier = Modifier.size(44.dp),
                            cornerRadius = 10.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.localizedTitle(language),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.localizedArtist(language),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.testTag("mini_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.testTag("mini_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                IconButton(
                    onClick = onStopClose,
                    modifier = Modifier.testTag("mini_stop_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.stop,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun IsolatedMiniProgressBar(
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    accentColor: Color,
    trackColor: Color
) {
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .height(2.5.dp)
                .background(accentColor)
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = SurWave.colors
    GlassSurfaceBox(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(30.dp))
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, textAlign = TextAlign.Center)
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(actionLabel, color = palette.onAccent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/**
 * Lark-style More Options Sheet matching the user's reference video (0:30):
 * Top song header + Edit Tag pencil icon, then Playlist, Share, Visualizer toggle,
 * Speed picker, Ringtone, Sleep timer, Equalizer, and Hide!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsSheet(
    track: Track,
    isFavorite: Boolean,
    playlists: List<PlaylistSummary>,
    visualizerEnabled: Boolean = false,
    playbackSpeed: Float = 1.0f,
    removablePlaylistId: Long? = null,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: (PlaylistSummary) -> Unit,
    onCreatePlaylistWithTrack: (String) -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onSetAsRingtone: () -> Unit,
    onEditTags: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit = {},
    onToggleVisualizer: (Boolean) -> Unit = {},
    onSelectSpeed: (Float) -> Unit = {},
    onShare: () -> Unit = {},
    onHideTrack: () -> Unit = {},
    onDeleteTrack: (() -> Unit)? = null,
    onSearchLyricsOnline: (() -> Unit)? = null,
    onOpenBookmarks: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = SurWave.colors
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showSpeedPicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.sheetBg,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // Lark-style mini header with Edit Tags pencil icon on right
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrackArtwork(
                    artworkRes = track.artworkRes,
                    artworkUri = track.artworkUri,
                    fallbackColor = Color(track.primaryGlowHex),
                    contentDescription = track.localizedTitle(language),
                    modifier = Modifier.size(52.dp),
                    cornerRadius = 10.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.localizedTitle(language),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.localizedArtist(language)} • ${track.formatLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        onDismiss()
                        onEditTags()
                    },
                    modifier = Modifier.testTag("options_edit_tags_pencil")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = strings.editTags, tint = palette.textPrimary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            SheetOptionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = strings.addToPlaylist,
                onClick = { showPlaylistPicker = true }
            )
            SheetOptionRow(
                icon = Icons.Rounded.Share,
                label = strings.share,
                onClick = {
                    onDismiss()
                    onShare()
                }
            )
            if (onSearchLyricsOnline != null) {
                SheetOptionRow(
                    icon = Icons.Rounded.Lyrics,
                    label = strings.searchLyricsOnline,
                    onClick = {
                        onDismiss()
                        onSearchLyricsOnline()
                    }
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onToggleVisualizer(!visualizerEnabled) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(14.dp))
                Text(strings.musicVisualizerLabel, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary, modifier = Modifier.weight(1f))
                Switch(
                    checked = visualizerEnabled,
                    onCheckedChange = onToggleVisualizer,
                    colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.accent),
                    modifier = Modifier.testTag("options_visualizer_switch")
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showSpeedPicker = !showSpeedPicker }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Speed, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(14.dp))
                Text(strings.playbackSpeed, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary, modifier = Modifier.weight(1f))
                Text("${playbackSpeed}x", style = MaterialTheme.typography.labelLarge, color = palette.accentText)
            }
            if (showSpeedPicker) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                        val active = kotlin.math.abs(playbackSpeed - sp) < 0.01f
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) palette.accent else palette.glassSurface,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectSpeed(sp) }
                        ) {
                            Text(
                                text = "${sp}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) palette.onAccent else palette.textPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }
            SheetOptionRow(
                icon = Icons.Rounded.NotificationsActive,
                label = strings.setAsRingtone,
                onClick = {
                    onDismiss()
                    onSetAsRingtone()
                }
            )
            SheetOptionRow(
                icon = Icons.Rounded.Bedtime,
                label = strings.sleepTimer,
                onClick = {
                    onDismiss()
                    onOpenSleepTimer()
                }
            )
            if (onOpenBookmarks != null) {
                SheetOptionRow(
                    icon = Icons.Rounded.BookmarkBorder,
                    label = strings.bookmarksTitle,
                    onClick = {
                        onDismiss()
                        onOpenBookmarks()
                    }
                )
            }
            SheetOptionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                label = strings.playNext,
                onClick = {
                    onPlayNext()
                    onDismiss()
                }
            )
            SheetOptionRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = strings.addToQueue,
                onClick = {
                    onAddToQueue()
                    onDismiss()
                }
            )
            SheetOptionRow(
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = strings.favorites,
                iconTint = if (isFavorite) CrimsonRose else palette.textPrimary,
                onClick = {
                    onToggleFavorite()
                    onDismiss()
                }
            )
            SheetOptionRow(
                icon = Icons.Rounded.VisibilityOff,
                label = strings.hideTrack,
                iconTint = palette.textSecondary,
                onClick = {
                    onDismiss()
                    onHideTrack()
                }
            )
            if (removablePlaylistId != null && onRemoveFromPlaylist != null) {
                SheetOptionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = strings.removeFromPlaylist,
                    iconTint = DangerRed,
                    onClick = {
                        onRemoveFromPlaylist()
                        onDismiss()
                    }
                )
            }
            if (!track.isDemo && onDeleteTrack != null) {
                SheetOptionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = strings.deleteAudioLabel,
                    iconTint = DangerRed,
                    onClick = {
                        onDismiss()
                        onDeleteTrack()
                    }
                )
            }
        }
    }

    if (showPlaylistPicker) {
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            containerColor = palette.sheetBg,
            titleContentColor = palette.textPrimary,
            title = { Text(strings.addToPlaylist) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .clickable {
                                showPlaylistPicker = false
                                showCreateDialog = true
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.accent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(strings.newPlaylist, color = palette.textPrimary, style = MaterialTheme.typography.titleSmall)
                    }
                    playlists.forEach { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.glassSurface)
                                .clickable {
                                    onAddToPlaylist(playlist)
                                    showPlaylistPicker = false
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = ElectricTeal)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(playlist.name, color = palette.textPrimary, style = MaterialTheme.typography.titleSmall)
                                Text(strings.songsCount(playlist.trackIds.size), color = palette.textSecondary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistPicker = false }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }

    if (showCreateDialog) {
        PlaylistNameDialog(
            title = strings.newPlaylist,
            confirmLabel = strings.create,
            initialName = "",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                onCreatePlaylistWithTrack(name)
                showCreateDialog = false
                onDismiss()
            }
        )
    }
}

@Composable
private fun SheetOptionRow(
    icon: ImageVector,
    label: String,
    iconTint: Color = SurWave.colors.textPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = SurWave.colors.textPrimary)
    }
}

@Composable
fun PlaylistNameDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = SurWave.colors
    var text by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.sheetBg,
        titleContentColor = palette.textPrimary,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(strings.playlistNameHint, color = palette.textMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.glassBorder,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_name_input")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = palette.textSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                modifier = Modifier.testTag("playlist_confirm_button")
            ) {
                Text(confirmLabel, color = palette.onAccent, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

private val TrackRowShape = RoundedCornerShape(14.dp)
private val LyricsBadgeShape = RoundedCornerShape(5.dp)

@Composable
private fun LyricsTagBadge(
    text: String,
    isActive: Boolean,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier
) {
    val palette = SurWave.colors
    val borderColor = if (isActive) {
        palette.accentText.copy(alpha = 0.65f)
    } else {
        palette.textSecondary.copy(alpha = if (palette.isDark) 0.52f else 0.44f)
    }
    val fillColor = if (isActive) {
        palette.accent.copy(alpha = if (palette.isDark) 0.16f else 0.10f)
    } else {
        palette.textPrimary.copy(alpha = if (palette.isDark) 0.055f else 0.035f)
    }
    val textColor = if (isActive) {
        palette.accentText
    } else {
        palette.textSecondary.copy(alpha = 0.94f)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillColor)
            .border(width = 0.85.dp, color = borderColor, shape = shape)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 8.5.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.45.sp,
            maxLines = 1,
            softWrap = false,
            color = textColor
        )
    }
}
