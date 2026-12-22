package io.github.drawerdev.musicplayer.lite.ui.widget;

import android.annotation.TargetApi;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Process;
import android.view.View;
import io.github.drawerdev.musicplayer.lite.compat.DiscSpinner;
import io.github.drawerdev.musicplayer.lite.ui.ImageLoader;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * Pre-composited circular CD artwork disc using BitmapShader + offscreen Bitmap
 * (zero Canvas.clipPath, zero per-frame allocation, zero idle invalidation).
 * Rotation is done on the GPU by {@link DiscSpinner}; recompositing runs on a worker thread.
 */
public final class DiscView extends View {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(final Runnable r) {
            Thread t = new Thread(new Runnable() {
                @Override
                public void run() {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                    r.run();
                }
            }, "MataotoDisc");
            t.setDaemon(true);
            return t;
        }
    });

    private final Paint drawPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF drawRect = new RectF();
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
    private float rimPlayingDp = -1f; // negative = scale with the disc size, 0 = no rim
    private float rimPausedDp = -1f;
    private int maxCompositePx = 0; // 0 = no limit

    private final DiscSpinner spinner;
    private int generation = 0;
    private boolean artPending = false;
    private boolean inBind = false;
    private boolean screenOn = true;
    private boolean attached = false;

    public DiscView(Context context) {
        super(context);
        this.density = context.getResources().getDisplayMetrics().density;
        borderPaint.setStyle(Paint.Style.STROKE);
        this.spinner = DiscSpinner.create(this);
    }

    public void setLightFont(Typeface tf) {
        this.lightFont = tf;
    }

    public void setPreferredArtPx(int px) {
        this.preferredArtPx = Math.max(0, px);
    }

    /** Caps the side of the composited bitmap; a larger view stretches it. Set before bind. */
    public void setMaxCompositePx(int px) {
        this.maxCompositePx = Math.max(0, px);
    }

    private int compositeSize() {
        int size = Math.min(getWidth(), getHeight());
        return maxCompositePx > 0 ? Math.min(size, maxCompositePx) : size;
    }

    /** Fixed rim widths; set before the first bind. */
    public void setRimDp(float playing, float paused) {
        this.rimPlayingDp = playing;
        this.rimPausedDp = paused;
    }

    private float rimStrokePx(int size) {
        float fixed = isPlaying ? rimPlayingDp : rimPausedDp;
        if (fixed >= 0f) return fixed * density;
        if (size >= 90 * density) return isPlaying ? 3.5f * density : density;
        return isPlaying ? 2f * density : density;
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
            this.artPending = uri != null && loader != null;
            needRecomposite = true;
            if (artPending) {
                final Uri expected = uri;
                int req = Math.max(preferredArtPx, Math.max(200, Math.min(512, Math.max(getWidth(), getHeight()))));
                inBind = true; // a cache hit calls back synchronously
                loader.loadBitmap(uri, req, true, new ImageLoader.BitmapCallback() {
                    @Override
                    public void onBitmapLoaded(Bitmap bitmap) {
                        if (expected.equals(artUri)) {
                            rawArt = bitmap;
                            artPending = false;
                            if (!inBind && attached) requestComposite();
                        }
                    }
                });
                inBind = false;
            }
        }

        // Keep the previous picture on screen while the new artwork loads.
        if (needRecomposite && !(artPending && compositedDisc != null)) {
            requestComposite();
        }
        updateRotationSchedule();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (compositedDisc == null || compositedSize != compositeSize()) {
            rebuildNow();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        if (spinner != null) {
            PowerManager pm = (PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
            screenOn = pm == null || pm.isScreenOn();
        }
        if (compositedDisc == null) {
            rebuildNow();
        }
        updateRotationSchedule();
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        updateRotationSchedule();
        super.onDetachedFromWindow();
        generation++;
        discardComposite();
    }

    @TargetApi(8)
    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        updateRotationSchedule();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        updateRotationSchedule();
    }

    @TargetApi(16)
    @Override
    public void onScreenStateChanged(int screenState) {
        super.onScreenStateChanged(screenState);
        screenOn = screenState == SCREEN_STATE_ON;
        updateRotationSchedule();
    }

    private void updateRotationSchedule() {
        if (spinner == null) return; // old platform, or called from the View constructor
        if (attached && isPlaying && rotationEnabled && screenOn
                && getWindowVisibility() == VISIBLE && isShown()) {
            spinner.start();
        } else {
            spinner.stop();
        }
    }

    // Before API 11 pixels live outside the heap; later the render thread may still be using them.
    private void discardComposite() {
        if (Build.VERSION.SDK_INT < 11 && compositedDisc != null && !compositedDisc.isRecycled()) {
            compositedDisc.recycle();
        }
        compositedDisc = null;
        compositedSize = 0;
    }

    /** Composites on the UI thread, so that there is never a blank frame. */
    private void rebuildNow() {
        int size = compositeSize();
        if (size <= 4) return;
        generation++;
        discardComposite();
        compositedDisc = compose(size, rawArt, accentColor, fallbackTitle, isPlaying,
                lightFont, density, rimStrokePx(size));
        compositedSize = compositedDisc != null ? size : 0;
    }

    /** Refreshes the picture: in place for the first one, otherwise on the worker thread. */
    private void requestComposite() {
        final int size = compositeSize();
        if (size <= 4) return;
        if (!attached || compositedDisc == null || compositedSize != size) {
            if (attached) {
                rebuildNow();
            } else {
                generation++;
                discardComposite(); // rebuilt on attach or draw
            }
            invalidate();
            return;
        }
        final int gen = ++generation;
        final Bitmap art = rawArt;
        final int accent = accentColor;
        final String title = fallbackTitle;
        final boolean playing = isPlaying;
        final Typeface font = lightFont;
        final float rimPx = rimStrokePx(size);
        WORKER.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap out = compose(size, art, accent, title, playing,
                        font, density, rimPx);
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        applyComposite(gen, size, out);
                    }
                });
            }
        });
    }

    private void applyComposite(int gen, int size, Bitmap out) {
        if (out == null) return;
        if (gen != generation || !attached || compositeSize() != size) {
            out.recycle(); // never drawn
            return;
        }
        discardComposite();
        compositedDisc = out;
        compositedSize = size;
        invalidate();
    }

    private static Bitmap compose(int size, Bitmap rawArt, int accentColor, String title,
            boolean isPlaying, Typeface lightFont, float density, float rimStrokePx) {
        Bitmap out;
        try {
            out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError oom) {
            return null;
        }
        Canvas c = new Canvas(out);
        float cx = size * 0.5f;
        float cy = size * 0.5f;
        // Keep at least 1px transparent outside the rim so the edge stays smooth when rotated.
        float outerR = size * 0.5f - Math.max(Math.max(2f, rimStrokePx * 0.6f), rimStrokePx * 0.5f + 1f);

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
            String letter = MetroTileView.firstUpperLetter(title, "");
            if (letter.length() > 0 && size >= 36 * density) {
                Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
                lp.setColor(Theme.withAlpha(Theme.onAccent(accentColor), 0xD9));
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
        if (rimStrokePx <= 0f) {
            out.prepareToDraw();
            return out;
        }
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1f, rimStrokePx));
        rim.setColor(isPlaying ? accentColor : 0x59FFFFFF);
        c.drawCircle(cx, cy, outerR, rim);

        out.prepareToDraw();
        return out;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        int size = Math.min(w, h);
        if (size <= 4) return;
        if (compositedDisc == null || compositedSize != compositeSize()) {
            rebuildNow();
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
        if (compositedSize == size) {
            canvas.drawBitmap(compositedDisc, offsetX, offsetY, drawPaint);
        } else {
            drawRect.set(offsetX, offsetY, offsetX + size, offsetY + size);
            canvas.drawBitmap(compositedDisc, null, drawRect, drawPaint);
        }
    }
}
