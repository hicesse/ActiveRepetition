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
        trackPaint.setStyle(Paint.Style.FILL);
        trackPaint.setColor(ContextCompat.getColor(context, R.color.ar_container_soft));

        int[] colorRes = new int[] {
                R.color.ar_stage_new,
                R.color.ar_stage_learning,
                R.color.ar_stage_maturing,
                R.color.ar_stage_mastered
        };
        for (int i = 0; i < 4; i++) {
            stagePaints[i] = new Paint(Paint.ANTI_ALIAS_FLAG);
            stagePaints[i].setStyle(Paint.Style.FILL);
            stagePaints[i].setColor(ContextCompat.getColor(context, colorRes[i]));
        }
    }

    public void setDistribution(int newCount, int learningCount, int maturingCount, int masteredCount) {
        counts[0] = Math.max(0, newCount);
        counts[1] = Math.max(0, learningCount);
        counts[2] = Math.max(0, maturingCount);
        counts[3] = Math.max(0, masteredCount);

        int total = counts[0] + counts[1] + counts[2] + counts[3];
        if (total == 0) {
            setContentDescription("No cards yet");
        } else {
            setContentDescription(counts[0] + " new, " + counts[1] + " learning, "
                    + counts[2] + " maturing, " + counts[3] + " mastered");
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float radius = h / 2f;
        rect.set(0f, 0f, w, h);
        canvas.drawRoundRect(rect, radius, radius, trackPaint);

        int total = counts[0] + counts[1] + counts[2] + counts[3];
        if (total <= 0) return;

        int activeStages = 0;
        for (int c : counts) {
            if (c > 0) activeStages++;
        }

        float d = getResources().getDisplayMetrics().density;
        float gap = 2f * d;
        float usableW = Math.max(0f, w - gap * Math.max(0, activeStages - 1));
        float cursor = 0f;

        for (int i = 0; i < 4; i++) {
            if (counts[i] <= 0) continue;
            float segW = Math.max(h, usableW * (counts[i] / (float) total));
            float right = Math.min(w, cursor + segW);
            rect.set(cursor, 0f, right, h);
            canvas.drawRoundRect(rect, radius, radius, stagePaints[i]);
            cursor = right + gap;
        }
    }
}
