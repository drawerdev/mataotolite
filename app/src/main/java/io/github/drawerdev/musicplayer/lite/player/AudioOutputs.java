package io.github.drawerdev.musicplayer.lite.player;

import android.annotation.TargetApi;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.util.EnumSet;
import java.util.Set;

public final class AudioOutputs {

    public enum Kind {
        SPEAKER, WIRED, BLUETOOTH, USB, OTHER
    }

    private AudioOutputs() {}

    public static boolean hasExternalOutput(Context context) {
        Set<Kind> kinds = currentKinds(context);
        for (Kind k : kinds) {
            if (k != Kind.SPEAKER) return true;
        }
        return false;
    }

    public static Set<Kind> currentKinds(Context context) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) {
            return EnumSet.of(Kind.SPEAKER);
        }
        if (Build.VERSION.SDK_INT >= 23) {
            return Api23Helper.currentKinds(am);
        }
        return currentKindsLegacy(am);
    }

    @SuppressWarnings("deprecation")
    private static Set<Kind> currentKindsLegacy(AudioManager am) {
        EnumSet<Kind> set = EnumSet.of(Kind.SPEAKER);
        try {
            if (am.isWiredHeadsetOn()) set.add(Kind.WIRED);
        } catch (Throwable ignored) {
        }
        try {
            if (am.isBluetoothA2dpOn()) set.add(Kind.BLUETOOTH);
        } catch (Throwable ignored) {
        }
        return set;
    }

    public static Runnable watch(Context context, final Runnable onChange) {
        if (Build.VERSION.SDK_INT >= 23) {
            return Api23Helper.watch(context, onChange);
        }
        return watchLegacy(context, onChange);
    }

    private static Runnable watchLegacy(final Context context, final Runnable onChange) {
        final BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                onChange.run();
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_HEADSET_PLUG);
        filter.addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        filter.addAction("android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED");
        context.registerReceiver(receiver, filter);
        return new Runnable() {
            @Override
            public void run() {
                try {
                    context.unregisterReceiver(receiver);
                } catch (Throwable ignored) {
                }
            }
        };
    }

    public static Integer outputSampleRate(Context context) {
        if (Build.VERSION.SDK_INT < 17) return null;
        return Api17Helper.outputSampleRate(context);
    }

    @TargetApi(17)
    private static final class Api17Helper {
        static Integer outputSampleRate(Context context) {
            try {
                AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
                if (am == null) return null;
                String val = am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE);
                if (val == null || val.length() == 0) return null;
                return Integer.parseInt(val);
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    @TargetApi(23)
    private static final class Api23Helper {
        private static final int TYPE_BLE_HEADSET = 26;
        private static final int TYPE_BLE_SPEAKER = 27;

        static Set<Kind> currentKinds(AudioManager am) {
            EnumSet<Kind> set = EnumSet.noneOf(Kind.class);
            try {
                AudioDeviceInfo[] devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
                if (devices != null) {
                    for (int i = 0; i < devices.length; i++) {
                        Kind k = kindOf(devices[i].getType());
                        if (k != null) set.add(k);
                    }
                }
            } catch (Throwable ignored) {
            }
            if (set.isEmpty()) set.add(Kind.SPEAKER);
            return set;
        }

        static Runnable watch(Context context, final Runnable onChange) {
            final AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) {
                return new Runnable() {
                    @Override
                    public void run() {}
                };
            }
            final AudioDeviceCallback callback = new AudioDeviceCallback() {
                @Override
                public void onAudioDevicesAdded(AudioDeviceInfo[] addedDevices) {
                    onChange.run();
                }

                @Override
                public void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices) {
                    onChange.run();
                }
            };
            am.registerAudioDeviceCallback(callback, new Handler(Looper.getMainLooper()));
            return new Runnable() {
                @Override
                public void run() {
                    try {
                        am.unregisterAudioDeviceCallback(callback);
                    } catch (Throwable ignored) {
                    }
                }
            };
        }

        private static Kind kindOf(int type) {
            switch (type) {
                case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER:
                    return Kind.SPEAKER;
                case AudioDeviceInfo.TYPE_WIRED_HEADSET:
                case AudioDeviceInfo.TYPE_WIRED_HEADPHONES:
                case AudioDeviceInfo.TYPE_LINE_ANALOG:
                case AudioDeviceInfo.TYPE_AUX_LINE:
                    return Kind.WIRED;
                case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP:
                case AudioDeviceInfo.TYPE_BLUETOOTH_SCO:
                case TYPE_BLE_HEADSET:
                case TYPE_BLE_SPEAKER:
                    return Kind.BLUETOOTH;
                case AudioDeviceInfo.TYPE_USB_DEVICE:
                case AudioDeviceInfo.TYPE_USB_ACCESSORY:
                case AudioDeviceInfo.TYPE_USB_HEADSET:
                    return Kind.USB;
                case AudioDeviceInfo.TYPE_LINE_DIGITAL:
                case AudioDeviceInfo.TYPE_HDMI:
                case AudioDeviceInfo.TYPE_DOCK:
                    return Kind.OTHER;
                default:
                    return null;
            }
        }
    }
}
