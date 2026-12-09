package com.hicesse.activerepetition.ai;

import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.domain.DateUtils;
import com.hicesse.activerepetition.domain.StreakCalculator;
import com.hicesse.activerepetition.model.StudyTask;
import com.hicesse.activerepetition.model.Subject;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Compact study snapshot passed to Card #00 (~150-250 tokens) so replies stay grounded
 * in the learner's real subjects and due queue without bloating Gemini Free Tier input tokens.
 */
public final class StudyContextSnapshot {
    public static final String EXTRA_SCREEN = "card00_screen";
    public static final String EXTRA_ACTIVE_SUBJECT_ID = "card00_active_subject_id";
    public static final String EXTRA_ACTIVE_SUBJECT_TITLE = "card00_active_subject_title";
    public static final String EXTRA_SUBJECTS = "card00_subjects";
    public static final String EXTRA_DUE_TODAY = "card00_due_today";
    public static final String EXTRA_OVERDUE = "card00_overdue";
    public static final String EXTRA_TOTAL_CARDS = "card00_total_cards";
    public static final String EXTRA_STREAK_DAYS = "card00_streak_days";
    public static final String EXTRA_SAMPLE_DUE_TITLES = "card00_sample_due_titles";

    private final String screen;
    @Nullable
    private final String activeSubjectId;
    @Nullable
    private final String activeSubjectTitle;
    private final List<String> subjects;
    private final int dueTodayCount;
    private final int overdueCount;
    private final int totalCards;
    private final int streakDays;
    private final List<String> sampleDueTitles;

    public StudyContextSnapshot(
            @NonNull String screen,
            @Nullable String activeSubjectId,
            @Nullable String activeSubjectTitle,
            @NonNull List<String> subjects,
            int dueTodayCount,
            int overdueCount,
            int totalCards,
            int streakDays,
            @NonNull List<String> sampleDueTitles
    ) {
        this.screen = screen;
        this.activeSubjectId = activeSubjectId;
        this.activeSubjectTitle = activeSubjectTitle;
        this.subjects = new ArrayList<>(subjects);
        this.dueTodayCount = Math.max(0, dueTodayCount);
        this.overdueCount = Math.max(0, overdueCount);
        this.totalCards = Math.max(0, totalCards);
        this.streakDays = Math.max(0, streakDays);
        this.sampleDueTitles = new ArrayList<>(sampleDueTitles);
    }

    @NonNull
    public String getScreen() {
        return screen;
    }

    @Nullable
    public String getActiveSubjectId() {
        return activeSubjectId;
    }

    @Nullable
    public String getActiveSubjectTitle() {
        return activeSubjectTitle;
    }

    @NonNull
    public List<String> getSubjects() {
        return Collections.unmodifiableList(subjects);
    }

    public int getDueTodayCount() {
        return dueTodayCount;
    }

    public int getOverdueCount() {
        return overdueCount;
    }

    public int getTotalCards() {
        return totalCards;
    }

    public int getStreakDays() {
        return streakDays;
    }

    @NonNull
    public List<String> getSampleDueTitles() {
        return Collections.unmodifiableList(sampleDueTitles);
    }

    public void writeToIntent(@NonNull Intent intent) {
        intent.putExtra(EXTRA_SCREEN, screen);
        if (activeSubjectId != null) intent.putExtra(EXTRA_ACTIVE_SUBJECT_ID, activeSubjectId);
        if (activeSubjectTitle != null) intent.putExtra(EXTRA_ACTIVE_SUBJECT_TITLE, activeSubjectTitle);
        intent.putStringArrayListExtra(EXTRA_SUBJECTS, new ArrayList<>(subjects));
        intent.putExtra(EXTRA_DUE_TODAY, dueTodayCount);
        intent.putExtra(EXTRA_OVERDUE, overdueCount);
        intent.putExtra(EXTRA_TOTAL_CARDS, totalCards);
        intent.putExtra(EXTRA_STREAK_DAYS, streakDays);
        intent.putStringArrayListExtra(EXTRA_SAMPLE_DUE_TITLES, new ArrayList<>(sampleDueTitles));
    }

    @NonNull
    public static StudyContextSnapshot fromAppData(
            @NonNull String screen,
            @Nullable String activeSubjectId,
            @Nullable String activeSubjectTitle,
            @Nullable List<Subject> subjects,
            @Nullable List<StudyTask> tasks,
            @Nullable List<String> reviewDates
    ) {
        String todayStr = DateUtils.todayStr();
        List<String> subjectNames = new ArrayList<>();
        if (subjects != null) {
            for (Subject s : subjects) {
                if (s != null && s.getTitle() != null && !s.getTitle().trim().isEmpty()) {
                    subjectNames.add(s.getTitle().trim());
                }
            }
        }

        int dueToday = 0;
        int overdue = 0;
        int totalCards = tasks != null ? tasks.size() : 0;
        List<String> sampleDue = new ArrayList<>();
        if (tasks != null) {
            for (StudyTask t : tasks) {
                if (t == null) continue;
                if (t.isReviewableOn(todayStr)) {
                    dueToday++;
                    if (t.getNextReview() != null && t.getNextReview().compareTo(todayStr) < 0) {
                        overdue++;
                    }
                    if (sampleDue.size() < 5 && t.getTitle() != null && !t.getTitle().trim().isEmpty()) {
                        sampleDue.add(t.getTitle().trim());
                    }
                }
            }
        }

        int streak = reviewDates != null
                ? StreakCalculator.calculateCurrentStreak(reviewDates, todayStr)
                : 0;
        return new StudyContextSnapshot(
                screen,
                activeSubjectId,
                activeSubjectTitle,
                subjectNames,
                dueToday,
                overdue,
                totalCards,
                streak,
                sampleDue
        );
    }

    @NonNull
    public static StudyContextSnapshot fromIntent(@Nullable Intent intent) {
        if (intent == null) {
            return new StudyContextSnapshot("home", null, null,
                    Collections.emptyList(), 0, 0, 0, 0, Collections.emptyList());
        }
        String screen = intent.getStringExtra(EXTRA_SCREEN);
        String activeId = intent.getStringExtra(EXTRA_ACTIVE_SUBJECT_ID);
        String activeTitle = intent.getStringExtra(EXTRA_ACTIVE_SUBJECT_TITLE);
        ArrayList<String> subjects = intent.getStringArrayListExtra(EXTRA_SUBJECTS);
        ArrayList<String> samples = intent.getStringArrayListExtra(EXTRA_SAMPLE_DUE_TITLES);
        return new StudyContextSnapshot(
                screen != null ? screen : "home",
                activeId,
                activeTitle,
                subjects != null ? subjects : Collections.emptyList(),
                intent.getIntExtra(EXTRA_DUE_TODAY, 0),
                intent.getIntExtra(EXTRA_OVERDUE, 0),
                intent.getIntExtra(EXTRA_TOTAL_CARDS, 0),
                intent.getIntExtra(EXTRA_STREAK_DAYS, 0),
                samples != null ? samples : Collections.emptyList()
        );
    }

    @NonNull
    private static String clip(@NonNull String text, int maxChars) {
        String trimmed = text.trim();
        return trimmed.length() <= maxChars ? trimmed : trimmed.substring(0, maxChars);
    }

    @NonNull
    public JSONObject toJson() {
        JSONObject obj = new JSONObject();
        try {
            obj.put("screen", screen);
            if (activeSubjectTitle != null && !activeSubjectTitle.trim().isEmpty()) {
                obj.put("activeSubject", clip(activeSubjectTitle, 120));
            }
            JSONArray subArr = new JSONArray();
            int subLimit = Math.min(subjects.size(), 20);
            for (int i = 0; i < subLimit; i++) {
                String s = subjects.get(i);
                if (s != null && !s.trim().isEmpty()) {
                    subArr.put(clip(s, 120));
                }
            }
            obj.put("subjects", subArr);
            obj.put("dueTodayCount", dueTodayCount);
            obj.put("overdueCount", overdueCount);
            obj.put("totalCards", totalCards);
            obj.put("streakDays", streakDays);

            JSONArray dueArr = new JSONArray();
            int dueLimit = Math.min(sampleDueTitles.size(), 5);
            for (int i = 0; i < dueLimit; i++) {
                String t = sampleDueTitles.get(i);
                if (t != null && !t.trim().isEmpty()) {
                    dueArr.put(clip(t, 120));
                }
            }
            obj.put("sampleDueTitles", dueArr);
        } catch (JSONException ignored) {
            // Best-effort snapshot
        }
        return obj;
    }
}
