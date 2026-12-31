package io.github.drawerdev.musicplayer.lite.ui.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.View;
import io.github.drawerdev.musicplayer.lite.compat.Api11Canvas;
import io.github.drawerdev.musicplayer.lite.ui.ImageLoader;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws the dark-teal gradient background with an accent radial glow and optional
 * album art (optionally low-res blurred) under a dimming scrim, cross-faded on change
 * (pure API 7+ software/hardware-safe Canvas rendering).
 */
public final class GlowBackgroundView extends View {

    /** Fixed length of one cross-fade, however often the art changes. */
    private static final int ART_FADE_MS = 3000;
    private static final int ART_MAX_PX = 480;
    private static final int BLUR_SOURCE_PX = 256;
    private static final int FRAME_MS = 33;
    private static final int SOFTWARE_FRAME_MS = 66;

    private final Paint bgPaint = new Paint();
    private final Paint glowPaint = new Paint();
    private final Paint artPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint scrimPaint = new Paint();

    private int accentColor = Theme.DEFAULT_ACCENT;
    private boolean artEnabled = false;
    private boolean artBlur = false;
    private Uri requestedArtUri;
    private Uri currentArtUri;
    private int fallbackSignature = 0;
    private int requestToken = 0;
    private boolean loadingInFlight = false;
    // These bitmaps may be shared with the ImageLoader cache: never recycle or draw into them.
    // A null art means "no picture", so fading to or from it fades the scrim as well.
    private Bitmap prevArt;
    private Bitmap curArt;
    private Bitmap pendingArt;
    private boolean hasPending = false;
    private boolean fading = false;
    private long fadeStartMs = 0L;
    private int lastW = -1;
    private int lastH = -1;
    private final Rect srcRect = new Rect();
    private final Rect dstRect = new Rect();

    public GlowBackgroundView(Context context) {
        super(context);
        artPaint.setAlpha(255);
    }

    public void setAccentColor(int color) {
        if (this.accentColor != color) {
            this.accentColor = color;
            rebuildShaders(getWidth(), getHeight());
            invalidate();
        }
    }

    public void setBackgroundArt(boolean enabled, boolean blur, Uri uri, List<Uri> fallbackUris,
            ImageLoader loader) {
        if (!enabled || loader == null) {
            requestToken++;
            loadingInFlight = false;
            this.artEnabled = false;
            this.requestedArtUri = null;
            this.currentArtUri = null;
            this.fallbackSignature = 0;
            clearArt();
            invalidate();
            return;
        }

        List<Uri> candidates = new ArrayList<Uri>();
        if (uri != null) {
            candidates.add(uri);
        }
        if (fallbackUris != null) {
            for (int i = 0; i < fallbackUris.size() && candidates.size() < 16; i++) {
                Uri candidate = fallbackUris.get(i);
                if (candidate != null && !candidates.contains(candidate)) {
                    candidates.add(candidate);
                }
            }
        }

        if (candidates.isEmpty()) {
            requestToken++;
            loadingInFlight = false;
            this.artEnabled = true;
            this.requestedArtUri = null;
            this.currentArtUri = null;
            this.fallbackSignature = 0;
            transitionTo(null);
            return;
        }

        Uri primary = candidates.get(0);
        int fbSig = computeUriListHash(candidates);
        boolean wasEnabled = this.artEnabled;
        boolean sameUri = primary.equals(this.requestedArtUri);
        boolean sameBlur = blur == this.artBlur;
        boolean hasValidBitmap = (hasPending ? pendingArt : curArt) != null;
        if (wasEnabled && sameUri && sameBlur && (hasValidBitmap || (loadingInFlight && fbSig == this.fallbackSignature))) {
            return;
        }

        this.artEnabled = true;
        this.artBlur = blur;
        this.requestedArtUri = primary;
        this.fallbackSignature = fbSig;
        this.loadingInFlight = true;
        final int token = ++requestToken;
        loadCandidateAt(0, candidates, loader, token);
    }

    private void loadCandidateAt(
            final int index,
            final List<Uri> candidates,
            final ImageLoader loader,
            final int token
    ) {
        if (!artEnabled || requestToken != token || index >= candidates.size()) {
            if (requestToken == token) {
                loadingInFlight = false;
            }
            return;
        }
        final Uri targetUri = candidates.get(index);
        this.currentArtUri = targetUri;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int targetPx = artBlur ? BLUR_SOURCE_PX
                : Math.min(ART_MAX_PX, Math.min(dm.widthPixels, dm.heightPixels));
        loader.loadBitmap(targetUri, targetPx, false, new ImageLoader.BitmapCallback() {
            @Override
            public void onBitmapLoaded(Bitmap bitmap) {
                if (!artEnabled || requestToken != token) {
                    return;
                }
                if (bitmap != null && !bitmap.isRecycled()) {
                    loadingInFlight = false;
                    Bitmap blurred = artBlur ? downsampleAndBlur(bitmap) : null;
                    transitionTo(blurred != null ? blurred : bitmap);
                    return;
                }
                int nextIdx = index + 1;
                if (nextIdx < candidates.size()) {
                    loadCandidateAt(nextIdx, candidates, loader, token);
                } else {
                    loadingInFlight = false;
                    transitionTo(null);
                }
            }
        });
    }

    private static int computeUriListHash(List<Uri> uris) {
        int h = 1;
        for (int i = 0; i < uris.size(); i++) {
            Uri u = uris.get(i);
            h = 31 * h + (u != null ? u.hashCode() : 0);
        }
        return h;
    }

    /** Starts a cross-fade, or queues the newest target while one is running. */
    private void transitionTo(Bitmap next) {
        if (fading) {
            hasPending = next != curArt;
            pendingArt = hasPending ? next : null;
            return;
        }
        if (next == curArt) return;
        startFade(next);
        invalidate();
    }

    private void startFade(Bitmap next) {
        prevArt = curArt;
        curArt = next;
        fading = true;
        fadeStartMs = SystemClock.uptimeMillis();
    }

    private void clearArt() {
        prevArt = null;
        curArt = null;
        pendingArt = null;
        hasPending = false;
        fading = false;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildShaders(w, h);
    }

    private void rebuildShaders(int w, int h) {
        if (w <= 0 || h <= 0) return;
        lastW = w;
        lastH = h;
        bgPaint.setShader(new LinearGradient(
                0f, 0f, 0f, h,
                Theme.BG_TOP, Theme.BG_BOTTOM,
                Shader.TileMode.CLAMP));

        float radius = Math.max(w, h) * 0.72f;
        glowPaint.setShader(new RadialGradient(
                w * 0.15f, h * 0.12f, Math.max(1f, radius),
                Theme.withAlpha(accentColor, 48), 0x00000000,
                Shader.TileMode.CLAMP));

        scrimPaint.setShader(new LinearGradient(
                0f, 0f, 0f, h,
                new int[]{0x93000000, 0xBF000000, 0xEB000000},
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (w != lastW || h != lastH) {
            rebuildShaders(w, h);
        }

        canvas.drawRect(0f, 0f, w, h, bgPaint);

        if (artEnabled) {
            drawArtLayers(canvas, w, h);
        }

        canvas.drawRect(0f, 0f, w, h, glowPaint);

        if (fading) {
            boolean hardware = Build.VERSION.SDK_INT >= 11 && Api11Canvas.isHardwareAccelerated(canvas);
            postInvalidateDelayed(hardware ? FRAME_MS : SOFTWARE_FRAME_MS);
        }
    }

    private void drawArtLayers(Canvas canvas, int w, int h) {
        float x = 1f;
        if (fading) {
            x = (float) (SystemClock.uptimeMillis() - fadeStartMs) / ART_FADE_MS;
            if (x >= 1f) {
                fading = false;
                prevArt = null;
                if (hasPending) {
                    Bitmap next = pendingArt;
                    pendingArt = null;
                    hasPending = false;
                    startFade(next);
                    x = 0f;
                }
            }
        }
        // Sine ease-in-out.
        int alpha = fading ? Math.round(255f * (0.5f - 0.5f * (float) Math.cos(Math.PI * x))) : 255;

        int scrimAlpha;
        if (curArt != null) {
            if (prevArt != null) {
                drawArt(canvas, prevArt, w, h, 255);
                scrimAlpha = 255;
            } else {
                scrimAlpha = alpha;
            }
            drawArt(canvas, curArt, w, h, alpha);
        } else if (prevArt != null) {
            scrimAlpha = 255 - alpha;
            drawArt(canvas, prevArt, w, h, scrimAlpha);
        } else {
            return;
        }
        scrimPaint.setAlpha(scrimAlpha);
        canvas.drawRect(0f, 0f, w, h, scrimPaint);
    }

    /** Center crop. */
    private void drawArt(Canvas canvas, Bitmap art, int w, int h, int alpha) {
        int bw = art.getWidth();
        int bh = art.getHeight();
        if (bw <= 0 || bh <= 0) return;
        float viewAspect = (float) w / h;
        float bmpAspect = (float) bw / bh;
        if (bmpAspect > viewAspect) {
            int cropW = Math.max(1, Math.round(bh * viewAspect));
            int left = (bw - cropW) / 2;
            srcRect.set(left, 0, left + cropW, bh);
        } else {
            int cropH = Math.max(1, Math.round(bw / viewAspect));
            int top = (bh - cropH) / 2;
            srcRect.set(0, top, bw, top + cropH);
        }
        dstRect.set(0, 0, w, h);
        artPaint.setAlpha(alpha);
        canvas.drawBitmap(art, srcRect, dstRect, artPaint);
    }

    private static Bitmap downsampleAndBlur(Bitmap src) {
        if (src == null || src.isRecycled()) return null;
        int sw = src.getWidth();
        int sh = src.getHeight();
        if (sw <= 0 || sh <= 0) return null;

        final int maxSide = 144;
        int dstW;
        int dstH;
        if (sw >= sh) {
            dstW = maxSide;
            dstH = Math.max(1, Math.round((float) sh * maxSide / sw));
        } else {
            dstH = maxSide;
            dstW = Math.max(1, Math.round((float) sw * maxSide / sh));
        }

        Bitmap out;
        try {
            out = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError oom) {
            return null;
        }

        out.eraseColor(0xFF000000);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        c.drawBitmap(src, new Rect(0, 0, sw, sh), new Rect(0, 0, dstW, dstH), p);

        int count = dstW * dstH;
        int[] pix = new int[count];
        int[] tmp = new int[count];
        out.getPixels(pix, 0, dstW, 0, 0, dstW, dstH);

        final int radius = 2;
        for (int pass = 0; pass < 2; pass++) {
            boxBlurHorizontal(pix, tmp, dstW, dstH, radius);
            boxBlurVertical(tmp, pix, dstW, dstH, radius);
        }

        out.setPixels(pix, 0, dstW, 0, 0, dstW, dstH);
        return out;
    }

    private static void boxBlurHorizontal(int[] src, int[] dst, int w, int h, int radius) {
        int window = radius * 2 + 1;
        int half = window >> 1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int r = 0, g = 0, b = 0;
            for (int i = -radius; i <= radius; i++) {
                int x = i < 0 ? 0 : (i >= w ? w - 1 : i);
                int c = src[row + x];
                r += (c >> 16) & 0xFF;
                g += (c >> 8) & 0xFF;
                b += c & 0xFF;
            }
            for (int x = 0; x < w; x++) {
                dst[row + x] = 0xFF000000
                        | (((r + half) / window) << 16)
                        | (((g + half) / window) << 8)
                        | ((b + half) / window);
                int outX = x - radius;
                if (outX < 0) outX = 0;
                int inX = x + radius + 1;
                if (inX >= w) inX = w - 1;
                int cOut = src[row + outX];
                int cIn = src[row + inX];
                r += ((cIn >> 16) & 0xFF) - ((cOut >> 16) & 0xFF);
                g += ((cIn >> 8) & 0xFF) - ((cOut >> 8) & 0xFF);
                b += (cIn & 0xFF) - (cOut & 0xFF);
            }
        }
    }

    private static void boxBlurVertical(int[] src, int[] dst, int w, int h, int radius) {
        int window = radius * 2 + 1;
        int half = window >> 1;
        for (int x = 0; x < w; x++) {
            int r = 0, g = 0, b = 0;
            for (int i = -radius; i <= radius; i++) {
                int y = i < 0 ? 0 : (i >= h ? h - 1 : i);
                int c = src[y * w + x];
                r += (c >> 16) & 0xFF;
                g += (c >> 8) & 0xFF;
                b += c & 0xFF;
            }
            for (int y = 0; y < h; y++) {
                dst[y * w + x] = 0xFF000000
                        | (((r + half) / window) << 16)
                        | (((g + half) / window) << 8)
                        | ((b + half) / window);
                int outY = y - radius;
                if (outY < 0) outY = 0;
                int inY = y + radius + 1;
                if (inY >= h) inY = h - 1;
                int cOut = src[outY * w + x];
                int cIn = src[inY * w + x];
                r += ((cIn >> 16) & 0xFF) - ((cOut >> 16) & 0xFF);
                g += ((cIn >> 8) & 0xFF) - ((cOut >> 8) & 0xFF);
                b += (cIn & 0xFF) - (cOut & 0xFF);
            }
        }
    }
}
