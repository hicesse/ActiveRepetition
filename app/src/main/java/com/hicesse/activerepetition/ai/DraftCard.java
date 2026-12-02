package com.hicesse.activerepetition.ai;

import androidx.annotation.NonNull;

/**
 * A single flashcard draft suggested by Card #00 (Archivist) for 1-tap saving to Firestore.
 */
public class DraftCard {
    private final String title;
    private final String notes;
    private final String suggestedSubject;
    private boolean saved;

    public DraftCard(
            @NonNull String title,
            @NonNull String notes,
            @NonNull String suggestedSubject,
            boolean saved
    ) {
        this.title = title;
        this.notes = notes;
        this.suggestedSubject = suggestedSubject;
        this.saved = saved;
    }

    @NonNull
    public String getTitle() {
        return title;
    }

    @NonNull
    public String getNotes() {
        return notes;
    }

    @NonNull
    public String getSuggestedSubject() {
        return suggestedSubject;
    }

    public boolean isSaved() {
        return saved;
    }

    public void setSaved(boolean saved) {
        this.saved = saved;
    }
}
