package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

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

    private int doneCount = 0;
    private int totalCount = 0;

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
        float numSp = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f, dm);
        float capSp = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10f, dm);

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setStrokeWidth(7f * d);
        trackPaint.setColor(ContextCompat.getColor(context, R.color.ar_divider_strong));
        trackPaint.setAlpha(110);

        fillPaint.setStyle(Paint.Style.STROKE);
        fillPaint.setStrokeCap(Paint.Cap.ROUND);
        fillPaint.setStrokeWidth(7f * d);
        fillPaint.setColor(ContextCompat.getColor(context, R.color.ar_primary));

        Typeface mono = ResourcesCompat.getFont(context, R.font.jetbrains_mono_semibold);
        numeralPaint.setTextAlign(Paint.Align.CENTER);
        numeralPaint.setTextSize(Math.min(18f * d, numSp));
        numeralPaint.setColor(ContextCompat.getColor(context, R.color.ar_text_primary));
        if (mono != null) numeralPaint.setTypeface(mono);

        Typeface sans = ResourcesCompat.getFont(context, R.font.dm_sans_regular);
        captionPaint.setTextAlign(Paint.Align.CENTER);
        captionPaint.setTextSize(Math.min(12f * d, capSp));
        captionPaint.setColor(ContextCompat.getColor(context, R.color.ar_text_muted));
        if (sans != null) captionPaint.setTypeface(sans);
    }

    public void setProgress(int done, int total) {
        this.doneCount = Math.max(0, done);
        this.totalCount = Math.max(0, total);
        setContentDescription(doneCount + " of " + totalCount + " cards done today");
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        int size = Math.min(w, h);
        if (size <= 0) return;

        float stroke = trackPaint.getStrokeWidth();
        float pad = stroke / 2f + 3f;
        float left = (w - size) / 2f + pad;
        float top = (h - size) / 2f + pad;
        float right = left + size - 2f * pad;
        float bottom = top + size - 2f * pad;
        arcBounds.set(left, top, right, bottom);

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

        float d = getResources().getDisplayMetrics().density;
        float cx = w / 2f;
        float cy = h / 2f;
        String ratioText = totalCount > 0 ? (doneCount + "/" + totalCount) : String.valueOf(doneCount);
        Paint.FontMetrics numFm = numeralPaint.getFontMetrics();
        float numY = cy - (numFm.ascent + numFm.descent) / 2f - (5f * d);
        canvas.drawText(ratioText, cx, numY, numeralPaint);

        float capY = numY + numeralPaint.getTextSize() * 0.85f + (2f * d);
        canvas.drawText("done", cx, capY, captionPaint);
    }
}
