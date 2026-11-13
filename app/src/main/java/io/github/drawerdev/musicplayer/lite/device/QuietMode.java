package io.github.drawerdev.musicplayer.lite.device;

import android.annotation.TargetApi;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Build;
import java.util.ArrayList;
import java.util.List;

public final class QuietMode {

    private static final int[] STREAMS = {
            AudioManager.STREAM_RING,
            AudioManager.STREAM_NOTIFICATION,
            AudioManager.STREAM_SYSTEM
    };

    private static final int[] LEGACY_STREAMS = {
            AudioManager.STREAM_RING,
            AudioManager.STREAM_NOTIFICATION,
            AudioManager.STREAM_ALARM,
            AudioManager.STREAM_SYSTEM
    };

    private QuietMode() {}

    public static boolean hasAccess(Context context) {
        if (Build.VERSION.SDK_INT < 23) return true;
        return Api23Helper.hasAccess(context);
    }

    public static Intent accessSettingsIntent() {
        return new Intent("android.settings.NOTIFICATION_POLICY_ACCESS_SETTINGS");
    }

    public static String mute(Context context) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append(am.getRingerMode());
        for (int i = 0; i < STREAMS.length; i++) {
            sb.append(',').append(am.getStreamVolume(STREAMS[i]));
        }
        for (int i = 0; i < STREAMS.length; i++) {
            int stream = STREAMS[i];
            if (Build.VERSION.SDK_INT >= 23) {
                Api23Helper.adjustMute(am, stream, true);
            }
            try {
                am.setStreamVolume(stream, 0, 0);
            } catch (Throwable ignored) {
            }
        }
        return sb.toString();
    }

    public static void restore(Context context, String saved) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        if (Build.VERSION.SDK_INT >= 23) {
            for (int i = 0; i < LEGACY_STREAMS.length; i++) {
                Api23Helper.adjustMute(am, LEGACY_STREAMS[i], false);
            }
        }
        if (saved == null || saved.length() == 0) return;
        String[] parts = saved.split(",");
        List<Integer> values = new ArrayList<Integer>(parts.length);
        for (int i = 0; i < parts.length; i++) {
            try {
                values.add(Integer.parseInt(parts[i].trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        int[] streams;
        if (values.size() == STREAMS.length + 1) {
            streams = STREAMS;
        } else if (values.size() == LEGACY_STREAMS.length + 1) {
            streams = LEGACY_STREAMS;
        } else {
            return;
        }
        for (int i = 0; i < streams.length; i++) {
            try {
                am.setStreamVolume(streams[i], values.get(i + 1), 0);
            } catch (Throwable ignored) {
            }
        }
        try {
            am.setRingerMode(values.get(0));
        } catch (Throwable ignored) {
        }
    }

    public static boolean isExternallyUnmuted(Context context) {
        if (Build.VERSION.SDK_INT < 23) return false;
        return Api23Helper.isExternallyUnmuted(context);
    }

    @TargetApi(23)
    private static final class Api23Helper {
        static boolean hasAccess(Context context) {
            try {
                NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
                return nm != null && nm.isNotificationPolicyAccessGranted();
            } catch (Throwable ignored) {
                return false;
            }
        }

        static void adjustMute(AudioManager am, int stream, boolean mute) {
            try {
                am.adjustStreamVolume(stream, mute ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0);
            } catch (Throwable ignored) {
            }
        }

        static boolean isExternallyUnmuted(Context context) {
            try {
                AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
                if (am == null) return false;
                boolean ringMuted = am.isStreamMute(AudioManager.STREAM_RING);
                int ringVol = am.getStreamVolume(AudioManager.STREAM_RING);
                return am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL && !ringMuted && ringVol > 0;
            } catch (Throwable ignored) {
                return false;
            }
        }
    }
}
