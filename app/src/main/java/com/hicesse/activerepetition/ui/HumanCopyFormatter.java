package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.os.LocaleList;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.hicesse.activerepetition.R;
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

    private static final Locale ID_GREGORY_LOCALE = Locale.forLanguageTag("id-ID-u-ca-gregory");

    private HumanCopyFormatter() {}

    /**
     * Resolves the Gregorian display locale matching the active app UI language
     * (Indonesian uses Gregorian months with ASCII digits; all other tags use {@link Locale#US}).
     */
    @NonNull
    public static Locale activeDisplayLocale(@NonNull Context context) {
        LocaleListCompat appLocales = AppCompatDelegate.getApplicationLocales();
        Locale primary = !appLocales.isEmpty() ? appLocales.get(0) : null;
        if (primary == null && context.getResources() != null) {
            LocaleList configLocales = context.getResources().getConfiguration().getLocales();
            if (!configLocales.isEmpty()) {
                primary = configLocales.get(0);
            }
        }
        if (primary != null) {
            String lang = primary.getLanguage();
            if ("id".equalsIgnoreCase(lang) || "in".equalsIgnoreCase(lang)) {
                return ID_GREGORY_LOCALE;
            }
        }
        return Locale.US;
    }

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

    @NonNull
    public static String formatTaskMeta(@NonNull Context context, @Nullable StudyTask task) {
        if (task == null || task.getRepetitions() <= 0) {
            return context.getString(R.string.copy_new_card);
        }
        int reps = task.getRepetitions();
        int interval = task.getIntervalDays();
        if (interval <= 1) {
            return context.getString(R.string.copy_reviewed_daily_format, reps);
        }
        return context.getString(R.string.copy_every_days_reviewed_format, interval, reps);
    }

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

    @NonNull
    public static String formatOverdueMeta(
            @NonNull Context context,
            @Nullable StudyTask task,
            @NonNull String todayStr
    ) {
        if (task == null || task.getNextReview() == null) {
            return formatTaskMeta(context, task);
        }
        String ymd = task.getNextReview();
        if (ymd.equals(DateUtils.addDays(todayStr, -1))) {
            return context.getString(R.string.copy_due_yesterday);
        }
        String dueLabel = formatShortDate(context, ymd, todayStr);
        return context.getString(R.string.copy_due_on_format, dueLabel);
    }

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

    @NonNull
    public static String formatCompletedMeta(
            @NonNull Context context,
            @Nullable ReviewLog log,
            @NonNull String todayStr
    ) {
        if (log == null || log.getNextReview() == null) {
            return context.getString(R.string.copy_reviewed_today);
        }
        String next = log.getNextReview();
        if (next.equals(DateUtils.tomorrowStr(todayStr))) {
            return context.getString(R.string.copy_next_review_tomorrow);
        }
        if (next.equals(todayStr)) {
            return context.getString(R.string.copy_next_review_today);
        }
        return context.getString(
                R.string.copy_next_review_on_format,
                formatShortDate(context, next, todayStr)
        );
    }

    public static String formatShortDate(String ymd, String todayStr) {
        return formatShortDateWithLocale(
                ymd, todayStr, Locale.US, "Today", "Tomorrow", "Yesterday");
    }

    @NonNull
    public static String formatShortDate(
            @NonNull Context context,
            @Nullable String ymd,
            @NonNull String todayStr
    ) {
        return formatShortDateWithLocale(
                ymd,
                todayStr,
                activeDisplayLocale(context),
                context.getString(R.string.common_today),
                context.getString(R.string.common_tomorrow),
                context.getString(R.string.common_yesterday)
        );
    }

    private static String formatShortDateWithLocale(
            @Nullable String ymd,
            @NonNull String todayStr,
            @NonNull Locale displayLocale,
            @NonNull String todayWord,
            @NonNull String tomorrowWord,
            @NonNull String yesterdayWord
    ) {
        if (ymd == null || !DateUtils.isValidDate(ymd)) {
            return ymd != null ? ymd : "";
        }
        if (ymd.equals(todayStr)) return todayWord;
        if (ymd.equals(DateUtils.tomorrowStr(todayStr))) return tomorrowWord;
        if (ymd.equals(DateUtils.addDays(todayStr, -1))) return yesterdayWord;

        int[] target = DateUtils.parseYmd(ymd);
        int[] today = DateUtils.parseYmd(todayStr);

        Calendar cal = Calendar.getInstance(Locale.US);
        cal.clear();
        cal.set(target[0], target[1], target[2], 12, 0, 0);

        if (target[0] == today[0] && target[1] == today[1]) {
            return new SimpleDateFormat("EEE d", displayLocale).format(cal.getTime());
        }
        return new SimpleDateFormat("MMM d", displayLocale).format(cal.getTime());
    }

    public static String formatNextDueProse(String nextDate, int count, String todayStr) {
        String dateLabel = formatShortDate(nextDate, todayStr);
        String noun = count == 1 ? "card" : "cards";
        return "Next up: " + dateLabel + " · " + count + " " + noun;
    }

    @NonNull
    public static String formatNextDueProse(
            @NonNull Context context,
            @NonNull String nextDate,
            int count,
            @NonNull String todayStr
    ) {
        String dateLabel = formatShortDate(context, nextDate, todayStr);
        return count == 1
                ? context.getString(R.string.copy_next_up_one_format, dateLabel)
                : context.getString(R.string.copy_next_up_many_format, dateLabel, count);
    }

    public static String formatNextIntervalHuman(int intervalDays) {
        if (intervalDays <= 1) {
            return "Next review tomorrow";
        }
        return "Next review in " + intervalDays + " days";
    }

    @NonNull
    public static String formatNextIntervalHuman(@NonNull Context context, int intervalDays) {
        if (intervalDays <= 1) {
            return context.getString(R.string.copy_next_review_tomorrow);
        }
        return context.getString(R.string.copy_next_review_in_days, intervalDays);
    }

    @NonNull
    public static String formatDisplayDate(@NonNull Context context, @NonNull String ymd) {
        if (!DateUtils.isValidDate(ymd)) {
            return ymd;
        }
        int[] p = DateUtils.parseYmd(ymd);
        Calendar cal = Calendar.getInstance(Locale.US);
        cal.clear();
        cal.set(p[0], p[1], p[2], 12, 0, 0);
        return new SimpleDateFormat("EEE, MMM d, yyyy", activeDisplayLocale(context))
                .format(cal.getTime());
    }

    @NonNull
    public static String formatShortWeekday(@NonNull Context context, @NonNull String ymd) {
        if (!DateUtils.isValidDate(ymd)) {
            return ymd;
        }
        int[] p = DateUtils.parseYmd(ymd);
        Calendar cal = Calendar.getInstance(Locale.US);
        cal.clear();
        cal.set(p[0], p[1], p[2], 12, 0, 0);
        return new SimpleDateFormat("EEE", activeDisplayLocale(context))
                .format(cal.getTime());
    }

    @NonNull
    public static String formatMonthYear(@NonNull Context context, int year, int calendarMonth) {
        Calendar cal = Calendar.getInstance(Locale.US);
        cal.clear();
        cal.set(year, calendarMonth, 1, 12, 0, 0);
        return new SimpleDateFormat("MMMM yyyy", activeDisplayLocale(context))
                .format(cal.getTime());
    }

    @NonNull
    public static String formatGreetingPrefix(@NonNull Context context) {
        int bucket = DateUtils.timeOfDayBucket();
        if (bucket == 0) {
            return context.getString(R.string.greeting_morning);
        }
        if (bucket == 1) {
            return context.getString(R.string.greeting_afternoon);
        }
        return context.getString(R.string.greeting_evening);
    }

    @NonNull
    public static String formatQualityLabel(@NonNull Context context, int quality) {
        switch (quality) {
            case 0:
                return context.getString(R.string.rating_0_label);
            case 1:
                return context.getString(R.string.rating_1_label);
            case 2:
                return context.getString(R.string.rating_2_label);
            case 3:
                return context.getString(R.string.rating_3_label);
            case 4:
                return context.getString(R.string.rating_4_label);
            case 5:
            default:
                return context.getString(R.string.rating_5_label);
        }
    }
}
