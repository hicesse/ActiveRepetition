package com.hicesse.activerepetition.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.model.StudyTask;

import java.util.Locale;

/**
 * Pure domain mapping from user-selected card difficulty to initial SM-2 Ease Factor.
 * Leaves Sm2Algorithm transition formulas unchanged while calibrating day-1 spacing ease.
 */
public final class CardDifficulty {

    public static final String EASY = "easy";
    public static final String NORMAL = "normal";
    public static final String HARD = "hard";

    public static final double EF_EASY = 2.70;
    public static final double EF_NORMAL = Sm2Algorithm.INITIAL_EASE_FACTOR;
    public static final double EF_HARD = 2.10;

    private CardDifficulty() {}

    /**
     * Normalizes nullable or arbitrary strings into canonical difficulty keys
     * using Locale.US to avoid locale-specific case-folding hazards.
     */
    @NonNull
    public static String normalize(@Nullable String raw) {
        if (raw == null) return NORMAL;
        String cleaned = raw.trim().toLowerCase(Locale.US);
        if (EASY.equals(cleaned)) return EASY;
        if (HARD.equals(cleaned)) return HARD;
        return NORMAL;
    }

    /**
     * Maps normalized difficulty to initial Ease Factor within SM-2 bounds (>= 1.30).
     */
    public static double initialEaseFactor(@Nullable String difficulty) {
        String normalized = normalize(difficulty);
        if (EASY.equals(normalized)) return EF_EASY;
        if (HARD.equals(normalized)) return EF_HARD;
        return EF_NORMAL;
    }

    /**
     * Only unreviewed cards should reset their initial Ease Factor when difficulty is edited;
     * cards with prior reviews preserve their earned SM-2 Ease Factor.
     */
    public static boolean shouldRecalculateInitialEaseFactor(@Nullable StudyTask task) {
        if (task == null) return false;
        if (task.getRepetitions() > 0) return false;
        String lastReviewed = task.getLastReviewedDate();
        return lastReviewed == null || lastReviewed.trim().isEmpty();
    }
}
