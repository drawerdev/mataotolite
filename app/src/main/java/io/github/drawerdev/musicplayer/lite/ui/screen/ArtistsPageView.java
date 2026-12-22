package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.content.Context;
import android.graphics.Color;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.model.ArtistItem;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.util.ArrayList;
import java.util.List;

/**
 * Panorama "artists" page: recycled ListView of multi-column square Metro artist tiles.
 */
public final class ArtistsPageView extends LinearLayout {

    public interface Callbacks {
        void onOpenArtist(ArtistItem artist);
    }

    private final AppState appState;
    private final Callbacks callbacks;
    private final ListView listView;
    private final MetroTileView.PanoramaTitleView titleView;
    private final TextView emptyView;
    private final ArtistGridAdapter adapter;

    public ArtistsPageView(Context context, AppState appState, Callbacks callbacks) {
        super(context);
        this.appState = appState;
        this.callbacks = callbacks;
        setOrientation(VERTICAL);
        setClipChildren(true);

        Theme t = appState.theme;
        Strings s = appState.strings;

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(VERTICAL);
        header.setClipChildren(false);
        header.setPadding(0, t.statusBarHeightPx, 0, t.dp(8f));

        titleView = new MetroTileView.PanoramaTitleView(context, t, "artists");
        titleView.setLeftPaddingPx(t.pageMarginPx);
        header.addView(titleView, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        emptyView = new TextView(context);
        emptyView.setTextColor(Theme.TEXT_MUTED);
        emptyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        emptyView.setPadding(t.pageMarginPx, t.dp(8f), t.pageMarginPx, t.dp(8f));
        header.addView(emptyView);

        listView = new ListView(context);
        Theme.disableFadingEdges(listView);
        listView.setCacheColorHint(Color.TRANSPARENT);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setClipChildren(true);
        listView.setClipToPadding(false);
        listView.setPadding(0, 0, 0, t.miniPlayerClearancePx);
        listView.addHeaderView(header, null, false);

        adapter = new ArtistGridAdapter(context);
        listView.setAdapter(adapter);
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
        if (appState.artists.isEmpty()) {
            emptyView.setVisibility(VISIBLE);
            emptyView.setText(appState.storageUnavailable ? s.sdCardUnavailable : s.noMusicFound);
        } else {
            emptyView.setVisibility(GONE);
        }
        adapter.notifyDataSetChanged();
    }

    private void showArtistMenu(Context ctx, final ArtistItem artist) {
        Strings s = appState.strings;
        final String key = AppState.pinKeyForArtist(artist);
        boolean pinned = appState.isPinned(key);
        List<MetroDialogs.ActionItem> items = new ArrayList<MetroDialogs.ActionItem>();
        items.add(new MetroDialogs.ActionItem(s.playAll, new Runnable() {
            @Override
            public void run() {
                appState.playSongs(artist.songs, 0);
            }
        }));
        items.add(new MetroDialogs.ActionItem(s.shuffle, new Runnable() {
            @Override
            public void run() {
                appState.shuffleSongs(artist.songs);
            }
        }));
        items.add(new MetroDialogs.ActionItem(pinned ? s.unpinFromStart : s.pinToStart, new Runnable() {
            @Override
            public void run() {
                appState.togglePin(key);
            }
        }, true));
        MetroDialogs.showActionMenu(ctx, appState.theme, artist.name,
                artist.songCount + " " + s.songsCount, items, s.cancel);
    }

    private final class ArtistGridAdapter extends BaseAdapter {
        private final Context ctx;

        ArtistGridAdapter(Context ctx) {
            this.ctx = ctx;
        }

        private int cols() {
            return Math.max(2, appState.artistGridColumns);
        }

        @Override
        public int getCount() {
            int c = cols();
            return (appState.artists.size() + c - 1) / c;
        }

        @Override
        public Object getItem(int position) {
            return position;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int rowIdx, View convertView, ViewGroup parent) {
            Theme t = appState.theme;
            int cols = cols();
            int gap = t.dp(10f);
            int availW = Math.max(t.dp(180f), t.screenWidthPx - t.pageMarginPx * 2);
            int tileSize = (availW - gap * (cols - 1)) / cols;
            int avatarSize = Math.round(tileSize * 0.92f);

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(HORIZONTAL);
            row.setPadding(t.pageMarginPx, 0, t.pageMarginPx, t.dp(12f));

            int base = rowIdx * cols;
            for (int c = 0; c < cols; c++) {
                int idx = base + c;
                if (idx < appState.artists.size()) {
                    final ArtistItem artist = appState.artists.get(idx);
                    MetroTileView.PressLinear cell = new MetroTileView.PressLinear(ctx);
                    cell.setOrientation(VERTICAL);
                    cell.setGravity(Gravity.CENTER_HORIZONTAL);

                    MetroTileView.CircleAvatarView avatar = new MetroTileView.CircleAvatarView(ctx, t);
                    avatar.bind(artist.representativeArtworkUri, artist.name, avatarSize,
                            appState.accentColor, t, appState.imageLoader);
                    cell.addView(avatar, new LayoutParams(avatarSize, avatarSize));

                    TextView nameTv = new TextView(ctx);
                    nameTv.setText(artist.name);
                    nameTv.setTypeface(t.boldFont);
                    nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                    nameTv.setTextColor(Theme.TEXT_PRIMARY);
                    nameTv.setGravity(Gravity.CENTER_HORIZONTAL);
                    nameTv.setSingleLine(true);
                    nameTv.setEllipsize(TextUtils.TruncateAt.END);
                    LayoutParams nlp = new LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    nlp.topMargin = t.dp(6f);
                    cell.addView(nameTv, nlp);

                    TextView countTv = new TextView(ctx);
                    countTv.setText(artist.songCount + " " + appState.strings.songsCount);
                    countTv.setTypeface(t.regularFont);
                    countTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                    countTv.setTextColor(0x99FFFFFF);
                    countTv.setGravity(Gravity.CENTER_HORIZONTAL);
                    countTv.setSingleLine(true);
                    countTv.setEllipsize(TextUtils.TruncateAt.END);
                    cell.addView(countTv, new LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                    cell.setOnClickListener(new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (callbacks != null) callbacks.onOpenArtist(artist);
                        }
                    });
                    cell.setOnLongClickListener(new OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            showArtistMenu(ctx, artist);
                            return true;
                        }
                    });
                    LayoutParams lp = new LayoutParams(tileSize, ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (c < cols - 1) lp.rightMargin = gap;
                    row.addView(cell, lp);
                } else {
                    View spacer = new View(ctx);
                    LayoutParams lp = new LayoutParams(tileSize, avatarSize);
                    if (c < cols - 1) lp.rightMargin = gap;
                    row.addView(spacer, lp);
                }
            }
            return row;
        }
    }
}
