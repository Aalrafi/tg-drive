package com.rafi.teledrivenext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {
    @Test
    fun staggerDelayIsCapped() {
        assertEquals(0L, staggerDelayMs(0))
        assertEquals(0L, staggerDelayMs(-3))
        // 1.0.7: stagger removed for performance; always zero.
        assertEquals(0L, staggerDelayMs(1))
        assertEquals(0L, staggerDelayMs(50))
    }

    @Test
    fun appearGateClaimsEachKeyOnce() {
        val gate = AppearGate()
        assertTrue(gate.claim("files-file-1"))
        assertFalse(gate.claim("files-file-1"))
        assertTrue(gate.claim("home-file-1"))
    }

    @Test
    fun appearGateIsBounded() {
        val gate = AppearGate(capacity = 3)
        gate.claim("a"); gate.claim("b"); gate.claim("c"); gate.claim("d")
        // Oldest key was evicted, so it can claim (animate) once more;
        // recent keys are still remembered.
        assertTrue(gate.claim("a"))
        assertFalse(gate.claim("d"))
    }
}
