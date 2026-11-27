package com.hicesse.activerepetition;

import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.Sm2Algorithm;
import com.hicesse.activerepetition.model.StudyTask;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Unit tests for SM-2 Algorithm & Review Invariants (mirrors web __tests__/sm2.test.js).
 */
public class Sm2AlgorithmTest {

    private String day(int offset) {
        return DateUtils.addDays("2024-01-01", offset);
    }

    @Test
    public void workedExampleFromPlan() {
        double ef = 2.5;
        int interval = 1;
        int reps = 0;

        // Review 1 (Day 1, n=0, q=4): EF=2.5, I=1, n=1, next=Day 2
        Sm2Algorithm.Result r1 = Sm2Algorithm.calculate(4, ef, reps, interval, day(1));
        assertEquals(2.5, r1.easeFactor, 0.001);
        assertEquals(1, r1.intervalDays);
        assertEquals(1, r1.repetitions);
        assertEquals(day(2), r1.nextReview);

        // Review 2 (Day 2, n=1, q=4): EF=2.5, I=6, n=2, next=Day 8
        Sm2Algorithm.Result r2 = Sm2Algorithm.calculate(4, r1.easeFactor, r1.repetitions, r1.intervalDays, day(2));
        assertEquals(2.5, r2.easeFactor, 0.001);
        assertEquals(6, r2.intervalDays);
        assertEquals(2, r2.repetitions);
        assertEquals(day(8), r2.nextReview);

        // Review 3 (Day 8, n=2, q=3): EF=2.36, I=14, n=3, next=Day 22
        Sm2Algorithm.Result r3 = Sm2Algorithm.calculate(3, r2.easeFactor, r2.repetitions, r2.intervalDays, day(8));
        assertEquals(2.36, r3.easeFactor, 0.001);
        assertEquals(14, r3.intervalDays);
        assertEquals(3, r3.repetitions);
        assertEquals(day(22), r3.nextReview);

        // Review 4 (Day 22, n=3, q=1 FAILED): EF=1.82, I=1, n=0, next=Day 23
        Sm2Algorithm.Result r4 = Sm2Algorithm.calculate(1, r3.easeFactor, r3.repetitions, r3.intervalDays, day(22));
        assertEquals(1.82, r4.easeFactor, 0.001);
        assertEquals(1, r4.intervalDays);
        assertEquals(0, r4.repetitions);
        assertEquals(day(23), r4.nextReview);

        // Review 5 (Day 23, n=0, q=5): EF=1.92, I=1, n=1, next=Day 24
        Sm2Algorithm.Result r5 = Sm2Algorithm.calculate(5, r4.easeFactor, r4.repetitions, r4.intervalDays, day(23));
        assertEquals(1.92, r5.easeFactor, 0.001);
        assertEquals(1, r5.intervalDays);
        assertEquals(1, r5.repetitions);
        assertEquals(day(24), r5.nextReview);

        // Review 6 (Day 24, n=1, q=5): EF=2.02, I=6, n=2, next=Day 30
        Sm2Algorithm.Result r6 = Sm2Algorithm.calculate(5, r5.easeFactor, r5.repetitions, r5.intervalDays, day(24));
        assertEquals(2.02, r6.easeFactor, 0.001);
        assertEquals(6, r6.intervalDays);
        assertEquals(2, r6.repetitions);
        assertEquals(day(30), r6.nextReview);
    }

    @Test
    public void lateReviewCountsFromActualReviewDate() {
        Sm2Algorithm.Result result = Sm2Algorithm.calculate(4, 2.4, 2, 6, day(8));
        assertEquals(2.4, result.easeFactor, 0.001);
        assertEquals(14, result.intervalDays);
        assertEquals(3, result.repetitions);
        assertEquals(day(22), result.nextReview);
    }

    @Test
    public void minimumEaseFactorFloorIs1Point3() {
        Sm2Algorithm.Result result = Sm2Algorithm.calculate(0, 1.3, 0, 1, "2024-01-01");
        assertEquals(1.3, result.easeFactor, 0.001);
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidQualityTooHighThrows() {
        Sm2Algorithm.calculate(6, 2.5, 0, 1, "2024-01-01");
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidQualityNegativeThrows() {
        Sm2Algorithm.calculate(-1, 2.5, 0, 1, "2024-01-01");
    }

    @Test
    public void qualityThreeAdvancesAndQualityTwoResets() {
        Sm2Algorithm.Result pass = Sm2Algorithm.calculate(3, 2.5, 0, 1, "2024-01-01");
        assertEquals(1, pass.repetitions);
        assertEquals(1, pass.intervalDays);

        Sm2Algorithm.Result fail = Sm2Algorithm.calculate(2, 2.5, 3, 14, "2024-01-01");
        assertEquals(0, fail.repetitions);
        assertEquals(1, fail.intervalDays);
    }

    @Test
    public void easeFactorPersistsOnFailure() {
        Sm2Algorithm.Result result = Sm2Algorithm.calculate(0, 1.8, 5, 30, "2024-01-01");
        assertTrue(result.easeFactor < 1.8);
        assertTrue(result.easeFactor >= 1.3);
        assertEquals(0, result.repetitions);
        assertEquals(1, result.intervalDays);
    }

    @Test
    public void reviewAccessRulesPreventFutureAndDoubleReviewButAllowNextDay() {
        StudyTask task = new StudyTask();
        task.setNextReview("2026-11-27");
        task.setLastReviewedDate("2026-11-26");

        // Rule 1: Future date locked
        assertFalse(task.isReviewableOn("2026-11-26"));
        // Next day unlocked (no UTC boundary lockout bug!)
        assertTrue(task.isReviewableOn("2026-11-27"));
        // Overdue also reviewable
        assertTrue(task.isReviewableOn("2026-11-30"));

        // Rule 3: Same-cycle double review blocked
        task.setLastReviewedDate("2026-11-27");
        assertFalse(task.isReviewableOn("2026-11-27"));
    }
}
