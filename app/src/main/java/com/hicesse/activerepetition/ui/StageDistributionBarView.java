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
 * 4-stage card distribution bar for Subject divider tabs (New / Learning / Maturing / Mastered).
 *
 * Stage definitions (computed in-memory from already-loaded cards; zero extra Firestore reads):
 *  - New:      repetitions == 0
 *  - Learning: repetitions >= 1 and intervalDays < 6
 *  - Maturing: intervalDays >= 6 and intervalDays < 21
 *  - Mastered: intervalDays >= 21
 */
public class StageDistributionBarView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint[] stagePaints = new Paint[4];
    private final RectF rect = new RectF();
    private final int[] counts = new int[4];
    private final float[] segWidths = new float[4];

    public StageDistributionBarView(Context context) {
        super(context);
        init(context);
    }

    public StageDistributionBarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public StageDistributionBarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        trackPaint.setStyle(Paint.Style.FILL);
        trackPaint.setColor(ThemeColors.resolve(context, R.attr.arContainerSoft));

        int[] colorAttrs = new int[] {
                R.attr.arStageNew,
                R.attr.arStageLearning,
                R.attr.arStageMaturing,
                R.attr.arStageMastered
        };
        for (int i = 0; i < 4; i++) {
            stagePaints[i] = new Paint(Paint.ANTI_ALIAS_FLAG);
            stagePaints[i].setStyle(Paint.Style.FILL);
            stagePaints[i].setColor(ThemeColors.resolve(context, colorAttrs[i]));
        }
        setContentDescription(context.getString(R.string.copy_no_cards_yet_cd));
    }

    public void setDistribution(int newCount, int learningCount, int maturingCount, int masteredCount) {
        counts[0] = Math.max(0, newCount);
        counts[1] = Math.max(0, learningCount);
        counts[2] = Math.max(0, maturingCount);
        counts[3] = Math.max(0, masteredCount);

        int total = counts[0] + counts[1] + counts[2] + counts[3];
        if (total == 0) {
            setContentDescription(getContext().getString(R.string.copy_no_cards_yet_cd));
        } else {
            setContentDescription(getContext().getString(
                    R.string.stage_dist_cd_format,
                    counts[0], counts[1], counts[2], counts[3]));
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

        float top = padT;
        float bottom = padT + h;
        float endX = padL + w;
        float radius = h / 2f;
        rect.set(padL, top, endX, bottom);
        canvas.drawRoundRect(rect, radius, radius, trackPaint);

        int total = counts[0] + counts[1] + counts[2] + counts[3];
        if (total <= 0) return;

        int activeStages = 0;
        int lastActiveIndex = -1;
        for (int i = 0; i < 4; i++) {
            if (counts[i] > 0) {
                activeStages++;
                lastActiveIndex = i;
            }
        }
        if (activeStages == 0) return;

        float d = getResources().getDisplayMetrics().density;
        float gap = Math.min(2f * d, activeStages > 1 ? (w / (float) (activeStages * 4)) : 0f);
        float usableW = Math.max(0f, w - gap * Math.max(0, activeStages - 1));
        if (usableW <= 0f) return;

        // Ensure tiny stages stay visible as at least a circular dot while keeping total width == usableW.
        float minSegW = Math.min(h, usableW / activeStages);
        float bumpedExtra = 0f;
        float flexibleTotal = 0f;
        for (int i = 0; i < 4; i++) {
            if (counts[i] <= 0) {
                segWidths[i] = 0f;
                continue;
            }
            float raw = usableW * (counts[i] / (float) total);
            if (raw < minSegW) {
                segWidths[i] = minSegW;
                bumpedExtra += (minSegW - raw);
            } else {
                segWidths[i] = raw;
                flexibleTotal += (raw - minSegW);
            }
        }
        if (bumpedExtra > 0f && flexibleTotal > 0f) {
            float shrinkRatio = Math.min(1f, bumpedExtra / flexibleTotal);
            for (int i = 0; i < 4; i++) {
                if (segWidths[i] > minSegW) {
                    segWidths[i] -= (segWidths[i] - minSegW) * shrinkRatio;
                }
            }
        }

        float cursor = padL;
        for (int i = 0; i < 4; i++) {
            if (counts[i] <= 0) continue;
            float right = (i == lastActiveIndex) ? endX : Math.min(endX, cursor + segWidths[i]);
            if (right > cursor) {
                rect.set(cursor, top, right, bottom);
                canvas.drawRoundRect(rect, radius, radius, stagePaints[i]);
            }
            cursor = right + gap;
            if (cursor >= endX) break;
        }
    }
}
