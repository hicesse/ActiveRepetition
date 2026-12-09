package com.hicesse.activerepetition.ai;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Editable, checkable flashcard draft reviewed by the learner before batch-saving to Firestore.
 */
public final class EditableDraftCard {
    private String title;
    private String notes;
    private final String suggestedSubject;
    private boolean selected;

    public EditableDraftCard(
            @NonNull String title,
            @NonNull String notes,
            @NonNull String suggestedSubject,
            boolean selected
    ) {
        this.title = title;
        this.notes = notes;
        this.suggestedSubject = suggestedSubject;
        this.selected = selected;
    }

    @NonNull
    public static List<EditableDraftCard> fromDraftCards(@NonNull List<DraftCard> drafts) {
        List<EditableDraftCard> result = new ArrayList<>(drafts.size());
        for (DraftCard draft : drafts) {
            if (draft == null) continue;
            result.add(new EditableDraftCard(
                    draft.getTitle(),
                    draft.getNotes(),
                    draft.getSuggestedSubject(),
                    true
            ));
        }
        return result;
    }

    @NonNull
    public String getTitle() {
        return title;
    }

    public void setTitle(@NonNull String title) {
        this.title = title;
    }

    @NonNull
    public String getNotes() {
        return notes;
    }

    public void setNotes(@NonNull String notes) {
        this.notes = notes;
    }

    @NonNull
    public String getSuggestedSubject() {
        return suggestedSubject;
    }

    public boolean isSelected() {
        return selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }
}
