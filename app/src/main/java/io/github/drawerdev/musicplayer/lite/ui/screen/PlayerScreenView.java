package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.model.Song;
import io.github.drawerdev.musicplayer.lite.player.PlaybackService;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.DiscView;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.util.Locale;

/**
 * Full-screen Player view with dynamic CD sizing, auto portrait/landscape side-by-side switch,
 * watermark artist backdrop, sleep timer, EQ shortcut (API 9+), and custom Metro seek bar.
 */
public final class PlayerScreenView extends FrameLayout {

    public interface Callbacks {
        void onBack();
        void onOpenEqualizer();
        void onOpenDeskClock();
    }

    private final AppState appState;
    private final Callbacks callbacks;

    private final MetroTileView.PanoramaTitleView watermarkView;
    private final LinearLayout rootCol;
    private final LinearLayout bodyContainer;
    private final FrameLayout discHost;
    private final DiscView discView;
    private final LinearLayout controlsCol;

    private final TextView nowPlayingLabel;
    private final MetroTileView.PressFrame clockBtn;
    private final TextView sleepStatusView;
    private final MetroTileView.IconView eqBtnIcon;
    private final MetroTileView.PressFrame eqBtnFrame;
    private final MetroTileView.IconView sleepIcon;

    private final TextView titleView;
    private final TextView artistView;
    private final MetroSeekBarView seekBar;
    private final TextView elapsedView;
    private final TextView durationView;

    private final MetroTileView.IconView shuffleIcon;
    private final MetroTileView.IconView prevIcon;
    private final GradientDrawable playCircleBg;
    private final MetroTileView.IconView playPauseIcon;
    private final MetroTileView.IconView nextIcon;
    private final MetroTileView.IconView repeatIcon;

    private final LinearLayout transport;
    private final LinearLayout transportExtra;
    private final View transportSpacer;
    private final TransportSlot shuffleSlot;
    private final TransportSlot prevSlot;
    private final TransportSlot playSlot;
    private final TransportSlot nextSlot;
    private final TransportSlot repeatSlot;

    private int lastW = 0;
    private int lastH = 0;
    private int currentBodyOrientation = LinearLayout.VERTICAL;
    private int currentBodyGravity = Gravity.NO_GRAVITY;
    private boolean userScrubbing = false;
    private long scrubPreviewMs = 0L;

    public PlayerScreenView(final Context context, final AppState appState, final Callbacks callbacks) {
        super(context);
        this.appState = appState;
        this.callbacks = callbacks;
        setClickable(true);

        Theme t = appState.theme;

        // Uppercase artist watermark typography in accent @ 12% alpha
        watermarkView = new MetroTileView.PanoramaTitleView(
                context, t, "", t.isCompact ? 58f : 80f, 0, Theme.withAlpha(appState.accentTextColor, 31));
        watermarkView.setLeftPaddingPx(-t.dp(16f));
        FrameLayout.LayoutParams wlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = t.statusBarHeightPx + t.dp(30f);
        addView(watermarkView, wlp);

        rootCol = new LinearLayout(context);
        rootCol.setOrientation(LinearLayout.VERTICAL);
        rootCol.setPadding(0, t.statusBarHeightPx, 0, t.dp(8f));
        addView(rootCol, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Top Bar
        FrameLayout topBar = new FrameLayout(context);
        topBar.setPadding(t.dp(6f), t.dp(8f), t.dp(6f), t.dp(4f));

        int btnSz = t.dp(42f);
        int topIconSz = t.dp(22f);
        MetroTileView.PressFrame backBtn = new MetroTileView.PressFrame(context);
        FrameLayout.LayoutParams biLp = new FrameLayout.LayoutParams(topIconSz, topIconSz, Gravity.CENTER);
        backBtn.addView(new MetroTileView.IconView(context, MetroTileView.IconView.BACK, Theme.TEXT_PRIMARY), biLp);
        backBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) callbacks.onBack();
            }
        });
        LinearLayout leftActions = new LinearLayout(context);
        leftActions.setOrientation(LinearLayout.HORIZONTAL);
        leftActions.setGravity(Gravity.CENTER_VERTICAL);
        leftActions.addView(backBtn, new LinearLayout.LayoutParams(btnSz, btnSz));

        clockBtn = new MetroTileView.PressFrame(context);
        clockBtn.addView(new MetroTileView.IconView(context, MetroTileView.IconView.CLOCK, Theme.TEXT_PRIMARY),
                new FrameLayout.LayoutParams(topIconSz, topIconSz, Gravity.CENTER));
        clockBtn.setContentDescription(appState.strings.deskClock);
        clockBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) callbacks.onOpenDeskClock();
            }
        });
        leftActions.addView(clockBtn, new LinearLayout.LayoutParams(btnSz, btnSz));

        topBar.addView(leftActions, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.LEFT | Gravity.CENTER_VERTICAL));

        LinearLayout centerHdr = new LinearLayout(context);
        centerHdr.setOrientation(LinearLayout.VERTICAL);
        centerHdr.setGravity(Gravity.CENTER_HORIZONTAL);

        nowPlayingLabel = new TextView(context);
        nowPlayingLabel.setText("NOW PLAYING");
        nowPlayingLabel.setTypeface(t.boldFont);
        nowPlayingLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        nowPlayingLabel.setTextColor(appState.accentTextColor);
        nowPlayingLabel.setSingleLine(true);
        centerHdr.addView(nowPlayingLabel);

        sleepStatusView = new TextView(context);
        sleepStatusView.setTypeface(t.regularFont);
        sleepStatusView.setTextColor(0x99FFFFFF);
        sleepStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        sleepStatusView.setSingleLine(true);
        sleepStatusView.setGravity(Gravity.CENTER_HORIZONTAL);
        centerHdr.addView(sleepStatusView);

        topBar.addView(centerHdr, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        LinearLayout rightActions = new LinearLayout(context);
        rightActions.setOrientation(LinearLayout.HORIZONTAL);
        rightActions.setGravity(Gravity.CENTER_VERTICAL);

        MetroTileView.PressFrame sleepBtn = new MetroTileView.PressFrame(context);
        sleepIcon = new MetroTileView.IconView(context, MetroTileView.IconView.MOON, Theme.TEXT_PRIMARY);
        sleepBtn.addView(sleepIcon, new FrameLayout.LayoutParams(topIconSz, topIconSz, Gravity.CENTER));
        sleepBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                showSleepTimerDialog(context);
            }
        });
        rightActions.addView(sleepBtn, new LinearLayout.LayoutParams(btnSz, btnSz));

        eqBtnFrame = new MetroTileView.PressFrame(context);
        eqBtnIcon = new MetroTileView.IconView(context, MetroTileView.IconView.EQUALIZER, Theme.TEXT_PRIMARY);
        eqBtnFrame.addView(eqBtnIcon, new FrameLayout.LayoutParams(topIconSz, topIconSz, Gravity.CENTER));
        eqBtnFrame.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) callbacks.onOpenEqualizer();
            }
        });
        eqBtnFrame.setVisibility(Build.VERSION.SDK_INT >= 9 ? VISIBLE : GONE);
        rightActions.addView(eqBtnFrame, new LinearLayout.LayoutParams(btnSz, btnSz));

        topBar.addView(rightActions, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.RIGHT | Gravity.CENTER_VERTICAL));

        rootCol.addView(topBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Body Container switches between Vertical (Portrait) and Horizontal (Landscape / short height)
        bodyContainer = new LinearLayout(context);
        bodyContainer.setOrientation(LinearLayout.VERTICAL);
        bodyContainer.setGravity(Gravity.NO_GRAVITY);
        bodyContainer.setPadding(t.pageMarginPx, 0, t.pageMarginPx, t.dp(6f));
        rootCol.addView(bodyContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        discHost = new FrameLayout(context);
        discView = new DiscView(context);
        discView.setLightFont(t.lightFont);
        discHost.addView(discView, new FrameLayout.LayoutParams(t.dp(160f), t.dp(160f), Gravity.CENTER));

        controlsCol = new LinearLayout(context);
        controlsCol.setOrientation(LinearLayout.VERTICAL);

        titleView = new TextView(context);
        titleView.setTypeface(t.boldFont);
        titleView.setTextColor(Theme.TEXT_PRIMARY);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, t.isCompact ? 18f : 22f);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setGravity(Gravity.CENTER_HORIZONTAL);
        controlsCol.addView(titleView);

        artistView = new TextView(context);
        artistView.setTypeface(t.regularFont);
        artistView.setTextColor(0xB3FFFFFF);
        artistView.setTextSize(TypedValue.COMPLEX_UNIT_SP, t.isCompact ? 12.5f : 14f);
        artistView.setSingleLine(true);
        artistView.setEllipsize(TextUtils.TruncateAt.END);
        artistView.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = t.dp(4f);
        alp.bottomMargin = t.dp(12f);
        controlsCol.addView(artistView, alp);

        seekBar = new MetroSeekBarView(context);
        seekBar.setSeekListener(new MetroSeekBarView.OnSeekListener() {
            @Override
            public void onScrubbing(long posMs) {
                userScrubbing = true;
                scrubPreviewMs = posMs;
                elapsedView.setText(TracksPageView.formatDuration(posMs));
            }

            @Override
            public void onSeekCommitted(long posMs) {
                userScrubbing = false;
                appState.seekTo(posMs);
                updateProgress();
            }
        });
        controlsCol.addView(seekBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, t.dp(18f)));

        LinearLayout timeRow = new LinearLayout(context);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        elapsedView = new TextView(context);
        elapsedView.setTextColor(0x99FFFFFF);
        elapsedView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        timeRow.addView(elapsedView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        durationView = new TextView(context);
        durationView.setTextColor(0x99FFFFFF);
        durationView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        durationView.setGravity(Gravity.RIGHT);
        timeRow.addView(durationView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        controlsCol.addView(timeRow);

        // Transport row: Shuffle / Prev / Play-Pause / Next / Repeat
        transport = new LinearLayout(context);
        transport.setOrientation(LinearLayout.HORIZONTAL);
        transport.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trLp.topMargin = t.dp(10f);

        int secSz = t.dp(44f);
        int secIconSz = t.dp(20f);
        int skipSz = t.dp(48f);
        int skipIconSz = t.dp(28f);
        int playSz = t.dp(t.isCompact ? 54f : 64f);
        int playIconSz = t.dp(t.isCompact ? 26f : 32f);

        shuffleIcon = new MetroTileView.IconView(context, MetroTileView.IconView.SHUFFLE, 0x66FFFFFF);
        shuffleSlot = addTransportBtn(transport, shuffleIcon, secSz, secIconSz, null, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.toggleShuffle();
            }
        });

        prevIcon = new MetroTileView.IconView(context, MetroTileView.IconView.PREV, Theme.TEXT_PRIMARY);
        prevSlot = addTransportBtn(transport, prevIcon, skipSz, skipIconSz, null, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.skipToPrevious();
            }
        });

        playCircleBg = MetroTileView.createOvalDrawable(appState.accentColor);
        playPauseIcon = new MetroTileView.IconView(context, MetroTileView.IconView.PLAY, appState.onAccentColor);
        playSlot = addTransportBtn(transport, playPauseIcon, playSz, playIconSz, playCircleBg, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.togglePlayPause();
            }
        });

        nextIcon = new MetroTileView.IconView(context, MetroTileView.IconView.NEXT, Theme.TEXT_PRIMARY);
        nextSlot = addTransportBtn(transport, nextIcon, skipSz, skipIconSz, null, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.skipToNext();
            }
        });

        repeatIcon = new MetroTileView.IconView(context, MetroTileView.IconView.REPEAT_OFF, 0x66FFFFFF);
        repeatSlot = addTransportBtn(transport, repeatIcon, secSz, secIconSz, null, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.toggleRepeatMode();
            }
        });

        controlsCol.addView(transport, trLp);

        // Second row, used only when the column is too narrow for five buttons
        transportExtra = new LinearLayout(context);
        transportExtra.setOrientation(LinearLayout.HORIZONTAL);
        transportExtra.setGravity(Gravity.CENTER_VERTICAL);
        transportExtra.setVisibility(GONE);
        transportSpacer = new View(context);
        transportExtra.addView(transportSpacer, new LinearLayout.LayoutParams(0, 0, 1f));
        controlsCol.addView(transportExtra, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bodyContainer.addView(discHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        bodyContainer.addView(controlsCol, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (t.screenWidthPx > 0 && t.screenHeightPx > 0) {
            lastW = t.screenWidthPx;
            lastH = t.screenHeightPx;
            applyLayoutForSize(t.screenWidthPx, t.screenHeightPx);
        }
        refresh();
    }

    private static final class TransportSlot {
        FrameLayout cell;
        MetroTileView.PressFrame btn;
        MetroTileView.IconView icon;
        int size;
        int iconSize;
    }

    private TransportSlot addTransportBtn(
            LinearLayout row,
            MetroTileView.IconView icon,
            int touchSizePx,
            int iconSizePx,
            GradientDrawable circleBg,
            OnClickListener listener
    ) {
        FrameLayout cell = new FrameLayout(getContext());
        MetroTileView.PressFrame btn = new MetroTileView.PressFrame(getContext());
        if (circleBg != null) {
            btn.setBackgroundDrawable(circleBg);
        }
        btn.addView(icon, new FrameLayout.LayoutParams(iconSizePx, iconSizePx, Gravity.CENTER));
        btn.setOnClickListener(listener);
        cell.addView(btn, new FrameLayout.LayoutParams(touchSizePx, touchSizePx, Gravity.CENTER));
        row.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TransportSlot slot = new TransportSlot();
        slot.cell = cell;
        slot.btn = btn;
        slot.icon = icon;
        slot.size = touchSizePx;
        slot.iconSize = iconSizePx;
        return slot;
    }

    private void layoutTransport(int rowW, int bodyH) {
        int sec = shuffleSlot.size;
        int skip = prevSlot.size;
        int play = playSlot.size;
        int sum = 2 * sec + 2 * skip + play;

        if (rowW >= 5 * play) {
            setTransportRows(false);
            sizeSlot(shuffleSlot, 1f, sec);
            sizeSlot(prevSlot, 1f, skip);
            sizeSlot(playSlot, 1f, play);
            sizeSlot(nextSlot, 1f, skip);
            sizeSlot(repeatSlot, 1f, sec);
        } else if (rowW >= 0.9f * sum || bodyH < appState.theme.dp(210f)) {
            // A short screen has no room for a second row, so shrink in proportion
            setTransportRows(false);
            sizeSlot(shuffleSlot, sec, Math.min(sec, rowW * sec / sum));
            sizeSlot(prevSlot, skip, Math.min(skip, rowW * skip / sum));
            sizeSlot(playSlot, play, Math.min(play, rowW * play / sum));
            sizeSlot(nextSlot, skip, Math.min(skip, rowW * skip / sum));
            sizeSlot(repeatSlot, sec, Math.min(sec, rowW * sec / sum));
        } else {
            int minPlay = appState.theme.dp(48f);
            int playW = Math.min(play, rowW - 2 * skip);
            if (playW < minPlay) playW = Math.min(play, Math.round(rowW * 0.42f));
            int sideW = (rowW - playW) / 2;

            setTransportRows(true);
            sizeSlot(prevSlot, sideW, Math.min(skip, sideW));
            sizeSlot(playSlot, playW, playW);
            sizeSlot(nextSlot, sideW, Math.min(skip, sideW));
            // Same weights as the first row keep these right under prev and next
            sizeSlot(shuffleSlot, sideW, Math.min(sec, sideW));
            sizeSlot(repeatSlot, sideW, Math.min(sec, sideW));
            LinearLayout.LayoutParams spLp = (LinearLayout.LayoutParams) transportSpacer.getLayoutParams();
            spLp.weight = playW;
            transportSpacer.setLayoutParams(spLp);
        }
    }

    private void setTransportRows(boolean twoRows) {
        // Reparent only on a change, this runs during measure
        if (twoRows == (shuffleSlot.cell.getParent() == transportExtra)) return;
        LinearLayout from = twoRows ? transport : transportExtra;
        from.removeView(shuffleSlot.cell);
        from.removeView(repeatSlot.cell);
        LinearLayout to = twoRows ? transportExtra : transport;
        to.addView(shuffleSlot.cell, 0);
        to.addView(repeatSlot.cell);
        transportExtra.setVisibility(twoRows ? VISIBLE : GONE);
    }

    private void sizeSlot(TransportSlot slot, float weight, int btnW) {
        LinearLayout.LayoutParams cellLp = (LinearLayout.LayoutParams) slot.cell.getLayoutParams();
        cellLp.weight = weight;
        slot.cell.setLayoutParams(cellLp);

        // Play stays round; the others keep their height as touch area
        boolean isPlay = slot == playSlot;
        FrameLayout.LayoutParams btnLp = (FrameLayout.LayoutParams) slot.btn.getLayoutParams();
        btnLp.width = btnW;
        btnLp.height = isPlay ? btnW : slot.size;
        slot.btn.setLayoutParams(btnLp);

        int iconSz = isPlay ? slot.iconSize * btnW / slot.size : Math.min(slot.iconSize, btnW);
        FrameLayout.LayoutParams iconLp = (FrameLayout.LayoutParams) slot.icon.getLayoutParams();
        iconLp.width = iconSz;
        iconLp.height = iconSz;
        slot.icon.setLayoutParams(iconLp);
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
        int headerApprox = t.statusBarHeightPx + t.dp(50f);
        int footerApprox = t.dp(t.isCompact ? 156f : 184f);
        int availW = Math.max(t.dp(100f), w - t.pageMarginPx * 2);
        int availH = h - headerApprox - footerApprox;
        boolean sideBySide = (availW > availH) || (availH < t.dp(90f));

        int targetOrientation = sideBySide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL;
        int targetGravity = sideBySide ? Gravity.CENTER_VERTICAL : Gravity.NO_GRAVITY;
        if (currentBodyOrientation != targetOrientation) {
            currentBodyOrientation = targetOrientation;
            bodyContainer.setOrientation(targetOrientation);
        }
        if (currentBodyGravity != targetGravity) {
            currentBodyGravity = targetGravity;
            bodyContainer.setGravity(targetGravity);
        }

        LinearLayout.LayoutParams dHostLp = (LinearLayout.LayoutParams) discHost.getLayoutParams();
        FrameLayout.LayoutParams discLp = (FrameLayout.LayoutParams) discView.getLayoutParams();
        LinearLayout.LayoutParams ctrlLp = (LinearLayout.LayoutParams) controlsCol.getLayoutParams();

        int discSz;
        int rowW = availW;
        if (sideBySide) {
            int halfW = Math.round(availW * 0.46f);
            int maxH = Math.max(t.dp(96f), h - headerApprox - t.dp(16f));
            discSz = clamp(Math.round(Math.min(halfW, maxH) * 0.86f), t.dp(96f), t.dp(240f));

            dHostLp.width = halfW;
            dHostLp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            dHostLp.weight = 0f;

            discLp.width = discSz;
            discLp.height = discSz;

            ctrlLp.width = 0;
            ctrlLp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            ctrlLp.weight = 1f;
            ctrlLp.leftMargin = t.dp(12f);
            rowW = availW - halfW - t.dp(12f);
        } else {
            discSz = clamp(Math.round(Math.min(availW, availH) * 0.84f), t.dp(96f), t.dp(260f));

            dHostLp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            dHostLp.height = 0;
            dHostLp.weight = 1f;

            discLp.width = discSz;
            discLp.height = discSz;

            ctrlLp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            ctrlLp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            ctrlLp.weight = 0f;
            ctrlLp.leftMargin = 0;
        }
        discView.setPreferredArtPx(Math.min(512, discSz));
        layoutTransport(rowW, h - headerApprox - t.dp(14f));
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    public void refresh() {
        Strings s = appState.strings;
        Song song = appState.getCurrentSong();
        boolean playing = appState.isPlaying();

        watermarkView.setTextColor(Theme.withAlpha(appState.accentTextColor, 31));
        nowPlayingLabel.setTextColor(appState.accentTextColor);
        clockBtn.setContentDescription(s.deskClock);
        playCircleBg.setColor(appState.accentColor);

        if (song != null) {
            watermarkView.setText(song.artist != null ? song.artist.toUpperCase(Locale.US) : "");
            titleView.setText(song.title);
            String sub = (song.album != null && song.album.length() > 0)
                    ? (song.artist + " \u2014 " + song.album)
                    : song.artist;
            artistView.setText(sub);
            discView.bind(song.artworkUri, song.title, appState.accentColor, playing,
                    appState.discRotationEnabled, appState.imageLoader);
        } else {
            watermarkView.setText("");
            titleView.setText(s.nothingPlaying);
            artistView.setText("");
            discView.bind(null, "", appState.accentColor, false, false, appState.imageLoader);
        }

        playPauseIcon.setIcon(playing ? MetroTileView.IconView.PAUSE : MetroTileView.IconView.PLAY);
        playPauseIcon.setIconColor(appState.onAccentColor);

        shuffleIcon.setIconColor(appState.isShuffleEnabled() ? appState.accentTextColor : 0x66FFFFFF);

        int rep = appState.getRepeatMode();
        if (rep == PlaybackService.REPEAT_ONE) {
            repeatIcon.setIcon(MetroTileView.IconView.REPEAT_ONE);
            repeatIcon.setIconColor(appState.accentTextColor);
        } else if (rep == PlaybackService.REPEAT_ALL) {
            repeatIcon.setIcon(MetroTileView.IconView.REPEAT_ALL);
            repeatIcon.setIconColor(appState.accentTextColor);
        } else {
            repeatIcon.setIcon(MetroTileView.IconView.REPEAT_OFF);
            repeatIcon.setIconColor(0x66FFFFFF);
        }

        eqBtnIcon.setIconColor(appState.eqEnabled ? appState.accentTextColor : Theme.TEXT_PRIMARY);
        seekBar.setAccentColor(appState.accentColor);
        updateSleepBadge();
        updateProgress();
    }

    private void updateSleepBadge() {
        Strings s = appState.strings;
        long endAt = appState.getSleepEndAt();
        boolean eot = appState.isSleepAtEndOfTrack();
        if (eot) {
            sleepIcon.setIconColor(appState.accentTextColor);
            sleepStatusView.setTextColor(0x99FFFFFF);
            sleepStatusView.setText(s.sleepEndOfTrack);
            sleepStatusView.setVisibility(VISIBLE);
        } else if (endAt > System.currentTimeMillis()) {
            long min = Math.max(1L, (endAt - System.currentTimeMillis() + 59999L) / 60000L);
            sleepIcon.setIconColor(appState.accentTextColor);
            sleepStatusView.setTextColor(0x99FFFFFF);
            sleepStatusView.setText(min + " " + s.minutes);
            sleepStatusView.setVisibility(VISIBLE);
        } else {
            sleepIcon.setIconColor(Theme.TEXT_PRIMARY);
            sleepStatusView.setVisibility(GONE);
        }
    }

    public void updateProgress() {
        long dur = appState.getDurationMs();
        long pos = userScrubbing ? scrubPreviewMs : appState.getCurrentPositionMs();
        if (dur < 0L) dur = 0L;
        if (pos < 0L) pos = 0L;
        if (dur > 0L && pos > dur) pos = dur;

        seekBar.setProgress(pos, dur);
        elapsedView.setText(TracksPageView.formatDuration(pos));
        durationView.setText(TracksPageView.formatDuration(dur));
        updateSleepBadge();
    }

    private void showSleepTimerDialog(Context ctx) {
        Strings s = appState.strings;
        String[] labels = {
                s.sleepOff,
                "15 " + s.minutes,
                "30 " + s.minutes,
                "45 " + s.minutes,
                "60 " + s.minutes,
                s.sleepEndOfTrack
        };
        int checked = 0;
        if (appState.isSleepAtEndOfTrack()) checked = 5;
        else if (appState.getSleepEndAt() > System.currentTimeMillis()) checked = -1;

        MetroDialogs.showChoiceDialog(ctx, appState.theme, s.sleepTimer, labels, checked, s.cancel,
                new MetroDialogs.ChoiceCallback() {
                    @Override
                    public void onSelected(int idx) {
                        switch (idx) {
                            case 0: appState.setSleepMinutes(0); break;
                            case 1: appState.setSleepMinutes(15); break;
                            case 2: appState.setSleepMinutes(30); break;
                            case 3: appState.setSleepMinutes(45); break;
                            case 4: appState.setSleepMinutes(60); break;
                            case 5: appState.setSleepEndOfTrack(); break;
                        }
                    }
                });
    }

    /** Crisp flat Metro seek bar rendered directly on Canvas (API 7+ consistent). */
    public static final class MetroSeekBarView extends View {
        public interface OnSeekListener {
            void onScrubbing(long posMs);
            void onSeekCommitted(long posMs);
        }

        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;

        private long posMs = 0L;
        private long durMs = 0L;
        private boolean dragging = false;
        private OnSeekListener listener;

        public MetroSeekBarView(Context context) {
            super(context);
            this.density = context.getResources().getDisplayMetrics().density;
            trackPaint.setColor(0x26FFFFFF);
            fillPaint.setColor(Theme.DEFAULT_ACCENT);
            thumbPaint.setColor(Theme.TEXT_PRIMARY);
        }

        public void setAccentColor(int color) {
            fillPaint.setColor(color);
            invalidate();
        }

        public void setSeekListener(OnSeekListener listener) {
            this.listener = listener;
        }

        public void setProgress(long pos, long dur) {
            if (!dragging) {
                this.posMs = pos;
                this.durMs = dur;
                invalidate();
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (durMs <= 0L) return false;
            int action = event.getAction() & MotionEvent.ACTION_MASK;
            float pad = Math.max(8f * density, 10f);
            float usable = Math.max(1f, getWidth() - pad * 2f);
            float ratio = Math.max(0f, Math.min(1f, (event.getX() - pad) / usable));
            long nextPos = Math.round(ratio * durMs);

            if (action == MotionEvent.ACTION_DOWN) {
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                dragging = true;
                posMs = nextPos;
                invalidate();
                if (listener != null) listener.onScrubbing(nextPos);
                return true;
            } else if (action == MotionEvent.ACTION_MOVE) {
                posMs = nextPos;
                invalidate();
                if (listener != null) listener.onScrubbing(nextPos);
                return true;
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                dragging = false;
                posMs = nextPos;
                invalidate();
                if (listener != null) listener.onSeekCommitted(nextPos);
                return true;
            }
            return super.onTouchEvent(event);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float cy = h * 0.5f;
            float pad = Math.max(6f * density, 8f);
            float left = pad;
            float right = w - pad;
            float trackHalfH = Math.max(1f, 1.5f * density);

            canvas.drawRect(left, cy - trackHalfH, right, cy + trackHalfH, trackPaint);
            float frac = durMs > 0L ? Math.max(0f, Math.min(1f, (float) posMs / durMs)) : 0f;
            float thumbX = left + frac * (right - left);
            canvas.drawRect(left, cy - trackHalfH, thumbX, cy + trackHalfH, fillPaint);

            float thumbR = (dragging ? 6.5f : 3.5f) * density;
            thumbPaint.setColor(dragging ? Theme.TEXT_PRIMARY : fillPaint.getColor());
            canvas.drawCircle(thumbX, cy, thumbR, thumbPaint);
        }
    }
}
