package com.hicesse.activerepetition.lock;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Local device storage for optional Study Lock settings.
 * Passcodes are stored strictly as salted SHA-256 hashes scoped to the active account UID.
 */
public final class StudyLockPreferences {

    private static final String PREFS_NAME = "ar_study_lock_prefs";
    private static final String KEY_ENABLED = "lock_enabled";
    private static final String KEY_OWNER_UID = "lock_owner_uid";
    private static final String KEY_PASSCODE_SALT = "lock_passcode_salt";
    private static final String KEY_PASSCODE_HASH = "lock_passcode_hash";
    private static final String KEY_HINT = "lock_hint";
    private static final String KEY_SHOW_HINT = "lock_show_hint";
    private static final String KEY_TIMEOUT_MINUTES = "lock_timeout_minutes";

    private StudyLockPreferences() {}

    private static SharedPreferences prefs(@NonNull Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isEnabled(@NonNull Context context, @Nullable String uid) {
        if (uid == null || uid.isEmpty()) {
            return false;
        }
        SharedPreferences p = prefs(context);
        if (!p.getBoolean(KEY_ENABLED, false)) {
            return false;
        }
        String owner = p.getString(KEY_OWNER_UID, null);
        String salt = p.getString(KEY_PASSCODE_SALT, null);
        String hash = p.getString(KEY_PASSCODE_HASH, null);
        return uid.equals(owner)
                && salt != null && !salt.isEmpty()
                && hash != null && !hash.isEmpty();
    }

    public static void enableLock(
            @NonNull Context context,
            @NonNull String uid,
            @NonNull String passcode,
            @Nullable String hint,
            boolean showHintOnLockScreen,
            int timeoutMinutes
    ) {
        String salt = StudyLockPolicy.generateSalt();
        String hash = StudyLockPolicy.hashPasscode(passcode, salt);
        String cleanHint = hint != null ? hint.trim() : "";

        prefs(context).edit()
                .putBoolean(KEY_ENABLED, true)
                .putString(KEY_OWNER_UID, uid)
                .putString(KEY_PASSCODE_SALT, salt)
                .putString(KEY_PASSCODE_HASH, hash)
                .putString(KEY_HINT, cleanHint)
                .putBoolean(KEY_SHOW_HINT, showHintOnLockScreen)
                .putInt(KEY_TIMEOUT_MINUTES, StudyLockPolicy.sanitizeTimeoutMinutes(timeoutMinutes))
                .apply();
    }

    public static void updateLockOptions(
            @NonNull Context context,
            @NonNull String uid,
            @Nullable String hint,
            boolean showHintOnLockScreen,
            int timeoutMinutes
    ) {
        if (!isEnabled(context, uid)) {
            return;
        }
        String cleanHint = hint != null ? hint.trim() : "";
        prefs(context).edit()
                .putString(KEY_HINT, cleanHint)
                .putBoolean(KEY_SHOW_HINT, showHintOnLockScreen)
                .putInt(KEY_TIMEOUT_MINUTES, StudyLockPolicy.sanitizeTimeoutMinutes(timeoutMinutes))
                .apply();
    }

    public static boolean verifyPasscode(
            @NonNull Context context,
            @Nullable String uid,
            @Nullable String candidate
    ) {
        if (!isEnabled(context, uid)) {
            return false;
        }
        SharedPreferences p = prefs(context);
        String salt = p.getString(KEY_PASSCODE_SALT, null);
        String hash = p.getString(KEY_PASSCODE_HASH, null);
        return StudyLockPolicy.verifyPasscode(candidate, salt, hash);
    }

    @NonNull
    public static String getHint(@NonNull Context context, @Nullable String uid) {
        if (!isEnabled(context, uid)) {
            return "";
        }
        String hint = prefs(context).getString(KEY_HINT, "");
        return hint != null ? hint : "";
    }

    public static boolean shouldShowHintOnLockScreen(@NonNull Context context, @Nullable String uid) {
        if (!isEnabled(context, uid)) {
            return false;
        }
        return prefs(context).getBoolean(KEY_SHOW_HINT, true);
    }

    public static int getTimeoutMinutes(@NonNull Context context, @Nullable String uid) {
        if (!isEnabled(context, uid)) {
            return StudyLockPolicy.TIMEOUT_ONE_MINUTE;
        }
        int stored = prefs(context).getInt(KEY_TIMEOUT_MINUTES, StudyLockPolicy.TIMEOUT_ONE_MINUTE);
        return StudyLockPolicy.sanitizeTimeoutMinutes(stored);
    }

    public static void clear(@NonNull Context context) {
        prefs(context).edit().clear().apply();
    }
}
