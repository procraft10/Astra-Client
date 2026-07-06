package com.astraclient.module.impl.misc;

import com.astraclient.AstraClient;
import com.astraclient.client.RadioService;
import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.IntSetting;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RadioModule extends Module {
    private static final Logger LOGGER = LoggerFactory.getLogger("Astra Radio");

    private final IntSetting volumeSetting = setting(new IntSetting("Volume", 50, 0, 100, "Volume level for background radio music"));

    private String lastVolumeTooltip = "";

    public RadioModule() {
        super("Radio", "Plays background music persistently", Category.MISC);
    }

    @Override
    protected void onEnable(MinecraftClient client) {
        RadioService radio = RadioService.getInstance();
        radio.setVolume(volumeSetting.get() / 100.0f);
        radio.start();
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        RadioService.getInstance().stop();
    }

    @Override
    public void tick(MinecraftClient client) {
        RadioService radio = RadioService.getInstance();
        float newVol = volumeSetting.get() / 100.0f;
        if (Math.abs(radio.getVolume() - newVol) > 0.005f) {
            radio.setVolume(newVol);
        }
    }

    public String getString() {
        RadioService radio = RadioService.getInstance();
        if (radio.isPlaying()) {
            return "Playing: " + radio.getNowPlaying();
        }
        return "Stopped";
    }

    public boolean isPlaying() {
        return RadioService.getInstance().isPlaying();
    }
}
