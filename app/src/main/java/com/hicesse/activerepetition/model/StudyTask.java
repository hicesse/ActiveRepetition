package com.hicesse.activerepetition.model;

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

    public boolean isReviewableOn(String todayStr) {
        if (nextReview == null || todayStr == null) return false;
        // Rule 1: no future reviews
        if (nextReview.compareTo(todayStr) > 0) return false;
        // Rule 3: one review per scheduled cycle (local calendar date comparison)
        if (lastReviewedDate != null && lastReviewedDate.compareTo(nextReview) >= 0) return false;
        return true;
    }
}
