package io.github.drawerdev.musicplayer.lite.compat;

import android.annotation.TargetApi;
import android.view.accessibility.AccessibilityManager;

/** Explore-by-touch state; load only on API 14 and later. */
@TargetApi(14)
public final class Api14ScreenReader {

    private Api14ScreenReader() {
    }

    public static boolean isTouchExploring(AccessibilityManager manager) {
        return manager.isTouchExplorationEnabled();
    }
}
