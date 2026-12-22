package io.github.drawerdev.musicplayer.lite.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

/** The playback progress drawn as an arc along the rim of the desk clock disc. */
public final class DeskArcView extends View {

    private final Paint donePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint restPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final Rect dirty = new Rect();
    private float start = 0f;
    private float sweep = 0f;
    private float fraction = 0f;
    private int doneTenths = 0;

    public DeskArcView(Context context) {
        super(context);
        float stroke = 4f * context.getResources().getDisplayMetrics().density;
        donePaint.setStyle(Paint.Style.STROKE);
        donePaint.setStrokeCap(Paint.Cap.BUTT);
        donePaint.setStrokeWidth(stroke);
        restPaint.set(donePaint);
    }

    /** Angles in degrees as in Canvas.drawArc; the arc is midAngle plus and minus halfAngle. */
    public void setArc(float cx, float cy, float r, float midAngle, float halfAngle) {
        oval.set(cx - r, cy - r, cx + r, cy + r);
        start = midAngle - halfAngle;
        sweep = 2f * halfAngle;
        float pad = donePaint.getStrokeWidth();
        // Bounds of the arc: the end points plus the outermost point at midAngle.
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (int i = 0; i <= 2; i++) {
            double a = Math.toRadians(start + sweep * i / 2f);
            float x = cx + r * (float) Math.cos(a);
            float y = cy + r * (float) Math.sin(a);
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
        }
        dirty.set((int) (minX - pad), (int) (minY - pad), (int) (maxX + pad) + 1, (int) (maxY + pad) + 1);
        doneTenths = Math.round(fraction * sweep * 10f);
        invalidate();
    }

    public void setColors(int done, int rest) {
        if (donePaint.getColor() != done || restPaint.getColor() != rest) {
            donePaint.setColor(done);
            restPaint.setColor(rest);
            invalidate();
        }
    }

    public void setFraction(float value) {
        fraction = Math.max(0f, Math.min(1f, value));
        int tenths = Math.round(fraction * sweep * 10f);
        if (tenths != doneTenths) {
            doneTenths = tenths;
            invalidate(dirty);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float done = Math.min(sweep, doneTenths / 10f);
        if (done > 0f) canvas.drawArc(oval, start, done, false, donePaint);
        if (sweep - done > 0f) canvas.drawArc(oval, start + done, sweep - done, false, restPaint);
    }
}
