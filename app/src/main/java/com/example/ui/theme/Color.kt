package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

// Shared vibrant brand accents (look extraordinary in both Dark Night & Light Day modes)
val CrimsonRose = Color(0xFFFA2D55)
val ElectricTeal = Color(0xFF00BFA5)
val VioletGlow = Color(0xFF7C5CFF)
val AmberGold = Color(0xFFF2A93B)
val DangerRed = Color(0xFFFF4D5E)
val SuccessGreen = Color(0xFF10B981)

// Legacy static constants (used as defaults for dark scheme)
val ObsidianBg = Color(0xFF09090D)
val ElevatedCharcoal = Color(0xFF13131B)
val CardSurface = Color(0xFF181822)
val GlassSurface = Color(0x14FFFFFF)
val GlassSurfaceStrong = Color(0x22FFFFFF)
val GlassBorder = Color(0x1FFFFFFF)
val FrostWhite = Color(0xFFF5F5F7)
val SoftSilver = Color(0xFFA8A8B8)
val MutedSlate = Color(0xFF6B6B7D)
val SubtleDivider = Color(0x14FFFFFF)

fun wcagContrastRatio(fg: Color, bg: Color): Float {
    val l1 = fg.luminance()
    val l2 = bg.luminance()
    return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
}

/**
 * Picks crisp dark ink or pure white depending on WCAG contrast against [background].
 */
fun contrastContentColor(background: Color): Color {
    val darkInk = Color(0xFF0E1015)
    val white = Color.White
    return if (wcagContrastRatio(darkInk, background) >= wcagContrastRatio(white, background)) {
        darkInk
    } else {
        white
    }
}

/**
 * Ensures [preferred] text meets [minRatio] WCAG contrast against every supplied [backgrounds]
 * (including composited translucent glass cards over ambient theme orbs).
 */
fun ensureReadableText(
    preferred: Color,
    backgrounds: List<Color>,
    minRatio: Float,
    isDark: Boolean
): Color {
    val worstRatio: (Color) -> Float = { candidate ->
        backgrounds.minOfOrNull { wcagContrastRatio(candidate, it) } ?: 21f
    }
    if (worstRatio(preferred) >= minRatio) return preferred
    val target = if (isDark) Color.White else Color(0xFF080A0F)
    for (step in 1..10) {
        val t = step * 0.10f
        val candidate = Color(
            red = preferred.red + (target.red - preferred.red) * t,
            green = preferred.green + (target.green - preferred.green) * t,
            blue = preferred.blue + (target.blue - preferred.blue) * t,
            alpha = 1f
        )
        if (worstRatio(candidate) >= minRatio) return candidate
    }
    return target
}

/**
 * Automatically darkens or brightens [accent] until it reaches readable contrast (>= [minRatio])
 * against every surface in [surfaces], guaranteeing accent text is never washed out across any theme.
 */
fun ensureReadableAccent(accent: Color, surfaces: List<Color>, isDark: Boolean, minRatio: Float = 4.6f): Color {
    val worstRatio: (Color) -> Float = { candidate ->
        surfaces.minOfOrNull { wcagContrastRatio(candidate, it) } ?: 21f
    }
    if (worstRatio(accent) >= minRatio) return accent
    val target = if (isDark) Color.White else Color(0xFF080A0F)
    for (step in 1..10) {
        val t = step * 0.10f
        val candidate = Color(
            red = accent.red + (target.red - accent.red) * t,
            green = accent.green + (target.green - accent.green) * t,
            blue = accent.blue + (target.blue - accent.blue) * t,
            alpha = 1f
        )
        if (worstRatio(candidate) >= minRatio) return candidate
    }
    return target
}

fun ensureReadableAccent(accent: Color, surface: Color, isDark: Boolean): Color =
    ensureReadableAccent(accent, listOf(surface), isDark, 4.5f)

@Immutable
data class SurWaveColors(
    val isDark: Boolean,
    val background: Color,
    val elevated: Color,
    val card: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val divider: Color,
    val miniPlayerBg: Color,
    val navBarBg: Color,
    val sheetBg: Color,
    val accent: Color = CrimsonRose,
    val secondary: Color = ElectricTeal,
    val tertiary: Color = VioletGlow,
    val amber: Color = AmberGold,
    val danger: Color = DangerRed,
    val success: Color = SuccessGreen,
    val glassBorderBright: Color = Color(0x47FFFFFF),
    val glassBorderFade: Color = Color(0x14FFFFFF),
    val orbPrimary: Color = Color(0x66FA2D55),
    val orbSecondary: Color = Color(0x3DFFFFFF),
    val onAccent: Color = Color.White,
    val onSecondary: Color = Color.White,
    val accentText: Color = CrimsonRose
)

val DarkSurWaveColors = SurWaveColors(
    isDark = true,
    background = Color(0xFF09090D),
    elevated = Color(0xFF13131B),
    card = Color(0xFF181822),
    glassSurface = Color(0x14FFFFFF),
    glassSurfaceStrong = Color(0x24FFFFFF),
    glassBorder = Color(0x1FFFFFFF),
    textPrimary = Color(0xFFF6F7FB),
    textSecondary = Color(0xFFD2D6E6),
    textMuted = Color(0xFFB4BBD0),
    divider = Color(0x18FFFFFF),
    miniPlayerBg = Color(0xC2180A0F),
    navBarBg = Color(0xBA12070B),
    sheetBg = Color(0xFF140B10),
    glassBorderBright = Color(0x47FFFFFF),
    glassBorderFade = Color(0x12FFFFFF),
    orbPrimary = Color(0x66FA2D55),
    orbSecondary = Color(0x33F2A93B),
    onAccent = Color.White,
    onSecondary = Color(0xFF0E1015),
    accentText = Color(0xFFFF7A96)
)

val LightSurWaveColors = SurWaveColors(
    isDark = false,
    background = Color(0xFFF4F5FA),
    elevated = Color(0xFFFFFFFF),
    card = Color(0xFFFFFFFF),
    glassSurface = Color(0xCCFFFFFF),
    glassSurfaceStrong = Color(0xF2FFFFFF),
    glassBorder = Color(0x1A111827),
    textPrimary = Color(0xFF12141E),
    textSecondary = Color(0xFF34384C),
    textMuted = Color(0xFF51576E),
    divider = Color(0x14111827),
    miniPlayerBg = Color(0xE0FFFFFF),
    navBarBg = Color(0xE0FFFFFF),
    sheetBg = Color(0xFFF9FAFD),
    glassBorderBright = Color(0xD9FFFFFF),
    glassBorderFade = Color(0x24111827),
    orbPrimary = Color(0x2EFA2D55),
    orbSecondary = Color(0x227C5CFF),
    onAccent = Color.White,
    onSecondary = Color(0xFF0E1015),
    accentText = Color(0xFFC81E45)
)
