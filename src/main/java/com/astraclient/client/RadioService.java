package com.astraclient.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class RadioService {
    private static final Logger LOG = LoggerFactory.getLogger("Astra Radio");
    private static final RadioService INSTANCE = new RadioService();
    private static final float VOLUME_BOOST = 2.0f;
    private static final long EARLY_STOP_THRESHOLD_MS = 30_000;

    private static final String[] TRACK_IDS = {
        "radio.track_00", "radio.track_01", "radio.track_02", "radio.track_03",
        "radio.track_04", "radio.track_05", "radio.track_06"
    };
    private static final String[] TRACK_NAMES = {
        "Astra Track 1", "Astra Track 2", "Astra Track 3", "Astra Track 4",
        "Astra Track 5", "Astra Track 6", "Slug Slime Remix"
    };

    private final List<Integer> playlist = new ArrayList<>();
    private int currentIndex = -1;
    private SoundInstance currentInstance;
    private boolean playing;
    private float volume = 0.5f;
    private float lastVolumeApplied = 0.5f;
    private long trackStartTime;
    private String nowPlaying = "";
    private boolean naturalTransition;

    private long savedPositionMs;
    private long pendingSeekMs;
    private SeekableAudioStream currentStream;
    private long nowPlayingSince;
    private int sourcePointer;
    private long lastPlayTime;

    private RadioService() {}

    public static RadioService getInstance() {
        return INSTANCE;
    }

    public long getNowPlayingSince() {
        return nowPlayingSince;
    }

    public void start() {
        if (playing) return;
        if (playlist.isEmpty() || currentIndex < 0) {
            buildPlaylist();
            currentIndex = 0;
        }
        savedPositionMs = 0;
        pendingSeekMs = 0;
        lastVolumeApplied = volume;
        playCurrent();
    }

    public void stop() {
        if (currentInstance != null) {
            MinecraftClient client = MinecraftClient.getInstance();
            SoundManager soundManager = client.getSoundManager();
            if (soundManager != null) {
                soundManager.stop(currentInstance);
            }
        }
        playing = false;
        currentInstance = null;
        currentStream = null;
        sourcePointer = 0;
        nowPlaying = "";
        savedPositionMs = 0;
        pendingSeekMs = 0;
        currentIndex = -1;
        playlist.clear();
    }

    public void tick() {
        if (!playing || currentInstance == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        SoundManager soundManager = client.getSoundManager();
        if (soundManager == null) return;

        if (Math.abs(volume - lastVolumeApplied) > 0.005f) {
            saveCurrentPosition();
            soundManager.stop(currentInstance);
            currentInstance = null;
            currentStream = null;
            sourcePointer = 0;
            lastVolumeApplied = volume;
            playCurrent();
            return;
        }

        savedPositionMs = System.currentTimeMillis() - trackStartTime;
        boolean isDone = !soundManager.isPlaying(currentInstance);

        if (isDone) {
            long elapsed = savedPositionMs;
            // Sound engine may still be loading the track (elapsed < 1.5s)
            if (elapsed < 1500) {
                return;
            }
            if (elapsed < EARLY_STOP_THRESHOLD_MS && !naturalTransition) {
                LOG.info("[Astra Radio] Early stop at ~{}s, restarting", elapsed / 1000);
                saveCurrentPosition();
                currentInstance = null;
                currentStream = null;
                sourcePointer = 0;
                playCurrent();
            } else {
                LOG.info("[Astra Radio] Track finished: {} ({}s)", nowPlaying, elapsed / 1000);
                savedPositionMs = 0;
                pendingSeekMs = 0;
                naturalTransition = true;
                currentInstance = null;
                currentStream = null;
                sourcePointer = 0;
                nextTrack();
            }
        }
    }

    public void onSourceCreated(int pointer, Object source) {
        this.sourcePointer = pointer;
    }

    public void onStreamAttached(SeekableAudioStream stream) {
        this.currentStream = stream;
        if (pendingSeekMs > 0) {
            float sampleRate = stream.getFormat().getSampleRate();
            int samples = (int) (pendingSeekMs * sampleRate / 1000);
            stream.skipSamples(samples);
            LOG.info("[Astra Radio] Seeked to {}ms", pendingSeekMs);
            pendingSeekMs = 0;
            savedPositionMs = 0;
        }
    }

    public void setVolume(float vol) {
        this.volume = Math.max(0, Math.min(1, vol));
    }

    public float getVolume() {
        return volume;
    }

    public boolean isPlaying() {
        return playing;
    }

    public String getNowPlaying() {
        return nowPlaying;
    }

    public long getElapsedMs() {
        if (!playing) return savedPositionMs;
        return System.currentTimeMillis() - trackStartTime;
    }

    public int getCurrentTrackIndex() {
        return currentIndex >= 0 && currentIndex < playlist.size() ? playlist.get(currentIndex) : -1;
    }

    public int getCurrentPlaylistIndex() {
        return currentIndex;
    }

    public List<Integer> getPlaylist() {
        return Collections.unmodifiableList(playlist);
    }

    public void setState(int index, long positionMs, List<Integer> playlistState) {
        this.currentIndex = index;
        this.savedPositionMs = positionMs;
        this.pendingSeekMs = positionMs;
        this.playlist.clear();
        if (playlistState != null && !playlistState.isEmpty()) {
            this.playlist.addAll(playlistState);
        }
    }

    private void saveCurrentPosition() {
        savedPositionMs = System.currentTimeMillis() - trackStartTime;
    }

    private void buildPlaylist() {
        playlist.clear();
        for (int i = 0; i < TRACK_IDS.length; i++) {
            playlist.add(i);
        }
        Collections.shuffle(playlist);
        currentIndex = -1;
    }

    private void playCurrent() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (currentIndex < 0 || currentIndex >= playlist.size()) {
            int lastTrack = !playlist.isEmpty() ? playlist.get(playlist.size() - 1) : -1;
            buildPlaylist();
            if (lastTrack >= 0 && !playlist.isEmpty() && playlist.get(0) == lastTrack) {
                Collections.shuffle(playlist);
            }
            currentIndex = 0;
        }

        int track = playlist.get(currentIndex);
        Identifier trackId = Identifier.of("astra-client", TRACK_IDS[track]);
        SoundEvent soundEvent = SoundEvent.of(trackId);

        currentInstance = PositionedSoundInstance.master(soundEvent, 1.0f, 1.0f);
        pendingSeekMs = savedPositionMs;
        savedPositionMs = 0;

        SoundManager soundManager = client.getSoundManager();
        if (soundManager != null) {
            currentStream = null;
            naturalTransition = false;
            trackStartTime = System.currentTimeMillis();
            nowPlaying = TRACK_NAMES[track];
            nowPlayingSince = System.currentTimeMillis();

            soundManager.play(currentInstance);
            playing = true;
            LOG.info("[Astra Radio] playCurrent: {}", nowPlaying);
        }
    }

    private void nextTrack() {
        currentIndex++;
        if (currentIndex >= playlist.size()) {
            buildPlaylist();
            currentIndex = 0;
        }
        playCurrent();
    }
}