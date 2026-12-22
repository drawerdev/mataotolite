package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.widget.FrameLayout;
import io.github.drawerdev.musicplayer.lite.compat.Api14ScreenReader;
import io.github.drawerdev.musicplayer.lite.model.Song;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.DeskArcView;
import io.github.drawerdev.musicplayer.lite.ui.widget.DeskFaceView;
import io.github.drawerdev.musicplayer.lite.ui.widget.DeskGeometry;
import io.github.drawerdev.musicplayer.lite.ui.widget.DiscView;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Desk clock: a large disc rising from the bottom (from the right in landscape) with the
 * progress as an arc on its rim. Controls appear on touch for 4 seconds; night mode turns
 * the screen black and dim. The layout is computed by {@link DeskGeometry}.
 */
public final class DeskClockScreenView extends FrameLayout {

    public interface Callbacks {
        void onBack();

        void onOpenPlayer();
    }

    private static final long HIDE_DELAY_MS = 4000L;
    private static final float NIGHT_BRIGHTNESS = 0.15f;
    // Burn-in shifts in dp, one per minute; neighbours differ by at most 2dp per axis.
    private static final int[] SHIFT_X = {0, 2, 4, 4, 4, 2, 0, 0, 2};
    private static final int[] SHIFT_Y = {0, 0, 0, 2, 4, 4, 4, 2, 2};

    private final AppState appState;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Calendar cal = Calendar.getInstance();

    private final DiscView discView;
    private final DeskArcView arcView;
    private final DeskFaceView faceView;
    private final View titleHit;
    private final MetroTileView.PressFrame backBtn;
    private final MetroTileView.PressFrame moonBtn;
    private final MetroTileView.PressFrame prevBtn;
    private final MetroTileView.PressFrame playBtn;
    private final MetroTileView.PressFrame nextBtn;
    private final MetroTileView.IconView moonIcon;
    private final MetroTileView.IconView playIcon;

    private int insetLeft = 0;
    private int insetRight = 0;
    private int insetBottom = 0;
    private boolean screenActive = false;
    private boolean screenReader = false;
    private boolean controls = false;
    private boolean swallowing = false;
    private boolean night = false;
    private long shownMinute = -1L;

    private String date = "";
    private String battery = "";
    private String clock = "";
    private String ampm = "";
    private String title = "";
    private String artist = "";

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!screenActive) return;
            if (System.currentTimeMillis() / 60000L != shownMinute) updateDateBattery();
            updateProgress();
            scheduleTick();
        }
    };

    private final Runnable hideRunnable = new Runnable() {
        @Override
        public void run() {
            setControls(false);
        }
    };

    public DeskClockScreenView(Context context, final AppState appState, final Callbacks callbacks) {
        super(context);
        this.appState = appState;
        setClickable(true);
        night = appState.settings.getDeskClockNight();
        Theme t = appState.theme;

        discView = new DiscView(context);
        discView.setLightFont(t.lightFont);
        discView.setPreferredArtPx(512);
        discView.setMaxCompositePx(512);
        discView.setRimDp(0f, 0f);
        addView(discView);

        arcView = new DeskArcView(context);
        addView(arcView);

        faceView = new DeskFaceView(context);
        faceView.setFocusable(true);
        addView(faceView);

        titleHit = new View(context);
        titleHit.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onOpenPlayer();
            }
        });
        addView(titleHit);

        backBtn = createButton(new MetroTileView.IconView(context,
                MetroTileView.IconView.BACK, Theme.TEXT_PRIMARY), 24f, false, new OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onBack();
            }
        });
        moonIcon = new MetroTileView.IconView(context, MetroTileView.IconView.MOON, Theme.TEXT_PRIMARY);
        moonBtn = createButton(moonIcon, 24f, false, new OnClickListener() {
            @Override
            public void onClick(View v) {
                night = !night;
                appState.settings.saveDeskClockNight(night);
                applyMode();
            }
        });
        prevBtn = createButton(new MetroTileView.IconView(context,
                MetroTileView.IconView.PREV, Theme.TEXT_PRIMARY), 48f, true, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.skipToPrevious();
            }
        });
        playIcon = new MetroTileView.IconView(context, MetroTileView.IconView.PLAY,
                appState.accentTextColor);
        playBtn = createButton(playIcon, 48f, true, new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (appState.getCurrentSong() == null) {
                    appState.shuffleAll();
                } else {
                    appState.togglePlayPause();
                }
            }
        });
        nextBtn = createButton(new MetroTileView.IconView(context,
                MetroTileView.IconView.NEXT, Theme.TEXT_PRIMARY), 48f, true, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.skipToNext();
            }
        });

        screenReader = isScreenReaderOn();
        controls = screenReader;
        refresh();
    }

    private MetroTileView.PressFrame createButton(MetroTileView.IconView icon, float iconDp,
            boolean round, OnClickListener listener) {
        Theme t = appState.theme;
        MetroTileView.PressFrame button = new MetroTileView.PressFrame(getContext());
        if (round) {
            GradientDrawable bg = MetroTileView.createOvalDrawable(0x8C000000);
            button.setBackgroundDrawable(bg);
        }
        button.addView(icon, new FrameLayout.LayoutParams(t.dp(iconDp), t.dp(iconDp),
                Gravity.CENTER));
        button.setOnClickListener(listener);
        addView(button);
        return button;
    }

    /** Side and bottom system bar insets; the disc continues behind them. */
    public void setInsets(int left, int right, int bottom) {
        if (left != insetLeft || right != insetRight || bottom != insetBottom) {
            insetLeft = left;
            insetRight = right;
            insetBottom = bottom;
            requestLayout();
        }
    }

    public void setScreenActive(boolean active) {
        screenActive = active;
        handler.removeCallbacks(tickRunnable);
        handler.removeCallbacks(hideRunnable);
        swallowing = false;
        screenReader = isScreenReaderOn();
        setControls(screenReader);
        applyBrightness();
        if (active) {
            updateDateBattery();
            updateProgress();
            scheduleTick();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        setScreenActive(false);
        super.onDetachedFromWindow();
    }

    /** Every second while playing (arc and elapsed time), otherwise at the next minute. */
    private void scheduleTick() {
        handler.removeCallbacks(tickRunnable);
        if (!screenActive) return;
        long delay = 60000L - (System.currentTimeMillis() % 60000L) + 20L;
        if (appState.isPlaying()) delay = Math.min(delay, 1000L);
        handler.postDelayed(tickRunnable, delay);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int action = ev.getAction() & MotionEvent.ACTION_MASK;
        boolean end = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
        if (action == MotionEvent.ACTION_DOWN) {
            handler.removeCallbacks(hideRunnable);
            // The touch that reveals the controls does nothing else.
            swallowing = !controls;
            if (swallowing) setControls(true);
        }
        if (!swallowing) super.dispatchTouchEvent(ev);
        if (end) {
            swallowing = false;
            hideLater();
        }
        return true;
    }

    private void hideLater() {
        handler.removeCallbacks(hideRunnable);
        if (screenActive && !screenReader) handler.postDelayed(hideRunnable, HIDE_DELAY_MS);
    }

    private void setControls(boolean visible) {
        controls = visible;
        applyVisibility();
        updateProgress();
        requestLayout();
    }

    private void applyVisibility() {
        int shown = controls ? VISIBLE : GONE;
        int skip = controls && appState.getCurrentSong() != null ? VISIBLE : GONE;
        backBtn.setVisibility(shown);
        moonBtn.setVisibility(shown);
        playBtn.setVisibility(shown);
        titleHit.setVisibility(shown);
        prevBtn.setVisibility(skip);
        nextBtn.setVisibility(skip);
    }

    /** Colors, background and brightness for day or night. */
    private void applyMode() {
        boolean playing = appState.isPlaying();
        int dim = 0x4DFFFFFF;
        setBackgroundColor(night ? 0xFF000000 : 0);
        discView.setVisibility(night ? GONE : VISIBLE);
        faceView.setColors(
                night ? dim : appState.accentTextColor,
                night ? dim : (appState.isCharging ? appState.accentTextColor : 0x8CFFFFFF),
                night ? 0x73FFFFFF : 0xF5FFFFFF,
                night ? dim : Theme.TEXT_PRIMARY,
                night ? dim : 0xA6FFFFFF,
                night ? dim : 0x99FFFFFF);
        arcView.setColors(
                night ? Theme.withAlpha(appState.accentColor, 0x73)
                        : (playing ? appState.accentColor : 0x59FFFFFF),
                night ? 0x12FFFFFF : 0x24FFFFFF);
        moonIcon.setIconColor(night ? appState.accentTextColor : Theme.TEXT_PRIMARY);
        playIcon.setIconColor(appState.accentTextColor);
        applyBrightness();
    }

    private void applyBrightness() {
        Context ctx = getContext();
        if (!(ctx instanceof Activity)) return;
        Window window = ((Activity) ctx).getWindow();
        if (window == null) return;
        WindowManager.LayoutParams lp = window.getAttributes();
        float target = screenActive && night ? NIGHT_BRIGHTNESS : -1f;
        if (Math.abs(lp.screenBrightness - target) > 0.01f) {
            lp.screenBrightness = target;
            window.setAttributes(lp);
        }
    }

    private boolean isScreenReaderOn() {
        AccessibilityManager am = (AccessibilityManager)
                getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am == null || !am.isEnabled()) return false;
        return Build.VERSION.SDK_INT < 14 || Api14ScreenReader.isTouchExploring(am);
    }

    public void refresh() {
        Song song = appState.getCurrentSong();
        boolean playing = appState.isPlaying();
        if (song != null) {
            title = song.title != null ? song.title : "";
            artist = song.artist != null ? song.artist : "";
            // No letter on the disc: the title is already large, and the hub would cover it.
            discView.bind(song.artworkUri, "", appState.accentColor, playing,
                    appState.discRotationEnabled, appState.imageLoader);
        } else {
            title = appState.strings.nothingPlaying;
            artist = "";
            discView.bind(null, "", appState.accentColor, false, false, appState.imageLoader);
        }
        playIcon.setIcon(playing ? MetroTileView.IconView.PAUSE : MetroTileView.IconView.PLAY);
        backBtn.setContentDescription(appState.strings.back);
        moonBtn.setContentDescription(appState.strings.nightMode);
        prevBtn.setContentDescription(appState.strings.previousTrack);
        nextBtn.setContentDescription(appState.strings.nextTrack);
        playBtn.setContentDescription(playing ? appState.strings.pause : appState.strings.play);
        applyVisibility();
        applyMode();
        updateDateBattery();
        updateProgress();
        scheduleTick();
    }

    /** Moves the arc, and the elapsed time while the controls are shown. */
    public void updateProgress() {
        long dur = Math.max(0L, appState.getDurationMs());
        long pos = Math.max(0L, appState.getCurrentPositionMs());
        if (dur > 0L && pos > dur) pos = dur;
        boolean hasSong = appState.getCurrentSong() != null;
        arcView.setFraction(hasSong && dur > 0L ? (float) pos / dur : 0f);
        if (controls) faceView.setTime(pos / 1000L, hasSong ? dur / 1000L : -1L);
    }

    /** Brings the clock, date and battery up to date and shifts the picture once a minute. */
    public void updateDateBattery() {
        long now = System.currentTimeMillis();
        shownMinute = now / 60000L;
        cal.setTimeZone(TimeZone.getDefault());
        cal.setTimeInMillis(now);
        boolean is24 = DateFormat.is24HourFormat(getContext());
        int hour = cal.get(is24 ? Calendar.HOUR_OF_DAY : Calendar.HOUR);
        if (!is24 && hour == 0) hour = 12;
        int minute = cal.get(Calendar.MINUTE);
        clock = hour + (minute < 10 ? ":0" : ":") + minute;
        ampm = is24 ? "" : (cal.get(Calendar.AM_PM) == Calendar.PM ? "PM" : "AM");
        if (appState.strings.isJapanese) {
            date = new SimpleDateFormat("yyyy.MM.dd EEEE", Locale.JAPANESE).format(cal.getTime());
        } else {
            date = new SimpleDateFormat("EEEE, MMMM d", Locale.ENGLISH)
                    .format(cal.getTime()).toUpperCase(Locale.US);
        }
        battery = appState.batteryLevel >= 0 ? appState.batteryLevel + "%" : "";

        faceView.setTexts(date, battery, clock, ampm, title, artist);
        faceView.setContentDescription(clock + " " + ampm + ", " + date + ", " + battery);
        titleHit.setContentDescription(
                appState.strings.openNowPlaying + ", " + title + ", " + artist);
        applyMode();

        float density = appState.theme.density;
        int step = (int) (shownMinute % SHIFT_X.length);
        scrollTo(Math.round(SHIFT_X[step] * density), Math.round(SHIFT_Y[step] * density));
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(width, height);
        int w = width - insetLeft - insetRight;
        int h = height - insetBottom;
        if (w <= 0 || h <= 0) return;

        Theme t = appState.theme;
        String longest = "";
        if (appState.getCurrentSong() != null) {
            String d = TracksPageView.formatDuration(appState.getDurationMs());
            longest = d + " / " + d;
        }
        faceView.layoutText(t, insetLeft, w, h, controls, longest);
        DeskGeometry.Out g = faceView.geometry();

        measureExactly(faceView, width, height);
        measureExactly(arcView, width, height);
        int d = Math.round(g.d);
        measureExactly(discView, d, d);
        measureExactly(titleHit, Math.round(g.textWidth), Math.round(g.artistBottom - g.titleTop));
        measureExactly(backBtn, t.dp(40f), t.dp(40f));
        measureExactly(moonBtn, t.dp(40f), t.dp(40f));
        measureExactly(prevBtn, t.dp(64f), t.dp(64f));
        measureExactly(playBtn, t.dp(64f), t.dp(64f));
        measureExactly(nextBtn, t.dp(64f), t.dp(64f));
    }

    private static void measureExactly(View v, int w, int h) {
        v.measure(MeasureSpec.makeMeasureSpec(Math.max(0, w), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(0, h), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int width = right - left;
        int height = bottom - top;
        float w = width - insetLeft - insetRight;
        float h = height - insetBottom;
        if (w <= 0 || h <= 0) return;

        Theme t = appState.theme;
        DeskGeometry.Out g = faceView.geometry();
        float x0 = insetLeft;

        faceView.layout(0, 0, width, height);
        arcView.layout(0, 0, width, height);
        arcView.setArc(x0 + g.cx, g.cy, g.r, g.landscape ? 180f : 270f, g.halfAngle);
        place(discView, x0 + g.cx, g.cy);
        place(titleHit, x0 + t.pageMarginPx + titleHit.getMeasuredWidth() * 0.5f,
                g.titleTop + titleHit.getMeasuredHeight() * 0.5f);

        float half = t.dpF(20f);
        float rowY = Math.max(half, (g.dateTop + g.dateBottom) * 0.5f);
        place(backBtn, x0 + t.pageMarginPx - t.dpF(10f) + half, rowY);
        // In landscape the top right corner belongs to the previous button.
        place(moonBtn, x0 + (g.landscape ? g.dateRight : w - t.dpF(4f)) - half, rowY);

        if (g.landscape) {
            // The disc centre is near the right edge, so the buttons form a column.
            float x = x0 + g.cx;
            // Clear of the disc hub (radius 0.1375d), but never off the screen.
            float gap = Math.min(0.1375f * g.d + t.dpF(38f), h * 0.5f - t.dpF(34f));
            place(playBtn, x, g.cy);
            place(prevBtn, x, g.cy - gap);
            place(nextBtn, x, g.cy + gap);
        } else {
            float y = Math.min(g.cy, h - t.dpF(40f));
            float gap = Math.max(t.dpF(80f), 0.32f * w);
            place(playBtn, x0 + g.cx, y);
            place(prevBtn, x0 + g.cx - gap, y);
            place(nextBtn, x0 + g.cx + gap, y);
        }
    }

    private static void place(View v, float cx, float cy) {
        int w = v.getMeasuredWidth();
        int h = v.getMeasuredHeight();
        int l = Math.round(cx - w * 0.5f);
        int t = Math.round(cy - h * 0.5f);
        v.layout(l, t, l + w, t + h);
    }
}
