package io.github.drawerdev.musicplayer.lite.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import io.github.drawerdev.musicplayer.lite.model.Song;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;

/**
 * Floating bottom capsule mini-player matching MoriginalApp's GlobalPlayerControlsFab.
 */
public final class MiniPlayerBar extends FrameLayout {

    public interface Callbacks {
        void onOpenPlayer();
    }

    private final AppState appState;
    private final Callbacks callbacks;

    private final CapsuleLayout capsuleView;
    private final GradientDrawable capsuleBg;
    private final int strokeWidthPx;
    private final TextView titleView;
    private final TextView artistView;
    private final GradientDrawable playCircleBg;
    private final MetroTileView.IconView playPauseIcon;
    private final DiscView discView;
    private int lastAccentColor = 0;

    public MiniPlayerBar(Context context, final AppState appState, final Callbacks callbacks) {
        super(context);
        this.appState = appState;
        this.callbacks = callbacks;
        Theme theme = appState.theme;
        this.strokeWidthPx = Math.max(1, theme.dp(1f));

        // Outer dock absorbs missed touches around the rounded capsule margins.
        setPadding(theme.dp(16f), theme.dp(4f), theme.dp(16f), theme.dp(12f));
        setClickable(true);

        capsuleBg = new GradientDrawable();
        capsuleBg.setShape(GradientDrawable.RECTANGLE);
        capsuleBg.setCornerRadius(theme.dp(28f));
        capsuleBg.setColor(0xE0000000);
        capsuleBg.setStroke(strokeWidthPx, 0x2EFFFFFF);

        capsuleView = new CapsuleLayout(context);
        capsuleView.setOrientation(LinearLayout.HORIZONTAL);
        capsuleView.setGravity(Gravity.CENTER_VERTICAL);
        capsuleView.setMinimumHeight(theme.dp(62f));
        capsuleView.setBackgroundDrawable(capsuleBg);

        LinearLayout textCol = new LinearLayout(context);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setGravity(Gravity.CENTER_VERTICAL);
        textCol.setPadding(theme.dp(18f), theme.dp(8f), theme.dp(8f), theme.dp(8f));

        titleView = new TextView(context);
        titleView.setTextColor(Theme.TEXT_PRIMARY);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        titleView.setTypeface(theme.boldFont);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(titleView);

        artistView = new TextView(context);
        artistView.setTextColor(0xA6FFFFFF);
        artistView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        artistView.setTypeface(theme.regularFont);
        artistView.setSingleLine(true);
        artistView.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(artistView);

        capsuleView.addView(textCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        // Dedicated full-height transport zone so nearby brushes never open the player.
        TransportContainer transportBox = new TransportContainer(context);
        transportBox.setOrientation(LinearLayout.HORIZONTAL);
        transportBox.setGravity(Gravity.CENTER_VERTICAL);
        transportBox.setPadding(theme.dp(2f), theme.dp(6f), theme.dp(6f), theme.dp(6f));
        transportBox.setClickable(true);

        int touchH = theme.dp(42f);
        int smallBtnW = theme.dp(36f);
        int smallIconSize = theme.dp(20f);

        MetroTileView.PressFrame prevBtn = new MetroTileView.PressFrame(context);
        MetroTileView.IconView prevIcon = new MetroTileView.IconView(
                context, MetroTileView.IconView.PREV, Theme.TEXT_PRIMARY);
        FrameLayout.LayoutParams prevIconLp = new FrameLayout.LayoutParams(smallIconSize, smallIconSize);
        prevIconLp.gravity = Gravity.CENTER;
        prevBtn.addView(prevIcon, prevIconLp);
        prevBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.skipToPrevious();
            }
        });
        transportBox.addView(prevBtn, new LinearLayout.LayoutParams(smallBtnW, touchH));

        int playTouchW = theme.dp(40f);
        int playCircleSize = theme.dp(38f);
        int playIconSize = theme.dp(22f);
        MetroTileView.PressFrame playBtn = new MetroTileView.PressFrame(context);
        FrameLayout playCircle = new FrameLayout(context);
        playCircleBg = MetroTileView.createOvalDrawable(appState.accentColor);
        lastAccentColor = appState.accentColor;
        playCircle.setBackgroundDrawable(playCircleBg);
        playPauseIcon = new MetroTileView.IconView(
                context, MetroTileView.IconView.PLAY, Color.BLACK);
        FrameLayout.LayoutParams playIconLp = new FrameLayout.LayoutParams(playIconSize, playIconSize);
        playIconLp.gravity = Gravity.CENTER;
        playCircle.addView(playPauseIcon, playIconLp);
        FrameLayout.LayoutParams playCircleLp = new FrameLayout.LayoutParams(playCircleSize, playCircleSize);
        playCircleLp.gravity = Gravity.CENTER;
        playBtn.addView(playCircle, playCircleLp);
        playBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.togglePlayPause();
            }
        });
        transportBox.addView(playBtn, new LinearLayout.LayoutParams(playTouchW, touchH));

        MetroTileView.PressFrame nextBtn = new MetroTileView.PressFrame(context);
        MetroTileView.IconView nextIcon = new MetroTileView.IconView(
                context, MetroTileView.IconView.NEXT, Theme.TEXT_PRIMARY);
        FrameLayout.LayoutParams nextIconLp = new FrameLayout.LayoutParams(smallIconSize, smallIconSize);
        nextIconLp.gravity = Gravity.CENTER;
        nextBtn.addView(nextIcon, nextIconLp);
        nextBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.skipToNext();
            }
        });
        transportBox.addView(nextBtn, new LinearLayout.LayoutParams(smallBtnW, touchH));

        capsuleView.addView(transportBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout discWrap = new FrameLayout(context);
        discWrap.setPadding(0, theme.dp(8f), theme.dp(8f), theme.dp(8f));
        int discPx = theme.dp(46f);
        discView = new DiscView(context);
        discView.setLightFont(theme.lightFont);
        FrameLayout.LayoutParams discLp = new FrameLayout.LayoutParams(discPx, discPx);
        discLp.gravity = Gravity.CENTER;
        discWrap.addView(discView, discLp);
        capsuleView.addView(discWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        capsuleView.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (appState.getCurrentSong() != null && callbacks != null) {
                    callbacks.onOpenPlayer();
                }
            }
        });

        addView(capsuleView, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    @Override
    protected void dispatchSetPressed(boolean pressed) {
        // Outer dock margin presses must not highlight the capsule or transport buttons.
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        return true;
    }

    @Override
    public void setVisibility(int visibility) {
        if (visibility != VISIBLE && capsuleView != null) {
            capsuleView.setPressed(false);
        }
        super.setVisibility(visibility);
    }

    public void update() {
        Song song = appState.getCurrentSong();
        if (song == null) {
            setVisibility(GONE);
            return;
        }
        setVisibility(VISIBLE);
        if (!TextUtils.equals(titleView.getText(), song.title)) {
            titleView.setText(song.title);
        }
        if (!TextUtils.equals(artistView.getText(), song.artist)) {
            artistView.setText(song.artist);
        }
        if (lastAccentColor != appState.accentColor) {
            lastAccentColor = appState.accentColor;
            playCircleBg.setColor(appState.accentColor);
            capsuleView.refreshVisual();
        }
        playPauseIcon.setIcon(appState.isPlaying() ? MetroTileView.IconView.PAUSE : MetroTileView.IconView.PLAY);
        playPauseIcon.setIconColor(Color.BLACK);
        discView.bind(song.artworkUri, song.title, appState.accentColor,
                appState.isPlaying(), false, appState.imageLoader);
    }

    private final class CapsuleLayout extends LinearLayout {
        CapsuleLayout(Context context) {
            super(context);
        }

        void refreshVisual() {
            if (isPressed()) {
                capsuleBg.setColor(0xEB182222);
                capsuleBg.setStroke(strokeWidthPx, Theme.withAlpha(appState.accentColor, 160));
            } else {
                capsuleBg.setColor(0xE0000000);
                capsuleBg.setStroke(strokeWidthPx, 0x2EFFFFFF);
            }
            invalidate();
        }

        @Override
        protected void dispatchSetPressed(boolean pressed) {
            // Do not forward capsule press into transportBox / prev / play / next.
            refreshVisual();
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            if (isPressed()) {
                canvas.save();
                canvas.scale(0.985f, 0.985f, getWidth() * 0.5f, getHeight() * 0.5f);
                super.dispatchDraw(canvas);
                canvas.restore();
            } else {
                super.dispatchDraw(canvas);
            }
        }
    }

    private static final class TransportContainer extends LinearLayout {
        TransportContainer(Context context) {
            super(context);
        }

        @Override
        protected void dispatchSetPressed(boolean pressed) {
            // Absorb gap touches without pressing sibling transport buttons.
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            return true;
        }
    }
}
