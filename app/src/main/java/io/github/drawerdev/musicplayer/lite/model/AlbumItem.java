package io.github.drawerdev.musicplayer.lite.model;

import android.net.Uri;
import java.util.Collections;
import java.util.List;

public final class AlbumItem {
    public final String title;
    public final String artist;
    public final Uri artworkUri;
    public final List<Song> songs;
    public final long latestDateAdded;

    public AlbumItem(String title, String artist, Uri artworkUri, List<Song> songs, long latestDateAdded) {
        this.title = title;
        this.artist = artist;
        this.artworkUri = artworkUri;
        this.songs = songs != null ? songs : Collections.<Song>emptyList();
        this.latestDateAdded = latestDateAdded;
    }
}
