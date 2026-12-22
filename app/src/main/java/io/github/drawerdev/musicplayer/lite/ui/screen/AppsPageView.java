package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.model.AppEntry;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.util.ArrayList;
import java.util.List;

/**
 * Panorama "apps" launcher page (only shown when Music Home is enabled).
 */
public final class AppsPageView extends LinearLayout {

    private final AppState appState;
    private final ListView listView;
    private final MetroTileView.PanoramaTitleView titleView;
    private final MetroTileView.PressLinear hiddenAppsFooterBtn;
    private final TextView hiddenCountView;
    private final TextView hiddenLabelView;
    private final AppsAdapter adapter;
    private List<AppEntry> visibleApps = new ArrayList<AppEntry>();

    public AppsPageView(final Context context, final AppState appState) {
        super(context);
        this.appState = appState;
        setOrientation(VERTICAL);
        setClipChildren(true);

        Theme t = appState.theme;
        Strings s = appState.strings;

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(VERTICAL);
        header.setClipChildren(false);
        header.setPadding(0, t.statusBarHeightPx, 0, t.dp(6f));

        titleView = new MetroTileView.PanoramaTitleView(context, t, "apps");
        titleView.setLeftPaddingPx(t.pageMarginPx);
        header.addView(titleView, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout footer = new LinearLayout(context);
        footer.setOrientation(VERTICAL);
        footer.setPadding(t.pageMarginPx, t.dp(8f), t.pageMarginPx, t.dp(12f));

        hiddenAppsFooterBtn = new MetroTileView.PressLinear(context);
        hiddenAppsFooterBtn.setOrientation(HORIZONTAL);
        hiddenAppsFooterBtn.setGravity(Gravity.CENTER_VERTICAL);
        hiddenAppsFooterBtn.setPadding(0, t.dp(6f), 0, t.dp(6f));
        hiddenAppsFooterBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                MetroDialogs.showHiddenAppsDialog(context, appState);
            }
        });

        int boxPx = t.dp(44f);
        hiddenCountView = new TextView(context);
        hiddenCountView.setTypeface(t.lightFont);
        hiddenCountView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        hiddenCountView.setTextColor(appState.onAccentColor);
        hiddenCountView.setGravity(Gravity.CENTER);
        hiddenCountView.setBackgroundColor(appState.accentColor);
        hiddenAppsFooterBtn.addView(hiddenCountView, new LayoutParams(boxPx, boxPx));

        hiddenLabelView = new TextView(context);
        hiddenLabelView.setTypeface(t.lightFont);
        hiddenLabelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        hiddenLabelView.setTextColor(Theme.TEXT_PRIMARY);
        hiddenLabelView.setSingleLine(true);
        hiddenLabelView.setEllipsize(TextUtils.TruncateAt.END);
        LayoutParams hllp = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hllp.leftMargin = t.dp(16f);
        hiddenAppsFooterBtn.addView(hiddenLabelView, hllp);

        TextView plusView = new TextView(context);
        plusView.setText("+");
        plusView.setTypeface(t.lightFont);
        plusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        plusView.setTextColor(0x99FFFFFF);
        hiddenAppsFooterBtn.addView(plusView);

        footer.addView(hiddenAppsFooterBtn);

        listView = new ListView(context);
        Theme.disableFadingEdges(listView);
        listView.setCacheColorHint(Color.TRANSPARENT);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setFastScrollEnabled(true);
        listView.setClipChildren(true);
        listView.setClipToPadding(false);
        listView.setPadding(0, 0, 0, t.miniPlayerClearancePx);
        listView.addHeaderView(header, null, false);
        listView.addFooterView(footer, null, false);

        adapter = new AppsAdapter(context);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                int idx = position - listView.getHeaderViewsCount();
                if (idx >= 0 && idx < visibleApps.size()) {
                    launchApp(context, visibleApps.get(idx));
                }
            }
        });
        listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                int idx = position - listView.getHeaderViewsCount();
                if (idx >= 0 && idx < visibleApps.size()) {
                    showAppMenu(context, visibleApps.get(idx));
                    return true;
                }
                return false;
            }
        });
        addView(listView, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        rebuild();
    }

    public MetroTileView.PanoramaTitleView getTitleView() {
        return titleView;
    }

    public void rebuild() {
        listView.setPadding(0, 0, 0, appState.theme.miniPlayerClearancePx);
        Strings s = appState.strings;
        titleView.setAccentColor(appState.accentColor);
        visibleApps = appState.getVisibleApps();
        int hiddenCount = appState.hiddenApps.size();
        if (hiddenCount > 0) {
            hiddenAppsFooterBtn.setVisibility(VISIBLE);
            hiddenCountView.setText(String.valueOf(hiddenCount));
            hiddenCountView.setBackgroundColor(appState.accentColor);
            hiddenCountView.setTextColor(appState.onAccentColor);
            hiddenLabelView.setText(s.hiddenAppsFolder);
        } else {
            hiddenAppsFooterBtn.setVisibility(GONE);
        }
        adapter.notifyDataSetChanged();
    }

    private void launchApp(Context ctx, AppEntry entry) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.setComponent(new ComponentName(entry.packageName, entry.className));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            ctx.startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(ctx, entry.label, Toast.LENGTH_SHORT).show();
        }
    }

    private void showAppMenu(Context ctx, final AppEntry entry) {
        Strings s = appState.strings;
        List<MetroDialogs.ActionItem> items = new ArrayList<MetroDialogs.ActionItem>();
        items.add(new MetroDialogs.ActionItem(s.hideApp, new Runnable() {
            @Override
            public void run() {
                appState.hideApp(entry.getKey());
            }
        }));
        MetroDialogs.showActionMenu(ctx, appState.theme, entry.label, entry.packageName, items, s.cancel);
    }

    private final class AppsAdapter extends BaseAdapter {
        private final Context ctx;

        AppsAdapter(Context ctx) {
            this.ctx = ctx;
        }

        @Override
        public int getCount() {
            return visibleApps.size();
        }

        @Override
        public AppEntry getItem(int position) {
            return visibleApps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Theme t = appState.theme;
            ViewHolder vh;
            int iconBoxPx = t.dp(44f);
            if (convertView == null) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(t.pageMarginPx, t.dp(6f), t.pageMarginPx, t.dp(6f));

                FrameLayout iconFrame = new FrameLayout(ctx);
                ImageView iv = new ImageView(ctx);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iconFrame.addView(iv, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                row.addView(iconFrame, new LayoutParams(iconBoxPx, iconBoxPx));

                TextView label = new TextView(ctx);
                label.setTextColor(Theme.TEXT_PRIMARY);
                label.setTypeface(t.lightFont);
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, t.isCompact ? 17f : 18.5f);
                label.setSingleLine(true);
                label.setEllipsize(TextUtils.TruncateAt.END);
                label.setPadding(t.dp(16f), 0, 0, 0);
                row.addView(label, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                vh = new ViewHolder(iconFrame, iv, label);
                row.setTag(vh);
                convertView = row;
            } else {
                vh = (ViewHolder) convertView.getTag();
            }

            AppEntry entry = getItem(position);
            vh.iconFrame.setBackgroundColor(Color.TRANSPARENT);
            vh.icon.setImageDrawable(entry.icon);
            vh.label.setText(entry.label);
            return convertView;
        }
    }

    private static final class ViewHolder {
        final FrameLayout iconFrame;
        final ImageView icon;
        final TextView label;

        ViewHolder(FrameLayout iconFrame, ImageView icon, TextView label) {
            this.iconFrame = iconFrame;
            this.icon = icon;
            this.label = label;
        }
    }
}
