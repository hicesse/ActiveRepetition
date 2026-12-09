package com.hicesse.activerepetition.domain;

/**
 * Pure JVM policy governing acoustic UI sound effects and press-spring clamping.
 */
public final class TactileSoundPolicy {

    public enum RatingTone {
        GOOD,
        LAPSE
    }

    public static final float MIN_PRESS_SCALE = 0.90f;
    public static final float MAX_PRESS_SCALE = 1.00f;

    private TactileSoundPolicy() {}

    /**
     * Plays UI audio cues only when user/app sound is enabled AND device ringer mode is normal.
     */
    public static boolean shouldPlaySound(boolean soundEnabled, boolean isRingerNormal, boolean animationsEnabled) {
        return soundEnabled && isRingerNormal;
    }

    /**
     * Maps SM-2 quality rating [0..5] to uplifting vs gentle-lapse feedback tone.
     */
    public static RatingTone toneForQuality(int quality) {
        return quality >= 3 ? RatingTone.GOOD : RatingTone.LAPSE;
    }

    /**
     * Clamps button press-spring scale safely within [0.90f, 1.00f].
     */
    public static float clampedScale(float rawScale) {
        if (Float.isNaN(rawScale)) return 1.0f;
        return Math.max(MIN_PRESS_SCALE, Math.min(MAX_PRESS_SCALE, rawScale));
    }
}
