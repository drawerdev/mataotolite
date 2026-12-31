package io.github.drawerdev.musicplayer.lite.ui;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Process;
import android.widget.Toast;

import io.github.drawerdev.musicplayer.lite.data.DemoLibrary;
import io.github.drawerdev.musicplayer.lite.data.MediaScanner;
import io.github.drawerdev.musicplayer.lite.data.SettingsStore;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.device.MusicHome;
import io.github.drawerdev.musicplayer.lite.device.QuietMode;
import io.github.drawerdev.musicplayer.lite.model.AlbumItem;
import io.github.drawerdev.musicplayer.lite.model.AppEntry;
import io.github.drawerdev.musicplayer.lite.model.ArtistItem;
import io.github.drawerdev.musicplayer.lite.model.PlaylistItem;
import io.github.drawerdev.musicplayer.lite.model.Song;
import io.github.drawerdev.musicplayer.lite.model.UserPlaylist;
import io.github.drawerdev.musicplayer.lite.player.AudioOutputs;
import io.github.drawerdev.musicplayer.lite.player.EqualizerHelper;
import io.github.drawerdev.musicplayer.lite.player.PlaybackService;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/**
 * UI coordinator binding PlaybackService, SettingsStore, media library, playlists, pins, and apps.
 */
public final class AppState implements PlaybackService.Listener {

    public interface LibraryListener {
        void onLibraryChanged();
    }

    public interface SettingsListener {
        void onSettingsChanged();
    }

    public interface PlaybackListener {
        void onPlaybackChanged();
    }

    public interface AppsListener {
        void onAppsChanged();
    }

    public interface StatusListener {
        void onDeviceStatusChanged();
    }

    private final Context appContext;
    public final SettingsStore settings;
    public Theme theme;
    public final ImageLoader imageLoader;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService bgExecutor = Executors.newSingleThreadExecutor();

    private final List<LibraryListener> libraryListeners = new ArrayList<LibraryListener>();
    private final List<SettingsListener> settingsListeners = new ArrayList<SettingsListener>();
    private final List<PlaybackListener> playbackListeners = new ArrayList<PlaybackListener>();
    private final List<AppsListener> appsListeners = new ArrayList<AppsListener>();
    private final List<StatusListener> statusListeners = new ArrayList<StatusListener>();

    private PlaybackService service;
    private boolean serviceBound = false;
    private List<Song> pendingPlayQueue;
    private int pendingPlayIndex = 0;
    private boolean pendingPlayShuffle = false;

    public Strings strings;
    public String languageCode = "";
    public int accentColor;
    public int accentTextColor;
    public int onAccentColor;
    public boolean hideShortAudio = true;
    public Set<String> selectedScanFolders;
    public String sortCriteria = "TITLE";
    public boolean sortAscending = true;
    public String searchQuery = "";

    public boolean backgroundArtEnabled = false;
    public boolean backgroundArtBlurEnabled = false;
    public boolean discRotationEnabled = false;
    public int miniPlayerDiscSize = Theme.MINI_DISC_DEFAULT_STEP;
    public int albumGridColumns;
    public int artistGridColumns;
    public boolean showDeviceInfo = false;
    public boolean secretColorsUnlocked = false;
    public boolean demoModeEnabled = false;

    public boolean musicHomeEnabled = false;
    public boolean lockScreenPlayer = false;
    public boolean keepScreenOn = false;
    public boolean quietModeEnabled = false;
    public boolean headphonesOnly = false;
    public boolean resumeEnabled = true;

    public boolean eqEnabled = false;
    public int eqPreset = 0;
    public String eqCustomJson = "";
    public EqualizerHelper.Metadata eqMetadata;

    public boolean hasStoragePermission = true;
    public boolean isScanning = false;
    public boolean isLoadingApps = false;
    private boolean appsReloadPending = false;
    public boolean storageUnavailable = false;

    public List<Song> rawDeviceSongs = Collections.emptyList();
    public List<Song> allSongs = Collections.emptyList();
    public List<Song> filteredSongs = Collections.emptyList();
    public List<AlbumItem> albums = Collections.emptyList();
    public List<AlbumItem> recentlyAddedAlbums = Collections.emptyList();
    public List<ArtistItem> artists = Collections.emptyList();
    public List<String> availableFolders = Collections.emptyList();
    public List<UserPlaylist> userPlaylists = Collections.emptyList();
    public List<PlaylistItem> m3uPlaylists = Collections.emptyList();
    public List<PlaylistItem> allPlaylists = Collections.emptyList();
    public List<String> pinnedItems = Collections.emptyList();
    public Set<String> hiddenApps = Collections.emptySet();
    public List<AppEntry> installedApps = Collections.emptyList();

    public int batteryLevel = -1;
    public boolean isCharging = false;
    public Set<AudioOutputs.Kind> outputKinds = Collections.emptySet();
    public Integer sampleRateHz = null;

    private Runnable stopAudioOutputWatch;

    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            PlaybackService.LocalBinder lb = (PlaybackService.LocalBinder) binder;
            service = lb.getService();
            service.addListener(AppState.this);
            service.reloadSettingsFromStore();
            if (pendingPlayQueue != null) {
                List<Song> q = pendingPlayQueue;
                int idx = pendingPlayIndex;
                boolean shuf = pendingPlayShuffle;
                pendingPlayQueue = null;
                if (shuf) {
                    service.shuffleAndPlay(q);
                } else {
                    service.setQueueAndPlay(q, idx);
                }
            }
            notifyPlaybackListeners();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            if (service != null) {
                service.removeListener(AppState.this);
            }
            service = null;
            notifyPlaybackListeners();
        }
    };

    public AppState(Context context) {
        this.appContext = context.getApplicationContext();
        this.settings = new SettingsStore(appContext);
        this.theme = new Theme(appContext);
        this.imageLoader = new ImageLoader(appContext);
        loadSettingsSnapshot();
    }

    public void updateConfiguration(Context context) {
        this.theme = new Theme(context);
        applyAccent(this.accentColor);
        this.theme.applyMiniPlayerDiscSize(this.miniPlayerDiscSize);
    }

    private void applyAccent(int color) {
        theme.setAccent(color);
        accentColor = color;
        accentTextColor = theme.accentTextColor;
        onAccentColor = theme.onAccentColor;
    }

    public void loadSettingsSnapshot() {
        this.languageCode = settings.getLanguage();
        this.strings = Strings.forCode(languageCode);
        applyAccent(Theme.parseColorSafe(settings.getAccentColorHex(), Theme.DEFAULT_ACCENT));
        this.hideShortAudio = settings.getHideShortAudio();
        this.selectedScanFolders = settings.getSelectedScanFolders();
        this.sortCriteria = settings.getSongsSortCriteria();
        this.sortAscending = settings.getSongsSortAscending();
        this.backgroundArtEnabled = settings.getBackgroundArtEnabled();
        this.backgroundArtBlurEnabled = settings.getBackgroundArtBlurEnabled();
        this.discRotationEnabled = settings.getDiscRotationEnabled();
        this.miniPlayerDiscSize = Math.max(0, Math.min(2, settings.getMiniPlayerDiscSize()));
        this.theme.applyMiniPlayerDiscSize(this.miniPlayerDiscSize);
        this.albumGridColumns = clampGrid(settings.getAlbumGridColumns(theme.defaultAlbumCols()), 2, 4);
        this.artistGridColumns = clampGrid(settings.getArtistGridColumns(theme.defaultArtistCols()), 2, 4);
        this.showDeviceInfo = settings.getShowDeviceInfo();
        this.secretColorsUnlocked = settings.getSecretColorsUnlocked();
        this.demoModeEnabled = settings.getDemoModeEnabled();
        this.musicHomeEnabled = MusicHome.isEnabled(appContext);
        this.lockScreenPlayer = settings.getLockScreenPlayer();
        this.keepScreenOn = settings.getKeepScreenOn();
        this.quietModeEnabled = settings.getQuietModeEnabled();
        this.headphonesOnly = settings.getHeadphonesOnly();
        this.resumeEnabled = settings.getResumeEnabled();
        this.eqEnabled = settings.isEqEnabled();
        this.eqPreset = settings.getEqPreset();
        this.eqCustomJson = settings.getEqCustomBandLevels();
        this.userPlaylists = new ArrayList<UserPlaylist>(settings.getUserPlaylists());
        this.pinnedItems = new ArrayList<String>(settings.getPinnedItems());
        this.hiddenApps = new LinkedHashSet<String>(settings.getHiddenApps());

        if (Build.VERSION.SDK_INT >= 9 && eqMetadata == null) {
            try {
                eqMetadata = EqualizerHelper.loadMetadata();
            } catch (Throwable ignored) {
            }
        }
    }

    private static int clampGrid(int v, int min, int max) {
        if (v < min) return min;
        if (v > max) return max;
        return v;
    }

    public void bindPlaybackService() {
        if (!serviceBound) {
            Intent intent = new Intent(appContext, PlaybackService.class);
            serviceBound = appContext.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE);
        }
    }

    public void unbindPlaybackService() {
        if (service != null) {
            service.removeListener(this);
        }
        if (serviceBound) {
            try {
                appContext.unbindService(serviceConnection);
            } catch (Throwable ignored) {
            }
            serviceBound = false;
        }
        service = null;
    }

    public void startDeviceStatusWatchers() {
        if (stopAudioOutputWatch == null) {
            refreshAudioOutputInfo();
            stopAudioOutputWatch = AudioOutputs.watch(appContext, new Runnable() {
                @Override
                public void run() {
                    refreshAudioOutputInfo();
                }
            });
        }
    }

    public void stopDeviceStatusWatchers() {
        if (stopAudioOutputWatch != null) {
            stopAudioOutputWatch.run();
            stopAudioOutputWatch = null;
        }
    }

    public void refreshAudioOutputInfo() {
        outputKinds = AudioOutputs.currentKinds(appContext);
        sampleRateHz = AudioOutputs.outputSampleRate(appContext);
        notifyStatusListeners();
    }

    public void updateBattery(int level, boolean charging) {
        if (this.batteryLevel != level || this.isCharging != charging) {
            this.batteryLevel = level;
            this.isCharging = charging;
            notifyStatusListeners();
        }
    }

    public void verifyQuietModeIntegrity() {
        if (quietModeEnabled && QuietMode.isExternallyUnmuted(appContext)) {
            quietModeEnabled = false;
            settings.saveQuietMode(false, "");
            notifySettingsListeners();
        }
    }

    public boolean isShowingDemoLibrary() {
        return demoModeEnabled && rawDeviceSongs.isEmpty();
    }

    public static boolean isPrimaryStorageReadable() {
        try {
            String st = Environment.getExternalStorageState();
            return Environment.MEDIA_MOUNTED.equals(st)
                    || Environment.MEDIA_MOUNTED_READ_ONLY.equals(st);
        } catch (Throwable t) {
            return true;
        }
    }

    /** Idempotent: the card is shared over USB or removed. Nothing is saved; queue and playlists stay. */
    public void onPrimaryStorageLost() {
        storageUnavailable = true;
        isScanning = false;
        if (service != null) service.releaseForStorageLoss();
        rawDeviceSongs = Collections.emptyList();
        m3uPlaylists = Collections.emptyList();
        rebuildDerivedLibrary();
    }

    public void refreshMediaLibrary() {
        if (!hasStoragePermission) {
            rawDeviceSongs = Collections.emptyList();
            rebuildDerivedLibrary();
            return;
        }
        if (!isPrimaryStorageReadable()) {
            onPrimaryStorageLost();
            return;
        }
        storageUnavailable = false;
        isScanning = true;
        notifyLibraryListeners();

        final Set<String> foldersCopy = selectedScanFolders != null ? new LinkedHashSet<String>(selectedScanFolders) : null;
        final long minDuration = hideShortAudio ? MediaScanner.MIN_DURATION_MS : 0L;

        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                } catch (Throwable ignored) {
                }
                final List<Song> scanned = MediaScanner.getAudioFiles(appContext, foldersCopy, minDuration);
                final List<String> folders = MediaScanner.getAvailableAudioFolders(appContext);
                final List<Song> baseForM3u = scanned;
                final List<PlaylistItem> m3us = MediaScanner.getM3uPlaylists(appContext, baseForM3u);

                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (storageUnavailable) {
                            isScanning = false;
                            rebuildDerivedLibrary();
                            return;
                        }
                        rawDeviceSongs = scanned;
                        availableFolders = folders;
                        m3uPlaylists = m3us;
                        isScanning = false;
                        if (!rawDeviceSongs.isEmpty() && demoModeEnabled) {
                            demoModeEnabled = false;
                            settings.saveDemoModeEnabled(false);
                        }
                        rebuildDerivedLibrary();
                    }
                });
            }
        });
    }

    public void loadInstalledAppsAsync() {
        if (isLoadingApps) {
            appsReloadPending = true;
            return;
        }
        isLoadingApps = true;
        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                } catch (Throwable ignored) {
                }
                PackageManager pm = appContext.getPackageManager();
                Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
                mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);
                String selfPkg = appContext.getPackageName();
                final List<AppEntry> entries = new ArrayList<AppEntry>();
                if (resolved != null) {
                    for (int i = 0; i < resolved.size(); i++) {
                        ResolveInfo ri = resolved.get(i);
                        if (ri.activityInfo == null) continue;
                        String pkg = ri.activityInfo.packageName;
                        String cls = ri.activityInfo.name;
                        if (selfPkg.equals(pkg)) continue;
                        CharSequence labelCs = ri.loadLabel(pm);
                        String label = labelCs != null ? labelCs.toString() : pkg;
                        Drawable icon = null;
                        try {
                            icon = ri.loadIcon(pm);
                        } catch (Throwable ignored) {
                        }
                        entries.add(new AppEntry(label, pkg, cls, icon));
                    }
                }
                final Collator collator = Collator.getInstance(Locale.getDefault());
                Collections.sort(entries, new Comparator<AppEntry>() {
                    @Override
                    public int compare(AppEntry a, AppEntry b) {
                        return collator.compare(a.label, b.label);
                    }
                });
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        installedApps = entries;
                        isLoadingApps = false;
                        notifyAppsListeners();
                        if (appsReloadPending) {
                            appsReloadPending = false;
                            loadInstalledAppsAsync();
                        }
                    }
                });
            }
        });
    }

    public List<AppEntry> getVisibleApps() {
        List<AppEntry> out = new ArrayList<AppEntry>(installedApps.size());
        for (int i = 0; i < installedApps.size(); i++) {
            AppEntry e = installedApps.get(i);
            if (!hiddenApps.contains(e.getKey())) {
                out.add(e);
            }
        }
        return out;
    }

    public List<AppEntry> getHiddenAppEntries() {
        List<AppEntry> out = new ArrayList<AppEntry>();
        for (int i = 0; i < installedApps.size(); i++) {
            AppEntry e = installedApps.get(i);
            if (hiddenApps.contains(e.getKey())) {
                out.add(e);
            }
        }
        return out;
    }

    public void rebuildDerivedLibrary() {
        List<Song> activeSource = isShowingDemoLibrary() ? DemoLibrary.getItems() : rawDeviceSongs;
        allSongs = new ArrayList<Song>(activeSource);

        applySortAndSearch();
        rebuildAlbumsAndArtists(activeSource);
        rebuildPlaylists(activeSource);
        notifyLibraryListeners();
    }

    private void applySortAndSearch() {
        List<Song> list = new ArrayList<Song>(allSongs.size());
        String q = searchQuery != null ? searchQuery.trim().toLowerCase(Locale.US) : "";
        for (int i = 0; i < allSongs.size(); i++) {
            Song s = allSongs.get(i);
            if (q.length() == 0
                    || s.title.toLowerCase(Locale.US).contains(q)
                    || s.artist.toLowerCase(Locale.US).contains(q)
                    || s.album.toLowerCase(Locale.US).contains(q)) {
                list.add(s);
            }
        }
        final Collator collator = Collator.getInstance(Locale.getDefault());
        final boolean byDate = "DATE_ADDED".equals(sortCriteria);
        final boolean asc = sortAscending;
        Collections.sort(list, new Comparator<Song>() {
            @Override
            public int compare(Song a, Song b) {
                int cmp;
                if (byDate) {
                    cmp = (a.dateAdded < b.dateAdded) ? -1 : ((a.dateAdded > b.dateAdded) ? 1 : 0);
                    if (cmp == 0) cmp = collator.compare(a.title, b.title);
                } else {
                    cmp = collator.compare(a.title, b.title);
                }
                return asc ? cmp : -cmp;
            }
        });
        filteredSongs = list;
    }

    private void rebuildAlbumsAndArtists(List<Song> source) {
        Map<String, List<Song>> byAlbum = new LinkedHashMap<String, List<Song>>();
        Map<String, List<Song>> byArtist = new LinkedHashMap<String, List<Song>>();

        for (int i = 0; i < source.size(); i++) {
            Song s = source.get(i);
            // Album title only, like Mataoto: an album whose tracks have different artists stays one album.
            String albumKey = s.album;
            List<Song> aList = byAlbum.get(albumKey);
            if (aList == null) {
                aList = new ArrayList<Song>();
                byAlbum.put(albumKey, aList);
            }
            aList.add(s);

            List<Song> arList = byArtist.get(s.artist);
            if (arList == null) {
                arList = new ArrayList<Song>();
                byArtist.put(s.artist, arList);
            }
            arList.add(s);
        }

        final Comparator<Song> trackOrder = new Comparator<Song>() {
            @Override
            public int compare(Song a, Song b) {
                if (a.trackNumber != b.trackNumber) {
                    return a.trackNumber < b.trackNumber ? -1 : 1;
                }
                return a.title.compareToIgnoreCase(b.title);
            }
        };

        List<AlbumItem> albumList = new ArrayList<AlbumItem>(byAlbum.size());
        for (List<Song> group : byAlbum.values()) {
            Collections.sort(group, trackOrder);
            Song first = group.get(0);
            long maxDate = 0L;
            android.net.Uri art = null;
            Map<String, Integer> artistCounts = new HashMap<String, Integer>();
            String albumArtist = first.artist;
            int albumArtistCount = 0;
            for (int i = 0; i < group.size(); i++) {
                Song g = group.get(i);
                if (g.dateAdded > maxDate) maxDate = g.dateAdded;
                if (art == null && g.artworkUri != null) art = g.artworkUri;
                Integer c = artistCounts.get(g.artist);
                int n = (c != null ? c : 0) + 1;
                artistCounts.put(g.artist, n);
                // The most common track artist names the album; a tie keeps the earlier track's artist.
                if (n > albumArtistCount) {
                    albumArtist = g.artist;
                    albumArtistCount = n;
                }
            }
            albumList.add(new AlbumItem(first.album, albumArtist, art, group, maxDate));
        }

        final Collator collator = Collator.getInstance(Locale.getDefault());
        Collections.sort(albumList, new Comparator<AlbumItem>() {
            @Override
            public int compare(AlbumItem a, AlbumItem b) {
                return collator.compare(a.title, b.title);
            }
        });
        albums = albumList;

        List<AlbumItem> recent = new ArrayList<AlbumItem>(albumList);
        Collections.sort(recent, new Comparator<AlbumItem>() {
            @Override
            public int compare(AlbumItem a, AlbumItem b) {
                if (a.latestDateAdded != b.latestDateAdded) {
                    return b.latestDateAdded < a.latestDateAdded ? -1 : 1;
                }
                return collator.compare(a.title, b.title);
            }
        });
        if (recent.size() > 6) {
            recent = new ArrayList<AlbumItem>(recent.subList(0, 6));
        }
        recentlyAddedAlbums = recent;

        List<ArtistItem> artistList = new ArrayList<ArtistItem>(byArtist.size());
        for (Map.Entry<String, List<Song>> entry : byArtist.entrySet()) {
            List<Song> songs = entry.getValue();
            Collections.sort(songs, new Comparator<Song>() {
                @Override
                public int compare(Song a, Song b) {
                    int ac = a.album.compareToIgnoreCase(b.album);
                    if (ac != 0) return ac;
                    return trackOrder.compare(a, b);
                }
            });
            Set<String> albumNames = new LinkedHashSet<String>();
            android.net.Uri repArt = null;
            for (int i = 0; i < songs.size(); i++) {
                Song g = songs.get(i);
                albumNames.add(g.album);
                if (repArt == null && g.artworkUri != null) repArt = g.artworkUri;
            }
            artistList.add(new ArtistItem(entry.getKey(), songs.size(), albumNames.size(), repArt, songs));
        }
        Collections.sort(artistList, new Comparator<ArtistItem>() {
            @Override
            public int compare(ArtistItem a, ArtistItem b) {
                return collator.compare(a.name, b.name);
            }
        });
        artists = artistList;
    }

    private void rebuildPlaylists(List<Song> source) {
        Map<String, Song> byKey = new HashMap<String, Song>(source.size() * 2);
        Map<String, Song> byMediaId = new HashMap<String, Song>(source.size() * 2);
        for (int i = 0; i < source.size(); i++) {
            Song s = source.get(i);
            String key = s.playlistKey();
            if (key.length() > 0 && !byKey.containsKey(key)) {
                byKey.put(key, s);
            }
            byMediaId.put(s.mediaId, s);
        }

        List<PlaylistItem> combined = new ArrayList<PlaylistItem>();
        for (int i = 0; i < userPlaylists.size(); i++) {
            UserPlaylist up = userPlaylists.get(i);
            List<Song> resolved = new ArrayList<Song>(up.songKeys.size());
            for (int j = 0; j < up.songKeys.size(); j++) {
                String k = up.songKeys.get(j);
                Song s = byKey.get(k);
                if (s == null) s = byMediaId.get(k);
                if (s != null) resolved.add(s);
            }
            combined.add(new PlaylistItem("user:" + up.id, up.name, resolved, true));
        }
        if (!isShowingDemoLibrary()) {
            combined.addAll(m3uPlaylists);
        }
        allPlaylists = combined;
    }

    // --- Sort & Search ---

    public void setSearchQuery(String query) {
        this.searchQuery = query != null ? query : "";
        applySortAndSearch();
        notifyLibraryListeners();
    }

    public void setSortCriteria(String criteria) {
        this.sortCriteria = criteria;
        settings.saveSongsSortCriteria(criteria);
        applySortAndSearch();
        notifyLibraryListeners();
    }

    public void setSortAscending(boolean asc) {
        this.sortAscending = asc;
        settings.saveSongsSortAscending(asc);
        applySortAndSearch();
        notifyLibraryListeners();
    }

    // --- Playlists CRUD ---

    public PlaylistItem createUserPlaylist(String name, Song initialSong) {
        String trimmed = name != null ? name.trim() : "";
        if (trimmed.length() == 0) return null;
        List<String> keys = new ArrayList<String>();
        if (initialSong != null && !initialSong.isDemo) {
            keys.add(initialSong.playlistKey());
        }
        UserPlaylist up = new UserPlaylist(UUID.randomUUID().toString(), trimmed, keys);
        userPlaylists.add(up);
        settings.saveUserPlaylists(userPlaylists);
        rebuildPlaylists(isShowingDemoLibrary() ? DemoLibrary.getItems() : rawDeviceSongs);
        notifyLibraryListeners();
        for (int i = 0; i < allPlaylists.size(); i++) {
            PlaylistItem pi = allPlaylists.get(i);
            if (pi.id.equals("user:" + up.id)) return pi;
        }
        return null;
    }

    /** Returns 1 if added, 0 if duplicate, -1 if not found/demo. */
    public int addSongToPlaylist(String playlistItemId, Song song) {
        if (song == null || song.isDemo) return -1;
        String rawId = stripUserPrefix(playlistItemId);
        if (rawId == null) return -1;
        String key = song.playlistKey();
        for (int i = 0; i < userPlaylists.size(); i++) {
            UserPlaylist up = userPlaylists.get(i);
            if (up.id.equals(rawId)) {
                if (up.songKeys.contains(key) || up.songKeys.contains(song.mediaId)) {
                    return 0;
                }
                List<String> nextKeys = new ArrayList<String>(up.songKeys);
                nextKeys.add(key);
                userPlaylists.set(i, new UserPlaylist(up.id, up.name, nextKeys));
                settings.saveUserPlaylists(userPlaylists);
                rebuildPlaylists(rawDeviceSongs);
                notifyLibraryListeners();
                return 1;
            }
        }
        return -1;
    }

    public void renameUserPlaylist(String playlistItemId, String newName) {
        String trimmed = newName != null ? newName.trim() : "";
        String rawId = stripUserPrefix(playlistItemId);
        if (rawId == null || trimmed.length() == 0) return;
        for (int i = 0; i < userPlaylists.size(); i++) {
            UserPlaylist up = userPlaylists.get(i);
            if (up.id.equals(rawId)) {
                userPlaylists.set(i, new UserPlaylist(up.id, trimmed, up.songKeys));
                settings.saveUserPlaylists(userPlaylists);
                rebuildPlaylists(isShowingDemoLibrary() ? DemoLibrary.getItems() : rawDeviceSongs);
                notifyLibraryListeners();
                return;
            }
        }
    }

    public void deleteUserPlaylist(String playlistItemId) {
        String rawId = stripUserPrefix(playlistItemId);
        if (rawId == null) return;
        for (int i = 0; i < userPlaylists.size(); i++) {
            if (userPlaylists.get(i).id.equals(rawId)) {
                userPlaylists.remove(i);
                settings.saveUserPlaylists(userPlaylists);
                pinnedItems.remove("playlist:" + playlistItemId);
                settings.savePinnedItems(pinnedItems);
                rebuildPlaylists(isShowingDemoLibrary() ? DemoLibrary.getItems() : rawDeviceSongs);
                notifyLibraryListeners();
                return;
            }
        }
    }

    public void removeSongFromUserPlaylist(String playlistItemId, int songIndex) {
        String rawId = stripUserPrefix(playlistItemId);
        if (rawId == null) return;
        PlaylistItem resolved = findPlaylistById(playlistItemId);
        if (resolved == null || songIndex < 0 || songIndex >= resolved.songs.size()) return;
        Song target = resolved.songs.get(songIndex);
        for (int i = 0; i < userPlaylists.size(); i++) {
            UserPlaylist up = userPlaylists.get(i);
            if (up.id.equals(rawId)) {
                List<String> next = new ArrayList<String>(up.songKeys);
                if (!next.remove(target.playlistKey())) {
                    next.remove(target.mediaId);
                }
                userPlaylists.set(i, new UserPlaylist(up.id, up.name, next));
                settings.saveUserPlaylists(userPlaylists);
                rebuildPlaylists(rawDeviceSongs);
                notifyLibraryListeners();
                return;
            }
        }
    }

    public void moveSongInUserPlaylist(String playlistItemId, int index, int delta) {
        String rawId = stripUserPrefix(playlistItemId);
        if (rawId == null) return;
        int to = index + delta;
        for (int i = 0; i < userPlaylists.size(); i++) {
            UserPlaylist up = userPlaylists.get(i);
            if (up.id.equals(rawId)) {
                if (index < 0 || index >= up.songKeys.size() || to < 0 || to >= up.songKeys.size()) return;
                List<String> next = new ArrayList<String>(up.songKeys);
                Collections.swap(next, index, to);
                userPlaylists.set(i, new UserPlaylist(up.id, up.name, next));
                settings.saveUserPlaylists(userPlaylists);
                rebuildPlaylists(rawDeviceSongs);
                notifyLibraryListeners();
                return;
            }
        }
    }

    private static String stripUserPrefix(String id) {
        if (id != null && id.startsWith("user:")) {
            return id.substring(5);
        }
        return null;
    }

    public PlaylistItem findPlaylistById(String id) {
        for (int i = 0; i < allPlaylists.size(); i++) {
            if (allPlaylists.get(i).id.equals(id)) return allPlaylists.get(i);
        }
        return null;
    }

    public AlbumItem findAlbum(String title, String artist) {
        for (int i = 0; i < albums.size(); i++) {
            AlbumItem a = albums.get(i);
            if (a.title.equals(title) && a.artist.equals(artist)) return a;
        }
        // Albums are grouped by title alone, so a pin saved when the album was split by artist
        // may name another artist. The title still finds it.
        for (int i = 0; i < albums.size(); i++) {
            AlbumItem a = albums.get(i);
            if (a.title.equals(title)) return a;
        }
        return null;
    }

    public ArtistItem findArtist(String name) {
        for (int i = 0; i < artists.size(); i++) {
            ArtistItem a = artists.get(i);
            if (a.name.equals(name)) return a;
        }
        return null;
    }

    // --- Pins & Apps ---

    public static String pinKeyForAlbum(AlbumItem album) {
        return "album:" + album.title + "|" + album.artist;
    }

    public static String pinKeyForArtist(ArtistItem artist) {
        return "artist:" + artist.name;
    }

    public static String pinKeyForPlaylist(PlaylistItem playlist) {
        return "playlist:" + playlist.id;
    }

    public boolean isPinned(String key) {
        return pinnedItems.contains(key);
    }

    public void togglePin(String key) {
        boolean wasPinned = pinnedItems.contains(key);
        if (wasPinned) {
            pinnedItems.remove(key);
        } else {
            pinnedItems.add(key);
        }
        settings.savePinnedItems(pinnedItems);
        Toast.makeText(appContext, wasPinned ? strings.unpinnedFromStart : strings.pinnedToStart, Toast.LENGTH_SHORT).show();
        notifyLibraryListeners();
    }

    public void movePin(String key, int delta) {
        int idx = pinnedItems.indexOf(key);
        int to = idx + delta;
        if (idx < 0 || to < 0 || to >= pinnedItems.size()) return;
        Collections.swap(pinnedItems, idx, to);
        settings.savePinnedItems(pinnedItems);
        notifyLibraryListeners();
    }

    public void hideApp(String key) {
        hiddenApps.add(key);
        settings.saveHiddenApps(hiddenApps);
        Toast.makeText(appContext, strings.appHidden, Toast.LENGTH_SHORT).show();
        notifyAppsListeners();
    }

    public void unhideApp(String key) {
        hiddenApps.remove(key);
        settings.saveHiddenApps(hiddenApps);
        Toast.makeText(appContext, strings.appRestored, Toast.LENGTH_SHORT).show();
        notifyAppsListeners();
    }

    // --- Playback Controls ---

    public Song getCurrentSong() {
        return service != null ? service.getCurrentSong() : null;
    }

    public boolean isPlaying() {
        return service != null && service.isPlaying();
    }

    public int getRepeatMode() {
        return service != null ? service.getRepeatMode() : PlaybackService.REPEAT_OFF;
    }

    public boolean isShuffleEnabled() {
        return service != null && service.isShuffleEnabled();
    }

    public long getCurrentPositionMs() {
        return service != null ? service.getCurrentPositionMs() : 0L;
    }

    public long getDurationMs() {
        return service != null ? service.getDurationMs() : 0L;
    }

    public long getSleepEndAt() {
        return service != null ? service.getSleepEndAt() : 0L;
    }

    public boolean isSleepAtEndOfTrack() {
        return service != null && service.isSleepAtEndOfTrack();
    }

    public void playSongs(List<Song> songs, int index) {
        if (songs == null || songs.isEmpty()) return;
        Song target = (index >= 0 && index < songs.size()) ? songs.get(index) : songs.get(0);
        if (target.isDemo) {
            Toast.makeText(appContext, strings.demoTrackNotPlayable, Toast.LENGTH_SHORT).show();
            return;
        }
        startPlaybackService();
        if (service != null) {
            service.setQueueAndPlay(songs, index);
        } else {
            pendingPlayQueue = new ArrayList<Song>(songs);
            pendingPlayIndex = index;
            pendingPlayShuffle = false;
        }
    }

    public void shuffleSongs(List<Song> songs) {
        if (songs == null || songs.isEmpty()) return;
        if (songs.get(0).isDemo) {
            Toast.makeText(appContext, strings.demoTrackNotPlayable, Toast.LENGTH_SHORT).show();
            return;
        }
        startPlaybackService();
        if (service != null) {
            service.shuffleAndPlay(songs);
        } else {
            pendingPlayQueue = new ArrayList<Song>(songs);
            pendingPlayIndex = 0;
            pendingPlayShuffle = true;
        }
    }

    public void shuffleAll() {
        shuffleSongs(allSongs);
    }

    private void startPlaybackService() {
        Intent intent = new Intent(appContext, PlaybackService.class);
        try {
            appContext.startService(intent);
        } catch (Throwable ignored) {
        }
        bindPlaybackService();
    }

    public void togglePlayPause() {
        if (service == null) return;
        if (service.isPlaying()) {
            service.pause();
        } else {
            service.play();
        }
    }

    public void skipToNext() {
        if (service != null) service.skipToNext();
    }

    public void skipToPrevious() {
        if (service != null) service.skipToPrevious();
    }

    public void seekTo(long posMs) {
        if (service != null) service.seekTo(posMs);
    }

    public void toggleRepeatMode() {
        if (service != null) service.toggleRepeatMode();
    }

    public void toggleShuffle() {
        if (service != null) service.toggleShuffle();
    }

    public void setSleepMinutes(int minutes) {
        if (service != null) {
            service.setSleepTimerMinutes(minutes);
        } else {
            long endAt = minutes > 0 ? System.currentTimeMillis() + minutes * 60000L : 0L;
            settings.saveSleepTimer(endAt, false);
        }
        notifyPlaybackListeners();
    }

    public void setSleepEndOfTrack() {
        if (service != null) {
            service.setSleepTimerEndOfTrack();
        } else {
            settings.saveSleepTimer(0L, true);
        }
        notifyPlaybackListeners();
    }

    // --- Settings Mutators ---

    public void setAccentColor(int color) {
        applyAccent(color);
        settings.saveAccentColorHex(Theme.toHexColor(color));
        notifySettingsListeners();
    }

    public void setLanguage(String code) {
        this.languageCode = code;
        this.strings = Strings.forCode(code);
        settings.saveLanguage(code);
        if (service != null) service.reloadSettingsFromStore();
        notifySettingsListeners();
        notifyLibraryListeners();
    }

    public void setHideShortAudio(boolean hide) {
        this.hideShortAudio = hide;
        settings.saveHideShortAudio(hide);
        notifySettingsListeners();
        refreshMediaLibrary();
    }

    public void toggleScanFolder(String folderPath) {
        Set<String> next;
        if (selectedScanFolders == null) {
            next = new LinkedHashSet<String>(availableFolders);
            next.remove(folderPath);
        } else {
            next = new LinkedHashSet<String>(selectedScanFolders);
            if (next.contains(folderPath)) {
                next.remove(folderPath);
            } else {
                next.add(folderPath);
            }
            if (next.containsAll(availableFolders) && !availableFolders.isEmpty()) {
                next = null;
            }
        }
        selectedScanFolders = next;
        settings.saveSelectedScanFolders(next);
        notifySettingsListeners();
        refreshMediaLibrary();
    }

    public void setBackgroundArtEnabled(boolean enabled) {
        this.backgroundArtEnabled = enabled;
        settings.saveBackgroundArtEnabled(enabled);
        notifySettingsListeners();
    }

    public void setBackgroundArtBlurEnabled(boolean enabled) {
        this.backgroundArtBlurEnabled = enabled;
        settings.saveBackgroundArtBlurEnabled(enabled);
        notifySettingsListeners();
    }

    public void setDiscRotationEnabled(boolean enabled) {
        this.discRotationEnabled = enabled;
        settings.saveDiscRotationEnabled(enabled);
        notifySettingsListeners();
    }

    public void setMiniPlayerDiscSize(int step) {
        this.miniPlayerDiscSize = Math.max(0, Math.min(2, step));
        settings.saveMiniPlayerDiscSize(this.miniPlayerDiscSize);
        theme.applyMiniPlayerDiscSize(this.miniPlayerDiscSize);
        notifySettingsListeners();
    }

    public void setAlbumGridColumns(int cols) {
        this.albumGridColumns = clampGrid(cols, 2, 4);
        settings.saveAlbumGridColumns(this.albumGridColumns);
        notifySettingsListeners();
    }

    public void setArtistGridColumns(int cols) {
        this.artistGridColumns = clampGrid(cols, 2, 4);
        settings.saveArtistGridColumns(this.artistGridColumns);
        notifySettingsListeners();
    }

    public void setShowDeviceInfo(boolean show) {
        this.showDeviceInfo = show;
        settings.saveShowDeviceInfo(show);
        notifySettingsListeners();
    }

    public void unlockSecretColors() {
        if (!this.secretColorsUnlocked) {
            this.secretColorsUnlocked = true;
            settings.saveSecretColorsUnlocked(true);
            Toast.makeText(appContext, strings.secretColorsUnlocked, Toast.LENGTH_SHORT).show();
            notifySettingsListeners();
        } else {
            Toast.makeText(appContext, strings.secretColorsAlready, Toast.LENGTH_SHORT).show();
        }
    }

    public void setDemoModeEnabled(boolean enabled) {
        this.demoModeEnabled = enabled;
        settings.saveDemoModeEnabled(enabled);
        rebuildDerivedLibrary();
        notifySettingsListeners();
    }

    public void setMusicHomeEnabled(boolean enabled) {
        this.musicHomeEnabled = enabled;
        MusicHome.setEnabled(appContext, enabled);
        if (enabled) {
            loadInstalledAppsAsync();
        }
        notifySettingsListeners();
    }

    public void setLockScreenPlayer(boolean enabled) {
        this.lockScreenPlayer = enabled;
        settings.saveLockScreenPlayer(enabled);
        notifySettingsListeners();
    }

    public void setKeepScreenOn(boolean enabled) {
        this.keepScreenOn = enabled;
        settings.saveKeepScreenOn(enabled);
        notifySettingsListeners();
    }

    public boolean toggleQuietMode() {
        if (quietModeEnabled) {
            QuietMode.restore(appContext, settings.getQuietModeSavedVolumes());
            quietModeEnabled = false;
            settings.saveQuietMode(false, "");
            notifySettingsListeners();
            return true;
        }
        if (!QuietMode.hasAccess(appContext)) {
            return false;
        }
        String saved = QuietMode.mute(appContext);
        quietModeEnabled = true;
        settings.saveQuietMode(true, saved);
        notifySettingsListeners();
        return true;
    }

    public void setHeadphonesOnly(boolean enabled) {
        this.headphonesOnly = enabled;
        settings.saveHeadphonesOnly(enabled);
        if (service != null) service.reloadSettingsFromStore();
        notifySettingsListeners();
    }

    public void setResumeEnabled(boolean enabled) {
        this.resumeEnabled = enabled;
        settings.saveResumeEnabled(enabled);
        notifySettingsListeners();
    }

    public void setEqEnabled(boolean enabled) {
        this.eqEnabled = enabled;
        settings.saveEqEnabled(enabled);
        if (service != null) service.reloadSettingsFromStore();
        notifySettingsListeners();
    }

    public void setEqPreset(int preset) {
        this.eqPreset = preset;
        settings.saveEqPreset(preset);
        if (service != null) service.reloadSettingsFromStore();
        notifySettingsListeners();
    }

    public Map<Integer, Integer> getEqCustomLevelsMap() {
        Map<Integer, Integer> map = new HashMap<Integer, Integer>();
        if (eqCustomJson == null || eqCustomJson.length() == 0) return map;
        try {
            JSONObject obj = new JSONObject(eqCustomJson);
            java.util.Iterator<String> it = obj.keys();
            while (it.hasNext()) {
                String k = it.next();
                map.put(Integer.parseInt(k), obj.getInt(k));
            }
        } catch (Throwable ignored) {
        }
        return map;
    }

    public void setEqBandLevel(int band, int levelMb) {
        Map<Integer, Integer> map = getEqCustomLevelsMap();
        map.put(band, levelMb);
        saveEqMap(map);
        this.eqPreset = -1;
        settings.saveEqPreset(-1);
        if (service != null) service.reloadSettingsFromStore();
        notifySettingsListeners();
    }

    public void resetEqCustomLevels() {
        this.eqCustomJson = "";
        settings.saveEqCustomBandLevels("");
        this.eqPreset = 0;
        settings.saveEqPreset(0);
        if (service != null) service.reloadSettingsFromStore();
        notifySettingsListeners();
    }

    private void saveEqMap(Map<Integer, Integer> map) {
        try {
            JSONObject obj = new JSONObject();
            for (Map.Entry<Integer, Integer> e : map.entrySet()) {
                obj.put(String.valueOf(e.getKey()), e.getValue());
            }
            this.eqCustomJson = obj.toString();
            settings.saveEqCustomBandLevels(this.eqCustomJson);
        } catch (Throwable ignored) {
        }
    }

    // --- Listeners ---

    @Override
    public void onPlaybackChanged() {
        notifyPlaybackListeners();
    }

    public void addLibraryListener(LibraryListener l) {
        if (l != null && !libraryListeners.contains(l)) libraryListeners.add(l);
    }

    public void removeLibraryListener(LibraryListener l) {
        libraryListeners.remove(l);
    }

    public void addSettingsListener(SettingsListener l) {
        if (l != null && !settingsListeners.contains(l)) settingsListeners.add(l);
    }

    public void removeSettingsListener(SettingsListener l) {
        settingsListeners.remove(l);
    }

    public void addPlaybackListener(PlaybackListener l) {
        if (l != null && !playbackListeners.contains(l)) playbackListeners.add(l);
    }

    public void removePlaybackListener(PlaybackListener l) {
        playbackListeners.remove(l);
    }

    public void addAppsListener(AppsListener l) {
        if (l != null && !appsListeners.contains(l)) appsListeners.add(l);
    }

    public void removeAppsListener(AppsListener l) {
        appsListeners.remove(l);
    }

    public void addStatusListener(StatusListener l) {
        if (l != null && !statusListeners.contains(l)) statusListeners.add(l);
    }

    public void removeStatusListener(StatusListener l) {
        statusListeners.remove(l);
    }

    private void notifyLibraryListeners() {
        List<LibraryListener> snap = new ArrayList<LibraryListener>(libraryListeners);
        for (int i = 0; i < snap.size(); i++) snap.get(i).onLibraryChanged();
    }

    private void notifySettingsListeners() {
        List<SettingsListener> snap = new ArrayList<SettingsListener>(settingsListeners);
        for (int i = 0; i < snap.size(); i++) snap.get(i).onSettingsChanged();
    }

    private void notifyPlaybackListeners() {
        List<PlaybackListener> snap = new ArrayList<PlaybackListener>(playbackListeners);
        for (int i = 0; i < snap.size(); i++) snap.get(i).onPlaybackChanged();
    }

    private void notifyAppsListeners() {
        List<AppsListener> snap = new ArrayList<AppsListener>(appsListeners);
        for (int i = 0; i < snap.size(); i++) snap.get(i).onAppsChanged();
    }

    private void notifyStatusListeners() {
        List<StatusListener> snap = new ArrayList<StatusListener>(statusListeners);
        for (int i = 0; i < snap.size(); i++) snap.get(i).onDeviceStatusChanged();
    }

    public void destroy() {
        stopDeviceStatusWatchers();
        unbindPlaybackService();
        bgExecutor.shutdownNow();
    }
}
