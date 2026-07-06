package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.ModeSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

public final class AutoSprintModule extends Module {
    private final ModeSetting mode = setting(new ModeSetting("Mode", "Normal",
        new String[]{"Normal", "Vanilla", "Strict", "Omnidirectional"}, "Sprint behaviour"));
    private final BoolSetting keepSprint = setting(new BoolSetting("KeepSprint", false, "Keep sprinting while using items"));

    private static AutoSprintModule instance;

    public AutoSprintModule() {
        super("AutoSprint", "Automatically sprints.", Category.MOVEMENT);
        instance = this;
    }

    public static AutoSprintModule getInstance() { return instance; }
    public boolean isOmniMode() { return "Omnidirectional".equals(mode.get()); }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;

        String m = mode.get();

        if ("Vanilla".equals(m)) {
            if (client.options.forwardKey.isPressed()) {
                client.player.setSprinting(true);
            }
            return;
        }

        boolean forward = client.options.forwardKey.isPressed();
        boolean itemUse = client.player.isUsingItem();
        boolean noItemUse = keepSprint.get() || !itemUse;
        boolean notSneaking = !client.player.isSneaking();

        if ("Omnidirectional".equals(m)) {
            boolean anyMove = forward
                || client.options.backKey.isPressed()
                || client.options.leftKey.isPressed()
                || client.options.rightKey.isPressed();
            if (anyMove && noItemUse && notSneaking) {
                client.player.setSprinting(true);
            }
        } else if ("Strict".equals(m)) {
            if (forward && noItemUse && notSneaking) {
                client.player.setSprinting(true);
            }
        } else if ("Normal".equals(m)) {
            // LiquidBounce-style Normal: food check, wall check, ground check, entity check
            if (!forward) return;
            if (!noItemUse) return;
            if (!notSneaking) return;
            if (!client.player.isOnGround()) return;
            if (!canSprintByFood(client)) return;
            if (client.player.hasStatusEffect(StatusEffects.BLINDNESS)) return;
            if (isCollidedAhead(client)) return;
            if (isEntityCollidedAhead(client)) return;

            client.player.setSprinting(true);
        }
    }

    private boolean canSprintByFood(MinecraftClient client) {
        int food = client.player.getHungerManager().getFoodLevel();
        if (food > 6) return true;
        float saturation = client.player.getHungerManager().getSaturationLevel();
        if (saturation >= 18.0f) return true;
        return false;
    }

    private boolean isCollidedAhead(MinecraftClient client) {
        Vec3d eyes = client.player.getEyePos();
        Vec3d look = client.player.getRotationVec(1.0f);
        Vec3d ahead = eyes.add(look.multiply(1.5));
        var hit = client.world.raycast(new RaycastContext(
            eyes, ahead,
            RaycastContext.ShapeType.COLLIDER,
            RaycastContext.FluidHandling.NONE,
            client.player
        ));
        return hit != null && hit.getType() != HitResult.Type.MISS;
    }

    private boolean isEntityCollidedAhead(MinecraftClient client) {
        Vec3d look = client.player.getRotationVec(1.0f);
        Box box = client.player.getBoundingBox().stretch(look.multiply(1.2)).expand(0.1);
        return !client.world.getEntitiesByClass(
            net.minecraft.entity.LivingEntity.class, box,
            e -> e != client.player && e.isAlive()
        ).isEmpty();
    }
}
