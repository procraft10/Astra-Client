package com.astraclient.module.impl.misc;

import com.astraclient.AstraClient;
import com.astraclient.module.Category;
import com.astraclient.module.Module;
import net.minecraft.class_1109;
import net.minecraft.class_1113;
import net.minecraft.class_1144;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_3414;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RadioModule extends Module {
    private static final Logger LOGGER = LoggerFactory.getLogger("Astra Radio");
    private static final String[] TRACK_IDS = {
        "radio.track_00", "radio.track_01", "radio.track_02", "radio.track_03",
        "radio.track_04", "radio.track_05", "radio.track_06"
    };
    private static final String[] TRACK_NAMES = {
        "slugslimeremix.ogg", "track2.ogg", "track3.ogg", "track4.ogg",
        "track5.ogg", "track6.ogg", "track7.ogg"
    };

    private final List<Integer> playlist = new ArrayList<>();
    private int currentIndex = -1;
    private class_1113 currentInstance;
    private boolean playing;
    private float volume = 0.5f;
    private String nowPlaying = "";
    private int nowPlayingTimer = 0;

    public RadioModule() {
        super("Radio", "Plays background music", Category.MISC);
    }

    @Override
    protected void onEnable(class_310 client) {
        buildPlaylist();
        currentIndex = 0;
        playCurrent(client);
    }

    @Override
    protected void onDisable(class_310 client) {
        stopCurrent(client);
        playing = false;
        nowPlaying = "";
        nowPlayingTimer = 0;
    }

    @Override
    public void tick(class_310 client) {
        if (nowPlayingTimer > 0) {
            nowPlayingTimer--;
            if (nowPlayingTimer <= 0) {
                nowPlaying = "";
            }
        }

        if (!playing || currentInstance == null) return;

        class_1144 soundManager = client.field_1727;
        if (soundManager == null) return;

        boolean isDone = !soundManager.method_4877(currentInstance);

        if (isDone) {
            LOGGER.info("[Radio] Finished: {}", nowPlaying);
            stopCurrent(client);
            nextTrack(client);
        }
    }

    private void buildPlaylist() {
        playlist.clear();
        for (int i = 0; i < TRACK_IDS.length; i++) {
            playlist.add(i);
        }
        Collections.shuffle(playlist);
        currentIndex = -1;
    }

    private void playCurrent(class_310 client) {
        if (currentIndex < 0 || currentIndex >= playlist.size()) {
            buildPlaylist();
            currentIndex = 0;
        }

        int track = playlist.get(currentIndex);
        class_2960 trackId = class_2960.method_60655("astra-client", TRACK_IDS[track]);
        class_3414 soundEvent = class_3414.method_47908(trackId);

        currentInstance = class_1109.method_4759(soundEvent, volume);
        class_1144 soundManager = client.field_1727;
        if (soundManager != null) {
            soundManager.method_4873(currentInstance);
            playing = true;
            nowPlaying = TRACK_NAMES[track];
            nowPlayingTimer = 100;
            LOGGER.info("[Radio] Started: {}", nowPlaying);
        }
    }

    private void stopCurrent(class_310 client) {
        if (currentInstance != null) {
            class_1144 soundManager = client.field_1727;
            if (soundManager != null) {
                soundManager.method_4870(currentInstance);
            }
            currentInstance = null;
        }
        playing = false;
    }

    private void nextTrack(class_310 client) {
        currentIndex++;
        if (currentIndex >= playlist.size()) {
            buildPlaylist();
            currentIndex = 0;
        }
        playCurrent(client);
    }

    public String getNowPlaying() {
        return nowPlaying;
    }

    public boolean isPlaying() {
        return playing;
    }
}
