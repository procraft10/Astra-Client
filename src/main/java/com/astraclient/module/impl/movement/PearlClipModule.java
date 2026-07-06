package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.util.Hand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.text.Text;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.client.MinecraftClient;

public final class PearlClipModule extends Module {
    private final NumberSetting clipDistance = setting(new NumberSetting("Clip distance", 5.0, 1.0, 50.0, 1.0, "Vertical offset to teleport after pearl lands"));
    private final NumberSetting landingTimeout = setting(new NumberSetting("Landing timeout", 6.0, 1.0, 20.0, 1.0, "Seconds to wait before pearl clip times out"));

    private boolean active;
    private boolean throwNextTick;
    private long activationTime;
    private double originX, originY, originZ;
    private Entity trackedPearl;

    public void setDistance(double d) { clipDistance.set(d); }

    public PearlClipModule() {
        super("PearlClip", "Teleports you to your pearl landing position.", Category.MOVEMENT);
    }

    @Override
    protected void onEnable(MinecraftClient client) {
        if (client.player == null) return;

        this.originX = client.player.getX();
        this.originY = client.player.getY();
        this.originZ = client.player.getZ();

        client.player.setPitch(90.0f);

        this.active = true;
        this.throwNextTick = true;
        this.activationTime = System.currentTimeMillis();
        this.trackedPearl = null;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (!active || client.player == null || client.world == null) return;

        if (throwNextTick) {
            client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
            throwNextTick = false;
            return;
        }

        long elapsed = System.currentTimeMillis() - this.activationTime;
        if (elapsed > (long) (landingTimeout.get() * 1000)) {
            client.player.sendMessage(Text.literal("[Astra] \u00a7cPearlClip timed out."), false);
            this.active = false;
            setEnabled(false);
            return;
        }

        if (trackedPearl == null) {
            for (Entity entity : client.world.getEntities()) {
                if (!entity.isRemoved() && entity instanceof EnderPearlEntity) {
                    trackedPearl = entity;
                    break;
                }
            }
        }

        if (trackedPearl != null && trackedPearl.isRemoved()) {
            double teleX = this.originX;
            double teleY = this.originY + clipDistance.get();
            double teleZ = this.originZ;
            client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(teleX, teleY, teleZ, true, true));
            client.player.setPosition(teleX, teleY, teleZ);
            client.player.sendMessage(Text.literal("[Astra] PearlClip vertical success: " + String.format("%.1f", clipDistance.get()) + " blocks"), false);
            this.active = false;
            trackedPearl = null;
            setEnabled(false);
        }
    }
}
