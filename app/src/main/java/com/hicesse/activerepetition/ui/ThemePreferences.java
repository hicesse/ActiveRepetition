package com.hicesse.activerepetition.ui;

import android.app.Activity;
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
    private static final String KEY_STYLE_MODE = "style_mode";

    public static final int MODE_SYSTEM = 0;
    public static final int MODE_LIGHT = 1;
    public static final int MODE_DARK = 2;

    public static final int STYLE_CATALOG = 0;
    public static final int STYLE_NEUBRUTALISM = 1;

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

    /** Returns the persisted style pack: calm Card Catalog (default) or Neubrutalism. */
    public static int getStyleMode(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int style = prefs.getInt(KEY_STYLE_MODE, STYLE_CATALOG);
        return style == STYLE_NEUBRUTALISM ? STYLE_NEUBRUTALISM : STYLE_CATALOG;
    }

    public static void setStyleMode(Context context, int style) {
        int safe = style == STYLE_NEUBRUTALISM ? STYLE_NEUBRUTALISM : STYLE_CATALOG;
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_STYLE_MODE, safe)
                .apply();
    }

    public static String getStyleShortLabel(int style) {
        return style == STYLE_NEUBRUTALISM ? "Neubrutalism" : "Card Catalog";
    }

    /**
     * Must be called BEFORE {@code Activity.onCreate()} so the window and all inflated views
     * resolve the correct {@code ?attr/ar*} theme attributes.
     */
    public static void applySavedStyle(Activity activity) {
        activity.setTheme(getStyleMode(activity) == STYLE_NEUBRUTALISM
                ? R.style.Theme_ActiveRepetition_Neubrutalism
                : R.style.Theme_ActiveRepetition);
    }

    /** Variant for the translucent Card #00 reveal activity. Call before super.onCreate(). */
    public static void applySavedRevealStyle(Activity activity) {
        activity.setTheme(getStyleMode(activity) == STYLE_NEUBRUTALISM
                ? R.style.Theme_ActiveRepetition_Neubrutalism_Reveal
                : R.style.Theme_ActiveRepetition_Reveal);
    }
}
