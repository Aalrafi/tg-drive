package com.rafi.teledrivenext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppFoundationTest {
    @Test
    fun phaseThreeIntegratesAuthAndStorage() {
        assertEquals("Phase 3 · Drive UI + folders + auto backup", AppFoundation.PHASE_LABEL)
        assertTrue(AppFoundation.TELEGRAM_AUTH_INTEGRATED)
        assertTrue(AppFoundation.TELEGRAM_STORAGE_CONNECTED)
    }
}
