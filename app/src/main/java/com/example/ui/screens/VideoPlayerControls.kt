package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.VideoAbRepeatState
import com.example.data.model.VideoScaleMode
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.SurWave

/**
 * Screenshot-matched translucent vertical pill slider for Brightness (left) and Volume (right).
 * Supports both direct drag/tap on the pill and live reflection of full-screen swipe gestures.
 */
@Composable
internal fun VideoVerticalPillSlider(
    icon: ImageVector,
    contentDescription: String,
    fraction: Float,
    accent: Color,
    testTag: String,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    showPercent: Boolean = false,
    highlightValue: Boolean = false,
    onDragStart: () -> Unit = {},
    onDragEnd: () -> Unit = {}
) {
    val safeFrac = fraction.coerceIn(0f, 1f)
    val latestOnChange = androidx.compose.runtime.rememberUpdatedState(onFractionChange)
    val latestOnDragStart = androidx.compose.runtime.rememberUpdatedState(onDragStart)
    val latestOnDragEnd = androidx.compose.runtime.rememberUpdatedState(onDragEnd)
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.56f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
        modifier = modifier
            .width(48.dp)
            .height(184.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val pad = 8.dp.toPx()
                            val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                            val f = 1f - ((offset.y - pad) / usable)
                            latestOnDragStart.value()
                            latestOnChange.value(f.coerceIn(0f, 1f))
                            latestOnDragEnd.value()
                        }
                    }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { latestOnDragStart.value() },
                            onDragEnd = { latestOnDragEnd.value() },
                            onDragCancel = { latestOnDragEnd.value() },
                            onVerticalDrag = { change, _ ->
                                change.consume()
                                val pad = 8.dp.toPx()
                                val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                                val f = 1f - ((change.position.y - pad) / usable)
                                latestOnChange.value(f.coerceIn(0f, 1f))
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxHeight().width(24.dp)) {
                    val pad = 8.dp.toPx()
                    val cx = size.width / 2f
                    val trackW = 4.dp.toPx()
                    val topY = pad
                    val bottomY = (size.height - pad).coerceAtLeast(topY + 1f)
                    val trackH = bottomY - topY
                    val thumbY = bottomY - safeFrac * trackH

                    // Inactive track
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.28f),
                        topLeft = Offset(cx - trackW / 2f, topY),
                        size = Size(trackW, trackH),
                        cornerRadius = CornerRadius(trackW / 2f, trackW / 2f)
                    )

                    // Active fill in theme accent color
                    if (safeFrac > 0.004f) {
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(cx - trackW / 2f, thumbY),
                            size = Size(trackW, (bottomY - thumbY).coerceAtLeast(0f)),
                            cornerRadius = CornerRadius(trackW / 2f, trackW / 2f)
                        )
                    }

                    // Crisp thumb ring + white dot matching screenshot
                    drawCircle(
                        color = accent.copy(alpha = 0.35f),
                        radius = 9.dp.toPx(),
                        center = Offset(cx, thumbY)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 6.dp.toPx(),
                        center = Offset(cx, thumbY)
                    )
                }
            }
            if (showPercent) {
                androidx.compose.material3.Text(
                    text = "${(safeFrac * 100f).toInt()}%",
                    color = if (highlightValue) accent else Color.White.copy(alpha = 0.9f),
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = if (highlightValue) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Custom crisp seekbar matching the screenshot with highlighted A-B repeat range & markers.
 */
internal fun fractionToSeekMs(xPx: Float, widthPx: Float, padPx: Float, durationMs: Long): Long {
    val safeDur = durationMs.coerceAtLeast(1L)
    val usable = (widthPx - padPx * 2f).coerceAtLeast(1f)
    val frac = ((xPx - padPx) / usable).coerceIn(0f, 1f)
    return (frac * safeDur).toLong()
}

@Composable
internal fun VideoSeekBarWithAb(
    positionMs: Long,
    durationMs: Long,
    abRepeat: VideoAbRepeatState,
    accent: Color,
    onSeekPreview: (Long) -> Unit,
    onSeekCommit: (Long) -> Unit,
    onSeekCancel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val safeDur = durationMs.coerceAtLeast(1L)
    val frac = (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
    val aFrac = abRepeat.pointAMs?.let { (it.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f) }
    val bFrac = abRepeat.pointBMs?.let { (it.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f) }

    Box(
        modifier = modifier
            .height(34.dp)
            .pointerInput(safeDur) {
                detectTapGestures { offset ->
                    val target = fractionToSeekMs(offset.x, size.width.toFloat(), 8.dp.toPx(), safeDur)
                    onSeekCommit(target)
                }
            }
            .pointerInput(safeDur) {
                var lastDraggedMs = 0L
                var didDrag = false
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        didDrag = true
                        lastDraggedMs = fractionToSeekMs(offset.x, size.width.toFloat(), 8.dp.toPx(), safeDur)
                        onSeekPreview(lastDraggedMs)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        didDrag = true
                        lastDraggedMs = fractionToSeekMs(change.position.x, size.width.toFloat(), 8.dp.toPx(), safeDur)
                        onSeekPreview(lastDraggedMs)
                    },
                    onDragEnd = {
                        if (didDrag) {
                            onSeekCommit(lastDraggedMs)
                        }
                        didDrag = false
                    },
                    onDragCancel = {
                        didDrag = false
                        onSeekCancel()
                    }
                )
            }
            .testTag("video_seek_slider"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(24.dp)) {
            val pad = 8.dp.toPx()
            val cy = size.height / 2f
            val trackH = 3.5.dp.toPx()
            val startX = pad
            val endX = (size.width - pad).coerceAtLeast(startX + 1f)
            val usableW = endX - startX
            val thumbX = startX + frac * usableW

            // Inactive background track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = Offset(startX, cy - trackH / 2f),
                size = Size(usableW, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
            )

            // Active progress track
            if (frac > 0f) {
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(startX, cy - trackH / 2f),
                    size = Size((thumbX - startX).coerceAtLeast(0f), trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
            }

            // A-B Repeat range overlay & pins
            if (aFrac != null && bFrac != null && bFrac > aFrac) {
                val ax = startX + aFrac * usableW
                val bx = startX + bFrac * usableW
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.72f),
                    topLeft = Offset(ax, cy - trackH),
                    size = Size((bx - ax).coerceAtLeast(2f), trackH * 2f),
                    cornerRadius = CornerRadius(trackH, trackH)
                )
                drawLine(
                    color = accent,
                    start = Offset(ax, cy - 8.dp.toPx()),
                    end = Offset(ax, cy + 8.dp.toPx()),
                    strokeWidth = 2.5.dp.toPx()
                )
                drawLine(
                    color = accent,
                    start = Offset(bx, cy - 8.dp.toPx()),
                    end = Offset(bx, cy + 8.dp.toPx()),
                    strokeWidth = 2.5.dp.toPx()
                )
            } else if (aFrac != null) {
                val ax = startX + aFrac * usableW
                drawLine(
                    color = accent,
                    start = Offset(ax, cy - 8.dp.toPx()),
                    end = Offset(ax, cy + 8.dp.toPx()),
                    strokeWidth = 2.5.dp.toPx()
                )
            }

            // Glowing white thumb matching screenshot
            drawCircle(
                color = accent.copy(alpha = 0.42f),
                radius = 10.dp.toPx(),
                center = Offset(thumbX, cy)
            )
            drawCircle(
                color = Color.White,
                radius = 6.5.dp.toPx(),
                center = Offset(thumbX, cy)
            )
        }
    }
}

@Composable
internal fun VideoCircularIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    accent: Color = Color.White,
    testTag: String = "",
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (active) accent.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.46f),
        border = BorderStroke(
            width = 1.dp,
            color = if (active) accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.24f)
        ),
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
internal fun TrackPickRow(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val palette = SurWave.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else palette.glassSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun SeekRipplePill(isForward: Boolean, seconds: Int) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = if (isForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = if (isForward) "+${seconds}s" else "-${seconds}s",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
internal fun VideoMenuActionRow(
    icon: ImageVector,
    title: String,
    trailing: String? = null,
    accent: Color,
    isActive: Boolean = false,
    onClick: () -> Unit
) {
    val palette = SurWave.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isActive) accent.copy(alpha = 0.16f) else palette.glassSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (isActive) accent else palette.textPrimary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) accent else palette.textSecondary
            )
        }
    }
}

internal fun scaleModeLabel(mode: VideoScaleMode, strings: AppStrings): String = when (mode) {
    VideoScaleMode.FIT -> strings.aspectFit
    VideoScaleMode.FILL -> strings.aspectFill
    VideoScaleMode.CROP -> strings.aspectCrop
    VideoScaleMode.STRETCH -> strings.aspectStretch
    VideoScaleMode.RATIO_16_9 -> strings.aspect16x9
    VideoScaleMode.RATIO_4_3 -> strings.aspect4x3
    VideoScaleMode.ORIGINAL -> strings.aspectOriginal
}
