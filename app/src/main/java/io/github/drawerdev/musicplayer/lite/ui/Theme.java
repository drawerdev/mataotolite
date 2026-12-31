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

    public static final int BG_TOP = 0xFF22000F;
    public static final int BG_BOTTOM = 0xFF000000;
    public static final int TEXT_PRIMARY = 0xFFFFFFFF;
    public static final int TEXT_SECONDARY = 0xFFAAAAAA;
    public static final int TEXT_MUTED = 0xFF666666;
    public static final int DIVIDER = 0xFF333333;
    public static final int TILE_BG = 0x1EFFFFFF;
    public static final int TILE_BG_DARK = 0xCC161214;
    // Dark surfaces, in the hue of BG_TOP.
    public static final int DIALOG_BG = 0xFF221C1F;
    public static final int FIELD_BG = 0xFF2E262A;
    public static final int BUTTON_BG = 0xFF312B2E;
    public static final int BAR_BG = 0xFF271E22;
    public static final int BAR_BUTTON_BG = 0xFF382D32;
    public static final int BAND_BG = 0xFF190E13;
    public static final int BAND_PRESSED_BG = 0xFF2A1B22;
    public static final int DEFAULT_ACCENT = 0xFFD80073;

    // Mini player disc sizes: small (inside the capsule), standard, large.
    private static final float[] MINI_DISC_DP = {46f, 76f, 100f};
    public static final int MINI_DISC_DEFAULT_STEP = 1;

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
    public int miniPlayerClearancePx;
    public int miniPlayerDiscPx;
    /** True when the whole disc sits inside the capsule. */
    public boolean miniPlayerDiscInside;
    public int miniPlayerBandPx;
    public int miniPlayerOverhangPx;
    public final int miniPlayerMarginPx;
    public final int miniPlayerTextInsetPx;
    public final int miniPlayerBottomGapPx;
    public final int statusBarHeightPx;

    public final Typeface lightFont;
    public final Typeface regularFont;
    public final Typeface boldFont;

    public int accentColor = DEFAULT_ACCENT;
    public int accentTextColor = accentText(DEFAULT_ACCENT);
    public int onAccentColor = onAccent(DEFAULT_ACCENT);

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
        this.miniPlayerMarginPx = dp(isCompact ? 10f : 16f);
        this.miniPlayerTextInsetPx = dp(isCompact ? 16f : 18f);
        this.miniPlayerBottomGapPx = dp(12f);
        applyMiniPlayerDiscSize(MINI_DISC_DEFAULT_STEP);
        this.statusBarHeightPx = Build.VERSION.SDK_INT >= 19 ? readStatusBarHeight(context.getResources()) : 0;

        this.lightFont = loadLightFont(context);
        this.regularFont = Typeface.SANS_SERIF;
        this.boldFont = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
    }

    public void applyMiniPlayerDiscSize(int step) {
        int i = Math.max(0, Math.min(MINI_DISC_DP.length - 1, step));
        // Width left for the disc: screen - capsule margin - text inset - 4 gap
        // - 96 buttons (2 x 48) - 110 kept for the title. The disc takes 0.9d from the right edge.
        float maxDp = Math.max(48f,
                (screenWidthPx / density - (miniPlayerMarginPx + miniPlayerTextInsetPx) / density
                        - 4f - 96f - 110f) / 0.9f);
        this.miniPlayerDiscInside = i == 0;
        float discDp = miniPlayerDiscInside ? MINI_DISC_DP[i] : Math.min(MINI_DISC_DP[i], maxDp);
        this.miniPlayerDiscPx = dp(discDp);
        this.miniPlayerBandPx = dp(64f);
        this.miniPlayerOverhangPx = miniPlayerDiscInside ? 0 : Math.round(miniPlayerDiscPx * 0.1f);
        this.miniPlayerClearancePx = miniPlayerBandPx + miniPlayerOverhangPx
                + miniPlayerBottomGapPx + dp(16f);
    }

    public void setAccent(int color) {
        accentColor = color;
        accentTextColor = accentText(color);
        onAccentColor = onAccent(color);
    }

    /** WCAG relative luminance; alpha is ignored. */
    public static double luminance(int color) {
        return 0.2126 * linear(Color.red(color))
                + 0.7152 * linear(Color.green(color))
                + 0.0722 * linear(Color.blue(color));
    }

    private static double linear(int channel) {
        double v = channel / 255.0;
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    public static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** Black or white, whichever reads better on the fill. */
    public static int onAccent(int fill) {
        return contrast(fill, 0xFF000000) >= contrast(fill, 0xFFFFFFFF) ? 0xFF000000 : 0xFFFFFFFF;
    }

    /** The accent for text on dark ground: mixed with white in 1/64 steps until 4.5:1 on DIALOG_BG. */
    public static int accentText(int accent) {
        int color = accent;
        for (int i = 1; i <= 64 && contrast(color, DIALOG_BG) < 4.5; i++) {
            int r = Color.red(accent);
            int g = Color.green(accent);
            int b = Color.blue(accent);
            color = Color.argb(Color.alpha(accent),
                    r + (255 - r) * i / 64, g + (255 - g) * i / 64, b + (255 - b) * i / 64);
        }
        return color;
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
