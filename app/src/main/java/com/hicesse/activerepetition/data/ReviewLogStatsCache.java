package com.hicesse.activerepetition.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.model.ReviewLog;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-process in-memory session cache for bounded review_log statistics queries.
 * Prevents repeated Firestore reads when reopening Statistics or Session Summary.
 */
public final class ReviewLogStatsCache {

    private static final Object LOCK = new Object();
    @Nullable private static String cachedUid;
    @Nullable private static String cachedStartDate;
    @Nullable private static List<ReviewLog> cachedLogs;

    private ReviewLogStatsCache() {}

    @Nullable
    public static List<ReviewLog> get(@NonNull String uid, @NonNull String startDateStr) {
        synchronized (LOCK) {
            if (cachedLogs != null
                    && uid.equals(cachedUid)
                    && cachedStartDate != null
                    && cachedStartDate.compareTo(startDateStr) <= 0) {
                return new ArrayList<>(cachedLogs);
            }
            return null;
        }
    }

    public static void put(@NonNull String uid, @NonNull String startDateStr, @NonNull List<ReviewLog> logs) {
        synchronized (LOCK) {
            cachedUid = uid;
            cachedStartDate = startDateStr;
            cachedLogs = new ArrayList<>(logs);
        }
    }

    public static void appendIfCached(@NonNull String uid, @NonNull ReviewLog log) {
        synchronized (LOCK) {
            if (cachedLogs != null && uid.equals(cachedUid)) {
                cachedLogs.add(log);
            }
        }
    }

    public static void invalidate() {
        synchronized (LOCK) {
            cachedUid = null;
            cachedStartDate = null;
            cachedLogs = null;
        }
    }
}
