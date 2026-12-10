package com.hicesse.activerepetition.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Build;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.hicesse.activerepetition.R;
import com.hicesse.activerepetition.domain.TactileSoundPolicy;

/**
 * Synthesized tactile feedback engine pairing lightweight SoundPool audio cues, subtle haptic
 * clicks, press-spring physics, staggered entrance reveals, and 3D card flip transitions.
 */
public final class TactileFeedback {

    private static volatile boolean initialized = false;
    private static SoundPool soundPool;
    private static int sfxTapId = 0;
    private static int sfxFlipId = 0;
    private static int sfxRateGoodId = 0;
    private static int sfxRateLapseId = 0;
    private static int sfxCompleteId = 0;
    private static AudioManager audioManager;

    private TactileFeedback() {}

    public static void init(@NonNull Context context) {
        if (initialized) return;
        Context appCtx = context.getApplicationContext();
        try {
            audioManager = (AudioManager) appCtx.getSystemService(Context.AUDIO_SERVICE);
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            soundPool = new SoundPool.Builder()
                    .setMaxStreams(4)
                    .setAudioAttributes(attrs)
                    .build();
            sfxTapId = soundPool.load(appCtx, R.raw.sfx_tap, 1);
            sfxFlipId = soundPool.load(appCtx, R.raw.sfx_flip, 1);
            sfxRateGoodId = soundPool.load(appCtx, R.raw.sfx_rate_good, 1);
            sfxRateLapseId = soundPool.load(appCtx, R.raw.sfx_rate_lapse, 1);
            sfxCompleteId = soundPool.load(appCtx, R.raw.sfx_complete, 1);
            initialized = true;
        } catch (Throwable ignored) {
            soundPool = null;
            initialized = true;
        }
    }

    public static boolean areAnimationsEnabled(@Nullable Context context) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()) {
            return false;
        }
        try {
            return Settings.Global.getFloat(
                    context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f) > 0f;
        } catch (Exception e) {
            return true;
        }
    }

    private static boolean canPlaySound(@Nullable Context context) {
        if (context == null || soundPool == null) return false;
        boolean normalRinger = true;
        try {
            AudioManager am = audioManager != null
                    ? audioManager
                    : (AudioManager) context.getApplicationContext().getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                normalRinger = (am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL);
            }
        } catch (Exception ignored) {
            normalRinger = true;
        }
        return TactileSoundPolicy.shouldPlaySound(true, normalRinger, areAnimationsEnabled(context));
    }

    private static void playSample(@Nullable Context context, int sampleId, float volume) {
        if (sampleId == 0 || !canPlaySound(context)) return;
        try {
            soundPool.play(sampleId, volume, volume, 1, 0, 1.0f);
        } catch (Throwable ignored) {
            // Best-effort UI audio
        }
    }

    public static void playTap(@Nullable View view) {
        if (view == null) return;
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        playSample(view.getContext(), sfxTapId, 0.55f);
    }

    public static void playFlip(@Nullable View view) {
        if (view == null) return;
        int haptic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                ? HapticFeedbackConstants.CONTEXT_CLICK
                : HapticFeedbackConstants.CLOCK_TICK;
        view.performHapticFeedback(haptic);
        playSample(view.getContext(), sfxFlipId, 0.65f);
    }

    public static void playRating(@Nullable View view, int quality) {
        if (view == null) return;
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        int sample = TactileSoundPolicy.toneForQuality(quality) == TactileSoundPolicy.RatingTone.GOOD
                ? sfxRateGoodId
                : sfxRateLapseId;
        playSample(view.getContext(), sample, 0.72f);
    }

    public static void playSuccess(@Nullable View view) {
        if (view == null) return;
        int haptic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                ? HapticFeedbackConstants.CONFIRM
                : HapticFeedbackConstants.LONG_PRESS;
        view.performHapticFeedback(haptic);
        playSample(view.getContext(), sfxCompleteId, 0.75f);
    }

    /**
     * Attaches non-blocking spring scale feedback on touch down/up without consuming click events.
     */
    @SuppressLint("ClickableViewAccessibility")
    public static void attachPressSpring(@Nullable View... views) {
        if (views == null) return;
        final float targetScale = TactileSoundPolicy.clampedScale(0.965f);
        for (View v : views) {
            if (v == null) continue;
            v.setOnTouchListener((view, event) -> {
                if (!view.isEnabled() || !areAnimationsEnabled(view.getContext())) {
                    return false;
                }
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    view.animate().cancel();
                    view.animate()
                            .scaleX(targetScale)
                            .scaleY(targetScale)
                            .setDuration(85L)
                            .setInterpolator(new DecelerateInterpolator())
                            .start();
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    view.animate().cancel();
                    view.animate()
                            .scaleX(1.0f)
                            .scaleY(1.0f)
                            .setDuration(200L)
                            .setInterpolator(new OvershootInterpolator(1.6f))
                            .start();
                }
                return false;
            });
        }
    }

    /**
     * Subtle vertical rise + fade-in choreography across primary surface blocks.
     */
    public static void animateStaggeredEntrance(@Nullable View... views) {
        if (views == null) return;
        long delay = 0L;
        for (View v : views) {
            if (v == null || v.getVisibility() != View.VISIBLE) continue;
            if (!areAnimationsEnabled(v.getContext())) {
                v.setAlpha(1f);
                v.setTranslationY(0f);
                continue;
            }
            float offset = 14f * v.getResources().getDisplayMetrics().density;
            v.animate().cancel();
            v.setAlpha(0f);
            v.setTranslationY(offset);
            v.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(delay)
                    .setDuration(240L)
                    .setInterpolator(new DecelerateInterpolator(1.3f))
                    .start();
            delay += 45L;
        }
    }

    /**
     * Tactile 3D Y-axis card flip: rotates front to 90deg, swaps card face in midFlipAction,
     * and rotates cleanly from -90deg to 0deg.
     */
    public static void animateCardFlip3D(@NonNull View card, @NonNull Runnable midFlipAction) {
        if (!areAnimationsEnabled(card.getContext())) {
            midFlipAction.run();
            card.setRotationY(0f);
            return;
        }
        float d = card.getResources().getDisplayMetrics().density;
        card.setCameraDistance(8000f * d);
        card.animate().cancel();
        card.animate()
                .rotationY(90f)
                .scaleX(0.97f)
                .scaleY(0.97f)
                .setDuration(115L)
                .setInterpolator(new AccelerateInterpolator())
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        card.animate().setListener(null);
                        midFlipAction.run();
                        card.setRotationY(-90f);
                        card.animate()
                                .rotationY(0f)
                                .scaleX(1.0f)
                                .scaleY(1.0f)
                                .setDuration(145L)
                                .setInterpolator(new DecelerateInterpolator())
                                .start();
                    }
                })
                .start();
    }
}
