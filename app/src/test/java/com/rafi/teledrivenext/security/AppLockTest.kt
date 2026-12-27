package com.rafi.teledrivenext.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {

    @Test
    fun pinHashVerifiesOnlyCorrectPin() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("2580", salt)
        assertTrue(PinHasher.verify("2580", salt, hash))
        assertFalse(PinHasher.verify("2581", salt, hash))
        assertFalse(PinHasher.verify("258", salt, hash))
        assertFalse(PinHasher.verify("", salt, hash))
    }

    @Test
    fun legacyIterationsStillVerifyForMigration() {
        // 1.0.4 PINs were hashed at 120k; 1.0.5 verifies with the
        // stored count, then re-hashes at 210k on success.
        val salt = PinHasher.newSalt()
        val legacy = PinHasher.hash("2580", salt, PinHasher.LEGACY_ITERATIONS)
        assertTrue(PinHasher.verify("2580", salt, legacy,
            PinHasher.LEGACY_ITERATIONS))
        assertFalse(PinHasher.verify("2580", salt, legacy))
        assertTrue(PinHasher.ITERATIONS > PinHasher.LEGACY_ITERATIONS)
    }

    @Test
    fun samePinWithDifferentSaltHashesDifferently() {
        val hashA = PinHasher.hash("123456", PinHasher.newSalt())
        val hashB = PinHasher.hash("123456", PinHasher.newSalt())
        assertFalse(hashA.contentEquals(hashB))
        // Hash must never contain / equal the PIN itself.
        assertFalse(String(hashA, Charsets.ISO_8859_1).contains("123456"))
    }

    @Test
    fun pinValidation() {
        assertTrue(isValidPin("1234"))
        assertTrue(isValidPin("123456"))
        assertFalse(isValidPin("123"))
        assertFalse(isValidPin("1234567"))
        assertFalse(isValidPin("12a4"))
        assertFalse(isValidPin(""))
    }

    @Test
    fun immediateTimeoutLocksOnAnyReturn() {
        assertTrue(shouldLock(1_000L, 1_000L, LockTimeout.Immediately))
        assertTrue(shouldLock(1_000L, 1_001L, LockTimeout.Immediately))
        assertFalse(shouldLock(null, 5_000L, LockTimeout.Immediately))
    }

    @Test
    fun timedTimeoutsRespectWindow() {
        val start = 100_000L
        assertFalse(shouldLock(start, start + 59_999L, LockTimeout.OneMinute))
        assertTrue(shouldLock(start, start + 60_000L, LockTimeout.OneMinute))
        assertFalse(shouldLock(start, start + 299_999L, LockTimeout.FiveMinutes))
        assertTrue(shouldLock(start, start + 300_000L, LockTimeout.FiveMinutes))
        assertFalse(shouldLock(null, start + 999_999L, LockTimeout.FiveMinutes))
    }

    @Test
    fun clockGoingBackwardsFailsClosed() {
        assertTrue(shouldLock(200_000L, 100_000L, LockTimeout.FiveMinutes))
    }

    @Test
    fun lockoutDelayAfterFiveFailuresDoublesAndCaps() {
        assertEquals(0L, lockoutDelayMs(0))
        assertEquals(0L, lockoutDelayMs(4))
        assertEquals(30_000L, lockoutDelayMs(5))
        assertEquals(60_000L, lockoutDelayMs(6))
        assertEquals(120_000L, lockoutDelayMs(7))
        assertEquals(240_000L, lockoutDelayMs(8))
        assertEquals(300_000L, lockoutDelayMs(9))
        assertEquals(300_000L, lockoutDelayMs(50))
    }
}
