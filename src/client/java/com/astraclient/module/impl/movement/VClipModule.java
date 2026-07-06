package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;

public final class VClipModule extends Module {
    private final NumberSetting clipDistance = setting(new NumberSetting("Clip distance", 3.0, -20.0, 20.0, 0.5));

    public VClipModule() {
        super("VClip", "Teleports you vertically with server sync.", Category.MOVEMENT);
    }

    @Override
    protected void onEnable(MinecraftClient client) {
        if (client.player == null) return;

        double x = client.player.getX();
        double y = client.player.getY() + clipDistance.get();
        double z = client.player.getZ();

        client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(x, y, z, true, true));
        client.player.setPosition(x, y, z);

        client.player.sendMessage(
            net.minecraft.text.Text.literal("[Astra] VClipped " + String.format("%.1f", clipDistance.get()) + " blocks"),
            false
        );

        setEnabled(false);
    }
}
