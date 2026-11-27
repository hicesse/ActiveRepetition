package com.hicesse.activerepetition.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.hicesse.activerepetition.R;

/**
 * Custom segmented tick-bar progress indicator for The Card Catalog review desk.
 * Renders distinct completed, active, and remaining rounded ticks (auto-scaling for large decks).
 */
public class SegmentedTickBarView extends View {

    private final Paint completedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint remainingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private int totalSteps = 1;
    private int currentStep = 1; // 1-based index of card currently shown

    public SegmentedTickBarView(Context context) {
        super(context);
        init(context);
    }

    public SegmentedTickBarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SegmentedTickBarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        completedPaint.setStyle(Paint.Style.FILL);
        completedPaint.setColor(ContextCompat.getColor(context, R.color.ar_primary));

        activePaint.setStyle(Paint.Style.FILL);
        activePaint.setColor(ContextCompat.getColor(context, R.color.ar_text_primary));

        remainingPaint.setStyle(Paint.Style.FILL);
        remainingPaint.setColor(ContextCompat.getColor(context, R.color.ar_pip_inactive));
    }

    public void setProgress(int currentStep, int totalSteps) {
        this.totalSteps = Math.max(1, totalSteps);
        this.currentStep = Math.max(0, Math.min(currentStep, this.totalSteps));
        setContentDescription("Card " + this.currentStep + " of " + this.totalSteps);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth() - getPaddingLeft() - getPaddingRight();
        int h = getHeight() - getPaddingTop() - getPaddingBottom();
        if (w <= 0 || h <= 0) return;

        float d = getResources().getDisplayMetrics().density;
        float startX = getPaddingLeft();
        float centerY = getPaddingTop() + h / 2f;

        // Above 24 cards, render 24 proportional ticks so ticks stay crisp and legible.
        int visualCount = Math.min(totalSteps, 24);
        int completedCount;
        int activeIndex;
        if (totalSteps <= 24) {
            completedCount = Math.max(0, currentStep - 1);
            activeIndex = currentStep - 1;
        } else {
            float fraction = (currentStep - 1) / (float) totalSteps;
            completedCount = Math.round(fraction * visualCount);
            activeIndex = Math.min(visualCount - 1, completedCount);
        }

        float gap = visualCount > 14 ? 3f * d : 5f * d;
        float totalGap = gap * Math.max(0, visualCount - 1);
        float segWidth = Math.max(3f * d, (w - totalGap) / visualCount);
        float normalH = Math.min(h, 4.5f * d);
        float activeH = Math.min(h, 7f * d);

        for (int i = 0; i < visualCount; i++) {
            float left = startX + i * (segWidth + gap);
            float right = Math.min(startX + w, left + segWidth);
            boolean isActive = (i == activeIndex && currentStep > 0);
            boolean isCompleted = (i < completedCount);

            float segH = isActive ? activeH : normalH;
            float radius = segH / 2f;
            rect.set(left, centerY - segH / 2f, right, centerY + segH / 2f);

            Paint paint = isActive ? activePaint : (isCompleted ? completedPaint : remainingPaint);
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
    }
}
