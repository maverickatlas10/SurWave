package com.example.playback

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.util.LruCache
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Cached styled artwork bundle derived from a track's album cover:
 * - [roundedGlassBitmap]: crisp rounded-corner album art with subtle translucent glass rim
 * - [dynamicAccentArgb]: vibrant, luminance-safe color extracted from the cover
 * - [translucentCardTintArgb]: rich darkened surface tint derived from the cover
 * - [compactJpegBytes]: small JPEG payload suitable for MediaMetadata artworkData
 */
data class StyledArtworkResult(
    val sourceKey: String,
    val roundedGlassBitmap: Bitmap,
    val dynamicAccentArgb: Int,
    val complementaryAccentArgb: Int,
    val translucentCardTintArgb: Int,
    val compactJpegBytes: ByteArray? = null
)

/**
 * Pure-Android album art dynamic color extractor and translucent rounded-corner bitmap styler
 * built strictly on public Android Graphics APIs (zero extra dependencies, zero hidden APIs).
 */
object AlbumArtworkStyleHelper {

    private const val DEFAULT_ACCENT = 0xFF5B9CFF.toInt() // Subtle premium Dynamic Glass blue
    private const val DEFAULT_TINT = 0xFF141E32.toInt()   // Deep translucent dark-blue glass
    private const val DEFAULT_STYLE_KEY = "__surwave_default_glass__"
    private const val CACHE_MAX_ENTRIES = 16
    private const val DEFAULT_ICON_SIZE_PX = 256
    private const val ARTWORK_BYTES_MAX_PX = 384

    private val styleCache = object : LruCache<String, StyledArtworkResult>(CACHE_MAX_ENTRIES) {}
    private val bytesCache = object : LruCache<String, ByteArray>(CACHE_MAX_ENTRIES) {}

    fun getCached(sourceKey: String): StyledArtworkResult? =
        if (sourceKey.isBlank()) null else synchronized(styleCache) { styleCache.get(sourceKey) }

    fun getCachedArtworkBytes(sourceKey: String): ByteArray? =
        if (sourceKey.isBlank()) null else synchronized(bytesCache) { bytesCache.get(sourceKey) }

    /**
     * Returns the cached default Dynamic Glass dark-blue artwork used when a track has
     * missing, unreadable, or corrupted album artwork.
     */
    fun getOrCreateDefaultStyle(iconSizePx: Int = DEFAULT_ICON_SIZE_PX): StyledArtworkResult {
        val size = iconSizePx.coerceIn(64, 512)
        val cacheKey = "${DEFAULT_STYLE_KEY}_$size"
        getCached(cacheKey)?.let { return it }
        val bmp = createDefaultGlassArtwork(size)
        val jpegBytes = encodeCompactJpeg(bmp, ARTWORK_BYTES_MAX_PX)
        val result = StyledArtworkResult(
            sourceKey = DEFAULT_STYLE_KEY,
            roundedGlassBitmap = bmp,
            dynamicAccentArgb = DEFAULT_ACCENT,
            complementaryAccentArgb = deriveComplementaryAccent(DEFAULT_ACCENT),
            translucentCardTintArgb = DEFAULT_TINT,
            compactJpegBytes = jpegBytes
        )
        synchronized(styleCache) { styleCache.put(cacheKey, result) }
        if (jpegBytes != null) {
            synchronized(bytesCache) { bytesCache.put(DEFAULT_STYLE_KEY, jpegBytes) }
        }
        return result
    }

    fun getOrCreateDefaultArtworkBytes(): ByteArray? =
        getCachedArtworkBytes(DEFAULT_STYLE_KEY) ?: getOrCreateDefaultStyle().compactJpegBytes

    /**
     * Loads, extracts dynamic & complementary colors, composites the rounded-corner glass
     * artwork bitmap, and caches the result. Falls back gracefully to the default glass theme
     * if artwork is missing or corrupted. Safe to call on Dispatchers.IO.
     */
    fun loadAndStyle(
        context: Context,
        artworkUri: String?,
        iconSizePx: Int = DEFAULT_ICON_SIZE_PX
    ): StyledArtworkResult {
        val key = artworkUri?.trim()?.takeIf { it.isNotEmpty() } ?: return getOrCreateDefaultStyle(iconSizePx)
        getCached(key)?.let { return it }

        val raw = loadScaledBitmap(context.applicationContext, key, max(iconSizePx, 256))
            ?: return getOrCreateDefaultStyle(iconSizePx)
        val accent = extractDynamicColor(raw)
        val complementary = deriveComplementaryAccent(accent)
        val tint = deriveTranslucentCardTint(accent)
        val rounded = createRoundedGlassArtwork(raw, iconSizePx, accent)
        val jpegBytes = encodeCompactJpeg(raw, ARTWORK_BYTES_MAX_PX)
        if (raw !== rounded && !raw.isRecycled) {
            raw.recycle()
        }

        val result = StyledArtworkResult(
            sourceKey = key,
            roundedGlassBitmap = rounded,
            dynamicAccentArgb = accent,
            complementaryAccentArgb = complementary,
            translucentCardTintArgb = tint,
            compactJpegBytes = jpegBytes
        )
        synchronized(styleCache) { styleCache.put(key, result) }
        if (jpegBytes != null) {
            synchronized(bytesCache) { bytesCache.put(key, jpegBytes) }
        }
        return result
    }

    /**
     * Fast in-memory JPEG encoding for bundled drawable resources used inside MediaMetadata.
     */
    fun getOrEncodeResourceBytes(context: Context, resId: Int, key: String): ByteArray? {
        getCachedArtworkBytes(key)?.let { return it }
        return runCatching {
            val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, optsBounds)
            val sample = computeInSampleSize(optsBounds.outWidth, optsBounds.outHeight, ARTWORK_BYTES_MAX_PX)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bmp = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return null
            val bytes = encodeCompactJpeg(bmp, ARTWORK_BYTES_MAX_PX)
            if (!bmp.isRecycled) bmp.recycle()
            if (bytes != null) {
                synchronized(bytesCache) { bytesCache.put(key, bytes) }
            }
            bytes
        }.getOrNull()
    }

    /**
     * Pure pixel-based dynamic color extractor (JVM-testable with any ARGB IntArray).
     * Prefers saturated, mid-luminance hues so white lock-screen text stays readable.
     */
    fun extractDominantColorFromPixels(pixels: IntArray): Int {
        if (pixels.isEmpty()) return DEFAULT_ACCENT
        // 12 hue buckets (30° each) weighted by saturation & pleasant mid-tone brightness
        val weightSum = DoubleArray(12)
        val rSum = DoubleArray(12)
        val gSum = DoubleArray(12)
        val bSum = DoubleArray(12)
        var fallbackR = 0.0
        var fallbackG = 0.0
        var fallbackB = 0.0
        var fallbackCount = 0

        val hsv = FloatArray(3)
        for (px in pixels) {
            val a = (px ushr 24) and 0xFF
            if (a < 180) continue
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            fallbackR += r
            fallbackG += g
            fallbackB += b
            fallbackCount++

            rgbToHsvPure(r, g, b, hsv)
            val sat = hsv[1]
            val valLum = hsv[2]
            if (sat < 0.14f || valLum < 0.12f || valLum > 0.96f) continue

            val bucket = ((hsv[0] / 30f).toInt()).coerceIn(0, 11)
            // Favor vibrant yet balanced tones
            val lumWeight = 1.0 - kotlin.math.abs(valLum - 0.56) * 0.9
            val w = (sat * sat * 2.5 + 0.15) * lumWeight.coerceAtLeast(0.2)
            weightSum[bucket] += w
            rSum[bucket] += r * w
            gSum[bucket] += g * w
            bSum[bucket] += b * w
        }

        var bestBucket = -1
        var bestWeight = 0.0
        for (i in 0 until 12) {
            if (weightSum[i] > bestWeight) {
                bestWeight = weightSum[i]
                bestBucket = i
            }
        }

        val rawArgb = if (bestBucket >= 0 && bestWeight > 0.01) {
            val r = (rSum[bestBucket] / bestWeight).roundToInt().coerceIn(0, 255)
            val g = (gSum[bestBucket] / bestWeight).roundToInt().coerceIn(0, 255)
            val b = (bSum[bestBucket] / bestWeight).roundToInt().coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        } else if (fallbackCount > 0) {
            val r = (fallbackR / fallbackCount).roundToInt().coerceIn(0, 255)
            val g = (fallbackG / fallbackCount).roundToInt().coerceIn(0, 255)
            val b = (fallbackB / fallbackCount).roundToInt().coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        } else {
            return DEFAULT_ACCENT
        }

        return clampColorForReadableGlass(rawArgb)
    }

    /**
     * Adjusts luminance & saturation so extracted colors remain rich and readable on translucent dark glass.
     */
    fun clampColorForReadableGlass(argb: Int): Int {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        val hsv = FloatArray(3)
        rgbToHsvPure(r, g, b, hsv)
        hsv[1] = hsv[1].coerceIn(0.18f, 0.78f)
        hsv[2] = hsv[2].coerceIn(0.28f, 0.72f)
        return hsvToArgbPure(hsv[0], hsv[1], hsv[2])
    }

    /**
     * Produces a deep translucent surface tint blended slightly toward dark slate-blue
     * so Dynamic Glass notifications maintain a premium low-glare dark aesthetic.
     */
    fun deriveTranslucentCardTint(accentArgb: Int): Int {
        val r = (((accentArgb ushr 16) and 0xFF) * 0.40 + 16 * 0.60).roundToInt().coerceIn(14, 108)
        val g = (((accentArgb ushr 8) and 0xFF) * 0.40 + 22 * 0.60).roundToInt().coerceIn(16, 112)
        val b = ((accentArgb and 0xFF) * 0.42 + 38 * 0.58).roundToInt().coerceIn(24, 128)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * Derives a harmonious complementary accent (analogous cool shift) for glass borders & highlights.
     */
    fun deriveComplementaryAccent(accentArgb: Int): Int {
        val r = (accentArgb ushr 16) and 0xFF
        val g = (accentArgb ushr 8) and 0xFF
        val b = accentArgb and 0xFF
        val hsv = FloatArray(3)
        rgbToHsvPure(r, g, b, hsv)
        val shiftedHue = (hsv[0] + 42f) % 360f
        val sat = hsv[1].coerceIn(0.24f, 0.72f)
        val valLum = hsv[2].coerceIn(0.45f, 0.80f)
        return hsvToArgbPure(shiftedHue, sat, valLum)
    }

    /**
     * Generates a premium rounded dark-blue Dynamic Glass default artwork bitmap with subtle
     * equalizer wave bars and a crisp specular glass rim.
     */
    fun createDefaultGlassArtwork(targetSizePx: Int = DEFAULT_ICON_SIZE_PX): Bitmap {
        val size = targetSizePx.coerceIn(64, 512)
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val radius = size * 0.22f
        val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(
                    Color.rgb(24, 42, 78),
                    Color.rgb(16, 22, 38),
                    Color.rgb(34, 62, 112)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        // Minimalist symmetric glass sound-wave bars centered inside the rounded square
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 225, 240, 255)
            style = Paint.Style.FILL
        }
        val barHeights = floatArrayOf(0.18f, 0.34f, 0.50f, 0.30f, 0.18f)
        val barWidth = size * 0.068f
        val gap = size * 0.048f
        val totalW = barHeights.size * barWidth + (barHeights.size - 1) * gap
        val startX = (size - totalW) * 0.5f
        val centerY = size * 0.5f
        barHeights.forEachIndexed { idx, frac ->
            val h = size * frac
            val left = startX + idx * (barWidth + gap)
            val top = centerY - h * 0.5f
            val r = barWidth * 0.5f
            canvas.drawRoundRect(RectF(left, top, left + barWidth, top + h), r, r, barPaint)
        }

        val inset = max(1.5f, size * 0.01f)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, size * 0.016f)
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(
                    Color.argb(155, 200, 225, 255),
                    Color.argb(85, 91, 156, 255),
                    Color.argb(120, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(inset, inset, size - inset, size - inset), radius - inset, radius - inset, rimPaint)
        return output
    }

    fun extractDynamicColor(bitmap: Bitmap): Int {
        val sampleSize = 24
        val scaled = if (bitmap.width > sampleSize || bitmap.height > sampleSize) {
            Bitmap.createScaledBitmap(bitmap, sampleSize, sampleSize, true)
        } else {
            bitmap
        }
        val pixels = IntArray(scaled.width * scaled.height)
        scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
        if (scaled !== bitmap && !scaled.isRecycled) {
            scaled.recycle()
        }
        return extractDominantColorFromPixels(pixels)
    }

    /**
     * Renders crisp rounded corners with a subtle translucent glass specular stroke matching
     * the user's liquid-glass media card reference.
     */
    fun createRoundedGlassArtwork(
        source: Bitmap,
        targetSizePx: Int,
        accentArgb: Int
    ): Bitmap {
        val size = targetSizePx.coerceIn(64, 512)
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val radius = size * 0.22f
        val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())

        // Clip to crisp squircle/rounded corners
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(rect, radius, radius, maskPaint)

        // Draw center-cropped album art inside rounded clip
        val srcPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        }
        val srcSize = min(source.width, source.height)
        val srcLeft = (source.width - srcSize) / 2
        val srcTop = (source.height - srcSize) / 2
        val srcRect = android.graphics.Rect(srcLeft, srcTop, srcLeft + srcSize, srcTop + srcSize)
        canvas.drawBitmap(source, srcRect, rect, srcPaint)

        // Subtle top-to-bottom liquid glass specular highlight rim
        val inset = max(1.5f, size * 0.01f)
        val rimRect = RectF(inset, inset, size - inset, size - inset)
        val rAcc = (accentArgb ushr 16) and 0xFF
        val gAcc = (accentArgb ushr 8) and 0xFF
        val bAcc = accentArgb and 0xFF
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, size * 0.014f)
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(
                    Color.argb(155, 255, 255, 255),
                    Color.argb(70, rAcc, gAcc, bAcc),
                    Color.argb(120, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rimRect, radius - inset, radius - inset, rimPaint)
        return output
    }

    private fun loadScaledBitmap(context: Context, uriString: String, maxSizePx: Int): Bitmap? {
        return runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == ContentResolver.SCHEME_ANDROID_RESOURCE) {
                val resId = uri.lastPathSegment?.toIntOrNull() ?: return null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(context.resources, resId, bounds)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeResource(context.resources, resId, opts)
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
        }.getOrNull()
    }

    private fun encodeCompactJpeg(source: Bitmap, maxSizePx: Int): ByteArray? = runCatching {
        val longest = max(source.width, source.height).coerceAtLeast(1)
        val scaled = if (longest > maxSizePx) {
            val ratio = maxSizePx.toFloat() / longest.toFloat()
            val w = (source.width * ratio).roundToInt().coerceAtLeast(1)
            val h = (source.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(source, w, h, true)
        } else {
            source
        }
        val baos = ByteArrayOutputStream(16 * 1024)
        scaled.compress(Bitmap.CompressFormat.JPEG, 84, baos)
        if (scaled !== source && !scaled.isRecycled) {
            scaled.recycle()
        }
        baos.toByteArray()
    }.getOrNull()

    private fun computeInSampleSize(width: Int, height: Int, reqSize: Int): Int {
        var inSampleSize = 1
        if (height > reqSize || width > reqSize) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqSize && (halfWidth / inSampleSize) >= reqSize) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    /** Pure JVM HSV conversion (no Android framework call needed for unit tests). */
    private fun rgbToHsvPure(r: Int, g: Int, b: Int, out: FloatArray) {
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f
        val maxC = max(rf, max(gf, bf))
        val minC = min(rf, min(gf, bf))
        val delta = maxC - minC

        val h = when {
            delta <= 1e-5f -> 0f
            maxC == rf -> 60f * (((gf - bf) / delta) % 6f)
            maxC == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val s = if (maxC <= 1e-5f) 0f else delta / maxC
        out[0] = h
        out[1] = s
        out[2] = maxC
    }

    private fun hsvToArgbPure(h: Float, s: Float, v: Float): Int {
        val c = v * s
        val x = c * (1f - kotlin.math.abs(((h / 60f) % 2f) - 1f))
        val m = v - c
        val (rf, gf, bf) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((rf + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((gf + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((bf + m) * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun getDefaultTint(): Int = DEFAULT_TINT
}
