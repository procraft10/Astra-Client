package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.ModeSetting;
import com.astraclient.module.setting.NumberSetting;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;

public final class AimAssistModule extends Module {

    private final IntSetting level = setting(new IntSetting("Level", 5, 1, 10,
        "Assist strength (1=light, 5=medium, 10=strong)"));
    private final ModeSetting aimPoint = setting(new ModeSetting("Aim Point", "Middle",
        new String[]{"Head", "Middle", "Feet"}, "Where to aim on the target"));
    private final NumberSetting range = setting(new NumberSetting("Range", 4.0, 1.0, 10.0, 0.5,
        "Maximum distance to target"));
    private final IntSetting fov = setting(new IntSetting("FOV", 180, 10, 360, 10,
        "Field of view limit (increments of 10)"));
    private final BoolSetting backtrackAim = setting(new BoolSetting("Backtrack Aim", false,
        "Aim at frozen backtrack hitbox positions instead of current entity positions"));

    private boolean registered;
    private LivingEntity target;

    public AimAssistModule() {
        super("AimAssist", "Gently assists with aiming toward nearby players.", Category.COMBAT);
    }

    @Override
    public void onEnable(MinecraftClient client) {
        if (!registered) {
            WorldRenderEvents.BEFORE_DEBUG_RENDER.register(this::onWorldRender);
            registered = true;
        }
    }

    @Override
    public void onDisable(MinecraftClient client) {
        target = null;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        if (client.player.isDead() || client.player.isSpectator()) {
            target = null;
            return;
        }
        target = findTarget(client);
    }

    private void onWorldRender(net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || target == null) return;

        Vec3d eyes = client.player.getEyePos();
        Vec3d aimVec = getAimPoint(target);
        Vec3d delta = aimVec.subtract(eyes);

        float targetYaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float targetPitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.sqrt(delta.x * delta.x + delta.z * delta.z)));

        float yawDiff = MathHelper.wrapDegrees(targetYaw - client.player.getYaw());
        float pitchDiff = MathHelper.wrapDegrees(targetPitch - client.player.getPitch());

        int lvl = level.get();
        double strength = 0.015 + (lvl - 1) * 0.0205;

        float newYaw = client.player.getYaw() + (float) (yawDiff * strength);
        float newPitch = client.player.getPitch() + (float) (pitchDiff * strength);
        newPitch = MathHelper.clamp(newPitch, -90f, 90f);

        client.player.setYaw(newYaw);
        client.player.setPitch(newPitch);
    }

    private LivingEntity findTarget(MinecraftClient client) {
        double r = range.get();
        int fovVal = fov.get();
        Box searchBox = client.player.getBoundingBox().expand(r);
        Vec3d eyes = client.player.getEyePos();
        Vec3d lookVec = client.player.getRotationVec(1.0f);

        List<LivingEntity> entities = client.world.getEntitiesByClass(
            LivingEntity.class, searchBox,
            e -> e != client.player && e.isAlive() && e instanceof PlayerEntity
                && client.player.distanceTo(e) <= r
        );

        boolean useBacktrack = backtrackAim.get();
        BacktrackHandler backtrack = useBacktrack ? BacktrackHandler.getInstance() : null;
        boolean btActive = backtrack != null && backtrack.isActive();

        LivingEntity nearest = null;
        double nearestDist = r + 1.0;
        for (LivingEntity e : entities) {
            Vec3d aimAt;
            if (btActive) {
                Vec3d btPos = backtrack.getBacktrackPosition(e.getId());
                if (btPos != null) {
                    aimAt = btPos.add(0, e.getBoundingBox().getLengthY() * 0.5, 0);
                } else {
                    aimAt = e.getBoundingBox().getCenter();
                }
            } else {
                aimAt = e.getBoundingBox().getCenter();
            }

            Vec3d toTarget = aimAt.subtract(eyes);
            double angle = Math.toDegrees(Math.acos(
                MathHelper.clamp(lookVec.dotProduct(toTarget.normalize()), -1.0, 1.0)
            ));
            if (angle > fovVal / 2.0) continue;

            double dist = client.player.distanceTo(e);
            if (dist < nearestDist) {
                nearestDist = dist;
                nearest = e;
            }
        }
        return nearest;
    }

    private Vec3d getAimPoint(LivingEntity target) {
        boolean useBacktrack = backtrackAim.get();
        if (useBacktrack) {
            BacktrackHandler bt = BacktrackHandler.getInstance();
            if (bt != null && bt.isActive()) {
                Vec3d btPos = bt.getBacktrackPosition(target.getId());
                if (btPos != null) {
                    Box box = target.getBoundingBox();
                    double halfHeight = (box.maxY - box.minY) * 0.5;
                    String point = aimPoint.get();
                    double y;
                    if ("Head".equals(point)) {
                        y = halfHeight * 2 - 0.1;
                    } else if ("Feet".equals(point)) {
                        y = 0.1;
                    } else {
                        y = halfHeight;
                    }
                    return btPos.add(0, y, 0);
                }
            }
        }
        Box box = target.getBoundingBox();
        double y;
        String point = aimPoint.get();
        if ("Head".equals(point)) {
            y = box.maxY - 0.1;
        } else if ("Feet".equals(point)) {
            y = box.minY + 0.1;
        } else {
            y = box.minY + (box.maxY - box.minY) * 0.5;
        }
        return new Vec3d(
            box.minX + (box.maxX - box.minX) * 0.5,
            y,
            box.minZ + (box.maxZ - box.minZ) * 0.5
        );
    }
}
