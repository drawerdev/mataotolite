package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import io.github.drawerdev.musicplayer.lite.compat.DiscSpinner;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.data.XperiaColors;
import io.github.drawerdev.musicplayer.lite.device.MusicHome;
import io.github.drawerdev.musicplayer.lite.device.QuietMode;
import io.github.drawerdev.musicplayer.lite.player.AudioOutputs;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.util.List;
import java.util.Locale;

/**
 * Panorama "controls" (Settings) page with Player Device, Accent/Secret Colors,
 * Scan Settings, Display, Audio Settings, and About sections.
 */
public final class SettingsPageView extends ScrollView {

    private static final int[] SLEEP_MINUTES_OPTIONS = { 15, 30, 60 };

    public interface Callbacks {
        void onOpenEqualizer();
        void onOpenLicenses();
        void onOpenAbout();
    }

    private final AppState appState;
    private final Callbacks callbacks;
    private final LinearLayout contentCol;
    private final MetroTileView.PanoramaTitleView titleView;
    private final LinearLayout bodyCol;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int versionTapCount = 0;

    private MetroTileView.WrapLayout sleepChipsRow;
    private TextView sleepStatusTv;
    private boolean attachedToWindow = false;
    private boolean sleepTickScheduled = false;

    private final int scrollTouchSlop;
    private float scrollInterceptDownX;
    private float scrollInterceptDownY;
    private AccentStripScrollView presetScroll;
    private AccentStripScrollView secScroll;
    private int savedPresetScrollX = 0;
    private int savedSecScrollX = 0;

    private final AppState.PlaybackListener playbackListener = new AppState.PlaybackListener() {
        @Override
        public void onPlaybackChanged() {
            updateSleepTimerViews();
        }
    };

    private final Runnable sleepTickRunnable = new Runnable() {
        @Override
        public void run() {
            sleepTickScheduled = false;
            if (!attachedToWindow) return;
            updateSleepTimerViews();
        }
    };

    public SettingsPageView(Context context, AppState appState, Callbacks callbacks) {
        super(context);
        this.appState = appState;
        this.callbacks = callbacks;
        this.scrollTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setVerticalScrollBarEnabled(false);
        setClipChildren(true);
        Theme.disableFadingEdges(this);
        setClipToPadding(false);

        Theme t = appState.theme;
        setPadding(0, 0, 0, t.miniPlayerClearancePx);

        contentCol = new LinearLayout(context);
        contentCol.setOrientation(LinearLayout.VERTICAL);
        contentCol.setClipChildren(false);
        contentCol.setPadding(0, t.statusBarHeightPx, 0, t.dp(16f));
        addView(contentCol, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        titleView = new MetroTileView.PanoramaTitleView(context, t, "controls");
        titleView.setLeftPaddingPx(t.pageMarginPx);
        titleView.setAccentColor(appState.accentColor);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        contentCol.addView(titleView, tlp);

        bodyCol = new LinearLayout(context);
        bodyCol.setOrientation(LinearLayout.VERTICAL);
        bodyCol.setPadding(t.pageMarginPx, 0, t.pageMarginPx, 0);
        contentCol.addView(bodyCol);

        rebuild();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attachedToWindow = true;
        appState.addPlaybackListener(playbackListener);
        updateSleepTimerViews();
    }

    @Override
    protected void onDetachedFromWindow() {
        attachedToWindow = false;
        appState.removePlaybackListener(playbackListener);
        stopSleepTick();
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        int action = ev.getAction() & MotionEvent.ACTION_MASK;
        if (action == MotionEvent.ACTION_DOWN) {
            scrollInterceptDownX = ev.getX();
            scrollInterceptDownY = ev.getY();
        } else if (action == MotionEvent.ACTION_MOVE) {
            float dx = Math.abs(ev.getX() - scrollInterceptDownX);
            float dy = Math.abs(ev.getY() - scrollInterceptDownY);
            if (dx > scrollTouchSlop && dx > dy) {
                return false;
            }
        }
        return super.onInterceptTouchEvent(ev);
    }

    public MetroTileView.PanoramaTitleView getTitleView() {
        return titleView;
    }

    public void rebuild() {
        setPadding(0, 0, 0, appState.theme.miniPlayerClearancePx);
        Context ctx = getContext();
        Theme t = appState.theme;
        Strings s = appState.strings;

        if (presetScroll != null) savedPresetScrollX = presetScroll.getScrollX();
        if (secScroll != null) savedSecScrollX = secScroll.getScrollX();
        presetScroll = null;
        secScroll = null;

        stopSleepTick();
        sleepChipsRow = null;
        sleepStatusTv = null;

        titleView.setText("controls");
        titleView.setAccentColor(appState.accentColor);
        bodyCol.removeAllViews();

        buildPlayerDeviceSection(ctx, t, s);
        buildAccentColorSection(ctx, t, s);
        buildScanSettingsSection(ctx, t, s);
        buildDisplaySection(ctx, t, s);
        buildAudioSection(ctx, t, s);
        buildAboutSection(ctx, t, s);
    }

    private void addSectionHeader(Context ctx, Theme t, String label) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(Theme.TEXT_PRIMARY);
        tv.setTypeface(t.lightFont);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, t.isCompact ? 18f : 20f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = t.dp(18f);
        lp.bottomMargin = t.dp(8f);
        bodyCol.addView(tv, lp);
    }

    private void addToggleRow(
            final Context ctx,
            Theme t,
            String title,
            String desc,
            boolean checked,
            OnClickListener listener
    ) {
        MetroTileView.PressLinear row = new MetroTileView.PressLinear(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, t.dp(8f), 0, t.dp(8f));
        row.setOnClickListener(listener);

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        TextView titleTv = new TextView(ctx);
        titleTv.setText(title);
        titleTv.setTextColor(Theme.TEXT_PRIMARY);
        titleTv.setTypeface(t.lightFont);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        textCol.addView(titleTv);

        if (desc != null && desc.length() > 0) {
            TextView descTv = new TextView(ctx);
            descTv.setText(desc);
            descTv.setTextColor(Theme.TEXT_SECONDARY);
            descTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            textCol.addView(descTv);
        }
        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView pill = new TextView(ctx);
        pill.setText(checked ? "ON" : "OFF");
        pill.setBackgroundColor(checked ? appState.accentColor : Theme.BUTTON_BG);
        pill.setTextColor(checked ? appState.onAccentColor : Theme.TEXT_SECONDARY);
        pill.setTypeface(t.boldFont);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        pill.setGravity(Gravity.CENTER);
        int minW = t.dp(46f);
        pill.setMinimumWidth(minW);
        pill.setPadding(t.dp(10f), t.dp(5f), t.dp(10f), t.dp(5f));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.leftMargin = t.dp(10f);
        row.addView(pill, plp);

        bodyCol.addView(row);
    }

    private void addActionRow(Context ctx, Theme t, String title, String subtitle, OnClickListener listener) {
        MetroTileView.PressLinear row = new MetroTileView.PressLinear(ctx);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, t.dp(8f), 0, t.dp(8f));
        row.setOnClickListener(listener);

        TextView titleTv = new TextView(ctx);
        titleTv.setText(title);
        titleTv.setTextColor(Theme.TEXT_PRIMARY);
        titleTv.setTypeface(t.lightFont);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        row.addView(titleTv);

        if (subtitle != null && subtitle.length() > 0) {
            TextView subTv = new TextView(ctx);
            subTv.setText(subtitle);
            subTv.setTextColor(Theme.TEXT_SECONDARY);
            subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            row.addView(subTv);
        }
        bodyCol.addView(row);
    }

    private void addInfoRow(Context ctx, Theme t, String label, String value) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, t.dp(6f), 0, t.dp(6f));

        TextView lbl = new TextView(ctx);
        lbl.setText(label);
        lbl.setTextColor(Theme.TEXT_PRIMARY);
        lbl.setTypeface(t.lightFont);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        row.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView val = new TextView(ctx);
        val.setText(value);
        val.setTextColor(Theme.TEXT_SECONDARY);
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        row.addView(val);
        bodyCol.addView(row);
    }

    private void buildPlayerDeviceSection(final Context ctx, Theme t, final Strings s) {
        addSectionHeader(ctx, t, s.playerDevice);

        addToggleRow(ctx, t, s.musicHome, s.musicHomeDesc, appState.musicHomeEnabled, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setMusicHomeEnabled(!appState.musicHomeEnabled);
            }
        });

        if (appState.musicHomeEnabled) {
            boolean isDefault = MusicHome.isDefaultHome(ctx);
            addActionRow(ctx, t,
                    s.chooseHomeApp,
                    isDefault ? s.musicHomeIsDefault : s.musicHomeNotDefault,
                    new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            launchChooseHomeApp(ctx, s);
                        }
                    });
        }

        addToggleRow(ctx, t, s.lockScreenPlayer, s.lockScreenPlayerDesc, appState.lockScreenPlayer, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setLockScreenPlayer(!appState.lockScreenPlayer);
            }
        });

        addToggleRow(ctx, t, s.keepScreenOn, s.keepScreenOnDesc, appState.keepScreenOn, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setKeepScreenOn(!appState.keepScreenOn);
            }
        });

        addToggleRow(ctx, t, s.quietMode, s.quietModeDesc, appState.quietModeEnabled, new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!appState.toggleQuietMode()) {
                    Toast.makeText(ctx, s.quietModeNeedsAccess, Toast.LENGTH_LONG).show();
                    try {
                        Intent intent = QuietMode.accessSettingsIntent();
                        if (intent != null) ctx.startActivity(intent);
                    } catch (Throwable ignored) {
                    }
                }
            }
        });

        addToggleRow(ctx, t, s.headphonesOnly, s.headphonesOnlyDesc, appState.headphonesOnly, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setHeadphonesOnly(!appState.headphonesOnly);
            }
        });

        addToggleRow(ctx, t, s.resumePlayback, s.resumePlaybackDesc, appState.resumeEnabled, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setResumeEnabled(!appState.resumeEnabled);
            }
        });

        TextView sleepHdr = new TextView(ctx);
        sleepHdr.setText(s.sleepTimer);
        sleepHdr.setTextColor(Theme.TEXT_PRIMARY);
        sleepHdr.setTypeface(t.lightFont);
        sleepHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        LinearLayout.LayoutParams shLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        shLp.topMargin = t.dp(10f);
        shLp.bottomMargin = t.dp(8f);
        bodyCol.addView(sleepHdr, shLp);

        sleepChipsRow = new MetroTileView.WrapLayout(ctx, t.dp(8f), t.dp(8f));
        bodyCol.addView(sleepChipsRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        sleepStatusTv = new TextView(ctx);
        sleepStatusTv.setTextColor(appState.accentTextColor);
        sleepStatusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        sleepStatusTv.setPadding(0, t.dp(8f), 0, 0);
        sleepStatusTv.setVisibility(View.GONE);
        bodyCol.addView(sleepStatusTv);

        updateSleepTimerViews();
    }

    private void stopSleepTick() {
        if (sleepTickScheduled) {
            handler.removeCallbacks(sleepTickRunnable);
            sleepTickScheduled = false;
        }
    }

    private void updateSleepTimerViews() {
        if (sleepChipsRow == null || sleepStatusTv == null) return;
        Context ctx = getContext();
        Theme t = appState.theme;
        Strings s = appState.strings;

        long now = System.currentTimeMillis();
        long sleepEndAt = appState.getSleepEndAt();
        boolean endOfTrack = appState.isSleepAtEndOfTrack();
        boolean timedActive = !endOfTrack && sleepEndAt > now;

        int activeMinutes = -1;
        if (timedActive) {
            long remMs = sleepEndAt - now;
            for (int i = 0; i < SLEEP_MINUTES_OPTIONS.length; i++) {
                int mins = SLEEP_MINUTES_OPTIONS[i];
                if (remMs <= mins * 60000L) {
                    activeMinutes = mins;
                    break;
                }
            }
        }

        sleepChipsRow.removeAllViews();
        sleepChipsRow.addView(createChip(ctx, t, s.sleepOff, !endOfTrack && !timedActive, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setSleepMinutes(0);
                updateSleepTimerViews();
            }
        }));

        for (int i = 0; i < SLEEP_MINUTES_OPTIONS.length; i++) {
            final int mins = SLEEP_MINUTES_OPTIONS[i];
            sleepChipsRow.addView(createChip(ctx, t, mins + s.minutes, mins == activeMinutes, new OnClickListener() {
                @Override
                public void onClick(View v) {
                    appState.setSleepMinutes(mins);
                    updateSleepTimerViews();
                }
            }));
        }

        sleepChipsRow.addView(createChip(ctx, t, s.sleepEndOfTrack, endOfTrack, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setSleepEndOfTrack();
                updateSleepTimerViews();
            }
        }));

        if (endOfTrack) {
            sleepStatusTv.setText(s.sleepAtEndOfTrack);
            sleepStatusTv.setTextColor(appState.accentTextColor);
            sleepStatusTv.setVisibility(View.VISIBLE);
            stopSleepTick();
        } else if (timedActive) {
            long sec = (sleepEndAt - now) / 1000L;
            sleepStatusTv.setText(String.format(Locale.US, "%s %d:%02d", s.sleepRemaining, sec / 60L, sec % 60L));
            sleepStatusTv.setTextColor(appState.accentTextColor);
            sleepStatusTv.setVisibility(View.VISIBLE);
            if (attachedToWindow && !sleepTickScheduled) {
                sleepTickScheduled = true;
                handler.postDelayed(sleepTickRunnable, 1000L);
            }
        } else {
            sleepStatusTv.setVisibility(View.GONE);
            stopSleepTick();
        }
    }

    private static void launchChooseHomeApp(Context ctx, Strings s) {
        if (MusicHome.needsClearDefaultOnLegacy(ctx)) {
            Toast.makeText(ctx, s.musicHomeClearDefaultHint, Toast.LENGTH_LONG).show();
            Intent settings = MusicHome.homeSettingsIntent(ctx);
            if (settings == null) settings = MusicHome.fallbackSettingsIntent();
            try {
                ctx.startActivity(settings);
            } catch (Throwable ignored) {
            }
            return;
        }
        Intent settings = MusicHome.homeSettingsIntent(ctx);
        Intent intent = settings != null ? settings : MusicHome.chooseHomeIntent(ctx);
        try {
            ctx.startActivity(intent);
        } catch (Throwable t) {
            try {
                ctx.startActivity(MusicHome.fallbackSettingsIntent());
            } catch (Throwable ignored) {
            }
        }
    }

    private void buildAccentColorSection(Context ctx, Theme t, Strings s) {
        addSectionHeader(ctx, t, s.accentColor);

        int[] presets = XperiaColors.PRESET_COLORS;
        int swatchSize = t.isCompact ? t.dp(40f) : t.dp(48f);
        int gap = t.dp(16f);

        final AccentStripScrollView pScroll = new AccentStripScrollView(ctx);
        presetScroll = pScroll;
        LinearLayout presetRow = new LinearLayout(ctx);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);
        presetRow.setPadding(0, 0, t.dp(24f), 0);
        for (int i = 0; i < presets.length; i++) {
            presetRow.addView(createColorSwatch(
                    ctx, t, presets[i], swatchSize, i < presets.length - 1 ? gap : 0));
        }
        pScroll.addView(presetRow, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bodyCol.addView(pScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (savedPresetScrollX > 0) {
            final int targetPresetX = savedPresetScrollX;
            pScroll.post(new Runnable() {
                @Override
                public void run() {
                    pScroll.scrollTo(targetPresetX, 0);
                }
            });
        }

        if (XperiaColors.IS_XPERIA || appState.secretColorsUnlocked) {
            TextView secHdr = new TextView(ctx);
            secHdr.setText(s.secretColors);
            secHdr.setTextColor(Theme.TEXT_SECONDARY);
            secHdr.setTypeface(t.regularFont);
            secHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            secHdr.setPadding(0, t.dp(18f), 0, t.dp(10f));
            bodyCol.addView(secHdr);

            List<XperiaColors.SecretColor> secrets = XperiaColors.getOrderedColors();
            final AccentStripScrollView sScroll = new AccentStripScrollView(ctx);
            secScroll = sScroll;
            LinearLayout secRow = new LinearLayout(ctx);
            secRow.setOrientation(LinearLayout.HORIZONTAL);
            secRow.setPadding(0, 0, t.dp(24f), 0);

            XperiaColors.SecretColor selectedSecret = null;
            int dotSize = t.dp(6f);

            for (int i = 0; i < secrets.size(); i++) {
                final XperiaColors.SecretColor sc = secrets.get(i);
                if (selectedSecret == null && (sc.color & 0xFFFFFF) == (appState.accentColor & 0xFFFFFF)) {
                    selectedSecret = sc;
                }

                LinearLayout col = new LinearLayout(ctx);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(Gravity.CENTER_HORIZONTAL);
                col.addView(createColorSwatch(ctx, t, sc.color, swatchSize, 0));

                int mark = XperiaColors.markOf(sc);
                View dot = new View(ctx);
                GradientDrawable dotGd = new GradientDrawable();
                dotGd.setShape(GradientDrawable.OVAL);
                if (mark == XperiaColors.MARK_THIS_DEVICE) {
                    dotGd.setColor(Theme.TEXT_PRIMARY);
                } else if (mark == XperiaColors.MARK_THIS_MODEL) {
                    dotGd.setColor(0x66FFFFFF);
                } else {
                    dotGd.setColor(0x00000000);
                }
                dot.setBackgroundDrawable(dotGd);
                LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dotSize, dotSize);
                dotLp.topMargin = t.dp(6f);
                col.addView(dot, dotLp);

                LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i < secrets.size() - 1) colLp.rightMargin = gap;
                secRow.addView(col, colLp);
            }
            sScroll.addView(secRow, new HorizontalScrollView.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            bodyCol.addView(sScroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (savedSecScrollX > 0) {
                final int targetSecX = savedSecScrollX;
                sScroll.post(new Runnable() {
                    @Override
                    public void run() {
                        sScroll.scrollTo(targetSecX, 0);
                    }
                });
            }

            TextView selectedLabelTv = new TextView(ctx);
            selectedLabelTv.setTextColor(Theme.TEXT_SECONDARY);
            selectedLabelTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            selectedLabelTv.setPadding(0, t.dp(4f), 0, 0);
            if (selectedSecret != null) {
                int mark = XperiaColors.markOf(selectedSecret);
                if (mark == XperiaColors.MARK_THIS_DEVICE) {
                    selectedLabelTv.setText(selectedSecret.name + " \u00B7 " + s.thisDeviceColor);
                } else if (mark == XperiaColors.MARK_THIS_MODEL) {
                    selectedLabelTv.setText(selectedSecret.name + " \u00B7 " + s.thisModelColor);
                } else {
                    selectedLabelTv.setText(selectedSecret.name);
                }
            } else {
                selectedLabelTv.setText("");
            }
            bodyCol.addView(selectedLabelTv);
        }
    }

    private View createColorSwatch(Context ctx, Theme t, final int color, int sizePx, int rightMargin) {
        MetroTileView.PressFrame sw = new MetroTileView.PressFrame(ctx);
        boolean selected = ((appState.accentColor & 0xFFFFFF) == (color & 0xFFFFFF));
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(color);
        if (selected) {
            gd.setStroke(Math.max(2, t.dp(2f)), color == 0xFFFFFFFF ? Color.BLACK : Color.WHITE);
        }
        sw.setBackgroundDrawable(gd);
        sw.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setAccentColor(color);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sizePx, sizePx);
        lp.rightMargin = rightMargin;
        sw.setLayoutParams(lp);
        return sw;
    }

    /**
     * Horizontal swatch strip that claims horizontal drags in a scrollable direction
     * without stealing vertical scroll gestures or breaking swatch click taps.
     */
    private static final class AccentStripScrollView extends HorizontalScrollView {
        private final int touchSlop;
        private float downX;
        private float downY;
        private boolean horizontalDrag;

        AccentStripScrollView(Context context) {
            super(context);
            this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
            setHorizontalScrollBarEnabled(false);
            Theme.disableFadingEdges(this);
        }

        private boolean canScrollInDirection(float deltaX) {
            if (getChildCount() == 0) return false;
            View child = getChildAt(0);
            int maxScroll = child.getWidth() - (getWidth() - getPaddingLeft() - getPaddingRight());
            if (maxScroll <= 0) return false;
            int sx = getScrollX();
            if (deltaX > 0f) return sx > 0;
            if (deltaX < 0f) return sx < maxScroll;
            return false;
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            int action = ev.getAction() & MotionEvent.ACTION_MASK;
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    downX = ev.getX();
                    downY = ev.getY();
                    horizontalDrag = false;
                    break;
                case MotionEvent.ACTION_MOVE: {
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    if (Math.abs(dx) > touchSlop && Math.abs(dx) >= Math.abs(dy)) {
                        if (canScrollInDirection(dx)) {
                            horizontalDrag = true;
                            requestParentDisallow(true);
                        }
                    }
                    break;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    horizontalDrag = false;
                    requestParentDisallow(false);
                    break;
            }
            return super.onInterceptTouchEvent(ev);
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            int action = ev.getAction() & MotionEvent.ACTION_MASK;
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    downX = ev.getX();
                    downY = ev.getY();
                    break;
                case MotionEvent.ACTION_MOVE: {
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    if (!horizontalDrag && Math.abs(dx) > touchSlop && Math.abs(dx) >= Math.abs(dy)) {
                        if (canScrollInDirection(dx)) {
                            horizontalDrag = true;
                            requestParentDisallow(true);
                        }
                    }
                    break;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    horizontalDrag = false;
                    requestParentDisallow(false);
                    break;
            }
            return super.onTouchEvent(ev);
        }

        private void requestParentDisallow(boolean disallow) {
            ViewParent p = getParent();
            if (p != null) {
                p.requestDisallowInterceptTouchEvent(disallow);
            }
        }
    }

    private void buildScanSettingsSection(Context ctx, Theme t, Strings s) {
        addSectionHeader(ctx, t, s.scanSettings);

        addToggleRow(ctx, t, s.hideShortAudio, s.hideShortAudioDesc, appState.hideShortAudio, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setHideShortAudio(!appState.hideShortAudio);
            }
        });

        if (!appState.availableFolders.isEmpty()) {
            TextView fHdr = new TextView(ctx);
            fHdr.setText(s.scanFolders);
            fHdr.setTextColor(Theme.TEXT_SECONDARY);
            fHdr.setTypeface(t.lightFont);
            fHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            fHdr.setPadding(0, t.dp(8f), 0, t.dp(4f));
            bodyCol.addView(fHdr);

            for (int i = 0; i < appState.availableFolders.size(); i++) {
                final String folder = appState.availableFolders.get(i);
                boolean checked = appState.selectedScanFolders == null
                        || appState.selectedScanFolders.contains(folder);
                int slash = folder.lastIndexOf('/');
                String shortName = (slash >= 0 && slash + 1 < folder.length()) ? folder.substring(slash + 1) : folder;
                addToggleRow(ctx, t, shortName, folder, checked, new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        appState.toggleScanFolder(folder);
                    }
                });
            }
        }

        addActionRow(ctx, t,
                appState.isScanning ? s.scanning : s.reloadLibrary,
                s.reloadLibraryDesc,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        appState.refreshMediaLibrary();
                    }
                });
    }

    private void buildDisplaySection(Context ctx, Theme t, Strings s) {
        addSectionHeader(ctx, t, s.display);

        addToggleRow(ctx, t, s.backgroundArt, s.backgroundArtDesc, appState.backgroundArtEnabled, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setBackgroundArtEnabled(!appState.backgroundArtEnabled);
            }
        });
        if (appState.backgroundArtEnabled) {
            addToggleRow(ctx, t, s.backgroundArtBlur, s.backgroundArtBlurDesc,
                    appState.backgroundArtBlurEnabled, new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            appState.setBackgroundArtBlurEnabled(!appState.backgroundArtBlurEnabled);
                        }
                    });
        }

        addGridCountPicker(ctx, t, s.albumGrid, s.albumGridDesc, appState.albumGridColumns, new ChoiceAction() {
            @Override
            public void onChoose(int cols) {
                appState.setAlbumGridColumns(cols);
            }
        });

        addGridCountPicker(ctx, t, s.artistGrid, s.artistGridDesc, appState.artistGridColumns, new ChoiceAction() {
            @Override
            public void onChoose(int cols) {
                appState.setArtistGridColumns(cols);
            }
        });

        addMiniDiscSizePicker(ctx, t, s);

        String rotationDesc = DiscSpinner.isSupportedVersion()
                ? s.discRotationDesc : s.discRotationUnsupportedDesc;
        addToggleRow(ctx, t, s.discRotation, rotationDesc, appState.discRotationEnabled, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setDiscRotationEnabled(!appState.discRotationEnabled);
            }
        });

        addToggleRow(ctx, t, s.showDeviceInfo, s.showDeviceInfoDesc, appState.showDeviceInfo, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setShowDeviceInfo(!appState.showDeviceInfo);
            }
        });

        // Language selector
        LinearLayout langRow = new LinearLayout(ctx);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        langRow.setGravity(Gravity.CENTER_VERTICAL);
        langRow.setPadding(0, t.dp(8f), 0, t.dp(8f));

        TextView langLbl = new TextView(ctx);
        langLbl.setText(s.language);
        langLbl.setTextColor(Theme.TEXT_PRIMARY);
        langLbl.setTypeface(t.lightFont);
        langLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        langRow.addView(langLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        String resolved = Strings.resolveCode(appState.languageCode);
        langRow.addView(createChip(ctx, t, "English", "en".equals(resolved), new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setLanguage("en");
            }
        }));
        View gap = new View(ctx);
        langRow.addView(gap, new LinearLayout.LayoutParams(t.dp(6f), 1));
        langRow.addView(createChip(ctx, t, "\u65E5\u672C\u8A9E", "ja".equals(resolved), new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setLanguage("ja");
            }
        }));
        bodyCol.addView(langRow);
    }

    private void addMiniDiscSizePicker(Context ctx, Theme t, Strings s) {
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, t.dp(8f), 0, t.dp(8f));

        TextView lbl = new TextView(ctx);
        lbl.setText(s.miniDiscSize);
        lbl.setTextColor(Theme.TEXT_PRIMARY);
        lbl.setTypeface(t.lightFont);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        col.addView(lbl);
        TextView sub = new TextView(ctx);
        sub.setText(s.miniDiscSizeDesc);
        sub.setTextColor(Theme.TEXT_SECONDARY);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        col.addView(sub);

        MetroTileView.WrapLayout chips = new MetroTileView.WrapLayout(ctx, t.dp(8f), t.dp(8f));
        String[] labels = { s.miniDiscSmall, s.miniDiscStandard, s.miniDiscLarge };
        for (int i = 0; i < labels.length; i++) {
            final int step = i;
            chips.addView(createChip(ctx, t, labels[i], appState.miniPlayerDiscSize == step, new OnClickListener() {
                @Override
                public void onClick(View v) {
                    appState.setMiniPlayerDiscSize(step);
                }
            }));
        }
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = t.dp(8f);
        col.addView(chips, clp);
        bodyCol.addView(col);
    }

    private interface ChoiceAction {
        void onChoose(int value);
    }

    private void addGridCountPicker(
            Context ctx, Theme t, String label, String desc, int current, final ChoiceAction action) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, t.dp(8f), 0, t.dp(8f));

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        TextView lbl = new TextView(ctx);
        lbl.setText(label);
        lbl.setTextColor(Theme.TEXT_PRIMARY);
        lbl.setTypeface(t.lightFont);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        textCol.addView(lbl);
        TextView sub = new TextView(ctx);
        sub.setText(desc);
        sub.setTextColor(Theme.TEXT_SECONDARY);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        textCol.addView(sub);
        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        for (int cols = 2; cols <= 4; cols++) {
            final int val = cols;
            View chip = createChip(ctx, t, String.valueOf(cols), current == cols, new OnClickListener() {
                @Override
                public void onClick(View v) {
                    action.onChoose(val);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = t.dp(5f);
            row.addView(chip, lp);
        }
        bodyCol.addView(row);
    }

    private View createChip(Context ctx, Theme t, String label, boolean selected, OnClickListener listener) {
        MetroTileView.PressFrame chip = new MetroTileView.PressFrame(ctx);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(t.dp(4f));
        if (selected) {
            gd.setColor(Theme.withAlpha(appState.accentColor, 64));
            gd.setStroke(Math.max(1, t.dp(1f)), appState.accentColor);
        } else {
            gd.setColor(0x10FFFFFF);
        }
        chip.setBackgroundDrawable(gd);
        chip.setPadding(t.dp(14f), t.dp(8f), t.dp(14f), t.dp(8f));
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(selected ? Theme.TEXT_PRIMARY : 0x99FFFFFF);
        tv.setTypeface(t.regularFont);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        chip.addView(tv);
        chip.setOnClickListener(listener);
        return chip;
    }

    private void buildAudioSection(Context ctx, Theme t, Strings s) {
        addSectionHeader(ctx, t, s.audioSettings);

        if (Build.VERSION.SDK_INT >= 9) {
            addActionRow(ctx, t, s.equalizer, s.equalizerDesc, new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (callbacks != null) callbacks.onOpenEqualizer();
                }
            });
        }

        addInfoRow(ctx, t, s.outputDevice, formatOutputs(s));
        String sr = (appState.sampleRateHz != null) ? (appState.sampleRateHz + " Hz") : "\u2014";
        addInfoRow(ctx, t, s.outputSampleRate, sr);
    }

    private String formatOutputs(Strings s) {
        if (appState.outputKinds == null || appState.outputKinds.isEmpty()) {
            return s.outputSpeaker;
        }
        StringBuilder sb = new StringBuilder();
        for (AudioOutputs.Kind k : appState.outputKinds) {
            if (sb.length() > 0) sb.append(", ");
            switch (k) {
                case WIRED: sb.append(s.outputWired); break;
                case BLUETOOTH: sb.append(s.outputBluetooth); break;
                case USB: sb.append(s.outputUsb); break;
                case OTHER: sb.append(s.outputOther); break;
                default: sb.append(s.outputSpeaker); break;
            }
        }
        return sb.toString();
    }

    private void buildAboutSection(final Context ctx, Theme t, final Strings s) {
        addSectionHeader(ctx, t, s.about);

        addActionRow(ctx, t, s.licenses, s.licensesDesc, new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) callbacks.onOpenLicenses();
            }
        });

        String ver = "";
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            if (pi != null && pi.versionName != null) ver = pi.versionName;
        } catch (Throwable ignored) {
        }

        addActionRow(ctx, t, s.appVersion, ver, new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (appState.secretColorsUnlocked) {
                    Toast.makeText(ctx, s.secretColorsAlready, Toast.LENGTH_SHORT).show();
                    return;
                }
                versionTapCount++;
                if (versionTapCount >= 10) {
                    versionTapCount = 0;
                    appState.unlockSecretColors();
                } else if (versionTapCount >= 5) {
                    int remaining = 10 - versionTapCount;
                    Toast.makeText(ctx, String.format(s.tapsToSecret, remaining), Toast.LENGTH_SHORT).show();
                }
            }
        });

        // The About screen stays the last row of Settings (common drawerdev rule).
        addActionRow(ctx, t, s.aboutTitle, s.aboutRowDesc, new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) callbacks.onOpenAbout();
            }
        });
    }
}
