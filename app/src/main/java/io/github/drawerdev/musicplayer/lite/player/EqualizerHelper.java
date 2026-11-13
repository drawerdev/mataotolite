package io.github.drawerdev.musicplayer.lite.player;

import android.annotation.TargetApi;
import android.media.MediaPlayer;
import android.media.audiofx.Equalizer;
import java.util.Map;

@TargetApi(9)
public final class EqualizerHelper {

    public static final String[] FALLBACK_PRESETS = {
            "Normal", "Classical", "Dance", "Flat", "Folk",
            "Heavy Metal", "Hip Hop", "Jazz", "Pop", "Rock"
    };
    public static final int[] FALLBACK_FREQS_HZ = {60, 230, 910, 3600, 14000};

    public static final class Metadata {
        public final int bandCount;
        public final int[] centerFreqsHz;
        public final String[] presetNames;
        public final short minLevelMb;
        public final short maxLevelMb;

        public Metadata(int bandCount, int[] centerFreqsHz, String[] presetNames, short minLevelMb, short maxLevelMb) {
            this.bandCount = bandCount;
            this.centerFreqsHz = centerFreqsHz;
            this.presetNames = presetNames;
            this.minLevelMb = minLevelMb;
            this.maxLevelMb = maxLevelMb;
        }
    }

    private Equalizer equalizer;
    private int boundSessionId = 0;

    public static int getAudioSessionId(MediaPlayer mp) {
        if (mp == null) return 0;
        try {
            return mp.getAudioSessionId();
        } catch (Throwable ignored) {
            return 0;
        }
    }

    public static Metadata loadMetadata() {
        Equalizer temp = null;
        try {
            temp = new Equalizer(0, 0);
            int bands = temp.getNumberOfBands();
            if (bands <= 0) {
                return fallbackMetadata();
            }
            int[] freqs = new int[bands];
            for (int i = 0; i < bands; i++) {
                freqs[i] = temp.getCenterFreq((short) i) / 1000;
            }
            short[] range = temp.getBandLevelRange();
            short minMb = range != null && range.length >= 2 ? range[0] : (short) -1500;
            short maxMb = range != null && range.length >= 2 ? range[1] : (short) 1500;

            int numPresets = temp.getNumberOfPresets();
            String[] presets;
            if (numPresets > 0) {
                presets = new String[numPresets];
                for (int i = 0; i < numPresets; i++) {
                    String name = temp.getPresetName((short) i);
                    presets[i] = name != null ? name : ("Preset " + i);
                }
            } else {
                presets = FALLBACK_PRESETS;
            }
            return new Metadata(bands, freqs, presets, minMb, maxMb);
        } catch (Throwable ignored) {
            return fallbackMetadata();
        } finally {
            if (temp != null) {
                try {
                    temp.release();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static Metadata fallbackMetadata() {
        return new Metadata(
                FALLBACK_FREQS_HZ.length,
                FALLBACK_FREQS_HZ,
                FALLBACK_PRESETS,
                (short) -1500,
                (short) 1500
        );
    }

    public void bind(int audioSessionId) {
        if (audioSessionId == 0 || audioSessionId == boundSessionId) return;
        release();
        try {
            equalizer = new Equalizer(0, audioSessionId);
            boundSessionId = audioSessionId;
        } catch (Throwable ignored) {
            equalizer = null;
            boundSessionId = 0;
        }
    }

    public void apply(boolean enabled, int preset, Map<Integer, Integer> customLevels) {
        if (equalizer == null) return;
        try {
            equalizer.setEnabled(enabled);
            if (!enabled) return;
            if (preset >= 0) {
                int numPresets = equalizer.getNumberOfPresets();
                if (preset < numPresets) {
                    equalizer.usePreset((short) preset);
                }
            } else {
                int bands = equalizer.getNumberOfBands();
                short[] range = equalizer.getBandLevelRange();
                short minMb = range != null && range.length >= 2 ? range[0] : (short) -1500;
                short maxMb = range != null && range.length >= 2 ? range[1] : (short) 1500;
                for (int i = 0; i < bands; i++) {
                    Integer val = customLevels != null ? customLevels.get(i) : null;
                    int lvl = val != null ? val : 0;
                    if (lvl < minMb) lvl = minMb;
                    if (lvl > maxMb) lvl = maxMb;
                    equalizer.setBandLevel((short) i, (short) lvl);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public void release() {
        if (equalizer != null) {
            try {
                equalizer.release();
            } catch (Throwable ignored) {
            }
            equalizer = null;
        }
        boundSessionId = 0;
    }
}
