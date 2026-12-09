package com.hicesse.activerepetition;

import com.hicesse.activerepetition.domain.CardDifficulty;
import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.Sm2Algorithm;
import com.hicesse.activerepetition.model.StudyTask;

import org.junit.Test;

import java.util.Locale;

import static org.junit.Assert.*;

/**
 * Unit tests for F1 card difficulty ease-factor policy and StudyTask attribute defaults.
 */
public class CardDifficultyTest {

    @Test
    public void normalizeHandlesNullWhitespaceCaseAndUnknown() {
        assertEquals(CardDifficulty.NORMAL, CardDifficulty.normalize(null));
        assertEquals(CardDifficulty.NORMAL, CardDifficulty.normalize(""));
        assertEquals(CardDifficulty.NORMAL, CardDifficulty.normalize("   "));
        assertEquals(CardDifficulty.NORMAL, CardDifficulty.normalize("normal"));
        assertEquals(CardDifficulty.NORMAL, CardDifficulty.normalize("NORMAL"));
        assertEquals(CardDifficulty.NORMAL, CardDifficulty.normalize("unknown"));

        assertEquals(CardDifficulty.EASY, CardDifficulty.normalize("easy"));
        assertEquals(CardDifficulty.EASY, CardDifficulty.normalize(" Easy "));
        assertEquals(CardDifficulty.EASY, CardDifficulty.normalize("EASY"));

        assertEquals(CardDifficulty.HARD, CardDifficulty.normalize("hard"));
        assertEquals(CardDifficulty.HARD, CardDifficulty.normalize(" HARD "));
    }

    @Test
    public void normalizeIsSafeUnderTurkishLocale() {
        Locale saved = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertEquals(CardDifficulty.EASY, CardDifficulty.normalize("EASY"));
            assertEquals(CardDifficulty.HARD, CardDifficulty.normalize("HARD"));
            assertEquals(CardDifficulty.NORMAL, CardDifficulty.normalize("NORMAL"));
            assertEquals(2.70, CardDifficulty.initialEaseFactor("EASY"), 0.0001);
            assertEquals(2.10, CardDifficulty.initialEaseFactor("HARD"), 0.0001);
        } finally {
            Locale.setDefault(saved);
        }
    }

    @Test
    public void initialEaseFactorMapsExpectedValuesAndFallbacks() {
        assertEquals(2.70, CardDifficulty.initialEaseFactor("easy"), 0.0001);
        assertEquals(2.50, CardDifficulty.initialEaseFactor("normal"), 0.0001);
        assertEquals(2.10, CardDifficulty.initialEaseFactor("hard"), 0.0001);
        assertEquals(2.50, CardDifficulty.initialEaseFactor(null), 0.0001);
        assertEquals(2.50, CardDifficulty.initialEaseFactor("invalid"), 0.0001);
    }

    @Test
    public void initialEaseFactorsStayWithinSm2BoundsAndProduceExpectedIntervals() {
        String[] levels = { CardDifficulty.EASY, CardDifficulty.NORMAL, CardDifficulty.HARD };
        int[] expectedThirdIntervals = { 16, 15, 13 }; // round(6 * 2.70)=16, round(6 * 2.50)=15, round(6 * 2.10)=13

        for (int i = 0; i < levels.length; i++) {
            double initEf = CardDifficulty.initialEaseFactor(levels[i]);
            assertTrue(initEf >= Sm2Algorithm.MIN_EASE_FACTOR);

            // Verify all ratings 0..5 work cleanly from initial EF
            for (int q = 0; q <= 5; q++) {
                Sm2Algorithm.Result res = Sm2Algorithm.calculate(q, initEf, 0, 1, "2026-12-01");
                assertTrue(res.easeFactor >= Sm2Algorithm.MIN_EASE_FACTOR);
                assertTrue(res.intervalDays >= 1);
            }

            // Three consecutive Good (q=4) reviews (EF stays unchanged at q=4)
            Sm2Algorithm.Result r1 = Sm2Algorithm.calculate(4, initEf, 0, 1, "2026-12-01");
            assertEquals(1, r1.intervalDays);
            Sm2Algorithm.Result r2 = Sm2Algorithm.calculate(4, r1.easeFactor, r1.repetitions, r1.intervalDays,
                    DateUtils.addDays("2026-12-01", r1.intervalDays));
            assertEquals(6, r2.intervalDays);
            Sm2Algorithm.Result r3 = Sm2Algorithm.calculate(4, r2.easeFactor, r2.repetitions, r2.intervalDays,
                    DateUtils.addDays("2026-12-02", r2.intervalDays));
            assertEquals(expectedThirdIntervals[i], r3.intervalDays);
        }
    }

    @Test
    public void shouldRecalculateInitialEaseFactorRespectsReviewHistory() {
        assertFalse(CardDifficulty.shouldRecalculateInitialEaseFactor(null));

        StudyTask fresh = new StudyTask();
        assertTrue(CardDifficulty.shouldRecalculateInitialEaseFactor(fresh));

        fresh.setLastReviewedDate("");
        assertTrue(CardDifficulty.shouldRecalculateInitialEaseFactor(fresh));

        // Previously reviewed and passed
        StudyTask reviewed = new StudyTask();
        reviewed.setRepetitions(2);
        reviewed.setLastReviewedDate("2026-12-01");
        assertFalse(CardDifficulty.shouldRecalculateInitialEaseFactor(reviewed));

        // Previously reviewed, later failed (repetitions reset to 0, but lastReviewedDate present)
        StudyTask failedAfterReview = new StudyTask();
        failedAfterReview.setRepetitions(0);
        failedAfterReview.setLastReviewedDate("2026-12-02");
        assertFalse(CardDifficulty.shouldRecalculateInitialEaseFactor(failedAfterReview));

        // Repetitions > 0 even without date string
        StudyTask repsOnly = new StudyTask();
        repsOnly.setRepetitions(1);
        assertFalse(CardDifficulty.shouldRecalculateInitialEaseFactor(repsOnly));
    }

    @Test
    public void studyTaskDefaultsRemainBackwardCompatible() {
        StudyTask legacySimulated = new StudyTask();
        assertEquals(CardDifficulty.NORMAL, legacySimulated.getDifficulty());
        assertEquals(Boolean.FALSE, legacySimulated.getStarred());
        assertFalse(legacySimulated.isStarred());
        assertEquals(Sm2Algorithm.INITIAL_EASE_FACTOR, legacySimulated.getEaseFactor(), 0.0001);

        legacySimulated.setDifficulty(null);
        assertEquals(CardDifficulty.NORMAL, legacySimulated.getDifficulty());
        legacySimulated.setDifficulty("HARD");
        assertEquals(CardDifficulty.HARD, legacySimulated.getDifficulty());

        legacySimulated.setStarred(null);
        assertFalse(legacySimulated.isStarred());
        assertEquals(Boolean.FALSE, legacySimulated.getStarred());
        legacySimulated.setStarred(Boolean.TRUE);
        assertTrue(legacySimulated.isStarred());
        assertEquals(Boolean.TRUE, legacySimulated.getStarred());
    }
}
