package com.hicesse.activerepetition.model;

/**
 * Firestore POJO for users/{uid}/review_log/{logId} (IMMUTABLE append-only).
 */
public class ReviewLog {
    private String id;
    private String taskId;
    private String taskTitle;
    private String subjectId;
    private String reviewedDate; // YYYY-MM-DD local date
    private long reviewedAt;     // epoch ms
    private int quality;         // 0..5
    private double easeFactor;
    private int intervalDays;
    private String nextReview;   // YYYY-MM-DD computed next date

    public ReviewLog() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }

    public String getTaskTitle() { return taskTitle; }
    public void setTaskTitle(String taskTitle) { this.taskTitle = taskTitle; }

    public String getSubjectId() { return subjectId; }
    public void setSubjectId(String subjectId) { this.subjectId = subjectId; }

    public String getReviewedDate() { return reviewedDate; }
    public void setReviewedDate(String reviewedDate) { this.reviewedDate = reviewedDate; }

    public long getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(long reviewedAt) { this.reviewedAt = reviewedAt; }

    public int getQuality() { return quality; }
    public void setQuality(int quality) { this.quality = quality; }

    public double getEaseFactor() { return easeFactor; }
    public void setEaseFactor(double easeFactor) { this.easeFactor = easeFactor; }

    public int getIntervalDays() { return intervalDays; }
    public void setIntervalDays(int intervalDays) { this.intervalDays = intervalDays; }

    public String getNextReview() { return nextReview; }
    public void setNextReview(String nextReview) { this.nextReview = nextReview; }
}
