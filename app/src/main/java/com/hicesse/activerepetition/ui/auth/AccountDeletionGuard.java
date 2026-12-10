package com.hicesse.activerepetition.ui.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Pure guards and batch-chunking utilities for Google account deletion.
 */
public final class AccountDeletionGuard {

    public static final int MAX_DELETE_BATCH_SIZE = 450;

    private AccountDeletionGuard() {}

    /**
     * Returns true iff both emails are valid, non-disposable Google addresses and match
     * case-insensitively ({@link Locale#US}) after trimming whitespace.
     */
    public static boolean isSameAccountEmail(
            @Nullable String currentEmail,
            @Nullable String chosenEmail
    ) {
        if (!GmailValidator.isAllowedGoogleEmail(currentEmail)
                || !GmailValidator.isAllowedGoogleEmail(chosenEmail)) {
            return false;
        }
        String left = currentEmail.trim().toLowerCase(Locale.US);
        String right = chosenEmail.trim().toLowerCase(Locale.US);
        return left.equals(right);
    }

    /**
     * Returns true iff both UIDs are non-empty and identical.
     */
    public static boolean isSameUid(
            @Nullable String expectedUid,
            @Nullable String actualUid
    ) {
        if (expectedUid == null || actualUid == null) {
            return false;
        }
        if (expectedUid.isEmpty() || actualUid.isEmpty()) {
            return false;
        }
        return expectedUid.equals(actualUid);
    }

    /**
     * Splits items into sequential chunks of at most {@code maxChunkSize} (1..500)
     * while preserving input order.
     */
    @NonNull
    public static <T> List<List<T>> chunkForBatchDelete(
            @NonNull List<T> items,
            int maxChunkSize
    ) {
        if (maxChunkSize <= 0 || maxChunkSize > 500) {
            throw new IllegalArgumentException("maxChunkSize must be between 1 and 500");
        }
        if (items.isEmpty()) {
            return Collections.emptyList();
        }
        List<List<T>> chunks = new ArrayList<>();
        for (int start = 0; start < items.size(); start += maxChunkSize) {
            int end = Math.min(start + maxChunkSize, items.size());
            chunks.add(new ArrayList<>(items.subList(start, end)));
        }
        return chunks;
    }
}
