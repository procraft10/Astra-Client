package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

public final class BlinkModule extends Module {
    private final IntSetting pulseDelay = setting(new IntSetting("Pulse delay", 0, 0, 60, "Ticks between automatic packet pulses (0 = disabled)"));
    private final BoolSetting renderTrail = setting(new BoolSetting("Render trail", true, "Renders a visual trail of blinked positions"));

    private final List<PlayerMoveC2SPacket> packets = new ArrayList<>();
    private final List<Vec3d> trail = new ArrayList<>();
    private int timer;
    private boolean sending;
    private long disableTime = -1;
    private boolean registered;
    private static BlinkModule instance;

    public BlinkModule() {
        super("Blink", "Cancels movement packets while enabled, then sends them on disable.", Category.MOVEMENT);
        instance = this;
    }

    public static BlinkModule getInstance() {
        return instance;
    }

    public boolean shouldCancel(PlayerMoveC2SPacket packet) {
        if (!enabled() || sending) return false;
        PlayerMoveC2SPacket prev = packets.isEmpty() ? null : packets.getLast();
        if (prev != null
            && packet.isOnGround() == prev.isOnGround()
            && packet.getYaw(0) == prev.getYaw(0)
            && packet.getPitch(0) == prev.getPitch(0)
            && packet.getX(0) == prev.getX(0)
            && packet.getY(0) == prev.getY(0)
            && packet.getZ(0) == prev.getZ(0)) return true;
        synchronized (packets) { packets.add(packet); }
        return true;
    }

    @Override
    public void onEnable(MinecraftClient client) {
        timer = 0;
        sending = false;
        packets.clear();
        trail.clear();
        if (client.player != null) {
            trail.add(new Vec3d(client.player.getX(), client.player.getY(), client.player.getZ()));
        }
        disableTime = -1;
        if (!registered) {
            WorldRenderEvents.BEFORE_DEBUG_RENDER.register(this::onWorldRender);
            registered = true;
        }
    }

    @Override
    public void onDisable(MinecraftClient client) {
        dumpPackets(client, true);
        disableTime = System.currentTimeMillis();
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) return;

        if (pulseDelay.get() > 0) {
            timer++;
            if (timer >= pulseDelay.get()) {
                dumpPackets(client, true);
                onEnable(client);
                return;
            }
        }

        if (renderTrail.get()) {
            Vec3d pos = new Vec3d(client.player.getX(), client.player.getY(), client.player.getZ());
            Vec3d last = trail.isEmpty() ? null : trail.getLast();
            if (last == null || last.squaredDistanceTo(pos) > 0.01) {
                trail.add(pos);
            }
        }
    }

    private void dumpPackets(MinecraftClient client, boolean send) {
        sending = true;
        synchronized (packets) {
            if (send && client.player != null && client.player.networkHandler != null) {
                for (PlayerMoveC2SPacket p : packets) {
                    client.player.networkHandler.sendPacket(p);
                }
            }
            packets.clear();
        }
        sending = false;
        timer = 0;
    }

    private void onWorldRender(WorldRenderContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;

        boolean active = enabled();

        if (!active && disableTime > 0) {
            long elapsed = System.currentTimeMillis() - disableTime;
            if (elapsed > 1500) {
                synchronized (trail) { trail.clear(); }
                disableTime = -1;
                return;
            }
        }

        if (trail.isEmpty()) return;

        Vec3d cameraPos = client.gameRenderer.getCamera().getPos();
        MatrixStack matrices = ctx.matrices();
        VertexConsumerProvider vcp = ctx.consumers();
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        int baseAlpha;
        if (active) {
            baseAlpha = 255;
        } else {
            long elapsed = System.currentTimeMillis() - disableTime;
            baseAlpha = (int) (255 - elapsed * 255 / 1500);
            if (baseAlpha < 0) baseAlpha = 0;
        }

        if (baseAlpha <= 0) {
            synchronized (trail) { trail.clear(); }
            disableTime = -1;
            return;
        }

        VertexConsumer consumer = vcp.getBuffer(RenderLayer.getDebugLineStrip(2.0f));
        float r = 0.0f;
        float g = 0.9f;
        float b = 0.9f;
        float a = baseAlpha / 255.0f;

        synchronized (trail) {
            for (Vec3d point : trail) {
                float rx = (float) (point.x - cameraPos.x);
                float ry = (float) (point.y - cameraPos.y + 0.1);
                float rz = (float) (point.z - cameraPos.z);
                consumer.vertex(matrix, rx, ry, rz).color(r, g, b, a);
            }
        }
    }
}
