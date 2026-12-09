package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;

import com.hicesse.activerepetition.R;

/**
 * Custom Canvas 6-column histogram of 0-5 SM-2 ratings for the end-of-review summary card.
 * Uses semantic ?attr/arRate0..5 tokens and JetBrains Mono count labels.
 */
public class RatingDistributionBarView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint[] ratePaints = new Paint[6];
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint countPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final int[] counts = new int[6];

    public RatingDistributionBarView(Context context) {
        super(context);
        init(context);
    }

    public RatingDistributionBarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public RatingDistributionBarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(@NonNull Context context) {
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        DisplayMetrics dm = context.getResources().getDisplayMetrics();

        trackPaint.setStyle(Paint.Style.FILL);
        trackPaint.setColor(ThemeColors.resolve(context, R.attr.arContainerSoft));

        int[] rateAttrs = new int[] {
                R.attr.arRate0, R.attr.arRate1, R.attr.arRate2,
                R.attr.arRate3, R.attr.arRate4, R.attr.arRate5
        };
        for (int i = 0; i < 6; i++) {
            ratePaints[i] = new Paint(Paint.ANTI_ALIAS_FLAG);
            ratePaints[i].setStyle(Paint.Style.FILL);
            ratePaints[i].setColor(ThemeColors.resolve(context, rateAttrs[i]));
        }

        Typeface mono = loadFontSafe(context, R.font.jetbrains_mono_semibold, Typeface.MONOSPACE);
        Typeface dmMed = loadFontSafe(context, R.font.dm_sans_medium, Typeface.SANS_SERIF);

        countPaint.setTextAlign(Paint.Align.CENTER);
        countPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11f, dm));
        countPaint.setColor(ThemeColors.resolve(context, R.attr.arTextPrimary));
        countPaint.setTypeface(mono);

        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11f, dm));
        labelPaint.setColor(ThemeColors.resolve(context, R.attr.arTextSecondary));
        labelPaint.setTypeface(dmMed);

        setContentDescription(context.getString(R.string.stats_rating_dist_empty_cd));
    }

    private Typeface loadFontSafe(Context context, int fontRes, Typeface fallback) {
        if (isInEditMode()) return fallback;
        try {
            Typeface tf = ResourcesCompat.getFont(context, fontRes);
            return tf != null ? tf : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    public void setRatingCounts(@Nullable int[] ratingCounts) {
        int total = 0;
        for (int i = 0; i < 6; i++) {
            counts[i] = (ratingCounts != null && i < ratingCounts.length) ? Math.max(0, ratingCounts[i]) : 0;
            total += counts[i];
        }
        if (total == 0) {
            setContentDescription(getContext().getString(R.string.stats_rating_dist_empty_cd));
        } else {
            setContentDescription(getContext().getString(
                    R.string.stats_rating_dist_cd,
                    counts[0], counts[1], counts[2], counts[3], counts[4], counts[5]
            ));
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int padL = getPaddingLeft();
        int padT = getPaddingTop();
        int w = getWidth() - padL - getPaddingRight();
        int h = getHeight() - padT - getPaddingBottom();
        if (w <= 0 || h <= 0) return;

        float d = getResources().getDisplayMetrics().density;
        float topReserve = countPaint.getTextSize() + 4f * d;
        float bottomReserve = labelPaint.getTextSize() + 6f * d;
        float barTop = padT + topReserve;
        float barBottom = padT + h - bottomReserve;
        float maxBarH = Math.max(8f * d, barBottom - barTop);

        int maxCount = 1;
        for (int c : counts) {
            if (c > maxCount) maxCount = c;
        }

        float slotW = w / 6f;
        float barW = Math.min(34f * d, slotW * 0.62f);
        float radius = Math.min(10f * d, barW / 2f);

        for (int i = 0; i < 6; i++) {
            float cx = padL + slotW * (i + 0.5f);
            float left = cx - barW / 2f;
            float right = cx + barW / 2f;

            rect.set(left, barTop, right, barBottom);
            canvas.drawRoundRect(rect, radius, radius, trackPaint);

            if (counts[i] > 0) {
                float fillH = Math.max(8f * d, maxBarH * (counts[i] / (float) maxCount));
                rect.set(left, barBottom - fillH, right, barBottom);
                canvas.drawRoundRect(rect, radius, radius, ratePaints[i]);
                canvas.drawText(String.valueOf(counts[i]), cx, barBottom - fillH - 4f * d, countPaint);
            }

            canvas.drawText(String.valueOf(i), cx, padT + h - 2f * d, labelPaint);
        }
    }
}
