package com.hicesse.activerepetition;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.hicesse.activerepetition.domain.WidgetDueSummary;
import com.hicesse.activerepetition.model.StudyTask;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class WidgetDueSummaryTest {

    private static StudyTask task(
            String id,
            String title,
            String nextReview,
            String lastReviewed,
            long createdAt
    ) {
        StudyTask t = new StudyTask();
        t.setId(id);
        t.setTitle(title);
        t.setNextReview(nextReview);
        t.setLastReviewedDate(lastReviewed);
        t.setCreatedAt(createdAt);
        return t;
    }

    @Test
    public void compute_handlesNullAndEmptyInputs() {
        WidgetDueSummary.Summary empty = WidgetDueSummary.compute(null, null, "2026-12-10");
        assertEquals(0, empty.dueTodayCount);
        assertEquals(0, empty.overdueCount);
        assertEquals(0, empty.streakDays);
        assertEquals("", empty.topCardTitle);
        assertEquals("2026-12-10", empty.snapshotDate);
    }

    @Test
    public void compute_returnsZeroesForInvalidTodayDate() {
        List<StudyTask> tasks = Collections.singletonList(
                task("1", "Valid Card", "2026-12-10", null, 100L)
        );
        WidgetDueSummary.Summary summary = WidgetDueSummary.compute(
                tasks, Collections.singletonList("2026-12-10"), "not-a-date"
        );
        assertEquals(0, summary.dueTodayCount);
        assertEquals(0, summary.overdueCount);
        assertEquals(0, summary.streakDays);
        assertEquals("", summary.topCardTitle);
        assertEquals("", summary.snapshotDate);
    }

    @Test
    public void compute_countsOverdueAndDueTodayExcludingFutureAndReviewedCycle() {
        List<StudyTask> tasks = Arrays.asList(
                // Overdue & reviewable
                task("t1", "Spaced   Repetition\nCurves", "2026-12-08", "2026-12-01", 200L),
                // Due today & reviewable
                task("t2", "SM-2 Ease Factor", "2026-12-10", null, 100L),
                // Due earlier than t1 -> must win topCardTitle
                task("t0", "Oldest Overdue Card", "2026-12-07", null, 500L),
                // Already reviewed today for its 2026-12-10 cycle -> excluded
                task("t3", "Already Reviewed Today", "2026-12-10", "2026-12-10", 50L),
                // Scheduled in the future -> excluded
                task("t4", "Future Card", "2026-12-11", null, 10L)
        );

        WidgetDueSummary.Summary summary = WidgetDueSummary.compute(
                tasks,
                Arrays.asList("2026-12-08", "2026-12-09", "2026-12-10"),
                "2026-12-10"
        );

        assertEquals(3, summary.dueTodayCount);
        assertEquals(2, summary.overdueCount);
        assertEquals(3, summary.streakDays);
        assertEquals("Oldest Overdue Card", summary.topCardTitle);
        assertEquals("2026-12-10", summary.snapshotDate);
    }

    @Test
    public void compute_breaksDateTiesByCreatedAtAndClampsLongTitles() {
        String longTitle = "A".repeat(95);
        List<StudyTask> tasks = Arrays.asList(
                task("late", "Later Same Day", "2026-12-10", null, 300L),
                task("blank", "   ", "2026-12-09", null, 10L),
                task("first", longTitle, "2026-12-10", null, 100L)
        );

        WidgetDueSummary.Summary summary = WidgetDueSummary.compute(
                tasks,
                Collections.singletonList("2026-12-09"),
                "2026-12-10"
        );

        assertEquals(3, summary.dueTodayCount);
        assertEquals(1, summary.overdueCount);
        assertEquals(1, summary.streakDays);
        assertEquals(WidgetDueSummary.MAX_TOP_TITLE_LENGTH, summary.topCardTitle.length());
        assertTrue(summary.topCardTitle.endsWith("\u2026"));
    }

    @Test
    public void isSnapshotStale_detectsDateChangesAndInvalidDates() {
        assertFalse(WidgetDueSummary.isSnapshotStale("2026-12-10", "2026-12-10"));
        assertTrue(WidgetDueSummary.isSnapshotStale("2026-12-09", "2026-12-10"));
        assertTrue(WidgetDueSummary.isSnapshotStale("", "2026-12-10"));
        assertTrue(WidgetDueSummary.isSnapshotStale(null, "2026-12-10"));
        assertTrue(WidgetDueSummary.isSnapshotStale("2026-12-10", "invalid"));
    }
}
