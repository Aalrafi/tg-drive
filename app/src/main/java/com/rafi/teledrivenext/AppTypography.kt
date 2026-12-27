package com.rafi.teledrivenext

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * App typography: system default font family (offline, no bundled font).
 * Material 3 baseline sizes and weights, scaled by the in-app text-size
 * setting. System font scale still applies through sp. Every style carries
 * FontFamily.Default and MainActivity provides LocalTextStyle = bodyMedium.
 *
 * Roboto Flex is not bundled: this is an offline app, and a variable font
 * would add size plus license/fallback work without helping large-font
 * layout. Layouts must wrap/ellipsize instead of clipping.
 */
internal fun tgDriveTypography(scale: Float): Typography {
    val defaults = Typography()
    fun TextStyle.sized(size: Float, line: Float, weight: FontWeight): TextStyle = copy(
        fontFamily = FontFamily.Default,
        fontWeight = weight,
        fontSize = (size * scale).sp,
        lineHeight = (line * scale).sp,
    )
    return Typography(
        displayLarge = defaults.displayLarge.sized(40f, 48f, FontWeight.Normal),
        displayMedium = defaults.displayMedium.sized(34f, 42f, FontWeight.Normal),
        displaySmall = defaults.displaySmall.sized(30f, 38f, FontWeight.Normal),
        headlineLarge = defaults.headlineLarge.sized(28f, 36f, FontWeight.SemiBold),
        headlineMedium = defaults.headlineMedium.sized(24f, 32f, FontWeight.SemiBold),
        headlineSmall = defaults.headlineSmall.sized(22f, 28f, FontWeight.SemiBold),
        titleLarge = defaults.titleLarge.sized(20f, 26f, FontWeight.Medium),
        titleMedium = defaults.titleMedium.sized(16f, 22f, FontWeight.Medium),
        titleSmall = defaults.titleSmall.sized(14f, 20f, FontWeight.Medium),
        bodyLarge = defaults.bodyLarge.sized(16f, 24f, FontWeight.Normal),
        bodyMedium = defaults.bodyMedium.sized(14f, 20f, FontWeight.Normal),
        bodySmall = defaults.bodySmall.sized(12f, 16f, FontWeight.Normal),
        labelLarge = defaults.labelLarge.sized(14f, 20f, FontWeight.Medium),
        labelMedium = defaults.labelMedium.sized(12f, 16f, FontWeight.Medium),
        labelSmall = defaults.labelSmall.sized(11f, 16f, FontWeight.Medium),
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
