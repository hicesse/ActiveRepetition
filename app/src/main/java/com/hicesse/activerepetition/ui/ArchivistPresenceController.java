package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.ai.ArchivistBubbleCatalog;
import com.hicesse.activerepetition.ai.ArchivistBubbleEvent;
import com.hicesse.activerepetition.ai.ArchivistBubbleMessage;
import com.hicesse.activerepetition.ai.ArchivistConfigPreferences;

import java.util.EnumSet;
import java.util.Set;

/**
 * Self-contained controller for Card #00's floating presence on MainActivity:
 * - Minimalist 48dp #00 FAB with 15-second idle auto-fade (alpha 1.0 -> 0.55)
 * - Event-driven floating speech bubble (4.47s hold after render, pop-in / tuck-out animations,
 *   playful pop-dismiss on tap, and automatic pause/reset of the idle fade timer while speaking)
 * - Screen-coordinate capture so ArchivistChatActivity expands directly out of #00.
 */
public final class ArchivistPresenceController {

    public static final long IDLE_FADE_DELAY_MS = 15_000L;
    public static final float IDLE_ALPHA = 0.55f;
    private static final long FADE_OUT_MS = 350L;
    private static final long WAKE_UP_MS = 180L;
    private static final long BUBBLE_ENTER_MS = 260L;
    private static final long BUBBLE_EXIT_MS = 220L;
    private static final long BUBBLE_POP_UP_MS = 70L;
    private static final long BUBBLE_POP_OUT_MS = 120L;

    public interface Listener {
        void onOpenChat(int revealCenterX, int revealCenterY);
        void onBubbleAction(@NonNull ArchivistBubbleMessage.TapAction action);
    }

    /** Tracks once-per-process-session events so users are never spammed across tab/config changes. */
    private static final Set<ArchivistBubbleEvent> firedOncePerSession =
            EnumSet.noneOf(ArchivistBubbleEvent.class);

    private final Context context;
    private final View btnFab;
    private final View cardBubble;
    private final TextView txtBubble;
    private final ArchivistBubbleCatalog catalog;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private boolean allowedTab = true;
    private boolean suppressed = false;
    private boolean bubbleShowing = false;
    @Nullable
    private ArchivistBubbleMessage activeMessage = null;

    private final Runnable idleFadeRunnable = this::fadeFabToIdle;
    private final Runnable autoDismissBubbleRunnable = () -> dismissBubble(false);

    public ArchivistPresenceController(
            @NonNull Context context,
            @NonNull View btnFab,
            @NonNull View cardBubble,
            @NonNull TextView txtBubble,
            @NonNull Listener listener
    ) {
        this.context = context;
        this.btnFab = btnFab;
        this.cardBubble = cardBubble;
        this.txtBubble = txtBubble;
        this.catalog = new ArchivistBubbleCatalog();
        this.listener = listener;

        this.btnFab.setClipToOutline(true);
        this.cardBubble.setClipToOutline(true);

        this.btnFab.setOnClickListener(v -> handleFabTap());
        this.cardBubble.setOnClickListener(v -> handleBubbleTap());
    }

    public void setAllowedTab(boolean allowedTab) {
        this.allowedTab = allowedTab;
        refreshVisibility();
    }

    public void setSuppressed(boolean suppressed) {
        this.suppressed = suppressed;
        refreshVisibility();
    }

    public void onResume() {
        refreshVisibility();
        if (isFabEffectivelyVisible() && !bubbleShowing) {
            wakeFabAndRestartIdleTimer();
        }
    }

    public void onPause() {
        handler.removeCallbacks(idleFadeRunnable);
        handler.removeCallbacks(autoDismissBubbleRunnable);
    }

    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        btnFab.animate().cancel();
        cardBubble.animate().cancel();
    }

    /**
     * Triggers a speech bubble for any registered {@link ArchivistBubbleEvent}.
     * Automatically wakes #00 from idle fade, pauses the 15s fade timer while speaking,
     * and restarts the fade countdown once the bubble exits.
     */
    public boolean trigger(
            @NonNull ArchivistBubbleEvent event,
            @Nullable ArchivistBubbleCatalog.Payload payload,
            boolean oncePerSession
    ) {
        if (!isFabEffectivelyVisible()) {
            return false;
        }
        if (oncePerSession && firedOncePerSession.contains(event)) {
            return false;
        }

        String[] singularPool = context.getResources().getStringArray(R.array.archivist_overdue_singular);
        String[] pluralPool = context.getResources().getStringArray(R.array.archivist_overdue_plural);
        ArchivistBubbleMessage message = catalog.buildMessage(event, payload, singularPool, pluralPool);
        if (message == null) {
            return false;
        }

        if (oncePerSession) {
            firedOncePerSession.add(event);
        }

        presentBubble(message);
        return true;
    }

    private boolean isFabEffectivelyVisible() {
        return allowedTab && !suppressed && ArchivistConfigPreferences.isAiEnabled(context);
    }

    private void refreshVisibility() {
        boolean visible = isFabEffectivelyVisible();
        btnFab.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!visible) {
            hideBubbleImmediately();
            handler.removeCallbacks(idleFadeRunnable);
        } else if (!bubbleShowing) {
            wakeFabAndRestartIdleTimer();
        }
    }

    private void handleFabTap() {
        handler.removeCallbacks(idleFadeRunnable);
        btnFab.animate().cancel();
        btnFab.setAlpha(1.0f);
        hideBubbleImmediately();

        int[] loc = new int[2];
        btnFab.getLocationOnScreen(loc);
        int cx = loc[0] + (btnFab.getWidth() / 2);
        int cy = loc[1] + (btnFab.getHeight() / 2);
        listener.onOpenChat(cx, cy);
    }

    private void handleBubbleTap() {
        if (!bubbleShowing) return;
        ArchivistBubbleMessage msg = activeMessage;
        ArchivistBubbleMessage.TapAction action = msg != null
                ? msg.getTapAction()
                : ArchivistBubbleMessage.TapAction.POP_DISMISS;

        if (action == ArchivistBubbleMessage.TapAction.POP_DISMISS) {
            dismissBubble(true);
            return;
        }

        dismissBubble(true);
        listener.onBubbleAction(action);
    }

    private void presentBubble(@NonNull ArchivistBubbleMessage message) {
        // Speaking wakes #00 immediately and pauses the 15s idle transparency countdown
        handler.removeCallbacks(idleFadeRunnable);
        handler.removeCallbacks(autoDismissBubbleRunnable);
        wakeFabNow();

        activeMessage = message;
        bubbleShowing = true;

        txtBubble.setText(message.getText());
        cardBubble.animate().cancel();
        cardBubble.setVisibility(View.VISIBLE);

        if (areAnimationsDisabled()) {
            cardBubble.setAlpha(1.0f);
            cardBubble.setScaleX(1.0f);
            cardBubble.setScaleY(1.0f);
            cardBubble.setTranslationY(0f);
            handler.postDelayed(autoDismissBubbleRunnable, message.getHoldDurationMs());
            return;
        }

        float d = context.getResources().getDisplayMetrics().density;
        cardBubble.setAlpha(0f);
        cardBubble.setScaleX(0.84f);
        cardBubble.setScaleY(0.84f);
        cardBubble.setTranslationY(10f * d);

        // Wait one layout pass so width/height are measured and pivot anchors to bottom-right (#00)
        cardBubble.post(() -> {
            if (!bubbleShowing) return;
            cardBubble.setPivotX(cardBubble.getWidth());
            cardBubble.setPivotY(cardBubble.getHeight());

            cardBubble.animate()
                    .alpha(1.0f)
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .translationY(0f)
                    .setDuration(BUBBLE_ENTER_MS)
                    .setInterpolator(new OvershootInterpolator(1.1f))
                    .withEndAction(() -> {
                        if (!bubbleShowing) return;
                        // Hold for exact configured duration AFTER text & entrance animation finish
                        handler.removeCallbacks(autoDismissBubbleRunnable);
                        handler.postDelayed(autoDismissBubbleRunnable, message.getHoldDurationMs());
                    })
                    .start();
        });
    }

    private void dismissBubble(boolean popFeedback) {
        if (!bubbleShowing) return;
        bubbleShowing = false;
        activeMessage = null;
        handler.removeCallbacks(autoDismissBubbleRunnable);
        cardBubble.animate().cancel();

        if (areAnimationsDisabled()) {
            cardBubble.setVisibility(View.GONE);
            scheduleIdleFade();
            return;
        }

        cardBubble.setPivotX(cardBubble.getWidth());
        cardBubble.setPivotY(cardBubble.getHeight());

        if (popFeedback) {
            // Tactile "pop" squish when tapped
            cardBubble.animate()
                    .scaleX(1.07f)
                    .scaleY(1.07f)
                    .setDuration(BUBBLE_POP_UP_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> cardBubble.animate()
                            .scaleX(0.82f)
                            .scaleY(0.82f)
                            .alpha(0f)
                            .setDuration(BUBBLE_POP_OUT_MS)
                            .setInterpolator(new DecelerateInterpolator())
                            .withEndAction(() -> {
                                cardBubble.setVisibility(View.GONE);
                                scheduleIdleFade();
                            })
                            .start())
                    .start();
        } else {
            // Smooth tuck back into #00 after hold timeout
            float d = context.getResources().getDisplayMetrics().density;
            cardBubble.animate()
                    .alpha(0f)
                    .scaleX(0.88f)
                    .scaleY(0.88f)
                    .translationY(8f * d)
                    .setDuration(BUBBLE_EXIT_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> {
                        cardBubble.setVisibility(View.GONE);
                        scheduleIdleFade();
                    })
                    .start();
        }
    }

    private void hideBubbleImmediately() {
        bubbleShowing = false;
        activeMessage = null;
        handler.removeCallbacks(autoDismissBubbleRunnable);
        cardBubble.animate().cancel();
        cardBubble.setVisibility(View.GONE);
    }

    private void wakeFabAndRestartIdleTimer() {
        wakeFabNow();
        scheduleIdleFade();
    }

    private void wakeFabNow() {
        btnFab.animate().cancel();
        if (areAnimationsDisabled() || btnFab.getAlpha() >= 0.99f) {
            btnFab.setAlpha(1.0f);
            return;
        }
        btnFab.animate()
                .alpha(1.0f)
                .setDuration(WAKE_UP_MS)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void scheduleIdleFade() {
        handler.removeCallbacks(idleFadeRunnable);
        if (!isFabEffectivelyVisible() || bubbleShowing) return;
        handler.postDelayed(idleFadeRunnable, IDLE_FADE_DELAY_MS);
    }

    private void fadeFabToIdle() {
        if (!isFabEffectivelyVisible() || bubbleShowing) return;
        btnFab.animate().cancel();
        if (areAnimationsDisabled()) {
            btnFab.setAlpha(IDLE_ALPHA);
            return;
        }
        btnFab.animate()
                .alpha(IDLE_ALPHA)
                .setDuration(FADE_OUT_MS)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private boolean areAnimationsDisabled() {
        try {
            float scale = Settings.Global.getFloat(
                    context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1.0f
            );
            return scale == 0f;
        } catch (Exception ignored) {
            return false;
        }
    }
}
