package com.hicesse.activerepetition.ui.onboarding;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * UI-layer SharedPreferences persistence for the Card #00 onboarding tutorial,
 * scoped per Firebase UID so multiple accounts on one device never collide.
 */
public final class OnboardingPreferences {

    private static final String PREFS_NAME = "ar_onboarding_prefs";
    private static final String KEY_PENDING_PREFIX = "pending_";
    private static final String KEY_COMPLETED_PREFIX = "completed_";

    private OnboardingPreferences() {}

    private static SharedPreferences prefs(@NonNull Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static boolean isValidUid(@Nullable String uid) {
        return uid != null && !uid.trim().isEmpty();
    }

    public static void markPending(@NonNull Context context, @Nullable String uid) {
        if (!isValidUid(uid)) return;
        prefs(context).edit()
                .putBoolean(KEY_PENDING_PREFIX + uid, true)
                .apply();
    }

    public static boolean isPending(@NonNull Context context, @Nullable String uid) {
        if (!isValidUid(uid)) return false;
        return prefs(context).getBoolean(KEY_PENDING_PREFIX + uid, false);
    }

    public static void markCompleted(@NonNull Context context, @Nullable String uid) {
        if (!isValidUid(uid)) return;
        prefs(context).edit()
                .putBoolean(KEY_COMPLETED_PREFIX + uid, true)
                .remove(KEY_PENDING_PREFIX + uid)
                .apply();
    }

    public static boolean isCompleted(@NonNull Context context, @Nullable String uid) {
        if (!isValidUid(uid)) return false;
        return prefs(context).getBoolean(KEY_COMPLETED_PREFIX + uid, false);
    }

    public static void clearForUid(@NonNull Context context, @Nullable String uid) {
        if (!isValidUid(uid)) return;
        prefs(context).edit()
                .remove(KEY_PENDING_PREFIX + uid)
                .remove(KEY_COMPLETED_PREFIX + uid)
                .apply();
    }
}
