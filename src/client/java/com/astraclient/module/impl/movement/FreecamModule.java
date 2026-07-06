package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;

public final class FreecamModule extends Module {
    private final NumberSetting speed = setting(new NumberSetting("Speed", 1.0, 0.1, 5.0, 0.1));
    private double x, y, z;
    private float yaw, pitch;

    public FreecamModule() {
        super("Freecam", "Detaches camera from player.", Category.MOVEMENT);
    }

    @Override
    protected void onEnable(MinecraftClient client) {
        if (client.player != null) {
            this.x = client.player.getX();
            this.y = client.player.getY();
            this.z = client.player.getZ();
            this.yaw = client.player.getYaw();
            this.pitch = client.player.getPitch();
        }
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        if (client.player != null) {
            client.player.setPosition(this.x, this.y, this.z);
            client.player.setYaw(this.yaw);
            client.player.setPitch(this.pitch);
        }
    }
}
