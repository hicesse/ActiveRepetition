package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.FontRes;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.hicesse.activerepetition.R;

/**
 * Custom 250-degree rounded daily progress arc for The Card Catalog Home hero.
 * Displays JetBrains Mono completion ratio ("3/4") inside a warm stationery ring.
 */
public class DailyProgressArcView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint numeralPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint captionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private boolean onDarkHero = false;
    private float baseNumeralSizePx;
    private int doneCount = 0;
    private int totalCount = 0;
    private String ratioText = "0";
    private String captionText = "done";

    public DailyProgressArcView(Context context) {
        super(context);
        init(context);
    }

    public DailyProgressArcView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public DailyProgressArcView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        android.util.DisplayMetrics dm = context.getResources().getDisplayMetrics();
        float d = dm.density;
        float numSp = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f, dm);
        float capSp = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10f, dm);

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setStrokeWidth(8.5f * d);
        trackPaint.setColor(ThemeColors.resolve(context, R.attr.arDividerStrong));
        trackPaint.setAlpha(140);

        fillPaint.setStyle(Paint.Style.STROKE);
        fillPaint.setStrokeCap(Paint.Cap.ROUND);
        fillPaint.setStrokeWidth(8.5f * d);
        fillPaint.setColor(ThemeColors.resolve(context, R.attr.arPrimary));

        baseNumeralSizePx = Math.min(18f * d, numSp);
        numeralPaint.setTextAlign(Paint.Align.CENTER);
        numeralPaint.setTextSize(baseNumeralSizePx);
        numeralPaint.setColor(ThemeColors.resolve(context, R.attr.arTextPrimary));
        numeralPaint.setTypeface(loadFontSafe(context, R.font.jetbrains_mono_semibold, Typeface.MONOSPACE));

        captionPaint.setTextAlign(Paint.Align.CENTER);
        captionPaint.setTextSize(Math.min(12f * d, capSp));
        captionPaint.setColor(ThemeColors.resolve(context, R.attr.arTextMuted));
        captionPaint.setTypeface(loadFontSafe(context, R.font.dm_sans_regular, Typeface.SANS_SERIF));

        captionText = context.getString(R.string.home_ring_caption_done);
        setContentDescription(context.getString(R.string.home_ring_empty_cd));
    }

    private Typeface loadFontSafe(Context context, @FontRes int fontRes, Typeface fallback) {
        if (isInEditMode()) {
            return fallback;
        }
        try {
            Typeface tf = ResourcesCompat.getFont(context, fontRes);
            return tf != null ? tf : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    public void setOnDarkHero(boolean onDarkHero) {
        if (this.onDarkHero == onDarkHero) return;
        this.onDarkHero = onDarkHero;
        if (onDarkHero) {
            trackPaint.setColor(0x55FFFFFF);
            fillPaint.setColor(0xFFFF6432);
            numeralPaint.setColor(0xFFFFFFFF);
            captionPaint.setColor(0xCCFFFFFF);
        } else {
            trackPaint.setColor(ThemeColors.resolve(getContext(), R.attr.arDividerStrong));
            trackPaint.setAlpha(140);
            fillPaint.setColor(ThemeColors.resolve(getContext(), R.attr.arPrimary));
            numeralPaint.setColor(ThemeColors.resolve(getContext(), R.attr.arTextPrimary));
            captionPaint.setColor(ThemeColors.resolve(getContext(), R.attr.arTextMuted));
        }
        invalidate();
    }

    public void setProgress(int done, int total) {
        int safeDone = Math.max(0, done);
        int safeTotal = Math.max(0, total);
        int remaining = Math.max(0, safeTotal - safeDone);
        setProgress(HomeDailyProgress.compute(safeDone, remaining, 0));
    }

    public void setProgress(@Nullable HomeDailyProgress progress) {
        HomeDailyProgress safe = progress != null ? progress : HomeDailyProgress.compute(0, 0, 0);
        this.doneCount = safe.done;
        this.totalCount = safe.total;
        this.ratioText = safe.getRatioLabel();
        setContentDescription(safe.getRingContentDescription(getContext()));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int padL = getPaddingLeft();
        int padT = getPaddingTop();
        int w = getWidth() - padL - getPaddingRight();
        int h = getHeight() - padT - getPaddingBottom();
        int size = Math.min(w, h);
        if (size <= 0) return;

        float d = getResources().getDisplayMetrics().density;
        float stroke = trackPaint.getStrokeWidth();
        float pad = stroke / 2f + (2f * d);
        float innerSpan = size - 2f * pad;
        if (innerSpan <= 0f) return;

        float left = padL + (w - size) / 2f + pad;
        float top = padT + (h - size) / 2f + pad;
        arcBounds.set(left, top, left + innerSpan, top + innerSpan);

        float startAngle = 145f;
        float totalSweep = 250f;
        canvas.drawArc(arcBounds, startAngle, totalSweep, false, trackPaint);

        float fraction;
        if (totalCount <= 0) {
            fraction = doneCount > 0 ? 1f : 0f;
        } else {
            fraction = Math.min(1f, doneCount / (float) totalCount);
        }

        if (fraction > 0f) {
            canvas.drawArc(arcBounds, startAngle, Math.max(8f, totalSweep * fraction), false, fillPaint);
        }

        float cx = padL + w / 2f;
        float cy = padT + h / 2f;
        float maxTextWidth = Math.max(1f, (innerSpan - stroke) * 0.84f);
        numeralPaint.setTextSize(baseNumeralSizePx);
        float measured = numeralPaint.measureText(ratioText);
        if (measured > maxTextWidth && measured > 0f) {
            numeralPaint.setTextSize(Math.max(10f * d, baseNumeralSizePx * (maxTextWidth / measured)));
        }

        Paint.FontMetrics numFm = numeralPaint.getFontMetrics();
        float numY = cy - (numFm.ascent + numFm.descent) / 2f - (5f * d);
        canvas.drawText(ratioText, cx, numY, numeralPaint);

        float capY = numY + numeralPaint.getTextSize() * 0.85f + (2f * d);
        canvas.drawText(captionText, cx, capY, captionPaint);
    }
}
