package com.hicesse.activerepetition.model;

import androidx.annotation.Nullable;

import com.google.firebase.firestore.Exclude;
import com.hicesse.activerepetition.domain.CardDifficulty;
import com.hicesse.activerepetition.domain.Sm2Algorithm;

/**
 * Firestore POJO for users/{uid}/tasks/{taskId}.
 * Embeds the 1:1 SM-2 scheduled review state directly on the task document.
 */
public class StudyTask {
    private String id;
    private String subjectId;
    private String title;
    private String notes;
    private String nextReview;       // YYYY-MM-DD local date
    private double easeFactor = Sm2Algorithm.INITIAL_EASE_FACTOR;
    private int intervalDays = Sm2Algorithm.INITIAL_INTERVAL_DAYS;
    private int repetitions = Sm2Algorithm.INITIAL_REPETITIONS;
    private String lastReviewedDate; // YYYY-MM-DD local date (prevents double-review per cycle)
    private long createdAt;
    private String difficulty = CardDifficulty.NORMAL;
    private Boolean starred = Boolean.FALSE;

    public StudyTask() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getSubjectId() { return subjectId; }
    public void setSubjectId(String subjectId) { this.subjectId = subjectId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public String getNextReview() { return nextReview; }
    public void setNextReview(String nextReview) { this.nextReview = nextReview; }

    public double getEaseFactor() { return easeFactor; }
    public void setEaseFactor(double easeFactor) { this.easeFactor = easeFactor; }

    public int getIntervalDays() { return intervalDays; }
    public void setIntervalDays(int intervalDays) { this.intervalDays = intervalDays; }

    public int getRepetitions() { return repetitions; }
    public void setRepetitions(int repetitions) { this.repetitions = repetitions; }

    public String getLastReviewedDate() { return lastReviewedDate; }
    public void setLastReviewedDate(String lastReviewedDate) { this.lastReviewedDate = lastReviewedDate; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public String getDifficulty() { return CardDifficulty.normalize(difficulty); }
    public void setDifficulty(@Nullable String difficulty) {
        this.difficulty = CardDifficulty.normalize(difficulty);
    }

    public Boolean getStarred() { return Boolean.TRUE.equals(starred); }
    public void setStarred(@Nullable Boolean starred) {
        this.starred = Boolean.TRUE.equals(starred);
    }

    @Exclude
    public boolean isStarred() { return Boolean.TRUE.equals(starred); }

    /** Creates an immutable snapshot clone of all persisted card fields (used for Undo). */
    public StudyTask copy() {
        StudyTask clone = new StudyTask();
        clone.id = this.id;
        clone.subjectId = this.subjectId;
        clone.title = this.title;
        clone.notes = this.notes;
        clone.nextReview = this.nextReview;
        clone.easeFactor = this.easeFactor;
        clone.intervalDays = this.intervalDays;
        clone.repetitions = this.repetitions;
        clone.lastReviewedDate = this.lastReviewedDate;
        clone.createdAt = this.createdAt;
        clone.difficulty = CardDifficulty.normalize(this.difficulty);
        clone.starred = Boolean.TRUE.equals(this.starred);
        return clone;
    }

    public boolean isReviewableOn(String todayStr) {
        if (nextReview == null || todayStr == null) return false;
        // Rule 1: no future reviews
        if (nextReview.compareTo(todayStr) > 0) return false;
        // Rule 3: one review per scheduled cycle (local calendar date comparison)
        if (lastReviewedDate != null && lastReviewedDate.compareTo(nextReview) >= 0) return false;
        return true;
    }
}
