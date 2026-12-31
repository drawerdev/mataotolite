package io.github.drawerdev.musicplayer.lite.compat;

import android.annotation.TargetApi;
import android.graphics.Canvas;

/** Canvas queries added in API 11. */
@TargetApi(11)
public final class Api11Canvas {

    private Api11Canvas() {
    }

    public static boolean isHardwareAccelerated(Canvas canvas) {
        return canvas.isHardwareAccelerated();
    }
}
