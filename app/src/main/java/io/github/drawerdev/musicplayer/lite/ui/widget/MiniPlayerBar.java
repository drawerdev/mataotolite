package io.github.drawerdev.musicplayer.lite.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Scroller;
import android.widget.TextView;
import io.github.drawerdev.musicplayer.lite.R;
import io.github.drawerdev.musicplayer.lite.compat.Api21PlayerActions;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.model.Song;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;

/**
 * Floating bottom capsule with a disc peeking out above it and cut off at the screen edge,
 * or, at the small size, sitting wholly inside it.
 * Tap the capsule to open now playing, fling it sideways for the previous or next track.
 */
public final class MiniPlayerBar extends ViewGroup {

    public interface Callbacks {
        void onOpenPlayer();
    }

    private final AppState appState;
    private final Callbacks callbacks;

    private final View bandView;
    private final GradientDrawable bandBg;
    private final ProgressLine progressLine;
    private final TextColumn textColumn;
    private final TextView titleView;
    private final TextView artistView;
    private final MetroTileView.PressFrame playBtn;
    private final MetroTileView.PressFrame nextBtn;
    private final MetroTileView.IconView playPauseIcon;
    private final DiscView discView;
    private int lastDiscPx = 0;
    private Strings lastStrings;

    private int insetLeft = 0;
    private int insetRight = 0;
    private int insetBottom = 0;

    private final int touchSlop;
    private final int minFlingVelocity;
    private VelocityTracker velocity;
    private float downX;
    private float downY;
    private boolean tracking = false;
    private boolean dragging = false;
    private boolean bandPressed = false;

    public MiniPlayerBar(Context context, final AppState appState, final Callbacks callbacks) {
        super(context);
        this.appState = appState;
        this.callbacks = callbacks;
        Theme theme = appState.theme;
        ViewConfiguration vc = ViewConfiguration.get(context);
        this.touchSlop = vc.getScaledTouchSlop();
        this.minFlingVelocity = vc.getScaledMinimumFlingVelocity() * 3;

        bandView = new View(context);
        bandBg = new GradientDrawable();
        bandBg.setCornerRadius(theme.dp(28f));
        bandBg.setColor(Theme.withAlpha(Theme.BAND_BG, 0xEB));
        bandBg.setStroke(Math.max(1, theme.dp(1f)), 0x2EFFFFFF);
        bandView.setBackgroundDrawable(bandBg);
        addView(bandView);

        textColumn = new TextColumn(context);
        textColumn.setOrientation(LinearLayout.VERTICAL);
        textColumn.setGravity(Gravity.CENTER_VERTICAL);

        titleView = createLine(context, Theme.TEXT_PRIMARY, Math.min(theme.spF(16f), theme.dpF(21f)));
        titleView.setTypeface(theme.boldFont);
        textColumn.addView(titleView);

        artistView = createLine(context, 0xA6FFFFFF, Math.min(theme.spF(12f), theme.dpF(16f)));
        artistView.setTypeface(theme.regularFont);
        LinearLayout.LayoutParams artistLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        artistLp.topMargin = theme.dp(2f);
        textColumn.addView(artistView, artistLp);
        addView(textColumn);

        playPauseIcon = new MetroTileView.IconView(
                context, MetroTileView.IconView.PLAY, appState.accentTextColor);
        playBtn = createButton(context, theme, playPauseIcon, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.togglePlayPause();
            }
        });
        nextBtn = createButton(context, theme, new MetroTileView.IconView(
                context, MetroTileView.IconView.NEXT, Theme.TEXT_PRIMARY), new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.skipToNext();
            }
        });

        progressLine = new ProgressLine(context);
        addView(progressLine);

        discView = new DiscView(context);
        discView.setRimDp(2f, 1f);
        lastDiscPx = theme.miniPlayerDiscPx;
        discView.setPreferredArtPx(lastDiscPx);
        discView.setLightFont(theme.lightFont);
        addView(discView);

        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (appState.getCurrentSong() != null && callbacks != null) {
                    callbacks.onOpenPlayer();
                }
            }
        });
    }

    private static TextView createLine(Context context, int color, float textPx) {
        TextView tv = new TextView(context);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, textPx);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setIncludeFontPadding(false);
        return tv;
    }

    private MetroTileView.PressFrame createButton(Context context, Theme theme,
            MetroTileView.IconView icon, OnClickListener listener) {
        MetroTileView.PressFrame button = new MetroTileView.PressFrame(context);
        int iconPx = theme.dp(28f);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(iconPx, iconPx);
        lp.gravity = Gravity.CENTER;
        button.addView(icon, lp);
        button.setOnClickListener(listener);
        addView(button);
        return button;
    }

    /** Navigation bar insets; the capsule stays inside them, only the disc meets the right one. */
    public void setInsets(int left, int right, int bottom) {
        if (left == insetLeft && right == insetRight && bottom == insetBottom) return;
        insetLeft = left;
        insetRight = right;
        insetBottom = bottom;
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        Theme theme = appState.theme;
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int band = theme.miniPlayerBandPx;
        int disc = theme.miniPlayerDiscPx;
        int button = theme.dp(48f);
        int textWidth = Math.max(0, playLeft(width) - theme.dp(4f) - textLeft());
        int bandWidth = Math.max(0,
                width - insetLeft - insetRight - theme.miniPlayerMarginPx * 2);

        measureExactly(bandView, bandWidth, band);
        measureExactly(textColumn, textWidth, band);
        measureExactly(playBtn, button, button);
        measureExactly(nextBtn, button, button);
        measureExactly(progressLine, Math.max(0, progressRight(width) - progressLeft()),
                theme.dp(2f));
        measureExactly(discView, disc, disc);
        setMeasuredDimension(width, theme.miniPlayerOverhangPx + band
                + theme.miniPlayerBottomGapPx + insetBottom);
    }

    private static void measureExactly(View child, int width, int height) {
        child.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    private int discLeft(int width) {
        if (appState.theme.miniPlayerDiscInside) {
            return bandRight(width) - appState.theme.dp(9f) - appState.theme.miniPlayerDiscPx;
        }
        return width - insetRight - Math.round(appState.theme.miniPlayerDiscPx * 0.9f);
    }

    private int playLeft(int width) {
        return discLeft(width) - appState.theme.dp(48f) * 2;
    }

    private int bandLeft() {
        return insetLeft + appState.theme.miniPlayerMarginPx;
    }

    private int bandRight(int width) {
        return width - insetRight - appState.theme.miniPlayerMarginPx;
    }

    private int textLeft() {
        return bandLeft() + appState.theme.miniPlayerTextInsetPx;
    }

    /** Past the rounded corner. */
    private int progressLeft() {
        return bandLeft() + appState.theme.dp(28f);
    }

    /** Where the disc's edge crosses the top of the capsule, or before the rounded corner. */
    private int progressRight(int width) {
        if (appState.theme.miniPlayerDiscInside) {
            return bandRight(width) - appState.theme.dp(28f);
        }
        return discLeft(width) + Math.round(appState.theme.miniPlayerDiscPx * 0.2f);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        Theme theme = appState.theme;
        int width = r - l;
        int top = theme.miniPlayerOverhangPx;
        place(bandView, bandLeft(), top);
        place(progressLine, progressLeft(), top);
        place(textColumn, textLeft(), top);
        int buttonTop = top + (theme.miniPlayerBandPx - theme.dp(48f)) / 2;
        place(playBtn, playLeft(width), buttonTop);
        place(nextBtn, playLeft(width) + theme.dp(48f), buttonTop);
        int discTop = theme.miniPlayerDiscInside
                ? top + (theme.miniPlayerBandPx - theme.miniPlayerDiscPx) / 2 : 0;
        place(discView, discLeft(width), discTop);
    }

    private static void place(View child, int left, int top) {
        child.layout(left, top, left + child.getMeasuredWidth(), top + child.getMeasuredHeight());
    }

    /** The disc covers the right margin, so only the left one is excluded. */
    private boolean inBand(float x, float y) {
        int top = appState.theme.miniPlayerOverhangPx;
        return x >= bandView.getLeft() && y >= top && y < top + appState.theme.miniPlayerBandPx;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        switch (event.getAction() & MotionEvent.ACTION_MASK) {
            case MotionEvent.ACTION_DOWN:
                startGesture(event);
                return false;
            case MotionEvent.ACTION_MOVE:
                return trackMove(event);
            default:
                return false;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getAction() & MotionEvent.ACTION_MASK) {
            case MotionEvent.ACTION_DOWN:
                // The overhang above the band belongs to the list behind.
                if (event.getY() < appState.theme.miniPlayerOverhangPx) return false;
                setBandPressed(inBand(event.getX(), event.getY()));
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    velocity.addMovement(event);
                    follow(event.getX() - downX);
                } else {
                    trackMove(event);
                    if (!inBand(event.getX(), event.getY())) setBandPressed(false);
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    fling(event);
                } else if (bandPressed) {
                    performClick();
                }
                endGesture();
                return true;
            case MotionEvent.ACTION_CANCEL:
                endGesture();
                return true;
            default:
                return true;
        }
    }

    private void startGesture(MotionEvent event) {
        endGesture();
        downX = event.getX();
        downY = event.getY();
        tracking = inBand(downX, downY);
        if (tracking) {
            velocity = VelocityTracker.obtain();
            velocity.addMovement(event);
        }
    }

    /** Returns true once the movement is a horizontal drag. */
    private boolean trackMove(MotionEvent event) {
        if (!tracking) return false;
        velocity.addMovement(event);
        if (dragging) return true;
        float dx = event.getX() - downX;
        float dy = event.getY() - downY;
        if (Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
            dragging = true;
            setBandPressed(false);
            ViewParent parent = getParent();
            if (parent != null) parent.requestDisallowInterceptTouchEvent(true);
            follow(dx);
            return true;
        }
        if (Math.abs(dy) > touchSlop) {
            // Vertical movement is neither a tap nor a fling.
            tracking = false;
            setBandPressed(false);
        }
        return false;
    }

    private void follow(float dx) {
        float max = appState.theme.dpF(40f);
        textColumn.drag(Math.round(Math.max(-max, Math.min(max, dx * 0.35f))));
    }

    private void fling(MotionEvent event) {
        velocity.addMovement(event);
        velocity.computeCurrentVelocity(1000);
        float dx = event.getX() - downX;
        float vx = velocity.getXVelocity();
        if (Math.abs(dx) >= appState.theme.dpF(56f)
                || (Math.abs(vx) >= minFlingVelocity && vx * dx > 0f)) {
            if (dx > 0f) {
                appState.skipToPrevious();
            } else {
                appState.skipToNext();
            }
        }
    }

    private void endGesture() {
        if (velocity != null) {
            velocity.recycle();
            velocity = null;
        }
        tracking = false;
        dragging = false;
        setBandPressed(false);
        textColumn.settle();
    }

    private void setBandPressed(boolean pressed) {
        if (bandPressed == pressed) return;
        bandPressed = pressed;
        bandBg.setColor(Theme.withAlpha(pressed ? Theme.BAND_PRESSED_BG : Theme.BAND_BG, 0xEB));
        bandView.invalidate();
    }

    @Override
    protected void dispatchSetPressed(boolean pressed) {
        // An accessibility click on the bar must not highlight the buttons.
    }

    @Override
    public void setVisibility(int visibility) {
        if (visibility != VISIBLE && textColumn != null) {
            endGesture();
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
        boolean playing = appState.isPlaying();
        playPauseIcon.setIcon(playing ? MetroTileView.IconView.PAUSE : MetroTileView.IconView.PLAY);
        playPauseIcon.setIconColor(appState.accentTextColor);
        updateDescriptions(playing);
        applyDiscSize();
        discView.bind(song.artworkUri, song.title, appState.accentColor,
                playing, false, appState.imageLoader);
        updateProgress();
    }

    public void updateProgress() {
        long duration = appState.getDurationMs();
        float fraction = duration > 0L
                ? (float) appState.getCurrentPositionMs() / (float) duration : 0f;
        progressLine.set(Math.max(0f, Math.min(1f, fraction)), appState.accentColor);
    }

    private void updateDescriptions(boolean playing) {
        Strings s = appState.strings;
        String playLabel = playing ? s.pause : s.play;
        if (!TextUtils.equals(playBtn.getContentDescription(), playLabel)) {
            playBtn.setContentDescription(playLabel);
        }
        if (lastStrings == s) return;
        lastStrings = s;
        nextBtn.setContentDescription(s.nextTrack);
        if (Build.VERSION.SDK_INT >= 21) {
            Api21PlayerActions.apply(this, R.id.action_previous_track,
                    s.openNowPlaying, s.previousTrack, new Runnable() {
                        @Override
                        public void run() {
                            appState.skipToPrevious();
                        }
                    });
        }
    }

    private void applyDiscSize() {
        int discPx = appState.theme.miniPlayerDiscPx;
        if (discPx == lastDiscPx) return;
        lastDiscPx = discPx;
        discView.setPreferredArtPx(discPx);
        requestLayout();
    }

    /** Title and artist; follows the finger during a fling, clipped to its own frame. */
    private static final class TextColumn extends LinearLayout {
        private final Scroller scroller;
        private int offset = 0;

        TextColumn(Context context) {
            super(context);
            scroller = new Scroller(context);
        }

        void drag(int px) {
            scroller.forceFinished(true);
            if (offset != px) {
                offset = px;
                invalidate();
            }
        }

        void settle() {
            if (offset == 0 || !scroller.isFinished()) return;
            scroller.startScroll(offset, 0, -offset, 0, 180);
            invalidate();
        }

        @Override
        public void computeScroll() {
            if (scroller.computeScrollOffset()) {
                offset = scroller.getCurrX();
                postInvalidate();
            }
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            canvas.save();
            canvas.clipRect(0, 0, getWidth(), getHeight());
            canvas.translate(offset, 0);
            super.dispatchDraw(canvas);
            canvas.restore();
        }
    }

    private static final class ProgressLine extends View {
        private final Paint paint = new Paint();
        private float fraction = 0f;
        private int shownPx = 0;
        private int accentColor = Theme.DEFAULT_ACCENT;

        ProgressLine(Context context) {
            super(context);
        }

        void set(float next, int color) {
            fraction = next;
            int px = Math.round(next * getWidth());
            if (px != shownPx || color != accentColor) {
                shownPx = px;
                accentColor = color;
                invalidate();
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            shownPx = Math.round(fraction * w);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            paint.setColor(accentColor);
            canvas.drawRect(0, 0, shownPx, getHeight(), paint);
            paint.setColor(0x24FFFFFF);
            canvas.drawRect(shownPx, 0, getWidth(), getHeight(), paint);
        }
    }
}
