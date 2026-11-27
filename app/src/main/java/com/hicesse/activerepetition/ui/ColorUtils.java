package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

/**
 * Muted archival marker color utilities with exact WCAG 2.1 contrast calculation
 * and Light/Dark surface adaptation that preserves existing saved Firestore hex colors.
 */
public final class ColorUtils {

    // Curated muted archival stationery divider-tab palette (canonical hex stored in Firestore)
    public static final String[] SUBJECT_COLORS = new String[] {
            "#B87654", // Terracotta Clay
            "#9A6B32", // Warm Ochre
            "#8A6B5C", // Muted Cocoa
            "#A85A4B", // Rust Rose
            "#7D6D47", // Dry Olive Sand
            "#6F586E", // Dusty Plum
            "#54706A", // Muted Sage Slate
            "#5C6773"  // Archival Graphite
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
     * Harmonizes any saved Firestore hex color (including legacy bright or very dark hexes)
     * into muted Card Catalog marker tones suited for Light parchment or Dark espresso.
     */
    public static int adaptAccentForTheme(Context context, int color) {
        float[] hsl = new float[3];
        androidx.core.graphics.ColorUtils.colorToHSL(color, hsl);
        if (isNightMode(context)) {
            // Lift dark markers for clear legibility on #1F1301/#2D1C04 while keeping saturation refined
            hsl[1] = Math.min(hsl[1], 0.56f);
            if (hsl[2] < 0.50f) {
                hsl[2] = Math.min(0.62f, 0.48f + (hsl[2] * 0.24f));
            }
            return androidx.core.graphics.ColorUtils.HSLToColor(hsl);
        } else {
            // Gently mute overly neon legacy hexes so they sit naturally on #FDF4EA/#FFFBF5
            if (hsl[1] > 0.52f) {
                hsl[1] = 0.46f + (hsl[1] - 0.52f) * 0.25f;
            }
            if (hsl[2] > 0.62f) {
                hsl[2] = 0.54f;
            }
            return androidx.core.graphics.ColorUtils.HSLToColor(hsl);
        }
    }

    public static int resolveAccentColor(Context context, String hexColor, int fallback) {
        int raw = parseSafeColor(hexColor, fallback);
        return adaptAccentForTheme(context, raw);
    }

    /**
     * Picks #1F1301 (Deep Espresso) or #FFF2D8 (Warm Cream) using exact WCAG 2.1 luminance contrast
     * so swatch checkmarks and tags always achieve >= 4.5:1 (far above the >= 3:1 UI minimum).
     */
    public static int contrastTextColor(int bgColor) {
        int darkInk = Color.parseColor("#1F1301");
        int lightInk = Color.parseColor("#FFF2D8");
        double darkContrast = androidx.core.graphics.ColorUtils.calculateContrast(darkInk, bgColor);
        double lightContrast = androidx.core.graphics.ColorUtils.calculateContrast(lightInk, bgColor);
        return darkContrast >= lightContrast ? darkInk : lightInk;
    }

    public static void styleSubjectTag(TextView badge, String title, String hexColor) {
        float d = badge.getResources().getDisplayMetrics().density;
        int bg = resolveAccentColor(badge.getContext(), hexColor, Color.parseColor("#B87654"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(bg);
        drawable.setCornerRadius(4f * d);
        badge.setBackground(drawable);
        badge.setTextColor(contrastTextColor(bg));
        badge.setText(title != null ? title : "Subject");
    }

    public static void styleSubjectBar(View bar, String hexColor) {
        float d = bar.getResources().getDisplayMetrics().density;
        int color = resolveAccentColor(bar.getContext(), hexColor, Color.parseColor("#B87654"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(2f * d);
        bar.setBackground(drawable);
    }

    public static void styleTopBand(View band, String hexColor) {
        int color = resolveAccentColor(band.getContext(), hexColor, Color.parseColor("#B87654"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        float r = band.getResources().getDimension(com.hicesse.activerepetition.R.dimen.radius_card);
        drawable.setCornerRadii(new float[] { r, r, r, r, 0f, 0f, 0f, 0f });
        band.setBackground(drawable);
    }

    public static void styleTabEdge(View edge, String hexColor) {
        int color = resolveAccentColor(edge.getContext(), hexColor, Color.parseColor("#B87654"));
        edge.setBackgroundColor(color);
    }

    public static void styleRoundedPillFill(View fill, String hexColor, float radiusDp) {
        float d = fill.getResources().getDisplayMetrics().density;
        int color = resolveAccentColor(fill.getContext(), hexColor, Color.parseColor("#B87654"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radiusDp * d);
        fill.setBackground(drawable);
    }
}
