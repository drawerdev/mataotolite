package io.github.drawerdev.musicplayer.lite.model;

import android.graphics.drawable.Drawable;

public final class AppEntry {
    public final String label;
    public final String packageName;
    public final String className;
    public final Drawable icon;

    public AppEntry(String label, String packageName, String className, Drawable icon) {
        this.label = label != null ? label : "";
        this.packageName = packageName != null ? packageName : "";
        this.className = className != null ? className : "";
        this.icon = icon;
    }

    public String getKey() {
        return packageName + "/" + className;
    }
}
