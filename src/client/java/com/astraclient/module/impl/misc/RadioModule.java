package com.astraclient.module.impl.misc;

import com.astraclient.gui.HudRenderer;
import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class RadioModule extends Module {
    private static final String[] TRACK_KEYS = {
        "radio.track_00", "radio.track_01", "radio.track_02", "radio.track_03",
        "radio.track_04", "radio.track_05", "radio.track_06"
    };
    private static final String[] TRACK_NAMES = {
        "slugslimeremix",
        "2026-06-07 18-52-30", "2026-06-07 18-56-08", "2026-06-07 19-01-47",
        "2026-06-07 19-03-46", "2026-06-07 19-08-10", "2026-06-07 19-13-51"
    };

    private final NumberSetting volume = setting(new NumberSetting("Volume", 50, 0, 100, 1));

    private List<Integer> order;
    private int cursor;
    private SoundInstance current;
    private double prevVol;

    public RadioModule() {
        super("Radio", "Plays shuffled music from the Astra playlist.", Category.MISC);
    }

    @Override
    protected void onEnable(MinecraftClient client) {
        order = new ArrayList<>();
        for (int i = 0; i < TRACK_KEYS.length; i++) order.add(i);
        Collections.shuffle(order);
        cursor = -1;
        prevVol = volume.get();
        playNext(client);
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        if (current != null) client.getSoundManager().stop(current);
        current = null;
        order = null;
        HudRenderer.setNowPlaying(null);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (current == null || order == null) return;

        double vol = volume.get();
        if (vol != prevVol) {
            prevVol = vol;
            if (current != null) {
                client.getSoundManager().stop(current);
                playCurrent(client);
            }
        }

        if (!client.getSoundManager().isPlaying(current)) {
            playNext(client);
        }
    }

    private void playNext(MinecraftClient client) {
        cursor = (cursor + 1) % order.size();
        playCurrent(client);
    }

    private void playCurrent(MinecraftClient client) {
        int idx = order.get(cursor);
        Identifier id = Identifier.of("astra-client", TRACK_KEYS[idx]);
        float vol = (float) (prevVol / 100.0);

        current = new PositionedSoundInstance(
            id, SoundCategory.MASTER, vol, 1.0f,
            SoundInstance.createRandom(), false, 0,
            SoundInstance.AttenuationType.NONE, 0.0, 0.0, 0.0, false
        );
        client.getSoundManager().play(current);

        HudRenderer.setNowPlaying(TRACK_NAMES[idx]);
    }
}