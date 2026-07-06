package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;

public final class HClipModule extends Module {
    private final NumberSetting clipDistance = setting(new NumberSetting("Clip distance", 3.0, -20.0, 20.0, 0.5));

    public HClipModule() {
        super("HClip", "Teleports you horizontally with server sync.", Category.MOVEMENT);
    }

    @Override
    protected void onEnable(MinecraftClient client) {
        if (client.player == null) return;

        double yaw = Math.toRadians(client.player.getYaw());
        double x = client.player.getX() - Math.sin(yaw) * clipDistance.get();
        double z = client.player.getZ() + Math.cos(yaw) * clipDistance.get();

        client.player.setPosition(x, client.player.getY(), z);

        client.player.sendMessage(
            net.minecraft.text.Text.literal("[Astra] HClipped " + String.format("%.1f", clipDistance.get()) + " blocks"),
            false
        );

        setEnabled(false);
    }
}
