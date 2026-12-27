package com.rafi.teledrivenext

import androidx.compose.ui.text.font.FontFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTypographyTest {
    @Test fun everyStyleUsesDefaultFamily() {
        // Font choice removed in 0.8.1. Material 3 default is the platform
        // sans (Roboto); no downloadable or bundled family.
        val typography = tgDriveTypography(1.0f)
        val styles = typography.allStyles()
        assertEquals(15, styles.size)
        assertTrue(styles.all { it.fontFamily == FontFamily.SansSerif })
        assertTrue(styles.all { it.fontFamily == TgDriveFontFamily })
    }

    @Test fun textSizeScaleApplies() {
        val typography = tgDriveTypography(1.25f)
        assertTrue(typography.allStyles().all { it.fontFamily == FontFamily.SansSerif })
        assertEquals(17.5f, typography.bodyMedium.fontSize.value, 0.01f)
        assertTrue(typography.bodyMedium.lineHeight.value > typography.bodyMedium.fontSize.value)
    }

    @Test fun largeScaleKeepsLineHeightAboveSize() {
        val typography = tgDriveTypography(1.15f)
        typography.allStyles().forEach { style ->
            assertTrue(style.lineHeight.value > style.fontSize.value)
        }
    }

    @Test fun lineHeightStaysAboveFontSize() {
        val typography = tgDriveTypography(1.0f)
        typography.allStyles().forEach { style ->
            assertTrue(style.lineHeight.value >= style.fontSize.value)
        }
    }
}
