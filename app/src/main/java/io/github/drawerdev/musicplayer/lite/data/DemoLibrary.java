package io.github.drawerdev.musicplayer.lite.data;

import io.github.drawerdev.musicplayer.lite.model.Song;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class DemoLibrary {

    private static final String[][] RAW = {
            {"天音みらい", "星屑ハートビート", "星屑ハートビート", "放課後テレパシー", "星屑ハートビート (TV size)"},
            {"天音みらい", "夢色ステーション", "夢色ステーション", "君と見た流れ星"},
            {"Velvet Cathedral", "黒薔薇のレクイエム", "Overture -Requiem-", "黒薔薇のレクイエム", "月蝕のロザリオ", "Silent Cathedral"},
            {"Parasol Cafe", "Bonjour, Tokyo", "Bonjour, Tokyo", "日曜日のパルフェ", "Vespa Blue", "恋するメトロ"},
            {"白石ユウ", "永遠のプロローグ", "永遠のプロローグ", "冬の約束"},
            {"Sugar Drops", "ときめき☆ミラクルデイズ", "ときめき☆ミラクルデイズ", "はじめてのキャンディ"},
            {"ミルクティー・パンクス", "放課後スプリンター", "放課後スプリンター", "夏色フェンス", "ラムネと自転車", "屋上ダイアリー"},
            {"藍沢エマ", "この想い、届けたくて", "この想い、届けたくて", "電池が切れるまで"},
            {"Pixel Wind Sound Team", "Crystal Frontier OST", "Prologue ~Crystal Frontier~", "風の街ルーメン", "決戦 -Battle for the Crystal-", "Ending ~夜明けの空~"}
    };

    private static List<Song> cachedItems;

    private DemoLibrary() {}

    public static synchronized List<Song> getItems() {
        if (cachedItems != null) {
            return cachedItems;
        }
        List<Song> list = new ArrayList<Song>();
        int idCounter = 1;
        for (int albumIdx = 0; albumIdx < RAW.length; albumIdx++) {
            String[] entry = RAW[albumIdx];
            String artist = entry[0];
            String album = entry[1];
            for (int trackIdx = 2; trackIdx < entry.length; trackIdx++) {
                int num = trackIdx - 1;
                String title = entry[trackIdx];
                String id = "demo_" + (idCounter++);
                long dateAdded = 1700000000L + (RAW.length - albumIdx) * 100L - (num - 1);
                list.add(new Song(
                        id,
                        null,
                        title,
                        artist,
                        album,
                        -(albumIdx + 1L),
                        num,
                        210000L,
                        null,
                        dateAdded,
                        null,
                        true
                ));
            }
        }
        cachedItems = Collections.unmodifiableList(list);
        return cachedItems;
    }

    public static boolean isDemoItem(Song song) {
        return song != null && song.isDemo;
    }
}
