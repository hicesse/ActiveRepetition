package com.hicesse.activerepetition.ai;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Per-UID SharedPreferences for Card #00 local chat cache auto-clean retention.
 * Default retention is Never (0) so users explicitly opt into automatic expiry.
 */
public final class ChatCachePreferences {
    private static final String PREFS_NAME = "ar_card00_cache";
    private static final String KEY_RETENTION_PREFIX = "retention_days_";

    private ChatCachePreferences() {}

    @NonNull
    private static SharedPreferences prefs(@NonNull Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    private static String retentionKey(@Nullable String uid) {
        String safe = (uid == null || uid.trim().isEmpty()) ? "anon" : uid.trim();
        return KEY_RETENTION_PREFIX + safe;
    }

    public static int getRetentionDays(@NonNull Context context, @Nullable String uid) {
        int raw = prefs(context).getInt(retentionKey(uid), ChatRetentionPolicy.RETENTION_NEVER);
        return ChatRetentionPolicy.normalizeDays(raw);
    }

    public static void setRetentionDays(@NonNull Context context, @Nullable String uid, int days) {
        int normalized = ChatRetentionPolicy.normalizeDays(days);
        prefs(context).edit().putInt(retentionKey(uid), normalized).apply();
    }

    public static void clearForUid(@NonNull Context context, @Nullable String uid) {
        prefs(context).edit().remove(retentionKey(uid)).apply();
    }
}
