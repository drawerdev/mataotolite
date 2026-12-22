package io.github.drawerdev.musicplayer.lite.ui.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import io.github.drawerdev.musicplayer.lite.model.Song;
import io.github.drawerdev.musicplayer.lite.ui.ImageLoader;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reusable Metro UI widgets: press-shrink tile container, parallax page header,
 * vector-drawn icons (API 7+ safe, no PNG bloat), and album/artist tiles.
 */
public final class MetroTileView {

    private MetroTileView() {}

    /** FrameLayout that subtly scales on press via Canvas.scale (zero API 11 View.setScaleX). */
    public static final class PressFrame extends FrameLayout {
        public PressFrame(Context context) {
            super(context);
        }

        @Override
        protected void dispatchSetPressed(boolean pressed) {
            super.dispatchSetPressed(pressed);
            invalidate();
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            if (isPressed()) {
                canvas.save();
                canvas.scale(0.965f, 0.965f, getWidth() * 0.5f, getHeight() * 0.5f);
                super.dispatchDraw(canvas);
                canvas.restore();
            } else {
                super.dispatchDraw(canvas);
            }
        }
    }

    /** LinearLayout that subtly scales on press via Canvas.scale (API 7+ safe). */
    public static class PressLinear extends LinearLayout {
        public PressLinear(Context context) {
            super(context);
        }

        @Override
        protected void dispatchSetPressed(boolean pressed) {
            super.dispatchSetPressed(pressed);
            invalidate();
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            if (isPressed()) {
                canvas.save();
                canvas.scale(0.97f, 0.97f, getWidth() * 0.5f, getHeight() * 0.5f);
                super.dispatchDraw(canvas);
                canvas.restore();
            } else {
                super.dispatchDraw(canvas);
            }
        }
    }

    /** Interface for panorama page headers supporting horizontal parallax. */
    public interface ParallaxHeader {
        void setParallaxOffsetX(float px);
    }

    /**
     * Open Sans Light large panorama/detail header drawn directly on Canvas so single-line
     * titles never wrap or ellipsize with "..." and clip cleanly at view boundaries.
     */
    public static final class PanoramaTitleView extends View implements ParallaxHeader {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int topTrimPx;
        private String title = "";
        private int leftPadPx = 0;
        private float parallaxX = 0f;

        public PanoramaTitleView(Context context, Theme theme, String title) {
            this(context, theme, title, theme.panoramaTitleSp,
                    theme.panoramaTitleTopTrimPx, Theme.withAlpha(theme.accentTextColor, 115));
        }

        public PanoramaTitleView(
                Context context,
                Theme theme,
                String title,
                float textSp,
                int topTrimPx,
                int textColor
        ) {
            super(context);
            this.title = title != null ? title : "";
            this.topTrimPx = Math.max(0, topTrimPx);
            paint.setTypeface(theme.lightFont);
            paint.setTextSize(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP, textSp, context.getResources().getDisplayMetrics()));
            paint.setColor(textColor);
        }

        public void setText(String text) {
            String next = text != null ? text : "";
            if (!this.title.equals(next)) {
                this.title = next;
                invalidate();
            }
        }

        public void setTextColor(int color) {
            if (paint.getColor() != color) {
                paint.setColor(color);
                invalidate();
            }
        }

        public void setAccentColor(int accentColor) {
            setTextColor(Theme.withAlpha(Theme.accentText(accentColor), 115));
        }

        public void setLeftPaddingPx(int leftPadPx) {
            if (this.leftPadPx != leftPadPx) {
                this.leftPadPx = leftPadPx;
                invalidate();
            }
        }

        @Override
        public void setParallaxOffsetX(float px) {
            float snapped = Math.abs(px) < 0.5f ? 0f : px;
            if (this.parallaxX != snapped) {
                this.parallaxX = snapped;
                invalidate();
            }
        }

        private int computeEffectiveTrim(Paint.FontMetrics fm) {
            int maxTrim = Math.max(0, Math.round((-fm.ascent) * 0.22f));
            return Math.min(topTrimPx, maxTrim);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            Paint.FontMetrics fm = paint.getFontMetrics();
            int trim = computeEffectiveTrim(fm);
            int h = Math.max(1, Math.round(fm.descent - fm.ascent) - trim);
            int w = MeasureSpec.getSize(widthMeasureSpec);
            if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
                w = Math.max(1, leftPadPx + Math.round(paint.measureText(title)));
            }
            setMeasuredDimension(w, resolveSize(h, heightMeasureSpec));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (title.length() == 0) return;
            Paint.FontMetrics fm = paint.getFontMetrics();
            int trim = computeEffectiveTrim(fm);
            float baselineY = -fm.ascent - trim;
            canvas.drawText(title, leftPadPx + parallaxX, baselineY, paint);
        }
    }

    /** Crisp vector-drawn icon view (Canvas only, API 1+ safe). */
    public static final class IconView extends View {
        public static final int PLAY = 1;
        public static final int PAUSE = 2;
        public static final int NEXT = 3;
        public static final int PREV = 4;
        public static final int SHUFFLE = 5;
        public static final int REPEAT_OFF = 6;
        public static final int REPEAT_ONE = 7;
        public static final int REPEAT_ALL = 8;
        public static final int EQUALIZER = 9;
        public static final int MOON = 10;
        public static final int BACK = 11;
        public static final int SEARCH = 12;
        public static final int NOTE = 13;
        public static final int CLOCK = 14;
        public static final int DOTS = 15;

        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rectF = new RectF();
        private int iconType;
        private int color = Theme.TEXT_PRIMARY;

        public IconView(Context context, int iconType, int color) {
            super(context);
            this.iconType = iconType;
            this.color = color;
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(color);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeJoin(Paint.Join.ROUND);
            strokePaint.setColor(color);
            textPaint.setColor(color);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setFakeBoldText(true);
        }

        public void setIcon(int iconType) {
            if (this.iconType != iconType) {
                this.iconType = iconType;
                invalidate();
            }
        }

        public void setIconColor(int color) {
            if (this.color != color) {
                this.color = color;
                fillPaint.setColor(color);
                strokePaint.setColor(color);
                textPaint.setColor(color);
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            float size = Math.min(w, h) * 0.56f;
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float r = size * 0.5f;
            float sw = Math.max(1.8f, size * 0.11f);
            strokePaint.setStrokeWidth(sw);

            switch (iconType) {
                case PLAY: {
                    path.reset();
                    path.moveTo(cx - r * 0.55f, cy - r * 0.85f);
                    path.lineTo(cx + r * 0.85f, cy);
                    path.lineTo(cx - r * 0.55f, cy + r * 0.85f);
                    path.close();
                    canvas.drawPath(path, fillPaint);
                    break;
                }
                case PAUSE: {
                    float barW = r * 0.42f;
                    float gap = r * 0.25f;
                    canvas.drawRect(cx - gap - barW, cy - r * 0.78f, cx - gap, cy + r * 0.78f, fillPaint);
                    canvas.drawRect(cx + gap, cy - r * 0.78f, cx + gap + barW, cy + r * 0.78f, fillPaint);
                    break;
                }
                case NEXT: {
                    path.reset();
                    path.moveTo(cx - r * 0.75f, cy - r * 0.7f);
                    path.lineTo(cx + r * 0.35f, cy);
                    path.lineTo(cx - r * 0.75f, cy + r * 0.7f);
                    path.close();
                    canvas.drawPath(path, fillPaint);
                    canvas.drawRect(cx + r * 0.45f, cy - r * 0.7f, cx + r * 0.75f, cy + r * 0.7f, fillPaint);
                    break;
                }
                case PREV: {
                    canvas.drawRect(cx - r * 0.75f, cy - r * 0.7f, cx - r * 0.45f, cy + r * 0.7f, fillPaint);
                    path.reset();
                    path.moveTo(cx + r * 0.75f, cy - r * 0.7f);
                    path.lineTo(cx - r * 0.35f, cy);
                    path.lineTo(cx + r * 0.75f, cy + r * 0.7f);
                    path.close();
                    canvas.drawPath(path, fillPaint);
                    break;
                }
                case SHUFFLE: {
                    float l = cx - r * 0.8f;
                    float right = cx + r * 0.8f;
                    float top = cy - r * 0.5f;
                    float bot = cy + r * 0.5f;
                    path.reset();
                    path.moveTo(l, top);
                    path.lineTo(cx - r * 0.1f, top);
                    path.lineTo(cx + r * 0.25f, bot);
                    path.lineTo(right, bot);
                    path.moveTo(l, bot);
                    path.lineTo(cx - r * 0.1f, bot);
                    path.lineTo(cx + r * 0.25f, top);
                    path.lineTo(right, top);
                    canvas.drawPath(path, strokePaint);
                    // Arrow tips
                    float tip = r * 0.28f;
                    canvas.drawLine(right - tip, top - tip * 0.8f, right, top, strokePaint);
                    canvas.drawLine(right - tip, top + tip * 0.8f, right, top, strokePaint);
                    canvas.drawLine(right - tip, bot - tip * 0.8f, right, bot, strokePaint);
                    canvas.drawLine(right - tip, bot + tip * 0.8f, right, bot, strokePaint);
                    break;
                }
                case REPEAT_OFF:
                case REPEAT_ALL:
                case REPEAT_ONE: {
                    rectF.set(cx - r * 0.8f, cy - r * 0.5f, cx + r * 0.8f, cy + r * 0.5f);
                    canvas.drawRoundRect(rectF, r * 0.28f, r * 0.28f, strokePaint);
                    if (iconType == REPEAT_ONE) {
                        textPaint.setTextSize(r * 0.85f);
                        canvas.drawText("1", cx, cy + r * 0.3f, textPaint);
                    }
                    break;
                }
                case EQUALIZER: {
                    float barX1 = cx - r * 0.6f;
                    float barX2 = cx;
                    float barX3 = cx + r * 0.6f;
                    canvas.drawLine(barX1, cy - r * 0.2f, barX1, cy + r * 0.7f, strokePaint);
                    canvas.drawLine(barX2, cy - r * 0.7f, barX2, cy + r * 0.7f, strokePaint);
                    canvas.drawLine(barX3, cy - r * 0.45f, barX3, cy + r * 0.7f, strokePaint);
                    break;
                }
                case MOON: {
                    // Crescent open to the upper right; both arcs end at the same two points.
                    float mr = r * 0.8f;
                    rectF.set(cx - mr, cy - mr, cx + mr, cy + mr);
                    canvas.drawArc(rectF, 10f, 250f, false, strokePaint);
                    float ix = cx + mr * 0.44f;
                    float iy = cy - mr * 0.44f;
                    float ir = mr * 0.82f;
                    rectF.set(ix - ir, iy - ir, ix + ir, iy + ir);
                    canvas.drawArc(rectF, 48f, 174f, false, strokePaint);
                    break;
                }
                case BACK: {
                    canvas.drawLine(cx - r * 0.7f, cy, cx + r * 0.7f, cy, strokePaint);
                    canvas.drawLine(cx - r * 0.7f, cy, cx - r * 0.15f, cy - r * 0.55f, strokePaint);
                    canvas.drawLine(cx - r * 0.7f, cy, cx - r * 0.15f, cy + r * 0.55f, strokePaint);
                    break;
                }
                case SEARCH: {
                    float cr = r * 0.52f;
                    canvas.drawCircle(cx - r * 0.18f, cy - r * 0.18f, cr, strokePaint);
                    canvas.drawLine(cx + r * 0.2f, cy + r * 0.2f, cx + r * 0.78f, cy + r * 0.78f, strokePaint);
                    break;
                }
                case NOTE: {
                    canvas.drawCircle(cx - r * 0.35f, cy + r * 0.45f, r * 0.28f, fillPaint);
                    canvas.drawCircle(cx + r * 0.38f, cy + r * 0.32f, r * 0.28f, fillPaint);
                    canvas.drawLine(cx - r * 0.12f, cy + r * 0.45f, cx - r * 0.12f, cy - r * 0.65f, strokePaint);
                    canvas.drawLine(cx + r * 0.61f, cy + r * 0.32f, cx + r * 0.61f, cy - r * 0.75f, strokePaint);
                    canvas.drawLine(cx - r * 0.12f, cy - r * 0.65f, cx + r * 0.61f, cy - r * 0.75f, strokePaint);
                    break;
                }
                case CLOCK: {
                    canvas.drawCircle(cx, cy, r * 0.75f, strokePaint);
                    canvas.drawLine(cx, cy, cx, cy - r * 0.42f, strokePaint);
                    canvas.drawLine(cx, cy, cx + r * 0.35f, cy + r * 0.15f, strokePaint);
                    break;
                }
                case DOTS: {
                    float dr = Math.max(2f, r * 0.16f);
                    canvas.drawCircle(cx - r * 0.55f, cy, dr, fillPaint);
                    canvas.drawCircle(cx, cy, dr, fillPaint);
                    canvas.drawCircle(cx + r * 0.55f, cy, dr, fillPaint);
                    break;
                }
            }
        }
    }

    /** Square Zune/Metro artwork tile with title & subtitle gradient scrim overlay. */
    public static PressFrame createSquareMediaTile(
            Context context,
            Theme theme,
            ImageLoader loader,
            Uri artworkUri,
            String title,
            String subtitle,
            int tileSizePx,
            int placeholderColor
    ) {
        PressFrame frame = new PressFrame(context);
        frame.setLayoutParams(new ViewGroup.LayoutParams(tileSizePx, tileSizePx));
        frame.setBackgroundColor(Theme.TILE_BG);

        ImageView img = new ImageView(context);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        FrameLayout.LayoutParams imgLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        frame.addView(img, imgLp);

        if (artworkUri != null) {
            loader.loadInto(img, artworkUri, tileSizePx, placeholderColor);
        } else {
            img.setBackgroundColor(placeholderColor);
            IconView note = new IconView(context, IconView.NOTE, 0x66FFFFFF);
            FrameLayout.LayoutParams noteLp = new FrameLayout.LayoutParams(tileSizePx / 2, tileSizePx / 2);
            noteLp.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
            noteLp.topMargin = tileSizePx / 6;
            frame.addView(note, noteLp);
        }

        LinearLayout overlay = new LinearLayout(context);
        overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setBackgroundColor(0x99000000);
        int padH = theme.dp(6f);
        int padV = theme.dp(4f);
        overlay.setPadding(padH, padV, padH, padV);

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextColor(Theme.TEXT_PRIMARY);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.isCompact ? 11f : 12.5f);
        titleView.setTypeface(theme.boldFont);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        overlay.addView(titleView);

        if (subtitle != null && subtitle.length() > 0) {
            TextView subView = new TextView(context);
            subView.setText(subtitle);
            subView.setTextColor(0xFFCCCCCC);
            subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.isCompact ? 9.5f : 10.5f);
            subView.setSingleLine(true);
            subView.setEllipsize(TextUtils.TruncateAt.END);
            overlay.addView(subView);
        }

        FrameLayout.LayoutParams ovLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ovLp.gravity = Gravity.BOTTOM;
        frame.addView(overlay, ovLp);

        return frame;
    }

    /** Creates a flat Metro button/tile strip with accent left bar or solid fill. */
    public static PressLinear createLinkRow(Context context, Theme theme, String label, int textColor, float textSp) {
        PressLinear row = new PressLinear(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(context);
        tv.setText(label);
        tv.setTextColor(textColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp);
        tv.setTypeface(theme.lightFont);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(tv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    public static void addDivider(LinearLayout parent, Context context, int topBottomMarginPx) {
        View line = new View(context);
        line.setBackgroundColor(Theme.DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.topMargin = topBottomMarginPx;
        lp.bottomMargin = topBottomMarginPx;
        parent.addView(line, lp);
    }

    /** Horizontal wrap flow layout (pure API 1+). */
    public static final class WrapLayout extends ViewGroup {
        private final int hGapPx;
        private final int vGapPx;

        public WrapLayout(Context context, int hGapPx, int vGapPx) {
            super(context);
            this.hGapPx = Math.max(0, hGapPx);
            this.vGapPx = Math.max(0, vGapPx);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int padH = getPaddingLeft() + getPaddingRight();
            int padV = getPaddingTop() + getPaddingBottom();
            int widthMode = MeasureSpec.getMode(widthMeasureSpec);
            int widthSize = MeasureSpec.getSize(widthMeasureSpec);
            int availW = widthMode == MeasureSpec.UNSPECIFIED
                    ? Integer.MAX_VALUE : Math.max(0, widthSize - padH);

            int curW = 0;
            int lineH = 0;
            int totalH = 0;
            int maxW = 0;
            int countInLine = 0;
            int childWSpec = widthMode == MeasureSpec.UNSPECIFIED
                    ? MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
                    : MeasureSpec.makeMeasureSpec(availW, MeasureSpec.AT_MOST);
            int childHSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);

            int n = getChildCount();
            for (int i = 0; i < n; i++) {
                View c = getChildAt(i);
                if (c.getVisibility() == GONE) continue;
                c.measure(childWSpec, childHSpec);
                int cw = c.getMeasuredWidth();
                int ch = c.getMeasuredHeight();
                if (countInLine > 0 && curW + hGapPx + cw > availW) {
                    maxW = Math.max(maxW, curW);
                    totalH += lineH + vGapPx;
                    curW = cw;
                    lineH = ch;
                    countInLine = 1;
                } else {
                    curW = countInLine == 0 ? cw : curW + hGapPx + cw;
                    lineH = Math.max(lineH, ch);
                    countInLine++;
                }
            }
            if (countInLine > 0) {
                maxW = Math.max(maxW, curW);
                totalH += lineH;
            }
            int measuredW = widthMode == MeasureSpec.EXACTLY ? widthSize : maxW + padH;
            setMeasuredDimension(resolveSize(measuredW, widthMeasureSpec),
                    resolveSize(totalH + padV, heightMeasureSpec));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int padL = getPaddingLeft();
            int availW = Math.max(0, (r - l) - padL - getPaddingRight());
            int x = padL;
            int y = getPaddingTop();
            int lineH = 0;
            int countInLine = 0;
            int n = getChildCount();
            for (int i = 0; i < n; i++) {
                View c = getChildAt(i);
                if (c.getVisibility() == GONE) continue;
                int cw = c.getMeasuredWidth();
                int ch = c.getMeasuredHeight();
                int nextX = countInLine == 0 ? x : x + hGapPx;
                if (countInLine > 0 && (nextX - padL) + cw > availW) {
                    x = padL;
                    y += lineH + vGapPx;
                    lineH = 0;
                    countInLine = 0;
                    nextX = x;
                }
                c.layout(nextX, y, nextX + cw, y + ch);
                x = nextX + cw;
                lineH = Math.max(lineH, ch);
                countInLine++;
            }
        }
    }

    /**
     * Circular avatar rendering BitmapShader offscreen bitmap or accent fill + 1st-letter monogram
     * (API 7+ safe: zero Canvas.clipPath, zero per-frame allocations).
     */
    public static final class CircleAvatarView extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint letterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Uri artUri;
        private Bitmap rawArt;
        private Bitmap circularBmp;
        private int builtSize = 0;
        private String fallbackLetter = "";
        private int requestToken = 0;

        public CircleAvatarView(Context context, Theme theme) {
            super(context);
            bgPaint.setStyle(Paint.Style.FILL);
            bgPaint.setColor(theme.accentColor);
            letterPaint.setColor(theme.onAccentColor);
            letterPaint.setTypeface(theme.lightFont);
            letterPaint.setTextAlign(Paint.Align.CENTER);
        }

        public void bind(Uri uri, String title, int targetPx, int accentColor, Theme theme, ImageLoader loader) {
            bgPaint.setColor(accentColor);
            letterPaint.setColor(Theme.onAccent(accentColor));
            this.fallbackLetter = firstUpperLetter(title, "A");
            float sp = targetPx > 0 ? Math.min(32f, Math.max(20f, targetPx / theme.density * 0.34f)) : 32f;
            letterPaint.setTextSize(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP, sp, getResources().getDisplayMetrics()));
            letterPaint.setTypeface(theme.lightFont);

            boolean uriChanged = (uri == null ? this.artUri != null : !uri.equals(this.artUri));
            if (uriChanged) {
                this.artUri = uri;
                this.rawArt = null;
                recycleCircular();
                final int tok = ++requestToken;
                if (uri != null && loader != null) {
                    loader.loadBitmap(uri, Math.max(64, targetPx), false, new ImageLoader.BitmapCallback() {
                        @Override
                        public void onBitmapLoaded(Bitmap bitmap) {
                            if (requestToken == tok) {
                                rawArt = bitmap;
                                rebuildCircular(Math.min(getWidth(), getHeight()));
                                invalidate();
                            }
                        }
                    });
                }
            }
            invalidate();
        }

        private void recycleCircular() {
            if (circularBmp != null && !circularBmp.isRecycled()) {
                circularBmp.recycle();
            }
            circularBmp = null;
            builtSize = 0;
        }

        private void rebuildCircular(int size) {
            if (size <= 2) return;
            if (circularBmp != null && !circularBmp.isRecycled() && builtSize == size && rawArt != null) {
                return;
            }
            recycleCircular();
            if (rawArt == null || rawArt.isRecycled()) return;
            try {
                Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(out);
                BitmapShader shader = new BitmapShader(rawArt, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                Matrix m = new Matrix();
                float bw = Math.max(1f, rawArt.getWidth());
                float bh = Math.max(1f, rawArt.getHeight());
                float scale = Math.max(size / bw, size / bh);
                m.setScale(scale, scale);
                m.postTranslate((size - bw * scale) * 0.5f, (size - bh * scale) * 0.5f);
                shader.setLocalMatrix(m);
                Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                sp.setShader(shader);
                c.drawCircle(size * 0.5f, size * 0.5f, size * 0.5f, sp);
                circularBmp = out;
                builtSize = size;
            } catch (OutOfMemoryError ignored) {
                circularBmp = null;
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            rebuildCircular(Math.min(w, h));
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (circularBmp == null && rawArt != null && !rawArt.isRecycled()) {
                rebuildCircular(Math.min(getWidth(), getHeight()));
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            recycleCircular();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            int size = Math.min(w, h);
            if (size <= 0) return;
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float r = size * 0.5f;
            canvas.drawCircle(cx, cy, r, bgPaint);
            if (circularBmp != null && !circularBmp.isRecycled()) {
                canvas.drawBitmap(circularBmp, cx - size * 0.5f, cy - size * 0.5f, bmpPaint);
            } else if (fallbackLetter.length() > 0) {
                Paint.FontMetrics fm = letterPaint.getFontMetrics();
                canvas.drawText(fallbackLetter, cx, cy - (fm.ascent + fm.descent) * 0.5f, letterPaint);
            }
        }
    }

    /** 3-layer cascading StackedArtwork square matching MoriginalApp's StackedArtwork. */
    public static FrameLayout createStackedArtworkView(
            Context context,
            Theme theme,
            ImageLoader loader,
            List<Uri> artUris,
            String fallbackTitle,
            int tileSizePx,
            int stepPx,
            int accentColor,
            float letterSp,
            String overlayTitle,
            String overlaySubtitle
    ) {
        FrameLayout root = new FrameLayout(context);
        root.setLayoutParams(new ViewGroup.LayoutParams(tileSizePx, tileSizePx));
        int layerArtPx = Math.max(48, tileSizePx - stepPx * 2);

        for (int k = 2; k >= 0; k--) {
            FrameLayout layer = new FrameLayout(context);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            lp.leftMargin = stepPx * k;
            lp.topMargin = stepPx * (2 - k);
            lp.rightMargin = stepPx * (2 - k);
            lp.bottomMargin = stepPx * k;

            int layerBg = k == 0 ? accentColor : Theme.darken(accentColor, 1f - 0.25f * k);
            layer.setBackgroundColor(layerBg);

            Uri uri = (artUris != null && k < artUris.size()) ? artUris.get(k) : null;
            if (k == 0) {
                TextView letter = new TextView(context);
                letter.setText(firstUpperLetter(fallbackTitle, ""));
                letter.setTypeface(theme.lightFont);
                letter.setTextSize(TypedValue.COMPLEX_UNIT_SP, letterSp);
                letter.setTextColor(Theme.withAlpha(Theme.onAccent(accentColor), 0xCC));
                letter.setGravity(Gravity.CENTER);
                layer.addView(letter, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

                if (uri != null) {
                    ImageView img = new ImageView(context);
                    img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    layer.addView(img, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    loader.loadInto(img, uri, layerArtPx, 0);
                }

                if (overlayTitle != null) {
                    View scrim = new View(context);
                    scrim.setBackgroundDrawable(createVerticalGradient(0x00000000, 0x8C000000));
                    FrameLayout.LayoutParams scrimLp = new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(layerArtPx * 0.55f)));
                    scrimLp.gravity = Gravity.BOTTOM;
                    layer.addView(scrim, scrimLp);

                    LinearLayout col = new LinearLayout(context);
                    col.setOrientation(LinearLayout.VERTICAL);
                    int pad = theme.dp(8f);
                    col.setPadding(pad, pad, pad, pad);

                    TextView titleTv = new TextView(context);
                    titleTv.setText(overlayTitle);
                    titleTv.setTypeface(theme.boldFont);
                    titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                    titleTv.setTextColor(Theme.TEXT_PRIMARY);
                    titleTv.setSingleLine(true);
                    titleTv.setEllipsize(TextUtils.TruncateAt.END);
                    applyTileShadow(titleTv);
                    col.addView(titleTv);

                    if (overlaySubtitle != null && overlaySubtitle.length() > 0) {
                        TextView subTv = new TextView(context);
                        subTv.setText(overlaySubtitle);
                        subTv.setTypeface(theme.regularFont);
                        subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                        subTv.setTextColor(0xBFFFFFFF);
                        subTv.setSingleLine(true);
                        subTv.setEllipsize(TextUtils.TruncateAt.END);
                        applyTileShadow(subTv);
                        col.addView(subTv);
                    }

                    FrameLayout.LayoutParams colLp = new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    colLp.gravity = Gravity.BOTTOM;
                    layer.addView(col, colLp);
                }
            } else if (uri != null) {
                ImageView img = new ImageView(context);
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                layer.addView(img, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                loader.loadInto(img, uri, layerArtPx, layerBg);

                View veil = new View(context);
                veil.setBackgroundColor(Color.argb(Math.round(255f * 0.22f * k), 0, 0, 0));
                layer.addView(veil, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }

            root.addView(layer, lp);
        }
        return root;
    }

    /** Collects up to 3 distinct non-null album artwork URIs from a playlist's songs. */
    public static List<Uri> collectPlaylistArtworks(List<Song> songs) {
        List<Uri> out = new ArrayList<Uri>(3);
        if (songs == null) return out;
        Set<String> seenAlbums = new LinkedHashSet<String>();
        for (int i = 0; i < songs.size(); i++) {
            Song s = songs.get(i);
            if (s.artworkUri == null) continue;
            String key = (s.album != null && s.album.length() > 0) ? s.album : s.mediaId;
            if (seenAlbums.add(key)) {
                out.add(s.artworkUri);
                if (out.size() >= 3) break;
            }
        }
        return out;
    }

    public static GradientDrawable createVerticalGradient(int topColor, int bottomColor) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{topColor, bottomColor});
    }

    public static GradientDrawable createHorizontalGradient(int leftColor, int rightColor) {
        return new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{leftColor, rightColor});
    }

    public static GradientDrawable createOvalDrawable(int fillColor) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fillColor);
        return d;
    }

    public static void applyTileShadow(TextView tv) {
        tv.setShadowLayer(6f, 0f, 1f, 0xD9000000);
    }

    public static String firstUpperLetter(String text, String fallback) {
        if (text == null) return fallback;
        String trimmed = text.trim();
        if (trimmed.length() == 0) return fallback;
        return trimmed.substring(0, 1).toUpperCase(Locale.US);
    }
}
