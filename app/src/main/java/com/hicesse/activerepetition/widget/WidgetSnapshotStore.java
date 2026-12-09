package com.hicesse.activerepetition.widget;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import com.hicesse.activerepetition.domain.WidgetDueSummary;

/**
 * Device-local snapshot store backing the home-screen widget.
 * Never triggers Firestore reads; excluded from cloud backup and device transfer.
 */
public final class WidgetSnapshotStore {

    private static final String PREFS_NAME = "ar_widget_snapshot_prefs";
    private static final String KEY_HAS_SNAPSHOT = "has_snapshot";
    private static final String KEY_DUE_TODAY_COUNT = "due_today_count";
    private static final String KEY_OVERDUE_COUNT = "overdue_count";
    private static final String KEY_STREAK_DAYS = "streak_days";
    private static final String KEY_TOP_CARD_TITLE = "top_card_title";
    private static final String KEY_SNAPSHOT_DATE = "snapshot_date";
    private static final String KEY_UPDATED_AT_MS = "updated_at_ms";

    public static final class Snapshot {
        public final boolean hasSnapshot;
        @NonNull
        public final WidgetDueSummary.Summary summary;
        public final long updatedAtMs;

        public Snapshot(
                boolean hasSnapshot,
                @NonNull WidgetDueSummary.Summary summary,
                long updatedAtMs
        ) {
            this.hasSnapshot = hasSnapshot;
            this.summary = summary;
            this.updatedAtMs = updatedAtMs;
        }
    }

    private WidgetSnapshotStore() {}

    public static void save(
            @NonNull Context context,
            @NonNull WidgetDueSummary.Summary summary
    ) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit()
                .putBoolean(KEY_HAS_SNAPSHOT, true)
                .putInt(KEY_DUE_TODAY_COUNT, summary.dueTodayCount)
                .putInt(KEY_OVERDUE_COUNT, summary.overdueCount)
                .putInt(KEY_STREAK_DAYS, summary.streakDays)
                .putString(KEY_TOP_CARD_TITLE, summary.topCardTitle)
                .putString(KEY_SNAPSHOT_DATE, summary.snapshotDate)
                .putLong(KEY_UPDATED_AT_MS, System.currentTimeMillis())
                .apply();
    }

    @NonNull
    public static Snapshot load(@NonNull Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        boolean hasSnapshot = prefs.getBoolean(KEY_HAS_SNAPSHOT, false);
        int dueToday = prefs.getInt(KEY_DUE_TODAY_COUNT, 0);
        int overdue = prefs.getInt(KEY_OVERDUE_COUNT, 0);
        int streak = prefs.getInt(KEY_STREAK_DAYS, 0);
        String topTitle = prefs.getString(KEY_TOP_CARD_TITLE, "");
        String date = prefs.getString(KEY_SNAPSHOT_DATE, "");
        long updatedAt = prefs.getLong(KEY_UPDATED_AT_MS, 0L);

        WidgetDueSummary.Summary summary = new WidgetDueSummary.Summary(
                dueToday,
                overdue,
                streak,
                topTitle != null ? topTitle : "",
                date != null ? date : ""
        );
        return new Snapshot(hasSnapshot, summary, updatedAt);
    }

    public static void clear(@NonNull Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().clear().apply();
    }
}
