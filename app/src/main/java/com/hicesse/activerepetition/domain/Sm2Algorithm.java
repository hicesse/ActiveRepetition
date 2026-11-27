package com.hicesse.activerepetition.domain;

/**
 * Pure SM-2 Spaced Repetition Algorithm (Java port of web lib/sm2.js).
 *
 * Rules:
 * - Quality must be an integer 0..5.
 * - EF starts at 2.5 on task creation, updates every review, floors at 1.3.
 * - Correct recall (q >= 3):
 *     n == 0 -> I = 1, n = 1
 *     n == 1 -> I = 6, n = 2
 *     n >= 2 -> I = round(intervalDays * newEF), n = repetitions + 1
 * - Failed recall (q < 3):
 *     I = 1, n = 0, EF keeps its degraded value (never resets to 2.5).
 * - nextReview is computed from the actual reviewDate (late reviews have no penalty).
 */
public final class Sm2Algorithm {

    public static final double INITIAL_EASE_FACTOR = 2.5;
    public static final double MIN_EASE_FACTOR = 1.3;
    public static final int INITIAL_INTERVAL_DAYS = 1;
    public static final int INITIAL_REPETITIONS = 0;

    private Sm2Algorithm() {}

    public static final class Result {
        public final double easeFactor;
        public final int intervalDays;
        public final int repetitions;
        public final String nextReview;

        public Result(double easeFactor, int intervalDays, int repetitions, String nextReview) {
            this.easeFactor = easeFactor;
            this.intervalDays = intervalDays;
            this.repetitions = repetitions;
            this.nextReview = nextReview;
        }
    }

    public static Result calculate(
            int quality,
            double easeFactor,
            int repetitions,
            int intervalDays,
            String reviewDate
    ) {
        if (quality < 0 || quality > 5) {
            throw new IllegalArgumentException("Invalid quality: " + quality + ". Must be integer 0-5.");
        }
        if (!DateUtils.isValidDate(reviewDate)) {
            throw new IllegalArgumentException("Invalid reviewDate: " + reviewDate + ". Expected YYYY-MM-DD.");
        }

        // STEP 1: Update EF
        int diff = 5 - quality;
        double newEf = easeFactor + (0.1 - diff * (0.08 + diff * 0.02));
        if (newEf < MIN_EASE_FACTOR) {
            newEf = MIN_EASE_FACTOR;
        }

        // STEP 2: Calculate new interval and repetitions
        int newInterval;
        int newRepetitions;

        if (quality >= 3) {
            if (repetitions == 0) {
                newInterval = 1;
                newRepetitions = 1;
            } else if (repetitions == 1) {
                newInterval = 6;
                newRepetitions = 2;
            } else {
                newInterval = (int) Math.round(intervalDays * newEf);
                newRepetitions = repetitions + 1;
            }
        } else {
            newInterval = 1;
            newRepetitions = 0;
        }

        // STEP 3: Compute next review date from actual review date
        String nextReview = DateUtils.addDays(reviewDate, newInterval);
        double roundedEf = Math.round(newEf * 100.0) / 100.0;

        return new Result(roundedEf, newInterval, newRepetitions, nextReview);
    }

    public static String qualityLabel(int quality) {
        switch (quality) {
            case 0: return "Blank";
            case 1: return "Wrong";
            case 2: return "Familiar";
            case 3: return "Hard";
            case 4: return "Good";
            case 5: return "Perfect";
            default: return "Rated";
        }
    }
}
