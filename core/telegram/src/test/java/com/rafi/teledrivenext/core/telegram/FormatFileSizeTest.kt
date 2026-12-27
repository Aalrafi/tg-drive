package com.rafi.teledrivenext.core.telegram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatFileSizeTest {
    @Test fun formatsBytesAndUnits() {
        assertEquals("512 B", formatFileSize(512))
        assertEquals("1.0 KB", formatFileSize(1024))
        assertEquals("2.0 MB", formatFileSize(2L * 1024 * 1024))
    }

    @Test fun credentialsValidation() {
        assertTrue(TelegramApiCredentials(12345, "0123456789abcdef0123456789abcdef").isValid())
        assertFalse(TelegramApiCredentials(0, "0123456789abcdef0123456789abcdef").isValid())
        assertFalse(TelegramApiCredentials(1, "short").isValid())
    }
}
