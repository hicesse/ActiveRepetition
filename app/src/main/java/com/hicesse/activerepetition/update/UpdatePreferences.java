package com.hicesse.activerepetition.update;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Persists the last fetched remote update policy locally so force-update rules
 * cannot be bypassed by turning off the network after the app has seen a newer minimum version.
 * Optional-update dismissals are scoped to the current app process session.
 */
public final class UpdatePreferences {

    private static final String PREF_NAME = "ar_update_gate";
    private static final String KEY_MIN_VERSION_CODE = "min_version_code";
    private static final String KEY_LATEST_VERSION_CODE = "latest_version_code";
    private static final String KEY_LATEST_VERSION_NAME = "latest_version_name";
    private static final String KEY_UPDATE_URL = "update_url";
    private static final String KEY_UPDATE_MESSAGE = "update_message";

    private static volatile long sDismissedOptionalVersionCode = 0L;

    private UpdatePreferences() {}

    private static SharedPreferences prefs(@NonNull Context context) {
        return context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static void saveConfig(@NonNull Context context, @NonNull UpdatePolicy.Config config) {
        prefs(context).edit()
                .putLong(KEY_MIN_VERSION_CODE, config.minVersionCode)
                .putLong(KEY_LATEST_VERSION_CODE, config.latestVersionCode)
                .putString(KEY_LATEST_VERSION_NAME, config.latestVersionName)
                .putString(KEY_UPDATE_URL, config.updateUrl)
                .putString(KEY_UPDATE_MESSAGE, config.updateMessage)
                .apply();
    }

    public static void clearConfig(@NonNull Context context) {
        prefs(context).edit().clear().apply();
    }

    @Nullable
    public static UpdatePolicy.Config loadCachedConfig(@NonNull Context context) {
        SharedPreferences p = prefs(context);
        long minCode = p.getLong(KEY_MIN_VERSION_CODE, 0L);
        long latestCode = p.getLong(KEY_LATEST_VERSION_CODE, 0L);
        if (minCode <= 0L && latestCode <= 0L) {
            return null;
        }
        return new UpdatePolicy.Config(
                minCode,
                latestCode,
                p.getString(KEY_LATEST_VERSION_NAME, ""),
                p.getString(KEY_UPDATE_URL, UpdatePolicy.DEFAULT_RELEASES_URL),
                p.getString(KEY_UPDATE_MESSAGE, "")
        );
    }

    public static void markOptionalDismissed(long latestVersionCode) {
        if (latestVersionCode > 0L) {
            sDismissedOptionalVersionCode = latestVersionCode;
        }
    }

    public static boolean isOptionalDismissed(long latestVersionCode) {
        return latestVersionCode > 0L && sDismissedOptionalVersionCode == latestVersionCode;
    }
}
