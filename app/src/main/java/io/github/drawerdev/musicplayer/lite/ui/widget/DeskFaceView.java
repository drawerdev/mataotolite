package io.github.drawerdev.musicplayer.lite.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import io.github.drawerdev.musicplayer.lite.ui.Theme;

/**
 * All the text of the desk clock: date, battery, time, title, artist and elapsed time.
 * Lines are wrapped in {@link #layoutText}; drawing does not allocate.
 */
public final class DeskFaceView extends View {

    private final TextPaint datePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint batteryPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint clockPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint ampmPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint artistPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint timePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint.FontMetrics metrics = new Paint.FontMetrics();
    private final Rect timeDirty = new Rect();

    private final DeskGeometry.In in = new DeskGeometry.In();
    private final DeskGeometry.Out geo = new DeskGeometry.Out();

    private float originX = 0f;
    private boolean controls = false;

    private String date = "";
    private String battery = "";
    private String clock = "";
    private String ampm = "";
    private String title = "";
    private String artist = "";

    private String dateLine = "";
    private String batteryLine = "";
    private String titleLine1 = "";
    private String titleLine2 = "";
    private String artistLine = "";
    private float dateX, dateBase, batteryX, clockBase, ampmX, titleBase, titleStep, artistBase;
    private float timeX, timeBase;
    private boolean timeOnArtistRow = false;

    private final char[] timeChars = new char[32];
    private int timeLength = 0;

    public DeskFaceView(Context context) {
        super(context);
    }

    public DeskGeometry.Out geometry() {
        return geo;
    }

    public void setTexts(String date, String battery, String clock, String ampm,
            String title, String artist) {
        this.date = date;
        this.battery = battery;
        this.clock = clock;
        this.ampm = ampm;
        this.title = title;
        this.artist = artist;
    }

    public void setColors(int dateColor, int batteryColor, int clockColor, int titleColor,
            int artistColor, int timeColor) {
        datePaint.setColor(dateColor);
        batteryPaint.setColor(batteryColor);
        clockPaint.setColor(clockColor);
        ampmPaint.setColor(clockColor);
        titlePaint.setColor(titleColor);
        artistPaint.setColor(artistColor);
        timePaint.setColor(timeColor);
        invalidate();
    }

    /**
     * Computes the geometry for a w x h area starting originX from the left edge, then places
     * and wraps the text. The longest time string decides where the elapsed time goes.
     */
    public void layoutText(Theme t, float originX, float w, float h, boolean controls,
            String longestTime) {
        this.originX = originX;
        this.controls = controls;
        datePaint.setTypeface(t.regularFont);
        batteryPaint.setTypeface(t.regularFont);
        timePaint.setTypeface(t.regularFont);
        ampmPaint.setTypeface(t.regularFont);
        clockPaint.setTypeface(t.lightFont);
        titlePaint.setTypeface(t.lightFont);
        artistPaint.setTypeface(t.regularFont);

        in.w = w;
        in.h = h;
        in.density = t.density;
        in.scaledDensity = t.scaledDensity;
        in.statusBar = t.statusBarHeightPx;
        in.margin = t.pageMarginPx;
        in.compact = t.isCompact;
        in.ampm = ampm.length() > 0;
        clockPaint.setTextSize(100f);
        ampmPaint.setTextSize(100f);
        titlePaint.setTextSize(100f);
        Rect bounds = new Rect();
        clockPaint.getTextBounds("0", 0, 1, bounds);
        in.clockEm = clockPaint.measureText("00:00") / 100f;
        in.digitEm = bounds.height() / 100f;
        in.ampmEm = Math.max(ampmPaint.measureText("AM"), ampmPaint.measureText("PM")) / 100f;
        titlePaint.getFontMetrics(metrics);
        in.lineEm = (metrics.descent - metrics.ascent) / 100f;
        in.titleEm = titlePaint.measureText(title) / 100f;
        DeskGeometry.solve(in, geo);

        float m = t.pageMarginPx;
        float button = t.dpF(40f);
        clockPaint.setTextSize(geo.clockPx);
        ampmPaint.setTextSize(geo.ampmPx);
        titlePaint.setTextSize(geo.titlePx);
        artistPaint.setTextSize(geo.artistPx);
        datePaint.setTextSize(geo.datePx);
        batteryPaint.setTextSize(geo.datePx);
        timePaint.setTextSize(13f * geo.textScale);

        // Date row: back arrow, date, battery, moon.
        batteryLine = battery;
        float batteryW = battery.length() > 0 ? batteryPaint.measureText(battery) : 0f;
        float right = geo.dateRight;
        if (controls) {
            right = geo.landscape ? right - button : Math.min(right, w - button - t.dpF(8f));
        }
        dateX = m + (controls ? t.dpF(32f) : 0f);
        float dateMax = Math.max(0f, right - dateX - batteryW - t.dpF(geo.landscape ? 16f : 8f));
        float dateW = datePaint.measureText(date);
        if (geo.landscape && controls && dateW > dateMax) {
            // The date matters more; the battery comes back with the controls gone.
            batteryLine = "";
            dateMax = Math.max(0f, right - dateX);
        }
        if (dateW > dateMax && dateW > 0f) {
            datePaint.setTextSize(Math.max(t.dpF(10f), geo.datePx * dateMax / dateW));
        }
        dateLine = TextUtils.ellipsize(date, datePaint, dateMax, TextUtils.TruncateAt.END).toString();
        batteryX = geo.landscape
                ? dateX + datePaint.measureText(dateLine) + t.dpF(16f)
                : right - batteryW;
        dateBase = baseline(datePaint, geo.dateTop);

        clockBase = geo.clockBottom;
        ampmX = m + clockPaint.measureText(clock) + t.dpF(6f);

        wrapTitle();
        titleBase = baseline(titlePaint, geo.titleTop);
        titleStep = geo.titlePx * in.lineEm;
        artistBase = baseline(artistPaint, geo.artistTop);

        // Elapsed time: under the artist if it clears the arc, else at the end of the artist row.
        float timeW = timePaint.measureText(longestTime);
        float timeH = timePaint.getTextSize() * in.lineEm;
        float bottom = geo.artistBottom + timeH;
        float max = h - t.dpF(geo.landscape ? 4f : 0f);
        if (!geo.landscape) {
            float dx = Math.min(m + timeW, geo.cx) - geo.cx;
            max = geo.cy - (float) Math.sqrt(Math.max(0f, geo.r * geo.r - dx * dx)) - t.dpF(4f);
        }
        timeOnArtistRow = bottom > max;
        float artistMax = geo.textWidth;
        if (timeOnArtistRow) {
            timeX = m + geo.textWidth - timeW;
            timeBase = artistBase;
            if (controls) artistMax = Math.max(0f, artistMax - timeW - t.dpF(8f));
        } else {
            timeX = m;
            timeBase = baseline(timePaint, geo.artistBottom);
        }
        artistLine = TextUtils.ellipsize(artist, artistPaint, artistMax,
                TextUtils.TruncateAt.END).toString();
        timePaint.getFontMetrics(metrics);
        timeDirty.set((int) (originX + timeX) - 2, (int) (timeBase + metrics.top) - 2,
                (int) (originX + timeX + timeW) + 4, (int) (timeBase + metrics.bottom) + 2);
        invalidate();
    }

    private float baseline(Paint p, float top) {
        p.getFontMetrics(metrics);
        return top - metrics.ascent;
    }

    private void wrapTitle() {
        float width = geo.textWidth;
        titleLine2 = "";
        int n = titlePaint.breakText(title, true, width, null);
        if (geo.titleLines < 2 || n <= 0 || n >= title.length()) {
            titleLine1 = TextUtils.ellipsize(title, titlePaint, width,
                    TextUtils.TruncateAt.END).toString();
            return;
        }
        if (Character.isLowSurrogate(title.charAt(n))) n--;
        if (n > 0 && isWordChar(title.charAt(n - 1)) && isWordChar(title.charAt(n))) {
            int space = title.lastIndexOf(' ', n - 1);
            if (space > 0) n = space;
        }
        titleLine1 = title.substring(0, n).trim();
        titleLine2 = TextUtils.ellipsize(title.substring(n).trim(), titlePaint, width,
                TextUtils.TruncateAt.END).toString();
    }

    private static boolean isWordChar(char c) {
        return c > ' ' && c < 0x2E80;
    }

    /** Position and length of the current track, shown only together with the controls. */
    public void setTime(long positionSec, long durationSec) {
        int n = appendTime(0, positionSec);
        timeChars[n++] = ' ';
        timeChars[n++] = '/';
        timeChars[n++] = ' ';
        timeLength = durationSec >= 0 ? appendTime(n, durationSec) : 0;
        if (controls) invalidate(timeDirty);
    }

    private int appendTime(int at, long sec) {
        long min = Math.min(999999L, Math.max(0L, sec) / 60L);
        long div = 1;
        while (min / div >= 10) div *= 10;
        for (; div > 0; div /= 10) {
            timeChars[at++] = (char) ('0' + (min / div) % 10);
        }
        int rem = (int) (Math.max(0L, sec) % 60L);
        timeChars[at++] = ':';
        timeChars[at++] = (char) ('0' + rem / 10);
        timeChars[at++] = (char) ('0' + rem % 10);
        return at;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float m = in.margin;
        canvas.save();
        canvas.translate(originX, 0f);
        canvas.drawText(dateLine, dateX, dateBase, datePaint);
        canvas.drawText(batteryLine, batteryX, dateBase, batteryPaint);
        canvas.drawText(clock, m, clockBase, clockPaint);
        if (ampm.length() > 0) canvas.drawText(ampm, ampmX, clockBase, ampmPaint);
        canvas.drawText(titleLine1, m, titleBase, titlePaint);
        if (titleLine2.length() > 0) {
            canvas.drawText(titleLine2, m, titleBase + titleStep, titlePaint);
        }
        canvas.drawText(artistLine, m, artistBase, artistPaint);
        if (controls && timeLength > 0) {
            canvas.drawText(timeChars, 0, timeLength, timeX, timeBase, timePaint);
        }
        canvas.restore();
    }
}
