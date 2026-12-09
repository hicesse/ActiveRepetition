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

import java.util.ArrayList;
import java.util.List;

/**
 * Custom Canvas 12-week x 7-day Mon-Sun review activity heatmap.
 */
public class ReviewHeatmapView extends View {

    private static final int[] MARKER_ROWS = new int[] { 0, 2, 4 };

    private final String[] markerLetters = new String[] { "M", "W", "F" };
    private final Paint[] levelPaints = new Paint[5];
    private final Paint futurePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint todayStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dayLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cellRect = new RectF();
    private final List<StatsCalculator.HeatmapDay> days = new ArrayList<>();

    public ReviewHeatmapView(Context context) {
        super(context);
        init(context);
    }

    public ReviewHeatmapView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public ReviewHeatmapView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(@NonNull Context context) {
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        DisplayMetrics dm = context.getResources().getDisplayMetrics();

        int bgSoft = ThemeColors.resolve(context, R.attr.arContainerSoft);
        int amber = ThemeColors.resolve(context, R.attr.arAccent);
        int coral = ThemeColors.resolve(context, R.attr.arPrimary);
        int[] levelColors = new int[] {
                bgSoft,
                androidx.core.graphics.ColorUtils.blendARGB(bgSoft, amber, 0.34f),
                androidx.core.graphics.ColorUtils.blendARGB(bgSoft, amber, 0.62f),
                androidx.core.graphics.ColorUtils.blendARGB(amber, coral, 0.72f),
                coral
        };
        for (int i = 0; i < 5; i++) {
            levelPaints[i] = new Paint(Paint.ANTI_ALIAS_FLAG);
            levelPaints[i].setStyle(Paint.Style.FILL);
            levelPaints[i].setColor(levelColors[i]);
        }

        futurePaint.setStyle(Paint.Style.FILL);
        futurePaint.setColor(ThemeColors.resolve(context, R.attr.arDivider));
        futurePaint.setAlpha(70);

        todayStrokePaint.setStyle(Paint.Style.STROKE);
        todayStrokePaint.setStrokeWidth(1.5f * dm.density);
        todayStrokePaint.setColor(ThemeColors.resolve(context, R.attr.arTextPrimary));

        dayLabelPaint.setTextAlign(Paint.Align.LEFT);
        dayLabelPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10f, dm));
        dayLabelPaint.setColor(ThemeColors.resolve(context, R.attr.arTextMuted));
        dayLabelPaint.setTypeface(loadFontSafe(context, R.font.dm_sans_medium, Typeface.SANS_SERIF));

        markerLetters[0] = context.getString(R.string.calendar_weekday_mon_short);
        markerLetters[1] = context.getString(R.string.calendar_weekday_wed_short);
        markerLetters[2] = context.getString(R.string.calendar_weekday_fri_short);

        setContentDescription(context.getString(R.string.stats_heatmap_cd, 0, 0));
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

    public void setHeatmapData(
            @Nullable List<StatsCalculator.HeatmapDay> heatmapDays,
            int activeDays,
            int totalReviews
    ) {
        days.clear();
        if (heatmapDays != null) {
            days.addAll(heatmapDays);
        }
        setContentDescription(getContext().getString(R.string.stats_heatmap_cd, activeDays, totalReviews));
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
        float labelColW = 18f * d;
        float gridW = Math.max(0f, w - labelColW);
        int cols = StatsCalculator.HEATMAP_WEEKS;
        int rows = 7;

        float gap = 3f * d;
        float cellW = (gridW - gap * (cols - 1)) / cols;
        float cellH = (h - gap * (rows - 1)) / rows;
        float cellSize = Math.max(4f * d, Math.min(cellW, cellH));
        float usedGridW = cols * cellSize + (cols - 1) * gap;
        float startX = padL + labelColW + Math.max(0f, (gridW - usedGridW) / 2f);
        float usedGridH = rows * cellSize + (rows - 1) * gap;
        float startY = padT + Math.max(0f, (h - usedGridH) / 2f);
        float radius = Math.min(5f * d, cellSize * 0.30f);

        // Draw M, W, F row markers for orientation
        Paint.FontMetrics fm = dayLabelPaint.getFontMetrics();
        float textOffset = -(fm.ascent + fm.descent) / 2f;
        for (int m = 0; m < MARKER_ROWS.length; m++) {
            float cy = startY + MARKER_ROWS[m] * (cellSize + gap) + cellSize / 2f;
            canvas.drawText(markerLetters[m], padL, cy + textOffset, dayLabelPaint);
        }

        for (int c = 0; c < cols; c++) {
            for (int r = 0; r < rows; r++) {
                int idx = c * 7 + r;
                float left = startX + c * (cellSize + gap);
                float top = startY + r * (cellSize + gap);
                cellRect.set(left, top, left + cellSize, top + cellSize);

                if (idx >= days.size()) {
                    canvas.drawRoundRect(cellRect, radius, radius, levelPaints[0]);
                    continue;
                }
                StatsCalculator.HeatmapDay day = days.get(idx);
                if (day.isFuture) {
                    canvas.drawRoundRect(cellRect, radius, radius, futurePaint);
                } else {
                    int lvl = Math.max(0, Math.min(4, day.level));
                    canvas.drawRoundRect(cellRect, radius, radius, levelPaints[lvl]);
                    if (day.isToday) {
                        canvas.drawRoundRect(cellRect, radius, radius, todayStrokePaint);
                    }
                }
            }
        }
    }
}
