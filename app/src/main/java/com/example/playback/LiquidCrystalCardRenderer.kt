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

/**
 * Pure-Android optical Liquid Crystal renderer matching the sculpted pearl-silver & obsidian
 * wave glass reference with chromatic prism refraction along the organic wave boundaries:
 * - Luminous frosted silver-pearl glass ridges sweeping over deep glossy obsidian waves
 * - Subtle album-art color tint woven delicately into the frosted glass
 * - Iridescent chromatic dispersion (electric cyan / royal blue / amber-gold / crimson-coral)
 *   hugging the curved organic wave borders (not a flat rectangular outline)
 * - Sleek optical progress bar bitmap with a 3D spherical smoked-glass thumb orb
 * - Crisp hairline glass specular rim and circular frosted Play/Pause disc
 *
 * All outputs stay strictly within Android's safe Binder IPC budget (<< 1 MB) and are cached
 * in bounded LruCaches so RemoteViews refreshes stay light on CPU, RAM, and battery.
 */
object LiquidCrystalCardRenderer {

    // Binder-safe IPC budget:
    // 320x140 (179 KB) + 320x60 (76 KB) + 144x144 (82 KB) + 240x18 (17 KB) = ~356 KB << 1 MB limit.
    private const val EXPANDED_WIDTH_PX = 320
    private const val EXPANDED_HEIGHT_PX = 140
    private const val COMPACT_WIDTH_PX = 320
    private const val COMPACT_HEIGHT_PX = 60
    private const val NOTIF_THUMB_SIZE_PX = 144
    private const val PROGRESS_WIDTH_PX = 240
    private const val PROGRESS_HEIGHT_PX = 18
    private const val CACHE_MAX_ENTRIES = 12

    private val backdropCache = object : LruCache<String, Bitmap>(CACHE_MAX_ENTRIES) {}
    private val thumbCache = object : LruCache<String, Bitmap>(CACHE_MAX_ENTRIES) {}
    private val progressCache = object : LruCache<Int, Bitmap>(24) {}

    @Volatile
    private var cachedPlayDisc: Bitmap? = null

    fun getOrRenderNotifThumb(styled: StyledArtworkResult): Bitmap {
        val src = styled.roundedGlassBitmap
        if (src.isRecycled) return src
        if (src.width <= NOTIF_THUMB_SIZE_PX && src.height <= NOTIF_THUMB_SIZE_PX) return src
        val key = "th|${styled.sourceKey}|$NOTIF_THUMB_SIZE_PX"
        synchronized(thumbCache) {
            thumbCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        }
        val scaled = Bitmap.createScaledBitmap(src, NOTIF_THUMB_SIZE_PX, NOTIF_THUMB_SIZE_PX, true)
        synchronized(thumbCache) { thumbCache.put(key, scaled) }
        return scaled
    }

    fun getOrRenderExpandedBackdrop(styled: StyledArtworkResult): Bitmap {
        val key = "exp_v2|${styled.sourceKey}|${styled.dynamicAccentArgb}|${styled.complementaryAccentArgb}"
        synchronized(backdropCache) {
            backdropCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        }
        val rendered = renderCardBackdrop(
            width = EXPANDED_WIDTH_PX,
            height = EXPANDED_HEIGHT_PX,
            cornerRadius = 24f,
            styled = styled,
            compact = false
        )
        synchronized(backdropCache) { backdropCache.put(key, rendered) }
        return rendered
    }

    fun getOrRenderCompactBackdrop(styled: StyledArtworkResult): Bitmap {
        val key = "cmp_v2|${styled.sourceKey}|${styled.dynamicAccentArgb}|${styled.complementaryAccentArgb}"
        synchronized(backdropCache) {
            backdropCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        }
        val rendered = renderCardBackdrop(
            width = COMPACT_WIDTH_PX,
            height = COMPACT_HEIGHT_PX,
            cornerRadius = 18f,
            styled = styled,
            compact = true
        )
        synchronized(backdropCache) { backdropCache.put(key, rendered) }
        return rendered
    }

    /**
     * Renders a sleek translucent optical seekbar with a pure-white filled segment and a glossy
     * 3D smoked-glass spherical thumb orb matching the Liquid Crystal reference card.
     * Quantized to 200 steps (every 5 permille) so cache hits stay high and CPU usage stays tiny.
     */
    fun getOrRenderProgressOrbBar(permille: Int): Bitmap {
        val safe = permille.coerceIn(0, 1000)
        val bucket = (safe / 5) * 5
        synchronized(progressCache) {
            progressCache.get(bucket)?.takeIf { !it.isRecycled }?.let { return it }
        }
        val bmp = renderProgressOrbBar(PROGRESS_WIDTH_PX, PROGRESS_HEIGHT_PX, bucket)
        synchronized(progressCache) { progressCache.put(bucket, bmp) }
        return bmp
    }

    internal fun renderProgressOrbBar(width: Int, height: Int, permille: Int): Bitmap {
        val w = width.coerceAtLeast(80)
        val h = height.coerceAtLeast(12)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cy = h * 0.5f
        val orbR = h * 0.42f
        val pad = orbR + 1.5f
        val trackLeft = pad
        val trackRight = w - pad
        val trackW = (trackRight - trackLeft).coerceAtLeast(1f)
        val trackH = max(2.4f, h * 0.14f)
        val frac = (permille.coerceIn(0, 1000)) / 1000f
        val thumbX = trackLeft + trackW * frac

        // Subtle recessed frosted glass track
        val bgTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(92, 240, 244, 250)
        }
        canvas.drawRoundRect(
            RectF(trackLeft, cy - trackH * 0.5f, trackRight, cy + trackH * 0.5f),
            trackH * 0.5f,
            trackH * 0.5f,
            bgTrackPaint
        )

        // Luminous white-silver active progress fill
        if (thumbX > trackLeft + 1f) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    trackLeft, cy, thumbX, cy,
                    intArrayOf(
                        Color.argb(215, 224, 232, 244),
                        Color.argb(255, 255, 255, 255)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(
                RectF(trackLeft, cy - trackH * 0.62f, thumbX, cy + trackH * 0.62f),
                trackH * 0.62f,
                trackH * 0.62f,
                fillPaint
            )
        }

        // Soft drop shadow beneath the glass orb
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                thumbX, cy + h * 0.08f, orbR * 1.18f,
                intArrayOf(Color.argb(120, 0, 0, 0), Color.TRANSPARENT),
                floatArrayOf(0.35f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(thumbX, cy + h * 0.08f, orbR * 1.18f, shadowPaint)

        // Spherical dark smoked-glass orb body
        val orbFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                thumbX - orbR * 0.28f, cy - orbR * 0.30f, orbR * 1.25f,
                intArrayOf(
                    Color.argb(210, 125, 130, 140),
                    Color.argb(235, 32, 34, 40),
                    Color.argb(245, 10, 12, 16)
                ),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(thumbX, cy, orbR, orbFill)

        // Thin optical white rim on the glass orb
        val orbRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.0f, h * 0.065f)
            shader = LinearGradient(
                thumbX - orbR, cy - orbR, thumbX + orbR, cy + orbR,
                intArrayOf(
                    Color.argb(235, 255, 255, 255),
                    Color.argb(70, 200, 212, 228),
                    Color.argb(160, 240, 246, 255)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(thumbX, cy, orbR - orbRim.strokeWidth * 0.5f, orbRim)

        // Tiny bright top-left specular gleam
        val gleamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 255, 255, 255)
        }
        canvas.drawCircle(thumbX - orbR * 0.30f, cy - orbR * 0.30f, max(1.0f, orbR * 0.20f), gleamPaint)

        return bmp
    }

    /**
     * Renders a crisp circular smoked frosted-glass disc for the centered Play/Pause button.
     */
    fun getOrRenderGlassPlayDisc(sizePx: Int = 144): Bitmap {
        val existing = cachedPlayDisc
        if (existing != null && !existing.isRecycled && existing.width == sizePx) return existing

        val size = sizePx.coerceIn(64, 256)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size * 0.5f
        val cy = size * 0.5f
        val radius = size * 0.46f

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - radius * 0.30f, cy - radius * 0.32f, radius * 1.35f,
                intArrayOf(
                    Color.argb(122, 195, 200, 208),
                    Color.argb(148, 36, 38, 44),
                    Color.argb(185, 14, 15, 20)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, radius, fillPaint)

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.8f, size * 0.018f)
            shader = LinearGradient(
                cx - radius, cy - radius, cx + radius, cy + radius,
                intArrayOf(
                    Color.argb(210, 255, 255, 255),
                    Color.argb(80, 210, 220, 232),
                    Color.argb(150, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, radius - rimPaint.strokeWidth * 0.5f, rimPaint)

        cachedPlayDisc = bmp
        return bmp
    }

    /**
     * Core pure-Android Liquid Crystal card backdrop renderer faithfully inspired by the
     * smoked pearl-white & deep obsidian organic wave glass card with glowing chromatic
     * refraction hugging the curved fluid ridges.
     */
    fun renderCardBackdrop(
        width: Int,
        height: Int,
        cornerRadius: Float,
        styled: StyledArtworkResult,
        compact: Boolean
    ): Bitmap {
        val w = width.coerceAtLeast(64)
        val h = height.coerceAtLeast(48)
        val wf = w.toFloat()
        val hf = h.toFloat()
        val r = cornerRadius.coerceIn(12f, min(w, h) * 0.45f)

        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val cardRect = RectF(0f, 0f, wf, hf)

        val clipPath = Path().apply {
            addRoundRect(cardRect, r, r, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        // 1. Silky smoked pearl-silver base canvas (gives the luminous glass body on left & edges)
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, wf, hf,
                intArrayOf(
                    Color.rgb(118, 120, 124),
                    Color.rgb(138, 140, 144),
                    Color.rgb(92, 94, 99),
                    Color.rgb(164, 166, 170)
                ),
                floatArrayOf(0f, 0.30f, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(cardRect, basePaint)

        // 2. Soft low-opacity album-art hue veil so each song gently colors the crystal without muddying it
        val accR = (styled.dynamicAccentArgb ushr 16) and 0xFF
        val accG = (styled.dynamicAccentArgb ushr 8) and 0xFF
        val accB = styled.dynamicAccentArgb and 0xFF
        val artTint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                wf * 0.14f, hf * 0.24f, wf * 0.62f,
                intArrayOf(
                    Color.argb(38, accR, accG, accB),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(cardRect, artTint)

        if (!compact) {
            renderExpandedLiquidWaves(canvas, wf, hf)
        } else {
            renderCompactLiquidWaves(canvas, wf, hf)
        }

        // 3. Soft diagonal specular sheen over the frosted glass face
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, wf * 0.45f, hf * 0.42f,
                intArrayOf(
                    Color.argb(58, 255, 255, 255),
                    Color.argb(14, 240, 245, 255),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.38f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(cardRect, sheenPaint)

        // 4. Delicate top-left / bottom-right optical white hairline rim (zero thick cyan box!)
        val rimInset = 1.2f
        val rimRect = RectF(rimInset, rimInset, wf - rimInset, hf - rimInset)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = if (compact) 1.5f else 1.8f
            shader = LinearGradient(
                0f, 0f, wf, hf,
                intArrayOf(
                    Color.argb(190, 255, 255, 255),
                    Color.argb(62, 225, 232, 242),
                    Color.argb(120, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rimRect, max(6f, r - rimInset), max(6f, r - rimInset), rimPaint)

        canvas.restore()

        // Strict alpha mask on rounded corners so notification cards stay crisp on every ROM
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        val maskBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val maskCanvas = Canvas(maskBmp)
        maskCanvas.drawRoundRect(cardRect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawBitmap(maskBmp, 0f, 0f, maskPaint)
        maskBmp.recycle()

        return output
    }

    private fun renderExpandedLiquidWaves(canvas: Canvas, w: Float, h: Float) {
        // A. Luminous bright pearl-white sweeping highlight curve behind cover art & title (top-left)
        val leftPearlPath = Path().apply {
            moveTo(0f, 0f)
            lineTo(w * 0.44f, 0f)
            cubicTo(w * 0.34f, h * 0.14f, w * 0.30f, h * 0.30f, w * 0.25f, h * 0.46f)
            cubicTo(w * 0.19f, h * 0.68f, w * 0.12f, h * 0.86f, w * 0.08f, h)
            lineTo(0f, h)
            close()
        }
        val leftPearlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w * 0.42f, h * 0.72f,
                intArrayOf(
                    Color.rgb(165, 168, 174),
                    Color.rgb(112, 114, 118),
                    Color.rgb(218, 220, 224)
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(leftPearlPath, leftPearlPaint)

        // Bright upper-left glowing silver ridge hugging the obsidian cut
        val ridgeGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.34f, h * 0.14f, w * 0.24f,
                intArrayOf(
                    Color.argb(185, 255, 255, 255),
                    Color.argb(80, 225, 230, 238),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, ridgeGlow)

        // B. Sculptural sweeping deep glossy obsidian wave (dominant center/right/bottom pool)
        val obsidianPath = Path().apply {
            moveTo(w * 0.40f, 0f)
            lineTo(w, 0f)
            lineTo(w, h)
            lineTo(w * 0.16f, h)
            cubicTo(w * 0.21f, h * 0.84f, w * 0.28f, h * 0.62f, w * 0.36f, h * 0.48f)
            cubicTo(w * 0.42f, h * 0.38f, w * 0.43f, h * 0.14f, w * 0.40f, 0f)
            close()
        }
        val obsidianPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                w * 0.38f, 0f, w, h,
                intArrayOf(
                    Color.rgb(20, 21, 25),
                    Color.rgb(12, 13, 17),
                    Color.rgb(24, 26, 30),
                    Color.rgb(8, 9, 12)
                ),
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(obsidianPath, obsidianPaint)

        // C. Soft translucent smoky-pearl inner wave sweeping across lower-left to mid-center
        val lowerMistPath = Path().apply {
            moveTo(0f, h * 0.40f)
            cubicTo(w * 0.16f, h * 0.42f, w * 0.26f, h * 0.56f, w * 0.40f, h * 0.56f)
            cubicTo(w * 0.56f, h * 0.56f, w * 0.62f, h * 0.44f, w * 0.74f, h * 0.46f)
            cubicTo(w * 0.85f, h * 0.48f, w * 0.90f, h * 0.72f, w * 0.95f, h)
            lineTo(0f, h)
            close()
        }
        val lowerMistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, h * 0.42f, w * 0.85f, h,
                intArrayOf(
                    Color.argb(175, 196, 198, 204),
                    Color.argb(105, 124, 126, 134),
                    Color.argb(225, 240, 242, 246),
                    Color.argb(24, 14, 16, 20)
                ),
                floatArrayOf(0f, 0.38f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(lowerMistPath, lowerMistPaint)

        // D. Signature deep obsidian lower-center basin curving smoothly behind the Play/Pause disc
        val bottomBasinPath = Path().apply {
            moveTo(w * 0.18f, h)
            cubicTo(w * 0.26f, h * 0.78f, w * 0.44f, h * 0.58f, w * 0.68f, h * 0.58f)
            cubicTo(w * 0.84f, h * 0.58f, w * 0.90f, h * 0.78f, w * 0.94f, h)
            close()
        }
        val bottomBasinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.54f, h * 0.84f, w * 0.46f,
                intArrayOf(
                    Color.rgb(22, 23, 27),
                    Color.rgb(10, 11, 14),
                    Color.rgb(34, 36, 42)
                ),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(bottomBasinPath, bottomBasinPaint)

        // E. Luminous milky-white glowing crest curling around right duration area (like 2:32 crest)
        val rightCrestPath = Path().apply {
            moveTo(w * 0.60f, h * 0.56f)
            cubicTo(w * 0.72f, h * 0.40f, w * 0.85f, h * 0.32f, w, h * 0.36f)
            lineTo(w, h * 0.76f)
            cubicTo(w * 0.92f, h * 0.68f, w * 0.82f, h * 0.54f, w * 0.60f, h * 0.56f)
            close()
        }
        val rightCrestPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                w * 0.62f, h * 0.52f, w * 0.98f, h * 0.46f,
                intArrayOf(
                    Color.argb(40, 210, 215, 224),
                    Color.argb(230, 248, 250, 255),
                    Color.argb(145, 200, 204, 212)
                ),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(rightCrestPath, rightCrestPaint)

        // Subtle soft dark upper-left text backing so white title/artist stay razor-readable over pearl glow
        val textContrastVeil = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h * 0.62f,
                intArrayOf(
                    Color.argb(110, 14, 16, 22),
                    Color.argb(52, 16, 18, 24),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h * 0.62f, textContrastVeil)

        // F. Optical Chromatic Prism Refraction hugging the curved liquid wave edges!
        // 1) Top-center curve: fiery amber -> coral -> electric cyan -> royal blue
        val topPrismEdge = Path().apply {
            moveTo(w * 0.40f, 0f)
            cubicTo(w * 0.44f, h * 0.14f, w * 0.62f, h * 0.08f, w * 0.78f, h * 0.16f)
            cubicTo(w * 0.89f, h * 0.22f, w * 0.96f, h * 0.26f, w, h * 0.28f)
        }
        drawChromaticEdge(
            canvas = canvas,
            path = topPrismEdge,
            outerColor = Color.rgb(38, 128, 255),    // royal blue
            midColor = Color.rgb(62, 224, 255),      // electric cyan
            innerColor = Color.rgb(255, 162, 54),    // fiery amber
            coreColor = Color.rgb(255, 76, 48),      // coral red
            scale = 1.0f
        )

        // 2) Bottom-left curved edge: glowing amber-gold -> tangerine -> crimson
        val bottomLeftPrismEdge = Path().apply {
            moveTo(w * 0.18f, h)
            cubicTo(w * 0.22f, h * 0.86f, w * 0.30f, h * 0.76f, w * 0.42f, h * 0.74f)
        }
        drawChromaticEdge(
            canvas = canvas,
            path = bottomLeftPrismEdge,
            outerColor = Color.rgb(255, 110, 36),    // tangerine
            midColor = Color.rgb(255, 58, 52),       // crimson red
            innerColor = Color.rgb(255, 198, 66),    // sunlit gold
            coreColor = Color.rgb(255, 240, 195),    // warm white
            scale = 0.85f
        )

        // 3) Lower-right crest curve: iconic glowing amber/red/cyan dispersion flare
        val bottomRightPrismEdge = Path().apply {
            moveTo(w * 0.74f, h * 0.56f)
            cubicTo(w * 0.86f, h * 0.58f, w * 0.92f, h * 0.78f, w * 0.94f, h)
        }
        drawChromaticEdge(
            canvas = canvas,
            path = bottomRightPrismEdge,
            outerColor = Color.rgb(52, 198, 255),    // whisper cyan
            midColor = Color.rgb(255, 72, 42),       // fiery red-orange
            innerColor = Color.rgb(255, 178, 52),    // warm amber
            coreColor = Color.rgb(255, 246, 210),    // incandescent white
            scale = 0.95f
        )
    }

    private fun renderCompactLiquidWaves(canvas: Canvas, w: Float, h: Float) {
        // Sculpted diagonal pearl-silver fold on left sweeping into deep obsidian pool on right
        val obsidianPath = Path().apply {
            moveTo(w * 0.36f, 0f)
            lineTo(w, 0f)
            lineTo(w, h)
            lineTo(w * 0.22f, h)
            cubicTo(w * 0.30f, h * 0.74f, w * 0.34f, h * 0.34f, w * 0.36f, 0f)
            close()
        }
        val obsidianPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                w * 0.32f, 0f, w, h,
                intArrayOf(
                    Color.rgb(20, 21, 26),
                    Color.rgb(10, 11, 15),
                    Color.rgb(22, 24, 30)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(obsidianPath, obsidianPaint)

        // Bright right-corner pearl crest
        val rightCrest = Path().apply {
            moveTo(w * 0.74f, h)
            cubicTo(w * 0.84f, h * 0.54f, w * 0.92f, h * 0.36f, w, h * 0.38f)
            lineTo(w, h)
            close()
        }
        val crestPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                w * 0.76f, h, w, h * 0.36f,
                intArrayOf(
                    Color.argb(60, 220, 225, 232),
                    Color.argb(215, 245, 248, 255)
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(rightCrest, crestPaint)

        // Subtle left-side dark contrast veil for crisp white title/artist
        val veil = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w * 0.55f, 0f,
                intArrayOf(Color.argb(120, 14, 16, 22), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w * 0.55f, h, veil)

        // Chromatic wave dispersion arcs
        val topArc = Path().apply {
            moveTo(w * 0.36f, 0f)
            cubicTo(w * 0.44f, h * 0.24f, w * 0.64f, h * 0.16f, w * 0.84f, h * 0.28f)
        }
        drawChromaticEdge(
            canvas = canvas,
            path = topArc,
            outerColor = Color.rgb(38, 128, 255),
            midColor = Color.rgb(62, 224, 255),
            innerColor = Color.rgb(255, 162, 54),
            coreColor = Color.rgb(255, 76, 48),
            scale = 0.62f
        )

        val rightArc = Path().apply {
            moveTo(w * 0.74f, h)
            cubicTo(w * 0.84f, h * 0.64f, w * 0.90f, h * 0.48f, w, h * 0.44f)
        }
        drawChromaticEdge(
            canvas = canvas,
            path = rightArc,
            outerColor = Color.rgb(52, 198, 255),
            midColor = Color.rgb(255, 72, 42),
            innerColor = Color.rgb(255, 178, 52),
            coreColor = Color.rgb(255, 246, 210),
            scale = 0.58f
        )
    }

    /**
     * Paints a silky feathered multi-band chromatic prism dispersion stroke along any curved wave path.
     * Deterministic across HW/SW Android Canvas and Robolectric Native Graphics.
     */
    private fun drawChromaticEdge(
        canvas: Canvas,
        path: Path,
        outerColor: Int,
        midColor: Int,
        innerColor: Int,
        coreColor: Int,
        scale: Float
    ) {
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        // Wide cool outer aura
        strokePaint.strokeWidth = 11.5f * scale
        strokePaint.color = withAlpha(outerColor, 46)
        canvas.drawPath(path, strokePaint)

        // Electric cyan / tangerine mid feather
        strokePaint.strokeWidth = 7.2f * scale
        strokePaint.color = withAlpha(midColor, 95)
        canvas.drawPath(path, strokePaint)

        // Fiery amber / crimson refraction band
        strokePaint.strokeWidth = 4.0f * scale
        strokePaint.color = withAlpha(innerColor, 155)
        canvas.drawPath(path, strokePaint)

        // Crisp hot specular refraction core
        strokePaint.strokeWidth = 1.9f * scale
        strokePaint.color = withAlpha(coreColor, 190)
        canvas.drawPath(path, strokePaint)
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
