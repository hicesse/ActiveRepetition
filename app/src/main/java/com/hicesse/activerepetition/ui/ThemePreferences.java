package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

import com.hicesse.activerepetition.R;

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
        int mode = prefs.getInt(KEY_THEME_MODE, MODE_DARK);
        if (mode != MODE_LIGHT && mode != MODE_DARK && mode != MODE_SYSTEM) {
            return MODE_DARK;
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

    /**
     * Applies only the persisted Day/Night mode during Application.onCreate().
     *
     * <p>Locale is intentionally NOT mutated globally here:
     * <ul>
     *   <li>Calling {@code AppCompatDelegate.setApplicationLocales} inside
     *       {@code Application.onCreate()} is a silent no-op on Android 13+ (API 33+) because no
     *       Activity delegates exist yet, and triggers Activity recreations if invoked later while
     *       an Activity is live.</li>
     *   <li>Calling global {@code Locale.setDefault(Locale.US)} once at process startup is
     *       overwritten by Android's configuration updates on Activity creation and does not
     *       isolate OEM Date/Time picker delegates.</li>
     * </ul>
     * Instead, all app formatters pass {@link java.util.Locale#US} explicitly, and platform
     * Date/TimePickerDialogs scope English locale and LTR direction per dialog via
     * {@link TaskDialogHelper#createEnglishPickerContext(Context)} and
     * {@link TaskDialogHelper#stylePickerDialog(Context, android.app.AlertDialog)}.
     */
    public static void applySavedTheme(Context context) {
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

    public static String getShortLabel(Context context, int mode) {
        if (mode == MODE_LIGHT) return context.getString(R.string.appearance_light);
        if (mode == MODE_DARK) return context.getString(R.string.appearance_dark);
        return context.getString(R.string.appearance_system_short);
    }
}
