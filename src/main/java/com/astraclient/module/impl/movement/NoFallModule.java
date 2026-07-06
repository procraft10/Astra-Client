package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.IntSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.registry.tag.FluidTags;

public final class NoFallModule extends Module {
    public enum Mode { PACKET, NCP, POSITION }

    private final EnumSetting<Mode> mode = setting(new EnumSetting<>("Mode", Mode.PACKET, Mode.class, "NoFall mode"));
    private final IntSetting fallDistance = setting(new IntSetting("Fall Distance", 3, 1, 10, 1, "Minimum fall distance before activating"));

    public NoFallModule() {
        super("NoFall", "Prevents fall damage by spoofing ground state.", Category.MOVEMENT);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;
        if (client.player.isCreative() || client.player.isSpectator()) return;
        if (client.player.isGliding()) return;
        if (client.player.isTouchingWater() || client.player.isInLava()) return;
        if (client.player.isOnGround()) return;
        if (client.player.getVelocity().y >= 0) return;

        double fd = client.player.fallDistance;
        if (fd < fallDistance.get()) return;

        double y = client.player.getY();
        boolean hc = client.player.horizontalCollision;

        switch (mode.get()) {
            case PACKET -> {
                client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.OnGroundOnly(true, hc));
            }
            case NCP -> {
                client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(
                    client.player.getX(), y + 0.1, client.player.getZ(), true, hc));
                client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(
                    client.player.getX(), y, client.player.getZ(), false, hc));
            }
            case POSITION -> {
                client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(
                    client.player.getX(), y, client.player.getZ(), true, hc));
            }
        }

        client.player.fallDistance = 0;
    }
}
