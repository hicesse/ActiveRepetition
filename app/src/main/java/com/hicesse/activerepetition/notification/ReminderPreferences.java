package com.hicesse.activerepetition.notification;

import android.content.Context;
import android.content.SharedPreferences;

import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.model.StudyTask;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Persists daily reminder preferences and a lightweight local snapshot of scheduled task dates
 * so reminders can evaluate due/overdue counts offline without a background network round-trip.
 */
public final class ReminderPreferences {

    private static final String PREF_NAME = "ar_reminders";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_HOUR = "hour";
    private static final String KEY_MINUTE = "minute";
    private static final String KEY_DUE_SNAPSHOT = "due_snapshot";

    private ReminderPreferences() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    public static int getHour(Context context) {
        return prefs(context).getInt(KEY_HOUR, 9);
    }

    public static int getMinute(Context context) {
        return prefs(context).getInt(KEY_MINUTE, 0);
    }

    public static void setTime(Context context, int hour, int minute) {
        prefs(context).edit()
                .putInt(KEY_HOUR, hour)
                .putInt(KEY_MINUTE, minute)
                .apply();
    }

    public static String formatTime(int hour, int minute) {
        return String.format(Locale.US, "%02d:%02d", hour, minute);
    }

    /**
     * Stores counts of active tasks grouped by YYYY-MM-DD nextReview date (e.g. "2026-11-27:3;2026-11-28:1").
     */
    public static void cacheTaskSchedule(Context context, List<StudyTask> tasks) {
        if (tasks == null) return;
        Map<String, Integer> counts = new HashMap<>();
        for (StudyTask t : tasks) {
            String nr = t.getNextReview();
            if (!DateUtils.isValidDate(nr)) continue;
            // Skip tasks already reviewed on/after their current cycle
            if (t.getLastReviewedDate() != null && t.getLastReviewedDate().compareTo(nr) >= 0) {
                continue;
            }
            Integer c = counts.get(nr);
            counts.put(nr, c == null ? 1 : c + 1);
        }

        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (sb.length() > 0) sb.append(';');
            sb.append(entry.getKey()).append(':').append(entry.getValue());
        }
        prefs(context).edit().putString(KEY_DUE_SNAPSHOT, sb.toString()).apply();
    }

    public static void clearTaskSchedule(Context context) {
        prefs(context).edit().remove(KEY_DUE_SNAPSHOT).apply();
    }

    /**
     * Counts cached tasks whose scheduled nextReview <= todayStr.
     */
    public static int countCachedDueOrOverdue(Context context, String todayStr) {
        String raw = prefs(context).getString(KEY_DUE_SNAPSHOT, "");
        if (raw == null || raw.isEmpty()) return 0;

        int total = 0;
        String[] entries = raw.split(";");
        for (String entry : entries) {
            int sep = entry.indexOf(':');
            if (sep <= 0 || sep >= entry.length() - 1) continue;
            String date = entry.substring(0, sep);
            if (date.compareTo(todayStr) <= 0) {
                try {
                    total += Integer.parseInt(entry.substring(sep + 1));
                } catch (NumberFormatException ignored) {
                    // Skip malformed entry
                }
            }
        }
        return total;
    }
}
