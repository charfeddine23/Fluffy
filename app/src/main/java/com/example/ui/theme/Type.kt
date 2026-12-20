package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Shared editor & reader font family.
 * [FontFamily.SansSerif] maps to system Sans-Serif (which includes native Italic & BoldItalic
 * font files for Latin) and pairs with [FontSynthesis.All] so Arabic and fallback scripts
 * synthesize a clean oblique slant when [androidx.compose.ui.text.font.FontStyle.Italic] is active.
 */
val EditorFontFamily: FontFamily = FontFamily.SansSerif

fun buildAppTypography(
    fontFamily: FontFamily = EditorFontFamily,
    fontScale: Float = 1.0f,
    lineHeightMultiplier: Float = 1.0f
): Typography {
    val safeFontScale = fontScale.coerceIn(0.85f, 1.35f)
    val safeLineScale = lineHeightMultiplier.coerceIn(0.95f, 1.40f)
    val base = Typography()

    fun TextStyle.scaled(): TextStyle {
        val baseSize = if (fontSize.isSp) fontSize.value else 14f
        val baseLine = if (lineHeight.isSp) lineHeight.value else (baseSize * 1.4f)
        return copy(
            fontFamily = fontFamily,
            fontSynthesis = FontSynthesis.All,
            fontSize = (baseSize * safeFontScale).sp,
            lineHeight = (baseLine * safeFontScale * safeLineScale).sp
        )
    }

    return Typography(
        displayLarge = base.displayLarge.scaled(),
        displayMedium = base.displayMedium.scaled(),
        displaySmall = base.displaySmall.scaled(),
        headlineLarge = base.headlineLarge.scaled(),
        headlineMedium = base.headlineMedium.scaled(),
        headlineSmall = base.headlineSmall.scaled(),
        titleLarge = TextStyle(
            fontFamily = fontFamily,
            fontSynthesis = FontSynthesis.All,
            fontWeight = FontWeight.Bold,
            fontSize = (22f * safeFontScale).sp,
            lineHeight = (28f * safeFontScale * safeLineScale).sp,
            letterSpacing = (-0.25).sp
        ),
        titleMedium = TextStyle(
            fontFamily = fontFamily,
            fontSynthesis = FontSynthesis.All,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16f * safeFontScale).sp,
            lineHeight = (22f * safeFontScale * safeLineScale).sp,
            letterSpacing = (-0.1).sp
        ),
        titleSmall = TextStyle(
            fontFamily = fontFamily,
            fontSynthesis = FontSynthesis.All,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14f * safeFontScale).sp,
            lineHeight = (20f * safeFontScale * safeLineScale).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = fontFamily,
            fontSynthesis = FontSynthesis.All,
            fontWeight = FontWeight.Normal,
            fontSize = (15.5f * safeFontScale).sp,
            lineHeight = (23f * safeFontScale * safeLineScale).sp,
            letterSpacing = 0.15.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = fontFamily,
            fontSynthesis = FontSynthesis.All,
            fontWeight = FontWeight.Normal,
            fontSize = (14f * safeFontScale).sp,
            lineHeight = (20f * safeFontScale * safeLineScale).sp
        ),
        bodySmall = base.bodySmall.scaled(),
        labelLarge = base.labelLarge.scaled(),
        labelMedium = base.labelMedium.scaled(),
        labelSmall = TextStyle(
            fontFamily = fontFamily,
            fontSynthesis = FontSynthesis.All,
            fontWeight = FontWeight.Medium,
            fontSize = (11f * safeFontScale).sp,
            lineHeight = (15f * safeFontScale * safeLineScale).sp,
            letterSpacing = 0.25.sp
        )
    )
}
