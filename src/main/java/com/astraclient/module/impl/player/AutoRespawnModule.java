package com.astraclient.module.impl.player;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.IntSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;

public final class AutoRespawnModule extends Module {
    private final IntSetting delay = setting(new IntSetting("Delay", 0, 0, 100, "Tick delay before auto-respawning"));
    private int timer;

    public AutoRespawnModule() {
        super("AutoRespawn", "Automatically respawns after death.", Category.PLAYER);
    }

    @Override
    public void onEnable(MinecraftClient client) {
        timer = 0;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;

        if (!(client.currentScreen instanceof DeathScreen)) {
            timer = 0;
            return;
        }

        int d = delay.get();
        if (d <= 0) {
            respawn(client);
            return;
        }

        timer++;
        if (timer >= d) {
            respawn(client);
        }
    }

    private void respawn(MinecraftClient client) {
        client.player.requestRespawn();
        client.setScreen(null);
        timer = 0;
    }
}
