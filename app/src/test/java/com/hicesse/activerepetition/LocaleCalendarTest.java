package com.hicesse.activerepetition;

import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.Sm2Algorithm;
import com.hicesse.activerepetition.domain.StatsCalculator;
import com.hicesse.activerepetition.domain.StreakCalculator;
import com.hicesse.activerepetition.model.ReviewLog;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;
import com.hicesse.activerepetition.notification.ReminderScheduler;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.*;

/**
 * Verifies DateUtils and ReminderScheduler produce identical Gregorian/ASCII results
 * regardless of the device default locale (including Buddhist and Islamic calendars).
 */
public class LocaleCalendarTest {

    private static final Locale[] TEST_LOCALES = new Locale[] {
            Locale.forLanguageTag("en-US"),
            Locale.forLanguageTag("id-ID"),
            Locale.forLanguageTag("in-ID"),
            Locale.forLanguageTag("th-TH"),
            Locale.forLanguageTag("th-TH-u-ca-buddhist"),
            Locale.forLanguageTag("ar-SA-u-ca-islamic")
    };

    private Locale savedDefault;
    private Locale savedDisplay;
    private Locale savedFormat;

    @Before
    public void saveLocale() {
        savedDefault = Locale.getDefault();
        savedDisplay = Locale.getDefault(Locale.Category.DISPLAY);
        savedFormat = Locale.getDefault(Locale.Category.FORMAT);
    }

    @After
    public void restoreLocale() {
        Locale.setDefault(savedDefault);
        Locale.setDefault(Locale.Category.DISPLAY, savedDisplay);
        Locale.setDefault(Locale.Category.FORMAT, savedFormat);
    }

    private void applyDefaultLocale(Locale locale) {
        Locale.setDefault(locale);
        Locale.setDefault(Locale.Category.DISPLAY, locale);
        Locale.setDefault(Locale.Category.FORMAT, locale);
    }

    @Test
    public void dateUtilsCalculationsAreIdenticalAcrossCalendarsAndLocales() {
        applyDefaultLocale(Locale.US);
        String expectedToday = DateUtils.todayStr();
        String expectedGreeting = DateUtils.greetingPrefix();
        int expectedBucket = DateUtils.timeOfDayBucket();
        String[] expectedWeek = new String[] {
                "2026-11-23", "2026-11-24", "2026-11-25", "2026-11-26",
                "2026-11-27", "2026-11-28", "2026-11-29"
        };

        for (Locale locale : TEST_LOCALES) {
            applyDefaultLocale(locale);
            String tag = locale.toLanguageTag();

            // Gregorian leap year (2024 BE = 1481 CE is NOT leap in BuddhistCalendar)
            assertEquals(tag + " addDays leap", "2024-02-29", DateUtils.addDays("2024-02-28", 1));
            assertEquals(tag + " addDays month rollover", "2026-12-03", DateUtils.addDays("2026-11-28", 5));
            assertEquals(tag + " addDays year rollback", "2025-12-31", DateUtils.addDays("2026-01-01", -1));

            assertEquals(tag + " daysInMonth leap Feb", 29, DateUtils.daysInMonth(2024, Calendar.FEBRUARY));
            assertEquals(tag + " daysInMonth common Feb", 28, DateUtils.daysInMonth(2026, Calendar.FEBRUARY));

            // Nov 1, 2026 is Sunday -> offset 0
            assertEquals(tag + " firstDayOfMonthSundayOffset",
                    0, DateUtils.firstDayOfMonthSundayOffset(2026, Calendar.NOVEMBER));
            // Feb 1, 2024 is Thursday -> offset 4
            assertEquals(tag + " firstDayOfMonthSundayOffset leap",
                    4, DateUtils.firstDayOfMonthSundayOffset(2024, Calendar.FEBRUARY));

            assertArrayEquals(tag + " weekDatesMonToSun",
                    expectedWeek, DateUtils.weekDatesMonToSun("2026-11-28"));

            assertEquals(tag + " formatMonthYear",
                    "November 2026", DateUtils.formatMonthYear(2026, Calendar.NOVEMBER));
            assertEquals(tag + " formatDisplayDate",
                    "Sat, Nov 28, 2026", DateUtils.formatDisplayDate("2026-11-28"));

            assertEquals(tag + " todayStr", expectedToday, DateUtils.todayStr());
            assertTrue(tag + " todayStr ASCII Gregorian", DateUtils.todayStr().matches("^20\\d{2}-\\d{2}-\\d{2}$"));
            assertEquals(tag + " greetingPrefix", expectedGreeting, DateUtils.greetingPrefix());
            assertEquals(tag + " timeOfDayBucket", expectedBucket, DateUtils.timeOfDayBucket());
        }
    }

    @Test
    public void reminderSchedulerNextTriggerIsIdenticalAcrossCalendarsAndLocales() {
        Calendar base = Calendar.getInstance(Locale.US);
        base.set(2026, Calendar.NOVEMBER, 28, 8, 15, 0);
        base.set(Calendar.MILLISECOND, 0);
        long nowBeforeNineThirty = base.getTimeInMillis();

        base.set(2026, Calendar.NOVEMBER, 28, 10, 0, 0);
        long nowAfterNineThirty = base.getTimeInMillis();

        applyDefaultLocale(Locale.US);
        long expectedSameDay = ReminderScheduler.computeNextTriggerMillis(9, 30, nowBeforeNineThirty);
        long expectedNextDay = ReminderScheduler.computeNextTriggerMillis(9, 30, nowAfterNineThirty);

        assertTrue("Same-day trigger must be in the future", expectedSameDay > nowBeforeNineThirty);
        assertEquals("Next-day trigger must be 24h after same-day trigger",
                24L * 60L * 60L * 1000L, expectedNextDay - expectedSameDay);

        for (Locale locale : TEST_LOCALES) {
            applyDefaultLocale(locale);
            String tag = locale.toLanguageTag();

            assertEquals(tag + " same-day trigger",
                    expectedSameDay, ReminderScheduler.computeNextTriggerMillis(9, 30, nowBeforeNineThirty));
            assertEquals(tag + " next-day trigger",
                    expectedNextDay, ReminderScheduler.computeNextTriggerMillis(9, 30, nowAfterNineThirty));
        }
    }

    @Test
    public void domainSchedulingAndStatsAreIdenticalAcrossIndonesianAndNonGregorianLocales() {
        Subject subject = new Subject("sub-1", "Algorithms", "", "#4A90E2", 1L);
        StudyTask task = new StudyTask();
        task.setId("t-1");
        task.setSubjectId("sub-1");
        task.setTitle("Binary Search");
        task.setNextReview("2026-11-28");
        task.setEaseFactor(2.5);
        task.setRepetitions(2);
        task.setIntervalDays(6);

        ReviewLog log1 = new ReviewLog();
        log1.setReviewedDate("2026-11-27");
        log1.setQuality(4);
        ReviewLog log2 = new ReviewLog();
        log2.setReviewedDate("2026-11-28");
        log2.setQuality(5);

        List<Subject> subjects = Arrays.asList(subject);
        List<StudyTask> tasks = Arrays.asList(task);
        List<ReviewLog> logs = Arrays.asList(log1, log2);
        List<String> reviewedDates = Arrays.asList("2026-11-26", "2026-11-27", "2026-11-28");

        applyDefaultLocale(Locale.US);
        Sm2Algorithm.Result expectedSm2 = Sm2Algorithm.calculate(4, 2.5, 2, 6, "2026-11-28");
        int expectedStreak = StreakCalculator.calculateCurrentStreak(reviewedDates, "2026-11-28");
        StatsCalculator.OverviewStats expectedStats =
                StatsCalculator.computeOverviewStats(subjects, tasks, logs, "2026-11-28");

        for (Locale locale : TEST_LOCALES) {
            applyDefaultLocale(locale);
            String tag = locale.toLanguageTag();

            Sm2Algorithm.Result sm2 = Sm2Algorithm.calculate(4, 2.5, 2, 6, "2026-11-28");
            assertEquals(tag + " sm2 nextReview", expectedSm2.nextReview, sm2.nextReview);
            assertEquals(tag + " sm2 intervalDays", expectedSm2.intervalDays, sm2.intervalDays);
            assertEquals(tag + " sm2 easeFactor", expectedSm2.easeFactor, sm2.easeFactor, 0.0001);
            assertEquals(tag + " sm2 repetitions", expectedSm2.repetitions, sm2.repetitions);
            assertTrue(tag + " sm2 nextReview ASCII", sm2.nextReview.matches("^20\\d{2}-\\d{2}-\\d{2}$"));

            int streak = StreakCalculator.calculateCurrentStreak(reviewedDates, "2026-11-28");
            assertEquals(tag + " streak", expectedStreak, streak);

            StatsCalculator.OverviewStats stats =
                    StatsCalculator.computeOverviewStats(subjects, tasks, logs, "2026-11-28");
            assertEquals(tag + " reviews30d", expectedStats.reviews30d, stats.reviews30d);
            assertEquals(tag + " retention30d", expectedStats.retention30dPercent, stats.retention30dPercent);
            assertEquals(tag + " streakDays", expectedStats.currentStreakDays, stats.currentStreakDays);
            assertArrayEquals(tag + " forecastDates", expectedStats.forecastDates, stats.forecastDates);
            assertArrayEquals(tag + " forecastCounts", expectedStats.forecastCounts, stats.forecastCounts);
            assertEquals(tag + " heatmapSize", expectedStats.heatmapDays.size(), stats.heatmapDays.size());
            for (int i = 0; i < expectedStats.heatmapDays.size(); i++) {
                String d = stats.heatmapDays.get(i).date;
                assertEquals(tag + " heatmap date[" + i + "]",
                        expectedStats.heatmapDays.get(i).date, d);
                assertTrue(tag + " heatmap ASCII[" + i + "]", d.matches("^20\\d{2}-\\d{2}-\\d{2}$"));
            }
        }
    }
}
