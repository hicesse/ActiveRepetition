package com.hicesse.activerepetition.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.model.StudyTask;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure JVM filter and search engine for subject card lists.
 */
public final class CardFilterEngine {

    public enum FilterMode {
        ALL,
        DUE,
        OVERDUE,
        NEW,
        STARRED
    }

    private CardFilterEngine() {}

    @NonNull
    public static List<StudyTask> filter(
            @Nullable List<StudyTask> tasks,
            @Nullable FilterMode mode,
            @Nullable String query,
            @NonNull String todayStr
    ) {
        List<StudyTask> result = new ArrayList<>();
        if (tasks == null || tasks.isEmpty()) {
            return result;
        }
        FilterMode effectiveMode = mode != null ? mode : FilterMode.ALL;
        for (StudyTask task : tasks) {
            if (task == null) continue;
            if (matchesFilter(task, effectiveMode, todayStr) && matchesQuery(task, query)) {
                result.add(task);
            }
        }
        return result;
    }

    public static boolean matchesFilter(
            @Nullable StudyTask task,
            @Nullable FilterMode mode,
            @NonNull String todayStr
    ) {
        if (task == null) return false;
        FilterMode effectiveMode = mode != null ? mode : FilterMode.ALL;
        switch (effectiveMode) {
            case DUE:
                return todayStr.equals(task.getNextReview()) && task.isReviewableOn(todayStr);
            case OVERDUE:
                String next = task.getNextReview();
                return next != null && next.compareTo(todayStr) < 0 && task.isReviewableOn(todayStr);
            case NEW:
                String last = task.getLastReviewedDate();
                return task.getRepetitions() <= 0 && (last == null || last.trim().isEmpty());
            case STARRED:
                return task.isStarred();
            case ALL:
            default:
                return true;
        }
    }

    public static boolean matchesQuery(@Nullable StudyTask task, @Nullable String query) {
        if (task == null) return false;
        if (query == null) return true;
        String trimmed = query.trim();
        if (trimmed.isEmpty()) return true;

        String needle = trimmed.toLowerCase(Locale.US);
        String title = task.getTitle();
        if (title != null && title.toLowerCase(Locale.US).contains(needle)) {
            return true;
        }
        String notes = task.getNotes();
        return notes != null && notes.toLowerCase(Locale.US).contains(needle);
    }

    @NonNull
    public static Map<FilterMode, Integer> countByFilter(
            @Nullable List<StudyTask> tasks,
            @NonNull String todayStr
    ) {
        EnumMap<FilterMode, Integer> counts = new EnumMap<>(FilterMode.class);
        for (FilterMode mode : FilterMode.values()) {
            counts.put(mode, 0);
        }
        if (tasks == null || tasks.isEmpty()) {
            return counts;
        }
        for (StudyTask task : tasks) {
            if (task == null) continue;
            for (FilterMode mode : FilterMode.values()) {
                if (matchesFilter(task, mode, todayStr)) {
                    counts.put(mode, counts.get(mode) + 1);
                }
            }
        }
        return counts;
    }
}
