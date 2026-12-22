package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import io.github.drawerdev.musicplayer.lite.R;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;

/**
 * About screen, opened from the bottom of Settings. Same order and headings in every drawerdev app:
 * name and version, by drawerdev, official download (text and QR, not a link), about this app,
 * report a problem, other apps, license. Nothing here talks about money.
 */
public final class AboutScreenView extends LinearLayout {

    /** Placeholder: the public repository name is not decided yet. */
    static final String ISSUES_URL = "https://github.com/drawerdev/mataotolite/issues";
    static final String OFFICIAL_SITE = "drawerdev.github.io";

    public AboutScreenView(Context context, AppState appState, final Runnable onBack, final Runnable onOpenLicenses) {
        super(context);
        setOrientation(VERTICAL);

        Theme t = appState.theme;
        final Strings s = appState.strings;
        setPadding(0, t.statusBarHeightPx, 0, 0);

        // Top bar: back arrow + title (same as the licenses screen).
        LinearLayout topBar = new LinearLayout(context);
        topBar.setOrientation(HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(t.dp(6f), t.dp(6f), t.pageMarginPx, t.dp(4f));

        MetroTileView.PressFrame backBtn = new MetroTileView.PressFrame(context);
        MetroTileView.IconView backIcon = new MetroTileView.IconView(
                context, MetroTileView.IconView.BACK, Theme.TEXT_PRIMARY);
        int btnSz = t.dp(42f);
        backBtn.addView(backIcon, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        backBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onBack != null) onBack.run();
            }
        });
        topBar.addView(backBtn, new LayoutParams(btnSz, btnSz));

        TextView headerTitle = new TextView(context);
        headerTitle.setText(s.aboutTitle);
        headerTitle.setTypeface(t.lightFont);
        headerTitle.setTextColor(Theme.TEXT_PRIMARY);
        headerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, t.detailTitleSp);
        headerTitle.setSingleLine(true);
        headerTitle.setEllipsize(TextUtils.TruncateAt.END);
        headerTitle.setIncludeFontPadding(false);
        headerTitle.setPadding(t.dp(6f), 0, 0, 0);
        topBar.addView(headerTitle, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        addView(topBar);

        ScrollView scroll = new ScrollView(context);
        Theme.disableFadingEdges(scroll);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(VERTICAL);
        body.setPadding(t.pageMarginPx, t.dp(6f), t.pageMarginPx, t.dp(28f));

        // 1. Name and version
        String versionName = "?";
        int versionCode = 0;
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            if (pi != null) {
                if (pi.versionName != null) versionName = pi.versionName;
                versionCode = pi.versionCode;
            }
        } catch (Throwable ignored) {
        }
        final String versionLine = String.format(s.aboutVersion, versionName, versionCode);
        final String reportVersion = versionName + " (" + versionCode + ")";

        TextView appName = text(context, t, "Mataoto Lite", Theme.TEXT_PRIMARY, 26f, t.lightFont);
        body.addView(appName);
        body.addView(text(context, t, versionLine, Theme.TEXT_SECONDARY, 13.5f, null));

        // 2. by drawerdev
        TextView by = text(context, t, s.aboutBy, appState.accentTextColor, 15f, t.regularFont);
        LayoutParams byLp = wrap();
        byLp.topMargin = t.dp(12f);
        body.addView(by, byLp);
        body.addView(text(context, t, s.aboutTagline, Theme.TEXT_SECONDARY, 13.5f, null));

        // 3. Official download: text and QR, deliberately not a link.
        addHeader(context, t, body, s.aboutOfficialTitle);
        body.addView(text(context, t, OFFICIAL_SITE, Theme.TEXT_PRIMARY, 17f, t.regularFont));
        QrView qr = new QrView(context);
        int qrSide = qr.sideFor(t.dp(132f));
        LayoutParams qrLp = new LayoutParams(qrSide, qrSide);
        qrLp.topMargin = t.dp(10f);
        qrLp.bottomMargin = t.dp(8f);
        body.addView(qr, qrLp);
        body.addView(text(context, t, s.aboutOfficialNote, Theme.TEXT_SECONDARY, 13.5f, null));

        // 4. About this app
        addHeader(context, t, body, s.aboutThisAppTitle);
        body.addView(text(context, t, s.aboutThisAppBody, Theme.TEXT_SECONDARY, 13.5f, null));

        // 5. Report a problem
        addHeader(context, t, body, s.aboutReportTitle);
        View copyBtn = button(context, t, s.aboutReportCopy, new OnClickListener() {
            @Override
            public void onClick(View v) {
                copyReport(getContext(), buildReport(reportVersion), s.aboutReportCopied);
            }
        });
        LayoutParams cbLp = wrap();
        cbLp.bottomMargin = t.dp(10f);
        body.addView(copyBtn, cbLp);
        body.addView(text(context, t, s.aboutReportWhere, Theme.TEXT_SECONDARY, 13.5f, null));
        body.addView(text(context, t, ISSUES_URL, Theme.TEXT_PRIMARY, 13.5f, null));

        // 6. Other apps
        addHeader(context, t, body, s.aboutOtherAppsTitle);
        body.addView(text(context, t, s.aboutOtherMataoto, Theme.TEXT_SECONDARY, 13.5f, null));
        body.addView(text(context, t, s.aboutOtherKurakagi, Theme.TEXT_SECONDARY, 13.5f, null));
        body.addView(text(context, t, s.aboutOtherHauntChat, Theme.TEXT_SECONDARY, 13.5f, null));

        // 7. License
        addHeader(context, t, body, s.aboutLicenseTitle);
        body.addView(text(context, t, s.aboutLicenseBody, Theme.TEXT_SECONDARY, 13.5f, null));
        TextView openLicenses = text(context, t, s.aboutLicenseOpen, appState.accentTextColor, 15f, t.lightFont);
        MetroTileView.PressFrame licRow = new MetroTileView.PressFrame(context);
        licRow.setPadding(0, t.dp(8f), 0, t.dp(8f));
        licRow.addView(openLicenses);
        licRow.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onOpenLicenses != null) onOpenLicenses.run();
            }
        });
        body.addView(licRow, wrap());

        scroll.addView(body);
        addView(scroll, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    /** App version, Android version and device model only. Nothing about the user's music or settings. */
    static String buildReport(String version) {
        StringBuilder sb = new StringBuilder();
        sb.append("Mataoto Lite ").append(version).append('\n');
        sb.append("Android ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("Device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        return sb.toString();
    }

    @SuppressWarnings("deprecation")
    private static void copyReport(Context ctx, String report, String doneMsg) {
        try {
            // android.text.ClipboardManager exists from API 1; on API 11+ the service also implements it.
            android.text.ClipboardManager cm =
                    (android.text.ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setText(report);
                Toast.makeText(ctx, doneMsg, Toast.LENGTH_LONG).show();
            }
        } catch (Throwable ignored) {
        }
    }

    private void addHeader(Context ctx, Theme t, LinearLayout body, String label) {
        TextView tv = text(ctx, t, label, Theme.TEXT_PRIMARY, t.isCompact ? 18f : 20f, t.lightFont);
        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = t.dp(22f);
        lp.bottomMargin = t.dp(6f);
        body.addView(tv, lp);
    }

    private static TextView text(Context ctx, Theme t, String s, int color, float sp, android.graphics.Typeface tf) {
        TextView tv = new TextView(ctx);
        tv.setText(s);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (tf != null) tv.setTypeface(tf);
        tv.setPadding(0, t.dp(1f), 0, t.dp(1f));
        return tv;
    }

    private View button(Context ctx, Theme t, String label, OnClickListener listener) {
        MetroTileView.PressFrame btn = new MetroTileView.PressFrame(ctx);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(0x00000000);
        gd.setStroke(Math.max(2, t.dp(2f)), Theme.TEXT_PRIMARY);
        btn.setBackgroundDrawable(gd);
        btn.setPadding(t.dp(16f), t.dp(8f), t.dp(16f), t.dp(9f));
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(Theme.TEXT_PRIMARY);
        tv.setTypeface(t.regularFont);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        btn.addView(tv);
        btn.setOnClickListener(listener);
        return btn;
    }

    private static LayoutParams wrap() {
        return new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    /**
     * Draws the QR image (one pixel per module, quiet zone included) scaled by a whole number
     * without filtering, so the modules stay sharp on every screen density.
     */
    private static final class QrView extends View {
        private final Bitmap bitmap;
        private final Paint paint = new Paint();
        private final Rect src = new Rect();
        private final Rect dst = new Rect();

        QrView(Context context) {
            super(context);
            Bitmap b = null;
            try {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inScaled = false;
                b = BitmapFactory.decodeResource(context.getResources(), R.drawable.qr_drawerdev_site, o);
            } catch (Throwable ignored) {
            }
            bitmap = b;
            paint.setFilterBitmap(false);
            paint.setAntiAlias(false);
            paint.setDither(false);
            if (bitmap != null) src.set(0, 0, bitmap.getWidth(), bitmap.getHeight());
        }

        int sideFor(int targetPx) {
            if (bitmap == null || bitmap.getWidth() <= 0) return targetPx;
            int n = bitmap.getWidth();
            int k = Math.max(1, targetPx / n);
            return k * n;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (bitmap == null) return;
            dst.set(0, 0, getWidth(), getHeight());
            canvas.drawBitmap(bitmap, src, dst, paint);
        }
    }
}
