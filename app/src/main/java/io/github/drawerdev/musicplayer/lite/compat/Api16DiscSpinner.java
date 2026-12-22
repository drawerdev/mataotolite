package io.github.drawerdev.musicplayer.lite.compat;

import android.annotation.TargetApi;
import android.view.Choreographer;
import android.view.View;

/** Choreographer-driven rotation using View.setRotation (GPU, no redraw of the bitmap). */
@TargetApi(16)
final class Api16DiscSpinner extends DiscSpinner implements Choreographer.FrameCallback {

    private static final float DEG_PER_MS = 0.036f; // one turn in 10 s
    private static final long MAX_GAP_NANOS = 500000000L;

    private final View view;
    private boolean running = false;
    private long lastNanos = 0L;
    private float angle = 0f;

    private Api16DiscSpinner(View view) {
        this.view = view;
    }

    public static DiscSpinner create(View v) {
        return new Api16DiscSpinner(v);
    }

    @Override
    public void start() {
        if (running || !view.isHardwareAccelerated()) return;
        running = true;
        lastNanos = 0L;
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    public void stop() {
        if (!running) return;
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!running) return;
        if (lastNanos != 0L) {
            long dt = frameTimeNanos - lastNanos;
            if (dt > 0L && dt <= MAX_GAP_NANOS) {
                angle = (angle + dt / 1000000f * DEG_PER_MS) % 360f;
                view.setRotation(angle);
            }
        }
        lastNanos = frameTimeNanos;
        Choreographer.getInstance().postFrameCallback(this);
    }
}
