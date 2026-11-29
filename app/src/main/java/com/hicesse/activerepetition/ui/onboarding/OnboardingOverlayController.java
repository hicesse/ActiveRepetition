package com.hicesse.activerepetition.ui.onboarding;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.shape.ShapeAppearanceModel;
import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ui.WindowInsetsHelper;

import java.util.List;
import java.util.Map;

/**
 * Controls the Card #00 onboarding dialogue overlay: typewriter state machine,
 * branching choice chips, self-contained playable sample card (DEMO_CARD) with
 * standalone 0-5 rating bar (zero Firestore / zero SM-2 calls), reduce-motion &
 * TalkBack instant fallback, haptics, and rotation state restoration.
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
    private static final long DEMO_REVEAL_ANIM_MS = 160L;
    private static final long RATING_ADVANCE_DELAY_MS = 250L;

    private static final String STATE_VISIBLE = "onboarding_state_visible";
    private static final String STATE_NODE_ID = "onboarding_state_node_id";
    private static final String STATE_CHOSEN_GOAL = "onboarding_state_chosen_goal";
    private static final String STATE_IS_REPLAY = "onboarding_state_is_replay";
    private static final String STATE_TEXT_COMPLETE = "onboarding_state_text_complete";
    private static final String STATE_DEMO_REVEALED = "onboarding_state_demo_revealed";
    private static final String STATE_CHOSEN_RATING = "onboarding_state_chosen_rating";

    @ColorRes
    private static final int[] RATE_COLOR_RES = new int[] {
            R.color.ar_rate_0,
            R.color.ar_rate_1,
            R.color.ar_rate_2,
            R.color.ar_rate_3,
            R.color.ar_rate_4,
            R.color.ar_rate_5
    };

    @StringRes
    private static final int[] RATE_LABEL_RES = new int[] {
            R.string.onboarding_demo_rate_0,
            R.string.onboarding_demo_rate_1,
            R.string.onboarding_demo_rate_2,
            R.string.onboarding_demo_rate_3,
            R.string.onboarding_demo_rate_4,
            R.string.onboarding_demo_rate_5
    };

    private final Context context;
    private final Listener listener;

    private final View overlayRoot;
    private final View overlayContent;
    private final ScrollView scrollDemoStage;
    private final View cardDemo;
    private final View layoutDemoBack;
    private final TextView txtDemoRevealCue;
    private final View layoutDemoRatingSection;
    private final TextView txtDemoRatingHint;
    private final View layoutDemoRatingBar;
    private final TextView[] demoRateButtons = new TextView[6];

    private final View cardDialogue;
    private final View layoutDialogueHeader;
    private final ScrollView scrollDialogueBody;
    private final View bodyTapTarget;
    private final TextView txtSpeaker;
    private final TextView btnSkip;
    private final TextView txtBody;
    private final ChipGroup chipGroupChoices;
    private final View layoutFooter;
    private final TextView txtAdvanceIndicator;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private boolean visible = false;
    private boolean isReplay = false;
    private boolean textComplete = false;
    private boolean demoRevealed = false;
    private int chosenRating = -1;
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
        this.scrollDemoStage = rootView.findViewById(R.id.scrollOnboardingDemoStage);
        this.cardDemo = rootView.findViewById(R.id.cardOnboardingDemo);
        this.layoutDemoBack = rootView.findViewById(R.id.layoutDemoBack);
        this.txtDemoRevealCue = rootView.findViewById(R.id.txtDemoRevealCue);
        this.layoutDemoRatingSection = rootView.findViewById(R.id.layoutDemoRatingSection);
        this.txtDemoRatingHint = rootView.findViewById(R.id.txtDemoRatingHint);
        this.layoutDemoRatingBar = rootView.findViewById(R.id.layoutDemoRatingBar);
        this.demoRateButtons[0] = rootView.findViewById(R.id.btnDemoRate0);
        this.demoRateButtons[1] = rootView.findViewById(R.id.btnDemoRate1);
        this.demoRateButtons[2] = rootView.findViewById(R.id.btnDemoRate2);
        this.demoRateButtons[3] = rootView.findViewById(R.id.btnDemoRate3);
        this.demoRateButtons[4] = rootView.findViewById(R.id.btnDemoRate4);
        this.demoRateButtons[5] = rootView.findViewById(R.id.btnDemoRate5);

        this.cardDialogue = rootView.findViewById(R.id.cardOnboardingDialogue);
        this.layoutDialogueHeader = rootView.findViewById(R.id.layoutOnboardingHeader);
        this.scrollDialogueBody = rootView.findViewById(R.id.scrollOnboardingDialogueBody);
        this.bodyTapTarget = rootView.findViewById(R.id.layoutOnboardingBodyTapTarget);
        this.txtSpeaker = rootView.findViewById(R.id.txtOnboardingSpeaker);
        this.btnSkip = rootView.findViewById(R.id.btnOnboardingSkip);
        this.txtBody = rootView.findViewById(R.id.txtOnboardingBody);
        this.chipGroupChoices = rootView.findViewById(R.id.chipGroupOnboardingChoices);
        this.layoutFooter = rootView.findViewById(R.id.layoutOnboardingFooter);
        this.txtAdvanceIndicator = rootView.findViewById(R.id.txtOnboardingAdvanceIndicator);

        cardDialogue.setClipToOutline(true);
        cardDemo.setClipToOutline(true);
        layoutDemoRatingBar.setClipToOutline(true);
        WindowInsetsHelper.applyTopBottomInsets(overlayContent);

        View.OnClickListener advanceTap = v -> onAdvanceTapped();
        overlayRoot.setOnClickListener(advanceTap);
        cardDialogue.setOnClickListener(advanceTap);
        bodyTapTarget.setOnClickListener(advanceTap);
        btnSkip.setOnClickListener(v -> skip());

        cardDemo.setOnClickListener(v -> onDemoCardTapped());
        // Absorb taps on the rating tray so tapping a disabled bar never bubbles to overlayRoot
        layoutDemoRatingSection.setOnClickListener(v -> {});
        layoutDemoRatingBar.setOnClickListener(v -> {});

        for (int q = 0; q < demoRateButtons.length; q++) {
            final int rating = q;
            String label = context.getString(RATE_LABEL_RES[q]);
            demoRateButtons[q].setContentDescription(
                    context.getString(R.string.onboarding_demo_rate_cd, q, label));
            demoRateButtons[q].setOnClickListener(v -> onDemoRatingSelected(v, rating));
        }

        overlayContent.addOnLayoutChangeListener((v, left, top, right, bottom, oldL, oldT, oldR, oldB) -> {
            if (visible && (bottom - top) != (oldB - oldT)) {
                cardDialogue.post(this::applyDialogueBodyHeightCap);
            }
        });
    }

    public boolean isVisible() {
        return visible;
    }

    public void start(@Nullable String displayName, boolean replay) {
        if (visible) return;
        this.userDisplayName = displayName;
        this.isReplay = replay;
        this.chosenGoal = null;
        this.textComplete = false;
        this.demoRevealed = false;
        this.chosenRating = -1;
        this.script = OnboardingScript.buildScript(replay);
        showOverlayContainer(!shouldShowInstantly());
        showNode(OnboardingScript.NODE_N1_WELCOME, true, false);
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
            cardDialogue.post(this::applyDialogueBodyHeightCap);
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
        outState.putBoolean(STATE_TEXT_COMPLETE, textComplete);
        outState.putBoolean(STATE_DEMO_REVEALED, demoRevealed);
        outState.putInt(STATE_CHOSEN_RATING, chosenRating);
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
        this.textComplete = savedInstanceState.getBoolean(STATE_TEXT_COMPLETE, true);
        this.demoRevealed = savedInstanceState.getBoolean(STATE_DEMO_REVEALED, false);
        this.chosenRating = savedInstanceState.getInt(STATE_CHOSEN_RATING, -1);
        this.script = OnboardingScript.buildScript(this.isReplay);

        // If rotation occurred during the 250ms delay right after picking a rating, land on n3c directly
        if (OnboardingScript.NODE_N3B_DEMO.equals(savedNodeId) && this.chosenRating >= 0) {
            savedNodeId = OnboardingScript.reactionNodeForRating(this.chosenRating);
        }
        if (!this.script.containsKey(savedNodeId)) {
            return false;
        }
        showOverlayContainer(false);
        // Always restore full text/chips/revealed card immediately with no re-typing after rotation
        showNode(savedNodeId, false, true);
        return true;
    }

    public void destroy() {
        clearCallbacks();
        cancelAnimations();
    }

    private void showOverlayContainer(boolean animateEntrance) {
        visible = true;
        cancelAnimations();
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

    private void showNode(@NonNull String nodeId, boolean triggerHaptic, boolean forceInstant) {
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

        if (node.type == DialogueNode.Type.DEMO_CARD && !forceInstant) {
            demoRevealed = false;
            chosenRating = -1;
        }

        syncDemoStage(node);

        chipGroupChoices.removeAllViews();
        chipGroupChoices.setVisibility(View.GONE);
        bodyTapTarget.setClickable(true);
        bodyTapTarget.setFocusable(true);
        bodyTapTarget.setContentDescription(null);
        scrollDialogueBody.scrollTo(0, 0);

        if (node.type == DialogueNode.Type.TEXT) {
            layoutFooter.setVisibility(View.VISIBLE);
            txtAdvanceIndicator.setVisibility(View.INVISIBLE);
            txtAdvanceIndicator.setAlpha(1.0f);
        } else {
            layoutFooter.setVisibility(View.GONE);
            txtAdvanceIndicator.setVisibility(View.INVISIBLE);
        }

        fullText = resolveBodyText(node);

        if (triggerHaptic) {
            cardDialogue.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }

        if (forceInstant || shouldShowInstantly()) {
            charIndex = fullText.length();
            txtBody.setText(fullText);
            onTypingFinished();
            if (!forceInstant && isTouchExplorationEnabled()) {
                txtBody.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
            }
        } else {
            state = State.TYPING;
            textComplete = false;
            charIndex = 0;
            txtBody.setText("");
            handler.post(typeRunnable);
        }

        cardDialogue.post(this::applyDialogueBodyHeightCap);
    }

    private void syncDemoStage(@NonNull DialogueNode node) {
        boolean wasVisible = scrollDemoStage.getVisibility() == View.VISIBLE;
        if (!node.showDemoStage) {
            scrollDemoStage.setVisibility(View.GONE);
            scrollDemoStage.scrollTo(0, 0);
            return;
        }
        scrollDemoStage.setVisibility(View.VISIBLE);
        if (!wasVisible) {
            scrollDemoStage.scrollTo(0, 0);
        }

        boolean isInteractiveDemo = (node.type == DialogueNode.Type.DEMO_CARD);
        boolean revealed = demoRevealed || !isInteractiveDemo;
        if (!isInteractiveDemo) {
            demoRevealed = true;
        }

        layoutDemoBack.animate().cancel();
        layoutDemoRatingBar.animate().cancel();

        String frontText = context.getString(R.string.onboarding_demo_front);
        String backText = context.getString(R.string.onboarding_demo_back);

        if (revealed) {
            txtDemoRevealCue.setVisibility(View.GONE);
            layoutDemoBack.setVisibility(View.VISIBLE);
            layoutDemoBack.setAlpha(1f);
            txtDemoRatingHint.setText(R.string.onboarding_demo_hint_after);
            layoutDemoRatingBar.setAlpha(1f);
            cardDemo.setClickable(false);
            cardDemo.setFocusable(true);
            cardDemo.setContentDescription(
                    context.getString(R.string.onboarding_demo_card_back_cd, frontText, backText));
        } else {
            txtDemoRevealCue.setVisibility(View.VISIBLE);
            layoutDemoBack.setVisibility(View.GONE);
            layoutDemoBack.setAlpha(0f);
            txtDemoRatingHint.setText(R.string.onboarding_demo_hint_before);
            layoutDemoRatingBar.setAlpha(0.38f);
            cardDemo.setClickable(true);
            cardDemo.setFocusable(true);
            cardDemo.setContentDescription(
                    context.getString(R.string.onboarding_demo_card_front_cd, frontText));
        }

        boolean allowRatingClicks = isInteractiveDemo && revealed && chosenRating < 0;
        styleRatingButtons(allowRatingClicks, chosenRating);
    }

    private void onDemoCardTapped() {
        if (!visible || script == null || currentNodeId == null) return;
        DialogueNode node = script.get(currentNodeId);
        if (node == null || node.type != DialogueNode.Type.DEMO_CARD) return;
        if (demoRevealed) return;

        demoRevealed = true;
        if (state == State.TYPING) {
            finishTypingImmediately();
        }

        txtDemoRevealCue.setVisibility(View.GONE);
        layoutDemoBack.setVisibility(View.VISIBLE);
        txtDemoRatingHint.setText(R.string.onboarding_demo_hint_after);

        String frontText = context.getString(R.string.onboarding_demo_front);
        String backText = context.getString(R.string.onboarding_demo_back);
        cardDemo.setClickable(false);
        cardDemo.setContentDescription(
                context.getString(R.string.onboarding_demo_card_back_cd, frontText, backText));

        styleRatingButtons(true, -1);

        if (shouldShowInstantly()) {
            layoutDemoBack.setAlpha(1f);
            layoutDemoRatingBar.setAlpha(1f);
            if (isTouchExplorationEnabled()) {
                cardDemo.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
            }
        } else {
            layoutDemoBack.setAlpha(0f);
            layoutDemoBack.animate()
                    .alpha(1f)
                    .setDuration(DEMO_REVEAL_ANIM_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();

            layoutDemoRatingBar.animate()
                    .alpha(1f)
                    .setDuration(DEMO_REVEAL_ANIM_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private void onDemoRatingSelected(@NonNull View anchor, int rating) {
        if (!visible || script == null || currentNodeId == null) return;
        DialogueNode node = script.get(currentNodeId);
        if (node == null || node.type != DialogueNode.Type.DEMO_CARD) return;
        if (!demoRevealed || chosenRating >= 0) return;

        chosenRating = rating;
        if (state == State.TYPING) {
            finishTypingImmediately();
        }
        anchor.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        styleRatingButtons(false, chosenRating);

        final String nextNodeId = OnboardingScript.reactionNodeForRating(rating);
        if (shouldShowInstantly()) {
            showNode(nextNodeId, false, false);
        } else {
            handler.postDelayed(() -> {
                if (!visible) return;
                showNode(nextNodeId, false, false);
            }, RATING_ADVANCE_DELAY_MS);
        }
    }

    private void styleRatingButtons(boolean enabled, int selectedRating) {
        float d = context.getResources().getDisplayMetrics().density;
        int highlightStrokeColor = ContextCompat.getColor(context, R.color.ar_text_primary);
        Typeface dmMedium = ResourcesCompat.getFont(context, R.font.dm_sans_medium);
        Typeface baseTypeface = dmMedium != null ? dmMedium : Typeface.DEFAULT;
        Typeface boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD);

        for (int q = 0; q < demoRateButtons.length; q++) {
            TextView btn = demoRateButtons[q];
            btn.setEnabled(enabled);
            btn.setClickable(enabled);
            btn.setFocusable(enabled);
            btn.setAlpha(1.0f);

            int baseColor = ContextCompat.getColor(context, RATE_COLOR_RES[q]);
            boolean isSelected = (selectedRating >= 0 && q == selectedRating);
            if (isSelected) {
                GradientDrawable selectedBg = new GradientDrawable();
                selectedBg.setShape(GradientDrawable.RECTANGLE);
                selectedBg.setColor(baseColor);
                selectedBg.setStroke((int) (2.5f * d), highlightStrokeColor);
                btn.setBackground(selectedBg);
                btn.setTypeface(boldTypeface, Typeface.BOLD);
            } else {
                btn.setBackgroundColor(baseColor);
                btn.setTypeface(baseTypeface, Typeface.NORMAL);
            }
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
            showNode(node.nextNodeId, true, false);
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
        textComplete = true;
        if (script == null || currentNodeId == null) return;
        DialogueNode node = script.get(currentNodeId);
        if (node == null) return;

        if (node.type == DialogueNode.Type.CHOICE) {
            layoutFooter.setVisibility(View.GONE);
            txtAdvanceIndicator.setVisibility(View.INVISIBLE);
            bodyTapTarget.setContentDescription(null);
            bodyTapTarget.setClickable(false);
            bodyTapTarget.setFocusable(false);
            renderChoices(node.choices);
        } else if (node.type == DialogueNode.Type.DEMO_CARD) {
            layoutFooter.setVisibility(View.GONE);
            txtAdvanceIndicator.setVisibility(View.INVISIBLE);
            bodyTapTarget.setContentDescription(null);
            bodyTapTarget.setClickable(false);
            bodyTapTarget.setFocusable(false);
        } else {
            chipGroupChoices.setVisibility(View.GONE);
            bodyTapTarget.setClickable(true);
            bodyTapTarget.setFocusable(true);
            layoutFooter.setVisibility(View.VISIBLE);
            txtAdvanceIndicator.setVisibility(View.VISIBLE);
            txtAdvanceIndicator.setAlpha(1.0f);
            bodyTapTarget.setContentDescription(
                    fullText + ". " + context.getString(R.string.onboarding_continue_cd));
            if (!shouldShowInstantly()) {
                indicatorBright = true;
                handler.postDelayed(blinkRunnable, INDICATOR_BLINK_MS);
            }
        }
        cardDialogue.post(this::applyDialogueBodyHeightCap);
    }

    private void renderChoices(@NonNull List<DialogueNode.Choice> choices) {
        chipGroupChoices.removeAllViews();
        float d = context.getResources().getDisplayMetrics().density;
        Typeface dmMedium = ResourcesCompat.getFont(context, R.font.dm_sans_medium);

        ColorStateList bgTint = ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.ar_container_soft));
        ColorStateList strokeColor = ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.ar_card_rim));
        ColorStateList rippleColor = ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.ar_primary_tint));
        int textColor = ContextCompat.getColor(context, R.color.ar_text_primary);
        float pillRadius = context.getResources().getDimension(R.dimen.radius_pill);
        ShapeAppearanceModel pillShape = ShapeAppearanceModel.builder()
                .setAllCornerSizes(pillRadius)
                .build();

        for (DialogueNode.Choice choice : choices) {
            Chip chip = new Chip(context);
            chip.setText(choice.labelRes);
            chip.setAllCaps(false);
            chip.setCheckable(false);
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setEnsureMinTouchTargetSize(true);
            chip.setChipMinHeight(40f * d);
            chip.setShapeAppearanceModel(pillShape);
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
                showNode(choice.nextNodeId, false, false);
            });
            chipGroupChoices.addView(chip);
        }
        chipGroupChoices.setVisibility(View.VISIBLE);
    }

    /**
     * Keeps the dialogue card compact (wrap_content) for short text while capping
     * height to ~45% of screen height (with internal body scroll) so demo stage +
     * dialogue remain usable in landscape and at font scale 2.0.
     */
    private void applyDialogueBodyHeightCap() {
        if (!visible) return;
        int screenH = context.getResources().getDisplayMetrics().heightPixels;
        int availableH = overlayContent.getHeight() - overlayContent.getPaddingTop() - overlayContent.getPaddingBottom();
        int referenceH = availableH > 0 ? Math.min(screenH, availableH) : screenH;
        if (referenceH <= 0) return;

        boolean isLandscape = context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        boolean demoVisible = scrollDemoStage.getVisibility() == View.VISIBLE;
        float ratio;
        if (demoVisible) {
            ratio = isLandscape ? 0.35f : 0.42f;
        } else {
            ratio = 0.65f;
        }
        int maxCardH = (int) (referenceH * ratio);
        int headerH = layoutDialogueHeader.getHeight();
        if (headerH <= 0) {
            headerH = (int) (56f * context.getResources().getDisplayMetrics().density);
        }
        float minBodyDp = (isLandscape && demoVisible) ? 44f : 72f;
        int minBodyH = (int) (minBodyDp * context.getResources().getDisplayMetrics().density);
        int maxBodyH = Math.max(minBodyH, maxCardH - headerH);

        int measuredWidth = scrollDialogueBody.getWidth();
        if (measuredWidth <= 0) {
            measuredWidth = cardDialogue.getWidth();
        }
        if (measuredWidth <= 0) return;

        bodyTapTarget.measure(
                View.MeasureSpec.makeMeasureSpec(measuredWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        );
        int desiredBodyH = bodyTapTarget.getMeasuredHeight();

        ViewGroup.LayoutParams lp = scrollDialogueBody.getLayoutParams();
        int targetH = (desiredBodyH > maxBodyH) ? maxBodyH : ViewGroup.LayoutParams.WRAP_CONTENT;
        if (lp.height != targetH) {
            lp.height = targetH;
            scrollDialogueBody.setLayoutParams(lp);
        }
    }

    private void skip() {
        dismiss(false, true);
    }

    private void dismiss(boolean finishedNormally, boolean skipped) {
        if (!visible) return;
        clearCallbacks();
        cancelAnimations();
        visible = false;
        currentNodeId = null;
        textComplete = false;
        demoRevealed = false;
        chosenRating = -1;
        scrollDemoStage.setVisibility(View.GONE);
        scrollDemoStage.scrollTo(0, 0);
        overlayRoot.setVisibility(View.GONE);
        listener.onOverlayDismissed(finishedNormally, skipped, isReplay);
    }

    private void clearCallbacks() {
        handler.removeCallbacksAndMessages(null);
    }

    private void cancelAnimations() {
        overlayRoot.animate().cancel();
        cardDialogue.animate().cancel();
        layoutDemoBack.animate().cancel();
        layoutDemoRatingBar.animate().cancel();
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
