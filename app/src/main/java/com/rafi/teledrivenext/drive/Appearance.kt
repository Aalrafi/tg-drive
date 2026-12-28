package com.rafi.teledrivenext.drive

import kotlin.math.pow

/** App accent colour presets (Settings > Appearance). ARGB longs. */
enum class AppColorPreset(val label: String, val argb: Long) {
    Blue("Blue", 0xFF2563EB),
    Teal("Teal", 0xFF2DD4BF),
    Purple("Purple", 0xFFA98BFF),
    Cyan("Cyan", 0xFF0891B2),
    Green("Green", 0xFF16A34A),
    Orange("Orange", 0xFFEA580C),
    Pink("Pink", 0xFFDB2777),
    Red("Red", 0xFFDC2626),
}

/** Previous default purple (0.9.2–1.1.0). Treated as the theme default. */
const val LEGACY_DEFAULT_ACCENT_ARGB: Long = 0xFF7C5CFF

/** Stored default: dark-theme lavender. Light theme resolves to #8057DD. */
const val DEFAULT_ACCENT_ARGB: Long = 0xFF2DD4BF
const val OLD_LAVENDER_DEFAULT_ARGB: Long = 0xFFA98BFF

const val LIGHT_DEFAULT_ACCENT_ARGB: Long = 0xFF0F766E

enum class AppThemeMode { Light, Dark, System }

data class AppearanceSettings(
    val accentArgb: Long = DEFAULT_ACCENT_ARGB,
    val themeMode: AppThemeMode = AppThemeMode.Light,
    val folderArgb: Long = 0L,
    val iconArgb: Long = 0L,
    val backgroundArgb: Long = 0L,
)

fun isDefaultAccent(argb: Long): Boolean =
    argb == DEFAULT_ACCENT_ARGB || argb == LEGACY_DEFAULT_ACCENT_ARGB || argb == OLD_LAVENDER_DEFAULT_ARGB

/** Theme-aware default accent; a user-picked colour is never overwritten. */
fun resolvedAccentArgb(savedArgb: Long, dark: Boolean): Long =
    if (isDefaultAccent(savedArgb)) {
        if (dark) DEFAULT_ACCENT_ARGB else LIGHT_DEFAULT_ACCENT_ARGB
    } else savedArgb

/** Parse "#RRGGBB" / "RRGGBB" / "#AARRGGBB" to ARGB, or null if invalid. */
fun parseHexColor(input: String): Long? {
    val hex = input.trim().removePrefix("#")
    if (hex.length != 6 && hex.length != 8) return null
    if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    val value = hex.toLongOrNull(16) ?: return null
    return if (hex.length == 6) 0xFF000000L or value else value
}

fun formatHexColor(argb: Long): String =
    "#%06X".format(argb and 0xFFFFFFL)

/** WCAG relative luminance of an ARGB colour, 0..1. */
fun relativeLuminance(argb: Long): Double {
    fun channel(shift: Int): Double {
        val c = ((argb shr shift) and 0xFF).toDouble() / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
}

/** True when black text contrasts better than white on this accent. */
fun useDarkOnAccent(argb: Long): Boolean {
    val l = relativeLuminance(argb)
    val contrastWhite = 1.05 / (l + 0.05)
    val contrastBlack = (l + 0.05) / 0.05
    return contrastBlack > contrastWhite
}

/**
 * Persistence codec: "accentArgb". Older builds stored "accentArgb|fontName"
 * (font choice removed in 0.8.1 at Rafi's request); the legacy font part is
 * ignored on decode and dropped on the next save.
 */
fun encodeAppearance(settings: AppearanceSettings): String =
    settings.accentArgb.toString() + "|" + settings.themeMode.name + "|" + settings.folderArgb + "|" + settings.iconArgb + "|" + settings.backgroundArgb

fun decodeAppearance(raw: String?): AppearanceSettings {
    if (raw.isNullOrBlank()) return AppearanceSettings()
    val parts = raw.split("|")
    val accent = parts.getOrNull(0)?.toLongOrNull()
        ?.takeIf { it in 0xFF000000L..0xFFFFFFFFL }
        ?.let { if (it == LEGACY_DEFAULT_ACCENT_ARGB || it == OLD_LAVENDER_DEFAULT_ARGB) DEFAULT_ACCENT_ARGB else it }
        ?: DEFAULT_ACCENT_ARGB
    // Legacy "accent|fontName" second parts are not theme names -> Light.
    val theme = AppThemeMode.entries.firstOrNull { it.name == parts.getOrNull(1) }
        ?: AppThemeMode.Light
    fun part(i:Int)=parts.getOrNull(i)?.toLongOrNull()?.takeIf{it==0L||it in 0xFF000000L..0xFFFFFFFFL}?:0L
    return AppearanceSettings(accentArgb=accent, themeMode=theme, folderArgb=part(2), iconArgb=part(3), backgroundArgb=part(4))
}
