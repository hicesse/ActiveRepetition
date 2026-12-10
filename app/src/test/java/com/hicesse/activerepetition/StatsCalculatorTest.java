package com.hicesse.activerepetition;

import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.StatsCalculator;
import com.hicesse.activerepetition.domain.StatsCalculator.HeatmapDay;
import com.hicesse.activerepetition.domain.StatsCalculator.OverviewStats;
import com.hicesse.activerepetition.domain.StatsCalculator.SessionSummary;
import com.hicesse.activerepetition.domain.StatsCalculator.SubjectStageBreakdown;
import com.hicesse.activerepetition.model.ReviewLog;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.*;

/**
 * Unit tests for F3 StatsCalculator (session summary, 30d retention, 7d forecast, 12w heatmap, locale safety).
 */
public class StatsCalculatorTest {

    private static final String TODAY = "2026-12-09"; // Wednesday

    private static StudyTask makeCard(
            String id,
            String subjectId,
            String nextReview,
            int reps,
            int intervalDays,
            String lastReviewedDate,
            boolean starred
    ) {
        StudyTask t = new StudyTask();
        t.setId(id);
        t.setSubjectId(subjectId);
        t.setTitle("Card " + id);
        t.setNextReview(nextReview);
        t.setRepetitions(reps);
        t.setIntervalDays(intervalDays);
        t.setLastReviewedDate(lastReviewedDate);
        t.setStarred(starred);
        return t;
    }

    private static ReviewLog makeLog(String dateStr, int quality) {
        ReviewLog log = new ReviewLog();
        log.setId("log-" + dateStr + "-" + quality);
        log.setReviewedDate(dateStr);
        log.setQuality(quality);
        return log;
    }

    @Test
    public void emptyDataProducesZeroedStatsAndValidShapes() {
        OverviewStats stats = StatsCalculator.computeOverviewStats(
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                TODAY
        );
        assertEquals(0, stats.totalCards);
        assertEquals(0, stats.totalSubjects);
        assertEquals(0, stats.starredCards);
        assertEquals(0, stats.dueTodayOrOverdue);
        assertEquals(0, stats.reviews30d);
        assertFalse(stats.hasReviews30d);
        assertEquals(0, stats.retention30dPercent);
        assertEquals(0, stats.currentStreakDays);
        assertEquals(0, stats.masteryPercent);
        assertEquals(7, stats.forecastCounts.length);
        for (int c : stats.forecastCounts) {
            assertEquals(0, c);
        }
        assertEquals(84, stats.heatmapDays.size());
        assertEquals(0, stats.heatmapActiveDays);
        assertEquals(0, stats.heatmapTotalReviews);
        assertTrue(stats.subjectBreakdowns.isEmpty());

        SessionSummary emptySession = StatsCalculator.computeSessionSummary(
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                TODAY
        );
        assertEquals(0, emptySession.cardsReviewed);
        assertEquals(0, emptySession.accuracyPercent);
        assertEquals(0, emptySession.streakDays);
        assertNull(emptySession.nextDueDate);
    }

    @Test
    public void singleCardAndMixedSessionSummariesComputeAccuracyHistogramStreakAndNextDue() {
        StudyTask reviewedToday = makeCard("c1", "s1", "2026-12-10", 1, 1, TODAY, false);
        List<String> priorDates = Arrays.asList("2026-12-08", "2026-12-07");

        // Single pass rating (quality 3 -> 100%, streak continues from Dec 7-8 + Dec 9 = 3)
        SessionSummary passOne = StatsCalculator.computeSessionSummary(
                Collections.singletonList(3),
                Collections.singletonList(reviewedToday),
                priorDates,
                TODAY
        );
        assertEquals(1, passOne.cardsReviewed);
        assertEquals(1, passOne.passedCount);
        assertEquals(100, passOne.accuracyPercent);
        assertEquals(1, passOne.ratingCounts[3]);
        assertEquals(3, passOne.streakDays);
        assertEquals("2026-12-10", passOne.nextDueDate);
        assertEquals(1, passOne.nextDueCount);

        // Single fail rating (quality 2 -> 0% recalled)
        SessionSummary failOne = StatsCalculator.computeSessionSummary(
                Collections.singletonList(2),
                Collections.singletonList(reviewedToday),
                Collections.emptyList(),
                TODAY
        );
        assertEquals(1, failOne.cardsReviewed);
        assertEquals(0, failOne.passedCount);
        assertEquals(0, failOne.accuracyPercent);
        assertEquals(1, failOne.ratingCounts[2]);
        assertEquals(1, failOne.streakDays);

        // Mixed session [0, 2, 3, 4, 5] -> 3/5 = 60%
        SessionSummary mixed = StatsCalculator.computeSessionSummary(
                Arrays.asList(0, 2, 3, 4, 5),
                Collections.singletonList(reviewedToday),
                priorDates,
                TODAY
        );
        assertEquals(5, mixed.cardsReviewed);
        assertEquals(3, mixed.passedCount);
        assertEquals(60, mixed.accuracyPercent);
        assertEquals(1, mixed.ratingCounts[0]);
        assertEquals(0, mixed.ratingCounts[1]);
        assertEquals(1, mixed.ratingCounts[2]);
        assertEquals(1, mixed.ratingCounts[3]);
        assertEquals(1, mixed.ratingCounts[4]);
        assertEquals(1, mixed.ratingCounts[5]);
    }

    @Test
    public void thirtyDayRetentionAndTwelveWeekHeatmapRespectExactDayBoundaries() {
        String startHeatmap = StatsCalculator.computeHeatmapStartDate(TODAY);
        String day29Ago = DateUtils.addDays(TODAY, -29); // Inclusive start of 30d window
        String day30Ago = DateUtils.addDays(TODAY, -30); // Outside 30d window, inside 12w heatmap
        String beforeHeatmap = DateUtils.addDays(startHeatmap, -1); // Excluded everywhere

        List<ReviewLog> logs = Arrays.asList(
                makeLog(TODAY, 5),         // in 30d & heatmap
                makeLog(day29Ago, 4),      // in 30d & heatmap
                makeLog(day29Ago, 2),      // in 30d (fail) & heatmap
                makeLog(day30Ago, 5),      // NOT in 30d, in heatmap
                makeLog(startHeatmap, 4),  // NOT in 30d, first cell of heatmap
                makeLog(beforeHeatmap, 5)  // excluded completely
        );

        OverviewStats stats = StatsCalculator.computeOverviewStats(
                Collections.emptyList(),
                Collections.emptyList(),
                logs,
                TODAY
        );

        assertTrue(stats.hasReviews30d);
        assertEquals(3, stats.reviews30d); // TODAY, day29Ago x2
        assertEquals(67, stats.retention30dPercent); // 2/3 rounded = 67%
        assertEquals(1, stats.currentStreakDays); // TODAY reviewed; yesterday missing

        assertEquals(84, stats.heatmapDays.size());
        assertEquals(startHeatmap, stats.heatmapDays.get(0).date);
        assertEquals(4, stats.heatmapActiveDays); // TODAY, day29Ago, day30Ago, startHeatmap
        assertEquals(5, stats.heatmapTotalReviews); // 1 + 2 + 1 + 1

        int todaySeen = 0;
        int futureSeen = 0;
        for (HeatmapDay cell : stats.heatmapDays) {
            if (cell.isToday) {
                todaySeen++;
                assertEquals(TODAY, cell.date);
                assertEquals(1, cell.count);
                assertFalse(cell.isFuture);
            }
            if (cell.isFuture) {
                futureSeen++;
                assertTrue(cell.date.compareTo(TODAY) > 0);
            }
        }
        assertEquals(1, todaySeen);
        // TODAY is Wednesday (Mon=0, Tue=1, Wed=2 -> Thu, Fri, Sat, Sun = 4 future days)
        assertEquals(4, futureSeen);
    }

    @Test
    public void sevenDayForecastAndSubjectStageDistributionMatchDomainRules() {
        Subject subA = new Subject("sA", "Algorithms", null, "#C07F5A", 1L);
        Subject subB = new Subject("sB", "Databases", null, "#4A90E2", 2L);

        List<StudyTask> tasks = Arrays.asList(
                makeCard("c1", "sA", DateUtils.addDays(TODAY, -2), 0, 1, null, true),  // New + Overdue -> day 0
                makeCard("c2", "sA", TODAY, 1, 3, "2026-12-06", false),                // Learning + Due today -> day 0
                makeCard("c3", "sA", TODAY, 2, 6, TODAY, false),                       // Maturing + Already done today -> NOT in day 0
                makeCard("c4", "sA", DateUtils.addDays(TODAY, 6), 4, 21, TODAY, true), // Mastered + day 6
                makeCard("c5", "sB", DateUtils.addDays(TODAY, 1), 3, 14, TODAY, false),// Maturing + day 1
                makeCard("c6", "sB", DateUtils.addDays(TODAY, 7), 4, 30, TODAY, false) // Mastered + day 7 (outside 7d forecast)
        );

        OverviewStats stats = StatsCalculator.computeOverviewStats(
                Arrays.asList(subA, subB),
                tasks,
                Collections.emptyList(),
                TODAY
        );

        assertEquals(6, stats.totalCards);
        assertEquals(2, stats.totalSubjects);
        assertEquals(2, stats.starredCards);
        assertEquals(2, stats.dueTodayOrOverdue); // c1 + c2

        assertEquals(1, stats.newCount);
        assertEquals(1, stats.learningCount);
        assertEquals(2, stats.maturingCount);
        assertEquals(2, stats.masteredCount);
        assertEquals(33, stats.masteryPercent); // 2/6 = 33%

        assertEquals(2, stats.forecastCounts[0]); // Today (c1 + c2)
        assertEquals(1, stats.forecastCounts[1]); // +1d (c5)
        assertEquals(0, stats.forecastCounts[2]);
        assertEquals(0, stats.forecastCounts[3]);
        assertEquals(0, stats.forecastCounts[4]);
        assertEquals(0, stats.forecastCounts[5]);
        assertEquals(1, stats.forecastCounts[6]); // +6d (c4)

        assertEquals(2, stats.subjectBreakdowns.size());
        SubjectStageBreakdown bA = stats.subjectBreakdowns.get(0);
        assertEquals("sA", bA.subjectId);
        assertEquals(4, bA.totalCards);
        assertEquals(1, bA.newCount);
        assertEquals(1, bA.learningCount);
        assertEquals(1, bA.maturingCount);
        assertEquals(1, bA.masteredCount);
        assertEquals(25, bA.masteryPercent);
    }

    @Test
    public void heatmapQuantizationAndNonGregorianLocalesRemainConsistent() {
        assertEquals(0, StatsCalculator.quantizeHeatmapIntensity(0));
        assertEquals(1, StatsCalculator.quantizeHeatmapIntensity(1));
        assertEquals(1, StatsCalculator.quantizeHeatmapIntensity(2));
        assertEquals(2, StatsCalculator.quantizeHeatmapIntensity(3));
        assertEquals(2, StatsCalculator.quantizeHeatmapIntensity(5));
        assertEquals(3, StatsCalculator.quantizeHeatmapIntensity(6));
        assertEquals(3, StatsCalculator.quantizeHeatmapIntensity(10));
        assertEquals(4, StatsCalculator.quantizeHeatmapIntensity(11));
        assertEquals(4, StatsCalculator.quantizeHeatmapIntensity(40));

        Locale saved = Locale.getDefault();
        try {
            OverviewStats usStats = StatsCalculator.computeOverviewStats(
                    Collections.emptyList(),
                    Collections.singletonList(makeCard("c1", "s1", TODAY, 0, 1, null, false)),
                    Collections.singletonList(makeLog(TODAY, 4)),
                    TODAY
            );

            for (String tag : new String[] { "id-ID", "th-TH-u-ca-buddhist" }) {
                Locale.setDefault(Locale.forLanguageTag(tag));
                OverviewStats locStats = StatsCalculator.computeOverviewStats(
                        Collections.emptyList(),
                        Collections.singletonList(makeCard("c1", "s1", TODAY, 0, 1, null, false)),
                        Collections.singletonList(makeLog(TODAY, 4)),
                        TODAY
                );
                assertEquals(usStats.heatmapDays.get(0).date, locStats.heatmapDays.get(0).date);
                assertEquals(usStats.forecastDates[6], locStats.forecastDates[6]);
                assertEquals(usStats.reviews30d, locStats.reviews30d);
                assertEquals(usStats.retention30dPercent, locStats.retention30dPercent);
            }
        } finally {
            Locale.setDefault(saved);
        }
    }
}
