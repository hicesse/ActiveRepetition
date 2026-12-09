package com.hicesse.activerepetition.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.model.StudyTask;

import java.util.Collection;
import java.util.List;

/**
 * Pure widget summary calculator (zero Android framework or Firestore calls).
 * Derives due/overdue counts, earliest due card preview, and active streak from synced in-memory data.
 */
public final class WidgetDueSummary {

    public static final int MAX_TOP_TITLE_LENGTH = 80;

    public static final class Summary {
        public final int dueTodayCount;
        public final int overdueCount;
        public final int streakDays;
        @NonNull
        public final String topCardTitle;
        @NonNull
        public final String snapshotDate;

        public Summary(
                int dueTodayCount,
                int overdueCount,
                int streakDays,
                @NonNull String topCardTitle,
                @NonNull String snapshotDate
        ) {
            this.dueTodayCount = Math.max(0, dueTodayCount);
            this.overdueCount = Math.max(0, overdueCount);
            this.streakDays = Math.max(0, streakDays);
            this.topCardTitle = topCardTitle;
            this.snapshotDate = snapshotDate;
        }
    }

    private WidgetDueSummary() {}

    @NonNull
    public static Summary compute(
            @Nullable List<StudyTask> tasks,
            @Nullable Collection<String> reviewedDates,
            @NonNull String todayStr
    ) {
        if (!DateUtils.isValidDate(todayStr)) {
            return new Summary(0, 0, 0, "", "");
        }

        int dueTodayCount = 0;
        int overdueCount = 0;
        StudyTask earliestDueWithTitle = null;
        String earliestCleanTitle = "";

        if (tasks != null) {
            for (StudyTask task : tasks) {
                if (task == null || !task.isReviewableOn(todayStr)) {
                    continue;
                }
                dueTodayCount++;
                String nextReview = task.getNextReview();
                if (nextReview != null && nextReview.compareTo(todayStr) < 0) {
                    overdueCount++;
                }

                String cleanTitle = normalizeTitle(task.getTitle());
                if (!cleanTitle.isEmpty()) {
                    if (earliestDueWithTitle == null
                            || isEarlier(task, earliestDueWithTitle)) {
                        earliestDueWithTitle = task;
                        earliestCleanTitle = cleanTitle;
                    }
                }
            }
        }

        int streak = StreakCalculator.calculateCurrentStreak(reviewedDates, todayStr);
        String truncatedTitle = truncateTitle(earliestCleanTitle);
        return new Summary(dueTodayCount, overdueCount, streak, truncatedTitle, todayStr);
    }

    public static boolean isSnapshotStale(
            @Nullable String snapshotDate,
            @NonNull String todayStr
    ) {
        if (!DateUtils.isValidDate(todayStr) || !DateUtils.isValidDate(snapshotDate)) {
            return true;
        }
        return !todayStr.equals(snapshotDate);
    }

    private static boolean isEarlier(@NonNull StudyTask candidate, @NonNull StudyTask current) {
        String candDate = candidate.getNextReview() != null ? candidate.getNextReview() : "";
        String currDate = current.getNextReview() != null ? current.getNextReview() : "";
        int dateCmp = candDate.compareTo(currDate);
        if (dateCmp != 0) {
            return dateCmp < 0;
        }
        return Long.compare(candidate.getCreatedAt(), current.getCreatedAt()) < 0;
    }

    @NonNull
    static String normalizeTitle(@Nullable String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().replaceAll("\\s+", " ");
    }

    @NonNull
    static String truncateTitle(@NonNull String cleanTitle) {
        if (cleanTitle.length() <= MAX_TOP_TITLE_LENGTH) {
            return cleanTitle;
        }
        return cleanTitle.substring(0, MAX_TOP_TITLE_LENGTH - 1) + "\u2026";
    }
}
