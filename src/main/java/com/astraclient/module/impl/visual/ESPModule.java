package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.*;
import com.astraclient.theme.ThemeManager;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.client.MinecraftClient;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.Identifier;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.*;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.HashSet;
import java.util.Set;

public final class ESPModule extends Module {

    // ─── Entity Mode ─────────────────────────────────────────────────────
    private final ModeSetting mode = setting(new ModeSetting("Mode", "Box",
        new String[]{"Box", "Wireframe", "2D"}, "Rendering mode"));

    // ─── Entity Settings ────────────────────────────────────────────────
    private final BoolSetting highlightTarget = setting(new BoolSetting("Highlight Target", false));
    private final BoolSetting ignoreSelf = setting(new BoolSetting("Ignore Self", true));
    private final ModeSetting shapeMode = setting(new ModeSetting("Shape Mode", "Both",
        new String[]{"Lines", "Sides", "Both"}, "How shapes are rendered"));
    private final NumberSetting fillOpacity = setting(new NumberSetting("Fill Opacity", 50, 0, 255, 1));
    private final NumberSetting fadeDistance = setting(new NumberSetting("Fade Distance", 3.0, 0.0, 12.0, 0.5));
    private final BoolSetting tracers = setting(new BoolSetting("Tracers", false));
    private final BoolSetting players = setting(new BoolSetting("Players", true));
    private final BoolSetting mobs = setting(new BoolSetting("Mobs", false));
    private final BoolSetting animals = setting(new BoolSetting("Animals", false));
    private final BoolSetting invisible = setting(new BoolSetting("Invisible", false));

    // ─── Container Settings ──────────────────────────────────────────────
    private final BoolSetting storageESP = setting(new BoolSetting("Storage ESP", true));
    private final NumberSetting storageRange = setting(new NumberSetting("Storage Range", 64, 8, 256, 1));

    // ─── Rendering state ─────────────────────────────────────────────────
    private final Set<BlockPos> targets = new HashSet<>();
    private int lineColor, sideColor;
    private int scanTimer;
    private boolean registered;

    private static final RenderLayer ESP_LAYER;
    private static final RenderPipeline ESP_PIPELINE = RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
        .withLocation(Identifier.of("astra", "esp"))
        .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.TRIANGLE_STRIP)
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withCull(false)
        .build();
    static {
        ESP_LAYER = RenderLayer.of(
            "astra_esp_box",
            768,
            false, false,
            ESP_PIPELINE,
            RenderLayer.MultiPhaseParameters.builder()
                .layering(RenderLayer.VIEW_OFFSET_Z_LAYERING)
                .build(false)
        );
    }

    public ESPModule() {
        super("ESP", "Renders entities and containers through walls.", Category.VISUAL);
    }

    @Override
    public void onEnable(MinecraftClient client) {
        targets.clear();
        scanTimer = 0;
        if (!registered) {
            WorldRenderEvents.BEFORE_DEBUG_RENDER.register(this::onWorldRender);
            registered = true;
        }
    }

    @Override
    public void onDisable(MinecraftClient client) {
        targets.clear();
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        if (!storageESP.get()) { targets.clear(); return; }

        if (--scanTimer > 0) return;
        scanTimer = 20;

        targets.clear();
        BlockPos playerPos = client.player.getBlockPos();
        int r = storageRange.get().intValue();

        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    BlockPos pos = playerPos.add(x, y, z);
                    if (!client.world.isChunkLoaded(pos)) continue;
                    BlockState state = client.world.getBlockState(pos);
                    if (state.isAir()) continue;
                    if (isContainer(state.getBlock())) {
                        targets.add(pos);
                    }
                }
            }
        }
    }

    // ─── Block filtering ───────────────────────────────────────────────

    private boolean isContainer(Block block) {
        return block instanceof ChestBlock
            || block instanceof ShulkerBoxBlock
            || block instanceof AbstractFurnaceBlock
            || block instanceof BarrelBlock
            || block instanceof HopperBlock
            || block instanceof DispenserBlock
            || block instanceof BrewingStandBlock
            || block == Blocks.ENDER_CHEST
            || block == Blocks.TRAPPED_CHEST
            || block instanceof DropperBlock;
    }

    // ─── Entity Filter ───────────────────────────────────────────────────

    private boolean shouldSkip(Entity entity) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (drawAsTarget(entity)) return false;
        if (entity == client.player && ignoreSelf.get()) return true;
        if (!entity.isAlive()) return true;
        if (!(entity instanceof LivingEntity)) return true;
        if (entity.isInvisible() && !invisible.get()) return true;
        if (entity instanceof PlayerEntity) return !players.get();
        if (entity instanceof MobEntity) return !mobs.get();
        if (entity instanceof AnimalEntity) return !animals.get();
        return true;
    }

    private boolean drawAsTarget(Entity entity) {
        if (!highlightTarget.get()) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (!(client.crosshairTarget instanceof EntityHitResult ehr)) return false;
        return ehr.getEntity() == entity;
    }

    // ─── Entity Type Color ───────────────────────────────────────────────

    private int getEntityColor(Entity entity) {
        if (entity instanceof PlayerEntity) return ThemeManager.accent();
        EntityType<?> type = entity.getType();
        return switch (type.getSpawnGroup()) {
            case CREATURE -> ThemeManager.accent2();
            case WATER_CREATURE, WATER_AMBIENT, UNDERGROUND_WATER_CREATURE, AXOLOTLS -> ThemeManager.accent2();
            case MONSTER -> ThemeManager.muted();
            case AMBIENT -> ThemeManager.muted();
            default -> ThemeManager.accent();
        };
    }

    // ─── Container Color ─────────────────────────────────────────────────

    private int getBlockColor(Block block) {
        if (block == Blocks.TRAPPED_CHEST) return 0xFFFF0000;
        if (block instanceof ChestBlock || block instanceof BarrelBlock || block instanceof ShulkerBoxBlock)
            return 0xFFFFA000;
        if (block == Blocks.ENDER_CHEST) return 0xFF7800FF;
        return 0xFF8C8C8C;
    }

    // ─── Fade ────────────────────────────────────────────────────────────

    private double getFadeAlpha(Vec3d pos) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return 1.0;
        double dist = client.player.squaredDistanceTo(pos);
        double fadeDist = fadeDistance.get();
        if (fadeDist <= 0) return 1.0;
        double a = 1.0;
        if (dist <= fadeDist * fadeDist) {
            a = Math.sqrt(dist) / fadeDist;
        }
        return a < 0.075 ? 0.0 : a;
    }

    // ─── World Render ────────────────────────────────────────────────────

    private void onWorldRender(WorldRenderContext ctx) {
        if (!enabled()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;

        Vec3d camera = client.gameRenderer.getCamera().getPos();
        VertexConsumerProvider vcp = ctx.consumers();
        if (vcp == null) return;
        MatrixStack matrices = ctx.matrices();
        matrices.push();
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        // ─── Entity rendering ───────────────────────────────────────────
        for (Entity entity : client.world.getEntities()) {
            if (shouldSkip(entity) || mode.is("2D")) continue;

            double fadeAlpha = getFadeAlpha(new Vec3d(entity.getX(), entity.getY(), entity.getZ()));
            if (fadeAlpha <= 0) continue;

            int c = drawAsTarget(entity) ? 0xFFC8C8C8 : getEntityColor(entity);
            lineColor = c;
            int ca = (int) ((c >>> 24) * fadeAlpha);
            lineColor = (c & 0x00FFFFFF) | (ca << 24);
            sideColor = lineColor;
            int sa = (int) (fillOpacity.get().intValue() * fadeAlpha);
            sideColor = (sideColor & 0x00FFFFFF) | (sa << 24);

            Box bb = entity.getBoundingBox().offset(-camera.x, -camera.y, -camera.z);

            if (mode.is("Wireframe")) {
                wireframeBox(matrix, vcp, bb, lineColor, sideColor);
            } else {
                renderBox(matrix, vcp, (float) bb.minX, (float) bb.minY, (float) bb.minZ,
                    (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ, shapeMode.get());
            }
        }

        // ─── Container rendering ───────────────────────────────────────
        for (BlockPos pos : targets) {
            Block block = client.world.getBlockState(pos).getBlock();
            int c = getBlockColor(block);

            double fadeAlpha = getFadeAlpha(Vec3d.ofCenter(pos));
            if (fadeAlpha <= 0) continue;

            int ca = (int) ((c >>> 24) * fadeAlpha);
            lineColor = (c & 0x00FFFFFF) | (ca << 24);
            int sa = (int) (fillOpacity.get().intValue() * fadeAlpha);
            sideColor = (lineColor & 0x00FFFFFF) | (sa << 24);

            if (tracers.get()) {
                VertexConsumer trace = vcp.getBuffer(ESP_LAYER);
                float tx = (float) (pos.getX() + 0.5 - camera.x);
                float ty = (float) (pos.getY() + 0.5 - camera.y);
                float tz = (float) (pos.getZ() + 0.5 - camera.z);
                double tr = ((lineColor >> 16) & 0xFF) / 255.0;
                double tg = ((lineColor >> 8) & 0xFF) / 255.0;
                double tb = (lineColor & 0xFF) / 255.0;
                trace.vertex(matrix, 0, 0, 0).color((float) tr, (float) tg, (float) tb, 1f);
                trace.vertex(matrix, tx, ty, tz).color((float) tr, (float) tg, (float) tb, 1f);
                trace.vertex(matrix, tx, ty, tz).color((float) tr, (float) tg, (float) tb, 1f);
                trace.vertex(matrix, 0, 0, 0).color((float) tr, (float) tg, (float) tb, 1f);
            }

            float x1 = (float) (pos.getX() - camera.x);
            float y1 = (float) (pos.getY() - camera.y);
            float z1 = (float) (pos.getZ() - camera.z);
            float x2 = x1 + 1, y2 = y1 + 1, z2 = z1 + 1;

            if (block instanceof ChestBlock || block == Blocks.TRAPPED_CHEST
                || block == Blocks.ENDER_CHEST) {
                double inset = 0.0625;
                x1 += inset; z1 += inset;
                x2 -= inset; y2 -= inset * 2; z2 -= inset;
            }

            renderBox(matrix, vcp, x1, y1, z1, x2, y2, z2, shapeMode.get());
        }

        matrices.pop();
    }

    // ─── Render Box ──────────────────────────────────────────────────────

    private void renderBox(Matrix4f m, VertexConsumerProvider vcp, float x1, float y1, float z1,
                           float x2, float y2, float z2, String shape) {
        boolean sides = shape.equals("Sides") || shape.equals("Both");
        boolean lines = shape.equals("Lines") || shape.equals("Both");

        if (sides && (sideColor >>> 24) > 0) {
            VertexConsumer fill = vcp.getBuffer(ESP_LAYER);
            double ar = ((sideColor >> 16) & 0xFF) / 255.0;
            double ag = ((sideColor >> 8) & 0xFF) / 255.0;
            double ab = (sideColor & 0xFF) / 255.0;
            float aa = (sideColor >>> 24) / 255f;
            boxQuads(m, fill, x1, y1, z1, x2, y2, z2, ar, ag, ab, aa);
        }

        if (lines && (lineColor >>> 24) > 0) {
            VertexConsumer line = vcp.getBuffer(ESP_LAYER);
            double lr = ((lineColor >> 16) & 0xFF) / 255.0;
            double lg = ((lineColor >> 8) & 0xFF) / 255.0;
            double lb = (lineColor & 0xFF) / 255.0;
            float la = (lineColor >>> 24) / 255f;
            boxOutline(m, line, x1, y1, z1, x2, y2, z2, lr, lg, lb, la);
        }
    }

    private void boxQuads(Matrix4f m, VertexConsumer c, float x1, float y1, float z1,
                           float x2, float y2, float z2, double r, double g, double b, float a) {
        c.vertex(m, x1, y1, z1).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x2, y1, z1).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x2, y1, z2).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x1, y1, z2).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x1, y2, z1).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x2, y2, z1).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x2, y2, z2).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x1, y2, z2).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x1, y1, z1).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x1, y2, z1).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x2, y1, z1).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x2, y2, z1).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x2, y1, z2).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x2, y2, z2).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x1, y1, z2).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x1, y2, z2).color((float) r, (float) g, (float) b, a);
    }

    private void boxOutline(Matrix4f m, VertexConsumer c, float x1, float y1, float z1,
                            float x2, float y2, float z2, double r, double g, double b, float a) {
        lineQuad(m, c, x1, y1, z1, x2, y1, z2, r, g, b, a);
        lineQuad(m, c, x1, y2, z1, x2, y2, z2, r, g, b, a);
        lineQuad(m, c, x1, y1, z1, x1, y2, z1, r, g, b, a);
        lineQuad(m, c, x2, y1, z1, x2, y2, z1, r, g, b, a);
        lineQuad(m, c, x2, y1, z2, x2, y2, z2, r, g, b, a);
        lineQuad(m, c, x1, y1, z2, x1, y2, z2, r, g, b, a);
    }

    private void lineQuad(Matrix4f m, VertexConsumer c, float x1, float y1, float z1,
                          float x2, float y2, float z2, double r, double g, double b, float a) {
        float t = 0.03f;
        c.vertex(m, x1 - t, y1 - t, z1 - t).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x2 + t, y2 + t, z2 + t).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x2 - t, y2 + t, z2 + t).color((float) r, (float) g, (float) b, a);
        c.vertex(m, x1 + t, y1 - t, z1 - t).color((float) r, (float) g, (float) b, a);
    }

    private void wireframeBox(Matrix4f m, VertexConsumerProvider vcp, Box bb,
                              int lc, int sc) {
        VertexConsumer v = vcp.getBuffer(ESP_LAYER);
        double lr = ((lc >> 16) & 0xFF) / 255.0;
        double lg = ((lc >> 8) & 0xFF) / 255.0;
        double lb = (lc & 0xFF) / 255.0;
        float la = (lc >>> 24) / 255f;

        lineQuad(m, v, (float) bb.minX, (float) bb.minY, (float) bb.minZ,
            (float) bb.maxX, (float) bb.minY, (float) bb.maxZ, lr, lg, lb, la);
        lineQuad(m, v, (float) bb.minX, (float) bb.maxY, (float) bb.minZ,
            (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ, lr, lg, lb, la);
        lineQuad(m, v, (float) bb.minX, (float) bb.minY, (float) bb.minZ,
            (float) bb.minX, (float) bb.maxY, (float) bb.minZ, lr, lg, lb, la);
        lineQuad(m, v, (float) bb.maxX, (float) bb.minY, (float) bb.minZ,
            (float) bb.maxX, (float) bb.maxY, (float) bb.minZ, lr, lg, lb, la);
        lineQuad(m, v, (float) bb.maxX, (float) bb.minY, (float) bb.maxZ,
            (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ, lr, lg, lb, la);
        lineQuad(m, v, (float) bb.minX, (float) bb.minY, (float) bb.maxZ,
            (float) bb.minX, (float) bb.maxY, (float) bb.maxZ, lr, lg, lb, la);
    }
}
