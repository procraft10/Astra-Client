package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public final class HClipModule extends Module {
    private final NumberSetting clipDistance = setting(new NumberSetting("Clip distance", 3.0, -20.0, 20.0, 0.5, "Horizontal distance in blocks to teleport"));
    private final BoolSetting blink = setting(new BoolSetting("Blink", false, "Blink for the distance instead of teleporting (delays then clips)"));

    private static HClipModule instance;

    public static HClipModule getInstance() { return instance; }

    private boolean blinkActive;
    private double startX, startZ, targetX, targetZ, stepX, stepZ;
    private int totalTicks, currentTick;
    private final List<PlayerMoveC2SPacket> chokedPackets = new ArrayList<>();

    public void setDistance(double d) { clipDistance.set(d); }
    public void setBlink(boolean b) { blink.set(b); }
    public boolean blinkEnabled() { return blinkActive; }

    public HClipModule() {
        super("HClip", "Teleports you horizontally with server sync.", Category.MOVEMENT);
        instance = this;
    }

    public void cancelBlink() {
        if (blinkActive) {
            blinkActive = false;
            chokedPackets.clear();
            setEnabled(false);
        }
    }

    public boolean shouldCancel(PlayerMoveC2SPacket packet) {
        if (!blinkActive) return false;
        synchronized (chokedPackets) { chokedPackets.add(packet); }
        return true;
    }

    @Override
    protected void onEnable(MinecraftClient client) {
        if (client.player == null) return;
        chokedPackets.clear();

        double yawRad = Math.toRadians(client.player.getYaw());
        double x = client.player.getX() - Math.sin(yawRad) * clipDistance.get();
        double z = client.player.getZ() + Math.cos(yawRad) * clipDistance.get();

        if (blink.get()) {
            startX = client.player.getX();
            startZ = client.player.getZ();
            targetX = x;
            targetZ = z;
            double dist = Math.sqrt((targetX - startX) * (targetX - startX) + (targetZ - startZ) * (targetZ - startZ));
            totalTicks = Math.max(1, (int) (dist / 4.317 * 20));
            stepX = (targetX - startX) / totalTicks;
            stepZ = (targetZ - startZ) / totalTicks;
            currentTick = 0;
            blinkActive = true;
            client.player.sendMessage(
                Text.literal("[Astra] HClip blink queued " + String.format("%.1f", clipDistance.get()) + " blocks (" + totalTicks + " ticks) (.hclip blink cancel to cancel)"),
                false
            );
        } else {
            client.player.setPosition(x, client.player.getY(), z);
            client.player.sendMessage(
                Text.literal("[Astra] HClipped " + String.format("%.1f", clipDistance.get()) + " blocks"),
                false
            );
            setEnabled(false);
        }
    }

    @Override
    public void tick(MinecraftClient client) {
        if (!blinkActive || client.player == null) return;

        currentTick++;
        double progress = (double) currentTick / totalTicks;
        if (progress > 1.0) progress = 1.0;

        double px = startX + stepX * currentTick;
        double pz = startZ + stepZ * currentTick;
        double py = client.player.getY();
        boolean onGround = client.player.isOnGround();

        // Silently walk: send packet AND update local position each tick
        client.player.networkHandler.sendPacket(
            new PlayerMoveC2SPacket.PositionAndOnGround(px, py, pz, onGround, true)
        );
        client.player.setPosition(px, py, pz);

        if (currentTick >= totalTicks) {
            blinkActive = false;
            dumpPackets(client);
            setEnabled(false);
        }
    }

    private void dumpPackets(MinecraftClient client) {
        synchronized (chokedPackets) {
            if (client.player != null && client.player.networkHandler != null) {
                for (PlayerMoveC2SPacket p : chokedPackets) {
                    client.player.networkHandler.sendPacket(p);
                }
            }
            chokedPackets.clear();
        }
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        if (blinkActive) {
            blinkActive = false;
            chokedPackets.clear();
        }
    }
}
