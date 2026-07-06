package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.module.setting.TextSetting;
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
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public final class ESPModule extends Module {
    private final BoolSetting players = setting(new BoolSetting("Players", true));
    private final BoolSetting mobs = setting(new BoolSetting("Mobs", false));
    private final BoolSetting animals = setting(new BoolSetting("Animals", false));
    private final BoolSetting invisible = setting(new BoolSetting("Invisible", false));
    private final BoolSetting outline = setting(new BoolSetting("Outline", true));
    private final BoolSetting filled = setting(new BoolSetting("Filled", false));
    private final NumberSetting outlineWidth = setting(new NumberSetting("Outline Width", 1.5, 0.5, 5.0, 0.5));
    private final NumberSetting opacity = setting(new NumberSetting("Opacity", 0.25, 0.05, 1.0, 0.05));
    private boolean registered;

    public ESPModule() {
        super("ESP", "Highlights entities through walls with boxes.", Category.VISUAL);
    }

    @Override
    public void onEnable(MinecraftClient client) {
        if (!registered) {
            WorldRenderEvents.BEFORE_DEBUG_RENDER.register(this::onWorldRender);
            registered = true;
        }
    }

    private void onWorldRender(WorldRenderContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;

        Vec3d cameraPos = client.gameRenderer.getCamera().getPos();
        MatrixStack matrices = ctx.matrices();
        VertexConsumerProvider vcp = ctx.consumers();
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        for (Entity entity : client.world.getEntities()) {
            if (!shouldDraw(entity)) continue;

            Box bb = entity.getBoundingBox().offset(-cameraPos.x, -cameraPos.y, -cameraPos.z);
            float r = 1f, g = 1f, b = 1f;

            if (entity instanceof PlayerEntity) { r = 1f; g = 0.3f; b = 0.3f; }
            else if (entity instanceof MobEntity) { r = 1f; g = 0.6f; b = 0f; }
            else if (entity instanceof AnimalEntity) { r = 0.3f; g = 1f; b = 0.3f; }

            if (filled.get()) {
                VertexConsumer consumer = vcp.getBuffer(RenderLayer.getDebugFilledBox());
                drawFilledBox(matrix, consumer, bb, r, g, b, opacity.get().floatValue());
            }

            if (outline.get()) {
                VertexConsumer consumer = vcp.getBuffer(RenderLayer.getDebugLineStrip(outlineWidth.get()));
                drawOutlinedBox(matrix, consumer, bb, r, g, b, 1f);
            }
        }
    }

    private static void drawFilledBox(Matrix4f matrix, VertexConsumer consumer, Box bb, float r, float g, float b, float a) {
        consumer.vertex(matrix, (float) bb.minX, (float) bb.minY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.minY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.minY, (float) bb.maxZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.minX, (float) bb.minY, (float) bb.maxZ).color(r, g, b, a);

        consumer.vertex(matrix, (float) bb.minX, (float) bb.maxY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.minX, (float) bb.maxY, (float) bb.maxZ).color(r, g, b, a);

        consumer.vertex(matrix, (float) bb.minX, (float) bb.minY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.minX, (float) bb.maxY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.minY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.minY, (float) bb.maxZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.minX, (float) bb.minY, (float) bb.maxZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.minX, (float) bb.maxY, (float) bb.maxZ).color(r, g, b, a);
    }

    private static void drawOutlinedBox(Matrix4f matrix, VertexConsumer consumer, Box bb, float r, float g, float b, float a) {
        consumer.vertex(matrix, (float) bb.minX, (float) bb.minY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.minY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.minY, (float) bb.maxZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.minX, (float) bb.minY, (float) bb.maxZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.minX, (float) bb.minY, (float) bb.minZ).color(r, g, b, a);

        consumer.vertex(matrix, (float) bb.minX, (float) bb.maxY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.minX, (float) bb.maxY, (float) bb.maxZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.minX, (float) bb.maxY, (float) bb.minZ).color(r, g, b, a);

        consumer.vertex(matrix, (float) bb.minX, (float) bb.minY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.minX, (float) bb.maxY, (float) bb.minZ).color(r, g, b, a);

        consumer.vertex(matrix, (float) bb.maxX, (float) bb.minY, (float) bb.minZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.minZ).color(r, g, b, a);

        consumer.vertex(matrix, (float) bb.maxX, (float) bb.minY, (float) bb.maxZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ).color(r, g, b, a);

        consumer.vertex(matrix, (float) bb.minX, (float) bb.minY, (float) bb.maxZ).color(r, g, b, a);
        consumer.vertex(matrix, (float) bb.minX, (float) bb.maxY, (float) bb.maxZ).color(r, g, b, a);
    }

    private boolean shouldDraw(Entity entity) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (entity == client.player) return false;
        if (!entity.isAlive()) return false;
        if (!(entity instanceof LivingEntity)) return false;
        if (entity.isInvisible() && !invisible.get()) return false;
        if (entity instanceof PlayerEntity) return players.get();
        if (entity instanceof MobEntity) return mobs.get();
        if (entity instanceof AnimalEntity) return animals.get();
        return false;
    }

    @Override
    public void onDisable(MinecraftClient client) {
    }
}
