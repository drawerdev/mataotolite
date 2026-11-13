package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import io.github.drawerdev.musicplayer.lite.model.AlbumItem;
import io.github.drawerdev.musicplayer.lite.model.ArtistItem;
import io.github.drawerdev.musicplayer.lite.model.PlaylistItem;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import io.github.drawerdev.musicplayer.lite.ui.widget.PanoramaPager;
import java.util.ArrayList;
import java.util.List;

/**
 * Panorama Home screen coordinating 6 or 7 horizontal Metro pages with 0.4x header parallax.
 */
public final class HomeView extends FrameLayout {

    public interface Callbacks {
        void onOpenPlayer();
        void onOpenDeskClock();
        void onOpenAlbum(AlbumItem album);
        void onOpenArtist(ArtistItem artist);
        void onOpenPlaylist(PlaylistItem playlist);
        void onOpenEqualizer();
        void onOpenLicenses();
        void onOpenAbout();
        void onRequestStoragePermission();
    }

    private final AppState appState;
    private final Callbacks callbacks;
    private final PanoramaPager pager;

    private AppsPageView appsPage;
    private StartPageView startPage;
    private TracksPageView tracksPage;
    private ArtistsPageView artistsPage;
    private AlbumsPageView albumsPage;
    private PlaylistsPageView playlistsPage;
    private SettingsPageView settingsPage;

    private final List<String> pageTags = new ArrayList<String>();
    private final List<MetroTileView.ParallaxHeader> pageTitles = new ArrayList<MetroTileView.ParallaxHeader>();
    private boolean builtWithAppsPage = false;

    public HomeView(Context context, AppState appState, Callbacks callbacks) {
        super(context);
        this.appState = appState;
        this.callbacks = callbacks;

        pager = new PanoramaPager(context);
        pager.setOnPageScrollListener(new PanoramaPager.OnPageScrollListener() {
            @Override
            public void onPageScroll(int scrollX, int pageStep) {
                for (int i = 0; i < pageTitles.size(); i++) {
                    MetroTileView.ParallaxHeader hdr = pageTitles.get(i);
                    if (hdr == null) continue;
                    int dx = scrollX - pager.getPageSnapX(i);
                    hdr.setParallaxOffsetX(dx * 0.4f);
                }
            }

            @Override
            public void onPageSelected(int index) {
            }
        });
        addView(pager, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        buildPages("start");
    }

    public void buildPages(String preserveTag) {
        Context ctx = getContext();
        pageTags.clear();
        pageTitles.clear();
        List<View> views = new ArrayList<View>();

        builtWithAppsPage = appState.musicHomeEnabled;
        if (builtWithAppsPage) {
            appsPage = new AppsPageView(ctx, appState);
            views.add(appsPage);
            pageTags.add("apps");
            pageTitles.add(appsPage.getTitleView());
        } else {
            appsPage = null;
        }

        startPage = new StartPageView(ctx, appState, new StartPageView.Callbacks() {
            @Override
            public void onNavigatePage(String pageTag) {
                navigateToPage(pageTag);
            }

            @Override
            public void onOpenPlayer() {
                if (callbacks != null) callbacks.onOpenPlayer();
            }

            @Override
            public void onOpenDeskClock() {
                if (callbacks != null) callbacks.onOpenDeskClock();
            }

            @Override
            public void onOpenAlbum(AlbumItem album) {
                if (callbacks != null) callbacks.onOpenAlbum(album);
            }

            @Override
            public void onOpenArtist(ArtistItem artist) {
                if (callbacks != null) callbacks.onOpenArtist(artist);
            }

            @Override
            public void onOpenPlaylist(PlaylistItem playlist) {
                if (callbacks != null) callbacks.onOpenPlaylist(playlist);
            }

            @Override
            public void onRequestStoragePermission() {
                if (callbacks != null) callbacks.onRequestStoragePermission();
            }
        });
        views.add(startPage);
        pageTags.add("start");
        pageTitles.add(startPage.getHeaderView());

        tracksPage = new TracksPageView(ctx, appState);
        views.add(tracksPage);
        pageTags.add("tracks");
        pageTitles.add(tracksPage.getTitleView());

        artistsPage = new ArtistsPageView(ctx, appState, new ArtistsPageView.Callbacks() {
            @Override
            public void onOpenArtist(ArtistItem artist) {
                if (callbacks != null) callbacks.onOpenArtist(artist);
            }
        });
        views.add(artistsPage);
        pageTags.add("artists");
        pageTitles.add(artistsPage.getTitleView());

        albumsPage = new AlbumsPageView(ctx, appState, new AlbumsPageView.Callbacks() {
            @Override
            public void onOpenAlbum(AlbumItem album) {
                if (callbacks != null) callbacks.onOpenAlbum(album);
            }
        });
        views.add(albumsPage);
        pageTags.add("albums");
        pageTitles.add(albumsPage.getTitleView());

        playlistsPage = new PlaylistsPageView(ctx, appState, new PlaylistsPageView.Callbacks() {
            @Override
            public void onOpenPlaylist(PlaylistItem playlist) {
                if (callbacks != null) callbacks.onOpenPlaylist(playlist);
            }
        });
        views.add(playlistsPage);
        pageTags.add("playlists");
        pageTitles.add(playlistsPage.getTitleView());

        settingsPage = new SettingsPageView(ctx, appState, new SettingsPageView.Callbacks() {
            @Override
            public void onOpenEqualizer() {
                if (callbacks != null) callbacks.onOpenEqualizer();
            }

            @Override
            public void onOpenLicenses() {
                if (callbacks != null) callbacks.onOpenLicenses();
            }

            @Override
            public void onOpenAbout() {
                if (callbacks != null) callbacks.onOpenAbout();
            }
        });
        views.add(settingsPage);
        pageTags.add("controls");
        pageTitles.add(settingsPage.getTitleView());

        int targetIdx = pageTags.indexOf(preserveTag);
        if (targetIdx < 0) {
            targetIdx = pageTags.indexOf("start");
            if (targetIdx < 0) targetIdx = 0;
        }
        pager.setPages(views, targetIdx);
    }

    public String getCurrentPageTag() {
        int idx = pager.getCurrentPage();
        if (idx >= 0 && idx < pageTags.size()) {
            return pageTags.get(idx);
        }
        return "start";
    }

    public boolean isOnStartPage() {
        return "start".equals(getCurrentPageTag());
    }

    public void navigateToPage(String tag) {
        int idx = pageTags.indexOf(tag);
        if (idx >= 0) {
            pager.snapToPage(idx, true);
        }
    }

    public void refreshLibrary() {
        if (startPage != null) startPage.rebuild();
        if (tracksPage != null) tracksPage.rebuild();
        if (artistsPage != null) artistsPage.rebuild();
        if (albumsPage != null) albumsPage.rebuild();
        if (playlistsPage != null) playlistsPage.rebuild();
        if (settingsPage != null) settingsPage.rebuild();
    }

    public void refreshSettings() {
        if (builtWithAppsPage != appState.musicHomeEnabled) {
            buildPages(getCurrentPageTag());
            return;
        }
        if (startPage != null) startPage.rebuild();
        if (tracksPage != null) tracksPage.rebuild();
        if (artistsPage != null) artistsPage.rebuild();
        if (albumsPage != null) albumsPage.rebuild();
        if (playlistsPage != null) playlistsPage.rebuild();
        if (settingsPage != null) settingsPage.rebuild();
        if (appsPage != null) appsPage.rebuild();
    }

    public void refreshPlayback() {
        if (startPage != null) startPage.refreshPlayback();
        if (tracksPage != null) tracksPage.refreshPlayingHighlight();
    }

    public void refreshApps() {
        if (appsPage != null) appsPage.rebuild();
    }

    public void refreshClockAndStatus() {
        if (startPage != null) startPage.updateClockAndStatus();
        if (settingsPage != null) settingsPage.rebuild();
    }
}
