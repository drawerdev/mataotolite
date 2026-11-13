package io.github.drawerdev.musicplayer.lite.data;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import io.github.drawerdev.musicplayer.lite.model.PlaylistItem;
import io.github.drawerdev.musicplayer.lite.model.Song;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class MediaScanner {

    public static final long MIN_DURATION_MS = 60000L;
    private static final Uri ALBUM_ART_BASE_URI = Uri.parse("content://media/external/audio/albumart");
    private static final File NO_COVER = new File("");

    private MediaScanner() {}

    public static List<Song> getAudioFiles(Context context, Set<String> selectedFolderPaths, long minDurationMs) {
        if (selectedFolderPaths != null && selectedFolderPaths.isEmpty()) {
            return Collections.emptyList();
        }
        List<Song> songs = new ArrayList<Song>();
        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.TRACK,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.DATE_ADDED
        };

        String selection;
        String[] selectionArgs;
        if (minDurationMs > 0L) {
            selection = MediaStore.Audio.Media.IS_MUSIC + " != 0 AND " + MediaStore.Audio.Media.DURATION + " >= ?";
            selectionArgs = new String[]{String.valueOf(minDurationMs)};
        } else {
            selection = MediaStore.Audio.Media.IS_MUSIC + " != 0";
            selectionArgs = null;
        }
        String sortOrder = MediaStore.Audio.Media.TITLE + " ASC";

        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    sortOrder
            );
            if (cursor == null) return songs;

            int idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
            int titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
            int artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
            int albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM);
            int albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID);
            int trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK);
            int durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
            int dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA);
            int dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED);

            Map<Long, Uri> artworkByAlbum = new HashMap<Long, Uri>();
            Map<String, File> folderCovers = new HashMap<String, File>();

            while (cursor.moveToNext()) {
                String path = cursor.getString(dataCol);
                if (path == null) continue;

                File file = new File(path);
                String parentPath = file.getParent();
                if (selectedFolderPaths != null && !selectedFolderPaths.isEmpty()) {
                    if (parentPath == null || !selectedFolderPaths.contains(parentPath)) {
                        continue;
                    }
                }

                long id = cursor.getLong(idCol);
                String title = cursor.getString(titleCol);
                String artist = cursor.getString(artistCol);
                String album = cursor.getString(albumCol);
                long albumId = cursor.getLong(albumIdCol);
                int trackRaw = cursor.getInt(trackCol);
                long duration = cursor.getLong(durationCol);
                long dateAdded = cursor.getLong(dateAddedCol);

                int trackNumber = trackRaw > 1000 ? (trackRaw % 1000) : trackRaw;
                Uri contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);

                Uri albumArtUri = artworkByAlbum.get(albumId);
                if (albumArtUri == null) {
                    Uri embedded = ContentUris.withAppendedId(ALBUM_ART_BASE_URI, albumId);
                    File cover = null;
                    if (parentPath != null) {
                        cover = folderCovers.get(parentPath);
                        if (cover == null) {
                            File found = findFolderCover(parentPath);
                            cover = found != null ? found : NO_COVER;
                            folderCovers.put(parentPath, cover);
                        }
                    }
                    if (cover != null && cover != NO_COVER && !hasEmbeddedArt(context, embedded)) {
                        albumArtUri = Uri.fromFile(cover);
                    } else {
                        albumArtUri = embedded;
                    }
                    artworkByAlbum.put(albumId, albumArtUri);
                }

                songs.add(new Song(
                        String.valueOf(id),
                        contentUri,
                        title,
                        artist,
                        album,
                        albumId,
                        trackNumber,
                        duration,
                        path,
                        dateAdded,
                        albumArtUri,
                        false
                ));
            }
        } catch (Throwable ignored) {
        } finally {
            closeQuietly(cursor);
        }
        return songs;
    }

    public static List<Song> getAudioFilesByIds(Context context, List<String> ids) {
        if (ids == null || ids.isEmpty()) return Collections.emptyList();
        List<Song> all = getAudioFiles(context, null, 0L);
        Map<String, Song> byId = new HashMap<String, Song>(all.size());
        for (int i = 0; i < all.size(); i++) {
            Song s = all.get(i);
            byId.put(s.mediaId, s);
        }
        List<Song> result = new ArrayList<Song>();
        for (int i = 0; i < ids.size(); i++) {
            Song s = byId.get(ids.get(i));
            if (s != null) result.add(s);
        }
        return result;
    }

    public static List<String> getAvailableAudioFolders(Context context) {
        Set<String> folders = new HashSet<String>();
        String[] projection = {MediaStore.Audio.Media.DATA};
        String selection = MediaStore.Audio.Media.IS_MUSIC + " != 0";
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    null,
                    null
            );
            if (cursor != null) {
                int dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA);
                while (cursor.moveToNext()) {
                    String path = cursor.getString(dataCol);
                    if (path == null) continue;
                    String parent = new File(path).getParent();
                    if (parent != null) folders.add(parent);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            closeQuietly(cursor);
        }
        List<String> sorted = new ArrayList<String>(folders);
        Collections.sort(sorted);
        return sorted;
    }

    public static List<PlaylistItem> getM3uPlaylists(Context context, List<Song> songs) {
        if (songs == null || songs.isEmpty()) return Collections.emptyList();

        Map<String, Song> byPath = new HashMap<String, Song>(songs.size());
        Map<String, List<Song>> byFileName = new HashMap<String, List<Song>>();
        Set<File> searchDirs = new HashSet<File>();

        for (int i = 0; i < songs.size(); i++) {
            Song song = songs.get(i);
            if (song.filePath == null) continue;
            byPath.put(song.filePath, song);
            File f = new File(song.filePath);
            String name = f.getName().toLowerCase(Locale.US);
            List<Song> list = byFileName.get(name);
            if (list == null) {
                list = new ArrayList<Song>();
                byFileName.put(name, list);
            }
            list.add(song);
            File parent = f.getParentFile();
            if (parent != null) searchDirs.add(parent);
        }

        Map<String, File> m3uByPath = new LinkedHashMap<String, File>();
        for (File dir : searchDirs) {
            collectM3uInDir(dir, m3uByPath);
            File parent = dir.getParentFile();
            if (parent != null) collectM3uInDir(parent, m3uByPath);
        }

        Cursor cursor = null;
        try {
            @SuppressWarnings("deprecation")
            Uri uri = MediaStore.Audio.Playlists.EXTERNAL_CONTENT_URI;
            @SuppressWarnings("deprecation")
            String dataColName = MediaStore.Audio.Playlists.DATA;
            cursor = context.getContentResolver().query(uri, new String[]{dataColName}, null, null, null);
            if (cursor != null) {
                int col = cursor.getColumnIndex(dataColName);
                if (col >= 0) {
                    while (cursor.moveToNext()) {
                        String p = cursor.getString(col);
                        if (p == null) continue;
                        File f = new File(p);
                        if (f.isFile() && f.canRead()) {
                            m3uByPath.put(f.getAbsolutePath(), f);
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            closeQuietly(cursor);
        }

        List<File> files = new ArrayList<File>(m3uByPath.values());
        Collections.sort(files, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return a.getName().toLowerCase(Locale.US).compareTo(b.getName().toLowerCase(Locale.US));
            }
        });

        List<PlaylistItem> result = new ArrayList<PlaylistItem>();
        for (int i = 0; i < files.size(); i++) {
            File file = files.get(i);
            List<Song> matched = parseM3uFile(file, byPath, byFileName);
            if (!matched.isEmpty()) {
                String baseName = stripExtension(file.getName());
                result.add(new PlaylistItem("m3u:" + baseName, baseName, matched, false));
            }
        }
        return result;
    }

    private static void collectM3uInDir(File dir, Map<String, File> out) {
        try {
            File[] files = dir.listFiles();
            if (files == null) return;
            for (int i = 0; i < files.length; i++) {
                File f = files[i];
                if (f.isFile()) {
                    String lower = f.getName().toLowerCase(Locale.US);
                    if (lower.endsWith(".m3u") || lower.endsWith(".m3u8")) {
                        out.put(f.getAbsolutePath(), f);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static List<Song> parseM3uFile(File file, Map<String, Song> byPath, Map<String, List<Song>> byFileName) {
        List<Song> items = new ArrayList<Song>();
        File parent = file.getParentFile();
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            String raw;
            while ((raw = reader.readLine()) != null) {
                String line = raw.trim();
                if (line.length() > 0 && line.charAt(0) == '\uFEFF') {
                    line = line.substring(1).trim();
                }
                if (line.length() == 0 || line.startsWith("#")) continue;
                String normalized = line.replace('\\', '/');
                Song direct = byPath.get(normalized);
                if (direct != null) {
                    items.add(direct);
                    continue;
                }
                if (parent != null) {
                    try {
                        String resolved = new File(parent, normalized).getCanonicalPath();
                        Song rel = byPath.get(resolved);
                        if (rel != null) {
                            items.add(rel);
                            continue;
                        }
                    } catch (Throwable ignored) {
                    }
                }
                String fileName = new File(normalized).getName().toLowerCase(Locale.US);
                List<Song> matches = byFileName.get(fileName);
                if (matches != null && !matches.isEmpty()) {
                    items.add(matches.get(0));
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return items;
    }

    private static File findFolderCover(String dirPath) {
        if (Build.VERSION.SDK_INT >= 33) return null;
        try {
            File[] files = new File(dirPath).listFiles();
            if (files == null) return null;
            String[] wanted = {"cover", "folder", "front", "albumart"};
            for (int w = 0; w < wanted.length; w++) {
                String name = wanted[w];
                for (int i = 0; i < files.length; i++) {
                    File f = files[i];
                    if (f.isFile() && f.canRead()) {
                        String fn = f.getName();
                        int dot = fn.lastIndexOf('.');
                        if (dot <= 0) continue;
                        String base = fn.substring(0, dot);
                        String ext = fn.substring(dot + 1).toLowerCase(Locale.US);
                        if (base.equalsIgnoreCase(name) && ("jpg".equals(ext) || "jpeg".equals(ext) || "png".equals(ext))) {
                            return f;
                        }
                    }
                }
            }
        } catch (SecurityException ignored) {
        }
        return null;
    }

    private static boolean hasEmbeddedArt(Context context, Uri albumArtUri) {
        ParcelFileDescriptor pfd = null;
        try {
            pfd = context.getContentResolver().openFileDescriptor(albumArtUri, "r");
            return pfd != null;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (pfd != null) {
                try {
                    pfd.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static void closeQuietly(Cursor c) {
        if (c != null) {
            try {
                c.close();
            } catch (Throwable ignored) {
            }
        }
    }
}
