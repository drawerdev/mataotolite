package io.github.drawerdev.musicplayer.lite.model;

import android.net.Uri;

public final class Song {
    public final String mediaId;
    public final Uri contentUri;
    public final String title;
    public final String artist;
    public final String album;
    public final long albumId;
    public final int trackNumber;
    public final long durationMs;
    public final String filePath;
    public final long dateAdded;
    public final Uri artworkUri;
    public final boolean isDemo;

    public Song(
            String mediaId,
            Uri contentUri,
            String title,
            String artist,
            String album,
            long albumId,
            int trackNumber,
            long durationMs,
            String filePath,
            long dateAdded,
            Uri artworkUri,
            boolean isDemo
    ) {
        this.mediaId = mediaId != null ? mediaId : "";
        this.contentUri = contentUri;
        this.title = (title != null && title.length() > 0) ? title : "Unknown Title";
        this.artist = (artist != null && artist.length() > 0) ? artist : "Unknown Artist";
        this.album = (album != null && album.length() > 0) ? album : "Unknown Album";
        this.albumId = albumId;
        this.trackNumber = trackNumber;
        this.durationMs = durationMs;
        this.filePath = filePath;
        this.dateAdded = dateAdded;
        this.artworkUri = artworkUri;
        this.isDemo = isDemo;
    }

    public String playlistKey() {
        if (filePath != null && filePath.length() > 0) {
            return filePath;
        }
        return "id:" + mediaId;
    }
}
