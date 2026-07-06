package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.theme.ThemeManager;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public final class TracersModule extends Module {
    private final BoolSetting players = setting(new BoolSetting("Players", true, "Shows tracers to players"));
    private final BoolSetting mobs = setting(new BoolSetting("Mobs", false, "Shows tracers to hostile mobs"));
    private final BoolSetting animals = setting(new BoolSetting("Animals", false, "Shows tracers to animals"));
    private final BoolSetting targetColor = setting(new BoolSetting("Target Color", true, "Colors tracers by entity type"));
    private final NumberSetting lineWidth = setting(new NumberSetting("Line Width", 2.0, 0.5, 8.0, 0.5, "Thickness of tracer lines"));

    private String tracerLock;
    private static TracersModule instance;

    public TracersModule() {
        super("Tracers", "Draws lines to nearby entities.", Category.VISUAL);
        instance = this;
        WorldRenderEvents.AFTER_ENTITIES.register(this::onWorldRender);
    }

    public static TracersModule getInstance() { return instance; }

    public boolean isLocked() { return tracerLock != null; }
    public String getLockedName() { return tracerLock; }
    public void setLocked(String name) { this.tracerLock = name; }
    public void clearLock() { this.tracerLock = null; }

    @Override
    public void onEnable(MinecraftClient client) {}
    @Override
    public void onDisable(MinecraftClient client) {}

    private void onWorldRender(WorldRenderContext ctx) {
        if (!enabled()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;

        Vec3d cameraPos = client.gameRenderer.getCamera().getPos();
        VertexConsumerProvider vcp = ctx.consumers();
        if (vcp == null) return;
        float tickDelta = client.getRenderTickCounter().getTickProgress(false);

        double px = client.player.lastRenderX + (client.player.getX() - client.player.lastRenderX) * tickDelta;
        double py = client.player.lastRenderY + (client.player.getY() - client.player.lastRenderY) * tickDelta;
        double pz = client.player.lastRenderZ + (client.player.getZ() - client.player.lastRenderZ) * tickDelta;

        MatrixStack matrices = ctx.matrices();
        matrices.push();
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        try {
            for (Entity entity : client.world.getEntities()) {
                if (!shouldDraw(entity)) continue;

                double ex = entity.lastRenderX + (entity.getX() - entity.lastRenderX) * tickDelta;
                double ey = entity.lastRenderY + (entity.getY() - entity.lastRenderY) * tickDelta;
                double ez = entity.lastRenderZ + (entity.getZ() - entity.lastRenderZ) * tickDelta;

                float r = 1f, g = 1f, b = 1f;
                if (targetColor.get()) {
                    int color;
                    if (entity instanceof PlayerEntity) color = ThemeManager.accent();
                    else if (entity instanceof MobEntity) color = ThemeManager.accent2();
                    else if (entity instanceof AnimalEntity) color = ThemeManager.muted();
                    else color = 0xFFFFFFFF;
                    r = ((color >> 16) & 0xFF) / 255f;
                    g = ((color >> 8) & 0xFF) / 255f;
                    b = (color & 0xFF) / 255f;
                }

                float heightOff = (float)(entity.getBoundingBox().getLengthY() / 2.0);
                float lw = lineWidth.get().floatValue();
                VertexConsumer consumer = vcp.getBuffer(RenderLayer.getLines());
                if (consumer == null) continue;

                consumer.vertex(matrix, (float)(px - cameraPos.x), (float)(py + 1.62 - cameraPos.y), (float)(pz - cameraPos.z)).color(r, g, b, 1f).normal(0f, 0f, 1f);
                consumer.vertex(matrix, (float)(ex - cameraPos.x), (float)(ey + heightOff - cameraPos.y), (float)(ez - cameraPos.z)).color(r, g, b, 1f).normal(0f, 0f, 1f);
            }
        } catch (Exception ignored) {}

        matrices.pop();
    }

    private boolean shouldDraw(Entity entity) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (entity == client.player || !entity.isAlive()) return false;
        if (!(entity instanceof LivingEntity)) return false;

        if (tracerLock != null) {
            return entity.getName().getString().equalsIgnoreCase(tracerLock);
        }

        if (entity instanceof PlayerEntity) return players.get();
        if (entity instanceof MobEntity) return mobs.get();
        if (entity instanceof AnimalEntity) return animals.get();
        return false;
    }
}
