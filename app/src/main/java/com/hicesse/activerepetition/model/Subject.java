package com.hicesse.activerepetition.model;

/**
 * Firestore POJO for users/{uid}/subjects/{subjectId}.
 */
public class Subject {
    private String id;
    private String title;
    private String description;
    private String color;
    private long createdAt;

    public Subject() {}

    public Subject(String id, String title, String description, String color, long createdAt) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.color = color;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getColor() { return color != null ? color : "#4A90E2"; }
    public void setColor(String color) { this.color = color; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    @Override
    public String toString() {
        return title != null ? title : "";
    }
}
