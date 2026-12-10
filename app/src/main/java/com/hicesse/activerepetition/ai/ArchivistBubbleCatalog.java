package com.hicesse.activerepetition.ai;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Pure JVM catalog of Card #00 speech-bubble message variants per {@link ArchivistBubbleEvent}.
 * Remembers the last variant index per event so users never get the exact same line twice in a row.
 *
 * To add a new trigger later (e.g., IDLE_NUDGE):
 * 1. Add the enum constant to {@link ArchivistBubbleEvent}.
 * 2. Add a variant list and case inside {@link #buildMessage(ArchivistBubbleEvent, Payload)}.
 * 3. Call {@code presenceController.trigger(ArchivistBubbleEvent.YOUR_EVENT, payload)}.
 */
public final class ArchivistBubbleCatalog {

    public static final class Payload {
        private final int overdueCount;

        private Payload(int overdueCount) {
            this.overdueCount = Math.max(0, overdueCount);
        }

        @NonNull
        public static Payload forOverdue(int overdueCount) {
            return new Payload(overdueCount);
        }

        public int getOverdueCount() {
            return overdueCount;
        }
    }

    private static final String[] OVERDUE_SINGULAR = new String[] {
            "1 overdue card waiting on your desk.",
            "1 card slipped past due — let's clear it.",
            "Card #00 here. 1 overdue card needs a quick look.",
            "1 overdue card ready whenever you are.",
            "1 overdue card still filed in your queue."
    };

    private static final String[] OVERDUE_PLURAL = new String[] {
            "%d overdue cards waiting on your desk.",
            "%d cards slipped past due — let's clear them.",
            "Card #00 here. %d overdue cards need a quick look.",
            "%d overdue cards ready whenever you are.",
            "%d overdue cards still filed in your queue."
    };

    private final Random random;
    private final Map<ArchivistBubbleEvent, Integer> lastIndexByEvent =
            new EnumMap<>(ArchivistBubbleEvent.class);

    public ArchivistBubbleCatalog() {
        this(new Random());
    }

    public ArchivistBubbleCatalog(@NonNull Random random) {
        this.random = random;
    }

    @Nullable
    public ArchivistBubbleMessage buildMessage(
            @NonNull ArchivistBubbleEvent event,
            @Nullable Payload payload
    ) {
        return buildMessage(event, payload, OVERDUE_SINGULAR, OVERDUE_PLURAL);
    }

    @Nullable
    public ArchivistBubbleMessage buildMessage(
            @NonNull ArchivistBubbleEvent event,
            @Nullable Payload payload,
            @NonNull String[] singularPool,
            @NonNull String[] pluralPool
    ) {
        if (event == ArchivistBubbleEvent.OVERDUE_ON_LAUNCH) {
            int count = payload != null ? payload.getOverdueCount() : 0;
            if (count <= 0) return null;

            int poolSize = Math.min(singularPool.length, pluralPool.length);
            if (poolSize <= 0) return null;
            int idx = pickNonRepeatingIndex(event, poolSize);
            String text = (count == 1)
                    ? singularPool[idx]
                    : String.format(Locale.US, pluralPool[idx], count);

            return new ArchivistBubbleMessage(
                    event,
                    text,
                    ArchivistBubbleMessage.DEFAULT_HOLD_DURATION_MS,
                    ArchivistBubbleMessage.TapAction.POP_DISMISS
            );
        }
        return null;
    }

    public int getVariantCount(@NonNull ArchivistBubbleEvent event) {
        if (event == ArchivistBubbleEvent.OVERDUE_ON_LAUNCH) {
            return OVERDUE_SINGULAR.length;
        }
        return 0;
    }

    private int pickNonRepeatingIndex(@NonNull ArchivistBubbleEvent event, int total) {
        if (total <= 1) return 0;
        Integer previous = lastIndexByEvent.get(event);
        int chosen = random.nextInt(total);
        if (previous != null && chosen == previous) {
            chosen = (chosen + 1 + random.nextInt(total - 1)) % total;
        }
        lastIndexByEvent.put(event, chosen);
        return chosen;
    }
}
