package com.hicesse.activerepetition.ui.onboarding;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.R;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Declarative onboarding script for Card #00:
 * n1 (welcome) -> n2 (goal choice) -> n3 (goal reaction) -> n3b (DEMO_CARD)
 * -> n3c (rating band reaction) -> n4 (first-run / replay closing) -> FINISH.
 */
public final class OnboardingScript {

    public static final String NODE_N1_WELCOME = "n1_welcome";
    public static final String NODE_N2_GOAL = "n2_goal";
    public static final String NODE_N3_EXAMS = "n3_exams";
    public static final String NODE_N3_LANGUAGE = "n3_language";
    public static final String NODE_N3_CODE = "n3_code";
    public static final String NODE_N3_EXPLORING = "n3_exploring";
    public static final String NODE_N3B_DEMO = "n3b_demo";
    public static final String NODE_N3C_MISS = "n3c_miss";
    public static final String NODE_N3C_HARD = "n3c_hard";
    public static final String NODE_N3C_SOLID = "n3c_solid";
    public static final String NODE_N4_FIRST_RUN = "n4_first_run";
    public static final String NODE_N4_REPLAY = "n4_replay";
    public static final String NODE_FINISH = "finish";

    public static final String GOAL_EXAMS = "exams";
    public static final String GOAL_LANGUAGE = "language";
    public static final String GOAL_CODE = "code";
    public static final String GOAL_EXPLORING = "exploring";

    private OnboardingScript() {}

    @NonNull
    public static Map<String, DialogueNode> buildScript(boolean isReplay) {
        Map<String, DialogueNode> nodes = new LinkedHashMap<>();
        int speaker = R.string.onboarding_speaker_card_00;
        String closingId = isReplay ? NODE_N4_REPLAY : NODE_N4_FIRST_RUN;

        nodes.put(NODE_N1_WELCOME, DialogueNode.text(
                NODE_N1_WELCOME,
                speaker,
                R.string.onboarding_n1_welcome,
                true,
                NODE_N2_GOAL
        ));

        List<DialogueNode.Choice> goalChoices = Arrays.asList(
                new DialogueNode.Choice(GOAL_EXAMS, R.string.onboarding_choice_exams, NODE_N3_EXAMS),
                new DialogueNode.Choice(GOAL_LANGUAGE, R.string.onboarding_choice_language, NODE_N3_LANGUAGE),
                new DialogueNode.Choice(GOAL_CODE, R.string.onboarding_choice_code, NODE_N3_CODE),
                new DialogueNode.Choice(GOAL_EXPLORING, R.string.onboarding_choice_exploring, NODE_N3_EXPLORING)
        );
        nodes.put(NODE_N2_GOAL, DialogueNode.choice(
                NODE_N2_GOAL,
                speaker,
                R.string.onboarding_n2_goal,
                goalChoices
        ));

        nodes.put(NODE_N3_EXAMS, DialogueNode.text(
                NODE_N3_EXAMS, speaker, R.string.onboarding_n3_exams, false, NODE_N3B_DEMO));
        nodes.put(NODE_N3_LANGUAGE, DialogueNode.text(
                NODE_N3_LANGUAGE, speaker, R.string.onboarding_n3_language, false, NODE_N3B_DEMO));
        nodes.put(NODE_N3_CODE, DialogueNode.text(
                NODE_N3_CODE, speaker, R.string.onboarding_n3_code, false, NODE_N3B_DEMO));
        nodes.put(NODE_N3_EXPLORING, DialogueNode.text(
                NODE_N3_EXPLORING, speaker, R.string.onboarding_n3_exploring, false, NODE_N3B_DEMO));

        nodes.put(NODE_N3B_DEMO, DialogueNode.demoCard(
                NODE_N3B_DEMO, speaker, R.string.onboarding_demo_n3b));

        nodes.put(NODE_N3C_MISS, DialogueNode.textWithDemoStage(
                NODE_N3C_MISS, speaker, R.string.onboarding_demo_n3c_miss, closingId));
        nodes.put(NODE_N3C_HARD, DialogueNode.textWithDemoStage(
                NODE_N3C_HARD, speaker, R.string.onboarding_demo_n3c_hard, closingId));
        nodes.put(NODE_N3C_SOLID, DialogueNode.textWithDemoStage(
                NODE_N3C_SOLID, speaker, R.string.onboarding_demo_n3c_solid, closingId));

        nodes.put(NODE_N4_FIRST_RUN, DialogueNode.text(
                NODE_N4_FIRST_RUN, speaker, R.string.onboarding_n4_first_run, false, NODE_FINISH));
        nodes.put(NODE_N4_REPLAY, DialogueNode.text(
                NODE_N4_REPLAY, speaker, R.string.onboarding_n4_replay, false, NODE_FINISH));

        nodes.put(NODE_FINISH, DialogueNode.finish(NODE_FINISH));

        return Collections.unmodifiableMap(nodes);
    }

    @NonNull
    public static String reactionNodeForRating(int rating) {
        if (rating <= 2) {
            return NODE_N3C_MISS;
        }
        if (rating == 3) {
            return NODE_N3C_HARD;
        }
        return NODE_N3C_SOLID;
    }

    /**
     * Extracts the first whitespace-delimited token from the user's display name,
     * falling back to {@code fallback} ("there") when blank or null.
     */
    @NonNull
    public static String extractFirstName(@Nullable String displayName, @NonNull String fallback) {
        if (displayName == null) return fallback;
        String trimmed = displayName.trim();
        if (trimmed.isEmpty()) return fallback;
        String[] parts = trimmed.split("\\s+");
        return (parts.length > 0 && !parts[0].isEmpty()) ? parts[0] : fallback;
    }
}
