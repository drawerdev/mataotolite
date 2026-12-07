package io.github.drawerdev.musicplayer.lite.ui.widget;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Small lightning bolt, for fonts that lack U+26A1 (Android 2.x). */
public class BoltDrawable extends Drawable {
    // Zig-zag polygon in unit coordinates (x 0..0.6, y 0..1).
    private static final float[] PTS = {
        0.36f, 0.00f,
        0.00f, 0.56f,
        0.25f, 0.56f,
        0.16f, 1.00f,
        0.60f, 0.40f,
        0.34f, 0.40f,
        0.46f, 0.00f
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int color;

    public BoltDrawable(int color) {
        this.color = color;
        paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);
    }

    public int getColor() {
        return color;
    }

    @Override
    protected void onBoundsChange(Rect b) {
        path.reset();
        float h = b.height();
        float sx = h; // unit x is already in 0..0.6 of height
        for (int i = 0; i < PTS.length; i += 2) {
            float x = b.left + PTS[i] * sx;
            float y = b.top + PTS[i + 1] * h;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.drawPath(path, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        paint.setColorFilter(cf);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
