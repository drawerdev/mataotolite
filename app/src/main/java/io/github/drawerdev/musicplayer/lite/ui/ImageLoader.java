package io.github.drawerdev.musicplayer.lite.ui;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.widget.ImageView;

import java.io.InputStream;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * Lightweight API 7+ async artwork loader backed by a LinkedHashMap LRU cache.
 */
public final class ImageLoader {

    public interface BitmapCallback {
        void onBitmapLoaded(Bitmap bitmap);
    }

    private final ContentResolver resolver;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor;
    private final LinkedHashMap<String, Bitmap> cache;
    private final int maxBytes;
    private int currentBytes = 0;

    public ImageLoader(Context context) {
        this.resolver = context.getApplicationContext().getContentResolver();
        long maxMem = Runtime.getRuntime().maxMemory();
        int budget = (int) (maxMem / 8L);
        if (budget < 1024 * 1024) budget = 1024 * 1024;
        if (budget > 6 * 1024 * 1024) budget = 6 * 1024 * 1024;
        this.maxBytes = budget;
        this.cache = new LinkedHashMap<String, Bitmap>(32, 0.75f, true);
        this.executor = Executors.newFixedThreadPool(2, new ThreadFactory() {
            @Override
            public Thread newThread(final Runnable r) {
                Thread t = new Thread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                        } catch (Throwable ignored) {
                        }
                        r.run();
                    }
                }, "MataotoImg");
                t.setDaemon(true);
                return t;
            }
        });
    }

    public static int bitmapSizeBytes(Bitmap bmp) {
        if (bmp == null) return 0;
        return bmp.getRowBytes() * bmp.getHeight();
    }

    private synchronized Bitmap getFromCache(String key) {
        Bitmap b = cache.get(key);
        if (b != null && b.isRecycled()) {
            cache.remove(key);
            return null;
        }
        return b;
    }

    private synchronized void putInCache(String key, Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled()) return;
        int size = bitmapSizeBytes(bitmap);
        if (size > maxBytes / 2) return;
        Bitmap old = cache.put(key, bitmap);
        if (old != null) {
            currentBytes -= bitmapSizeBytes(old);
        }
        currentBytes += size;
        Iterator<Map.Entry<String, Bitmap>> it = cache.entrySet().iterator();
        while (currentBytes > maxBytes && it.hasNext()) {
            Map.Entry<String, Bitmap> eldest = it.next();
            currentBytes -= bitmapSizeBytes(eldest.getValue());
            it.remove();
        }
    }

    public synchronized void clear() {
        cache.clear();
        currentBytes = 0;
    }

    public void loadInto(final ImageView view, final Uri uri, final int targetPx, final int placeholderColor) {
        if (view == null) return;
        if (uri == null) {
            view.setTag(null);
            view.setImageBitmap(null);
            view.setBackgroundColor(placeholderColor);
            return;
        }
        final int clampedTarget = Math.max(48, Math.min(512, targetPx));
        final String key = uri.toString() + "#" + clampedTarget;
        view.setTag(key);

        Bitmap cached = getFromCache(key);
        if (cached != null) {
            view.setBackgroundColor(0);
            view.setImageBitmap(cached);
            return;
        }

        view.setImageBitmap(null);
        view.setBackgroundColor(placeholderColor);
        executor.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap decoded = decodeSampled(uri, clampedTarget, false);
                if (decoded != null) {
                    putInCache(key, decoded);
                }
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        Object tag = view.getTag();
                        if (tag != null && tag.equals(key)) {
                            if (decoded != null && !decoded.isRecycled()) {
                                view.setBackgroundColor(0);
                                view.setImageBitmap(decoded);
                            } else {
                                view.setImageBitmap(null);
                                view.setBackgroundColor(placeholderColor);
                            }
                        }
                    }
                });
            }
        });
    }

    public void loadBitmap(final Uri uri, final int targetPx, final boolean highQuality, final BitmapCallback callback) {
        if (callback == null) return;
        if (uri == null) {
            callback.onBitmapLoaded(null);
            return;
        }
        final int clampedTarget = Math.max(48, Math.min(640, targetPx));
        final String key = uri.toString() + "#" + clampedTarget + (highQuality ? "#hq" : "");
        Bitmap cached = getFromCache(key);
        if (cached != null) {
            callback.onBitmapLoaded(cached);
            return;
        }
        executor.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap decoded = decodeSampled(uri, clampedTarget, highQuality);
                if (decoded != null) {
                    putInCache(key, decoded);
                }
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onBitmapLoaded(decoded);
                    }
                });
            }
        });
    }

    private Bitmap decodeSampled(Uri uri, int reqSize, boolean highQuality) {
        InputStream boundsStream = null;
        InputStream decodeStream = null;
        try {
            boundsStream = resolver.openInputStream(uri);
            if (boundsStream == null) return null;
            BitmapFactory.Options boundsOpts = new BitmapFactory.Options();
            boundsOpts.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(boundsStream, null, boundsOpts);
            closeQuietly(boundsStream);
            boundsStream = null;

            int srcW = boundsOpts.outWidth;
            int srcH = boundsOpts.outHeight;
            if (srcW <= 0 || srcH <= 0) return null;

            int inSampleSize = 1;
            int halfW = srcW / 2;
            int halfH = srcH / 2;
            while ((halfW / inSampleSize) >= reqSize && (halfH / inSampleSize) >= reqSize) {
                inSampleSize *= 2;
            }

            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = inSampleSize;
            decodeOpts.inPreferredConfig = highQuality ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
            decodeOpts.inDither = true;

            decodeStream = resolver.openInputStream(uri);
            if (decodeStream == null) return null;
            return BitmapFactory.decodeStream(decodeStream, null, decodeOpts);
        } catch (OutOfMemoryError oom) {
            clear();
            return null;
        } catch (Throwable ignored) {
            return null;
        } finally {
            closeQuietly(boundsStream);
            closeQuietly(decodeStream);
        }
    }

    private static void closeQuietly(InputStream is) {
        if (is != null) {
            try {
                is.close();
            } catch (Throwable ignored) {
            }
        }
    }
}
