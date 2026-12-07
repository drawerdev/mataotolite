package io.github.drawerdev.musicplayer.lite.ui;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.View;

/**
 * Design tokens, Open Sans Light typography, and compact screen scaling for API 7-23.
 */
public final class Theme {

    // Android 2.x default theme draws fading edges; with clipToPadding=false they show as a band mid-screen.
    public static void disableFadingEdges(View v) {
        v.setVerticalFadingEdgeEnabled(false);
        v.setHorizontalFadingEdgeEnabled(false);
    }

    public static final int BG_TOP = 0xFF002222;
    public static final int BG_BOTTOM = 0xFF000000;
    public static final int TEXT_PRIMARY = 0xFFFFFFFF;
    public static final int TEXT_SECONDARY = 0xFFAAAAAA;
    public static final int TEXT_MUTED = 0xFF666666;
    public static final int DIVIDER = 0xFF333333;
    public static final int TILE_BG = 0x1EFFFFFF;
    public static final int TILE_BG_DARK = 0xCC111414;
    public static final int DIALOG_BG = 0xFF1A1F1F;
    public static final int DEFAULT_ACCENT = 0xFF81D8D0;

    public final float density;
    public final float scaledDensity;
    public final int screenWidthPx;
    public final int screenHeightPx;
    public final int widthDp;
    public final int heightDp;
    public final int smallestWidthDp;
    public final int largestHeightDp;
    public final boolean isCompact;
    public final boolean isLandscape;

    public final int pageMarginPx;
    public final float panoramaTitleSp;
    public final int panoramaTitleTopTrimPx;
    public final float detailTitleSp;
    public final float startClockSp;
    public final float startLinkSp;
    public final int startLinkGapPx;
    public final float wideTileRatio;
    public final int miniPlayerHeightPx;
    public final int miniPlayerClearancePx;
    public final int statusBarHeightPx;

    public final Typeface lightFont;
    public final Typeface regularFont;
    public final Typeface boldFont;

    public int accentColor = DEFAULT_ACCENT;

    public Theme(Context context) {
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        this.density = dm.density > 0f ? dm.density : 1f;
        this.scaledDensity = dm.scaledDensity > 0f ? dm.scaledDensity : this.density;
        this.screenWidthPx = dm.widthPixels;
        this.screenHeightPx = dm.heightPixels;
        this.widthDp = Math.round(screenWidthPx / density);
        this.heightDp = Math.round(screenHeightPx / density);
        this.smallestWidthDp = Math.min(widthDp, heightDp);
        this.largestHeightDp = Math.max(widthDp, heightDp);
        this.isLandscape = screenWidthPx > screenHeightPx;
        this.isCompact = (widthDp < 340 || heightDp < 520);

        this.pageMarginPx = dp(isCompact ? 14f : 24f);
        this.panoramaTitleSp = isCompact ? 72f : 104f;
        this.panoramaTitleTopTrimPx = dp(isCompact ? 14f : 20f);
        this.detailTitleSp = isCompact ? 44f : 64f;
        this.startClockSp = isCompact ? 58f : 80f;
        this.startLinkSp = isCompact ? 14f : 16f;
        this.startLinkGapPx = dp(isCompact ? 10f : 14f);
        this.wideTileRatio = isCompact ? 2.8f : 2.4f;
        this.miniPlayerHeightPx = dp(isCompact ? 50f : 60f);
        this.miniPlayerClearancePx = dp(104f);
        this.statusBarHeightPx = Build.VERSION.SDK_INT >= 19 ? readStatusBarHeight(context.getResources()) : 0;

        this.lightFont = loadLightFont(context);
        this.regularFont = Typeface.SANS_SERIF;
        this.boldFont = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
    }

    private static Typeface loadLightFont(Context context) {
        try {
            return Typeface.createFromAsset(context.getAssets(), "fonts/open_sans_light.ttf");
        } catch (Throwable ignored) {
            return Typeface.SANS_SERIF;
        }
    }

    private static int readStatusBarHeight(Resources res) {
        int id = res.getIdentifier("status_bar_height", "dimen", "android");
        if (id > 0) {
            return res.getDimensionPixelSize(id);
        }
        return 0;
    }

    public int dp(float dp) {
        return Math.round(dp * density);
    }

    public float dpF(float dp) {
        return dp * density;
    }

    public float spF(float sp) {
        return sp * scaledDensity;
    }

    public boolean isCompactDevice() {
        return smallestWidthDp < 340 || largestHeightDp < 520;
    }

    public int defaultAlbumCols() {
        return isCompactDevice() ? 2 : 3;
    }

    public int defaultArtistCols() {
        return isCompactDevice() ? 3 : 4;
    }

    public static int parseColorSafe(String hex, int fallback) {
        if (hex == null || hex.length() == 0) return fallback;
        try {
            return Color.parseColor(hex.trim());
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    public static String toHexColor(int color) {
        return String.format(java.util.Locale.US, "#%06X", (0xFFFFFF & color));
    }

    public static int withAlpha(int color, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return (color & 0x00FFFFFF) | (a << 24);
    }

    public static int darken(int color, float factor) {
        int a = Color.alpha(color);
        int r = Math.max(0, Math.min(255, Math.round(Color.red(color) * factor)));
        int g = Math.max(0, Math.min(255, Math.round(Color.green(color) * factor)));
        int b = Math.max(0, Math.min(255, Math.round(Color.blue(color) * factor)));
        return Color.argb(a, r, g, b);
    }
}
