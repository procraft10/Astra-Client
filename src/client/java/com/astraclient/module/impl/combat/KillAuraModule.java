package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.rotation.RotationMode;
import com.astraclient.util.GhostSwap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.WeaponComponent;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Comparator;
import java.util.List;

public final class KillAuraModule extends Module {
    private final NumberSetting range = setting(new NumberSetting("Range", 3.5, 1.0, 6.0, 0.1));
    private final NumberSetting aps = setting(new NumberSetting("APS", 10.0, 1.0, 20.0, 1.0));
    private final EnumSetting<RotationMode> rotationMode = setting(new EnumSetting<>("Rotation mode", RotationMode.SILENT, RotationMode.class));
    private final BoolSetting smoothRotation = setting(new BoolSetting("Smooth rotation", true));
    private final NumberSetting rotationSpeed = setting(new NumberSetting("Rotation speed", 80.0, 1.0, 100.0, 1.0));
    private final BoolSetting randomSpeed = setting(new BoolSetting("Random speed", false));
    private final NumberSetting randomSpeedPercent = setting(new NumberSetting("Random speed percent", 20.0, 1.0, 100.0, 1.0));
    private final NumberSetting maxAngle = setting(new NumberSetting("Max angle", 180.0, 1.0, 180.0, 1.0));
    private final BoolSetting targetPlayers = setting(new BoolSetting("Target players", true));
    private final BoolSetting targetMobs = setting(new BoolSetting("Target mobs", false));
    private final BoolSetting targetAnimals = setting(new BoolSetting("Target animals", false));
    private final BoolSetting targetInvisible = setting(new BoolSetting("Target invisible", false));
    private final BoolSetting autoWeapon = setting(new BoolSetting("Auto weapon", true));
    private final BoolSetting pearlFollower = setting(new BoolSetting("Pearl follower", false));
    private final BoolSetting throughWalls = setting(new BoolSetting("Through walls", false));
    private final NumberSetting attackDelay = setting(new NumberSetting("Attack delay", 0.0, 0.0, 10.0, 1.0));
    private final NumberSetting switchDelay = setting(new NumberSetting("Switch delay", 0.0, 0.0, 10.0, 1.0));

    private long lastAttack;
    private int switchTimer;
    private int attackTimer;
    private int prevSlot = -1;
    private boolean hasSwitched;
    private Runnable weaponRestore;
    private float smoothYaw;
    private float smoothPitch;
    private boolean initializedSmooth;

    public KillAuraModule() {
        super("KillAura", "Automatically attacks nearby entities with full rotation control.", Category.COMBAT);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null || client.interactionManager == null) return;

        double rangeVal = range.get();
        LivingEntity target = findTarget(client, rangeVal);

        if (target == null) {
            resetState();
            return;
        }

        if (autoWeapon.get()) {
            handleWeaponSwitch(client);
        }

        float[] rotations = rotationsTo(client.player.getEyePos(), target);

        if (rotationMode.get() != RotationMode.OFF) {
            applyRotations(client, rotations[0], rotations[1]);
        }

        int delayTicks = attackDelay.get().intValue();
        if (attackTimer < delayTicks) {
            attackTimer++;
            return;
        }

        if (autoWeapon.get() && hasSwitched && switchTimer < switchDelay.get().intValue()) {
            switchTimer++;
            return;
        }

        long delay = (long) (1000.0 / aps.get());
        long now = System.currentTimeMillis();
        if (now - lastAttack >= delay) {
            lastAttack = now;
            attackTimer = 0;
            switchTimer = 0;
            client.interactionManager.attackEntity(client.player, target);
            client.player.swingHand(Hand.MAIN_HAND);
        }
    }

    private LivingEntity findTarget(MinecraftClient client, double rangeVal) {
        List<LivingEntity> entities = client.world.getEntitiesByClass(
            LivingEntity.class,
            client.player.getBoundingBox().expand(rangeVal),
            entity -> valid(client, entity, rangeVal)
        );

        if (pearlFollower.get()) {
            Entity pearlTarget = findPearlTarget(client, rangeVal);
            if (pearlTarget instanceof LivingEntity living) {
                return living;
            }
        }

        return entities.stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(client.player))).orElse(null);
    }

    private Entity findPearlTarget(MinecraftClient client, double rangeVal) {
        EnderPearlEntity nearestPearl = client.world.getEntitiesByClass(
            EnderPearlEntity.class,
            client.player.getBoundingBox().expand(rangeVal * 2),
            pearl -> pearl.getOwner() != null && !pearl.getOwner().equals(client.player)
        ).stream().min(Comparator.comparingDouble(p -> p.squaredDistanceTo(client.player))).orElse(null);

        if (nearestPearl != null && nearestPearl.getOwner() instanceof LivingEntity living) {
            return living;
        }
        return null;
    }

    private boolean valid(MinecraftClient client, LivingEntity entity, double rangeVal) {
        if (entity.isRemoved() || entity == client.player) return false;
        if (!entity.isAlive()) return false;
        if (!targetInvisible.get() && entity.isInvisible()) return false;

        if (entity instanceof PlayerEntity && targetPlayers.get()) {
            return isInRange(client, entity, rangeVal) && isInAngle(client, entity);
        }
        if (entity instanceof MobEntity && targetMobs.get()) {
            return isInRange(client, entity, rangeVal) && isInAngle(client, entity);
        }
        if (entity instanceof AnimalEntity && targetAnimals.get()) {
            return isInRange(client, entity, rangeVal) && isInAngle(client, entity);
        }
        return false;
    }

    private boolean isInRange(MinecraftClient client, LivingEntity target, double rangeVal) {
        if (!throughWalls.get() && !client.player.canSee(target)) return false;
        return client.player.squaredDistanceTo(target) <= rangeVal * rangeVal;
    }

    private boolean isInAngle(MinecraftClient client, LivingEntity target) {
        double maxAngleVal = maxAngle.get();
        if (maxAngleVal >= 180.0) return true;
        Vec3d toTarget = target.getEyePos().subtract(client.player.getEyePos()).normalize();
        Vec3d lookVec = client.player.getRotationVec(1.0f);
        double angle = Math.toDegrees(Math.acos(MathHelper.clamp(toTarget.dotProduct(lookVec), -1.0, 1.0)));
        return angle <= maxAngleVal;
    }

    private void handleWeaponSwitch(MinecraftClient client) {
        int bestSlot = findBestWeaponSlot(client);
        if (bestSlot != -1 && bestSlot != client.player.getInventory().getSelectedSlot()) {
            prevSlot = client.player.getInventory().getSelectedSlot();
            if (weaponRestore != null) { weaponRestore.run(); weaponRestore = null; }
            weaponRestore = GhostSwap.silentSelect(bestSlot);
            if (weaponRestore == null) {
                client.player.getInventory().setSelectedSlot(bestSlot);
            }
            hasSwitched = true;
        }
    }

    private int findBestWeaponSlot(MinecraftClient client) {
        int best = -1;
        float bestDamage = 0;
        for (int i = 0; i < 9; i++) {
            var stack = client.player.getInventory().getStack(i);
            if (stack.isIn(ItemTags.SWORDS)) {
                WeaponComponent weapon = stack.get(DataComponentTypes.WEAPON);
                float dmg = weapon != null ? weapon.itemDamagePerAttack() : 0;
                if (dmg > bestDamage) {
                    bestDamage = dmg;
                    best = i;
                }
            }
        }
        return best;
    }

    private float[] rotationsTo(Vec3d from, Entity target) {
        Vec3d to = target.getBoundingBox().getCenter();
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double dist = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, dist));
        return new float[]{yaw, pitch};
    }

    private void applyRotations(MinecraftClient client, float targetYaw, float targetPitch) {
        switch (rotationMode.get()) {
            case SILENT -> applySilentRotation(client, targetYaw, targetPitch);
            case CLIENT_ONLY_VISUAL -> applyVisualRotation(client, targetYaw, targetPitch);
        }
    }

    private void applySilentRotation(MinecraftClient client, float targetYaw, float targetPitch) {
        float yaw = targetYaw;
        float pitch = targetPitch;

        if (smoothRotation.get()) {
            if (!initializedSmooth) {
                smoothYaw = client.player.getYaw();
                smoothPitch = client.player.getPitch();
                initializedSmooth = true;
            }
            float speed = rotationSpeed.get().floatValue() / 10.0f;
            if (randomSpeed.get()) {
                float rand = (float) (Math.random() * randomSpeedPercent.get()) / 100.0f;
                speed *= (1.0f + rand);
            }
            smoothYaw = smoothRotate(smoothYaw, targetYaw, speed);
            smoothPitch = smoothRotate(smoothPitch, targetPitch, speed);
            yaw = smoothYaw;
            pitch = smoothPitch;
        } else {
            initializedSmooth = false;
        }

        client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(yaw, pitch, client.player.isOnGround(), client.player.horizontalCollision));
    }

    private void applyVisualRotation(MinecraftClient client, float targetYaw, float targetPitch) {
        if (smoothRotation.get()) {
            if (!initializedSmooth) {
                smoothYaw = client.player.getYaw();
                smoothPitch = client.player.getPitch();
                initializedSmooth = true;
            }
            float speed = rotationSpeed.get().floatValue() / 10.0f;
            if (randomSpeed.get()) {
                float rand = (float) (Math.random() * randomSpeedPercent.get()) / 100.0f;
                speed *= (1.0f + rand);
            }
            smoothYaw = smoothRotate(smoothYaw, targetYaw, speed);
            smoothPitch = smoothRotate(smoothPitch, targetPitch, speed);
            client.player.setYaw(smoothYaw);
            client.player.setPitch(smoothPitch);
        } else {
            initializedSmooth = false;
            client.player.setYaw(targetYaw);
            client.player.setPitch(targetPitch);
        }
    }

    private static float smoothRotate(float current, float target, float speed) {
        float delta = MathHelper.wrapDegrees(target - current);
        float step = MathHelper.clamp(delta, -speed, speed);
        return current + step;
    }

    private void resetState() {
        initializedSmooth = false;
        if (hasSwitched && prevSlot != -1) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                if (weaponRestore != null) {
                    weaponRestore.run();
                    weaponRestore = null;
                } else {
                    client.player.getInventory().setSelectedSlot(prevSlot);
                }
            }
            prevSlot = -1;
            hasSwitched = false;
        }
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        resetState();
    }
}
