package com.hicesse.activerepetition.ui;

import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.model.ReviewLog;
import com.hicesse.activerepetition.model.StudyTask;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Pure UI formatting helpers for human-readable Card Catalog copy.
 * Keeps raw SM-2 parameters and ISO dates out of everyday reading surfaces.
 */
public final class HumanCopyFormatter {

    private HumanCopyFormatter() {}

    /**
     * Derives a 0..5 mastery stage pip count from a card's repetition count and interval length.
     */
    public static int computeStagePips(StudyTask task) {
        if (task == null) return 0;
        int reps = task.getRepetitions();
        int interval = task.getIntervalDays();
        if (reps <= 0) return 0;
        if (reps >= 5 || interval >= 45) return 5;
        if (reps == 4 || interval >= 21) return 4;
        if (reps == 3 || interval >= 10) return 3;
        if (reps == 2 || interval >= 6) return 2;
        return 1;
    }

    /**
     * Formats an active study card's cadence in warm human language.
     * Examples: "New card", "Reviewed 1× · Daily", "Every 6 days · Reviewed 3×".
     */
    public static String formatTaskMeta(StudyTask task) {
        if (task == null || task.getRepetitions() <= 0) {
            return "New card";
        }
        int reps = task.getRepetitions();
        int interval = task.getIntervalDays();
        if (interval <= 1) {
            return "Reviewed " + reps + "× · Daily";
        }
        return "Every " + interval + " days · Reviewed " + reps + "×";
    }

    /**
     * Formats an overdue card's due date in human copy: "Due yesterday", "Due Thu 26".
     */
    public static String formatOverdueMeta(StudyTask task, String todayStr) {
        if (task == null || task.getNextReview() == null) {
            return formatTaskMeta(task);
        }
        String dueLabel = formatShortDate(task.getNextReview(), todayStr);
        if ("Yesterday".equals(dueLabel)) {
            return "Due yesterday";
        }
        return "Due " + dueLabel;
    }

    /**
     * Formats a completed review log row without ISO dates or raw Q-scores.
     * Example: "Next review tomorrow", "Next review Sat 28", "Next review Dec 3".
     */
    public static String formatCompletedMeta(ReviewLog log, String todayStr) {
        if (log == null || log.getNextReview() == null) {
            return "Reviewed today";
        }
        String shortDate = formatShortDate(log.getNextReview(), todayStr);
        if ("Tomorrow".equals(shortDate)) {
            return "Next review tomorrow";
        }
        if ("Today".equals(shortDate)) {
            return "Next review today";
        }
        return "Next review " + shortDate;
    }

    /**
     * Formats a YYYY-MM-DD date relative to today: "Today", "Tomorrow", "Yesterday", "Sat 28", or "Dec 3".
     */
    public static String formatShortDate(String ymd, String todayStr) {
        if (ymd == null || !DateUtils.isValidDate(ymd)) {
            return ymd != null ? ymd : "";
        }
        if (ymd.equals(todayStr)) return "Today";
        if (ymd.equals(DateUtils.tomorrowStr(todayStr))) return "Tomorrow";
        if (ymd.equals(DateUtils.addDays(todayStr, -1))) return "Yesterday";

        int[] target = DateUtils.parseYmd(ymd);
        int[] today = DateUtils.parseYmd(todayStr);

        Calendar cal = Calendar.getInstance(Locale.US);
        cal.clear();
        cal.set(target[0], target[1], target[2], 12, 0, 0);

        if (target[0] == today[0] && target[1] == today[1]) {
            return new SimpleDateFormat("EEE d", Locale.US).format(cal.getTime());
        }
        return new SimpleDateFormat("MMM d", Locale.US).format(cal.getTime());
    }

    /**
     * Formats the "next scheduled" calm prose hint for empty-queue views.
     * Example: "Next up: Tomorrow · 7 cards".
     */
    public static String formatNextDueProse(String nextDate, int count, String todayStr) {
        String dateLabel = formatShortDate(nextDate, todayStr);
        String noun = count == 1 ? "card" : "cards";
        return "Next up: " + dateLabel + " · " + count + " " + noun;
    }

    /**
     * Formats a next-review interval after rating inside ReviewActivity summary.
     */
    public static String formatNextIntervalHuman(int intervalDays) {
        if (intervalDays <= 1) {
            return "Next review tomorrow";
        }
        return "Next review in " + intervalDays + " days";
    }
}
