package com.hicesse.activerepetition.ui;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.R;

/**
 * Pure UI state helper for the Home hero daily progress ring, headline, CTA,
 * TalkBack description, and empty "Due today" message.
 *
 * Single source of truth:
 *   done  = cards reviewed today
 *   total = done + dueToday (still pending) + overdue (still pending)
 * The ring is full only when nothing is waiting (waiting == 0 && done > 0).
 */
public final class HomeDailyProgress {

    public enum HeroState {
        EMPTY_ZERO,
        CAUGHT_UP,
        DUE_TODAY,
        OVERDUE_ONLY,
        MIXED_WAITING
    }

    public final int done;
    public final int dueToday;
    public final int overdue;
    public final int waiting;
    public final int total;
    public final HeroState heroState;

    private HomeDailyProgress(int done, int dueToday, int overdue) {
        this.done = Math.max(0, done);
        this.dueToday = Math.max(0, dueToday);
        this.overdue = Math.max(0, overdue);
        this.waiting = this.dueToday + this.overdue;
        this.total = this.done + this.waiting;

        if (this.total == 0) {
            this.heroState = HeroState.EMPTY_ZERO;
        } else if (this.waiting == 0) {
            this.heroState = HeroState.CAUGHT_UP;
        } else if (this.overdue == 0) {
            this.heroState = HeroState.DUE_TODAY;
        } else if (this.dueToday == 0) {
            this.heroState = HeroState.OVERDUE_ONLY;
        } else {
            this.heroState = HeroState.MIXED_WAITING;
        }
    }

    public static HomeDailyProgress compute(int doneToday, int dueToday, int overdue) {
        return new HomeDailyProgress(doneToday, dueToday, overdue);
    }

    public boolean isRingVisible() {
        return total > 0;
    }

    public boolean isFull() {
        return total > 0 && waiting == 0;
    }

    public float getFraction() {
        if (total <= 0) {
            return 0f;
        }
        return Math.min(1f, done / (float) total);
    }

    public String getRatioLabel() {
        return total > 0 ? (done + "/" + total) : String.valueOf(done);
    }

    public String getRingContentDescription() {
        if (total <= 0) {
            return "No cards scheduled today";
        }
        String noun = total == 1 ? "card" : "cards";
        String base = done + " of " + total + " " + noun + " done today";
        if (overdue > 0) {
            return base + ", " + overdue + " overdue";
        }
        return base;
    }

    @NonNull
    public String getRingContentDescription(@NonNull Context context) {
        if (total <= 0) {
            return context.getString(R.string.home_ring_empty_cd);
        }
        String base = total == 1
                ? context.getString(R.string.home_ring_progress_one_cd, done)
                : context.getString(R.string.home_ring_progress_many_cd, done, total);
        if (overdue > 0) {
            return base + context.getString(R.string.home_ring_progress_overdue_suffix, overdue);
        }
        return base;
    }

    public boolean hasHeroBigNumber() {
        return waiting > 0;
    }

    public String getHeroBigNumber() {
        if (waiting <= 0) {
            return "";
        }
        return String.valueOf(waiting);
    }

    public boolean isOverdueOnly() {
        return heroState == HeroState.OVERDUE_ONLY;
    }

    public String getHeroHeadline() {
        switch (heroState) {
            case DUE_TODAY:
                return dueToday == 1 ? "card due today" : "cards due today";
            case OVERDUE_ONLY:
                return overdue == 1 ? "overdue card waiting" : "overdue cards waiting";
            case MIXED_WAITING:
                return (waiting == 1 ? "card waiting" : "cards waiting") + ", " + overdue + " overdue";
            case CAUGHT_UP:
            case EMPTY_ZERO:
            default:
                return "All caught up.";
        }
    }

    @NonNull
    public String getHeroHeadline(@NonNull Context context) {
        switch (heroState) {
            case DUE_TODAY:
                return context.getString(dueToday == 1
                        ? R.string.home_headline_due_one
                        : R.string.home_headline_due_many);
            case OVERDUE_ONLY:
                return context.getString(overdue == 1
                        ? R.string.home_headline_overdue_one
                        : R.string.home_headline_overdue_many);
            case MIXED_WAITING:
                return context.getString(waiting == 1
                        ? R.string.home_headline_mixed_one
                        : R.string.home_headline_mixed_many, overdue);
            case CAUGHT_UP:
            case EMPTY_ZERO:
            default:
                return context.getString(R.string.home_hero_caught_up);
        }
    }

    @Nullable
    public String getHeroCtaLabel() {
        switch (heroState) {
            case DUE_TODAY:
            case MIXED_WAITING:
                return "Begin review";
            case OVERDUE_ONLY:
                return "Catch up overdue";
            case CAUGHT_UP:
            case EMPTY_ZERO:
            default:
                return null;
        }
    }

    @Nullable
    public String getHeroCtaLabel(@NonNull Context context) {
        switch (heroState) {
            case DUE_TODAY:
            case MIXED_WAITING:
                return context.getString(R.string.common_begin_review);
            case OVERDUE_ONLY:
                return context.getString(R.string.home_cta_catch_up_overdue);
            case CAUGHT_UP:
            case EMPTY_ZERO:
            default:
                return null;
        }
    }

    /**
     * Quiet one-line message shown under the "DUE TODAY" heading when no cards are due today.
     */
    public String getEmptyDueTodayMessage() {
        if (overdue > 0) {
            return "Nothing due today, but " + overdue + " overdue.";
        }
        if (done > 0) {
            return "Nothing else due today.";
        }
        return "Nothing due today.";
    }

    @NonNull
    public String getEmptyDueTodayMessage(@NonNull Context context) {
        if (overdue > 0) {
            return context.getString(R.string.home_empty_due_but_overdue, overdue);
        }
        if (done > 0) {
            return context.getString(R.string.home_empty_due_else);
        }
        return context.getString(R.string.home_nothing_due_today);
    }
}
