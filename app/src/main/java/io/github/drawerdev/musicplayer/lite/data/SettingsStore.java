package io.github.drawerdev.musicplayer.lite.data;

import android.annotation.TargetApi;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import io.github.drawerdev.musicplayer.lite.model.UserPlaylist;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

public final class SettingsStore {

    public static final String PREFS_NAME = "theme_settings";

    public static final String KEY_ACCENT_COLOR = "accent_color";
    public static final String DEFAULT_ACCENT_COLOR = "#FFD80073";

    public static final String KEY_HIDE_SHORT_AUDIO = "hide_short_audio";
    public static final String KEY_SELECTED_SCAN_FOLDERS = "selected_scan_folders";
    public static final String KEY_SONGS_SORT_CRITERIA = "songs_sort_criteria";
    public static final String KEY_SONGS_SORT_ASCENDING = "songs_sort_ascending";

    public static final String KEY_EQ_ENABLED = "is_eq_enabled";
    public static final String KEY_EQ_PRESET = "eq_preset";
    public static final String KEY_EQ_CUSTOM_BAND_LEVELS = "eq_custom_band_levels";

    public static final String KEY_LANGUAGE = "app_language";

    public static final String KEY_BACKGROUND_ART = "background_album_art";
    public static final String KEY_BACKGROUND_ART_BLUR = "background_art_blur_enabled";
    public static final String KEY_DISC_ROTATION = "disc_rotation_enabled";
    public static final String KEY_MINI_PLAYER_DISC_SIZE = "mini_player_disc_size";
    public static final String KEY_DESK_CLOCK_NIGHT = "desk_clock_night";
    public static final String KEY_ALBUM_GRID_COLUMNS = "album_grid_columns";
    public static final String KEY_ARTIST_GRID_COLUMNS = "artist_grid_columns";

    public static final String KEY_RESUME_ENABLED = "resume_enabled";
    public static final String KEY_RESUME_QUEUE_IDS = "resume_queue_ids";
    public static final String KEY_RESUME_INDEX = "resume_index";
    public static final String KEY_RESUME_POSITION_MS = "resume_position_ms";

    public static final String KEY_SLEEP_TIMER_END_AT = "sleep_timer_end_at";
    public static final String KEY_SLEEP_TIMER_END_OF_TRACK = "sleep_timer_end_of_track";

    public static final String KEY_KEEP_SCREEN_ON = "keep_screen_on";
    public static final String KEY_LOCK_SCREEN_PLAYER = "lock_screen_player";
    public static final String KEY_QUIET_MODE_ENABLED = "quiet_mode_enabled";
    public static final String KEY_QUIET_MODE_SAVED_VOLUMES = "quiet_mode_saved_volumes";
    public static final String KEY_HEADPHONES_ONLY = "headphones_only";

    public static final String KEY_PINNED_ITEMS = "pinned_items";
    public static final String KEY_PINNED_ORDER = "pinned_order";
    public static final String KEY_HIDDEN_APPS = "hidden_apps";
    public static final String KEY_SECRET_COLORS_UNLOCKED = "secret_colors_unlocked";
    public static final String KEY_SHOW_DEVICE_INFO = "show_device_info";
    public static final String KEY_DEMO_MODE = "demo_mode_enabled";
    public static final String KEY_USER_PLAYLISTS = "user_playlists";

    private final SharedPreferences prefs;

    public SettingsStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static void save(SharedPreferences.Editor editor) {
        if (Build.VERSION.SDK_INT >= 9) {
            Api9Editor.apply(editor);
        } else {
            editor.commit();
        }
    }

    @TargetApi(9)
    private static final class Api9Editor {
        static void apply(SharedPreferences.Editor editor) {
            editor.apply();
        }
    }

    public String getAccentColorHex() {
        return prefs.getString(KEY_ACCENT_COLOR, DEFAULT_ACCENT_COLOR);
    }

    public void saveAccentColorHex(String hex) {
        save(prefs.edit().putString(KEY_ACCENT_COLOR, hex));
    }

    public boolean getHideShortAudio() {
        return prefs.getBoolean(KEY_HIDE_SHORT_AUDIO, true);
    }

    public void saveHideShortAudio(boolean enabled) {
        save(prefs.edit().putBoolean(KEY_HIDE_SHORT_AUDIO, enabled));
    }

    /** Returns null when not configured yet (meaning all folders are selected). */
    public Set<String> getSelectedScanFolders() {
        if (!prefs.contains(KEY_SELECTED_SCAN_FOLDERS)) {
            return null;
        }
        String raw = prefs.getString(KEY_SELECTED_SCAN_FOLDERS, "");
        return splitToSet(raw);
    }

    public void saveSelectedScanFolders(Set<String> folders) {
        if (folders == null) {
            save(prefs.edit().remove(KEY_SELECTED_SCAN_FOLDERS));
        } else {
            save(prefs.edit().putString(KEY_SELECTED_SCAN_FOLDERS, joinLines(folders)));
        }
    }

    public String getSongsSortCriteria() {
        return prefs.getString(KEY_SONGS_SORT_CRITERIA, "TITLE");
    }

    public void saveSongsSortCriteria(String criteria) {
        save(prefs.edit().putString(KEY_SONGS_SORT_CRITERIA, criteria));
    }

    public boolean getSongsSortAscending() {
        return prefs.getBoolean(KEY_SONGS_SORT_ASCENDING, true);
    }

    public void saveSongsSortAscending(boolean ascending) {
        save(prefs.edit().putBoolean(KEY_SONGS_SORT_ASCENDING, ascending));
    }

    public boolean isEqEnabled() {
        return prefs.getBoolean(KEY_EQ_ENABLED, false);
    }

    public void saveEqEnabled(boolean enabled) {
        save(prefs.edit().putBoolean(KEY_EQ_ENABLED, enabled));
    }

    public int getEqPreset() {
        return prefs.getInt(KEY_EQ_PRESET, 0);
    }

    public void saveEqPreset(int preset) {
        save(prefs.edit().putInt(KEY_EQ_PRESET, preset));
    }

    public String getEqCustomBandLevels() {
        return prefs.getString(KEY_EQ_CUSTOM_BAND_LEVELS, "");
    }

    public void saveEqCustomBandLevels(String json) {
        save(prefs.edit().putString(KEY_EQ_CUSTOM_BAND_LEVELS, json != null ? json : ""));
    }

    public String getLanguage() {
        return prefs.getString(KEY_LANGUAGE, "");
    }

    public void saveLanguage(String code) {
        save(prefs.edit().putString(KEY_LANGUAGE, code != null ? code : ""));
    }

    public boolean getBackgroundArtEnabled() {
        return prefs.getBoolean(KEY_BACKGROUND_ART, false);
    }

    public void saveBackgroundArtEnabled(boolean enabled) {
        save(prefs.edit().putBoolean(KEY_BACKGROUND_ART, enabled));
    }

    public boolean getBackgroundArtBlurEnabled() {
        return prefs.getBoolean(KEY_BACKGROUND_ART_BLUR, false);
    }

    public void saveBackgroundArtBlurEnabled(boolean enabled) {
        save(prefs.edit().putBoolean(KEY_BACKGROUND_ART_BLUR, enabled));
    }

    public boolean getDiscRotationEnabled() {
        return prefs.getBoolean(KEY_DISC_ROTATION, false);
    }

    public void saveDiscRotationEnabled(boolean enabled) {
        save(prefs.edit().putBoolean(KEY_DISC_ROTATION, enabled));
    }

    /** 0 = small, 1 = standard, 2 = large. */
    public int getMiniPlayerDiscSize() {
        return prefs.getInt(KEY_MINI_PLAYER_DISC_SIZE, 1);
    }

    public void saveMiniPlayerDiscSize(int step) {
        save(prefs.edit().putInt(KEY_MINI_PLAYER_DISC_SIZE, step));
    }

    public boolean getDeskClockNight() {
        return prefs.getBoolean(KEY_DESK_CLOCK_NIGHT, false);
    }

    public void saveDeskClockNight(boolean night) {
        save(prefs.edit().putBoolean(KEY_DESK_CLOCK_NIGHT, night));
    }

    public int getAlbumGridColumns(int defaultColumns) {
        return prefs.getInt(KEY_ALBUM_GRID_COLUMNS, defaultColumns);
    }

    public void saveAlbumGridColumns(int columns) {
        save(prefs.edit().putInt(KEY_ALBUM_GRID_COLUMNS, columns));
    }

    public int getArtistGridColumns(int defaultColumns) {
        return prefs.getInt(KEY_ARTIST_GRID_COLUMNS, defaultColumns);
    }

    public void saveArtistGridColumns(int columns) {
        save(prefs.edit().putInt(KEY_ARTIST_GRID_COLUMNS, columns));
    }

    public boolean getResumeEnabled() {
        return prefs.getBoolean(KEY_RESUME_ENABLED, true);
    }

    public void saveResumeEnabled(boolean enabled) {
        save(prefs.edit().putBoolean(KEY_RESUME_ENABLED, enabled));
    }

    public String getResumeQueueIds() {
        return prefs.getString(KEY_RESUME_QUEUE_IDS, "");
    }

    public void saveResumeQueueIds(String ids) {
        save(prefs.edit().putString(KEY_RESUME_QUEUE_IDS, ids != null ? ids : ""));
    }

    public int getResumeIndex() {
        return prefs.getInt(KEY_RESUME_INDEX, 0);
    }

    public long getResumePositionMs() {
        return prefs.getLong(KEY_RESUME_POSITION_MS, 0L);
    }

    public void saveResumePoint(int index, long positionMs) {
        save(prefs.edit()
                .putInt(KEY_RESUME_INDEX, index)
                .putLong(KEY_RESUME_POSITION_MS, positionMs));
    }

    public long getSleepTimerEndAt() {
        return prefs.getLong(KEY_SLEEP_TIMER_END_AT, 0L);
    }

    public boolean getSleepTimerEndOfTrack() {
        return prefs.getBoolean(KEY_SLEEP_TIMER_END_OF_TRACK, false);
    }

    public void saveSleepTimer(long endAt, boolean endOfTrack) {
        save(prefs.edit()
                .putLong(KEY_SLEEP_TIMER_END_AT, endAt)
                .putBoolean(KEY_SLEEP_TIMER_END_OF_TRACK, endOfTrack));
    }

    public boolean getKeepScreenOn() {
        return prefs.getBoolean(KEY_KEEP_SCREEN_ON, false);
    }

    public void saveKeepScreenOn(boolean enabled) {
        save(prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, enabled));
    }

    public boolean getLockScreenPlayer() {
        return prefs.getBoolean(KEY_LOCK_SCREEN_PLAYER, false);
    }

    public void saveLockScreenPlayer(boolean enabled) {
        save(prefs.edit().putBoolean(KEY_LOCK_SCREEN_PLAYER, enabled));
    }

    public boolean getQuietModeEnabled() {
        return prefs.getBoolean(KEY_QUIET_MODE_ENABLED, false);
    }

    public String getQuietModeSavedVolumes() {
        return prefs.getString(KEY_QUIET_MODE_SAVED_VOLUMES, "");
    }

    public void saveQuietMode(boolean enabled, String savedVolumes) {
        save(prefs.edit()
                .putBoolean(KEY_QUIET_MODE_ENABLED, enabled)
                .putString(KEY_QUIET_MODE_SAVED_VOLUMES, savedVolumes != null ? savedVolumes : ""));
    }

    public boolean getHeadphonesOnly() {
        return prefs.getBoolean(KEY_HEADPHONES_ONLY, false);
    }

    public void saveHeadphonesOnly(boolean enabled) {
        save(prefs.edit().putBoolean(KEY_HEADPHONES_ONLY, enabled));
    }

    public List<String> getPinnedItems() {
        String orderRaw = prefs.getString(KEY_PINNED_ORDER, "");
        if (orderRaw != null && orderRaw.length() > 0) {
            return splitToList(orderRaw);
        }
        String itemsRaw = prefs.getString(KEY_PINNED_ITEMS, "");
        return splitToList(itemsRaw);
    }

    public void savePinnedItems(List<String> items) {
        String joined = joinLines(items);
        save(prefs.edit()
                .putString(KEY_PINNED_ITEMS, joined)
                .putString(KEY_PINNED_ORDER, joined));
    }

    public Set<String> getHiddenApps() {
        return splitToSet(prefs.getString(KEY_HIDDEN_APPS, ""));
    }

    public void saveHiddenApps(Set<String> keys) {
        save(prefs.edit().putString(KEY_HIDDEN_APPS, joinLines(keys)));
    }

    public boolean getSecretColorsUnlocked() {
        return prefs.getBoolean(KEY_SECRET_COLORS_UNLOCKED, false);
    }

    public void saveSecretColorsUnlocked(boolean unlocked) {
        save(prefs.edit().putBoolean(KEY_SECRET_COLORS_UNLOCKED, unlocked));
    }

    public boolean getShowDeviceInfo() {
        return prefs.getBoolean(KEY_SHOW_DEVICE_INFO, false);
    }

    public void saveShowDeviceInfo(boolean enabled) {
        save(prefs.edit().putBoolean(KEY_SHOW_DEVICE_INFO, enabled));
    }

    public boolean getDemoModeEnabled() {
        return prefs.getBoolean(KEY_DEMO_MODE, false);
    }

    public void saveDemoModeEnabled(boolean enabled) {
        save(prefs.edit().putBoolean(KEY_DEMO_MODE, enabled));
    }

    public List<UserPlaylist> getUserPlaylists() {
        String json = prefs.getString(KEY_USER_PLAYLISTS, "");
        if (json == null || json.trim().length() == 0) {
            return Collections.emptyList();
        }
        List<UserPlaylist> result = new ArrayList<UserPlaylist>();
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                String id = o.getString("id");
                String name = o.optString("name", "");
                JSONArray songsArr = o.optJSONArray("songs");
                List<String> keys = new ArrayList<String>();
                if (songsArr != null) {
                    for (int j = 0; j < songsArr.length(); j++) {
                        keys.add(songsArr.getString(j));
                    }
                }
                result.add(new UserPlaylist(id, name, keys));
            }
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
        return result;
    }

    public void saveUserPlaylists(List<UserPlaylist> list) {
        JSONArray array = new JSONArray();
        try {
            if (list != null) {
                for (int i = 0; i < list.size(); i++) {
                    UserPlaylist p = list.get(i);
                    JSONObject o = new JSONObject();
                    o.put("id", p.id);
                    o.put("name", p.name);
                    JSONArray songsArr = new JSONArray();
                    for (int j = 0; j < p.songKeys.size(); j++) {
                        songsArr.put(p.songKeys.get(j));
                    }
                    o.put("songs", songsArr);
                    array.put(o);
                }
            }
        } catch (Throwable ignored) {
        }
        save(prefs.edit().putString(KEY_USER_PLAYLISTS, array.toString()));
    }

    private static List<String> splitToList(String raw) {
        if (raw == null || raw.length() == 0) {
            return new ArrayList<String>();
        }
        String[] parts = raw.split("\n");
        List<String> list = new ArrayList<String>(parts.length);
        Set<String> seen = new LinkedHashSet<String>();
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i];
            if (p != null && p.length() > 0 && seen.add(p)) {
                list.add(p);
            }
        }
        return list;
    }

    private static Set<String> splitToSet(String raw) {
        Set<String> set = new LinkedHashSet<String>();
        if (raw != null && raw.length() > 0) {
            String[] parts = raw.split("\n");
            for (int i = 0; i < parts.length; i++) {
                if (parts[i] != null && parts[i].length() > 0) {
                    set.add(parts[i]);
                }
            }
        }
        return set;
    }

    private static String joinLines(Iterable<String> items) {
        if (items == null) return "";
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (String item : items) {
            if (item == null || item.length() == 0) continue;
            if (!first) sb.append('\n');
            sb.append(item);
            first = false;
        }
        return sb.toString();
    }
}
