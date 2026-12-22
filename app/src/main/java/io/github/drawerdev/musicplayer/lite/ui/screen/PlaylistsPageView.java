package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.content.Context;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.model.PlaylistItem;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.util.ArrayList;
import java.util.List;

/**
 * Panorama "playlists" page: user-created JSON playlists + scanned .m3u/.m3u8 playlists.
 */
public final class PlaylistsPageView extends LinearLayout {

    public interface Callbacks {
        void onOpenPlaylist(PlaylistItem playlist);
    }

    private final AppState appState;
    private final Callbacks callbacks;
    private final ListView listView;
    private final MetroTileView.PanoramaTitleView titleView;
    private final TextView newBtnText;
    private final TextView emptyHintView;
    private final PlaylistAdapter adapter;

    public PlaylistsPageView(final Context context, final AppState appState, Callbacks callbacks) {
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

        titleView = new MetroTileView.PanoramaTitleView(context, t, "playlists");
        titleView.setLeftPaddingPx(t.pageMarginPx);
        header.addView(titleView, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        MetroTileView.PressLinear newRow = new MetroTileView.PressLinear(context);
        newRow.setOrientation(HORIZONTAL);
        newRow.setPadding(t.pageMarginPx, t.dp(6f), t.pageMarginPx, t.dp(10f));
        newBtnText = new TextView(context);
        newBtnText.setTextSize(TypedValue.COMPLEX_UNIT_SP, t.isCompact ? 15f : 16.5f);
        newBtnText.setTypeface(t.lightFont);
        newRow.addView(newBtnText);
        newRow.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Strings st = appState.strings;
                MetroDialogs.showTextInputDialog(context, appState.theme, st,
                        st.newPlaylist, st.playlistNameHint, "", st.create,
                        new MetroDialogs.TextCallback() {
                            @Override
                            public void onConfirm(String text) {
                                appState.createUserPlaylist(text, null);
                            }
                        });
            }
        });
        header.addView(newRow);

        emptyHintView = new TextView(context);
        emptyHintView.setTextColor(Theme.TEXT_MUTED);
        emptyHintView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        emptyHintView.setPadding(t.pageMarginPx, t.dp(4f), t.pageMarginPx, t.dp(8f));
        header.addView(emptyHintView);

        listView = new ListView(context);
        Theme.disableFadingEdges(listView);
        listView.setCacheColorHint(Color.TRANSPARENT);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setClipChildren(true);
        listView.setClipToPadding(false);
        listView.setPadding(0, 0, 0, t.miniPlayerClearancePx);
        listView.addHeaderView(header, null, false);

        adapter = new PlaylistAdapter(context);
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
        newBtnText.setText("+ " + s.newPlaylist);
        newBtnText.setTextColor(appState.accentTextColor);
        if (appState.allPlaylists.isEmpty()) {
            emptyHintView.setVisibility(VISIBLE);
            emptyHintView.setText(s.playlistHint);
        } else {
            emptyHintView.setVisibility(GONE);
        }
        adapter.notifyDataSetChanged();
    }

    private void showPlaylistMenu(final Context ctx, final PlaylistItem pl) {
        final Strings s = appState.strings;
        final String key = AppState.pinKeyForPlaylist(pl);
        boolean pinned = appState.isPinned(key);

        List<MetroDialogs.ActionItem> items = new ArrayList<MetroDialogs.ActionItem>();
        if (!pl.songs.isEmpty()) {
            items.add(new MetroDialogs.ActionItem(s.playAll, new Runnable() {
                @Override
                public void run() {
                    appState.playSongs(pl.songs, 0);
                }
            }));
            items.add(new MetroDialogs.ActionItem(s.shuffle, new Runnable() {
                @Override
                public void run() {
                    appState.shuffleSongs(pl.songs);
                }
            }));
        }
        items.add(new MetroDialogs.ActionItem(pinned ? s.unpinFromStart : s.pinToStart, new Runnable() {
            @Override
            public void run() {
                appState.togglePin(key);
            }
        }, true));
        if (pl.isUser) {
            items.add(new MetroDialogs.ActionItem(s.renamePlaylist, new Runnable() {
                @Override
                public void run() {
                    MetroDialogs.showTextInputDialog(ctx, appState.theme, s,
                            s.renamePlaylist, s.playlistNameHint, pl.name, s.save,
                            new MetroDialogs.TextCallback() {
                                @Override
                                public void onConfirm(String text) {
                                    appState.renameUserPlaylist(pl.id, text);
                                }
                            });
                }
            }));
            items.add(new MetroDialogs.ActionItem(s.deletePlaylist, new Runnable() {
                @Override
                public void run() {
                    MetroDialogs.showConfirmDialog(ctx, appState.theme, s,
                            s.deletePlaylist,
                            String.format(s.deletePlaylistConfirm, pl.name),
                            s.deletePlaylist,
                            new Runnable() {
                                @Override
                                public void run() {
                                    appState.deleteUserPlaylist(pl.id);
                                }
                            });
                }
            }));
        }
        MetroDialogs.showActionMenu(ctx, appState.theme, pl.name,
                pl.songs.size() + " " + s.songsCount, items, s.cancel);
    }

    private final class PlaylistAdapter extends BaseAdapter {
        private final Context ctx;

        PlaylistAdapter(Context ctx) {
            this.ctx = ctx;
        }

        private int cols() {
            return Math.max(2, appState.albumGridColumns);
        }

        @Override
        public int getCount() {
            int c = cols();
            return (appState.allPlaylists.size() + c - 1) / c;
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
            int gap = t.dp(8f);
            int availW = Math.max(t.dp(180f), t.screenWidthPx - t.pageMarginPx * 2);
            int tileSize = (availW - gap * (cols - 1)) / cols;

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(HORIZONTAL);
            row.setPadding(t.pageMarginPx, 0, t.pageMarginPx, gap);

            int base = rowIdx * cols;
            for (int c = 0; c < cols; c++) {
                int idx = base + c;
                if (idx < appState.allPlaylists.size()) {
                    final PlaylistItem pl = appState.allPlaylists.get(idx);
                    MetroTileView.PressFrame tile = new MetroTileView.PressFrame(ctx);
                    String typeLabel = pl.isUser ? "" : " \u00B7 M3U";
                    String sub = pl.songs.size() + " " + appState.strings.songsCount + typeLabel;
                    FrameLayout stacked = MetroTileView.createStackedArtworkView(
                            ctx, t, appState.imageLoader,
                            MetroTileView.collectPlaylistArtworks(pl.songs),
                            pl.name, tileSize, t.dp(6f), appState.accentColor, 40f,
                            pl.name, sub);
                    tile.addView(stacked, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    tile.setOnClickListener(new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (callbacks != null) callbacks.onOpenPlaylist(pl);
                        }
                    });
                    tile.setOnLongClickListener(new OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            showPlaylistMenu(ctx, pl);
                            return true;
                        }
                    });
                    LayoutParams lp = new LayoutParams(tileSize, tileSize);
                    if (c < cols - 1) lp.rightMargin = gap;
                    row.addView(tile, lp);
                } else {
                    View spacer = new View(ctx);
                    LayoutParams lp = new LayoutParams(tileSize, tileSize);
                    if (c < cols - 1) lp.rightMargin = gap;
                    row.addView(spacer, lp);
                }
            }
            return row;
        }
    }
}
