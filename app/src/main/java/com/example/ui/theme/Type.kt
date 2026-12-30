package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppLanguage

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

/**
 * Noto Sans Bengali provides clean matras, conjuncts (যুক্তাক্ষর), and balanced baselines on Android.
 * Paired with zero letter-spacing and generous line-height to eliminate awkward/clipped Bangla text.
 */
val NotoSansBengali = FontFamily(
    Font(R.font.noto_sans_bengali, FontWeight.Normal),
    Font(R.font.noto_sans_bengali, FontWeight.Medium),
    Font(R.font.noto_sans_bengali, FontWeight.SemiBold),
    Font(R.font.noto_sans_bengali, FontWeight.Bold)
)

fun buildSurWaveTypography(language: AppLanguage): Typography {
    val isBn = language == AppLanguage.BANGLA
    val activeFamily = if (isBn) NotoSansBengali else PlusJakartaSans
    val platformStyle = if (isBn) PlatformTextStyle(includeFontPadding = true) else null
    // Zero letter-spacing for Bangla protects conjunct ligatures (যুক্তাক্ষর) from breaking apart!
    val tight = if (isBn) 0.sp else (-0.3).sp
    val looserLine = if (isBn) 1.18f else 1.0f

    return Typography(
        displaySmall = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (isBn) 26.sp else 29.sp,
            lineHeight = (36f * looserLine).sp,
            letterSpacing = tight,
            platformStyle = platformStyle
        ),
        headlineMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (isBn) 22.sp else 24.sp,
            lineHeight = (30f * looserLine).sp,
            letterSpacing = tight,
            platformStyle = platformStyle
        ),
        headlineSmall = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (isBn) 19.sp else 20.sp,
            lineHeight = (27f * looserLine).sp,
            letterSpacing = 0.sp,
            platformStyle = platformStyle
        ),
        titleLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (isBn) 17.sp else 18.sp,
            lineHeight = (25f * looserLine).sp,
            letterSpacing = 0.sp,
            platformStyle = platformStyle
        ),
        titleMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (isBn) 15.5.sp else 16.sp,
            lineHeight = (23f * looserLine).sp,
            letterSpacing = 0.sp,
            platformStyle = platformStyle
        ),
        titleSmall = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Medium,
            fontSize = if (isBn) 14.sp else 14.sp,
            lineHeight = (21f * looserLine).sp,
            letterSpacing = 0.sp,
            platformStyle = platformStyle
        ),
        bodyLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isBn) 14.5.sp else 15.sp,
            lineHeight = (23f * looserLine).sp,
            letterSpacing = 0.sp,
            platformStyle = platformStyle
        ),
        bodyMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isBn) 13.sp else 13.sp,
            lineHeight = (20f * looserLine).sp,
            letterSpacing = 0.sp,
            platformStyle = platformStyle
        ),
        bodySmall = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isBn) 12.sp else 12.sp,
            lineHeight = (18f * looserLine).sp,
            letterSpacing = 0.sp,
            platformStyle = platformStyle
        ),
        labelLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (isBn) 13.sp else 13.sp,
            lineHeight = (19f * looserLine).sp,
            letterSpacing = 0.sp,
            platformStyle = platformStyle
        ),
        labelMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Medium,
            fontSize = if (isBn) 11.5.sp else 11.sp,
            lineHeight = (16f * looserLine).sp,
            letterSpacing = 0.sp,
            platformStyle = platformStyle
        ),
        labelSmall = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Medium,
            fontSize = if (isBn) 10.5.sp else 10.sp,
            lineHeight = (15f * looserLine).sp,
            letterSpacing = 0.sp,
            fontFeatureSettings = if (isBn) null else "tnum",
            platformStyle = platformStyle
        )
    )
}
