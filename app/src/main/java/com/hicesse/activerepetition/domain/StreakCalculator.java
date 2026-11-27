package com.hicesse.activerepetition.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.model.StudyTask;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure study streak & upcoming schedule helpers (no Android framework dependencies).
 */
public final class StreakCalculator {

    public static final class NextUpcoming {
        public final String date;
        public final int count;

        public NextUpcoming(String date, int count) {
            this.date = date;
            this.count = count;
        }
    }

    private StreakCalculator() {}

    /**
     * Counts consecutive days with at least one completed review.
     * Keeps the active streak alive if the user reviewed yesterday and hasn't reviewed yet today.
     */
    public static int calculateCurrentStreak(
            @Nullable Collection<String> reviewedDates,
            @NonNull String todayStr
    ) {
        if (reviewedDates == null || reviewedDates.isEmpty() || !DateUtils.isValidDate(todayStr)) {
            return 0;
        }

        Set<String> validDates = new HashSet<>();
        for (String d : reviewedDates) {
            if (DateUtils.isValidDate(d)) {
                validDates.add(d);
            }
        }

        String cursor;
        if (validDates.contains(todayStr)) {
            cursor = todayStr;
        } else {
            String yesterday = DateUtils.addDays(todayStr, -1);
            if (validDates.contains(yesterday)) {
                cursor = yesterday;
            } else {
                return 0;
            }
        }

        int streak = 0;
        while (validDates.contains(cursor)) {
            streak++;
            cursor = DateUtils.addDays(cursor, -1);
        }
        return streak;
    }

    /**
     * Finds the earliest future date (> todayStr) that has scheduled tasks, plus how many tasks are due then.
     */
    @Nullable
    public static NextUpcoming findNextUpcoming(
            @Nullable List<StudyTask> tasks,
            @NonNull String todayStr
    ) {
        if (tasks == null || tasks.isEmpty() || !DateUtils.isValidDate(todayStr)) {
            return null;
        }

        String earliest = null;
        int count = 0;

        for (StudyTask t : tasks) {
            String nr = t.getNextReview();
            if (!DateUtils.isValidDate(nr) || nr.compareTo(todayStr) <= 0) {
                continue;
            }
            if (earliest == null || nr.compareTo(earliest) < 0) {
                earliest = nr;
                count = 1;
            } else if (nr.equals(earliest)) {
                count++;
            }
        }

        return earliest != null ? new NextUpcoming(earliest, count) : null;
    }
}
