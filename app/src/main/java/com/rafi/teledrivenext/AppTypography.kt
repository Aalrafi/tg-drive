package com.rafi.teledrivenext

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * App typography: Material 3 roles on the platform sans (Roboto on
 * Android). Downloadable / bundled fonts are skipped: this is an offline
 * app, and a second family would add size plus license work. Font choice
 * stays removed (0.8.1). Sizes scale with the text-size setting; line
 * heights stay a little taller than the size so large system fonts do
 * not clip. MainActivity provides LocalTextStyle = bodyMedium so plain
 * Text() without a style matches too.
 */
internal val TgDriveFontFamily: FontFamily = FontFamily.SansSerif

internal fun tgDriveTypography(scale: Float): Typography {
    val defaults = Typography()
    fun TextStyle.sized(size: Float, line: Float): TextStyle = copy(
        fontFamily = TgDriveFontFamily,
        fontWeight = fontWeight ?: FontWeight.Normal,
        fontSize = (size * scale).sp,
        lineHeight = (line * scale).sp,
    )
    return Typography(
        displayLarge = defaults.displayLarge.sized(40f, 46f),
        displayMedium = defaults.displayMedium.sized(34f, 40f),
        displaySmall = defaults.displaySmall.sized(30f, 36f),
        headlineLarge = defaults.headlineLarge.sized(28f, 34f),
        headlineMedium = defaults.headlineMedium.sized(23f, 29f),
        headlineSmall = defaults.headlineSmall.sized(20f, 26f),
        titleLarge = defaults.titleLarge.sized(19f, 25f),
        titleMedium = defaults.titleMedium.sized(15f, 21f),
        titleSmall = defaults.titleSmall.sized(14f, 19f),
        bodyLarge = defaults.bodyLarge.sized(15f, 22f),
        bodyMedium = defaults.bodyMedium.sized(14f, 20f),
        bodySmall = defaults.bodySmall.sized(12f, 17f),
        labelLarge = defaults.labelLarge.sized(13f, 17f),
        labelMedium = defaults.labelMedium.sized(12f, 16f),
        labelSmall = defaults.labelSmall.sized(11f, 15f),
    )
}

/** All styles of a Typography, for tests/audits. */
internal fun Typography.allStyles(): List<TextStyle> = listOf(
    displayLarge, displayMedium, displaySmall,
    headlineLarge, headlineMedium, headlineSmall,
    titleLarge, titleMedium, titleSmall,
    bodyLarge, bodyMedium, bodySmall,
    labelLarge, labelMedium, labelSmall,
)
