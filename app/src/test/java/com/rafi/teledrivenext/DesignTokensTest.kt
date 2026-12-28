package com.rafi.teledrivenext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignTokensTest {
    @Test fun paletteMatchesPhase1Guide() {
        assertEquals(0xFF000000, DesignTokens.DarkBg)
        assertEquals(0xFF141414, DesignTokens.DarkSurface)
        assertEquals(0xFF1C1C1E, DesignTokens.DarkElevated)
        assertEquals(0xFF2DD4BF, DesignTokens.DarkAccent)
        assertEquals(0xFF14B8A6, DesignTokens.DarkAccentSecondary)
        assertEquals(0xFFF5F5F5, DesignTokens.DarkText)
        assertEquals(0xFFA3A3A3, DesignTokens.DarkTextSecondary)
        assertEquals(0xFFF7F7F7, DesignTokens.LightBg)
        assertEquals(0xFFFFFFFF, DesignTokens.LightSurface)
        assertEquals(0xFFECECEC, DesignTokens.LightElevated)
        assertEquals(0xFF0F766E, DesignTokens.LightAccent)
        assertEquals(0xFF111111, DesignTokens.LightText)
        assertEquals(0xFF666666, DesignTokens.LightTextSecondary)
    }

    @Test fun themeResolversFollowDarkFlag() {
        assertEquals(DesignTokens.DarkBg, DesignTokens.bg(true))
        assertEquals(DesignTokens.LightBg, DesignTokens.bg(false))
        assertEquals(DesignTokens.DarkAccent, DesignTokens.defaultAccent(true))
        assertEquals(DesignTokens.LightAccent, DesignTokens.defaultAccent(false))
        assertEquals(DesignTokens.DarkSurface, DesignTokens.surface(true))
        assertEquals(DesignTokens.LightSurface, DesignTokens.surface(false))
    }

    @Test fun motionStaysInRestrainedRange() {
        assertTrue(DesignTokens.MotionFastMs in 150..250)
        assertTrue(DesignTokens.MotionMs in 150..250)
        assertTrue(DesignTokens.MotionSlowMs in 150..250)
        assertTrue(DesignTokens.MotionFastMs <= DesignTokens.MotionMs)
        assertTrue(DesignTokens.MotionMs <= DesignTokens.MotionSlowMs)
    }

    @Test fun radiiAndTargetsStayLargeFontSafe() {
        assertEquals(20, DesignTokens.RadiusCardDp)
        assertEquals(24, DesignTokens.RadiusStorageDp)
        assertEquals(28, DesignTokens.RadiusNavDp)
        assertTrue(DesignTokens.ButtonHeightDp >= 48)
        assertEquals(24, DesignTokens.IconDp)
    }

    @Test fun errorTextFollowsLightAndDarkTheme() {
        assertEquals(0xFFB4232E, DesignTokens.errorText(false))
        assertEquals(0xFFFFD7DC, DesignTokens.errorText(true))
        assertEquals(0xFFFDECEC, DesignTokens.errorSurface(false))
        assertEquals(0xFF3A1420, DesignTokens.errorSurface(true))
    }
}
