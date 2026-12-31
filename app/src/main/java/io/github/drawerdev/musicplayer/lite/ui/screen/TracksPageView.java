package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.model.Song;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.util.Locale;

/**
 * Panorama "tracks" page powered by recycled ListView rows (zero inline seekbar, smooth for 1000+ songs).
 */
public final class TracksPageView extends LinearLayout {

    private final AppState appState;
    private final ListView listView;
    private final MetroTileView.PanoramaTitleView titleView;
    private final EditText searchEdit;
    private final GradientDrawable searchBg;
    private final TextView searchToggleBtn;
    private final TextView sortCriteriaBtn;
    private final TextView sortOrderBtn;
    private final TrackAdapter adapter;
    private boolean searchVisible = false;

    public TracksPageView(final Context context, final AppState appState) {
        super(context);
        this.appState = appState;
        setOrientation(VERTICAL);
        setClipChildren(true);

        Theme t = appState.theme;
        Strings s = appState.strings;

        // Scrollable header placed into ListView so title frees vertical space
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(VERTICAL);
        header.setClipChildren(false);
        header.setPadding(0, t.statusBarHeightPx, 0, t.dp(6f));

        titleView = new MetroTileView.PanoramaTitleView(context, t, "tracks");
        titleView.setLeftPaddingPx(t.pageMarginPx);
        header.addView(titleView, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Toolbar row: search / sort criteria / sort order (24dp spacing)
        LinearLayout tools = new LinearLayout(context);
        tools.setOrientation(HORIZONTAL);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        tools.setPadding(t.pageMarginPx, t.dp(6f), t.pageMarginPx, t.dp(8f));
        int toolGap = t.dp(24f);

        searchToggleBtn = makeToolText(context, t, s.search);
        searchToggleBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                searchVisible = !searchVisible;
                searchEdit.setVisibility(searchVisible ? VISIBLE : GONE);
                searchToggleBtn.setTextColor(searchVisible ? appState.accentTextColor : 0xD9FFFFFF);
                if (!searchVisible) {
                    searchEdit.setText("");
                    appState.setSearchQuery("");
                } else {
                    searchEdit.requestFocus();
                }
            }
        });
        LayoutParams stLp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.rightMargin = toolGap;
        tools.addView(searchToggleBtn, stLp);

        sortCriteriaBtn = makeToolText(context, t, "");
        sortCriteriaBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                String next = "TITLE".equals(appState.sortCriteria) ? "DATE_ADDED" : "TITLE";
                appState.setSortCriteria(next);
            }
        });
        LayoutParams scLp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scLp.rightMargin = toolGap;
        tools.addView(sortCriteriaBtn, scLp);

        sortOrderBtn = makeToolText(context, t, "");
        sortOrderBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setSortAscending(!appState.sortAscending);
            }
        });
        tools.addView(sortOrderBtn);

        header.addView(tools);

        // Search box sits above ListView when toggled open so ListView updates never drop EditText focus
        searchEdit = new EditText(context);
        searchEdit.setSingleLine(true);
        searchEdit.setTextColor(Theme.TEXT_PRIMARY);
        searchEdit.setHintTextColor(Theme.TEXT_MUTED);
        searchEdit.setHint(s.searchSongs);
        searchEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        searchBg = new GradientDrawable();
        searchBg.setColor(Theme.BAR_BG);
        searchBg.setStroke(Math.max(1, t.dp(1f)), appState.accentColor);
        searchEdit.setBackgroundDrawable(searchBg);
        int ep = t.dp(8f);
        searchEdit.setPadding(ep, ep, ep, ep);
        searchEdit.setVisibility(GONE);
        searchEdit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s1, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s1, int start, int before, int count) {
                appState.setSearchQuery(s1 != null ? s1.toString() : "");
            }
            @Override public void afterTextChanged(Editable s1) {}
        });
        LayoutParams slp = new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = t.pageMarginPx;
        slp.rightMargin = t.pageMarginPx;
        slp.topMargin = t.statusBarHeightPx > 0 ? t.statusBarHeightPx : t.dp(4f);
        slp.bottomMargin = t.dp(4f);
        addView(searchEdit, slp);

        listView = new ListView(context);
        Theme.disableFadingEdges(listView);
        listView.setCacheColorHint(Color.TRANSPARENT);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setVerticalScrollBarEnabled(false);
        listView.setClipChildren(true);
        listView.setClipToPadding(false);
        listView.setPadding(0, 0, 0, t.miniPlayerClearancePx);
        listView.addHeaderView(header, null, false);

        adapter = new TrackAdapter(context);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                int idx = position - listView.getHeaderViewsCount();
                if (idx >= 0 && idx < appState.filteredSongs.size()) {
                    appState.playSongs(appState.filteredSongs, idx);
                }
            }
        });
        listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                int idx = position - listView.getHeaderViewsCount();
                if (idx >= 0 && idx < appState.filteredSongs.size()) {
                    MetroDialogs.showAddToPlaylistDialog(context, appState, appState.filteredSongs.get(idx));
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

    private TextView makeToolText(Context context, Theme t, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextColor(0xD9FFFFFF);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        tv.setTypeface(t.regularFont);
        tv.setPadding(0, t.dp(4f), 0, t.dp(4f));
        return tv;
    }

    public void rebuild() {
        listView.setPadding(0, 0, 0, appState.theme.miniPlayerClearancePx);
        Strings s = appState.strings;
        titleView.setAccentColor(appState.accentColor);
        searchBg.setStroke(Math.max(1, appState.theme.dp(1f)), appState.accentColor);
        searchToggleBtn.setText(s.search);
        searchToggleBtn.setTextColor(searchVisible ? appState.accentTextColor : 0xD9FFFFFF);
        sortCriteriaBtn.setText(("DATE_ADDED".equals(appState.sortCriteria) ? s.sortByDateAdded : s.sortByTitle)
                // Android 2.x fonts lack U+25BE; U+25BC is there.
                + (Build.VERSION.SDK_INT >= 19 ? " \u25BE" : " \u25BC"));
        sortCriteriaBtn.setTextColor(0xD9FFFFFF);
        sortOrderBtn.setText(appState.sortAscending ? s.ascending : s.descending);
        sortOrderBtn.setTextColor(0xD9FFFFFF);
        searchEdit.setHint(s.searchSongs);
        adapter.notifyDataSetChanged();
    }

    public void refreshPlayingHighlight() {
        adapter.notifyDataSetChanged();
    }

    public static String formatDuration(long ms) {
        long sec = Math.max(0L, ms / 1000L);
        long min = sec / 60L;
        long rem = sec % 60L;
        return String.format(Locale.US, "%d:%02d", min, rem);
    }

    private final class TrackAdapter extends BaseAdapter {
        private final Context ctx;

        TrackAdapter(Context ctx) {
            this.ctx = ctx;
        }

        @Override
        public int getCount() {
            return appState.filteredSongs.size();
        }

        @Override
        public Song getItem(int position) {
            return appState.filteredSongs.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ViewHolder vh;
            Theme t = appState.theme;
            if (convertView == null) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                int padV = t.dp(t.isCompact ? 8f : 10f);
                row.setPadding(t.pageMarginPx, padV, t.pageMarginPx, padV);

                LinearLayout col = new LinearLayout(ctx);
                col.setOrientation(VERTICAL);
                TextView title = new TextView(ctx);
                title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
                title.setTypeface(t.boldFont);
                title.setSingleLine(true);
                title.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(title);

                TextView sub = new TextView(ctx);
                sub.setTextColor(0x99FFFFFF);
                sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                sub.setSingleLine(true);
                sub.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(sub);

                row.addView(col, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView dur = new TextView(ctx);
                dur.setTextColor(0x66FFFFFF);
                dur.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                dur.setPadding(t.dp(8f), 0, 0, 0);
                row.addView(dur);

                vh = new ViewHolder(title, sub, dur);
                row.setTag(vh);
                convertView = row;
            } else {
                vh = (ViewHolder) convertView.getTag();
            }

            Song song = getItem(position);
            Song current = appState.getCurrentSong();
            boolean isPlayingThis = current != null && current.mediaId.equals(song.mediaId);

            vh.title.setText(song.title);
            vh.title.setTextColor(isPlayingThis ? appState.accentTextColor : Theme.TEXT_PRIMARY);
            vh.title.setTypeface(t.boldFont);
            vh.subtitle.setText(song.artist);
            vh.subtitle.setTextColor(isPlayingThis ? appState.accentTextColor : 0x99FFFFFF);
            vh.duration.setText(formatDuration(song.durationMs));
            return convertView;
        }
    }

    private static final class ViewHolder {
        final TextView title;
        final TextView subtitle;
        final TextView duration;

        ViewHolder(TextView title, TextView subtitle, TextView duration) {
            this.title = title;
            this.subtitle = subtitle;
            this.duration = duration;
        }
    }
}
