package io.github.drawerdev.musicplayer.lite.player;

import android.annotation.TargetApi;
import android.content.Context;
import android.media.AudioManager;

@TargetApi(8)
public final class AudioFocusHelper {

    public interface Callback {
        void onFocusLost();
        void onFocusLostTransient();
        void onFocusGained();
        void onDuck(boolean ducked);
    }

    private final AudioManager audioManager;
    private final Callback callback;
    private boolean hasFocus = false;

    private final AudioManager.OnAudioFocusChangeListener listener =
            new AudioManager.OnAudioFocusChangeListener() {
                @Override
                public void onAudioFocusChange(int focusChange) {
                    switch (focusChange) {
                        case AudioManager.AUDIOFOCUS_GAIN:
                            hasFocus = true;
                            callback.onDuck(false);
                            callback.onFocusGained();
                            break;
                        case AudioManager.AUDIOFOCUS_LOSS:
                            hasFocus = false;
                            callback.onFocusLost();
                            break;
                        case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                            hasFocus = false;
                            callback.onFocusLostTransient();
                            break;
                        case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                            callback.onDuck(true);
                            break;
                        default:
                            break;
                    }
                }
            };

    public AudioFocusHelper(Context context, Callback callback) {
        this.audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        this.callback = callback;
    }

    public boolean requestFocus() {
        if (audioManager == null) return true;
        if (hasFocus) return true;
        int result = audioManager.requestAudioFocus(
                listener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
        );
        hasFocus = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED);
        return hasFocus;
    }

    public void abandonFocus() {
        if (audioManager != null) {
            try {
                audioManager.abandonAudioFocus(listener);
            } catch (Throwable ignored) {
            }
        }
        hasFocus = false;
    }
}
