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
import android.view.View;
import io.github.drawerdev.musicplayer.lite.ui.ImageLoader;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws the dark-teal gradient background with an accent radial glow and optional
 * low-res blurred album art overlay (pure API 7+ software/hardware-safe Canvas rendering).
 */
public final class GlowBackgroundView extends View {

    private final Paint bgPaint = new Paint();
    private final Paint glowPaint = new Paint();
    private final Paint artPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint scrimPaint = new Paint();

    private int accentColor = Theme.DEFAULT_ACCENT;
    private boolean artEnabled = false;
    private Uri requestedArtUri;
    private Uri currentArtUri;
    private int fallbackSignature = 0;
    private int requestToken = 0;
    private boolean loadingInFlight = false;
    private Bitmap blurredArt;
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

    public void setBackgroundArt(boolean enabled, Uri uri, ImageLoader loader) {
        setBackgroundArt(enabled, uri, null, loader);
    }

    public void setBackgroundArt(boolean enabled, Uri uri, List<Uri> fallbackUris, ImageLoader loader) {
        if (!enabled || loader == null) {
            requestToken++;
            loadingInFlight = false;
            this.artEnabled = false;
            this.requestedArtUri = null;
            this.currentArtUri = null;
            this.fallbackSignature = 0;
            recycleBlurred();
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
            recycleBlurred();
            invalidate();
            return;
        }

        Uri primary = candidates.get(0);
        int fbSig = computeUriListHash(candidates);
        boolean wasEnabled = this.artEnabled;
        boolean sameUri = primary.equals(this.requestedArtUri);
        boolean hasValidBitmap = (blurredArt != null && !blurredArt.isRecycled());
        if (wasEnabled && sameUri && (hasValidBitmap || (loadingInFlight && fbSig == this.fallbackSignature))) {
            return;
        }

        this.artEnabled = true;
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
        loader.loadBitmap(targetUri, 256, false, new ImageLoader.BitmapCallback() {
            @Override
            public void onBitmapLoaded(Bitmap bitmap) {
                if (!artEnabled || requestToken != token) {
                    return;
                }
                if (bitmap != null && !bitmap.isRecycled()) {
                    Bitmap blurred = downsampleAndBlur(bitmap);
                    if (blurred != null) {
                        loadingInFlight = false;
                        recycleBlurred();
                        blurredArt = blurred;
                        invalidate();
                        return;
                    }
                }
                int nextIdx = index + 1;
                if (nextIdx < candidates.size()) {
                    loadCandidateAt(nextIdx, candidates, loader, token);
                } else {
                    loadingInFlight = false;
                    recycleBlurred();
                    invalidate();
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

    private void recycleBlurred() {
        if (blurredArt != null && !blurredArt.isRecycled()) {
            blurredArt.recycle();
        }
        blurredArt = null;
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
                new int[]{0x82001010, 0xB2000808, 0xDD000000},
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

        if (artEnabled && blurredArt != null && !blurredArt.isRecycled()) {
            int bw = blurredArt.getWidth();
            int bh = blurredArt.getHeight();
            if (bw > 0 && bh > 0) {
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
                canvas.drawBitmap(blurredArt, srcRect, dstRect, artPaint);
                canvas.drawRect(0f, 0f, w, h, scrimPaint);
            }
        }

        canvas.drawRect(0f, 0f, w, h, glowPaint);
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
