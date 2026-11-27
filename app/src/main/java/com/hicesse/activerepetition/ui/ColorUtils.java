package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

/**
 * Subject color utilities with WCAG YIQ contrast calculation and subtle Night Mode legibility lifting.
 */
public final class ColorUtils {

    // Curated warm earthy & amber subject palette (stored canonically in Firestore)
    public static final String[] SUBJECT_COLORS = new String[] {
            "#C07F5A", // Warm Caramel
            "#9D5A0B", // Burnt Amber
            "#8C6B5A", // Muted Cocoa
            "#B55239", // Terracotta Clay
            "#B8860B", // Ochre Gold
            "#6D4C41", // Espresso Bark
            "#7A4E6D", // Warm Plum
            "#4E5D6C"  // Slate Ink
    };

    private ColorUtils() {}

    public static boolean isNightMode(Context context) {
        if (context == null) return false;
        int mode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int parseSafeColor(String hex, int fallback) {
        if (hex == null || hex.trim().isEmpty()) return fallback;
        try {
            return Color.parseColor(hex.trim());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    /**
     * Lifts low-luminance archival subject colors slightly in Night Mode so thin 4dp bars,
     * 5dp calendar dots, and top bands stay clearly legible on warm charcoal surfaces.
     */
    public static int adaptAccentForTheme(Context context, int color) {
        if (!isNightMode(context)) {
            return color;
        }
        float[] hsl = new float[3];
        androidx.core.graphics.ColorUtils.colorToHSL(color, hsl);
        if (hsl[2] < 0.50f) {
            hsl[2] = Math.min(0.62f, 0.46f + (hsl[2] * 0.28f));
            hsl[1] = Math.min(hsl[1], 0.65f);
            return androidx.core.graphics.ColorUtils.HSLToColor(hsl);
        }
        return color;
    }

    public static int resolveAccentColor(Context context, String hexColor, int fallback) {
        int raw = parseSafeColor(hexColor, fallback);
        return adaptAccentForTheme(context, raw);
    }

    public static int contrastTextColor(int bgColor) {
        int r = Color.red(bgColor);
        int g = Color.green(bgColor);
        int b = Color.blue(bgColor);
        double yiq = (r * 299.0 + g * 587.0 + b * 114.0) / 1000.0;
        return yiq >= 150.0 ? Color.parseColor("#1F1301") : Color.parseColor("#FFF2D8");
    }

    public static void styleSubjectTag(TextView badge, String title, String hexColor) {
        float d = badge.getResources().getDisplayMetrics().density;
        int bg = resolveAccentColor(badge.getContext(), hexColor, Color.parseColor("#C07F5A"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(bg);
        drawable.setCornerRadius(4f * d);
        badge.setBackground(drawable);
        badge.setTextColor(contrastTextColor(bg));
        badge.setText(title != null ? title : "Subject");
    }

    public static void styleSubjectBar(View bar, String hexColor) {
        float d = bar.getResources().getDisplayMetrics().density;
        int color = resolveAccentColor(bar.getContext(), hexColor, Color.parseColor("#C07F5A"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(2f * d);
        bar.setBackground(drawable);
    }

    public static void styleTopBand(View band, String hexColor) {
        float d = band.getResources().getDisplayMetrics().density;
        int color = resolveAccentColor(band.getContext(), hexColor, Color.parseColor("#C07F5A"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        float r = 8f * d;
        drawable.setCornerRadii(new float[] { r, r, r, r, 0f, 0f, 0f, 0f });
        band.setBackground(drawable);
    }
}
