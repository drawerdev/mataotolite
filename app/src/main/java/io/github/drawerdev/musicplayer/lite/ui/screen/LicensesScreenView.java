package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import io.github.drawerdev.musicplayer.lite.R;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;

/**
 * Licenses screen displaying Open Sans Light attribution and bundled SIL OFL 1.1 full text.
 */
public final class LicensesScreenView extends LinearLayout {

    private final AppState appState;
    private final Runnable onBack;
    private final TextView toggleBtn;
    private final TextView fullLicenseView;
    private boolean expanded = false;

    public LicensesScreenView(Context context, AppState appState, final Runnable onBack) {
        super(context);
        this.appState = appState;
        this.onBack = onBack;
        setOrientation(VERTICAL);

        Theme t = appState.theme;
        Strings s = appState.strings;
        setPadding(0, t.statusBarHeightPx, 0, 0);

        // Top bar with Back arrow + Detail title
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
        headerTitle.setText(s.licenses);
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
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(VERTICAL);
        body.setPadding(t.pageMarginPx, t.dp(10f), t.pageMarginPx, t.dp(24f));

        TextView appName = new TextView(context);
        appName.setText("Mataoto Lite");
        appName.setTextColor(Theme.TEXT_PRIMARY);
        appName.setTypeface(t.lightFont);
        appName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        body.addView(appName);

        TextView appLicense = new TextView(context);
        appLicense.setText("Copyright © 2026 drawerdev\n"
                + "Licensed under the GNU General Public License, version 3 or later (GPL-3.0-or-later).\n"
                + "https://www.gnu.org/licenses/gpl-3.0.html");
        appLicense.setTextColor(Theme.TEXT_SECONDARY);
        appLicense.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        LayoutParams alp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = t.dp(6f);
        alp.bottomMargin = t.dp(22f);
        body.addView(appLicense, alp);

        TextView fontName = new TextView(context);
        fontName.setText("Open Sans Light");
        fontName.setTextColor(Theme.TEXT_PRIMARY);
        fontName.setTypeface(t.lightFont);
        fontName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        body.addView(fontName);

        TextView sub = new TextView(context);
        sub.setText("Digitized data copyright \u00A9 2010-2011, Google Corporation.\nLicensed under the SIL Open Font License, Version 1.1.");
        sub.setTextColor(Theme.TEXT_SECONDARY);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        LayoutParams slp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = t.dp(6f);
        slp.bottomMargin = t.dp(14f);
        body.addView(sub, slp);

        toggleBtn = new TextView(context);
        toggleBtn.setText(s.showLicenseText);
        toggleBtn.setTextColor(appState.accentTextColor);
        toggleBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        toggleBtn.setTypeface(t.lightFont);
        toggleBtn.setPadding(0, t.dp(8f), 0, t.dp(8f));
        body.addView(toggleBtn);

        fullLicenseView = new TextView(context);
        fullLicenseView.setTextColor(Theme.TEXT_SECONDARY);
        fullLicenseView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        fullLicenseView.setVisibility(GONE);
        body.addView(fullLicenseView);

        toggleBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                expanded = !expanded;
                if (expanded && fullLicenseView.getText().length() == 0) {
                    fullLicenseView.setText(loadRawText(getContext()));
                }
                fullLicenseView.setVisibility(expanded ? VISIBLE : GONE);
                Strings st = LicensesScreenView.this.appState.strings;
                toggleBtn.setText(expanded ? st.hideLicenseText : st.showLicenseText);
            }
        });

        scroll.addView(body);
        addView(scroll, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private static String loadRawText(Context context) {
        InputStream is = null;
        BufferedReader br = null;
        try {
            is = context.getResources().openRawResource(R.raw.license_ofl);
            br = new BufferedReader(new InputStreamReader(is, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return "SIL Open Font License 1.1";
        } finally {
            try { if (br != null) br.close(); } catch (Throwable ignored) {}
            try { if (is != null) is.close(); } catch (Throwable ignored) {}
        }
    }
}
