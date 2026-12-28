package com.rafi.teledrivenext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignTokensTest {
    @Test fun paletteMatchesPhase1Guide() {
        assertEquals(0xFF0B0A10, DesignTokens.DarkBg)
        assertEquals(0xFF15131D, DesignTokens.DarkSurface)
        assertEquals(0xFF1D1A27, DesignTokens.DarkElevated)
        assertEquals(0xFFA98BFF, DesignTokens.DarkAccent)
        assertEquals(0xFF8461E8, DesignTokens.DarkAccentSecondary)
        assertEquals(0xFFF5F2FA, DesignTokens.DarkText)
        assertEquals(0xFFAAA4B5, DesignTokens.DarkTextSecondary)
        assertEquals(0xFFF6F4FB, DesignTokens.LightBg)
        assertEquals(0xFFFFFFFF, DesignTokens.LightSurface)
        assertEquals(0xFFF0ECF8, DesignTokens.LightElevated)
        assertEquals(0xFF8057DD, DesignTokens.LightAccent)
        assertEquals(0xFF17131F, DesignTokens.LightText)
        assertEquals(0xFF777080, DesignTokens.LightTextSecondary)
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
