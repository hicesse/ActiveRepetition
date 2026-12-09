package com.hicesse.activerepetition.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.model.ReviewLog;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure JVM analytics calculator for review session summaries and long-term Statistics.
 * All date window calculations strictly use Gregorian Locale.US YYYY-MM-DD dates via DateUtils.
 */
public final class StatsCalculator {

    public static final int MASTERY_INTERVAL_DAYS = 21;
    public static final int MATURING_INTERVAL_DAYS = 6;
    public static final int FORECAST_DAYS = 7;
    public static final int HEATMAP_WEEKS = 12;
    public static final int HEATMAP_DAYS = HEATMAP_WEEKS * 7; // 84 days
    public static final int RETENTION_WINDOW_DAYS = 30;

    private StatsCalculator() {}

    public static final class SessionSummary {
        public final int cardsReviewed;
        public final int passedCount;
        public final int accuracyPercent;
        public final int[] ratingCounts;
        public final int streakDays;
        @Nullable public final String nextDueDate;
        public final int nextDueCount;

        public SessionSummary(
                int cardsReviewed,
                int passedCount,
                int accuracyPercent,
                @NonNull int[] ratingCounts,
                int streakDays,
                @Nullable String nextDueDate,
                int nextDueCount
        ) {
            this.cardsReviewed = cardsReviewed;
            this.passedCount = passedCount;
            this.accuracyPercent = accuracyPercent;
            this.ratingCounts = ratingCounts;
            this.streakDays = streakDays;
            this.nextDueDate = nextDueDate;
            this.nextDueCount = nextDueCount;
        }
    }

    public static final class HeatmapDay {
        public final String date;
        public final int count;
        public final int level;
        public final boolean isToday;
        public final boolean isFuture;

        public HeatmapDay(@NonNull String date, int count, int level, boolean isToday, boolean isFuture) {
            this.date = date;
            this.count = count;
            this.level = level;
            this.isToday = isToday;
            this.isFuture = isFuture;
        }
    }

    public static final class SubjectStageBreakdown {
        public final String subjectId;
        public final String subjectTitle;
        public final String subjectColor;
        public final int totalCards;
        public final int newCount;
        public final int learningCount;
        public final int maturingCount;
        public final int masteredCount;
        public final int masteryPercent;

        public SubjectStageBreakdown(
                @NonNull String subjectId,
                @NonNull String subjectTitle,
                @NonNull String subjectColor,
                int totalCards,
                int newCount,
                int learningCount,
                int maturingCount,
                int masteredCount,
                int masteryPercent
        ) {
            this.subjectId = subjectId;
            this.subjectTitle = subjectTitle;
            this.subjectColor = subjectColor;
            this.totalCards = totalCards;
            this.newCount = newCount;
            this.learningCount = learningCount;
            this.maturingCount = maturingCount;
            this.masteredCount = masteredCount;
            this.masteryPercent = masteryPercent;
        }
    }

    public static final class OverviewStats {
        public final int totalCards;
        public final int totalSubjects;
        public final int starredCards;
        public final int dueTodayOrOverdue;
        public final int reviews30d;
        public final int retention30dPercent;
        public final boolean hasReviews30d;
        public final int currentStreakDays;
        public final int newCount;
        public final int learningCount;
        public final int maturingCount;
        public final int masteredCount;
        public final int masteryPercent;
        public final String[] forecastDates;
        public final int[] forecastCounts;
        public final List<HeatmapDay> heatmapDays;
        public final int heatmapActiveDays;
        public final int heatmapTotalReviews;
        public final List<SubjectStageBreakdown> subjectBreakdowns;

        public OverviewStats(
                int totalCards,
                int totalSubjects,
                int starredCards,
                int dueTodayOrOverdue,
                int reviews30d,
                int retention30dPercent,
                boolean hasReviews30d,
                int currentStreakDays,
                int newCount,
                int learningCount,
                int maturingCount,
                int masteredCount,
                int masteryPercent,
                @NonNull String[] forecastDates,
                @NonNull int[] forecastCounts,
                @NonNull List<HeatmapDay> heatmapDays,
                int heatmapActiveDays,
                int heatmapTotalReviews,
                @NonNull List<SubjectStageBreakdown> subjectBreakdowns
        ) {
            this.totalCards = totalCards;
            this.totalSubjects = totalSubjects;
            this.starredCards = starredCards;
            this.dueTodayOrOverdue = dueTodayOrOverdue;
            this.reviews30d = reviews30d;
            this.retention30dPercent = retention30dPercent;
            this.hasReviews30d = hasReviews30d;
            this.currentStreakDays = currentStreakDays;
            this.newCount = newCount;
            this.learningCount = learningCount;
            this.maturingCount = maturingCount;
            this.masteredCount = masteredCount;
            this.masteryPercent = masteryPercent;
            this.forecastDates = forecastDates;
            this.forecastCounts = forecastCounts;
            this.heatmapDays = heatmapDays;
            this.heatmapActiveDays = heatmapActiveDays;
            this.heatmapTotalReviews = heatmapTotalReviews;
            this.subjectBreakdowns = subjectBreakdowns;
        }
    }

    /**
     * Returns the Monday (YYYY-MM-DD) starting the 12-week Mon-Sun heatmap ending on the current week's Sunday.
     */
    @NonNull
    public static String computeHeatmapStartDate(@NonNull String todayStr) {
        String[] currentWeek = DateUtils.weekDatesMonToSun(todayStr);
        return DateUtils.addDays(currentWeek[0], -((HEATMAP_WEEKS - 1) * 7));
    }

    public static int quantizeHeatmapIntensity(int reviewCount) {
        if (reviewCount <= 0) return 0;
        if (reviewCount <= 2) return 1;
        if (reviewCount <= 5) return 2;
        if (reviewCount <= 10) return 3;
        return 4;
    }

    @NonNull
    public static SessionSummary computeSessionSummary(
            @Nullable List<Integer> sessionRatings,
            @Nullable List<StudyTask> updatedTasks,
            @Nullable Collection<String> historicalReviewDates,
            @NonNull String todayStr
    ) {
        int[] ratingCounts = new int[6];
        int total = 0;
        int passed = 0;
        if (sessionRatings != null) {
            for (Integer qObj : sessionRatings) {
                if (qObj == null) continue;
                int q = qObj;
                if (q >= 0 && q <= 5) {
                    ratingCounts[q]++;
                    total++;
                    if (q >= 3) {
                        passed++;
                    }
                }
            }
        }
        int accuracy = total > 0 ? Math.round((passed * 100f) / total) : 0;

        Set<String> dates = new HashSet<>();
        if (historicalReviewDates != null) {
            dates.addAll(historicalReviewDates);
        }
        if (total > 0) {
            dates.add(todayStr);
        }
        int streakDays = StreakCalculator.calculateCurrentStreak(dates, todayStr);

        StreakCalculator.NextUpcoming next = StreakCalculator.findNextUpcoming(updatedTasks, todayStr);
        String nextDueDate = next != null ? next.date : null;
        int nextDueCount = next != null ? next.count : 0;

        return new SessionSummary(total, passed, accuracy, ratingCounts, streakDays, nextDueDate, nextDueCount);
    }

    @NonNull
    public static OverviewStats computeOverviewStats(
            @Nullable List<Subject> subjects,
            @Nullable List<StudyTask> tasks,
            @Nullable List<ReviewLog> recentLogs,
            @NonNull String todayStr
    ) {
        int totalSubjects = subjects != null ? subjects.size() : 0;
        int totalCards = 0;
        int starredCards = 0;
        int dueTodayOrOverdue = 0;
        int globalNew = 0;
        int globalLearning = 0;
        int globalMaturing = 0;
        int globalMastered = 0;

        String[] forecastDates = new String[FORECAST_DAYS];
        int[] forecastCounts = new int[FORECAST_DAYS];
        for (int d = 0; d < FORECAST_DAYS; d++) {
            forecastDates[d] = DateUtils.addDays(todayStr, d);
        }

        // Per-subject stage accumulators: [total, new, learning, maturing, mastered]
        Map<String, int[]> perSubject = new HashMap<>();
        if (tasks != null) {
            for (StudyTask t : tasks) {
                if (t == null) continue;
                totalCards++;
                if (t.isStarred()) {
                    starredCards++;
                }
                if (t.isReviewableOn(todayStr)) {
                    dueTodayOrOverdue++;
                    forecastCounts[0]++;
                } else {
                    String nr = t.getNextReview();
                    if (nr != null) {
                        String last = t.getLastReviewedDate();
                        boolean notDoneOnTarget = (last == null || last.compareTo(nr) < 0);
                        if (notDoneOnTarget) {
                            for (int d = 1; d < FORECAST_DAYS; d++) {
                                if (forecastDates[d].equals(nr)) {
                                    forecastCounts[d]++;
                                    break;
                                }
                            }
                        }
                    }
                }

                int stageIdx;
                if (t.getRepetitions() <= 0) {
                    globalNew++;
                    stageIdx = 1;
                } else if (t.getIntervalDays() >= MASTERY_INTERVAL_DAYS) {
                    globalMastered++;
                    stageIdx = 4;
                } else if (t.getIntervalDays() >= MATURING_INTERVAL_DAYS) {
                    globalMaturing++;
                    stageIdx = 3;
                } else {
                    globalLearning++;
                    stageIdx = 2;
                }

                String subId = t.getSubjectId();
                if (subId != null) {
                    int[] arr = perSubject.get(subId);
                    if (arr == null) {
                        arr = new int[5];
                        perSubject.put(subId, arr);
                    }
                    arr[0]++;
                    arr[stageIdx]++;
                }
            }
        }

        int globalMasteryPct = totalCards > 0 ? Math.round((globalMastered * 100f) / totalCards) : 0;

        List<SubjectStageBreakdown> breakdowns = new ArrayList<>();
        if (subjects != null) {
            for (Subject sub : subjects) {
                if (sub == null || sub.getId() == null) continue;
                int[] arr = perSubject.get(sub.getId());
                int sTotal = arr != null ? arr[0] : 0;
                int sNew = arr != null ? arr[1] : 0;
                int sLearn = arr != null ? arr[2] : 0;
                int sMature = arr != null ? arr[3] : 0;
                int sMaster = arr != null ? arr[4] : 0;
                int sPct = sTotal > 0 ? Math.round((sMaster * 100f) / sTotal) : 0;
                breakdowns.add(new SubjectStageBreakdown(
                        sub.getId(),
                        sub.getTitle() != null ? sub.getTitle() : "",
                        sub.getColor(),
                        sTotal,
                        sNew,
                        sLearn,
                        sMature,
                        sMaster,
                        sPct
                ));
            }
        }

        String start30d = DateUtils.addDays(todayStr, -(RETENTION_WINDOW_DAYS - 1));
        int reviews30d = 0;
        int passed30d = 0;
        Map<String, Integer> logCountsByDate = new HashMap<>();
        List<String> validReviewDates = new ArrayList<>();

        if (recentLogs != null) {
            for (ReviewLog log : recentLogs) {
                if (log == null) continue;
                String d = log.getReviewedDate();
                if (!DateUtils.isValidDate(d)) continue;
                validReviewDates.add(d);
                if (d.compareTo(todayStr) <= 0) {
                    Integer prev = logCountsByDate.get(d);
                    logCountsByDate.put(d, prev == null ? 1 : prev + 1);
                }
                if (d.compareTo(start30d) >= 0 && d.compareTo(todayStr) <= 0) {
                    reviews30d++;
                    if (log.getQuality() >= 3) {
                        passed30d++;
                    }
                }
            }
        }

        boolean hasReviews30d = reviews30d > 0;
        int retention30d = hasReviews30d ? Math.round((passed30d * 100f) / reviews30d) : 0;
        int streakDays = StreakCalculator.calculateCurrentStreak(validReviewDates, todayStr);

        String heatmapStart = computeHeatmapStartDate(todayStr);
        List<HeatmapDay> heatmapDays = new ArrayList<>(HEATMAP_DAYS);
        int activeDays = 0;
        int totalHeatmapReviews = 0;
        for (int i = 0; i < HEATMAP_DAYS; i++) {
            String cellDate = DateUtils.addDays(heatmapStart, i);
            boolean isFuture = cellDate.compareTo(todayStr) > 0;
            boolean isToday = cellDate.equals(todayStr);
            int count = isFuture ? 0 : (logCountsByDate.containsKey(cellDate) ? logCountsByDate.get(cellDate) : 0);
            int level = isFuture ? 0 : quantizeHeatmapIntensity(count);
            if (!isFuture && count > 0) {
                activeDays++;
                totalHeatmapReviews += count;
            }
            heatmapDays.add(new HeatmapDay(cellDate, count, level, isToday, isFuture));
        }

        return new OverviewStats(
                totalCards,
                totalSubjects,
                starredCards,
                dueTodayOrOverdue,
                reviews30d,
                retention30d,
                hasReviews30d,
                streakDays,
                globalNew,
                globalLearning,
                globalMaturing,
                globalMastered,
                globalMasteryPct,
                forecastDates,
                forecastCounts,
                Collections.unmodifiableList(heatmapDays),
                activeDays,
                totalHeatmapReviews,
                Collections.unmodifiableList(breakdowns)
        );
    }
}
