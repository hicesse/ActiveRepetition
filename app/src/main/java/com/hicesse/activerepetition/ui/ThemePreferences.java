package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

/**
 * Persists and applies the user's Appearance preference (System / Light / Dark).
 */
public final class ThemePreferences {

    private static final String PREFS_NAME = "ar_theme_prefs";
    private static final String KEY_THEME_MODE = "theme_mode";

    public static final int MODE_SYSTEM = 0;
    public static final int MODE_LIGHT = 1;
    public static final int MODE_DARK = 2;

    private ThemePreferences() {}

    public static int getThemeMode(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int mode = prefs.getInt(KEY_THEME_MODE, MODE_SYSTEM);
        if (mode != MODE_LIGHT && mode != MODE_DARK) {
            return MODE_SYSTEM;
        }
        return mode;
    }

    public static void setThemeMode(Context context, int mode) {
        int safe = (mode == MODE_LIGHT || mode == MODE_DARK) ? mode : MODE_SYSTEM;
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_THEME_MODE, safe)
                .apply();
        applyNightMode(safe);
    }

    public static void applySavedTheme(Context context) {
        // Keep platform Date/TimePickerDialogs consistently in English matching app copy.
        Locale.setDefault(Locale.US);
        LocaleListCompat english = LocaleListCompat.forLanguageTags("en");
        if (!english.equals(AppCompatDelegate.getApplicationLocales())) {
            AppCompatDelegate.setApplicationLocales(english);
        }
        applyNightMode(getThemeMode(context));
    }

    private static void applyNightMode(int mode) {
        if (mode == MODE_LIGHT) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if (mode == MODE_DARK) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }

    public static String getShortLabel(int mode) {
        if (mode == MODE_LIGHT) return "Light";
        if (mode == MODE_DARK) return "Dark";
        return "System";
    }
}
