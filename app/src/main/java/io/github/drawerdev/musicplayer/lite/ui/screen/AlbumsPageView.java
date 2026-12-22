package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.content.Context;
import android.graphics.Color;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.model.AlbumItem;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.util.ArrayList;
import java.util.List;

/**
 * Panorama "albums" page: recycled ListView of configurable 2/3/4 column Metro album tiles.
 */
public final class AlbumsPageView extends LinearLayout {

    public interface Callbacks {
        void onOpenAlbum(AlbumItem album);
    }

    private final AppState appState;
    private final Callbacks callbacks;
    private final ListView listView;
    private final MetroTileView.PanoramaTitleView titleView;
    private final TextView emptyView;
    private final AlbumGridAdapter adapter;

    public AlbumsPageView(Context context, AppState appState, Callbacks callbacks) {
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
        header.setPadding(0, t.statusBarHeightPx, 0, t.dp(6f));

        titleView = new MetroTileView.PanoramaTitleView(context, t, "albums");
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

        adapter = new AlbumGridAdapter(context);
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
        if (appState.albums.isEmpty()) {
            emptyView.setVisibility(VISIBLE);
            emptyView.setText(appState.storageUnavailable ? s.sdCardUnavailable : s.noMusicFound);
        } else {
            emptyView.setVisibility(GONE);
        }
        adapter.notifyDataSetChanged();
    }

    private void showAlbumMenu(Context ctx, final AlbumItem album) {
        Strings s = appState.strings;
        final String key = AppState.pinKeyForAlbum(album);
        boolean pinned = appState.isPinned(key);
        List<MetroDialogs.ActionItem> items = new ArrayList<MetroDialogs.ActionItem>();
        items.add(new MetroDialogs.ActionItem(s.playAll, new Runnable() {
            @Override
            public void run() {
                appState.playSongs(album.songs, 0);
            }
        }));
        items.add(new MetroDialogs.ActionItem(s.shuffle, new Runnable() {
            @Override
            public void run() {
                appState.shuffleSongs(album.songs);
            }
        }));
        items.add(new MetroDialogs.ActionItem(pinned ? s.unpinFromStart : s.pinToStart, new Runnable() {
            @Override
            public void run() {
                appState.togglePin(key);
            }
        }, true));
        MetroDialogs.showActionMenu(ctx, appState.theme, album.title, album.artist, items, s.cancel);
    }

    private final class AlbumGridAdapter extends BaseAdapter {
        private final Context ctx;

        AlbumGridAdapter(Context ctx) {
            this.ctx = ctx;
        }

        private int cols() {
            return Math.max(2, appState.albumGridColumns);
        }

        @Override
        public int getCount() {
            int c = cols();
            return (appState.albums.size() + c - 1) / c;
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
            int gap = t.dp(6f);
            int availW = Math.max(t.dp(180f), t.screenWidthPx - t.pageMarginPx * 2);
            int tileSize = (availW - gap * (cols - 1)) / cols;

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(HORIZONTAL);
            row.setPadding(t.pageMarginPx, 0, t.pageMarginPx, gap);

            int base = rowIdx * cols;
            for (int c = 0; c < cols; c++) {
                int idx = base + c;
                if (idx < appState.albums.size()) {
                    final AlbumItem album = appState.albums.get(idx);
                    MetroTileView.PressFrame tile = createAlbumTile(ctx, t, album, tileSize);
                    tile.setOnClickListener(new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (callbacks != null) callbacks.onOpenAlbum(album);
                        }
                    });
                    tile.setOnLongClickListener(new OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            showAlbumMenu(ctx, album);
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

        private MetroTileView.PressFrame createAlbumTile(Context ctx, Theme t, AlbumItem album, int tileSize) {
            MetroTileView.PressFrame tile = new MetroTileView.PressFrame(ctx);
            tile.setBackgroundColor(appState.accentColor);

            TextView letter = new TextView(ctx);
            letter.setText(MetroTileView.firstUpperLetter(album.title, ""));
            letter.setTypeface(t.lightFont);
            letter.setTextSize(TypedValue.COMPLEX_UNIT_SP, 48f);
            letter.setTextColor(Theme.withAlpha(appState.onAccentColor, 0xCC));
            letter.setGravity(Gravity.CENTER);
            tile.addView(letter, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            if (album.artworkUri != null) {
                ImageView iv = new ImageView(ctx);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                tile.addView(iv, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                appState.imageLoader.loadInto(iv, album.artworkUri, tileSize, 0);

                View scrim = new View(ctx);
                scrim.setBackgroundDrawable(MetroTileView.createVerticalGradient(0x00000000, 0x8C000000));
                FrameLayout.LayoutParams scrimLp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(tileSize * 0.55f)));
                scrimLp.gravity = Gravity.BOTTOM;
                tile.addView(scrim, scrimLp);
            }

            LinearLayout labels = new LinearLayout(ctx);
            labels.setOrientation(VERTICAL);
            int pad = t.dp(8f);
            labels.setPadding(pad, pad, pad, pad);

            boolean hasArt = album.artworkUri != null;
            // A dark shadow only helps light text.
            boolean shadow = hasArt || appState.onAccentColor == Theme.TEXT_PRIMARY;

            TextView titleTv = new TextView(ctx);
            titleTv.setText(album.title);
            titleTv.setTypeface(t.boldFont);
            titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            titleTv.setTextColor(hasArt ? Theme.TEXT_PRIMARY : appState.onAccentColor);
            titleTv.setSingleLine(true);
            titleTv.setEllipsize(TextUtils.TruncateAt.END);
            if (shadow) MetroTileView.applyTileShadow(titleTv);
            labels.addView(titleTv);

            if (album.artist != null && album.artist.length() > 0) {
                TextView subTv = new TextView(ctx);
                subTv.setText(album.artist);
                subTv.setTypeface(t.regularFont);
                subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                subTv.setTextColor(hasArt ? 0xBFFFFFFF
                        : Theme.withAlpha(appState.onAccentColor, 0xBF));
                subTv.setSingleLine(true);
                subTv.setEllipsize(TextUtils.TruncateAt.END);
                if (shadow) MetroTileView.applyTileShadow(subTv);
                labels.addView(subTv);
            }

            FrameLayout.LayoutParams lblLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lblLp.gravity = Gravity.BOTTOM;
            tile.addView(labels, lblLp);
            return tile;
        }
    }
}
