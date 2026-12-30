package com.example.playback

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.LruCache
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class WidgetSizeTier(
    val code: String,
    val widthPx: Int,
    val heightPx: Int,
    val cornerRadiusPx: Float
) {
    COMPACT("cmp", 300, 92, 22f),
    STANDARD("std", 320, 136, 26f),
    LARGE("lrg", 320, 188, 28f);

    companion object {
        fun resolve(minWidthDp: Int, minHeightDp: Int): WidgetSizeTier = when {
            minHeightDp in 1..124 -> COMPACT
            minHeightDp >= 205 -> LARGE
            else -> STANDARD
        }
    }
}

data class WidgetThemeTokens(
    val isDark: Boolean,
    val titleColor: Int,
    val subtitleColor: Int,
    val timestampColor: Int,
    val iconColor: Int,
    val secondaryIconColor: Int,
    val progressTrackColor: Int,
    val progressFillStart: Int,
    val progressFillEnd: Int,
    val accentColor: Int,
    val complementaryColor: Int
)

/**
 * High-craft Dynamic Glass + Dynamic Album Art renderer dedicated to SurWave's responsive
 * home screen widget:
 * - Reuses AlbumArtworkStyleHelper's cached dominant/complementary colors (zero redundant decoding)
 * - Adapts gracefully to both Dark and Light system themes with strong WCAG text contrast
 * - Pre-renders crisp translucent glass backdrops, dynamic progress bars, and accent-rimmed
 *   Play/Pause glass discs inside bounded LruCaches well beneath Android's 1 MB Binder limit
 */
object WidgetGlassRenderer {

    private const val PROGRESS_WIDTH_PX = 220
    private const val PROGRESS_HEIGHT_PX = 12
    private const val PLAY_DISC_SIZE_PX = 96

    private val backdropCache = object : LruCache<String, Bitmap>(18) {}
    private val progressCache = object : LruCache<String, Bitmap>(32) {}
    private val playDiscCache = object : LruCache<String, Bitmap>(16) {}

    fun computeThemeTokens(styled: StyledArtworkResult, isDark: Boolean): WidgetThemeTokens {
        val accent = styled.dynamicAccentArgb
        val comp = styled.complementaryAccentArgb
        return if (isDark) {
            WidgetThemeTokens(
                isDark = true,
                titleColor = Color.WHITE,
                subtitleColor = Color.argb(214, 226, 234, 246),
                timestampColor = Color.argb(200, 212, 222, 238),
                iconColor = Color.WHITE,
                secondaryIconColor = Color.argb(220, 224, 232, 244),
                progressTrackColor = Color.argb(72, 255, 255, 255),
                progressFillStart = blendColors(accent, Color.WHITE, 0.25f),
                progressFillEnd = blendColors(comp, Color.WHITE, 0.65f),
                accentColor = accent,
                complementaryColor = comp
            )
        } else {
            val deepAccent = blendColors(accent, Color.rgb(18, 22, 34), 0.32f)
            WidgetThemeTokens(
                isDark = false,
                titleColor = Color.rgb(18, 22, 32),
                subtitleColor = Color.rgb(66, 76, 94),
                timestampColor = Color.rgb(78, 88, 108),
                iconColor = Color.rgb(20, 24, 34),
                secondaryIconColor = Color.rgb(52, 62, 80),
                progressTrackColor = Color.argb(46, 20, 28, 44),
                progressFillStart = deepAccent,
                progressFillEnd = blendColors(comp, Color.rgb(28, 34, 52), 0.22f),
                accentColor = deepAccent,
                complementaryColor = comp
            )
        }
    }

    fun getOrRenderGlassBackdrop(
        styled: StyledArtworkResult,
        tier: WidgetSizeTier,
        isDark: Boolean
    ): Bitmap {
        val key = "${tier.code}|${if (isDark) "D" else "L"}|${styled.sourceKey}|${styled.dynamicAccentArgb}|${styled.complementaryAccentArgb}"
        synchronized(backdropCache) {
            backdropCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        }
        val rendered = renderGlassBackdrop(
            width = tier.widthPx,
            height = tier.heightPx,
            cornerRadius = tier.cornerRadiusPx,
            accentArgb = styled.dynamicAccentArgb,
            complementaryArgb = styled.complementaryAccentArgb,
            isDark = isDark
        )
        synchronized(backdropCache) { backdropCache.put(key, rendered) }
        return rendered
    }

    fun getOrRenderProgressBar(
        permille: Int,
        tokens: WidgetThemeTokens
    ): Bitmap {
        val bucket = ((permille.coerceIn(0, 1000)) / 4) * 4
        val key = "$bucket|${if (tokens.isDark) "D" else "L"}|${tokens.progressFillStart}|${tokens.progressFillEnd}"
        synchronized(progressCache) {
            progressCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        }
        val bmp = renderDynamicProgressBar(
            width = PROGRESS_WIDTH_PX,
            height = PROGRESS_HEIGHT_PX,
            permille = bucket,
            tokens = tokens
        )
        synchronized(progressCache) { progressCache.put(key, bmp) }
        return bmp
    }

    fun getOrRenderPlayDisc(tokens: WidgetThemeTokens): Bitmap {
        val key = "${if (tokens.isDark) "D" else "L"}|${tokens.accentColor}|${tokens.complementaryColor}"
        synchronized(playDiscCache) {
            playDiscCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        }
        val bmp = renderPlayDisc(PLAY_DISC_SIZE_PX, tokens)
        synchronized(playDiscCache) { playDiscCache.put(key, bmp) }
        return bmp
    }

    internal fun renderGlassBackdrop(
        width: Int,
        height: Int,
        cornerRadius: Float,
        accentArgb: Int,
        complementaryArgb: Int,
        isDark: Boolean
    ): Bitmap {
        val w = width.coerceAtLeast(80)
        val h = height.coerceAtLeast(56)
        val wf = w.toFloat()
        val hf = h.toFloat()
        val r = cornerRadius.coerceIn(14f, min(w, h) * 0.45f)

        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val cardRect = RectF(0f, 0f, wf, hf)
        val clipPath = Path().apply { addRoundRect(cardRect, r, r, Path.Direction.CW) }

        canvas.save()
        canvas.clipPath(clipPath)

        val accR = Color.red(accentArgb)
        val accG = Color.green(accentArgb)
        val accB = Color.blue(accentArgb)
        val cmpR = Color.red(complementaryArgb)
        val cmpG = Color.green(complementaryArgb)
        val cmpB = Color.blue(complementaryArgb)

        if (isDark) {
            // Translucent deep album-tinted obsidian glass foundation
            val baseStart = blendColors(Color.rgb(18, 22, 32), accentArgb, 0.24f)
            val baseEnd = blendColors(Color.rgb(10, 12, 18), complementaryArgb, 0.14f)
            canvas.drawRect(
                cardRect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, wf, hf,
                        intArrayOf(
                            withAlpha(baseStart, 226),
                            withAlpha(Color.rgb(13, 16, 24), 232),
                            withAlpha(baseEnd, 236)
                        ),
                        floatArrayOf(0f, 0.56f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
            // Dominant album-art aura bloom behind cover art
            canvas.drawRect(
                cardRect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        wf * 0.16f, hf * 0.24f, wf * 0.62f,
                        intArrayOf(
                            Color.argb(112, accR, accG, accB),
                            Color.argb(38, accR, accG, accB),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.48f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
            // Complementary cool/warm bloom on opposite corner
            canvas.drawRect(
                cardRect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        wf * 0.88f, hf * 0.82f, wf * 0.56f,
                        intArrayOf(
                            Color.argb(88, cmpR, cmpG, cmpB),
                            Color.argb(26, cmpR, cmpG, cmpB),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.50f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
            // Soft milky diagonal specular frosted sheen
            canvas.drawRect(
                cardRect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, wf * 0.62f, hf * 0.56f,
                        intArrayOf(
                            Color.argb(46, 255, 255, 255),
                            Color.argb(14, 224, 236, 255),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.42f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
            // Whisper-thin top-lit optical glass hairline rim
            val inset = 1.1f
            canvas.drawRoundRect(
                RectF(inset, inset, wf - inset, hf - inset),
                max(6f, r - inset),
                max(6f, r - inset),
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.5f
                    shader = LinearGradient(
                        0f, 0f, wf, hf,
                        intArrayOf(
                            Color.argb(150, 255, 255, 255),
                            Color.argb(72, cmpR, cmpG, cmpB),
                            Color.argb(95, 255, 255, 255)
                        ),
                        floatArrayOf(0f, 0.52f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
        } else {
            // Silky translucent pearl-frosted glass foundation for Light mode
            val lightStart = blendColors(Color.rgb(248, 250, 254), accentArgb, 0.14f)
            val lightEnd = blendColors(Color.rgb(232, 237, 246), complementaryArgb, 0.16f)
            canvas.drawRect(
                cardRect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, wf, hf,
                        intArrayOf(
                            withAlpha(lightStart, 232),
                            withAlpha(Color.rgb(242, 245, 251), 228),
                            withAlpha(lightEnd, 236)
                        ),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
            canvas.drawRect(
                cardRect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        wf * 0.16f, hf * 0.22f, wf * 0.62f,
                        intArrayOf(
                            Color.argb(76, accR, accG, accB),
                            Color.argb(20, accR, accG, accB),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.52f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
            canvas.drawRect(
                cardRect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        wf * 0.88f, hf * 0.82f, wf * 0.56f,
                        intArrayOf(
                            Color.argb(60, cmpR, cmpG, cmpB),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
            val inset = 1.1f
            canvas.drawRoundRect(
                RectF(inset, inset, wf - inset, hf - inset),
                max(6f, r - inset),
                max(6f, r - inset),
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.6f
                    shader = LinearGradient(
                        0f, 0f, wf, hf,
                        intArrayOf(
                            Color.argb(220, 255, 255, 255),
                            Color.argb(95, accR, accG, accB),
                            Color.argb(165, 255, 255, 255)
                        ),
                        floatArrayOf(0f, 0.52f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
        }

        canvas.restore()

        // Clean alpha corner mask for crisp rendering on Vivo OriginOS & all Android launchers
        val maskBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(maskBmp).drawRoundRect(
            cardRect, r, r,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )
        canvas.drawBitmap(
            maskBmp, 0f, 0f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            }
        )
        maskBmp.recycle()

        return output
    }

    internal fun renderDynamicProgressBar(
        width: Int,
        height: Int,
        permille: Int,
        tokens: WidgetThemeTokens
    ): Bitmap {
        val w = width.coerceAtLeast(60)
        val h = height.coerceAtLeast(8)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cy = h * 0.5f
        val thumbR = h * 0.39f
        val left = thumbR + 1f
        val right = w - thumbR - 1f
        val trackW = (right - left).coerceAtLeast(1f)
        val trackH = max(2.6f, h * 0.28f)
        val frac = (permille.coerceIn(0, 1000)) / 1000f
        val thumbX = left + trackW * frac

        canvas.drawRoundRect(
            RectF(left, cy - trackH * 0.5f, right, cy + trackH * 0.5f),
            trackH * 0.5f,
            trackH * 0.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tokens.progressTrackColor }
        )

        if (thumbX > left + 0.5f) {
            canvas.drawRoundRect(
                RectF(left, cy - trackH * 0.56f, thumbX, cy + trackH * 0.56f),
                trackH * 0.56f,
                trackH * 0.56f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        left, cy, right, cy,
                        intArrayOf(tokens.progressFillStart, tokens.progressFillEnd),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
            )
        }

        // Crisp glowing thumb dot matching the active album accent
        val thumbColor = if (tokens.isDark) Color.WHITE else tokens.accentColor
        canvas.drawCircle(
            thumbX, cy, thumbR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = thumbColor }
        )
        canvas.drawCircle(
            thumbX, cy, thumbR - 0.8f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.0f
                color = if (tokens.isDark) withAlpha(tokens.accentColor, 180) else Color.argb(180, 255, 255, 255)
            }
        )
        return bmp
    }

    private fun renderPlayDisc(sizePx: Int, tokens: WidgetThemeTokens): Bitmap {
        val size = sizePx.coerceIn(48, 192)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size * 0.5f
        val cy = size * 0.5f
        val radius = size * 0.45f

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (tokens.isDark) {
                RadialGradient(
                    cx - radius * 0.25f, cy - radius * 0.25f, radius * 1.25f,
                    intArrayOf(
                        withAlpha(blendColors(tokens.accentColor, Color.WHITE, 0.35f), 115),
                        withAlpha(blendColors(Color.rgb(22, 26, 36), tokens.accentColor, 0.28f), 185),
                        Color.argb(215, 12, 14, 20)
                    ),
                    floatArrayOf(0f, 0.58f, 1f),
                    Shader.TileMode.CLAMP
                )
            } else {
                RadialGradient(
                    cx - radius * 0.25f, cy - radius * 0.25f, radius * 1.25f,
                    intArrayOf(
                        Color.argb(240, 255, 255, 255),
                        withAlpha(blendColors(Color.rgb(232, 238, 248), tokens.accentColor, 0.20f), 220),
                        withAlpha(tokens.accentColor, 95)
                    ),
                    floatArrayOf(0f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        }
        canvas.drawCircle(cx, cy, radius, fillPaint)

        val rimStroke = max(1.8f, size * 0.025f)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = rimStroke
            shader = LinearGradient(
                cx - radius, cy - radius, cx + radius, cy + radius,
                intArrayOf(
                    if (tokens.isDark) Color.argb(220, 255, 255, 255) else Color.argb(240, 255, 255, 255),
                    withAlpha(tokens.accentColor, 180),
                    withAlpha(tokens.complementaryColor, 160)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, radius - rimStroke * 0.5f, rimPaint)
        return bmp
    }

    internal fun blendColors(colorA: Int, colorB: Int, ratioB: Float): Int {
        val t = ratioB.coerceIn(0f, 1f)
        val inv = 1f - t
        val r = (Color.red(colorA) * inv + Color.red(colorB) * t).roundToInt().coerceIn(0, 255)
        val g = (Color.green(colorA) * inv + Color.green(colorB) * t).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(colorA) * inv + Color.blue(colorB) * t).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
