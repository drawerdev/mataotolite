package io.github.drawerdev.musicplayer.lite.player;

import android.annotation.TargetApi;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.widget.RemoteViews;
import android.widget.Toast;
import io.github.drawerdev.musicplayer.lite.MainActivity;
import io.github.drawerdev.musicplayer.lite.R;
import io.github.drawerdev.musicplayer.lite.data.MediaScanner;
import io.github.drawerdev.musicplayer.lite.data.SettingsStore;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.model.Song;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

public final class PlaybackService extends Service {

    public static final int REPEAT_OFF = 0;
    public static final int REPEAT_ONE = 1;
    public static final int REPEAT_ALL = 2;

    public static final String ACTION_TOGGLE_PLAY = "io.github.drawerdev.musicplayer.lite.TOGGLE_PLAY";
    public static final String ACTION_NEXT = "io.github.drawerdev.musicplayer.lite.NEXT";
    public static final String ACTION_PREV = "io.github.drawerdev.musicplayer.lite.PREV";

    private static final int NOTIF_ID = 1;
    private static final String CHANNEL_ID = "mataoto_lite_playback";

    public interface Listener {
        void onPlaybackChanged();
    }

    public final class LocalBinder extends Binder {
        public PlaybackService getService() {
            return PlaybackService.this;
        }
    }

    private final IBinder binder = new LocalBinder();
    private final List<Listener> listeners = new ArrayList<Listener>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService bgExecutor = Executors.newSingleThreadExecutor();

    private SettingsStore settingsStore;
    private MediaPlayer mediaPlayer;
    private Object audioFocusHelper; // AudioFocusHelper on API 8+
    private Object equalizerHelper;  // EqualizerHelper on API 9+

    private final List<Song> originalQueue = new ArrayList<Song>();
    private final List<Song> queue = new ArrayList<Song>();
    private int currentIndex = -1;
    private int repeatMode = REPEAT_OFF;
    private boolean shuffleEnabled = false;
    private boolean isPlaying = false;
    private boolean isPrepared = false;
    private boolean pendingAutoPlay = false;
    private int pendingSeekMs = 0;
    private long cachedPositionMs = 0L;
    private long cachedDurationMs = 0L;
    private boolean pausedByTransientFocus = false;
    private boolean notificationShown = false;

    private boolean headphonesOnly = false;
    private String languageCode = "";
    private long sleepEndAt = 0L;
    private boolean sleepAtEndOfTrack = false;
    private Runnable sleepTimerRunnable;
    private Runnable stopOutputWatcher;
    private boolean noisyReceiverRegistered = false;
    private boolean screenOffReceiverRegistered = false;
    private boolean eqEnabled = false;
    private int eqPreset = 0;
    private Map<Integer, Integer> eqCustomLevels = Collections.emptyMap();

    private final BroadcastReceiver noisyReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) {
                if (isPlaying) pause();
            }
        }
    };

    private final BroadcastReceiver screenOffReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                saveResumePoint();
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        settingsStore = new SettingsStore(this);
        reloadSettingsFromStore();

        if (Build.VERSION.SDK_INT >= 26) {
            Api26NotificationHelper.ensureChannel(this);
        }

        if (Build.VERSION.SDK_INT >= 8) {
            audioFocusHelper = new AudioFocusHelper(this, new AudioFocusHelper.Callback() {
                @Override
                public void onFocusLost() {
                    pausedByTransientFocus = false;
                    if (isPlaying) pause();
                }

                @Override
                public void onFocusLostTransient() {
                    if (isPlaying) {
                        pausedByTransientFocus = true;
                        pauseInternal(false);
                    }
                }

                @Override
                public void onFocusGained() {
                    if (pausedByTransientFocus) {
                        pausedByTransientFocus = false;
                        play();
                    }
                }

                @Override
                public void onDuck(boolean ducked) {
                    if (mediaPlayer != null) {
                        float vol = ducked ? 0.25f : 1.0f;
                        try {
                            mediaPlayer.setVolume(vol, vol);
                        } catch (Throwable ignored) {
                        }
                    }
                }
            });
        }

        if (Build.VERSION.SDK_INT >= 9) {
            equalizerHelper = new EqualizerHelper();
        }

        stopOutputWatcher = AudioOutputs.watch(this, new Runnable() {
            @Override
            public void run() {
                if (headphonesOnly && isPlaying && !AudioOutputs.hasExternalOutput(PlaybackService.this)) {
                    pause();
                }
            }
        });

        registerReceiver(noisyReceiver, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
        noisyReceiverRegistered = true;

        registerReceiver(screenOffReceiver, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        screenOffReceiverRegistered = true;

        scheduleSleepTimerFromStore();
        restoreLastQueueAsync();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getAction() != null) {
            String action = intent.getAction();
            if (ACTION_TOGGLE_PLAY.equals(action)) {
                if (isPlaying) pause();
                else play();
            } else if (ACTION_NEXT.equals(action)) {
                skipToNext();
            } else if (ACTION_PREV.equals(action)) {
                skipToPrevious();
            }
        }
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    public void addListener(Listener l) {
        if (l != null && !listeners.contains(l)) {
            listeners.add(l);
        }
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    private void notifyListeners() {
        for (int i = 0; i < listeners.size(); i++) {
            listeners.get(i).onPlaybackChanged();
        }
    }

    public synchronized void reloadSettingsFromStore() {
        headphonesOnly = settingsStore.getHeadphonesOnly();
        languageCode = settingsStore.getLanguage();
        eqEnabled = settingsStore.isEqEnabled();
        eqPreset = settingsStore.getEqPreset();
        eqCustomLevels = parseBandLevels(settingsStore.getEqCustomBandLevels());
        applyEqToBoundSession();
    }

    public void scheduleSleepTimerFromStore() {
        sleepEndAt = settingsStore.getSleepTimerEndAt();
        sleepAtEndOfTrack = settingsStore.getSleepTimerEndOfTrack();
        if (sleepTimerRunnable != null) {
            mainHandler.removeCallbacks(sleepTimerRunnable);
            sleepTimerRunnable = null;
        }
        if (sleepEndAt > 0L) {
            long delay = sleepEndAt - System.currentTimeMillis();
            if (delay <= 0L) {
                pause();
                clearSleepTimer();
            } else {
                sleepTimerRunnable = new Runnable() {
                    @Override
                    public void run() {
                        sleepTimerRunnable = null;
                        pause();
                        clearSleepTimer();
                    }
                };
                mainHandler.postDelayed(sleepTimerRunnable, delay);
            }
        }
    }

    public void setSleepTimerMinutes(int minutes) {
        long endAt = minutes > 0 ? (System.currentTimeMillis() + minutes * 60000L) : 0L;
        settingsStore.saveSleepTimer(endAt, false);
        scheduleSleepTimerFromStore();
        notifyListeners();
    }

    public void setSleepTimerEndOfTrack() {
        settingsStore.saveSleepTimer(0L, true);
        scheduleSleepTimerFromStore();
        notifyListeners();
    }

    private void clearSleepTimer() {
        sleepEndAt = 0L;
        sleepAtEndOfTrack = false;
        if (sleepTimerRunnable != null) {
            mainHandler.removeCallbacks(sleepTimerRunnable);
            sleepTimerRunnable = null;
        }
        settingsStore.saveSleepTimer(0L, false);
        notifyListeners();
    }

    public long getSleepEndAt() {
        return sleepEndAt;
    }

    public boolean isSleepAtEndOfTrack() {
        return sleepAtEndOfTrack;
    }

    public Song getCurrentSong() {
        if (currentIndex >= 0 && currentIndex < queue.size()) {
            return queue.get(currentIndex);
        }
        return null;
    }

    public boolean isPlaying() {
        return isPlaying;
    }

    public int getRepeatMode() {
        return repeatMode;
    }

    public boolean isShuffleEnabled() {
        return shuffleEnabled;
    }

    public List<Song> getQueue() {
        return Collections.unmodifiableList(queue);
    }

    public int getCurrentIndex() {
        return currentIndex;
    }

    public void setQueueAndPlay(List<Song> songs, int startIndex) {
        if (songs == null || songs.isEmpty()) return;
        List<Song> real = new ArrayList<Song>(songs.size());
        for (int i = 0; i < songs.size(); i++) {
            Song s = songs.get(i);
            if (!s.isDemo && s.contentUri != null) real.add(s);
        }
        if (real.isEmpty()) return;

        int target = startIndex;
        if (target < 0 || target >= real.size()) target = 0;

        shuffleEnabled = false;
        originalQueue.clear();
        originalQueue.addAll(real);
        queue.clear();
        queue.addAll(real);
        saveResumeQueue();

        if (headphonesOnly && !AudioOutputs.hasExternalOutput(this)) {
            showSpeakerBlockedToast();
            currentIndex = target;
            prepareAtIndex(target, 0, false);
            return;
        }
        prepareAtIndex(target, 0, true);
    }

    public void shuffleAndPlay(List<Song> songs) {
        if (songs == null || songs.isEmpty()) return;
        List<Song> real = new ArrayList<Song>(songs.size());
        for (int i = 0; i < songs.size(); i++) {
            Song s = songs.get(i);
            if (!s.isDemo && s.contentUri != null) real.add(s);
        }
        if (real.isEmpty()) return;

        shuffleEnabled = true;
        originalQueue.clear();
        originalQueue.addAll(real);
        queue.clear();
        queue.addAll(real);
        Collections.shuffle(queue);
        saveResumeQueue();

        if (headphonesOnly && !AudioOutputs.hasExternalOutput(this)) {
            showSpeakerBlockedToast();
            currentIndex = 0;
            prepareAtIndex(0, 0, false);
            return;
        }
        prepareAtIndex(0, 0, true);
    }

    public void toggleShuffle() {
        shuffleEnabled = !shuffleEnabled;
        if (queue.isEmpty()) {
            notifyListeners();
            return;
        }
        Song current = getCurrentSong();
        if (shuffleEnabled) {
            if (originalQueue.isEmpty()) {
                originalQueue.addAll(queue);
            }
            List<Song> rest = new ArrayList<Song>(queue.size());
            for (int i = 0; i < queue.size(); i++) {
                if (i != currentIndex) rest.add(queue.get(i));
            }
            Collections.shuffle(rest);
            queue.clear();
            if (current != null) {
                queue.add(current);
                currentIndex = 0;
            }
            queue.addAll(rest);
        } else if (!originalQueue.isEmpty()) {
            queue.clear();
            queue.addAll(originalQueue);
            int idx = 0;
            if (current != null) {
                for (int i = 0; i < queue.size(); i++) {
                    if (current.mediaId.equals(queue.get(i).mediaId)) {
                        idx = i;
                        break;
                    }
                }
            }
            currentIndex = idx;
        }
        saveResumeQueue();
        saveResumePoint();
        notifyListeners();
    }
    public long getCurrentPositionMs() {
        if (mediaPlayer != null && isPrepared) {
            try {
                long pos = mediaPlayer.getCurrentPosition();
                if (pos >= 0L) cachedPositionMs = pos;
            } catch (Throwable ignored) {
            }
        }
        return cachedPositionMs;
    }

    public long getDurationMs() {
        if (mediaPlayer != null && isPrepared) {
            try {
                long dur = mediaPlayer.getDuration();
                if (dur > 0L) cachedDurationMs = dur;
            } catch (Throwable ignored) {
            }
        }
        return cachedDurationMs;
    }

    public void play() {
        if (queue.isEmpty() || currentIndex < 0) return;
        if (headphonesOnly && !AudioOutputs.hasExternalOutput(this)) {
            showSpeakerBlockedToast();
            return;
        }
        if (!isPrepared) {
            prepareAtIndex(currentIndex, pendingSeekMs, true);
            return;
        }
        if (mediaPlayer != null) {
            if (!requestAudioFocus()) return;
            try {
                mediaPlayer.setVolume(1.0f, 1.0f);
                mediaPlayer.start();
                isPlaying = true;
                pausedByTransientFocus = false;
                bindEqualizer();
                startForegroundCompat();
                notifyListeners();
            } catch (Throwable ignored) {
            }
        }
    }

    public void pause() {
        pausedByTransientFocus = false;
        pauseInternal(true);
    }

    private void pauseInternal(boolean abandonFocus) {
        if (mediaPlayer != null && isPrepared) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.pause();
                }
                cachedPositionMs = mediaPlayer.getCurrentPosition();
            } catch (Throwable ignored) {
            }
        }
        pendingAutoPlay = false;
        isPlaying = false;
        if (abandonFocus) abandonAudioFocus();
        saveResumePoint();
        stopForeground(false);
        updateNotification();
        notifyListeners();
    }

    public void skipToNext() {
        if (queue.isEmpty()) return;
        int next = currentIndex + 1;
        if (next >= queue.size()) {
            next = 0;
        }
        boolean autoPlay = isPlaying || pendingAutoPlay;
        if (autoPlay && headphonesOnly && !AudioOutputs.hasExternalOutput(this)) {
            showSpeakerBlockedToast();
            autoPlay = false;
        }
        prepareAtIndex(next, 0, autoPlay);
    }

    public void skipToPrevious() {
        if (queue.isEmpty()) return;
        if (getCurrentPositionMs() > 3000L) {
            seekTo(0L);
            return;
        }
        int prev = currentIndex - 1;
        if (prev < 0) prev = queue.size() - 1;
        boolean autoPlay = isPlaying || pendingAutoPlay;
        if (autoPlay && headphonesOnly && !AudioOutputs.hasExternalOutput(this)) {
            showSpeakerBlockedToast();
            autoPlay = false;
        }
        prepareAtIndex(prev, 0, autoPlay);
    }

    public void seekTo(long positionMs) {
        if (positionMs < 0L) positionMs = 0L;
        if (cachedDurationMs > 0L && positionMs > cachedDurationMs) {
            positionMs = cachedDurationMs;
        }
        cachedPositionMs = positionMs;
        if (isPrepared && mediaPlayer != null) {
            try {
                mediaPlayer.seekTo((int) positionMs);
                saveResumePoint();
            } catch (Throwable ignored) {
            }
        } else {
            pendingSeekMs = (int) positionMs;
        }
        notifyListeners();
    }

    public void toggleRepeatMode() {
        if (repeatMode == REPEAT_OFF) repeatMode = REPEAT_ONE;
        else if (repeatMode == REPEAT_ONE) repeatMode = REPEAT_ALL;
        else repeatMode = REPEAT_OFF;
        notifyListeners();
    }

    private void prepareAtIndex(int index, int startMs, boolean autoPlay) {
        if (index < 0 || index >= queue.size()) return;
        currentIndex = index;
        final Song song = queue.get(index);
        isPrepared = false;
        isPlaying = false;
        pendingAutoPlay = autoPlay;
        pendingSeekMs = startMs;
        cachedPositionMs = startMs;
        cachedDurationMs = song.durationMs;

        releaseMediaPlayer();
        saveResumePoint();
        if (!autoPlay) refreshIdleNotification();
        notifyListeners();

        try {
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mediaPlayer.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            mediaPlayer.setDataSource(this, song.contentUri);
            mediaPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    if (mp != mediaPlayer) return;
                    isPrepared = true;
                    try {
                        int d = mp.getDuration();
                        if (d > 0) cachedDurationMs = d;
                    } catch (Throwable ignored) {
                    }
                    if (pendingSeekMs > 0) {
                        try {
                            mp.seekTo(pendingSeekMs);
                            cachedPositionMs = pendingSeekMs;
                        } catch (Throwable ignored) {
                        }
                        pendingSeekMs = 0;
                    }
                    bindEqualizer();
                    if (pendingAutoPlay) {
                        if (headphonesOnly && !AudioOutputs.hasExternalOutput(PlaybackService.this)) {
                            pendingAutoPlay = false;
                            showSpeakerBlockedToast();
                        } else if (requestAudioFocus()) {
                            try {
                                mp.start();
                                isPlaying = true;
                                startForegroundCompat();
                            } catch (Throwable ignored) {
                            }
                        }
                        if (!isPlaying) refreshIdleNotification();
                    }
                    notifyListeners();
                }
            });
            mediaPlayer.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    if (mp != mediaPlayer) return;
                    handleTrackCompletion();
                }
            });
            mediaPlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    boolean wanted = pendingAutoPlay || isPlaying;
                    isPrepared = false;
                    isPlaying = false;
                    pendingAutoPlay = false;
                    if (wanted) {
                        abandonAudioFocus();
                        stopForeground(false);
                        updateNotification();
                        showPlayFailedToast();
                    }
                    notifyListeners();
                    return true;
                }
            });
            mediaPlayer.prepareAsync();
        } catch (Throwable t) {
            isPrepared = false;
            isPlaying = false;
            pendingAutoPlay = false;
            if (autoPlay) {
                abandonAudioFocus();
                stopForeground(false);
                updateNotification();
                showPlayFailedToast();
            }
            notifyListeners();
        }
    }

    /** The primary storage went away (USB storage, eject): drop the player, keep the queue and position. */
    public void releaseForStorageLoss() {
        if (mediaPlayer == null && !isPlaying) return;
        long pos = getCurrentPositionMs();
        pauseInternal(true);
        releaseMediaPlayer();
        isPrepared = false;
        pendingSeekMs = (int) pos;
        cachedPositionMs = pos;
        notifyListeners();
    }

    private void handleTrackCompletion() {
        if (sleepAtEndOfTrack) {
            clearSleepTimer();
            if (currentIndex + 1 < queue.size()) {
                prepareAtIndex(currentIndex + 1, 0, false);
            } else {
                seekTo(0L);
                pause();
            }
            return;
        }
        if (repeatMode == REPEAT_ONE) {
            if (isPrepared && mediaPlayer != null) {
                try {
                    mediaPlayer.seekTo(0);
                    cachedPositionMs = 0L;
                    mediaPlayer.start();
                    isPlaying = true;
                    saveResumePoint();
                    notifyListeners();
                    return;
                } catch (Throwable ignored) {
                }
            }
            prepareAtIndex(currentIndex, 0, true);
            return;
        }
        if (currentIndex + 1 < queue.size()) {
            prepareAtIndex(currentIndex + 1, 0, true);
        } else if (repeatMode == REPEAT_ALL && !queue.isEmpty()) {
            prepareAtIndex(0, 0, true);
        } else {
            isPlaying = false;
            cachedPositionMs = 0L;
            abandonAudioFocus();
            saveResumePoint();
            stopForeground(false);
            updateNotification();
            notifyListeners();
        }
    }

    private boolean requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= 8 && audioFocusHelper != null) {
            return ((AudioFocusHelper) audioFocusHelper).requestFocus();
        }
        return true;
    }

    private void abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= 8 && audioFocusHelper != null) {
            ((AudioFocusHelper) audioFocusHelper).abandonFocus();
        }
    }

    private void bindEqualizer() {
        if (Build.VERSION.SDK_INT >= 9 && equalizerHelper != null && mediaPlayer != null) {
            int sessionId = EqualizerHelper.getAudioSessionId(mediaPlayer);
            if (sessionId != 0) {
                ((EqualizerHelper) equalizerHelper).bind(sessionId);
                applyEqToBoundSession();
            }
        }
    }

    private void applyEqToBoundSession() {
        if (Build.VERSION.SDK_INT >= 9 && equalizerHelper != null) {
            ((EqualizerHelper) equalizerHelper).apply(eqEnabled, eqPreset, eqCustomLevels);
        }
    }

    private Map<Integer, Integer> parseBandLevels(String jsonStr) {
        if (jsonStr == null || jsonStr.length() == 0) return Collections.emptyMap();
        Map<Integer, Integer> map = new HashMap<Integer, Integer>();
        try {
            JSONObject obj = new JSONObject(jsonStr);
            java.util.Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                map.put(Integer.parseInt(k), obj.getInt(k));
            }
        } catch (Throwable ignored) {
        }
        return map;
    }

    private void saveResumeQueue() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < queue.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(queue.get(i).mediaId);
        }
        settingsStore.saveResumeQueueIds(sb.toString());
    }

    public void saveResumePoint() {
        if (queue.isEmpty() || currentIndex < 0) return;
        long pos = getCurrentPositionMs();
        if (pos < 0L) pos = 0L;
        settingsStore.saveResumePoint(currentIndex, pos);
    }

    private void restoreLastQueueAsync() {
        if (!settingsStore.getResumeEnabled()) return;
        final String rawIds = settingsStore.getResumeQueueIds();
        if (rawIds == null || rawIds.trim().length() == 0) return;
        final int savedIndex = settingsStore.getResumeIndex();
        final long savedPos = settingsStore.getResumePositionMs();

        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                String[] parts = rawIds.split(",");
                final List<String> ids = new ArrayList<String>(parts.length);
                for (int i = 0; i < parts.length; i++) {
                    String s = parts[i].trim();
                    if (s.length() > 0) ids.add(s);
                }
                if (ids.isEmpty()) return;
                final List<Song> loaded = MediaScanner.getAudioFilesByIds(PlaybackService.this, ids);
                if (loaded.isEmpty()) return;

                String targetId = (savedIndex >= 0 && savedIndex < ids.size()) ? ids.get(savedIndex) : null;
                int resolvedIndex = 0;
                long resolvedPos = 0L;
                if (targetId != null) {
                    for (int i = 0; i < loaded.size(); i++) {
                        if (targetId.equals(loaded.get(i).mediaId)) {
                            resolvedIndex = i;
                            resolvedPos = savedPos > 0L ? savedPos : 0L;
                            break;
                        }
                    }
                }
                final int finalIdx = resolvedIndex;
                final int finalPos = (int) resolvedPos;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!queue.isEmpty()) return; // User already started playing something
                        queue.addAll(loaded);
                        prepareAtIndex(finalIdx, finalPos, false);
                    }
                });
            }
        });
    }

    private void showSpeakerBlockedToast() {
        Strings strings = Strings.forCode(languageCode);
        Toast.makeText(this, strings.headphonesOnlyBlocked, Toast.LENGTH_SHORT).show();
    }

    private void showPlayFailedToast() {
        Strings strings = Strings.forCode(languageCode);
        String text = AppState.isPrimaryStorageReadable() ? strings.playFailed : strings.sdCardUnavailable;
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    private void startForegroundCompat() {
        Notification n = buildNotification();
        if (n != null) {
            try {
                startForeground(NOTIF_ID, n);
                notificationShown = true;
            } catch (Throwable ignored) {
            }
        }
    }

    /** The song changed but is not playing. Does nothing before the first notification (queue restored at startup). */
    private void refreshIdleNotification() {
        if (!notificationShown) return;
        stopForeground(false);
        updateNotification();
    }

    private void updateNotification() {
        if (getCurrentSong() == null) return;
        Notification n = buildNotification();
        if (n != null) {
            try {
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) {
                    nm.notify(NOTIF_ID, n);
                    notificationShown = true;
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private Notification buildNotification() {
        Song song = getCurrentSong();
        String title = song != null ? song.title : "Mataoto Lite";
        String artist = song != null ? song.artist : "";

        Intent launch = new Intent(this, MainActivity.class);
        launch.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE; // constant, inlined at compile time
        }
        PendingIntent contentIntent = PendingIntent.getActivity(this, 0, launch, piFlags);

        if (Build.VERSION.SDK_INT >= 11) {
            return Api11NotificationHelper.build(this, title, artist, isPlaying, contentIntent, piFlags);
        }

        Notification n = new Notification();
        n.icon = R.drawable.ic_launcher;
        n.tickerText = title;
        n.when = System.currentTimeMillis();
        n.flags |= Notification.FLAG_ONGOING_EVENT | Notification.FLAG_NO_CLEAR;
        n.contentIntent = contentIntent;
        RemoteViews rv = new RemoteViews(getPackageName(), R.layout.notification_legacy);
        rv.setTextViewText(R.id.notif_title, title);
        rv.setTextViewText(R.id.notif_artist, artist);
        n.contentView = rv;
        return n;
    }

    @TargetApi(11)
    private static final class Api11NotificationHelper {
        @SuppressWarnings("deprecation")
        static Notification build(
                Context context,
                String title,
                String artist,
                boolean playing,
                PendingIntent contentIntent,
                int piFlags
        ) {
            // Android 5.0 and newer draw only the shape of this icon, so the app icon would be a blank square.
            int smallIcon = Build.VERSION.SDK_INT >= 21
                    ? R.drawable.ic_stat_mataotolite : R.drawable.ic_launcher;
            Notification.Builder b = new Notification.Builder(context)
                    .setSmallIcon(smallIcon)
                    .setContentTitle(title)
                    .setContentText(artist)
                    .setOngoing(playing)
                    .setContentIntent(contentIntent);
            if (Build.VERSION.SDK_INT >= 26) {
                Api26NotificationHelper.setChannelId(b);
            }
            if (Build.VERSION.SDK_INT >= 16) {
                return Api16NotificationHelper.buildWithActions(context, b, playing, piFlags);
            }
            return b.getNotification();
        }
    }

    @TargetApi(16)
    private static final class Api16NotificationHelper {
        @SuppressWarnings("deprecation")
        static Notification buildWithActions(
                Context context,
                Notification.Builder b,
                boolean playing,
                int piFlags
        ) {
            PendingIntent prevPi = serviceAction(context, ACTION_PREV, 1, piFlags);
            PendingIntent playPi = serviceAction(context, ACTION_TOGGLE_PLAY, 2, piFlags);
            PendingIntent nextPi = serviceAction(context, ACTION_NEXT, 3, piFlags);
            b.addAction(android.R.drawable.ic_media_previous, "Prev", prevPi);
            b.addAction(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                    playing ? "Pause" : "Play", playPi);
            b.addAction(android.R.drawable.ic_media_next, "Next", nextPi);
            b.setPriority(Notification.PRIORITY_LOW);
            return b.build();
        }

        private static PendingIntent serviceAction(Context ctx, String action, int code, int flags) {
            Intent i = new Intent(ctx, PlaybackService.class);
            i.setAction(action);
            return PendingIntent.getService(ctx, code, i, flags);
        }
    }

    @TargetApi(26)
    private static final class Api26NotificationHelper {
        static void ensureChannel(Context context) {
            try {
                NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
                    NotificationChannel ch = new NotificationChannel(
                            CHANNEL_ID, "Playback", NotificationManager.IMPORTANCE_LOW);
                    ch.setShowBadge(false);
                    nm.createNotificationChannel(ch);
                }
            } catch (Throwable ignored) {
            }
        }

        static void setChannelId(Notification.Builder b) {
            try {
                b.setChannelId(CHANNEL_ID);
            } catch (Throwable ignored) {
            }
        }
    }

    private void releaseMediaPlayer() {
        if (mediaPlayer != null) {
            try {
                mediaPlayer.reset();
            } catch (Throwable ignored) {
            }
            try {
                mediaPlayer.release();
            } catch (Throwable ignored) {
            }
            mediaPlayer = null;
        }
        isPrepared = false;
    }

    @Override
    public void onDestroy() {
        saveResumePoint();
        if (sleepTimerRunnable != null) {
            mainHandler.removeCallbacks(sleepTimerRunnable);
            sleepTimerRunnable = null;
        }
        if (stopOutputWatcher != null) {
            stopOutputWatcher.run();
            stopOutputWatcher = null;
        }
        if (noisyReceiverRegistered) {
            try {
                unregisterReceiver(noisyReceiver);
            } catch (Throwable ignored) {
            }
            noisyReceiverRegistered = false;
        }
        if (screenOffReceiverRegistered) {
            try {
                unregisterReceiver(screenOffReceiver);
            } catch (Throwable ignored) {
            }
            screenOffReceiverRegistered = false;
        }
        abandonAudioFocus();
        if (Build.VERSION.SDK_INT >= 9 && equalizerHelper != null) {
            ((EqualizerHelper) equalizerHelper).release();
            equalizerHelper = null;
        }
        releaseMediaPlayer();
        bgExecutor.shutdownNow();
        super.onDestroy();
    }
}
