package com.hicesse.activerepetition.ui.onboarding;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import java.util.Collections;
import java.util.List;

/**
 * Immutable data node for the Card #00 onboarding dialogue script.
 */
public final class DialogueNode {

    public enum Type {
        TEXT,
        CHOICE,
        FINISH
    }

    public static final class Choice {
        @NonNull public final String id;
        @StringRes public final int labelRes;
        @NonNull public final String nextNodeId;

        public Choice(@NonNull String id, @StringRes int labelRes, @NonNull String nextNodeId) {
            this.id = id;
            this.labelRes = labelRes;
            this.nextNodeId = nextNodeId;
        }
    }

    @NonNull public final String id;
    @NonNull public final Type type;
    @StringRes public final int speakerRes;
    @StringRes public final int bodyRes;
    public final boolean formatWithFirstName;
    @Nullable public final String nextNodeId;
    @NonNull public final List<Choice> choices;

    private DialogueNode(
            @NonNull String id,
            @NonNull Type type,
            @StringRes int speakerRes,
            @StringRes int bodyRes,
            boolean formatWithFirstName,
            @Nullable String nextNodeId,
            @NonNull List<Choice> choices
    ) {
        this.id = id;
        this.type = type;
        this.speakerRes = speakerRes;
        this.bodyRes = bodyRes;
        this.formatWithFirstName = formatWithFirstName;
        this.nextNodeId = nextNodeId;
        this.choices = Collections.unmodifiableList(choices);
    }

    @NonNull
    public static DialogueNode text(
            @NonNull String id,
            @StringRes int speakerRes,
            @StringRes int bodyRes,
            boolean formatWithFirstName,
            @NonNull String nextNodeId
    ) {
        return new DialogueNode(
                id,
                Type.TEXT,
                speakerRes,
                bodyRes,
                formatWithFirstName,
                nextNodeId,
                Collections.emptyList()
        );
    }

    @NonNull
    public static DialogueNode choice(
            @NonNull String id,
            @StringRes int speakerRes,
            @StringRes int bodyRes,
            @NonNull List<Choice> choices
    ) {
        return new DialogueNode(
                id,
                Type.CHOICE,
                speakerRes,
                bodyRes,
                false,
                null,
                choices
        );
    }

    @NonNull
    public static DialogueNode finish(@NonNull String id) {
        return new DialogueNode(
                id,
                Type.FINISH,
                0,
                0,
                false,
                null,
                Collections.emptyList()
        );
    }
}
