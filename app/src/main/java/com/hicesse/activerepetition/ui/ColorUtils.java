package com.hicesse.activerepetition.ui;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

/**
 * Subject color utilities with WCAG YIQ contrast calculation.
 */
public final class ColorUtils {

    // Curated archival ink & bookcloth subject palette (high legibility on warm paper)
    public static final String[] SUBJECT_COLORS = new String[] {
            "#1B4332", // Spruce
            "#C84B31", // Vermilion
            "#2B59C3", // Cobalt Ink
            "#9A6B2F", // Ochre Brass
            "#6D3B7B", // Plum Ledger
            "#2A7B76", // Slate Teal
            "#B5446E", // Mulberry
            "#4A5568"  // Graphite
    };

    private ColorUtils() {}

    public static int parseSafeColor(String hex, int fallback) {
        if (hex == null || hex.trim().isEmpty()) return fallback;
        try {
            return Color.parseColor(hex.trim());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    public static int contrastTextColor(int bgColor) {
        int r = Color.red(bgColor);
        int g = Color.green(bgColor);
        int b = Color.blue(bgColor);
        double yiq = (r * 299.0 + g * 587.0 + b * 114.0) / 1000.0;
        return yiq >= 150.0 ? Color.parseColor("#18181B") : Color.parseColor("#FFFDF9");
    }

    public static void styleSubjectTag(TextView badge, String title, String hexColor) {
        float d = badge.getResources().getDisplayMetrics().density;
        int bg = parseSafeColor(hexColor, Color.parseColor("#1B4332"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(bg);
        drawable.setCornerRadius(4f * d);
        badge.setBackground(drawable);
        badge.setTextColor(contrastTextColor(bg));
        badge.setText(title != null ? title : "Subject");
    }

    public static void styleSubjectBar(View bar, String hexColor) {
        float d = bar.getResources().getDisplayMetrics().density;
        int color = parseSafeColor(hexColor, Color.parseColor("#1B4332"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(2f * d);
        bar.setBackground(drawable);
    }

    public static void styleTopBand(View band, String hexColor) {
        float d = band.getResources().getDisplayMetrics().density;
        int color = parseSafeColor(hexColor, Color.parseColor("#1B4332"));
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        float r = 8f * d;
        drawable.setCornerRadii(new float[] { r, r, r, r, 0f, 0f, 0f, 0f });
        band.setBackground(drawable);
    }
}
