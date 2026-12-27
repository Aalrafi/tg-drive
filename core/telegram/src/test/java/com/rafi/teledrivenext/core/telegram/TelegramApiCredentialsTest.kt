package com.rafi.teledrivenext.core.telegram

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramApiCredentialsTest {
    @Test
    fun validCredentialsPass() {
        assertTrue(
            TelegramApiCredentials(
                apiId = 123456,
                apiHash = "0123456789abcdef0123456789abcdef",
            ).isValid(),
        )
    }

    @Test
    fun invalidCredentialsFail() {
        assertFalse(TelegramApiCredentials(0, "0123456789abcdef0123456789abcdef").isValid())
        assertFalse(TelegramApiCredentials(123456, "not-a-hash").isValid())
        assertFalse(TelegramApiCredentials(123456, "0123456789abcdef").isValid())
    }

    @Test
    fun toStringRedactsHash() {
        val text = TelegramApiCredentials(
            apiId = 123456,
            apiHash = "0123456789abcdef0123456789abcdef",
        ).toString()
        assertFalse(text.contains("0123456789abcdef"))
        assertTrue(text.contains("<redacted>"))
    }
}
