package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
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
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public final class BacktrackModule extends Module {
    private final IntSetting ticks = setting(new IntSetting("Ticks", 5, 1, 25,
        "How many ticks to delay entity position updates (50ms per tick)"));
    private final NumberSetting range = setting(new NumberSetting("Range", 6.5, 3.0, 8.5, 0.1,
        "Maximum distance to render ghost hitbox"));
    private final BoolSetting render = setting(new BoolSetting("Render", true,
        "Show ghost hitbox at delayed entity position"));

    private static BacktrackModule instance;
    private boolean registered;

    public BacktrackModule() {
        super("Backtrack", "Delays entity position updates so you can attack past positions.", Category.COMBAT);
        instance = this;
    }

    public static BacktrackModule getInstance() { return instance; }

    @Override
    public void onEnable(MinecraftClient client) {
        BacktrackHandler handler = BacktrackHandler.getInstance();
        if (handler != null) {
            handler.setMaxDelayTicks(ticks.get());
            handler.setActive(true);
        }
        if (!registered) {
            WorldRenderEvents.BEFORE_DEBUG_RENDER.register(this::onWorldRender);
            registered = true;
        }
    }

    @Override
    public void onDisable(MinecraftClient client) {
        BacktrackHandler handler = BacktrackHandler.getInstance();
        if (handler != null) handler.setActive(false);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) return;
        BacktrackHandler handler = BacktrackHandler.getInstance();
        if (handler != null) {
            handler.setMaxDelayTicks(ticks.get());
            handler.tick();
        }
    }

    private void onWorldRender(WorldRenderContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;
        if (!render.get()) return;

        BacktrackHandler handler = BacktrackHandler.getInstance();
        if (handler == null || !handler.isActive()) return;

        Vec3d cameraPos = client.gameRenderer.getCamera().getPos();
        MatrixStack matrices = ctx.matrices();
        VertexConsumerProvider vcp = ctx.consumers();
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        int accentColor = ThemeManager.accent();
        float r = ((accentColor >> 16) & 0xFF) / 255.0f;
        float g = ((accentColor >> 8) & 0xFF) / 255.0f;
        float b = (accentColor & 0xFF) / 255.0f;

        for (Entity entity : client.world.getEntities()) {
            if (!(entity instanceof PlayerEntity) || entity == client.player) continue;
            if (!entity.isAlive()) continue;
            if (!handler.hasBacktrackHistory(entity.getId())) continue;
            if (entity.distanceTo(client.player) > range.get() + 2.0) continue;

            Vec3d frozenPos = handler.getBacktrackPosition(entity.getId());
            if (frozenPos == null) continue;

            // Draw ghost box at the frozen (delayed) position
            Vec3d entityPos = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
            double dx = frozenPos.x - entityPos.x;
            double dy = frozenPos.y - entityPos.y;
            double dz = frozenPos.z - entityPos.z;

            Box bb = entity.getBoundingBox().offset(dx, dy, dz).offset(-cameraPos.x, -cameraPos.y, -cameraPos.z);

            VertexConsumer fill = vcp.getBuffer(RenderLayer.getDebugFilledBox());
            drawFilledBox(matrix, fill, bb, r, g, b, 0.25f);
            VertexConsumer outline = vcp.getBuffer(RenderLayer.getDebugLineStrip(1.5f));
            drawOutlineBox(matrix, outline, bb, r, g, b, 1.0f);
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

    private static void drawOutlineBox(Matrix4f matrix, VertexConsumer consumer, Box bb, float r, float g, float b, float a) {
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
}
