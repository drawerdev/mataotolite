package io.github.drawerdev.musicplayer.lite.model;

import java.util.Collections;
import java.util.List;

public final class PlaylistItem {
    public final String id;
    public final String name;
    public final List<Song> songs;
    public final boolean isUser;

    public PlaylistItem(String id, String name, List<Song> songs, boolean isUser) {
        this.id = id;
        this.name = name;
        this.songs = songs != null ? songs : Collections.<Song>emptyList();
        this.isUser = isUser;
    }
}
