package com.hicesse.activerepetition.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.regex.Pattern;

/**
 * Pure-Java path validation and per-user isolation policy for local card images (S4).
 */
public final class CardImagePathPolicy {

    public static final int MAX_CARD_IMAGE_EDGE_PX = 1080;
    public static final int MAX_CARD_IMAGE_BYTES = 450 * 1024;
    private static final String DELIMITER = "__";
    private static final String EXTENSION = ".jpg";
    private static final Pattern SAFE_ID_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{1,128}$");

    private CardImagePathPolicy() {}

    public static boolean isSafeIdentifier(@Nullable String rawId) {
        return rawId != null && SAFE_ID_PATTERN.matcher(rawId).matches();
    }

    /**
     * Returns a sanitized per-user card image filename {@code <uid>__<taskId>.jpg},
     * or {@code null} if either identifier fails strict safe-character validation.
     */
    @Nullable
    public static String buildSafeFileName(@Nullable String uid, @Nullable String taskId) {
        if (!isSafeIdentifier(uid) || !isSafeIdentifier(taskId)) {
            return null;
        }
        return uid + DELIMITER + taskId + EXTENSION;
    }

    public static boolean matchesUserPrefix(@Nullable String fileName, @Nullable String uid) {
        if (fileName == null || !isSafeIdentifier(uid)) {
            return false;
        }
        return fileName.startsWith(uid + DELIMITER) && fileName.endsWith(EXTENSION);
    }
}
