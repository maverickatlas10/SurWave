package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentPresets
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.stringsFor

private val SurWaveShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { EnglishStrings }
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }
val LocalSurWaveColors = staticCompositionLocalOf { DarkSurWaveColors }

object SurWave {
    val colors: SurWaveColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSurWaveColors.current
}

@Composable
fun SurWaveTheme(
    language: AppLanguage = AppLanguage.ENGLISH,
    themeMode: ThemeMode = ThemeMode.DARK,
    accentId: String = "crimson",
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val accentPreset = remember(accentId) { AccentPresets.byId(accentId) }
    val strings = remember(language) { stringsFor(language) }
    val typography = remember(language) { buildSurWaveTypography(language) }

    val targetAccent = Color(accentPreset.colorHex)
    val targetSecondary = Color(accentPreset.secondaryHex)
    val targetBg = Color(if (isDark) accentPreset.darkBgHex else accentPreset.lightBgHex)
    val targetSurface = Color(if (isDark) accentPreset.darkSurfaceHex else accentPreset.lightSurfaceHex)
    val targetCard = if (isDark) {
        Color(
            red = (targetSurface.red + 0.03f).coerceAtMost(1f),
            green = (targetSurface.green + 0.03f).coerceAtMost(1f),
            blue = (targetSurface.blue + 0.03f).coerceAtMost(1f),
            alpha = 1f
        )
    } else targetSurface

    val animSpec = androidx.compose.animation.core.tween<Color>(
        durationMillis = 220,
        easing = androidx.compose.animation.core.FastOutSlowInEasing
    )
    val animAccent = androidx.compose.animation.animateColorAsState(targetAccent, animSpec, label = "theme_accent").value
    val animSecondary = androidx.compose.animation.animateColorAsState(targetSecondary, animSpec, label = "theme_secondary").value
    val animBg = androidx.compose.animation.animateColorAsState(targetBg, animSpec, label = "theme_bg").value
    val animSurface = androidx.compose.animation.animateColorAsState(targetSurface, animSpec, label = "theme_surface").value
    val animCard = androidx.compose.animation.animateColorAsState(targetCard, animSpec, label = "theme_card").value

    val glassFill = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.86f)
    val orbPrimaryColor = if (isDark) animAccent.copy(alpha = 0.24f) else animAccent.copy(alpha = 0.16f)
    val orbSecondaryColor = if (isDark) animSecondary.copy(alpha = 0.18f) else animSecondary.copy(alpha = 0.12f)

    val onAccent = remember(animAccent) { contrastContentColor(animAccent) }
    val onSecondary = remember(animSecondary) { contrastContentColor(animSecondary) }
    val effectiveSurfaces = remember(animBg, animSurface, glassFill, orbPrimaryColor) {
        val orbOverBg = orbPrimaryColor.compositeOver(animBg)
        val glassOverBg = glassFill.compositeOver(animBg)
        val glassOverOrb = glassFill.compositeOver(orbOverBg)
        listOf(animBg, animSurface, orbOverBg, glassOverBg, glassOverOrb)
    }

    val readableAccentText = remember(animAccent, effectiveSurfaces, isDark) {
        ensureReadableAccent(animAccent, effectiveSurfaces, isDark, minRatio = 4.6f)
    }

    val base = if (isDark) DarkSurWaveColors else LightSurWaveColors
    val adaptiveTextPrimary = remember(base.textPrimary, effectiveSurfaces, isDark) {
        ensureReadableText(base.textPrimary, effectiveSurfaces, minRatio = 7.0f, isDark = isDark)
    }
    val adaptiveTextSecondary = remember(base.textSecondary, effectiveSurfaces, isDark) {
        ensureReadableText(base.textSecondary, effectiveSurfaces, minRatio = 5.0f, isDark = isDark)
    }
    val adaptiveTextMuted = remember(base.textMuted, effectiveSurfaces, isDark) {
        ensureReadableText(base.textMuted, effectiveSurfaces, minRatio = 4.5f, isDark = isDark)
    }

    val palette = remember(
        isDark, animBg, animSurface, animCard, animAccent, animSecondary, glassFill, orbPrimaryColor, orbSecondaryColor,
        onAccent, onSecondary, readableAccentText, adaptiveTextPrimary, adaptiveTextSecondary, adaptiveTextMuted
    ) {
        base.copy(
            background = animBg,
            elevated = animSurface,
            card = animCard,
            glassSurface = glassFill,
            glassSurfaceStrong = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.94f),
            glassBorder = if (isDark) Color.White.copy(alpha = 0.20f) else animAccent.copy(alpha = 0.20f),
            glassBorderBright = if (isDark) Color.White.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.96f),
            glassBorderFade = if (isDark) Color.White.copy(alpha = 0.07f) else animAccent.copy(alpha = 0.12f),
            textPrimary = adaptiveTextPrimary,
            textSecondary = adaptiveTextSecondary,
            textMuted = adaptiveTextMuted,
            orbPrimary = orbPrimaryColor,
            orbSecondary = orbSecondaryColor,
            miniPlayerBg = if (isDark) animSurface.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.90f),
            navBarBg = if (isDark) animBg.copy(alpha = 0.84f) else Color.White.copy(alpha = 0.92f),
            sheetBg = animSurface,
            accent = animAccent,
            secondary = animSecondary,
            onAccent = onAccent,
            onSecondary = onSecondary,
            accentText = readableAccentText
        )
    }

    val scheme = remember(isDark, palette) {
        if (isDark) {
            darkColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                primaryContainer = palette.card,
                onPrimaryContainer = palette.textPrimary,
                secondary = palette.secondary,
                onSecondary = palette.onSecondary,
                secondaryContainer = palette.elevated,
                onSecondaryContainer = palette.textPrimary,
                tertiary = VioletGlow,
                onTertiary = Color.White,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.elevated,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.card,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.glassBorder,
                outlineVariant = palette.divider,
                error = DangerRed,
                onError = Color.White
            )
        } else {
            lightColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                primaryContainer = palette.accent.copy(alpha = 0.14f),
                onPrimaryContainer = palette.textPrimary,
                secondary = palette.secondary,
                onSecondary = palette.onSecondary,
                secondaryContainer = palette.secondary.copy(alpha = 0.14f),
                onSecondaryContainer = palette.textPrimary,
                tertiary = VioletGlow,
                onTertiary = Color.White,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.elevated,
                onSurface = palette.textPrimary,
                surfaceVariant = Color(0xFFECEEF6),
                onSurfaceVariant = palette.textSecondary,
                outline = palette.glassBorder,
                outlineVariant = palette.divider,
                error = DangerRed,
                onError = Color.White
            )
        }
    }

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalAppLanguage provides language,
        LocalSurWaveColors provides palette
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = SurWaveShapes,
            content = content
        )
    }
}
