package com.hicesse.activerepetition.domain;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Local calendar date utilities (YYYY-MM-DD).
 * Avoids UTC midnight boundary shifts when calculating review schedules.
 */
public final class DateUtils {

    private static final String DATE_PATTERN = "yyyy-MM-dd";

    private DateUtils() {}

    public static String todayStr() {
        SimpleDateFormat sdf = new SimpleDateFormat(DATE_PATTERN, Locale.US);
        sdf.setLenient(false);
        return sdf.format(new Date());
    }

    public static String currentMonthStr() {
        String today = todayStr();
        return today.substring(0, 7);
    }

    public static boolean isValidDate(String dateStr) {
        if (dateStr == null || !dateStr.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
            return false;
        }
        SimpleDateFormat sdf = new SimpleDateFormat(DATE_PATTERN, Locale.US);
        sdf.setLenient(false);
        try {
            sdf.parse(dateStr);
            return true;
        } catch (ParseException e) {
            return false;
        }
    }

    public static String addDays(String baseDateStr, int days) {
        String safeBase = isValidDate(baseDateStr) ? baseDateStr : todayStr();
        String[] parts = safeBase.split("-");
        int y = Integer.parseInt(parts[0]);
        int m = Integer.parseInt(parts[1]) - 1;
        int d = Integer.parseInt(parts[2]);

        Calendar cal = Calendar.getInstance(Locale.US);
        cal.clear();
        cal.set(y, m, d);
        cal.add(Calendar.DAY_OF_MONTH, days);

        return String.format(
                Locale.US,
                "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
        );
    }

    public static String tomorrowStr(String baseDateStr) {
        return addDays(baseDateStr, 1);
    }

    public static String formatDisplayDate(String dateStr) {
        if (!isValidDate(dateStr)) {
            return dateStr == null ? "" : dateStr;
        }
        try {
            SimpleDateFormat in = new SimpleDateFormat(DATE_PATTERN, Locale.US);
            in.setLenient(false);
            Date parsed = in.parse(dateStr);
            SimpleDateFormat out = new SimpleDateFormat("EEE, MMM d, yyyy", Locale.US);
            return parsed != null ? out.format(parsed) : dateStr;
        } catch (ParseException e) {
            return dateStr;
        }
    }

    public static String formatFromYmd(int year, int monthZeroBased, int dayOfMonth) {
        return String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, dayOfMonth);
    }

    public static int[] parseYmd(String dateStr) {
        String safe = isValidDate(dateStr) ? dateStr : todayStr();
        String[] parts = safe.split("-");
        return new int[] {
                Integer.parseInt(parts[0]),
                Integer.parseInt(parts[1]) - 1,
                Integer.parseInt(parts[2])
        };
    }

    public static String greetingPrefix() {
        int hour = Calendar.getInstance(Locale.US).get(Calendar.HOUR_OF_DAY);
        if (hour >= 5 && hour < 12) {
            return "Good morning,";
        } else if (hour >= 12 && hour < 18) {
            return "Good afternoon,";
        } else {
            return "Good evening,";
        }
    }

    /**
     * Returns 0 = morning, 1 = afternoon, 2 = evening.
     */
    public static int timeOfDayBucket() {
        int hour = Calendar.getInstance(Locale.US).get(Calendar.HOUR_OF_DAY);
        if (hour >= 5 && hour < 12) return 0;
        if (hour >= 12 && hour < 18) return 1;
        return 2;
    }

    /**
     * Returns 7 YYYY-MM-DD dates (Mon..Sun) for the week containing baseDateStr.
     */
    public static String[] weekDatesMonToSun(String baseDateStr) {
        int[] ymd = parseYmd(baseDateStr);
        Calendar cal = Calendar.getInstance(Locale.US);
        cal.clear();
        cal.set(ymd[0], ymd[1], ymd[2]);
        int dow = cal.get(Calendar.DAY_OF_WEEK); // Sun=1, Mon=2..Sat=7
        int offsetToMonday = (dow == Calendar.SUNDAY) ? -6 : (Calendar.MONDAY - dow);
        cal.add(Calendar.DAY_OF_MONTH, offsetToMonday);

        String[] result = new String[7];
        for (int i = 0; i < 7; i++) {
            result[i] = formatFromYmd(
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
            );
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
        return result;
    }

    public static String shortDayLabel(String dateStr) {
        if (!isValidDate(dateStr)) return "";
        try {
            SimpleDateFormat in = new SimpleDateFormat(DATE_PATTERN, Locale.US);
            in.setLenient(false);
            Date parsed = in.parse(dateStr);
            SimpleDateFormat out = new SimpleDateFormat("EEE", Locale.US);
            return parsed != null ? out.format(parsed) : "";
        } catch (ParseException e) {
            return "";
        }
    }

    public static String dayOfMonthStr(String dateStr) {
        if (!isValidDate(dateStr)) return "";
        return String.valueOf(Integer.parseInt(dateStr.substring(8, 10)));
    }

    public static String formatMonthYear(int year, int monthZeroBased) {
        Calendar cal = Calendar.getInstance(Locale.US);
        cal.clear();
        cal.set(year, monthZeroBased, 1);
        SimpleDateFormat out = new SimpleDateFormat("MMMM yyyy", Locale.US);
        return out.format(cal.getTime());
    }

    public static int daysInMonth(int year, int monthZeroBased) {
        Calendar cal = Calendar.getInstance(Locale.US);
        cal.clear();
        cal.set(year, monthZeroBased, 1);
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    /**
     * Offset (0..6) where 0 = Sunday, 1 = Monday, ..., 6 = Saturday.
     */
    public static int firstDayOfMonthSundayOffset(int year, int monthZeroBased) {
        Calendar cal = Calendar.getInstance(Locale.US);
        cal.clear();
        cal.set(year, monthZeroBased, 1);
        return cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
    }
}
