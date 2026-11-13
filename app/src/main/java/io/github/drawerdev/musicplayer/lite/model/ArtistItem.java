package io.github.drawerdev.musicplayer.lite.model;

import android.net.Uri;
import java.util.Collections;
import java.util.List;

public final class ArtistItem {
    public final String name;
    public final int songCount;
    public final int albumCount;
    public final Uri representativeArtworkUri;
    public final List<Song> songs;

    public ArtistItem(String name, int songCount, int albumCount, Uri representativeArtworkUri, List<Song> songs) {
        this.name = name;
        this.songCount = songCount;
        this.albumCount = albumCount;
        this.representativeArtworkUri = representativeArtworkUri;
        this.songs = songs != null ? songs : Collections.<Song>emptyList();
    }
}
