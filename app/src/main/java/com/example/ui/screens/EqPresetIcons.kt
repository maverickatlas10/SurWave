package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Crisp thin-stroke minimalist line icons for all 16 Equalizer presets,
 * faithfully matching Screenshot_2026_1227_130841_623fbdbc.jpg:
 * Custom, Bass booster, Vocal booster, Treble booster, Normal, Pop, HipHop,
 * Rock, Electronic, Heavy metal, R&B, Folk, Dance, Jazz, Classic, Latin.
 */
@Composable
fun EqPresetLineIcon(
    presetId: String,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val sw = this.size.minDimension * 0.068f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height

        when (presetId) {
            "custom" -> drawCustomWaveform(tint, sw, w, h)
            "bass_booster" -> drawBassSubwoofer(tint, stroke, sw, w, h)
            "vocal_booster" -> drawVocalMic(tint, stroke, sw, w, h)
            "treble_booster" -> drawTrebleTweeter(tint, stroke, sw, w, h)
            "normal" -> drawNormalSmiley(tint, stroke, sw, w, h)
            "pop" -> drawPopNotes(tint, stroke, sw, w, h)
            "hiphop" -> drawHipHopCap(tint, stroke, w, h)
            "rock" -> drawRockHand(tint, stroke, w, h)
            "electronic" -> drawElectronicVinyl(tint, stroke, sw, w, h)
            "heavy_metal" -> drawHeavyMetalGuitar(tint, stroke, w, h)
            "rnb" -> drawRnbFedora(tint, stroke, w, h)
            "folk" -> drawFolkGuitar(tint, stroke, sw, w, h)
            "dance" -> drawDanceDiscoBall(tint, stroke, sw, w, h)
            "jazz" -> drawJazzSaxophone(tint, stroke, w, h)
            "classic" -> drawClassicPiano(tint, stroke, sw, w, h)
            "latin" -> drawLatinMaracas(tint, stroke, sw, w, h)
            else -> drawCustomWaveform(tint, sw, w, h)
        }
    }
}

private fun DrawScope.drawCustomWaveform(tint: Color, sw: Float, w: Float, h: Float) {
    // Varying vertical sound bars matching screenshot
    val bars = listOf(
        0.14f to (0.40f to 0.60f),
        0.26f to (0.28f to 0.72f),
        0.38f to (0.44f to 0.56f),
        0.50f to (0.14f to 0.86f),
        0.62f to (0.34f to 0.66f),
        0.74f to (0.20f to 0.76f),
        0.86f to (0.42f to 0.58f)
    )
    bars.forEach { (xF, range) ->
        drawLine(tint, Offset(w * xF, h * range.first), Offset(w * xF, h * range.second), sw, StrokeCap.Round)
    }
}

private fun DrawScope.drawBassSubwoofer(tint: Color, stroke: Stroke, sw: Float, w: Float, h: Float) {
    // Upright speaker tower standing on resonant bass wave ellipse
    drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.30f, h * 0.14f),
        size = Size(w * 0.40f, h * 0.58f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
        style = stroke
    )
    drawCircle(tint, w * 0.06f, Offset(w * 0.50f, h * 0.30f), style = stroke)
    drawCircle(tint, w * 0.11f, Offset(w * 0.50f, h * 0.54f), style = stroke)
    // Bass ripple arcs under speaker
    drawOval(tint, Offset(w * 0.14f, h * 0.70f), Size(w * 0.72f, h * 0.18f), style = stroke)
    drawLine(tint, Offset(w * 0.24f, h * 0.80f), Offset(w * 0.76f, h * 0.80f), sw * 0.55f, StrokeCap.Round)
}

private fun DrawScope.drawVocalMic(tint: Color, stroke: Stroke, sw: Float, w: Float, h: Float) {
    // Tilted handheld microphone + tiny note sparkle
    val micHead = Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(w * 0.48f, h * 0.12f, w * 0.84f, h * 0.48f))
    }
    drawPath(micHead, tint, style = stroke)
    // Handle shaft
    drawLine(tint, Offset(w * 0.51f, h * 0.43f), Offset(w * 0.22f, h * 0.76f), sw, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.62f, h * 0.48f), Offset(w * 0.31f, h * 0.82f), sw, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.22f, h * 0.76f), Offset(w * 0.31f, h * 0.82f), sw, StrokeCap.Round)
    // Grille line
    drawLine(tint, Offset(w * 0.52f, h * 0.22f), Offset(w * 0.76f, h * 0.44f), sw * 0.8f, StrokeCap.Round)
    // Tiny floating music note
    drawLine(tint, Offset(w * 0.22f, h * 0.22f), Offset(w * 0.22f, h * 0.42f), sw * 0.8f, StrokeCap.Round)
    drawCircle(tint, w * 0.05f, Offset(w * 0.17f, h * 0.43f), style = stroke)
    drawLine(tint, Offset(w * 0.22f, h * 0.22f), Offset(w * 0.33f, h * 0.27f), sw * 0.8f, StrokeCap.Round)
}

private fun DrawScope.drawTrebleTweeter(tint: Color, stroke: Stroke, sw: Float, w: Float, h: Float) {
    // Speaker cabinet with crisp side treble wave arcs
    drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.31f, h * 0.18f),
        size = Size(w * 0.38f, h * 0.64f),
        cornerRadius = CornerRadius(w * 0.07f, w * 0.07f),
        style = stroke
    )
    drawCircle(tint, w * 0.06f, Offset(w * 0.50f, h * 0.36f), style = stroke)
    drawCircle(tint, w * 0.11f, Offset(w * 0.50f, h * 0.62f), style = stroke)
    // Side sound arcs
    drawArc(tint, 130f, 100f, false, Offset(w * 0.12f, h * 0.20f), Size(w * 0.18f, h * 0.42f), style = stroke)
    drawArc(tint, -50f, 100f, false, Offset(w * 0.70f, h * 0.20f), Size(w * 0.18f, h * 0.42f), style = stroke)
    drawLine(tint, Offset(w * 0.19f, h * 0.32f), Offset(w * 0.19f, h * 0.48f), sw * 0.75f, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.81f, h * 0.32f), Offset(w * 0.81f, h * 0.48f), sw * 0.75f, StrokeCap.Round)
}

private fun DrawScope.drawNormalSmiley(tint: Color, stroke: Stroke, sw: Float, w: Float, h: Float) {
    drawCircle(tint, w * 0.38f, Offset(w * 0.5f, h * 0.5f), style = stroke)
    drawCircle(tint, sw * 0.72f, Offset(w * 0.36f, h * 0.41f))
    drawCircle(tint, sw * 0.72f, Offset(w * 0.64f, h * 0.41f))
    drawArc(
        color = tint,
        startAngle = 22f,
        sweepAngle = 136f,
        useCenter = false,
        topLeft = Offset(w * 0.31f, h * 0.43f),
        size = Size(w * 0.38f, h * 0.27f),
        style = stroke
    )
}

private fun DrawScope.drawPopNotes(tint: Color, stroke: Stroke, sw: Float, w: Float, h: Float) {
    // Double eighth note beam + tiny sparkle stars
    drawLine(tint, Offset(w * 0.38f, h * 0.32f), Offset(w * 0.38f, h * 0.72f), sw, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.74f, h * 0.22f), Offset(w * 0.74f, h * 0.62f), sw, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.38f, h * 0.32f), Offset(w * 0.74f, h * 0.22f), sw, StrokeCap.Round)
    drawCircle(tint, w * 0.085f, Offset(w * 0.30f, h * 0.74f), style = stroke)
    drawCircle(tint, w * 0.085f, Offset(w * 0.66f, h * 0.64f), style = stroke)
    // Sparkle star top-left
    drawLine(tint, Offset(w * 0.22f, h * 0.16f), Offset(w * 0.22f, h * 0.30f), sw * 0.75f, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.15f, h * 0.23f), Offset(w * 0.29f, h * 0.23f), sw * 0.75f, StrokeCap.Round)
    // Sparkle dot bottom-right
    drawLine(tint, Offset(w * 0.80f, h * 0.74f), Offset(w * 0.80f, h * 0.86f), sw * 0.75f, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.74f, h * 0.80f), Offset(w * 0.86f, h * 0.80f), sw * 0.75f, StrokeCap.Round)
}

private fun DrawScope.drawHipHopCap(tint: Color, stroke: Stroke, w: Float, h: Float) {
    // Classic snapback / fitted cap
    val crown = Path().apply {
        moveTo(w * 0.18f, h * 0.62f)
        cubicTo(w * 0.18f, h * 0.20f, w * 0.82f, h * 0.20f, w * 0.82f, h * 0.62f)
        close()
    }
    drawPath(crown, tint, style = stroke)
    // Front brim band
    drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.14f, h * 0.62f),
        size = Size(w * 0.72f, h * 0.18f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
        style = stroke
    )
    // Center crown button & panel stitch
    drawCircle(tint, w * 0.05f, Offset(w * 0.50f, h * 0.24f), style = stroke)
    drawLine(tint, Offset(w * 0.50f, h * 0.30f), Offset(w * 0.50f, h * 0.62f), stroke.width * 0.8f, StrokeCap.Round)
    // Back snap cutout
    drawArc(tint, 180f, 180f, false, Offset(w * 0.36f, h * 0.65f), Size(w * 0.28f, h * 0.16f), style = stroke)
}

private fun DrawScope.drawRockHand(tint: Color, stroke: Stroke, w: Float, h: Float) {
    // Rock-on horns hand gesture 🤘
    val hand = Path().apply {
        moveTo(w * 0.24f, h * 0.62f)
        lineTo(w * 0.24f, h * 0.24f)
        quadraticTo(w * 0.24f, h * 0.16f, w * 0.31f, h * 0.16f)
        quadraticTo(w * 0.37f, h * 0.16f, w * 0.37f, h * 0.26f)
        lineTo(w * 0.37f, h * 0.48f)
        // Middle curled finger
        lineTo(w * 0.49f, h * 0.48f)
        lineTo(w * 0.49f, h * 0.54f)
        // Ring curled finger
        lineTo(w * 0.62f, h * 0.54f)
        lineTo(w * 0.62f, h * 0.24f)
        quadraticTo(w * 0.62f, h * 0.16f, w * 0.69f, h * 0.16f)
        quadraticTo(w * 0.76f, h * 0.16f, w * 0.76f, h * 0.26f)
        lineTo(w * 0.76f, h * 0.64f)
        quadraticTo(w * 0.76f, h * 0.86f, w * 0.50f, h * 0.86f)
        quadraticTo(w * 0.24f, h * 0.86f, w * 0.24f, h * 0.62f)
    }
    drawPath(hand, tint, style = stroke)
    // Thumb crossing folded fingers
    drawLine(tint, Offset(w * 0.30f, h * 0.58f), Offset(w * 0.62f, h * 0.58f), stroke.width, StrokeCap.Round)
}

private fun DrawScope.drawElectronicVinyl(tint: Color, stroke: Stroke, sw: Float, w: Float, h: Float) {
    // DJ vinyl record disc with hand scratch arc
    drawCircle(tint, w * 0.34f, Offset(w * 0.46f, h * 0.48f), style = stroke)
    drawCircle(tint, w * 0.11f, Offset(w * 0.46f, h * 0.48f), style = stroke)
    // Vinyl groove arc
    drawArc(tint, 200f, 110f, false, Offset(w * 0.22f, h * 0.24f), Size(w * 0.48f, h * 0.48f), style = stroke)
    // Stylized DJ scratch hand/stylus at bottom-right
    drawLine(tint, Offset(w * 0.66f, h * 0.44f), Offset(w * 0.80f, h * 0.72f), sw, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.56f, h * 0.62f), Offset(w * 0.68f, h * 0.84f), sw, StrokeCap.Round)
    drawArc(tint, 20f, 140f, false, Offset(w * 0.62f, h * 0.64f), Size(w * 0.20f, h * 0.20f), style = stroke)
}

private fun DrawScope.drawHeavyMetalGuitar(tint: Color, stroke: Stroke, w: Float, h: Float) {
    // Angled electric guitar silhouette + lightning bolt
    val neck = Path().apply {
        moveTo(w * 0.44f, h * 0.46f)
        lineTo(w * 0.74f, h * 0.16f)
        lineTo(w * 0.82f, h * 0.24f)
        lineTo(w * 0.52f, h * 0.54f)
    }
    drawPath(neck, tint, style = stroke)
    val body = Path().apply {
        moveTo(w * 0.50f, h * 0.52f)
        lineTo(w * 0.62f, h * 0.60f)
        lineTo(w * 0.40f, h * 0.84f)
        lineTo(w * 0.18f, h * 0.66f)
        lineTo(w * 0.34f, h * 0.42f)
        close()
    }
    drawPath(body, tint, style = stroke)
    // Lightning bolt badge
    val bolt = Path().apply {
        moveTo(w * 0.78f, h * 0.50f)
        lineTo(w * 0.68f, h * 0.66f)
        lineTo(w * 0.78f, h * 0.66f)
        lineTo(w * 0.70f, h * 0.82f)
    }
    drawPath(bolt, tint, style = stroke)
}

private fun DrawScope.drawRnbFedora(tint: Color, stroke: Stroke, w: Float, h: Float) {
    // Smooth fedora hat + classic sunglasses underneath
    val hat = Path().apply {
        moveTo(w * 0.28f, h * 0.46f)
        lineTo(w * 0.34f, h * 0.20f)
        quadraticTo(w * 0.50f, h * 0.28f, w * 0.66f, h * 0.20f)
        lineTo(w * 0.72f, h * 0.46f)
    }
    drawPath(hat, tint, style = stroke)
    drawLine(tint, Offset(w * 0.14f, h * 0.46f), Offset(w * 0.86f, h * 0.46f), stroke.width, StrokeCap.Round)
    // Band stripe
    drawLine(tint, Offset(w * 0.30f, h * 0.38f), Offset(w * 0.70f, h * 0.38f), stroke.width * 0.75f, StrokeCap.Round)
    // Cool shades
    drawRoundRect(tint, Offset(w * 0.24f, h * 0.58f), Size(w * 0.22f, h * 0.18f), CornerRadius(w * 0.06f, w * 0.06f), style = stroke)
    drawRoundRect(tint, Offset(w * 0.54f, h * 0.58f), Size(w * 0.22f, h * 0.18f), CornerRadius(w * 0.06f, w * 0.06f), style = stroke)
    drawLine(tint, Offset(w * 0.46f, h * 0.64f), Offset(w * 0.54f, h * 0.64f), stroke.width, StrokeCap.Round)
}

private fun DrawScope.drawFolkGuitar(tint: Color, stroke: Stroke, sw: Float, w: Float, h: Float) {
    // Acoustic guitar tilted diagonally
    drawCircle(tint, w * 0.19f, Offset(w * 0.36f, h * 0.64f), style = stroke)
    drawCircle(tint, w * 0.11f, Offset(w * 0.52f, h * 0.48f), style = stroke)
    drawCircle(tint, w * 0.055f, Offset(w * 0.41f, h * 0.59f), style = stroke)
    // Neck + headstock
    drawLine(tint, Offset(w * 0.57f, h * 0.42f), Offset(w * 0.79f, h * 0.20f), sw, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.75f, h * 0.16f), Offset(w * 0.84f, h * 0.25f), sw, StrokeCap.Round)
}

private fun DrawScope.drawDanceDiscoBall(tint: Color, stroke: Stroke, sw: Float, w: Float, h: Float) {
    // Hanging disco ball with grid & sparkle
    drawLine(tint, Offset(w * 0.50f, h * 0.10f), Offset(w * 0.50f, h * 0.24f), sw, StrokeCap.Round)
    drawCircle(tint, w * 0.28f, Offset(w * 0.50f, h * 0.54f), style = stroke)
    drawLine(tint, Offset(w * 0.22f, h * 0.54f), Offset(w * 0.78f, h * 0.54f), sw * 0.65f, StrokeCap.Round)
    drawOval(tint, Offset(w * 0.37f, h * 0.26f), Size(w * 0.26f, h * 0.56f), style = stroke)
    // Tiny sparkles
    drawLine(tint, Offset(w * 0.78f, h * 0.20f), Offset(w * 0.78f, h * 0.32f), sw * 0.7f, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.72f, h * 0.26f), Offset(w * 0.84f, h * 0.26f), sw * 0.7f, StrokeCap.Round)
}

private fun DrawScope.drawJazzSaxophone(tint: Color, stroke: Stroke, w: Float, h: Float) {
    // Elegant curved saxophone silhouette
    val sax = Path().apply {
        moveTo(w * 0.26f, h * 0.18f)
        lineTo(w * 0.42f, h * 0.18f)
        quadraticTo(w * 0.50f, h * 0.18f, w * 0.50f, h * 0.30f)
        lineTo(w * 0.50f, h * 0.64f)
        quadraticTo(w * 0.50f, h * 0.84f, w * 0.66f, h * 0.82f)
        quadraticTo(w * 0.80f, h * 0.80f, w * 0.80f, h * 0.60f)
        lineTo(w * 0.70f, h * 0.46f)
    }
    drawPath(sax, tint, style = stroke)
    // Bell lip
    drawLine(tint, Offset(w * 0.62f, h * 0.48f), Offset(w * 0.80f, h * 0.42f), stroke.width, StrokeCap.Round)
    // Valve buttons
    drawCircle(tint, stroke.width * 0.6f, Offset(w * 0.50f, h * 0.42f))
    drawCircle(tint, stroke.width * 0.6f, Offset(w * 0.50f, h * 0.54f))
}

private fun DrawScope.drawClassicPiano(tint: Color, stroke: Stroke, sw: Float, w: Float, h: Float) {
    // Classic upright grand piano body + lid + legs
    val lid = Path().apply {
        moveTo(w * 0.20f, h * 0.52f)
        lineTo(w * 0.20f, h * 0.22f)
        cubicTo(w * 0.44f, h * 0.16f, w * 0.56f, h * 0.36f, w * 0.82f, h * 0.38f)
        lineTo(w * 0.82f, h * 0.52f)
        close()
    }
    drawPath(lid, tint, style = stroke)
    // Keyboard tray
    drawRoundRect(tint, Offset(w * 0.16f, h * 0.52f), Size(w * 0.68f, h * 0.14f), CornerRadius(w * 0.04f, w * 0.04f), style = stroke)
    // Key ticks
    listOf(0.30f, 0.44f, 0.58f, 0.70f).forEach { kx ->
        drawLine(tint, Offset(w * kx, h * 0.52f), Offset(w * kx, h * 0.60f), sw * 0.6f, StrokeCap.Round)
    }
    // Piano legs
    drawLine(tint, Offset(w * 0.24f, h * 0.66f), Offset(w * 0.24f, h * 0.84f), sw, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.76f, h * 0.66f), Offset(w * 0.76f, h * 0.84f), sw, StrokeCap.Round)
}

private fun DrawScope.drawLatinMaracas(tint: Color, stroke: Stroke, sw: Float, w: Float, h: Float) {
    // Pair of festive maracas crossed softly
    // Left maraca
    drawOval(tint, Offset(w * 0.16f, h * 0.22f), Size(w * 0.26f, h * 0.32f), style = stroke)
    drawLine(tint, Offset(w * 0.33f, h * 0.52f), Offset(w * 0.46f, h * 0.82f), sw, StrokeCap.Round)
    // Right maraca
    drawOval(tint, Offset(w * 0.56f, h * 0.16f), Size(w * 0.28f, h * 0.34f), style = stroke)
    drawLine(tint, Offset(w * 0.66f, h * 0.48f), Offset(w * 0.54f, h * 0.82f), sw, StrokeCap.Round)
    // Decorative stripe on heads
    drawLine(tint, Offset(w * 0.18f, h * 0.38f), Offset(w * 0.40f, h * 0.38f), sw * 0.65f, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.58f, h * 0.33f), Offset(w * 0.82f, h * 0.33f), sw * 0.65f, StrokeCap.Round)
}
