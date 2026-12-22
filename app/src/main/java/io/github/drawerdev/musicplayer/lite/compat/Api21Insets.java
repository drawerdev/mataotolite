package io.github.drawerdev.musicplayer.lite.compat;

import android.annotation.TargetApi;
import android.view.View;
import android.view.WindowInsets;

/** Reports the navigation bar insets (keyboard excluded) without consuming them. */
@TargetApi(21)
public final class Api21Insets {

    /** Safe to load on API 7. */
    public interface Listener {
        void onInsets(int left, int right, int bottom);
    }

    private Api21Insets() {
    }

    public static void apply(View root, final Listener listener) {
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                // The smaller of system and stable leaves the keyboard out.
                listener.onInsets(
                        Math.min(insets.getSystemWindowInsetLeft(), insets.getStableInsetLeft()),
                        Math.min(insets.getSystemWindowInsetRight(), insets.getStableInsetRight()),
                        Math.min(insets.getSystemWindowInsetBottom(), insets.getStableInsetBottom()));
                return insets;
            }
        });
        root.requestApplyInsets();
    }
}
