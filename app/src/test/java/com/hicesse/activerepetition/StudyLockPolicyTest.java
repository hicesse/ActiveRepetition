package com.hicesse.activerepetition;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.hicesse.activerepetition.lock.StudyLockPolicy;

import org.junit.Test;

public class StudyLockPolicyTest {

    @Test
    public void validatePasscode_checksLengthBounds() {
        assertEquals(StudyLockPolicy.ValidationError.EMPTY, StudyLockPolicy.validatePasscode(null));
        assertEquals(StudyLockPolicy.ValidationError.EMPTY, StudyLockPolicy.validatePasscode(""));
        assertEquals(StudyLockPolicy.ValidationError.TOO_SHORT, StudyLockPolicy.validatePasscode("123"));
        assertEquals(StudyLockPolicy.ValidationError.NONE, StudyLockPolicy.validatePasscode("1234"));
        assertEquals(StudyLockPolicy.ValidationError.NONE,
                StudyLockPolicy.validatePasscode("12345678901234567890123456789012"));
        assertEquals(StudyLockPolicy.ValidationError.TOO_LONG,
                StudyLockPolicy.validatePasscode("123456789012345678901234567890123"));
    }

    @Test
    public void hashAndVerify_roundTripsWithSaltedSha256() {
        String saltA = StudyLockPolicy.generateSalt();
        String saltB = StudyLockPolicy.generateSalt();
        assertNotEquals(saltA, saltB);

        String hashA = StudyLockPolicy.hashPasscode("cardbox42", saltA);
        String hashB = StudyLockPolicy.hashPasscode("cardbox42", saltB);
        assertEquals(64, hashA.length());
        assertNotEquals(hashA, hashB);

        assertTrue(StudyLockPolicy.verifyPasscode("cardbox42", saltA, hashA));
        assertFalse(StudyLockPolicy.verifyPasscode("wrongpass", saltA, hashA));
        assertFalse(StudyLockPolicy.verifyPasscode("cardbox42", saltB, hashA));
        assertFalse(StudyLockPolicy.verifyPasscode("", saltA, hashA));
        assertFalse(StudyLockPolicy.verifyPasscode(null, saltA, hashA));
    }

    @Test
    public void shouldRequireUnlock_disabledNeverLocks() {
        assertFalse(StudyLockPolicy.shouldRequireUnlock(false, false, 0L, 1_000_000L, 0));
        assertFalse(StudyLockPolicy.shouldRequireUnlock(false, true, 1_000L, 9_000_000L, 0));
    }

    @Test
    public void shouldRequireUnlock_coldStartAlwaysLocksWhenEnabled() {
        assertTrue(StudyLockPolicy.shouldRequireUnlock(true, false, 0L, 1_000_000L, 5));
    }

    @Test
    public void shouldRequireUnlock_respectsTimeoutBoundaries() {
        long t0 = 1_000_000L;

        // Immediate (0 min): any return from background locks
        assertTrue(StudyLockPolicy.shouldRequireUnlock(true, true, t0, t0, 0));
        assertTrue(StudyLockPolicy.shouldRequireUnlock(true, true, t0, t0 + 1L, 0));

        // 1 minute timeout
        assertFalse(StudyLockPolicy.shouldRequireUnlock(true, true, t0, t0 + 59_999L, 1));
        assertTrue(StudyLockPolicy.shouldRequireUnlock(true, true, t0, t0 + 60_000L, 1));

        // 5 minute timeout
        assertFalse(StudyLockPolicy.shouldRequireUnlock(true, true, t0, t0 + 299_999L, 5));
        assertTrue(StudyLockPolicy.shouldRequireUnlock(true, true, t0, t0 + 300_000L, 5));

        // Still in foreground (never backgrounded)
        assertFalse(StudyLockPolicy.shouldRequireUnlock(true, true, 0L, t0 + 999_999L, 0));
    }

    @Test
    public void shouldRequireUnlock_clockRollbackFailsClosed() {
        long t0 = 1_000_000L;
        assertTrue(StudyLockPolicy.shouldRequireUnlock(true, true, t0, t0 - 5_000L, 5));
    }

    @Test
    public void sanitizeTimeoutMinutes_defaultsUnknownValuesToOneMinute() {
        assertEquals(0, StudyLockPolicy.sanitizeTimeoutMinutes(0));
        assertEquals(1, StudyLockPolicy.sanitizeTimeoutMinutes(1));
        assertEquals(5, StudyLockPolicy.sanitizeTimeoutMinutes(5));
        assertEquals(1, StudyLockPolicy.sanitizeTimeoutMinutes(99));
        assertEquals(1, StudyLockPolicy.sanitizeTimeoutMinutes(-1));
    }
}
