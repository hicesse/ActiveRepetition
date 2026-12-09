package com.hicesse.activerepetition.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.ai.EditableDraftCard;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure domain validation and filtering rules for F4 (AI Notes-to-Cards generation).
 */
public final class NotesGenerationPolicy {

    public static final int MIN_NOTES_CHARS = 30;
    public static final int MAX_NOTES_CHARS = 4000;
    public static final int MIN_CARD_COUNT = 3;
    public static final int MAX_CARD_COUNT = 15;
    public static final int DEFAULT_CARD_COUNT = 5;

    private NotesGenerationPolicy() {
    }

    public enum ValidationStatus {
        VALID,
        TOO_SHORT,
        TOO_LONG
    }

    public static final class NotesValidationResult {
        private final ValidationStatus status;
        private final String normalizedNotes;
        private final int charCount;

        public NotesValidationResult(
                @NonNull ValidationStatus status,
                @NonNull String normalizedNotes,
                int charCount
        ) {
            this.status = status;
            this.normalizedNotes = normalizedNotes;
            this.charCount = charCount;
        }

        @NonNull
        public ValidationStatus getStatus() {
            return status;
        }

        public boolean isValid() {
            return status == ValidationStatus.VALID;
        }

        @NonNull
        public String getNormalizedNotes() {
            return normalizedNotes;
        }

        public int getCharCount() {
            return charCount;
        }
    }

    @NonNull
    public static NotesValidationResult validateNotes(@Nullable String rawNotes) {
        String trimmed = rawNotes == null ? "" : rawNotes.trim();
        int totalChars = trimmed.length();
        if (totalChars > MAX_NOTES_CHARS) {
            return new NotesValidationResult(ValidationStatus.TOO_LONG, trimmed, totalChars);
        }
        int nonWhitespace = countNonWhitespace(trimmed);
        if (nonWhitespace < MIN_NOTES_CHARS) {
            return new NotesValidationResult(ValidationStatus.TOO_SHORT, trimmed, totalChars);
        }
        return new NotesValidationResult(ValidationStatus.VALID, trimmed, totalChars);
    }

    public static int clampCardCount(int count) {
        return Math.max(MIN_CARD_COUNT, Math.min(MAX_CARD_COUNT, count));
    }

    @NonNull
    public static List<EditableDraftCard> filterSelectedValid(
            @Nullable List<EditableDraftCard> drafts
    ) {
        List<EditableDraftCard> result = new ArrayList<>();
        if (drafts == null) {
            return result;
        }
        for (EditableDraftCard draft : drafts) {
            if (draft != null && draft.isSelected() && !draft.getTitle().trim().isEmpty()) {
                result.add(draft);
            }
        }
        return result;
    }

    private static int countNonWhitespace(@NonNull String text) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isWhitespace(text.charAt(i))) {
                count++;
            }
        }
        return count;
    }
}
