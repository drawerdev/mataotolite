package io.github.drawerdev.musicplayer.lite.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class UserPlaylist {
    public final String id;
    public final String name;
    public final List<String> songKeys;

    public UserPlaylist(String id, String name, List<String> songKeys) {
        this.id = id;
        this.name = name;
        this.songKeys = songKeys != null
                ? Collections.unmodifiableList(new ArrayList<String>(songKeys))
                : Collections.<String>emptyList();
    }
}
