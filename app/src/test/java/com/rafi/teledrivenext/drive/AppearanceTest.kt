package com.rafi.teledrivenext.drive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {
    @Test fun hexParse() {
        assertEquals(0xFF2563EBL, parseHexColor("#2563EB"))
        assertEquals(0xFF2563EBL, parseHexColor("2563eb"))
        assertEquals(0x802563EBL, parseHexColor("#802563EB"))
        assertNull(parseHexColor("#12345"))
        assertNull(parseHexColor("not-a-color"))
        assertNull(parseHexColor(""))
        assertEquals("#2563EB", formatHexColor(0xFF2563EBL))
    }

    @Test fun contrastChoice() {
        // Dark blue/purple/red accents read best with white text.
        assertFalse(useDarkOnAccent(0xFF2563EBL))
        assertFalse(useDarkOnAccent(0xFF5145CDL))
        assertFalse(useDarkOnAccent(0xFFDC2626L))
        // Light yellow/cyan accents read best with black text.
        assertTrue(useDarkOnAccent(0xFFFACC15L))
        assertTrue(useDarkOnAccent(0xFF67E8F9L))
        assertEquals(1.0, relativeLuminance(0xFFFFFFFFL), 0.001)
        assertEquals(0.0, relativeLuminance(0xFF000000L), 0.001)
    }

    @Test fun codecRoundTripAndCorrupt() {
        val settings = AppearanceSettings(0xFFDB2777L)
        assertEquals(settings, decodeAppearance(encodeAppearance(settings)))
        assertEquals(AppearanceSettings(), decodeAppearance(null))
        assertEquals(AppearanceSettings(), decodeAppearance("garbage"))
        // Legacy "accent|fontName" values (font choice removed in 0.8.1):
        // accent is kept, the font part is ignored.
        assertEquals(
            AppearanceSettings(0xFF5145CDL),
            decodeAppearance("${0xFF5145CDL}|Monospace"),
        )
        assertEquals(
            AppearanceSettings(DEFAULT_ACCENT_ARGB),
            decodeAppearance("999|Monospace"),
        )
        // Previous default purple migrates to the Step 3 lavender.
        assertEquals(
            DEFAULT_ACCENT_ARGB,
            decodeAppearance("${LEGACY_DEFAULT_ACCENT_ARGB}").accentArgb,
        )
    }

    @Test fun defaultIsLavenderAccent() {
        assertEquals(AppColorPreset.Purple.argb, DEFAULT_ACCENT_ARGB)
        assertEquals(DEFAULT_ACCENT_ARGB, AppearanceSettings().accentArgb)
        assertEquals(DEFAULT_ACCENT_ARGB, decodeAppearance(null).accentArgb)
        // A previously saved colour is preserved, never overwritten.
        assertEquals(0xFF2563EBL, decodeAppearance("${0xFF2563EBL}").accentArgb)
    }

    @Test fun themeResolvesDefaultAccent() {
        assertEquals(DEFAULT_ACCENT_ARGB, resolvedAccentArgb(DEFAULT_ACCENT_ARGB, dark = true))
        assertEquals(LIGHT_DEFAULT_ACCENT_ARGB, resolvedAccentArgb(DEFAULT_ACCENT_ARGB, dark = false))
        assertEquals(DEFAULT_ACCENT_ARGB, resolvedAccentArgb(LEGACY_DEFAULT_ACCENT_ARGB, dark = true))
        assertEquals(LIGHT_DEFAULT_ACCENT_ARGB, resolvedAccentArgb(LEGACY_DEFAULT_ACCENT_ARGB, dark = false))
        // Custom colours stay put in both themes.
        assertEquals(0xFF2563EBL, resolvedAccentArgb(0xFF2563EBL, dark = true))
        assertEquals(0xFF2563EBL, resolvedAccentArgb(0xFF2563EBL, dark = false))
    }

    @Test fun themeModeCodec() {
        // 1.0.0: clean silver light is the default; dark/system round-trip.
        assertEquals(AppThemeMode.Light, AppearanceSettings().themeMode)
        val dark = AppearanceSettings(0xFF2563EBL, AppThemeMode.Dark)
        assertEquals(dark, decodeAppearance(encodeAppearance(dark)))
        val system = AppearanceSettings(0xFF2563EBL, AppThemeMode.System)
        assertEquals(system, decodeAppearance(encodeAppearance(system)))
        // Legacy accent-only and accent|font values decode as Light.
        assertEquals(AppThemeMode.Light, decodeAppearance("${0xFF2563EBL}").themeMode)
        assertEquals(AppThemeMode.Light, decodeAppearance("${0xFF2563EBL}|Monospace").themeMode)
    }

    @Test fun presetsDistinct() {
        assertEquals(7, AppColorPreset.entries.size)
        assertEquals(7, AppColorPreset.entries.map { it.argb }.distinct().size)
    }
}
