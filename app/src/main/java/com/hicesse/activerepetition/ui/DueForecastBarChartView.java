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
import com.hicesse.activerepetition.domain.StatsCalculator;

/**
 * Custom Canvas 7-day due forecast column chart ([Today .. +6 days]).
 */
public class DueForecastBarChartView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint todayBarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint upcomingBarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint countPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private final int[] counts = new int[StatsCalculator.FORECAST_DAYS];
    private final String[] labels = new String[StatsCalculator.FORECAST_DAYS];

    public DueForecastBarChartView(Context context) {
        super(context);
        init(context);
    }

    public DueForecastBarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public DueForecastBarChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(@NonNull Context context) {
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        DisplayMetrics dm = context.getResources().getDisplayMetrics();

        trackPaint.setStyle(Paint.Style.FILL);
        trackPaint.setColor(ThemeColors.resolve(context, R.attr.arContainerSoft));

        todayBarPaint.setStyle(Paint.Style.FILL);
        todayBarPaint.setColor(ThemeColors.resolve(context, R.attr.arPrimary));

        upcomingBarPaint.setStyle(Paint.Style.FILL);
        upcomingBarPaint.setColor(ThemeColors.resolve(context, R.attr.arDividerStrong));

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

        for (int i = 0; i < labels.length; i++) {
            labels[i] = "";
        }
        setContentDescription(context.getString(R.string.stats_forecast_empty_cd));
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

    public void setForecast(@Nullable String[] forecastDates, @Nullable int[] forecastCounts) {
        int total = 0;
        for (int i = 0; i < StatsCalculator.FORECAST_DAYS; i++) {
            counts[i] = (forecastCounts != null && i < forecastCounts.length)
                    ? Math.max(0, forecastCounts[i])
                    : 0;
            total += counts[i];
            if (i == 0) {
                labels[i] = getContext().getString(R.string.stats_forecast_today_label);
            } else if (forecastDates != null && i < forecastDates.length && forecastDates[i] != null) {
                labels[i] = HumanCopyFormatter.formatShortWeekday(getContext(), forecastDates[i]);
            } else {
                labels[i] = "";
            }
        }
        if (total == 0) {
            setContentDescription(getContext().getString(R.string.stats_forecast_empty_cd));
        } else {
            setContentDescription(getContext().getString(
                    R.string.stats_forecast_cd, counts[0], total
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
        float topReserve = countPaint.getTextSize() + 6f * d;
        float bottomReserve = labelPaint.getTextSize() + 8f * d;
        float barTop = padT + topReserve;
        float barBottom = padT + h - bottomReserve;
        float maxBarH = Math.max(10f * d, barBottom - barTop);

        int maxCount = 1;
        int peakIdx = 0;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > maxCount) {
                maxCount = counts[i];
                peakIdx = i;
            }
        }
        int highlightIdx = counts[0] > 0 ? 0 : peakIdx;

        int n = StatsCalculator.FORECAST_DAYS;
        float slotW = w / (float) n;
        float barW = Math.min(34f * d, slotW * 0.62f);
        float radius = Math.min(14f * d, barW / 2f);

        for (int i = 0; i < n; i++) {
            float cx = padL + slotW * (i + 0.5f);
            float left = cx - barW / 2f;
            float right = cx + barW / 2f;

            rect.set(left, barTop, right, barBottom);
            canvas.drawRoundRect(rect, radius, radius, trackPaint);

            if (counts[i] > 0) {
                float fillH = Math.max(10f * d, maxBarH * (counts[i] / (float) maxCount));
                rect.set(left, barBottom - fillH, right, barBottom);
                canvas.drawRoundRect(rect, radius, radius, i == highlightIdx ? todayBarPaint : upcomingBarPaint);
                canvas.drawText(String.valueOf(counts[i]), cx, barBottom - fillH - 4f * d, countPaint);
            } else {
                canvas.drawText("0", cx, barBottom - 4f * d, countPaint);
            }

            String label = labels[i];
            float baseLabelSize = labelPaint.getTextSize();
            float maxLabelW = Math.max(8f * d, slotW - 4f * d);
            float measuredW = labelPaint.measureText(label);
            if (measuredW > maxLabelW && measuredW > 0f) {
                labelPaint.setTextSize(Math.max(8f * d, baseLabelSize * (maxLabelW / measuredW)));
            }
            canvas.drawText(label, cx, padT + h - 2f * d, labelPaint);
            labelPaint.setTextSize(baseLabelSize);
        }
    }
}
