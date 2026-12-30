package com.example

import android.app.Notification
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.example.playback.AlbumArtworkStyleHelper
import com.example.playback.SurWaveMediaNotificationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AlbumArtworkStyleHelperTest {

    @Test
    fun extractDominantColor_distinguishesRedBlueAndGreenCovers() {
        val redPixels = IntArray(64) { 0xFFE63946.toInt() }
        val bluePixels = IntArray(64) { 0xFF1D6CE0.toInt() }
        val greenPixels = IntArray(64) { 0xFF1DB954.toInt() }

        val redColor = AlbumArtworkStyleHelper.extractDominantColorFromPixels(redPixels)
        val blueColor = AlbumArtworkStyleHelper.extractDominantColorFromPixels(bluePixels)
        val greenColor = AlbumArtworkStyleHelper.extractDominantColorFromPixels(greenPixels)

        assertTrue("Red cover should stay red-dominant", Color.red(redColor) > Color.blue(redColor))
        assertTrue("Blue cover should stay blue-dominant", Color.blue(blueColor) > Color.red(blueColor))
        assertTrue("Green cover should stay green-dominant", Color.green(greenColor) > Color.red(greenColor))
        assertNotEquals(redColor, blueColor)
        assertNotEquals(blueColor, greenColor)
    }

    @Test
    fun deriveTranslucentCardTint_returnsReadableDarkGlassTone() {
        val brightYellow = 0xFFFFEE00.toInt()
        val accent = AlbumArtworkStyleHelper.clampColorForReadableGlass(brightYellow)
        val tint = AlbumArtworkStyleHelper.deriveTranslucentCardTint(accent)

        // Ensure white notification text remains crisp against the darkened translucent surface
        assertTrue("Tint red must be darkened", Color.red(tint) <= 115)
        assertTrue("Tint green must be darkened", Color.green(tint) <= 115)
        assertTrue("Tint blue must be darkened", Color.blue(tint) <= 125)
    }

    @Test
    fun createRoundedGlassArtwork_producesTransparentRoundedCorners() {
        val src = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        Canvas(src).drawColor(0xFF4F46E5.toInt())

        val rounded = AlbumArtworkStyleHelper.createRoundedGlassArtwork(src, 128, 0xFF4F46E5.toInt())
        assertEquals(128, rounded.width)
        assertEquals(128, rounded.height)
        // Outer corner pixel must be clipped transparent (rounded corner!)
        assertEquals(0, Color.alpha(rounded.getPixel(0, 0)))
        // Center pixel must remain opaque artwork
        assertEquals(255, Color.alpha(rounded.getPixel(64, 64)))
        src.recycle()
        rounded.recycle()
    }

    @Test
    fun applyDynamicColorStyle_colorizesPreApi36_andPreservesApi36LiveUpdateEligibility() {
        val accent = 0xFF3A86FF.toInt()
        val tint = 0xFF1F3050.toInt()

        val n35 = Notification().apply { extras = android.os.Bundle() }
        SurWaveMediaNotificationProvider.applyDynamicColorStyle(n35, accent, tint, sdkInt = 35)
        assertEquals(tint, n35.color)
        assertTrue(n35.extras.getBoolean(Notification.EXTRA_COLORIZED))

        val n36 = Notification().apply { extras = android.os.Bundle() }
        SurWaveMediaNotificationProvider.applyDynamicColorStyle(n36, accent, tint, sdkInt = 36)
        assertEquals(accent, n36.color)
        assertFalse(n36.extras.getBoolean(Notification.EXTRA_COLORIZED))
    }

    @Test
    fun getOrCreateDefaultStyle_returnsRoundedDarkBlueDynamicGlassArtwork() {
        val defaultStyle = AlbumArtworkStyleHelper.getOrCreateDefaultStyle(128)
        assertEquals(128, defaultStyle.roundedGlassBitmap.width)
        assertEquals(128, defaultStyle.roundedGlassBitmap.height)
        // Outer corner must be transparent for crisp rounded-glass look
        assertEquals(0, Color.alpha(defaultStyle.roundedGlassBitmap.getPixel(0, 0)))
        // Center pixel must remain opaque
        assertEquals(255, Color.alpha(defaultStyle.roundedGlassBitmap.getPixel(64, 64)))
        // Default Dynamic Glass theme stays blue-dominant
        assertTrue(Color.blue(defaultStyle.dynamicAccentArgb) > Color.red(defaultStyle.dynamicAccentArgb))
        assertTrue(Color.blue(defaultStyle.translucentCardTintArgb) >= Color.red(defaultStyle.translucentCardTintArgb))
    }

    @Test
    fun deriveComplementaryAccent_shiftsHueWhilePreservingOpaqueAlpha() {
        val primary = 0xFF5B9CFF.toInt()
        val complementary = AlbumArtworkStyleHelper.deriveComplementaryAccent(primary)
        assertEquals(255, Color.alpha(complementary))
        assertNotEquals(primary, complementary)
    }

    @Test
    fun loadAndStyle_missingOrCorruptedUri_fallsBackToDefaultGlassStyle() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val missing = AlbumArtworkStyleHelper.loadAndStyle(context, "   ", 128)
        val invalid = AlbumArtworkStyleHelper.loadAndStyle(context, "content://nonexistent.invalid/cover/99999", 128)
        val expected = AlbumArtworkStyleHelper.getOrCreateDefaultStyle(128)

        assertEquals(expected.sourceKey, missing.sourceKey)
        assertEquals(expected.dynamicAccentArgb, missing.dynamicAccentArgb)
        assertEquals(expected.sourceKey, invalid.sourceKey)
        assertEquals(expected.translucentCardTintArgb, invalid.translucentCardTintArgb)
    }
}
