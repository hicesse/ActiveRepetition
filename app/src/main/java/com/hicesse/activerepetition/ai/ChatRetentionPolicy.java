package com.hicesse.activerepetition.ai;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure JVM policy for local Card #00 chat cache retention, pruning, and human-readable formatting.
 */
public final class ChatRetentionPolicy {
    public static final int RETENTION_NEVER = 0;
    public static final int RETENTION_7_DAYS = 7;
    public static final int RETENTION_14_DAYS = 14;
    public static final int RETENTION_30_DAYS = 30;
    public static final int RETENTION_90_DAYS = 90;

    public static final int MAX_CACHED_MESSAGES = 200;
    static final long DAY_MS = 24L * 60L * 60L * 1000L;

    private ChatRetentionPolicy() {}

    public static boolean isValidDays(int days) {
        return days == RETENTION_NEVER
                || days == RETENTION_7_DAYS
                || days == RETENTION_14_DAYS
                || days == RETENTION_30_DAYS
                || days == RETENTION_90_DAYS;
    }

    public static int normalizeDays(int days) {
        return isValidDays(days) ? days : RETENTION_NEVER;
    }

    /**
     * Prunes messages older than retentionDays relative to nowMs, then caps to the most recent
     * MAX_CACHED_MESSAGES entries. When retentionDays is RETENTION_NEVER (0), age pruning is skipped.
     */
    @NonNull
    public static List<ChatMessage> pruneExpired(
            @NonNull List<ChatMessage> messages,
            int retentionDays,
            long nowMs
    ) {
        int normalized = normalizeDays(retentionDays);
        List<ChatMessage> kept = new ArrayList<>(messages.size());

        if (normalized == RETENTION_NEVER) {
            kept.addAll(messages);
        } else {
            long maxAgeMs = normalized * DAY_MS;
            long cutoffMs = nowMs - maxAgeMs;
            for (ChatMessage msg : messages) {
                if (msg == null) continue;
                if (msg.getTimestampMs() >= cutoffMs) {
                    kept.add(msg);
                }
            }
        }

        if (kept.size() > MAX_CACHED_MESSAGES) {
            return new ArrayList<>(kept.subList(kept.size() - MAX_CACHED_MESSAGES, kept.size()));
        }
        return kept;
    }

    @NonNull
    public static String formatShortLabel(int retentionDays) {
        switch (normalizeDays(retentionDays)) {
            case RETENTION_7_DAYS:
                return "7 days";
            case RETENTION_14_DAYS:
                return "14 days";
            case RETENTION_30_DAYS:
                return "30 days";
            case RETENTION_90_DAYS:
                return "90 days";
            case RETENTION_NEVER:
            default:
                return "Never";
        }
    }

    @NonNull
    public static String formatByteSize(long bytes) {
        if (bytes <= 0L) return "0 B";
        if (bytes < 1024L) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024.0) {
            return String.format(Locale.US, "%.1f KB", kb);
        }
        double mb = kb / 1024.0;
        return String.format(Locale.US, "%.1f MB", mb);
    }
}
