package io.github.drawerdev.musicplayer.lite;

import android.annotation.TargetApi;
import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import io.github.drawerdev.musicplayer.lite.compat.Api21Insets;
import io.github.drawerdev.musicplayer.lite.device.MusicHome;
import io.github.drawerdev.musicplayer.lite.model.AlbumItem;
import io.github.drawerdev.musicplayer.lite.model.ArtistItem;
import io.github.drawerdev.musicplayer.lite.model.PlaylistItem;
import io.github.drawerdev.musicplayer.lite.model.Song;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.screen.DeskClockScreenView;
import io.github.drawerdev.musicplayer.lite.ui.screen.DetailScreenView;
import io.github.drawerdev.musicplayer.lite.ui.screen.AboutScreenView;
import io.github.drawerdev.musicplayer.lite.ui.screen.EqualizerScreenView;
import io.github.drawerdev.musicplayer.lite.ui.screen.HomeView;
import io.github.drawerdev.musicplayer.lite.ui.screen.LicensesScreenView;
import io.github.drawerdev.musicplayer.lite.ui.screen.PlayerScreenView;
import io.github.drawerdev.musicplayer.lite.ui.widget.GlowBackgroundView;
import io.github.drawerdev.musicplayer.lite.ui.widget.MiniPlayerBar;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Single pure-Java Activity hosting the Panorama home, sub-screen stack, persistent mini-player,
 * strict power-saving timers, and API 7-27 isolated window/permission helpers.
 */
public final class MainActivity extends Activity implements
        AppState.LibraryListener,
        AppState.SettingsListener,
        AppState.PlaybackListener,
        AppState.AppsListener,
        AppState.StatusListener {

    private static final int REQ_STORAGE_PERMISSION = 1001;
    private static final int FLAG_SHOW_WHEN_LOCKED_COMPAT = 0x00080000;

    private AppState appState;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private FrameLayout rootLayout;
    private GlowBackgroundView glowBg;
    private FrameLayout screenHost;
    private MiniPlayerBar miniPlayerBar;
    private View backArmedBorder;

    private HomeView homeView;
    private final List<View> screenStack = new ArrayList<View>();

    private boolean isStarted = false;
    private long lastStoppedAt = 0L;
    private boolean needsBitmapReload = false;
    private boolean isResumed = false;
    private boolean receiversRegistered = false;
    private boolean screenOffRegistered = false;
    private boolean mediaRegistered = false;
    private boolean packagesRegistered = false;
    private boolean progressTimerRunning = false;
    private boolean backArmed = false;
    private long lastPlayerOpenUptimeMs = 0L;
    private int insetLeft = 0;
    private int insetRight = 0;
    private int insetBottom = 0;

    private final Runnable clearBackArmedRunnable = new Runnable() {
        @Override
        public void run() {
            backArmed = false;
            if (backArmedBorder != null) {
                backArmedBorder.setVisibility(View.GONE);
            }
        }
    };

    private final Runnable progressTimerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!shouldRunProgressTimer()) {
                progressTimerRunning = false;
                return;
            }
            View top = topScreen();
            if (top instanceof PlayerScreenView) {
                ((PlayerScreenView) top).updateProgress();
            } else if (miniPlayerBar.getVisibility() == View.VISIBLE) {
                miniPlayerBar.updateProgress();
            }
            handler.postDelayed(this, 1000L);
        }
    };

    private final BroadcastReceiver screenOffReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) return;
            stopProgressTimer();
            boolean recentlyVisible = isStarted || (SystemClock.elapsedRealtime() - lastStoppedAt < 3000L);
            if (recentlyVisible && appState != null && appState.lockScreenPlayer && appState.getCurrentSong() != null) {
                showPlayerScreen();
            }
        }
    };

    // Coalesce bursts (MOUNTED + SCANNER_FINISHED, several volumes) into one refresh.
    private final Runnable mediaRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            if (appState != null && appState.hasStoragePermission) {
                appState.refreshMediaLibrary();
            }
        }
    };

    private final BroadcastReceiver mediaReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (appState == null) return;
            String action = intent != null ? intent.getAction() : null;
            boolean lostAction = Intent.ACTION_MEDIA_UNMOUNTED.equals(action)
                    || Intent.ACTION_MEDIA_SHARED.equals(action)
                    || Intent.ACTION_MEDIA_EJECT.equals(action)
                    || Intent.ACTION_MEDIA_REMOVED.equals(action)
                    || Intent.ACTION_MEDIA_BAD_REMOVAL.equals(action);
            // EJECT arrives while the state is still "mounted", hence the path check.
            if (lostAction && (isPrimaryVolume(intent) || !AppState.isPrimaryStorageReadable())) {
                handler.removeCallbacks(mediaRefreshRunnable);
                appState.onPrimaryStorageLost();
                return;
            }
            if (!appState.hasStoragePermission) return;
            handler.removeCallbacks(mediaRefreshRunnable);
            handler.postDelayed(mediaRefreshRunnable, 1500L);
        }
    };

    private static boolean isPrimaryVolume(Intent intent) {
        if (intent == null || intent.getData() == null) return false;
        String path = intent.getData().getPath();
        if (path == null) return false;
        try {
            String primary = Environment.getExternalStorageDirectory().getPath();
            if (path.equals(primary)) return true;
            return new File(path).getCanonicalPath().equals(new File(primary).getCanonicalPath());
        } catch (Throwable t) {
            return false;
        }
    }

    private final Runnable appsReloadRunnable = new Runnable() {
        @Override
        public void run() {
            if (appState != null && appState.musicHomeEnabled) {
                appState.loadInstalledAppsAsync();
            }
        }
    };

    private final BroadcastReceiver packagesReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (appState == null || !appState.musicHomeEnabled) return;
            handler.removeCallbacks(appsReloadRunnable);
            handler.postDelayed(appsReloadRunnable, 1000L);
        }
    };

    private final BroadcastReceiver statusReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || appState == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_BATTERY_CHANGED.equals(action)) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                int pct = (level >= 0 && scale > 0) ? Math.round((level * 100f) / scale) : -1;
                int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                        || status == BatteryManager.BATTERY_STATUS_FULL;
                appState.updateBattery(pct, charging);
                return;
            }
            if (Intent.ACTION_TIME_TICK.equals(action)
                    || Intent.ACTION_TIME_CHANGED.equals(action)
                    || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
                updateTimeOnScreens();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        super.onCreate(savedInstanceState);

        if (savedInstanceState == null
                && getIntent() != null
                && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER)
                && MusicHome.isDefaultHome(this)) {
            Intent homeIntent = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(homeIntent);
            finish();
            return;
        }

        setupEdgeToEdgeWindow();

        appState = new AppState(this);
        appState.addLibraryListener(this);
        appState.addSettingsListener(this);
        appState.addPlaybackListener(this);
        appState.addAppsListener(this);
        appState.addStatusListener(this);

        buildRootViews();
        setContentView(rootLayout);

        try {
            registerReceiver(screenOffReceiver, new IntentFilter(Intent.ACTION_SCREEN_OFF));
            screenOffRegistered = true;
        } catch (Throwable ignored) {
        }

        // As the home app we start before storage is mounted; reload the library once it is.
        try {
            IntentFilter mediaFilter = new IntentFilter();
            mediaFilter.addAction(Intent.ACTION_MEDIA_MOUNTED);
            mediaFilter.addAction(Intent.ACTION_MEDIA_SCANNER_FINISHED);
            mediaFilter.addAction(Intent.ACTION_MEDIA_UNMOUNTED);
            mediaFilter.addAction(Intent.ACTION_MEDIA_SHARED);
            mediaFilter.addAction(Intent.ACTION_MEDIA_EJECT);
            mediaFilter.addAction(Intent.ACTION_MEDIA_REMOVED);
            mediaFilter.addAction(Intent.ACTION_MEDIA_BAD_REMOVAL);
            mediaFilter.addDataScheme("file");
            registerReceiver(mediaReceiver, mediaFilter);
            mediaRegistered = true;
        } catch (Throwable ignored) {
        }

        // Keep the app list (Music Home mode) in step with installs and removals.
        try {
            IntentFilter pkgFilter = new IntentFilter();
            pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
            pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
            pkgFilter.addAction(Intent.ACTION_PACKAGE_CHANGED);
            pkgFilter.addDataScheme("package");
            registerReceiver(packagesReceiver, pkgFilter);
            packagesRegistered = true;
            if (Build.VERSION.SDK_INT >= 8) {
                // Apps on the SD card: ACTION_EXTERNAL_APPLICATIONS_* (API 8) as literals.
                IntentFilter extFilter = new IntentFilter();
                extFilter.addAction("android.intent.action.EXTERNAL_APPLICATIONS_AVAILABLE");
                extFilter.addAction("android.intent.action.EXTERNAL_APPLICATIONS_UNAVAILABLE");
                registerReceiver(packagesReceiver, extFilter);
            }
        } catch (Throwable ignored) {
        }

        appState.bindPlaybackService();
        if (appState.musicHomeEnabled) {
            appState.loadInstalledAppsAsync();
        }
        checkPermissionAndScan();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.hasCategory(Intent.CATEGORY_HOME)) {
            while (screenStack.size() > 1) {
                popScreen();
            }
            if (homeView != null) {
                homeView.navigateToPage("start");
            }
        }
    }

    private void buildRootViews() {
        rootLayout = new FrameLayout(this);

        glowBg = new GlowBackgroundView(this);
        glowBg.setAccentColor(appState.accentColor);
        rootLayout.addView(glowBg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        screenHost = new FrameLayout(this);
        rootLayout.addView(screenHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        miniPlayerBar = createMiniPlayerBar();
        rootLayout.addView(miniPlayerBar, createMiniPlayerLayoutParams());

        // 3dp accent frame overlay displayed for 2s when pressing Back on Start page
        backArmedBorder = new View(this);
        updateBackBorderColor();
        backArmedBorder.setVisibility(View.GONE);
        rootLayout.addView(backArmedBorder, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        homeView = createHomeView();
        screenStack.clear();
        screenStack.add(homeView);
        screenHost.addView(homeView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (Build.VERSION.SDK_INT >= 21) {
            Api21Insets.apply(rootLayout, new Api21Insets.Listener() {
                @Override
                public void onInsets(int left, int right, int bottom) {
                    insetLeft = left;
                    insetRight = right;
                    insetBottom = bottom;
                    applyScreenInsets();
                    miniPlayerBar.setInsets(left, right, bottom);
                }
            });
        }

        syncUiChrome();
    }

    private MiniPlayerBar createMiniPlayerBar() {
        MiniPlayerBar bar = new MiniPlayerBar(this, appState, new MiniPlayerBar.Callbacks() {
            @Override
            public void onOpenPlayer() {
                openPlayerScreen();
            }
        });
        bar.setInsets(insetLeft, insetRight, insetBottom);
        return bar;
    }

    private FrameLayout.LayoutParams createMiniPlayerLayoutParams() {
        FrameLayout.LayoutParams miniLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        miniLp.gravity = Gravity.BOTTOM;
        return miniLp;
    }

    private HomeView createHomeView() {
        return new HomeView(this, appState, new HomeView.Callbacks() {
            @Override
            public void onOpenPlayer() {
                openPlayerScreen();
            }

            @Override
            public void onOpenDeskClock() {
                openDeskClockScreen();
            }

            @Override
            public void onOpenAlbum(AlbumItem album) {
                pushDetailAlbum(album);
            }

            @Override
            public void onOpenArtist(ArtistItem artist) {
                pushDetailArtist(artist);
            }

            @Override
            public void onOpenPlaylist(PlaylistItem playlist) {
                pushDetailPlaylist(playlist);
            }

            @Override
            public void onOpenEqualizer() {
                openEqualizerScreen();
            }

            @Override
            public void onOpenLicenses() {
                openLicensesScreen();
            }

            @Override
            public void onOpenAbout() {
                openAboutScreen();
            }

            @Override
            public void onRequestStoragePermission() {
                requestStoragePermission();
            }
        });
    }

    private void updateBackBorderColor() {
        if (backArmedBorder == null) return;
        GradientDrawable border = new GradientDrawable();
        border.setColor(Color.TRANSPARENT);
        border.setStroke(Math.max(2, appState.theme.dp(3f)), appState.accentColor);
        backArmedBorder.setBackgroundDrawable(border);
    }

    private View topScreen() {
        if (screenStack.isEmpty()) return null;
        return screenStack.get(screenStack.size() - 1);
    }

    private void pushScreen(View view) {
        clearBackArmed();
        View prev = topScreen();
        if (prev instanceof DeskClockScreenView) {
            ((DeskClockScreenView) prev).setScreenActive(false);
        }
        if (prev != null) {
            prev.setVisibility(View.GONE);
        }
        screenStack.add(view);
        screenHost.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (view instanceof DeskClockScreenView && isResumed) {
            ((DeskClockScreenView) view).setScreenActive(true);
        }
        syncUiChrome();
        syncProgressTimer();
    }

    private void popScreen() {
        if (screenStack.size() <= 1) return;
        View removed = screenStack.remove(screenStack.size() - 1);
        if (removed instanceof DeskClockScreenView) {
            ((DeskClockScreenView) removed).setScreenActive(false);
        } else if (removed instanceof PlayerScreenView) {
            lastPlayerOpenUptimeMs = 0L;
        }
        screenHost.removeView(removed);
        View top = topScreen();
        if (top != null) {
            top.setVisibility(View.VISIBLE);
            if (top instanceof DeskClockScreenView && isResumed) {
                ((DeskClockScreenView) top).setScreenActive(true);
            } else if (top instanceof DetailScreenView) {
                ((DetailScreenView) top).rebuild();
            }
        }
        syncUiChrome();
        syncProgressTimer();
    }

    /** The desk clock reaches the screen edges and places its content inside the insets itself. */
    private void applyScreenInsets() {
        View top = topScreen();
        if (top instanceof DeskClockScreenView) {
            screenHost.setPadding(0, 0, 0, 0);
            ((DeskClockScreenView) top).setInsets(insetLeft, insetRight, insetBottom);
        } else {
            screenHost.setPadding(insetLeft, 0, insetRight, insetBottom);
        }
    }

    private View screenBelowTop() {
        return screenStack.size() >= 2 ? screenStack.get(screenStack.size() - 2) : null;
    }

    /** Goes back if the player is right below, so that player and clock never pile up. */
    private void showPlayerScreen() {
        if (screenBelowTop() instanceof PlayerScreenView
                && topScreen() instanceof DeskClockScreenView) {
            popScreen();
        } else {
            openPlayerScreen();
        }
    }

    private void openPlayerScreen() {
        if (topScreen() instanceof PlayerScreenView) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastPlayerOpenUptimeMs < 350L) return;
        lastPlayerOpenUptimeMs = now;
        PlayerScreenView pv = new PlayerScreenView(this, appState, new PlayerScreenView.Callbacks() {
            @Override
            public void onBack() {
                popScreen();
            }

            @Override
            public void onOpenEqualizer() {
                openEqualizerScreen();
            }

            @Override
            public void onOpenDeskClock() {
                openDeskClockScreen();
            }
        });
        pushScreen(pv);
    }

    private void openDeskClockScreen() {
        if (topScreen() instanceof DeskClockScreenView) return;
        if (screenBelowTop() instanceof DeskClockScreenView) {
            popScreen();
            return;
        }
        DeskClockScreenView dv = new DeskClockScreenView(this, appState,
                new DeskClockScreenView.Callbacks() {
            @Override
            public void onBack() {
                popScreen();
            }

            @Override
            public void onOpenPlayer() {
                showPlayerScreen();
            }
        });
        pushScreen(dv);
    }

    private void openEqualizerScreen() {
        if (Build.VERSION.SDK_INT < 9) return;
        if (topScreen() instanceof EqualizerScreenView) return;
        EqualizerScreenView ev = new EqualizerScreenView(this, appState, new Runnable() {
            @Override
            public void run() {
                popScreen();
            }
        });
        pushScreen(ev);
    }

    private void openAboutScreen() {
        if (topScreen() instanceof AboutScreenView) return;
        AboutScreenView av = new AboutScreenView(this, appState, new Runnable() {
            @Override
            public void run() {
                popScreen();
            }
        }, new Runnable() {
            @Override
            public void run() {
                openLicensesScreen();
            }
        });
        pushScreen(av);
    }

    private void openLicensesScreen() {
        if (topScreen() instanceof LicensesScreenView) return;
        LicensesScreenView lv = new LicensesScreenView(this, appState, new Runnable() {
            @Override
            public void run() {
                popScreen();
            }
        });
        pushScreen(lv);
    }

    private void pushDetailAlbum(AlbumItem album) {
        DetailScreenView dv = DetailScreenView.forAlbum(this, appState, album, new DetailScreenView.Callbacks() {
            @Override
            public void onBack() {
                popScreen();
            }

            @Override
            public void onOpenAlbum(AlbumItem a) {
                pushDetailAlbum(a);
            }
        });
        pushScreen(dv);
    }

    private void pushDetailArtist(ArtistItem artist) {
        DetailScreenView dv = DetailScreenView.forArtist(this, appState, artist, new DetailScreenView.Callbacks() {
            @Override
            public void onBack() {
                popScreen();
            }

            @Override
            public void onOpenAlbum(AlbumItem a) {
                pushDetailAlbum(a);
            }
        });
        pushScreen(dv);
    }

    private void pushDetailPlaylist(PlaylistItem playlist) {
        DetailScreenView dv = DetailScreenView.forPlaylist(this, appState, playlist, new DetailScreenView.Callbacks() {
            @Override
            public void onBack() {
                popScreen();
            }

            @Override
            public void onOpenAlbum(AlbumItem a) {
                pushDetailAlbum(a);
            }
        });
        pushScreen(dv);
    }

    private void syncUiChrome() {
        View top = topScreen();
        applyScreenInsets();
        boolean showMini = (top instanceof HomeView || top instanceof DetailScreenView);
        if (showMini) {
            miniPlayerBar.update();
        } else {
            miniPlayerBar.setVisibility(View.GONE);
        }

        // Background glow & optional album art
        Song cur = appState.getCurrentSong();
        Uri artUri = cur != null ? cur.artworkUri : null;
        // Art from the library only while no song is selected: a song without art gets none.
        List<Uri> fallbackArts = appState.backgroundArtEnabled && cur == null
                ? collectLibraryArtworkUris()
                : null;
        glowBg.setAccentColor(appState.accentColor);
        boolean art = appState.backgroundArtEnabled && !(top instanceof DeskClockScreenView);
        glowBg.setBackgroundArt(art, appState.backgroundArtBlurEnabled, artUri, fallbackArts,
                appState.imageLoader);

        // Lock screen player flag & keep-screen-on flag
        Window w = getWindow();
        if (w != null) {
            boolean keepOn = appState.keepScreenOn
                    && (top instanceof PlayerScreenView || top instanceof DeskClockScreenView);
            if (keepOn) {
                w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            } else {
                w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }

            boolean showOnLock = appState.lockScreenPlayer && (top instanceof PlayerScreenView);
            if (Build.VERSION.SDK_INT >= 27) {
                Api27LockScreenHelper.setShowWhenLocked(this, showOnLock);
            } else {
                if (showOnLock) {
                    w.addFlags(FLAG_SHOW_WHEN_LOCKED_COMPAT);
                } else {
                    w.clearFlags(FLAG_SHOW_WHEN_LOCKED_COMPAT);
                }
            }
        }
        syncProgressTimer();
    }

    private List<Uri> collectLibraryArtworkUris() {
        Set<Uri> seen = new LinkedHashSet<Uri>();
        List<AlbumItem> albums = appState.albums;
        if (albums != null) {
            for (int i = 0; i < albums.size() && seen.size() < 16; i++) {
                AlbumItem alb = albums.get(i);
                if (alb != null && alb.artworkUri != null) {
                    seen.add(alb.artworkUri);
                }
            }
        }
        List<Song> songs = appState.allSongs;
        if (songs != null && seen.size() < 16) {
            for (int i = 0; i < songs.size() && seen.size() < 16; i++) {
                Song song = songs.get(i);
                if (song != null && song.artworkUri != null) {
                    seen.add(song.artworkUri);
                }
            }
        }
        return seen.isEmpty() ? null : new ArrayList<Uri>(seen);
    }

    @Override
    public void onBackPressed() {
        if (screenStack.size() > 1) {
            popScreen();
            return;
        }
        if (homeView != null && !homeView.isOnStartPage()) {
            homeView.navigateToPage("start");
            return;
        }
        if (appState.musicHomeEnabled) {
            // Launcher home does not exit on Back press
            return;
        }
        if (backArmed) {
            clearBackArmed();
            finish();
        } else {
            backArmed = true;
            updateBackBorderColor();
            backArmedBorder.setVisibility(View.VISIBLE);
            handler.removeCallbacks(clearBackArmedRunnable);
            handler.postDelayed(clearBackArmedRunnable, 2000L);
        }
    }

    private void clearBackArmed() {
        backArmed = false;
        handler.removeCallbacks(clearBackArmedRunnable);
        if (backArmedBorder != null) {
            backArmedBorder.setVisibility(View.GONE);
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        String pageTag = homeView != null ? homeView.getCurrentPageTag() : "start";
        appState.updateConfiguration(this);
        if (homeView != null) {
            homeView.buildPages(pageTag);
        }
        if (miniPlayerBar != null) {
            int idx = rootLayout.indexOfChild(miniPlayerBar);
            rootLayout.removeView(miniPlayerBar);
            miniPlayerBar = createMiniPlayerBar();
            if (idx >= 0) {
                rootLayout.addView(miniPlayerBar, idx, createMiniPlayerLayoutParams());
            } else {
                rootLayout.addView(miniPlayerBar, createMiniPlayerLayoutParams());
            }
            syncUiChrome();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        isStarted = true;
        if (needsBitmapReload && appState != null) {
            needsBitmapReload = false;
            if (homeView != null) {
                homeView.refreshLibrary();
                homeView.refreshPlayback();
            }
            View top = topScreen();
            if (top instanceof DetailScreenView) {
                ((DetailScreenView) top).rebuild();
            } else if (top instanceof PlayerScreenView) {
                ((PlayerScreenView) top).refresh();
            } else if (top instanceof DeskClockScreenView) {
                ((DeskClockScreenView) top).refresh();
            }
            syncUiChrome();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        isResumed = true;
        registerStatusReceivers();
        appState.startDeviceStatusWatchers();
        appState.verifyQuietModeIntegrity();
        if (homeView != null) homeView.refreshSettings();
        View top = topScreen();
        if (top instanceof DeskClockScreenView) {
            ((DeskClockScreenView) top).setScreenActive(true);
        }
        syncUiChrome();
        syncProgressTimer();
    }

    @Override
    protected void onPause() {
        isResumed = false;
        stopProgressTimer();
        clearBackArmed();
        View top = topScreen();
        if (top instanceof DeskClockScreenView) {
            ((DeskClockScreenView) top).setScreenActive(false);
        }
        appState.stopDeviceStatusWatchers();
        unregisterStatusReceivers();
        super.onPause();
    }

    @Override
    protected void onStop() {
        isStarted = false;
        lastStoppedAt = SystemClock.elapsedRealtime();
        if (appState != null && appState.imageLoader != null) {
            appState.imageLoader.clear();
            needsBitmapReload = true;
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        stopProgressTimer();
        if (screenOffRegistered) {
            try {
                unregisterReceiver(screenOffReceiver);
            } catch (Throwable ignored) {
            }
            screenOffRegistered = false;
        }
        handler.removeCallbacks(mediaRefreshRunnable);
        handler.removeCallbacks(appsReloadRunnable);
        if (packagesRegistered) {
            try {
                unregisterReceiver(packagesReceiver);
            } catch (Throwable ignored) {
            }
            packagesRegistered = false;
        }
        if (mediaRegistered) {
            try {
                unregisterReceiver(mediaReceiver);
            } catch (Throwable ignored) {
            }
            mediaRegistered = false;
        }
        if (appState != null) {
            appState.removeLibraryListener(this);
            appState.removeSettingsListener(this);
            appState.removePlaybackListener(this);
            appState.removeAppsListener(this);
            appState.removeStatusListener(this);
            appState.destroy();
        }
        super.onDestroy();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (appState != null && appState.imageLoader != null) {
            appState.imageLoader.clear();
        }
    }

    private void registerStatusReceivers() {
        if (receiversRegistered) return;
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_BATTERY_CHANGED);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        try {
            registerReceiver(statusReceiver, f);
            receiversRegistered = true;
        } catch (Throwable ignored) {
        }
    }

    private void unregisterStatusReceivers() {
        if (!receiversRegistered) return;
        try {
            unregisterReceiver(statusReceiver);
        } catch (Throwable ignored) {
        }
        receiversRegistered = false;
    }

    private boolean shouldRunProgressTimer() {
        return isResumed && appState.isPlaying()
                && (topScreen() instanceof PlayerScreenView
                || (miniPlayerBar != null && miniPlayerBar.getVisibility() == View.VISIBLE));
    }

    private void syncProgressTimer() {
        if (shouldRunProgressTimer()) {
            if (!progressTimerRunning) {
                progressTimerRunning = true;
                handler.postDelayed(progressTimerRunnable, 1000L);
            }
        } else {
            stopProgressTimer();
        }
    }

    private void stopProgressTimer() {
        progressTimerRunning = false;
        handler.removeCallbacks(progressTimerRunnable);
    }

    private void updateTimeOnScreens() {
        if (homeView != null) homeView.refreshClockAndStatus();
        View top = topScreen();
        if (top instanceof DeskClockScreenView) {
            ((DeskClockScreenView) top).updateDateBattery();
        }
    }

    // --- Listeners from AppState ---

    @Override
    public void onLibraryChanged() {
        if (homeView != null) homeView.refreshLibrary();
        View top = topScreen();
        if (top instanceof DetailScreenView) {
            ((DetailScreenView) top).rebuild();
        }
        syncUiChrome();
    }

    @Override
    public void onSettingsChanged() {
        updateBackBorderColor();
        if (homeView != null) homeView.refreshSettings();
        View top = topScreen();
        if (top instanceof PlayerScreenView) {
            ((PlayerScreenView) top).refresh();
        } else if (top instanceof DeskClockScreenView) {
            ((DeskClockScreenView) top).refresh();
        } else if (top instanceof EqualizerScreenView) {
            ((EqualizerScreenView) top).refresh();
        }
        syncUiChrome();
    }

    @Override
    public void onPlaybackChanged() {
        if (homeView != null) homeView.refreshPlayback();
        View top = topScreen();
        if (top instanceof PlayerScreenView) {
            ((PlayerScreenView) top).refresh();
        } else if (top instanceof DeskClockScreenView) {
            ((DeskClockScreenView) top).refresh();
        } else if (top instanceof DetailScreenView) {
            ((DetailScreenView) top).refreshPlayingHighlight();
        }
        syncUiChrome();
        syncProgressTimer();
    }

    @Override
    public void onAppsChanged() {
        if (homeView != null) homeView.refreshApps();
    }

    @Override
    public void onDeviceStatusChanged() {
        updateTimeOnScreens();
    }

    // --- Permissions (API 23+ isolated) ---

    private void checkPermissionAndScan() {
        if (Build.VERSION.SDK_INT >= 23) {
            boolean granted = Api23PermissionHelper.hasReadStorage(this);
            appState.hasStoragePermission = granted;
            if (granted) {
                appState.refreshMediaLibrary();
            } else {
                appState.rebuildDerivedLibrary();
                requestStoragePermission();
            }
        } else {
            appState.hasStoragePermission = true;
            appState.refreshMediaLibrary();
        }
    }

    private void requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= 23) {
            Api23PermissionHelper.requestReadStorage(this, REQ_STORAGE_PERMISSION);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_STORAGE_PERMISSION) {
            boolean granted = grantResults != null
                    && grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            appState.hasStoragePermission = granted;
            if (granted) {
                appState.refreshMediaLibrary();
            } else {
                appState.rebuildDerivedLibrary();
            }
        }
    }

    // --- Isolated API Level Helpers (prevent VerifyError on Dalvik API 7) ---

    private void setupEdgeToEdgeWindow() {
        if (Build.VERSION.SDK_INT >= 21) {
            Api21WindowHelper.apply(getWindow());
        } else if (Build.VERSION.SDK_INT >= 19) {
            Api19WindowHelper.apply(getWindow());
        }
    }

    private static final class Api19WindowHelper {
        static void apply(Window w) {
            if (w != null) {
                w.addFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
            }
        }
    }

    @TargetApi(21)
    private static final class Api21WindowHelper {
        static void apply(Window w) {
            if (w != null) {
                w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
                w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                w.setStatusBarColor(Color.TRANSPARENT);
                w.setNavigationBarColor(Color.TRANSPARENT);
                w.getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
            }
        }
    }

    @TargetApi(23)
    private static final class Api23PermissionHelper {
        static boolean hasReadStorage(Context ctx) {
            return ctx.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                    == PackageManager.PERMISSION_GRANTED;
        }

        static void requestReadStorage(Activity act, int reqCode) {
            act.requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, reqCode);
        }
    }

    @TargetApi(27)
    private static final class Api27LockScreenHelper {
        static void setShowWhenLocked(Activity act, boolean show) {
            act.setShowWhenLocked(show);
        }
    }
}
