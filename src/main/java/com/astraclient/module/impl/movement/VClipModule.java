package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.ModeSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

public final class VClipModule extends Module {
    private final ModeSetting clipMode = setting(new ModeSetting("Clip Mode", "Normal",
        new String[]{"Normal", "Lowest", "Highest"}, "Mode: Normal uses distance, Lowest goes to lowest block below, Highest goes to highest block above"));
    private final NumberSetting clipDistance = setting(new NumberSetting("Clip distance", 3.0, -20.0, 20.0, 0.5, "Vertical distance in blocks to teleport"));
    private final NumberSetting maxRange = setting(new NumberSetting("Max Range", 150.0, 10.0, 150.0, 5.0, "Maximum range to scan for Lowest/Highest modes"));
    private final BoolSetting avoidBedrock = setting(new BoolSetting("Avoid Bedrock", true, "Avoid standing on bedrock when scanning"));
    private final BoolSetting avoidVoid = setting(new BoolSetting("Avoid Void", true, "Avoid clipping into the void (below Y=0)"));
    private final BoolSetting blink = setting(new BoolSetting("Blink", false, "Blink for the distance instead of teleporting (delays then clips)"));

    private static VClipModule instance;

    public static VClipModule getInstance() { return instance; }

    private boolean blinkActive;
    private boolean goingUp;
    private double targetY;
    private int blinkTicks;
    private int maxBlinkTicks;
    private final List<PlayerMoveC2SPacket> chokedPackets = new ArrayList<>();

    public void setDistance(double d) { clipDistance.set(d); }
    public void setBlink(boolean b) { blink.set(b); }
    public void setClipMode(String mode) { clipMode.set(mode); }
    public boolean blinkEnabled() { return blinkActive; }

    public VClipModule() {
        super("VClip", "Teleports you vertically with server sync.", Category.MOVEMENT);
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

        double x = client.player.getX();
        double y;
        double z = client.player.getZ();
        String mode = clipMode.get();

        if (mode.equals("Lowest")) {
            y = findLowest(client);
        } else if (mode.equals("Highest")) {
            y = findHighest(client);
        } else {
            y = client.player.getY() + clipDistance.get();
        }

        if (blink.get() && mode.equals("Normal")) {
            targetY = y;
            goingUp = y >= client.player.getY();
            double dist = Math.abs(y - client.player.getY());
            maxBlinkTicks = Math.max(2, (int) (dist * 4));
            blinkTicks = 0;
            blinkActive = true;
            String dir = goingUp ? "up" : "down";
            client.player.sendMessage(
                Text.literal("[Astra] VClip blink queued " + String.format("%.1f", dist) + " blocks " + dir + " (.vclip blink cancel to cancel)"),
                false
            );
        } else {
            double startY = client.player.getY();
            double step = y >= startY ? 0.5 : -0.5;
            double currentY = startY;
            while (Math.abs(currentY - y) > 0.1) {
                currentY += step;
                if ((step > 0 && currentY > y) || (step < 0 && currentY < y)) {
                    currentY = y;
                }
                boolean onGround = step < 0 && Math.abs(currentY - y) < 0.1;
                client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(
                    client.player.getX(), currentY, client.player.getZ(), onGround, client.player.horizontalCollision));
            }
            client.player.setPosition(x, y, z);
            if (mode.equals("Normal")) {
                client.player.sendMessage(
                    Text.literal("[Astra] VClipped " + String.format("%.1f", clipDistance.get()) + " blocks"),
                    false
                );
            } else {
                String dir = mode.equals("Lowest") ? "down" : "up";
                client.player.sendMessage(
                    Text.literal("[Astra] VClipped to " + dir + " (" + String.format("%.1f", Math.abs(y - client.player.getY())) + " blocks)"),
                    false
                );
            }
            setEnabled(false);
        }
    }

    private double findLowest(MinecraftClient client) {
        double playerY = client.player.getY();
        double bottomY = avoidVoid.get() ? Math.max(client.world.getBottomY(), 0) : client.world.getBottomY();
        double range = maxRange.get();
        double foundY = playerY;
        boolean found = false;

        for (double y = playerY - 1.0; y >= playerY - range && y >= bottomY; y -= 1.0) {
            BlockPos pos = BlockPos.ofFloored(client.player.getX(), y, client.player.getZ());
            BlockState state = client.world.getBlockState(pos);
            if (state.isAir() || state.isReplaceable()) {
                BlockPos below = pos.down();
                BlockState belowState = client.world.getBlockState(below);
                if (belowState.isSolid() && (!avoidBedrock.get() || !belowState.isOf(Blocks.BEDROCK))) {
                    foundY = y;
                    found = true;
                }
            }
        }
        return found ? foundY + 0.5 : playerY;
    }

    private double findHighest(MinecraftClient client) {
        double playerY = client.player.getY();
        double topY = client.world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, (int) client.player.getX(), (int) client.player.getZ());
        double range = maxRange.get();
        double foundY = playerY;
        boolean found = false;

        for (double y = playerY + 1.0; y <= playerY + range && y <= topY; y += 1.0) {
            BlockPos pos = BlockPos.ofFloored(client.player.getX(), y, client.player.getZ());
            BlockState state = client.world.getBlockState(pos);
            if (state.isAir() || state.isReplaceable()) {
                BlockPos below = pos.down();
                BlockState belowState = client.world.getBlockState(below);
                if (belowState.isSolid() && (!avoidBedrock.get() || !belowState.isOf(Blocks.BEDROCK))) {
                    foundY = y;
                    found = true;
                }
            }
        }
        return found ? foundY + 0.5 : playerY;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (!blinkActive || client.player == null) return;

        blinkTicks++;
        double progress = Math.min(1.0, (double) blinkTicks / maxBlinkTicks);
        double startY = targetY - clipDistance.get();
        double currentY = startY + (targetY - startY) * progress;

        boolean onGround = goingUp ? false : (progress >= 1.0);

        client.player.networkHandler.sendPacket(
            new PlayerMoveC2SPacket.PositionAndOnGround(client.player.getX(), currentY, client.player.getZ(), onGround, true)
        );
        client.player.setPosition(client.player.getX(), currentY, client.player.getZ());

        if (blinkTicks >= maxBlinkTicks) {
            finish(client);
        }
    }

    private void finish(MinecraftClient client) {
        blinkActive = false;
        dumpPackets(client);
        setEnabled(false);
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
