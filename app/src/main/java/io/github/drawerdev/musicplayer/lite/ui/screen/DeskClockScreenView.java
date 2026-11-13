package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import io.github.drawerdev.musicplayer.lite.model.Song;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.DiscView;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Ambient Desk Clock mode:
 * - Zero-allocation Canvas char[] digit rendering with partial invalidate() for seconds
 * - Portrait stacked HH/mm + peeking CD at bottom; Landscape poster layout + half-peek CD on right
 * - 4-second inactivity dimming of HUD alpha + window brightness (0.15f), restoring -1f on touch/exit
 */
public final class DeskClockScreenView extends FrameLayout {

    private final AppState appState;
    private final Runnable onBack;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final MetroTileView.PanoramaTitleView watermarkView;
    private final DiscView discView;
    private final View scrimView;
    private final LinearLayout infoCol;
    private final DeskClockDigitsView digitsView;
    private final TextView dateView;
    private final TextView modelView;
    private final TextView batteryView;
    private final TextView trackTitleView;
    private final TextView trackArtistView;
    private final GradientDrawable playCircleBg;
    private final MetroTileView.IconView playPauseIcon;
    private final DeskClockProgressView progressView;
    private final MetroTileView.PressFrame backBtn;

    private boolean isHudDimmed = false;
    private boolean screenActive = false;
    private int lastW = 0;
    private int lastH = 0;
    private int lastScrimOrientation = -1;

    private final Runnable secondTickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!screenActive) return;
            digitsView.tickTime();
            updateProgress();
            long nowMs = System.currentTimeMillis();
            long delay = 1000L - (nowMs % 1000L);
            if (delay < 80L) delay += 1000L;
            handler.postDelayed(this, delay);
        }
    };

    private final Runnable dimRunnable = new Runnable() {
        @Override
        public void run() {
            if (!screenActive) return;
            applyDimState(true);
        }
    };

    public DeskClockScreenView(Context context, final AppState appState, final Runnable onBack) {
        super(context);
        this.appState = appState;
        this.onBack = onBack;
        setClipChildren(true);
        setClickable(true);

        Theme t = appState.theme;

        // Layer 1: Uppercase artist watermark
        watermarkView = new MetroTileView.PanoramaTitleView(
                context, t, "MATAOTO", 80f, 0, Theme.withAlpha(appState.accentColor, 20));
        watermarkView.setLeftPaddingPx(-t.dp(12f));
        LayoutParams wlp = new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = t.statusBarHeightPx + t.dp(18f);
        addView(watermarkView, wlp);

        // Layer 2: Peeking interactive CD behind scrim & info column
        discView = new DiscView(context);
        discView.setLightFont(t.lightFont);
        discView.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.togglePlayPause();
            }
        });
        addView(discView, new LayoutParams(t.dp(220f), t.dp(220f), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));

        // Layer 3: Gradient scrim
        scrimView = new View(context);
        scrimView.setBackgroundDrawable(MetroTileView.createVerticalGradient(0xEB000000, 0x33000000));
        addView(scrimView, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 4: Foreground info column
        infoCol = new LinearLayout(context);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        infoCol.setPadding(t.pageMarginPx, t.statusBarHeightPx + t.dp(14f), t.pageMarginPx, t.dp(18f));
        addView(infoCol, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Top bar: Back + Date (accent) | optional Model · Battery
        LinearLayout topBar = new LinearLayout(context);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        backBtn = new MetroTileView.PressFrame(context);
        backBtn.addView(new MetroTileView.IconView(context, MetroTileView.IconView.BACK, Theme.TEXT_PRIMARY),
                new FrameLayout.LayoutParams(t.dp(20f), t.dp(20f), Gravity.CENTER));
        int btnSz = t.dp(40f);
        backBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onBack != null) onBack.run();
            }
        });
        topBar.addView(backBtn, new LinearLayout.LayoutParams(btnSz, btnSz));

        dateView = new TextView(context);
        dateView.setTypeface(t.regularFont);
        dateView.setTextColor(appState.accentColor);
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        dateView.setSingleLine(true);
        dateView.setEllipsize(TextUtils.TruncateAt.END);
        dateView.setPadding(t.dp(6f), 0, t.dp(8f), 0);
        topBar.addView(dateView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        modelView = new TextView(context);
        modelView.setTypeface(t.regularFont);
        modelView.setTextColor(0x61FFFFFF);
        modelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        modelView.setSingleLine(true);
        topBar.addView(modelView);

        batteryView = new TextView(context);
        batteryView.setTypeface(t.regularFont);
        batteryView.setTextColor(0x8CFFFFFF);
        batteryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        batteryView.setSingleLine(true);
        topBar.addView(batteryView);

        infoCol.addView(topBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        infoCol.addView(new View(context), new LinearLayout.LayoutParams(1, 0, 1f));

        // Digits Canvas
        digitsView = new DeskClockDigitsView(context, t);
        infoCol.addView(digitsView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        infoCol.addView(new View(context), new LinearLayout.LayoutParams(1, 0, 1f));

        trackTitleView = new TextView(context);
        trackTitleView.setTextColor(Theme.TEXT_PRIMARY);
        trackTitleView.setTypeface(t.boldFont);
        trackTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, t.isCompact ? 18f : 22f);
        trackTitleView.setSingleLine(true);
        trackTitleView.setEllipsize(TextUtils.TruncateAt.END);
        infoCol.addView(trackTitleView);

        trackArtistView = new TextView(context);
        trackArtistView.setTypeface(t.lightFont);
        trackArtistView.setTextColor(0xADFFFFFF);
        trackArtistView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        trackArtistView.setSingleLine(true);
        trackArtistView.setEllipsize(TextUtils.TruncateAt.END);
        infoCol.addView(trackArtistView);

        // Transport + Progress row
        LinearLayout ctrlRow = new LinearLayout(context);
        ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
        ctrlRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = t.dp(10f);

        int cBtn = t.dp(34f);
        int cIcon = t.dp(18f);
        int playBtnSz = t.dp(40f);
        int playIconSz = t.dp(20f);
        int btnGap = t.dp(10f);

        MetroTileView.PressFrame prevBtn = new MetroTileView.PressFrame(context);
        prevBtn.addView(new MetroTileView.IconView(context, MetroTileView.IconView.PREV, Theme.TEXT_PRIMARY),
                new FrameLayout.LayoutParams(cIcon, cIcon, Gravity.CENTER));
        prevBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.skipToPrevious();
            }
        });
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(cBtn, cBtn);
        pLp.rightMargin = btnGap;
        ctrlRow.addView(prevBtn, pLp);

        MetroTileView.PressFrame playBtn = new MetroTileView.PressFrame(context);
        playCircleBg = MetroTileView.createOvalDrawable(appState.accentColor);
        playBtn.setBackgroundDrawable(playCircleBg);
        playPauseIcon = new MetroTileView.IconView(context, MetroTileView.IconView.PLAY, Color.BLACK);
        playBtn.addView(playPauseIcon, new FrameLayout.LayoutParams(playIconSz, playIconSz, Gravity.CENTER));
        playBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.togglePlayPause();
            }
        });
        LinearLayout.LayoutParams ppLp = new LinearLayout.LayoutParams(playBtnSz, playBtnSz);
        ppLp.rightMargin = btnGap;
        ctrlRow.addView(playBtn, ppLp);

        MetroTileView.PressFrame nextBtn = new MetroTileView.PressFrame(context);
        nextBtn.addView(new MetroTileView.IconView(context, MetroTileView.IconView.NEXT, Theme.TEXT_PRIMARY),
                new FrameLayout.LayoutParams(cIcon, cIcon, Gravity.CENTER));
        nextBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.skipToNext();
            }
        });
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(cBtn, cBtn);
        nLp.rightMargin = t.dp(16f);
        ctrlRow.addView(nextBtn, nLp);

        progressView = new DeskClockProgressView(context, t);
        ctrlRow.addView(progressView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        infoCol.addView(ctrlRow, clp);

        if (t.screenWidthPx > 0 && t.screenHeightPx > 0) {
            lastW = t.screenWidthPx;
            lastH = t.screenHeightPx;
            applyLayoutForSize(t.screenWidthPx, t.screenHeightPx);
        }
        refresh();
    }

    public void setScreenActive(boolean active) {
        this.screenActive = active;
        handler.removeCallbacks(secondTickRunnable);
        handler.removeCallbacks(dimRunnable);
        if (active) {
            digitsView.tickTime();
            updateProgress();
            handler.postDelayed(secondTickRunnable, 1000L);
            applyDimState(false);
            scheduleDim();
        } else {
            applyDimState(false);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        setScreenActive(false);
        super.onDetachedFromWindow();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN || ev.getAction() == MotionEvent.ACTION_UP) {
            if (isHudDimmed) {
                applyDimState(false);
            }
            scheduleDim();
        }
        return super.dispatchTouchEvent(ev);
    }

    private void scheduleDim() {
        handler.removeCallbacks(dimRunnable);
        if (screenActive) {
            handler.postDelayed(dimRunnable, 4000L);
        }
    }

    private void applyDimState(boolean dimmed) {
        this.isHudDimmed = dimmed;
        digitsView.setDimmed(dimmed);
        int textAlphaColor = dimmed ? 0x45AAAAAA : 0xADFFFFFF;
        dateView.setTextColor(dimmed ? Theme.withAlpha(appState.accentColor, 100) : appState.accentColor);
        modelView.setTextColor(dimmed ? 0x28FFFFFF : 0x61FFFFFF);
        batteryView.setTextColor(appState.isCharging
                ? Theme.withAlpha(appState.accentColor, dimmed ? 100 : 255)
                : (dimmed ? 0x40FFFFFF : 0x8CFFFFFF));
        trackTitleView.setTextColor(dimmed ? 0x60FFFFFF : Theme.TEXT_PRIMARY);
        trackArtistView.setTextColor(textAlphaColor);
        progressView.setDimmed(dimmed);

        Context ctx = getContext();
        if (ctx instanceof Activity) {
            Window window = ((Activity) ctx).getWindow();
            if (window != null) {
                WindowManager.LayoutParams lp = window.getAttributes();
                float target = dimmed ? 0.15f : -1f;
                if (Math.abs(lp.screenBrightness - target) > 0.01f) {
                    lp.screenBrightness = target;
                    window.setAttributes(lp);
                }
            }
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        if (w > 0 && h > 0 && (w != lastW || h != lastH)) {
            lastW = w;
            lastH = h;
            applyLayoutForSize(w, h);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    private void applyLayoutForSize(int w, int h) {
        if (w <= 0 || h <= 0) return;
        Theme t = appState.theme;
        boolean landscape = w > h;
        digitsView.setLandscapeMode(landscape);
        discView.setHalfPeekBottom(false);
        discView.setHalfPeekRight(false);

        LayoutParams dlp = (LayoutParams) discView.getLayoutParams();
        LayoutParams ilp = (LayoutParams) infoCol.getLayoutParams();
        int orientKey = landscape ? 1 : 0;

        if (landscape) {
            int discSize = Math.max(t.dp(180f), Math.round(h * 1.06f));
            discView.setPreferredArtPx(Math.min(512, discSize));
            dlp.width = discSize;
            dlp.height = discSize;
            dlp.gravity = Gravity.RIGHT | Gravity.CENTER_VERTICAL;
            dlp.rightMargin = -Math.round(discSize * 0.30f);
            dlp.bottomMargin = 0;

            if (lastScrimOrientation != orientKey) {
                lastScrimOrientation = orientKey;
                scrimView.setBackgroundDrawable(new GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{0xEB000000, 0xC7000000, 0x2E000000}));
            }

            int padL = t.dp(32f);
            int padT = t.statusBarHeightPx + t.dp(14f);
            int padR = t.pageMarginPx;
            int padB = t.dp(18f);
            if (infoCol.getPaddingLeft() != padL || infoCol.getPaddingTop() != padT
                    || infoCol.getPaddingRight() != padR || infoCol.getPaddingBottom() != padB) {
                infoCol.setPadding(padL, padT, padR, padB);
            }
            ilp.width = Math.round(w * 0.65f);
            ilp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            ilp.gravity = Gravity.LEFT;
        } else {
            int discSize = Math.max(t.dp(160f), Math.round(Math.min(w * 1.02f, h * 0.56f)));
            discView.setPreferredArtPx(Math.min(512, discSize));
            dlp.width = discSize;
            dlp.height = discSize;
            dlp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            dlp.rightMargin = 0;
            dlp.bottomMargin = -Math.round(discSize * 0.46f);

            if (lastScrimOrientation != orientKey) {
                lastScrimOrientation = orientKey;
                scrimView.setBackgroundDrawable(new GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{0xEB000000, 0xCC000000, 0x33000000}));
            }

            int padL = t.pageMarginPx;
            int padT = t.statusBarHeightPx + t.dp(14f);
            int padR = t.pageMarginPx;
            int padB = Math.round(discSize * 0.54f) + t.dp(12f);
            if (infoCol.getPaddingLeft() != padL || infoCol.getPaddingTop() != padT
                    || infoCol.getPaddingRight() != padR || infoCol.getPaddingBottom() != padB) {
                infoCol.setPadding(padL, padT, padR, padB);
            }
            ilp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            ilp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            ilp.gravity = -1;
        }
    }

    public void refresh() {
        digitsView.setAccentColor(appState.accentColor);
        playCircleBg.setColor(appState.accentColor);
        watermarkView.setTextColor(Theme.withAlpha(appState.accentColor, 20));
        progressView.setAccentColor(appState.accentColor);
        updateDateBattery();

        Song song = appState.getCurrentSong();
        boolean playing = appState.isPlaying();
        if (song != null) {
            String wm = (song.artist != null && song.artist.trim().length() > 0)
                    ? song.artist.toUpperCase(Locale.US) : "MATAOTO";
            watermarkView.setText(wm);
            trackTitleView.setText(song.title);
            String sub = (song.album != null && song.album.length() > 0)
                    ? (song.artist + " \u2014 " + song.album) : song.artist;
            trackArtistView.setText(sub);
            discView.bind(song.artworkUri, song.title, appState.accentColor, playing,
                    appState.discRotationEnabled, appState.imageLoader);
        } else {
            watermarkView.setText("MATAOTO");
            trackTitleView.setText(appState.strings.nothingPlaying);
            trackArtistView.setText("");
            discView.bind(null, "MATAOTO", appState.accentColor, false, false, appState.imageLoader);
        }
        playPauseIcon.setIcon(playing ? MetroTileView.IconView.PAUSE : MetroTileView.IconView.PLAY);
        playPauseIcon.setIconColor(Color.BLACK);
        updateProgress();
    }

    public void updateProgress() {
        long dur = Math.max(0L, appState.getDurationMs());
        long pos = Math.max(0L, appState.getCurrentPositionMs());
        if (dur > 0L && pos > dur) pos = dur;
        progressView.update(pos, dur);
    }

    public void updateDateBattery() {
        Calendar cal = Calendar.getInstance();
        String dateStr;
        if (appState.strings != null && appState.strings.isJapanese) {
            dateStr = new SimpleDateFormat("yyyy.MM.dd EEEE", Locale.JAPANESE).format(cal.getTime());
        } else {
            dateStr = new SimpleDateFormat("EEEE, MMMM d", Locale.ENGLISH)
                    .format(cal.getTime()).toUpperCase(Locale.US);
        }
        dateView.setText(dateStr);
        dateView.setTextColor(isHudDimmed ? Theme.withAlpha(appState.accentColor, 100) : appState.accentColor);

        if (appState.showDeviceInfo && Build.MODEL != null && Build.MODEL.length() > 0) {
            modelView.setVisibility(VISIBLE);
            modelView.setText(Build.MODEL + "  \u00B7  ");
            modelView.setTextColor(isHudDimmed ? 0x28FFFFFF : 0x61FFFFFF);
        } else {
            modelView.setVisibility(GONE);
        }

        if (appState.batteryLevel >= 0) {
            batteryView.setVisibility(VISIBLE);
            batteryView.setText(appState.batteryLevel + (appState.isCharging ? "% CHG" : "%"));
            batteryView.setTextColor(appState.isCharging
                    ? Theme.withAlpha(appState.accentColor, isHudDimmed ? 100 : 255)
                    : (isHudDimmed ? 0x40FFFFFF : 0x8CFFFFFF));
        } else {
            batteryView.setVisibility(GONE);
        }
    }

    /** Thin 2dp progress track + MM:SS / MM:SS counter matching DeskClockProgressLine. */
    private static final class DeskClockProgressView extends LinearLayout {
        private final View trackBg;
        private final View fillView;
        private final TextView timeLabel;
        private int accentColor = Theme.DEFAULT_ACCENT;
        private boolean dimmed = false;
        private long lastPosSec = -1L;
        private long lastDurSec = -1L;

        DeskClockProgressView(Context context, Theme theme) {
            super(context);
            setOrientation(VERTICAL);

            int trackH = Math.max(2, theme.dp(2f));
            FrameLayout barBox = new FrameLayout(context);
            trackBg = new View(context);
            trackBg.setBackgroundColor(0x29FFFFFF);
            barBox.addView(trackBg, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, trackH));

            fillView = new View(context);
            fillView.setBackgroundColor(accentColor);
            barBox.addView(fillView, new FrameLayout.LayoutParams(0, trackH));
            addView(barBox, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, trackH));

            timeLabel = new TextView(context);
            timeLabel.setTypeface(theme.regularFont);
            timeLabel.setTextColor(0x80FFFFFF);
            timeLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            timeLabel.setSingleLine(true);
            LayoutParams tlp = new LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = theme.dp(4f);
            addView(timeLabel, tlp);
        }

        void setAccentColor(int color) {
            this.accentColor = color;
            fillView.setBackgroundColor(Theme.withAlpha(color, dimmed ? 100 : 255));
        }

        void setDimmed(boolean dimmed) {
            if (this.dimmed != dimmed) {
                this.dimmed = dimmed;
                fillView.setBackgroundColor(Theme.withAlpha(accentColor, dimmed ? 100 : 255));
                trackBg.setBackgroundColor(dimmed ? 0x14FFFFFF : 0x29FFFFFF);
                timeLabel.setTextColor(dimmed ? 0x38FFFFFF : 0x80FFFFFF);
            }
        }

        void update(long posMs, long durMs) {
            int barW = trackBg.getWidth();
            float frac = durMs > 0L ? Math.max(0f, Math.min(1f, (float) posMs / durMs)) : 0f;
            if (barW > 0) {
                int targetW = Math.round(barW * frac);
                ViewGroup.LayoutParams lp = fillView.getLayoutParams();
                if (lp.width != targetW) {
                    lp.width = targetW;
                    fillView.setLayoutParams(lp);
                }
            }
            long posSec = posMs / 1000L;
            long durSec = durMs / 1000L;
            if (posSec != lastPosSec || durSec != lastDurSec) {
                lastPosSec = posSec;
                lastDurSec = durSec;
                timeLabel.setText(TracksPageView.formatDuration(posMs)
                        + " / " + TracksPageView.formatDuration(durMs));
            }
        }
    }

    /**
     * Zero-allocation Canvas clock: stacked HH / mm in Portrait, single-line H:mm in Landscape,
     * with accent :ss and dirty-rect invalidation for seconds.
     */
    public static final class DeskClockDigitsView extends View {
        private final Paint hourPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint minPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint secPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ampmPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private final Calendar cal = Calendar.getInstance();
        private final char[] hourChars = new char[2];
        private final char[] minChars = new char[2];
        private final char[] inlineChars = new char[5];
        private int inlineLen = 5;
        private final char[] secChars = new char[3];
        private final char[] ampmChars = new char[2];
        private final Rect secDirtyRect = new Rect();

        private int lastMin = -1;
        private int lastHour = -1;
        private int lastSec = -1;
        private int accentColor = Theme.DEFAULT_ACCENT;
        private boolean isLandscape = false;
        private boolean dimmed = false;
        private final Theme theme;

        public DeskClockDigitsView(Context context, Theme theme) {
            super(context);
            this.theme = theme;
            hourPaint.setTypeface(theme.lightFont);
            minPaint.setTypeface(theme.lightFont);
            secPaint.setTypeface(theme.lightFont);
            ampmPaint.setTypeface(theme.regularFont);
            updatePaintColors();
        }

        public void setAccentColor(int color) {
            this.accentColor = color;
            updatePaintColors();
            invalidate();
        }

        public void setDimmed(boolean dimmed) {
            if (this.dimmed != dimmed) {
                this.dimmed = dimmed;
                updatePaintColors();
                invalidate();
            }
        }

        public void setLandscapeMode(boolean landscape) {
            if (this.isLandscape != landscape) {
                this.isLandscape = landscape;
                requestLayout();
                invalidate();
            }
        }

        private void updatePaintColors() {
            int digitAlpha = dimmed ? 90 : 245;
            int secAlpha = dimmed ? 100 : 255;
            hourPaint.setColor(Theme.withAlpha(0xFFFFFFFF, digitAlpha));
            minPaint.setColor(Theme.withAlpha(0xFFFFFFFF, digitAlpha));
            secPaint.setColor(Theme.withAlpha(accentColor, secAlpha));
            ampmPaint.setColor(Theme.withAlpha(Theme.TEXT_MUTED, dimmed ? 70 : 220));
        }

        public void tickTime() {
            cal.setTimeInMillis(System.currentTimeMillis());
            boolean is24 = DateFormat.is24HourFormat(getContext());
            int rawHour = cal.get(is24 ? Calendar.HOUR_OF_DAY : Calendar.HOUR);
            if (!is24 && rawHour == 0) rawHour = 12;
            int min = cal.get(Calendar.MINUTE);
            int sec = cal.get(Calendar.SECOND);

            hourChars[0] = (char) ('0' + (rawHour / 10));
            hourChars[1] = (char) ('0' + (rawHour % 10));
            minChars[0] = (char) ('0' + (min / 10));
            minChars[1] = (char) ('0' + (min % 10));

            int idx = 0;
            if (is24 || rawHour >= 10) {
                inlineChars[idx++] = (char) ('0' + (rawHour / 10));
            }
            inlineChars[idx++] = (char) ('0' + (rawHour % 10));
            inlineChars[idx++] = ':';
            inlineChars[idx++] = minChars[0];
            inlineChars[idx++] = minChars[1];
            inlineLen = idx;

            secChars[0] = ':';
            secChars[1] = (char) ('0' + (sec / 10));
            secChars[2] = (char) ('0' + (sec % 10));
            if (is24) {
                ampmChars[0] = ' ';
                ampmChars[1] = ' ';
            } else {
                boolean pm = cal.get(Calendar.AM_PM) == Calendar.PM;
                ampmChars[0] = pm ? 'P' : 'A';
                ampmChars[1] = 'M';
            }

            if (rawHour != lastHour || min != lastMin) {
                lastHour = rawHour;
                lastMin = min;
                lastSec = sec;
                invalidate();
            } else if (sec != lastSec) {
                lastSec = sec;
                if (!secDirtyRect.isEmpty()) {
                    invalidate(secDirtyRect);
                } else {
                    invalidate();
                }
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            float baseSp = isLandscape
                    ? (theme.isCompact ? 62f : 84f)
                    : (theme.isCompact ? 70f : 96f);
            float bigPx = theme.spF(baseSp);
            hourPaint.setTextSize(bigPx);
            minPaint.setTextSize(bigPx);
            secPaint.setTextSize(bigPx * (isLandscape ? 0.32f : 0.34f));
            ampmPaint.setTextSize(theme.spF(13f));

            int desiredH = Math.round(bigPx * (isLandscape ? 1.05f : 1.88f));
            setMeasuredDimension(w, resolveSize(desiredH, heightMeasureSpec));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float bigPx = hourPaint.getTextSize();
            if (isLandscape) {
                float yBase = bigPx * 0.90f;
                canvas.drawText(inlineChars, 0, inlineLen, 0f, yBase, hourPaint);
                float tEnd = hourPaint.measureText(inlineChars, 0, inlineLen);
                float secX = tEnd + theme.dpF(6f);
                canvas.drawText(secChars, 0, 3, secX, yBase, secPaint);

                float secW = secPaint.measureText(secChars, 0, 3);
                if (ampmChars[0] != ' ') {
                    canvas.drawText(ampmChars, 0, 2, secX + secW + theme.dpF(6f), yBase - secPaint.getTextSize() * 1.15f, ampmPaint);
                }
                secDirtyRect.set(
                        Math.max(0, (int) (secX - 4)),
                        Math.max(0, (int) (yBase - secPaint.getTextSize())),
                        Math.min(getWidth(), (int) (secX + secW + 6)),
                        Math.min(getHeight(), (int) (yBase + 8)));
            } else {
                float yHour = bigPx * 0.86f;
                float yMin = bigPx * 1.72f;

                canvas.drawText(hourChars, 0, 2, 0f, yHour, hourPaint);
                float hEnd = hourPaint.measureText(hourChars, 0, 2);
                if (ampmChars[0] != ' ') {
                    canvas.drawText(ampmChars, 0, 2, hEnd + theme.dpF(6f), yHour, ampmPaint);
                }

                canvas.drawText(minChars, 0, 2, 0f, yMin, minPaint);
                float mEnd = minPaint.measureText(minChars, 0, 2);
                float secX = mEnd + theme.dpF(6f);
                canvas.drawText(secChars, 0, 3, secX, yMin, secPaint);

                float secW = secPaint.measureText(secChars, 0, 3);
                secDirtyRect.set(
                        Math.max(0, (int) (secX - 4)),
                        Math.max(0, (int) (yMin - secPaint.getTextSize())),
                        Math.min(getWidth(), (int) (secX + secW + 6)),
                        Math.min(getHeight(), (int) (yMin + 8)));
            }
        }
    }
}
