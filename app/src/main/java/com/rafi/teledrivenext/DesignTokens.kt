package com.rafi.teledrivenext

/**
 * Step 3 Phase 1 design tokens. Deep-black dark surfaces, lavender accent,
 * rounded cards, subtle borders. No gradients, glass wash, or fake stats.
 *
 * ARGB longs stay Compose-free so unit tests can lock the palette.
 * Owner rules override the Axia prompt: English only, current nav labels,
 * real counts, circular logo, frozen upload/download/lock/restore.
 */
object DesignTokens {
    // Dark
    const val DarkBg: Long = 0xFF0B0A10
    const val DarkSurface: Long = 0xFF15131D
    const val DarkElevated: Long = 0xFF1D1A27
    const val DarkAccent: Long = 0xFFA98BFF
    const val DarkAccentSecondary: Long = 0xFF8461E8
    const val DarkText: Long = 0xFFF5F2FA
    const val DarkTextSecondary: Long = 0xFFAAA4B5
    const val DarkBorder: Long = 0xFF2A2636
    const val DarkChip: Long = 0xFF221F2C

    // Light
    const val LightBg: Long = 0xFFF6F4FB
    const val LightSurface: Long = 0xFFFFFFFF
    const val LightElevated: Long = 0xFFF0ECF8
    const val LightAccent: Long = 0xFF8057DD
    const val LightText: Long = 0xFF17131F
    const val LightTextSecondary: Long = 0xFF777080
    const val LightBorder: Long = 0xFFE4DFF0
    const val LightChip: Long = 0xFFEDE8F6

    const val LightErrorText: Long = 0xFFB4232E
    const val DarkErrorText: Long = 0xFFFFD7DC
    const val LightErrorSurface: Long = 0xFFFDECEC
    const val DarkErrorSurface: Long = 0xFF3A1420

    const val RadiusCardDp: Int = 20
    const val RadiusStorageDp: Int = 24
    const val RadiusSearchDp: Int = 28
    const val RadiusNavDp: Int = 28
    const val RadiusRowDp: Int = 16
    const val RadiusChipDp: Int = 50

    const val SpaceXsDp: Int = 4
    const val SpaceSmDp: Int = 8
    const val SpaceMdDp: Int = 12
    const val SpaceLgDp: Int = 16
    const val SpaceXlDp: Int = 20

    const val ButtonHeightDp: Int = 48
    const val IconDp: Int = 24
    const val NavIconDp: Int = 22

    const val MotionFastMs: Int = 150
    const val MotionMs: Int = 200
    const val MotionSlowMs: Int = 250

    const val ElevationCardDp: Int = 0
    const val ElevationNavDp: Int = 8

    fun bg(dark: Boolean): Long = if (dark) DarkBg else LightBg
    fun surface(dark: Boolean): Long = if (dark) DarkSurface else LightSurface
    fun elevated(dark: Boolean): Long = if (dark) DarkElevated else LightElevated
    fun text(dark: Boolean): Long = if (dark) DarkText else LightText
    fun textSecondary(dark: Boolean): Long = if (dark) DarkTextSecondary else LightTextSecondary
    fun border(dark: Boolean): Long = if (dark) DarkBorder else LightBorder
    fun chip(dark: Boolean): Long = if (dark) DarkChip else LightChip
    fun defaultAccent(dark: Boolean): Long = if (dark) DarkAccent else LightAccent
    fun errorText(dark: Boolean): Long = if (dark) DarkErrorText else LightErrorText
    fun errorSurface(dark: Boolean): Long = if (dark) DarkErrorSurface else LightErrorSurface
}
