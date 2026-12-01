package com.hicesse.activerepetition.lock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

/**
 * Pure JVM policy for local Study Lock passcode validation, salted SHA-256 hashing,
 * and auto-lock timeout evaluation.
 */
public final class StudyLockPolicy {

    public static final int MIN_PASSCODE_LENGTH = 4;
    public static final int MAX_PASSCODE_LENGTH = 32;

    public static final int TIMEOUT_IMMEDIATE = 0;
    public static final int TIMEOUT_ONE_MINUTE = 1;
    public static final int TIMEOUT_FIVE_MINUTES = 5;

    public static final int[] TIMEOUT_OPTIONS_MINUTES = new int[] {
            TIMEOUT_IMMEDIATE,
            TIMEOUT_ONE_MINUTE,
            TIMEOUT_FIVE_MINUTES
    };

    private static final int SALT_BYTES = 16;
    private static final long MILLIS_PER_MINUTE = 60_000L;
    private static final char[] HEX_CHARS = "0123456789abcdef".toCharArray();

    private StudyLockPolicy() {}

    public enum ValidationError {
        NONE,
        EMPTY,
        TOO_SHORT,
        TOO_LONG
    }

    @NonNull
    public static ValidationError validatePasscode(@Nullable String rawPasscode) {
        if (rawPasscode == null || rawPasscode.isEmpty()) {
            return ValidationError.EMPTY;
        }
        if (rawPasscode.length() < MIN_PASSCODE_LENGTH) {
            return ValidationError.TOO_SHORT;
        }
        if (rawPasscode.length() > MAX_PASSCODE_LENGTH) {
            return ValidationError.TOO_LONG;
        }
        return ValidationError.NONE;
    }

    public static int sanitizeTimeoutMinutes(int minutes) {
        for (int option : TIMEOUT_OPTIONS_MINUTES) {
            if (option == minutes) {
                return option;
            }
        }
        return TIMEOUT_ONE_MINUTE;
    }

    public static int timeoutIndexForMinutes(int minutes) {
        int sanitized = sanitizeTimeoutMinutes(minutes);
        for (int i = 0; i < TIMEOUT_OPTIONS_MINUTES.length; i++) {
            if (TIMEOUT_OPTIONS_MINUTES[i] == sanitized) {
                return i;
            }
        }
        return 1;
    }

    @NonNull
    public static String generateSalt() {
        byte[] bytes = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(bytes);
        return toHex(bytes);
    }

    @NonNull
    public static String hashPasscode(@NonNull String passcode, @NonNull String salt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) ':');
            byte[] hashed = digest.digest(passcode.getBytes(StandardCharsets.UTF_8));
            return toHex(hashed);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public static boolean verifyPasscode(
            @Nullable String candidate,
            @Nullable String salt,
            @Nullable String expectedHashHex
    ) {
        if (candidate == null || candidate.isEmpty()
                || salt == null || salt.isEmpty()
                || expectedHashHex == null || expectedHashHex.isEmpty()) {
            return false;
        }
        String candidateHash = hashPasscode(candidate, salt);
        return MessageDigest.isEqual(
                candidateHash.getBytes(StandardCharsets.UTF_8),
                expectedHashHex.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Decides whether returning to or launching a protected screen requires unlocking.
     *
     * @param lockEnabled      whether Study Lock is enabled for the active account
     * @param sessionUnlocked  whether the user already unlocked during this app process session
     * @param backgroundedAtMs epoch ms when the app last entered background (<= 0 if never)
     * @param nowMs            current epoch ms
     * @param timeoutMinutes   selected auto-lock timeout in minutes (0 = immediate)
     */
    public static boolean shouldRequireUnlock(
            boolean lockEnabled,
            boolean sessionUnlocked,
            long backgroundedAtMs,
            long nowMs,
            int timeoutMinutes
    ) {
        if (!lockEnabled) {
            return false;
        }
        if (!sessionUnlocked) {
            return true;
        }
        if (backgroundedAtMs <= 0L) {
            return false;
        }
        long elapsedMs = nowMs - backgroundedAtMs;
        if (elapsedMs < 0L) {
            // Clock moved backward; fail closed so clock manipulation cannot bypass lock.
            return true;
        }
        long thresholdMs = sanitizeTimeoutMinutes(timeoutMinutes) * MILLIS_PER_MINUTE;
        return elapsedMs >= thresholdMs;
    }

    @NonNull
    private static String toHex(@NonNull byte[] bytes) {
        char[] out = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int v = bytes[i] & 0xFF;
            out[i * 2] = HEX_CHARS[v >>> 4];
            out[i * 2 + 1] = HEX_CHARS[v & 0x0F];
        }
        return new String(out);
    }
}
