package com.hicesse.activerepetition;

import com.hicesse.activerepetition.domain.StreakCalculator;
import com.hicesse.activerepetition.model.StudyTask;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class StreakCalculatorTest {

    @Test
    public void streakCountsConsecutiveDaysEndingToday() {
        List<String> dates = Arrays.asList("2026-11-26", "2026-11-26", "2026-11-25", "2026-11-24", "2026-11-20");
        assertEquals(3, StreakCalculator.calculateCurrentStreak(dates, "2026-11-26"));
    }

    @Test
    public void streakStaysAliveIfReviewedYesterday() {
        List<String> dates = Arrays.asList("2026-11-25", "2026-11-24");
        assertEquals(2, StreakCalculator.calculateCurrentStreak(dates, "2026-11-26"));
    }

    @Test
    public void streakResetsIfMissedYesterdayAndToday() {
        List<String> dates = Arrays.asList("2026-11-24", "2026-11-23");
        assertEquals(0, StreakCalculator.calculateCurrentStreak(dates, "2026-11-26"));
    }

    @Test
    public void emptyDatesReturnsZero() {
        assertEquals(0, StreakCalculator.calculateCurrentStreak(Collections.emptyList(), "2026-11-26"));
    }

    @Test
    public void findNextUpcomingPicksEarliestFutureDateAndCountsTasks() {
        StudyTask past = new StudyTask();
        past.setNextReview("2026-11-25");

        StudyTask today = new StudyTask();
        today.setNextReview("2026-11-26");

        StudyTask soon1 = new StudyTask();
        soon1.setNextReview("2026-11-28");

        StudyTask soon2 = new StudyTask();
        soon2.setNextReview("2026-11-28");

        StudyTask later = new StudyTask();
        later.setNextReview("2026-12-03");

        StreakCalculator.NextUpcoming next = StreakCalculator.findNextUpcoming(
                Arrays.asList(past, today, later, soon1, soon2),
                "2026-11-26"
        );
        assertNotNull(next);
        assertEquals("2026-11-28", next.date);
        assertEquals(2, next.count);
    }
}
