package com.hicesse.activerepetition.ui.onboarding;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ui.WindowInsetsHelper;

import java.util.List;
import java.util.Map;

/**
 * Controls the Card #00 onboarding dialogue overlay: typewriter state machine,
 * branching choice chips, reduce-motion / TalkBack instant fallback, haptics,
 * and configuration-change state restoration.
 */
public final class OnboardingOverlayController {

    public interface Listener {
        void onOverlayShown();
        void onOverlayDismissed(boolean finishedNormally, boolean skipped, boolean isReplay);
    }

    private enum State {
        TYPING,
        WAITING_INPUT
    }

    private static final long TYPEWRITER_DELAY_MS = 24L;
    private static final long INDICATOR_BLINK_MS = 520L;

    private static final String STATE_VISIBLE = "onboarding_state_visible";
    private static final String STATE_NODE_ID = "onboarding_state_node_id";
    private static final String STATE_CHOSEN_GOAL = "onboarding_state_chosen_goal";
    private static final String STATE_IS_REPLAY = "onboarding_state_is_replay";

    private final Context context;
    private final Listener listener;

    private final View overlayRoot;
    private final View overlayContent;
    private final View cardDialogue;
    private final View bodyTapTarget;
    private final TextView txtSpeaker;
    private final TextView btnSkip;
    private final TextView txtBody;
    private final ChipGroup chipGroupChoices;
    private final TextView txtAdvanceIndicator;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private boolean visible = false;
    private boolean isReplay = false;
    private State state = State.WAITING_INPUT;
    @Nullable private String currentNodeId = null;
    @Nullable private String chosenGoal = null;
    @Nullable private String userDisplayName = null;
    @Nullable private Map<String, DialogueNode> script = null;

    @NonNull private String fullText = "";
    private int charIndex = 0;
    private boolean indicatorBright = true;

    private final Runnable typeRunnable = new Runnable() {
        @Override
        public void run() {
            if (!visible || state != State.TYPING) return;
            if (charIndex < fullText.length()) {
                charIndex++;
                txtBody.setText(fullText.subSequence(0, charIndex));
                handler.postDelayed(this, TYPEWRITER_DELAY_MS);
            } else {
                onTypingFinished();
            }
        }
    };

    private final Runnable blinkRunnable = new Runnable() {
        @Override
        public void run() {
            if (!visible || state != State.WAITING_INPUT) return;
            indicatorBright = !indicatorBright;
            txtAdvanceIndicator.setAlpha(indicatorBright ? 1.0f : 0.22f);
            handler.postDelayed(this, INDICATOR_BLINK_MS);
        }
    };

    public OnboardingOverlayController(@NonNull View rootView, @NonNull Listener listener) {
        this.context = rootView.getContext();
        this.listener = listener;

        this.overlayRoot = rootView.findViewById(R.id.onboardingOverlayRoot);
        this.overlayContent = rootView.findViewById(R.id.onboardingOverlayContent);
        this.cardDialogue = rootView.findViewById(R.id.cardOnboardingDialogue);
        this.bodyTapTarget = rootView.findViewById(R.id.layoutOnboardingBodyTapTarget);
        this.txtSpeaker = rootView.findViewById(R.id.txtOnboardingSpeaker);
        this.btnSkip = rootView.findViewById(R.id.btnOnboardingSkip);
        this.txtBody = rootView.findViewById(R.id.txtOnboardingBody);
        this.chipGroupChoices = rootView.findViewById(R.id.chipGroupOnboardingChoices);
        this.txtAdvanceIndicator = rootView.findViewById(R.id.txtOnboardingAdvanceIndicator);

        cardDialogue.setClipToOutline(true);
        WindowInsetsHelper.applyTopBottomInsets(overlayContent);

        View.OnClickListener advanceTap = v -> onAdvanceTapped();
        overlayRoot.setOnClickListener(advanceTap);
        cardDialogue.setOnClickListener(advanceTap);
        bodyTapTarget.setOnClickListener(advanceTap);
        btnSkip.setOnClickListener(v -> skip());
    }

    public boolean isVisible() {
        return visible;
    }

    public void start(@Nullable String displayName, boolean replay) {
        if (visible) return;
        this.userDisplayName = displayName;
        this.isReplay = replay;
        this.chosenGoal = null;
        this.script = OnboardingScript.buildPhaseOne(replay);
        showOverlayContainer(!shouldShowInstantly());
        showNode(OnboardingScript.NODE_N1_WELCOME, true);
    }

    public void updateDisplayNameIfVisible(@Nullable String displayName) {
        this.userDisplayName = displayName;
        if (!visible || !OnboardingScript.NODE_N1_WELCOME.equals(currentNodeId) || script == null) {
            return;
        }
        DialogueNode node = script.get(currentNodeId);
        if (node == null || !node.formatWithFirstName) return;
        String updated = resolveBodyText(node);
        if (updated.equals(fullText)) return;
        fullText = updated;
        if (state == State.WAITING_INPUT || shouldShowInstantly()) {
            charIndex = fullText.length();
            txtBody.setText(fullText);
        } else if (charIndex > fullText.length()) {
            charIndex = fullText.length();
            txtBody.setText(fullText);
        }
    }

    public void handleBackPressed() {
        if (!visible) return;
        skip();
    }

    public void saveInstanceState(@NonNull Bundle outState) {
        outState.putBoolean(STATE_VISIBLE, visible);
        if (currentNodeId != null) {
            outState.putString(STATE_NODE_ID, currentNodeId);
        }
        if (chosenGoal != null) {
            outState.putString(STATE_CHOSEN_GOAL, chosenGoal);
        }
        outState.putBoolean(STATE_IS_REPLAY, isReplay);
    }

    public boolean restoreInstanceState(
            @Nullable Bundle savedInstanceState,
            @Nullable String displayName
    ) {
        if (savedInstanceState == null || !savedInstanceState.getBoolean(STATE_VISIBLE, false)) {
            return false;
        }
        String savedNodeId = savedInstanceState.getString(STATE_NODE_ID);
        if (savedNodeId == null) {
            return false;
        }
        this.userDisplayName = displayName;
        this.isReplay = savedInstanceState.getBoolean(STATE_IS_REPLAY, false);
        this.chosenGoal = savedInstanceState.getString(STATE_CHOSEN_GOAL);
        this.script = OnboardingScript.buildPhaseOne(this.isReplay);
        if (!this.script.containsKey(savedNodeId)) {
            return false;
        }
        showOverlayContainer(false);
        showNode(savedNodeId, false);
        return true;
    }

    public void destroy() {
        clearCallbacks();
        overlayRoot.animate().cancel();
        cardDialogue.animate().cancel();
    }

    private void showOverlayContainer(boolean animateEntrance) {
        visible = true;
        overlayRoot.animate().cancel();
        cardDialogue.animate().cancel();
        overlayRoot.setVisibility(View.VISIBLE);
        listener.onOverlayShown();

        if (animateEntrance) {
            float d = context.getResources().getDisplayMetrics().density;
            overlayRoot.setAlpha(0f);
            overlayRoot.animate()
                    .alpha(1f)
                    .setDuration(180)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();

            cardDialogue.setTranslationY(24f * d);
            cardDialogue.setAlpha(0f);
            cardDialogue.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(220)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        } else {
            overlayRoot.setAlpha(1f);
            cardDialogue.setTranslationY(0f);
            cardDialogue.setAlpha(1f);
        }
    }

    private void showNode(@NonNull String nodeId, boolean triggerHaptic) {
        if (script == null) return;
        DialogueNode node = script.get(nodeId);
        if (node == null || node.type == DialogueNode.Type.FINISH) {
            dismiss(true, false);
            return;
        }

        clearCallbacks();
        currentNodeId = node.id;

        if (node.speakerRes != 0) {
            txtSpeaker.setText(node.speakerRes);
        }

        chipGroupChoices.removeAllViews();
        chipGroupChoices.setVisibility(View.GONE);
        bodyTapTarget.setClickable(true);
        bodyTapTarget.setFocusable(true);
        bodyTapTarget.setContentDescription(null);
        txtAdvanceIndicator.setVisibility(View.INVISIBLE);
        txtAdvanceIndicator.setAlpha(1.0f);

        fullText = resolveBodyText(node);

        if (triggerHaptic) {
            cardDialogue.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }

        if (shouldShowInstantly()) {
            charIndex = fullText.length();
            txtBody.setText(fullText);
            onTypingFinished();
            if (isTouchExplorationEnabled()) {
                txtBody.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
            }
        } else {
            state = State.TYPING;
            charIndex = 0;
            txtBody.setText("");
            handler.post(typeRunnable);
        }
    }

    private void onAdvanceTapped() {
        if (!visible || script == null || currentNodeId == null) return;
        if (state == State.TYPING) {
            finishTypingImmediately();
            return;
        }
        DialogueNode node = script.get(currentNodeId);
        if (node == null) return;
        if (node.type == DialogueNode.Type.TEXT && node.nextNodeId != null) {
            showNode(node.nextNodeId, true);
        }
    }

    private void finishTypingImmediately() {
        handler.removeCallbacks(typeRunnable);
        charIndex = fullText.length();
        txtBody.setText(fullText);
        onTypingFinished();
    }

    private void onTypingFinished() {
        state = State.WAITING_INPUT;
        if (script == null || currentNodeId == null) return;
        DialogueNode node = script.get(currentNodeId);
        if (node == null) return;

        if (node.type == DialogueNode.Type.CHOICE) {
            txtAdvanceIndicator.setVisibility(View.INVISIBLE);
            bodyTapTarget.setContentDescription(null);
            bodyTapTarget.setClickable(false);
            bodyTapTarget.setFocusable(false);
            renderChoices(node.choices);
        } else {
            chipGroupChoices.setVisibility(View.GONE);
            bodyTapTarget.setClickable(true);
            bodyTapTarget.setFocusable(true);
            txtAdvanceIndicator.setVisibility(View.VISIBLE);
            txtAdvanceIndicator.setAlpha(1.0f);
            bodyTapTarget.setContentDescription(
                    fullText + ". " + context.getString(R.string.onboarding_continue_cd));
            if (!shouldShowInstantly()) {
                indicatorBright = true;
                handler.postDelayed(blinkRunnable, INDICATOR_BLINK_MS);
            }
        }
    }

    private void renderChoices(@NonNull List<DialogueNode.Choice> choices) {
        chipGroupChoices.removeAllViews();
        float d = context.getResources().getDisplayMetrics().density;
        Typeface dmMedium = ResourcesCompat.getFont(context, R.font.dm_sans_medium);

        ColorStateList bgTint = ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.ar_container_soft));
        ColorStateList strokeColor = ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.ar_divider_strong));
        ColorStateList rippleColor = ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.ar_primary_tint));
        int textColor = ContextCompat.getColor(context, R.color.ar_text_primary);
        float pillRadius = context.getResources().getDimension(R.dimen.radius_pill);

        for (DialogueNode.Choice choice : choices) {
            Chip chip = new Chip(context);
            chip.setText(choice.labelRes);
            chip.setAllCaps(false);
            chip.setCheckable(false);
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setEnsureMinTouchTargetSize(true);
            chip.setChipMinHeight(40f * d);
            chip.setChipCornerRadius(pillRadius);
            chip.setChipBackgroundColor(bgTint);
            chip.setChipStrokeWidth(1f * d);
            chip.setChipStrokeColor(strokeColor);
            chip.setRippleColor(rippleColor);
            chip.setTextColor(textColor);
            chip.setTextSize(14f);
            chip.setChipStartPadding(12f * d);
            chip.setChipEndPadding(12f * d);
            chip.setEllipsize(TextUtils.TruncateAt.END);
            if (dmMedium != null) {
                chip.setTypeface(dmMedium);
            }
            chip.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                chosenGoal = choice.id;
                showNode(choice.nextNodeId, false);
            });
            chipGroupChoices.addView(chip);
        }
        chipGroupChoices.setVisibility(View.VISIBLE);
    }

    private void skip() {
        dismiss(false, true);
    }

    private void dismiss(boolean finishedNormally, boolean skipped) {
        if (!visible) return;
        clearCallbacks();
        overlayRoot.animate().cancel();
        cardDialogue.animate().cancel();
        visible = false;
        currentNodeId = null;
        overlayRoot.setVisibility(View.GONE);
        listener.onOverlayDismissed(finishedNormally, skipped, isReplay);
    }

    private void clearCallbacks() {
        handler.removeCallbacksAndMessages(null);
    }

    @NonNull
    private String resolveBodyText(@NonNull DialogueNode node) {
        if (node.bodyRes == 0) return "";
        if (node.formatWithFirstName) {
            String fallback = context.getString(R.string.onboarding_fallback_name);
            String firstName = OnboardingScript.extractFirstName(userDisplayName, fallback);
            return context.getString(node.bodyRes, firstName);
        }
        return context.getString(node.bodyRes);
    }

    private boolean shouldShowInstantly() {
        return !areAnimationsEnabled() || isTouchExplorationEnabled();
    }

    /**
     * Exact reduce-motion check matching ReviewActivity.areAnimationsEnabled().
     */
    private boolean areAnimationsEnabled() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()) {
            return false;
        }
        try {
            float scale = Settings.Global.getFloat(
                    context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f);
            return scale > 0f;
        } catch (Exception e) {
            return true;
        }
    }

    private boolean isTouchExplorationEnabled() {
        try {
            AccessibilityManager am = (AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
            return am != null && am.isEnabled() && am.isTouchExplorationEnabled();
        } catch (Exception e) {
            return false;
        }
    }
}
