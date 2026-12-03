package com.hicesse.activerepetition.ai;

import androidx.annotation.NonNull;

/**
 * Immutable speech bubble descriptor produced by {@link ArchivistBubbleCatalog}
 * and rendered by {@code ArchivistPresenceController}.
 */
public final class ArchivistBubbleMessage {

    public enum TapAction {
        /** Playful pop-squish feedback and dismiss without hijacking navigation. */
        POP_DISMISS,
        /** Open Card #00 chat directly. */
        OPEN_CHAT,
        /** Launch Overdue review session directly. */
        OPEN_OVERDUE_REVIEW
    }

    public static final long DEFAULT_HOLD_DURATION_MS = 4_470L;

    private final ArchivistBubbleEvent event;
    private final String text;
    private final long holdDurationMs;
    private final TapAction tapAction;

    public ArchivistBubbleMessage(
            @NonNull ArchivistBubbleEvent event,
            @NonNull String text,
            long holdDurationMs,
            @NonNull TapAction tapAction
    ) {
        this.event = event;
        this.text = text;
        this.holdDurationMs = Math.max(500L, holdDurationMs);
        this.tapAction = tapAction;
    }

    @NonNull
    public ArchivistBubbleEvent getEvent() {
        return event;
    }

    @NonNull
    public String getText() {
        return text;
    }

    public long getHoldDurationMs() {
        return holdDurationMs;
    }

    @NonNull
    public TapAction getTapAction() {
        return tapAction;
    }
}
