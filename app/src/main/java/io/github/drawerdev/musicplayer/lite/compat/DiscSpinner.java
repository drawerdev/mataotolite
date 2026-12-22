package io.github.drawerdev.musicplayer.lite.compat;

import android.os.Build;
import android.view.View;

/** Spins a view once per display frame where the platform allows it. Safe to load on API 7. */
public abstract class DiscSpinner {

    /** Safe to call repeatedly. */
    public abstract void start();

    /** Safe to call repeatedly. Keeps the current angle. */
    public abstract void stop();

    public static boolean isSupportedVersion() {
        return Build.VERSION.SDK_INT >= 16;
    }

    /** Returns null below API 16. */
    public static DiscSpinner create(View v) {
        if (Build.VERSION.SDK_INT >= 16) {
            return Api16DiscSpinner.create(v);
        }
        return null;
    }
}
