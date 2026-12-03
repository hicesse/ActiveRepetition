package com.hicesse.activerepetition.ai;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A single local chat message between the learner and Card #00 (Archivist).
 * Stored exclusively in device-private app storage (never synced to Firestore).
 */
public class ChatMessage {
    public static final String ROLE_USER = "user";
    public static final String ROLE_ASSISTANT = "assistant";

    private final String id;
    private final String role;
    private final String text;
    private final long timestampMs;
    private final List<DraftCard> cards;

    public ChatMessage(
            @NonNull String id,
            @NonNull String role,
            @NonNull String text,
            long timestampMs,
            @NonNull List<DraftCard> cards
    ) {
        this.id = id;
        this.role = ROLE_ASSISTANT.equals(role) ? ROLE_ASSISTANT : ROLE_USER;
        this.text = text;
        this.timestampMs = timestampMs;
        this.cards = new ArrayList<>(cards);
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public String getRole() {
        return role;
    }

    public boolean isUser() {
        return ROLE_USER.equals(role);
    }

    @NonNull
    public String getText() {
        return text;
    }

    public long getTimestampMs() {
        return timestampMs;
    }

    @NonNull
    public List<DraftCard> getCards() {
        return Collections.unmodifiableList(cards);
    }

    public void markCardSaved(int index) {
        if (index >= 0 && index < cards.size()) {
            cards.get(index).setSaved(true);
        }
    }
}
