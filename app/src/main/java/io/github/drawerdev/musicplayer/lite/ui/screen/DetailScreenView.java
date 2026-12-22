package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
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
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.model.AlbumItem;
import io.github.drawerdev.musicplayer.lite.model.ArtistItem;
import io.github.drawerdev.musicplayer.lite.model.PlaylistItem;
import io.github.drawerdev.musicplayer.lite.model.Song;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.util.ArrayList;
import java.util.List;

/**
 * Single-scroll detail view for Album, Artist, and Playlist using ListView + Header.
 */
public final class DetailScreenView extends LinearLayout {

    public static final int MODE_ALBUM = 1;
    public static final int MODE_ARTIST = 2;
    public static final int MODE_PLAYLIST = 3;

    public interface Callbacks {
        void onBack();
        void onOpenAlbum(AlbumItem album);
    }

    private final AppState appState;
    private final Callbacks callbacks;
    private final int mode;

    private AlbumItem albumItem;
    private ArtistItem artistItem;
    private PlaylistItem playlistItem;
    private String playlistId;

    private final ListView listView;
    private final LinearLayout headerBody;
    private final SongAdapter adapter;
    private List<Song> currentSongs = new ArrayList<Song>();

    public static DetailScreenView forAlbum(Context ctx, AppState state, AlbumItem album, Callbacks cb) {
        return new DetailScreenView(ctx, state, MODE_ALBUM, album, null, null, cb);
    }

    public static DetailScreenView forArtist(Context ctx, AppState state, ArtistItem artist, Callbacks cb) {
        return new DetailScreenView(ctx, state, MODE_ARTIST, null, artist, null, cb);
    }

    public static DetailScreenView forPlaylist(Context ctx, AppState state, PlaylistItem playlist, Callbacks cb) {
        return new DetailScreenView(ctx, state, MODE_PLAYLIST, null, null, playlist, cb);
    }

    private DetailScreenView(
            final Context context,
            final AppState appState,
            int mode,
            AlbumItem album,
            ArtistItem artist,
            PlaylistItem playlist,
            final Callbacks callbacks
    ) {
        super(context);
        this.appState = appState;
        this.mode = mode;
        this.albumItem = album;
        this.artistItem = artist;
        this.playlistItem = playlist;
        this.playlistId = playlist != null ? playlist.id : null;
        this.callbacks = callbacks;
        setOrientation(VERTICAL);
        setClipChildren(true);

        Theme t = appState.theme;

        headerBody = new LinearLayout(context);
        headerBody.setOrientation(VERTICAL);
        headerBody.setClipChildren(false);
        headerBody.setPadding(0, t.statusBarHeightPx, 0, t.dp(8f));

        listView = new ListView(context);
        Theme.disableFadingEdges(listView);
        listView.setCacheColorHint(Color.TRANSPARENT);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setClipChildren(true);
        listView.setClipToPadding(false);
        listView.setPadding(0, 0, 0, t.miniPlayerClearancePx);
        listView.addHeaderView(headerBody, null, false);

        adapter = new SongAdapter(context);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                int idx = position - listView.getHeaderViewsCount();
                if (idx >= 0 && idx < currentSongs.size()) {
                    appState.playSongs(currentSongs, idx);
                }
            }
        });
        listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                int idx = position - listView.getHeaderViewsCount();
                if (idx >= 0 && idx < currentSongs.size()) {
                    handleSongLongPress(context, idx, currentSongs.get(idx));
                    return true;
                }
                return false;
            }
        });
        addView(listView, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        rebuild();
    }

    private MetroTileView.PressFrame createBackButton(Context ctx, Theme t) {
        int btnSz = t.dp(42f);
        int iconSz = t.dp(22f);
        MetroTileView.PressFrame backBtn = new MetroTileView.PressFrame(ctx);
        backBtn.setLayoutParams(new LayoutParams(btnSz, btnSz));
        backBtn.addView(new MetroTileView.IconView(ctx, MetroTileView.IconView.BACK, Theme.TEXT_PRIMARY),
                new FrameLayout.LayoutParams(iconSz, iconSz, Gravity.CENTER));
        backBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) callbacks.onBack();
            }
        });
        return backBtn;
    }

    private MetroTileView.WrapLayout createPlayShuffleLinks(
            Context ctx,
            Theme t,
            Strings s,
            final String pinKey
    ) {
        MetroTileView.WrapLayout links = new MetroTileView.WrapLayout(ctx, t.dp(24f), t.dp(6f));
        MetroTileView.PressLinear playBtn = MetroTileView.createLinkRow(
                ctx, t, s.playAll, 0xD9FFFFFF, 16f);
        playBtn.setPadding(0, t.dp(4f), 0, t.dp(4f));
        playBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.playSongs(currentSongs, 0);
            }
        });
        links.addView(playBtn);

        MetroTileView.PressLinear shufBtn = MetroTileView.createLinkRow(
                ctx, t, s.shuffle, 0xD9FFFFFF, 16f);
        shufBtn.setPadding(0, t.dp(4f), 0, t.dp(4f));
        shufBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.shuffleSongs(currentSongs);
            }
        });
        links.addView(shufBtn);

        boolean pinned = appState.isPinned(pinKey);
        MetroTileView.PressLinear pinBtn = MetroTileView.createLinkRow(
                ctx, t, pinned ? s.unpinFromStart : s.pinToStart, 0x99FFFFFF, 14f);
        pinBtn.setPadding(0, t.dp(4f), 0, t.dp(4f));
        pinBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.togglePin(pinKey);
                rebuild();
            }
        });
        links.addView(pinBtn);
        return links;
    }

    public void rebuild() {
        Context ctx = getContext();
        Theme t = appState.theme;
        Strings s = appState.strings;
        headerBody.removeAllViews();

        LinearLayout backRow = new LinearLayout(ctx);
        backRow.setOrientation(HORIZONTAL);
        backRow.setPadding(Math.max(0, t.pageMarginPx - t.dp(10f)), t.dp(6f), t.pageMarginPx, 0);
        backRow.addView(createBackButton(ctx, t));
        headerBody.addView(backRow);

        if (mode == MODE_ALBUM && albumItem != null) {
            currentSongs = albumItem.songs;
            buildAlbumHeader(ctx, t, s, albumItem);
        } else if (mode == MODE_ARTIST && artistItem != null) {
            ArtistItem latest = appState.findArtist(artistItem.name);
            if (latest != null) artistItem = latest;
            currentSongs = artistItem.songs;
            String sub = artistItem.albumCount + " " + s.albumsTile + " \u00B7 " + artistItem.songCount + " " + s.songsCount;
            buildBigTitleHeader(ctx, t, s, artistItem.name, sub, AppState.pinKeyForArtist(artistItem), false);
        } else if (mode == MODE_PLAYLIST && playlistId != null) {
            PlaylistItem latest = appState.findPlaylistById(playlistId);
            if (latest != null) {
                playlistItem = latest;
            }
            if (playlistItem == null) {
                if (callbacks != null) callbacks.onBack();
                return;
            }
            currentSongs = playlistItem.songs;
            String sub = currentSongs.size() + " " + s.songsCount + (playlistItem.isUser ? "" : " \u00B7 M3U");
            buildBigTitleHeader(ctx, t, s, playlistItem.name, sub, AppState.pinKeyForPlaylist(playlistItem), playlistItem.isUser);
            if (currentSongs.isEmpty()) {
                TextView empty = new TextView(ctx);
                empty.setText(s.playlistEmpty);
                empty.setTextColor(Theme.TEXT_MUTED);
                empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                empty.setPadding(t.pageMarginPx, t.dp(12f), t.pageMarginPx, t.dp(8f));
                headerBody.addView(empty);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void buildAlbumHeader(Context ctx, Theme t, Strings s, AlbumItem album) {
        LinearLayout topRow = new LinearLayout(ctx);
        topRow.setOrientation(HORIZONTAL);
        topRow.setGravity(Gravity.TOP);
        topRow.setPadding(t.pageMarginPx, t.dp(8f), t.pageMarginPx, t.dp(10f));

        int artPx = t.dp(t.isCompact ? 76f : 96f);
        FrameLayout artBox = new FrameLayout(ctx);
        artBox.setBackgroundColor(appState.accentColor);
        TextView letter = new TextView(ctx);
        letter.setText(MetroTileView.firstUpperLetter(album.title, ""));
        letter.setTypeface(t.lightFont);
        letter.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32f);
        letter.setTextColor(appState.onAccentColor);
        letter.setGravity(Gravity.CENTER);
        artBox.addView(letter, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (album.artworkUri != null) {
            ImageView iv = new ImageView(ctx);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            artBox.addView(iv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            appState.imageLoader.loadInto(iv, album.artworkUri, artPx, 0);
        }
        topRow.addView(artBox, new LayoutParams(artPx, artPx));

        LinearLayout meta = new LinearLayout(ctx);
        meta.setOrientation(VERTICAL);
        meta.setPadding(t.dp(14f), 0, 0, 0);

        TextView albumTitle = new TextView(ctx);
        albumTitle.setText(album.title);
        albumTitle.setTypeface(t.lightFont);
        albumTitle.setTextColor(appState.accentTextColor);
        albumTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, t.isCompact ? 20f : 24f);
        albumTitle.setMaxLines(3);
        albumTitle.setEllipsize(TextUtils.TruncateAt.END);
        albumTitle.setIncludeFontPadding(false);
        meta.addView(albumTitle);

        TextView artistTv = new TextView(ctx);
        artistTv.setText(album.artist + " \u00B7 " + currentSongs.size() + " " + s.songsCount);
        artistTv.setTypeface(t.regularFont);
        artistTv.setTextColor(0x99FFFFFF);
        artistTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        artistTv.setSingleLine(true);
        artistTv.setEllipsize(TextUtils.TruncateAt.END);
        LayoutParams arLp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arLp.topMargin = t.dp(4f);
        meta.addView(artistTv, arLp);

        MetroTileView.WrapLayout links = createPlayShuffleLinks(ctx, t, s, AppState.pinKeyForAlbum(album));
        LayoutParams lkLp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lkLp.topMargin = t.dp(10f);
        meta.addView(links, lkLp);

        topRow.addView(meta, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        headerBody.addView(topRow);
        addMarginDivider(ctx, t);
    }

    private void buildBigTitleHeader(
            final Context ctx,
            Theme t,
            final Strings s,
            String title,
            String subtitle,
            String pinKey,
            boolean showUserPlaylistActions
    ) {
        MetroTileView.PanoramaTitleView bigTitle = new MetroTileView.PanoramaTitleView(
                ctx, t, title, t.detailTitleSp, t.dp(t.isCompact ? 6f : 10f), appState.accentTextColor);
        bigTitle.setLeftPaddingPx(t.pageMarginPx);
        headerBody.addView(bigTitle, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView subTv = new TextView(ctx);
        subTv.setText(subtitle);
        subTv.setTypeface(t.regularFont);
        subTv.setTextColor(0x99FFFFFF);
        subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        subTv.setSingleLine(true);
        subTv.setEllipsize(TextUtils.TruncateAt.END);
        subTv.setPadding(t.pageMarginPx, t.dp(2f), t.pageMarginPx, 0);
        headerBody.addView(subTv);

        MetroTileView.WrapLayout links = createPlayShuffleLinks(ctx, t, s, pinKey);
        links.setPadding(t.pageMarginPx, t.dp(8f), t.pageMarginPx, t.dp(4f));
        headerBody.addView(links);

        if (showUserPlaylistActions && playlistItem != null) {
            MetroTileView.WrapLayout editRow = new MetroTileView.WrapLayout(ctx, t.dp(24f), t.dp(6f));
            editRow.setPadding(t.pageMarginPx, t.dp(4f), t.pageMarginPx, t.dp(4f));

            MetroTileView.PressLinear renameBtn = MetroTileView.createLinkRow(
                    ctx, t, s.renamePlaylist, appState.accentTextColor, 14f);
            renameBtn.setPadding(0, t.dp(4f), 0, t.dp(4f));
            renameBtn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    MetroDialogs.showTextInputDialog(ctx, appState.theme, s,
                            s.renamePlaylist, s.playlistNameHint, playlistItem.name, s.save,
                            new MetroDialogs.TextCallback() {
                                @Override
                                public void onConfirm(String text) {
                                    appState.renameUserPlaylist(playlistItem.id, text);
                                }
                            });
                }
            });
            editRow.addView(renameBtn);

            MetroTileView.PressLinear delBtn = MetroTileView.createLinkRow(
                    ctx, t, s.deletePlaylist, 0xFFFF6B6B, 14f);
            delBtn.setPadding(0, t.dp(4f), 0, t.dp(4f));
            delBtn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    MetroDialogs.showConfirmDialog(ctx, appState.theme, s,
                            s.deletePlaylist,
                            String.format(s.deletePlaylistConfirm, playlistItem.name),
                            s.deletePlaylist,
                            new Runnable() {
                                @Override
                                public void run() {
                                    appState.deleteUserPlaylist(playlistItem.id);
                                    if (callbacks != null) callbacks.onBack();
                                }
                            });
                }
            });
            editRow.addView(delBtn);
            headerBody.addView(editRow);
        }

        addMarginDivider(ctx, t);
    }

    private void addMarginDivider(Context ctx, Theme t) {
        View line = new View(ctx);
        // Not setBackgroundColor: on Android 2.x ColorDrawable fills the whole clip, and headerBody
        // does not clip its children, so the 1px line painted the entire header gray.
        GradientDrawable lineBg = new GradientDrawable();
        lineBg.setColor(Theme.DIVIDER);
        line.setBackgroundDrawable(lineBg);
        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.leftMargin = t.pageMarginPx;
        lp.rightMargin = t.pageMarginPx;
        lp.topMargin = t.dp(8f);
        lp.bottomMargin = t.dp(4f);
        headerBody.addView(line, lp);
    }

    private void handleSongLongPress(final Context ctx, final int index, final Song song) {
        if (mode == MODE_PLAYLIST && playlistItem != null && playlistItem.isUser) {
            Strings s = appState.strings;
            List<MetroDialogs.ActionItem> items = new ArrayList<MetroDialogs.ActionItem>();
            if (index > 0) {
                items.add(new MetroDialogs.ActionItem(s.moveUp, new Runnable() {
                    @Override
                    public void run() {
                        appState.moveSongInUserPlaylist(playlistItem.id, index, -1);
                    }
                }));
            }
            if (index + 1 < currentSongs.size()) {
                items.add(new MetroDialogs.ActionItem(s.moveDown, new Runnable() {
                    @Override
                    public void run() {
                        appState.moveSongInUserPlaylist(playlistItem.id, index, 1);
                    }
                }));
            }
            items.add(new MetroDialogs.ActionItem(s.removeFromPlaylist, new Runnable() {
                @Override
                public void run() {
                    appState.removeSongFromUserPlaylist(playlistItem.id, index);
                }
            }));
            items.add(new MetroDialogs.ActionItem(s.addToPlaylist, new Runnable() {
                @Override
                public void run() {
                    MetroDialogs.showAddToPlaylistDialog(ctx, appState, song);
                }
            }));
            MetroDialogs.showActionMenu(ctx, appState.theme, song.title, song.artist, items, s.cancel);
        } else {
            MetroDialogs.showAddToPlaylistDialog(ctx, appState, song);
        }
    }

    public void refreshPlayingHighlight() {
        adapter.notifyDataSetChanged();
    }

    private final class SongAdapter extends BaseAdapter {
        private final Context ctx;

        SongAdapter(Context ctx) {
            this.ctx = ctx;
        }

        @Override
        public int getCount() {
            return currentSongs.size();
        }

        @Override
        public Song getItem(int position) {
            return currentSongs.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Theme t = appState.theme;
            ViewHolder vh;
            if (convertView == null) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                int padV = t.dp(10f);
                row.setPadding(t.pageMarginPx, padV, t.pageMarginPx, padV);

                TextView num = new TextView(ctx);
                num.setTextColor(0x66FFFFFF);
                num.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                num.setMinWidth(t.dp(26f));
                row.addView(num);

                LinearLayout col = new LinearLayout(ctx);
                col.setOrientation(VERTICAL);
                TextView title = new TextView(ctx);
                title.setTypeface(t.boldFont);
                title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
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

                vh = new ViewHolder(num, title, sub, dur);
                row.setTag(vh);
                convertView = row;
            } else {
                vh = (ViewHolder) convertView.getTag();
            }

            Song song = getItem(position);
            Song current = appState.getCurrentSong();
            boolean isPlayingThis = current != null && current.mediaId.equals(song.mediaId);

            if (mode == MODE_ARTIST) {
                vh.num.setVisibility(GONE);
            } else {
                vh.num.setVisibility(VISIBLE);
                vh.num.setText(mode == MODE_ALBUM && song.trackNumber > 0
                        ? String.valueOf(song.trackNumber)
                        : String.valueOf(position + 1));
                vh.num.setTextColor(isPlayingThis ? appState.accentTextColor : 0x66FFFFFF);
            }
            vh.title.setText(song.title);
            vh.title.setTextColor(isPlayingThis ? appState.accentTextColor : Theme.TEXT_PRIMARY);
            vh.title.setTypeface(t.boldFont);
            String subText = mode == MODE_ALBUM
                    ? song.artist
                    : (mode == MODE_ARTIST
                            ? ((song.album != null && song.album.length() > 0) ? song.album : song.artist)
                            : (song.artist + " \u00B7 " + song.album));
            vh.subtitle.setText(subText);
            vh.subtitle.setTextColor(isPlayingThis ? appState.accentTextColor : 0x99FFFFFF);
            vh.duration.setText(TracksPageView.formatDuration(song.durationMs));
            return convertView;
        }
    }

    private static final class ViewHolder {
        final TextView num;
        final TextView title;
        final TextView subtitle;
        final TextView duration;

        ViewHolder(TextView num, TextView title, TextView subtitle, TextView duration) {
            this.num = num;
            this.title = title;
            this.subtitle = subtitle;
            this.duration = duration;
        }
    }
}
