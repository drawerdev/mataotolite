package io.github.drawerdev.musicplayer.lite.ui.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.SystemClock;
import android.view.View;
import io.github.drawerdev.musicplayer.lite.ui.ImageLoader;
import io.github.drawerdev.musicplayer.lite.ui.Theme;

/**
 * Pre-composited circular CD artwork disc using BitmapShader + offscreen Bitmap
 * (zero Canvas.clipPath, zero per-frame allocation, zero idle invalidation).
 */
public final class DiscView extends View {

    private final Paint drawPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;

    private Uri artUri;
    private String fallbackTitle = "";
    private Typeface lightFont;
    private int preferredArtPx = 0;
    private Bitmap rawArt;
    private Bitmap compositedDisc;
    private int compositedSize = 0;
    private int accentColor = Theme.DEFAULT_ACCENT;
    private boolean isPlaying = false;
    private boolean rotationEnabled = false;
    private boolean halfPeekRight = false;
    private boolean halfPeekBottom = false;

    private float angleDeg = 0f;
    private long lastTickUptime = 0L;
    private boolean attached = false;

    public DiscView(Context context) {
        super(context);
        this.density = context.getResources().getDisplayMetrics().density;
        borderPaint.setStyle(Paint.Style.STROKE);
    }

    public void setLightFont(Typeface tf) {
        this.lightFont = tf;
    }

    public void setPreferredArtPx(int px) {
        this.preferredArtPx = Math.max(0, px);
    }

    public void setHalfPeekRight(boolean enabled) {
        if (this.halfPeekRight != enabled) {
            this.halfPeekRight = enabled;
            invalidate();
        }
    }

    public void setHalfPeekBottom(boolean enabled) {
        if (this.halfPeekBottom != enabled) {
            this.halfPeekBottom = enabled;
            invalidate();
        }
    }

    public void bind(Uri uri, int accentColor, boolean isPlaying, boolean rotationEnabled, ImageLoader loader) {
        bind(uri, "", accentColor, isPlaying, rotationEnabled, loader);
    }

    public void bind(Uri uri, String title, int accentColor, boolean isPlaying, boolean rotationEnabled, ImageLoader loader) {
        boolean needRecomposite = false;
        String safeTitle = title != null ? title : "";
        if (!this.fallbackTitle.equals(safeTitle)) {
            this.fallbackTitle = safeTitle;
            if (rawArt == null) needRecomposite = true;
        }
        if (this.accentColor != accentColor) {
            this.accentColor = accentColor;
            needRecomposite = true;
        }
        if (this.isPlaying != isPlaying) {
            this.isPlaying = isPlaying;
            needRecomposite = true;
        }
        this.rotationEnabled = rotationEnabled;

        boolean uriChanged = (uri == null ? this.artUri != null : !uri.equals(this.artUri));
        if (uriChanged) {
            this.artUri = uri;
            this.rawArt = null;
            needRecomposite = true;
            if (uri != null && loader != null) {
                final Uri expected = uri;
                int req = Math.max(preferredArtPx, Math.max(200, Math.min(512, Math.max(getWidth(), getHeight()))));
                loader.loadBitmap(uri, req, true, new ImageLoader.BitmapCallback() {
                    @Override
                    public void onBitmapLoaded(Bitmap bitmap) {
                        if (expected.equals(artUri)) {
                            rawArt = bitmap;
                            rebuildComposite();
                            invalidate();
                        }
                    }
                });
            }
        }

        if (needRecomposite) {
            rebuildComposite();
            invalidate();
        }
        updateRotationSchedule();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildComposite();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        if (compositedDisc == null && Math.min(getWidth(), getHeight()) > 4) {
            rebuildComposite();
        }
        lastTickUptime = SystemClock.uptimeMillis();
        updateRotationSchedule();
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        super.onDetachedFromWindow();
        recycleComposite();
    }

    private void updateRotationSchedule() {
        if (attached && isPlaying && rotationEnabled && getVisibility() == VISIBLE) {
            lastTickUptime = SystemClock.uptimeMillis();
            postInvalidateDelayed(33);
        }
    }

    private void recycleComposite() {
        if (compositedDisc != null && !compositedDisc.isRecycled()) {
            compositedDisc.recycle();
        }
        compositedDisc = null;
        compositedSize = 0;
    }

    private void rebuildComposite() {
        int size = Math.min(getWidth(), getHeight());
        if (size <= 4) return;
        recycleComposite();

        Bitmap out;
        try {
            out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError oom) {
            return;
        }
        Canvas c = new Canvas(out);
        float cx = size * 0.5f;
        float cy = size * 0.5f;
        float rimStrokePx = (size >= 90 * density)
                ? (isPlaying ? 3.5f * density : density)
                : (isPlaying ? 2f * density : density);
        float outerR = size * 0.5f - Math.max(2f, rimStrokePx * 0.6f);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (rawArt != null && !rawArt.isRecycled()) {
            BitmapShader shader = new BitmapShader(rawArt, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            float bw = rawArt.getWidth();
            float bh = rawArt.getHeight();
            float scale = Math.max(size / Math.max(1f, bw), size / Math.max(1f, bh));
            float dx = (size - bw * scale) * 0.5f;
            float dy = (size - bh * scale) * 0.5f;
            m.setScale(scale, scale);
            m.postTranslate(dx, dy);
            shader.setLocalMatrix(m);
            p.setShader(shader);
            c.drawCircle(cx, cy, outerR, p);
        } else {
            p.setColor(accentColor);
            c.drawCircle(cx, cy, outerR, p);
            String letter = MetroTileView.firstUpperLetter(fallbackTitle, "");
            if (letter.length() > 0 && size >= 36 * density) {
                Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
                lp.setColor(0xD9FFFFFF);
                lp.setTextAlign(Paint.Align.CENTER);
                lp.setTypeface(lightFont != null ? lightFont : Typeface.SANS_SERIF);
                lp.setTextSize(Math.max(12f, size * 0.26f));
                Paint.FontMetrics fm = lp.getFontMetrics();
                c.drawText(letter, cx, cy - (fm.ascent + fm.descent) * 0.5f, lp);
            }
        }

        // 2-pair rainbow holographic CD sheen
        Paint prism = new Paint(Paint.ANTI_ALIAS_FLAG);
        prism.setShader(new SweepGradient(cx, cy,
                new int[]{
                        0x00000000, 0x2800FFFF, 0x25FF00FF, 0x20FFFF00, 0x00000000,
                        0x00000000, 0x2800FFFF, 0x25FF00FF, 0x20FFFF00, 0x00000000
                },
                new float[]{0f, 0.12f, 0.24f, 0.36f, 0.50f, 0.50f, 0.62f, 0.74f, 0.86f, 1.0f}));
        c.drawCircle(cx, cy, outerR, prism);

        // Outer silver sheen ring
        Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(Math.max(1f, density));
        ringPaint.setColor(0x40FFFFFF);
        c.drawCircle(cx, cy, outerR, ringPaint);

        // Dark polycarbonate inner clamping hub (radius = outerR * 0.275f)
        Paint hubFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        hubFill.setStyle(Paint.Style.FILL);
        hubFill.setColor(0xD1000000);
        c.drawCircle(cx, cy, outerR * 0.275f, hubFill);
        ringPaint.setStrokeWidth(Math.max(1f, 1.5f * density));
        ringPaint.setColor(0x66FFFFFF);
        c.drawCircle(cx, cy, outerR * 0.275f, ringPaint);

        // Inner metallic mirror ring (radius = outerR * 0.167f)
        hubFill.setColor(0xFF444444);
        c.drawCircle(cx, cy, outerR * 0.167f, hubFill);
        ringPaint.setStrokeWidth(Math.max(1f, density));
        ringPaint.setColor(0x59FFFFFF);
        c.drawCircle(cx, cy, outerR * 0.167f, ringPaint);

        // Center spindle hole (radius = outerR * 0.08f, black fill + white rim)
        hubFill.setColor(0xFF000000);
        c.drawCircle(cx, cy, outerR * 0.08f, hubFill);
        ringPaint.setStrokeWidth(Math.max(1f, density));
        ringPaint.setColor(0x80FFFFFF);
        c.drawCircle(cx, cy, outerR * 0.08f, ringPaint);

        // Outer disc rim (3.5dp accent when playing, 1dp 0x59FFFFFF when paused)
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1f, rimStrokePx));
        rim.setColor(isPlaying ? accentColor : 0x59FFFFFF);
        c.drawCircle(cx, cy, outerR, rim);

        compositedDisc = out;
        compositedSize = size;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        int size = Math.min(w, h);
        if (size <= 4) return;
        if (compositedDisc == null || compositedSize != size) {
            rebuildComposite();
        }
        if (compositedDisc == null || compositedDisc.isRecycled()) return;

        float offsetX = (w - size) * 0.5f;
        float offsetY = (h - size) * 0.5f;
        if (halfPeekRight) {
            offsetX = w - size * 0.5f;
        }
        if (halfPeekBottom) {
            offsetY = h - size * 0.5f;
        }
        float cx = offsetX + size * 0.5f;
        float cy = offsetY + size * 0.5f;

        if (isPlaying && rotationEnabled) {
            long now = SystemClock.uptimeMillis();
            if (lastTickUptime > 0L) {
                long dt = now - lastTickUptime;
                if (dt > 0 && dt < 500) {
                    angleDeg = (angleDeg + dt * 0.036f) % 360f;
                }
            }
            lastTickUptime = now;
        }

        canvas.save();
        if (angleDeg != 0f) {
            canvas.rotate(angleDeg, cx, cy);
        }
        canvas.drawBitmap(compositedDisc, offsetX, offsetY, drawPaint);
        canvas.restore();

        if (attached && isPlaying && rotationEnabled && getVisibility() == VISIBLE) {
            postInvalidateDelayed(33);
        }
    }
}
