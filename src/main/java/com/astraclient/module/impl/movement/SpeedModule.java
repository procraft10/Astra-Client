package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.MinecraftClient;

import java.util.Random;

public final class SpeedModule extends Module {
    public enum Mode { VULCAN, BHOP, GROUND }

    private final EnumSetting<Mode> mode = setting(new EnumSetting<>("Mode", Mode.VULCAN, Mode.class, "Vulcan = jump-strafe bypass, Bhop = classic bunnyhop, Ground = surface speed"));
    private final NumberSetting speedVal = setting(new NumberSetting("Speed", 2.0, 1.0, 5.0, 0.1, "Horizontal movement speed multiplier"));

    private boolean wasOnGround;
    private int accelTicks;
    private double accelFactor;
    private int groundTicks;

    private static final Random rng = new Random();

    public SpeedModule() {
        super("Speed", "Move faster while bypassing Vulcan anticheat.", Category.MOVEMENT);
    }

    @Override
    public void onEnable(MinecraftClient client) {
        wasOnGround = client.player != null && client.player.isOnGround();
        accelTicks = 0;
        accelFactor = 0;
        groundTicks = 0;
    }

    @Override
    public void onDisable(MinecraftClient client) {
        accelTicks = 0;
        accelFactor = 0;
        groundTicks = 0;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;

        boolean onGround = client.player.isOnGround();
        float forward = client.player.forwardSpeed;
        float strafe = client.player.sidewaysSpeed;
        boolean moving = forward != 0 || strafe != 0;

        if (!moving) {
            accelTicks = 0;
            accelFactor = 0;
            wasOnGround = onGround;
            return;
        }

        switch (mode.get()) {
            case VULCAN -> tickVulcan(client, onGround, forward, strafe);
            case BHOP -> tickBhop(client, onGround, forward, strafe);
            case GROUND -> tickGround(client, onGround, forward, strafe);
        }

        wasOnGround = onGround;
    }

    private void tickVulcan(MinecraftClient client, boolean onGround, float forward, float strafe) {
        if (rng.nextFloat() < 0.06f) return;

        if (onGround) {
            if (!wasOnGround) {
                accelTicks = 0;
            }
            if (groundTicks < 3) {
                groundTicks++;
            }
            accelTicks++;
            accelFactor = Math.min(1.0, accelTicks / 12.0);

            client.player.jump();
            applyStrafeVelocity(client, forward, strafe, 0.55);
        } else {
            groundTicks = 0;
            applyStrafeVelocity(client, forward, strafe, 0.35);
        }
    }

    private void tickBhop(MinecraftClient client, boolean onGround, float forward, float strafe) {
        if (rng.nextFloat() < 0.08f) return;

        if (onGround) {
            groundTicks++;
            if (groundTicks < 2) return;

            accelTicks++;
            accelFactor = Math.min(1.0, accelTicks / 15.0);

            double speed = speedVal.get() * accelFactor * 0.16 * (0.95 + rng.nextDouble() * 0.10);
            float yaw = client.player.getYaw();
            double rad = Math.toRadians(yaw);
            double sin = Math.sin(rad);
            double cos = Math.cos(rad);
            double velX = forward * cos - strafe * sin;
            double velZ = forward * sin + strafe * cos;
            double len = Math.sqrt(velX * velX + velZ * velZ);
            if (len > 0) { velX /= len; velZ /= len; }
            Vec3d v = client.player.getVelocity();
            client.player.setVelocity(velX * speed, v.y, velZ * speed);
            client.player.jump();
        } else {
            groundTicks = 0;
        }
    }

    private void tickGround(MinecraftClient client, boolean onGround, float forward, float strafe) {
        if (!onGround) return;
        if (rng.nextFloat() < 0.04f) return;

        accelTicks++;
        accelFactor = Math.min(1.0, accelTicks / 20.0);

        applyStrafeVelocity(client, forward, strafe, 0.18);
    }

    private void applyStrafeVelocity(MinecraftClient client, float forward, float strafe, double factor) {
        double noise = 0.97 + rng.nextDouble() * 0.06;
        double speed = speedVal.get() * accelFactor * factor * noise;

        float yaw = client.player.getYaw();
        double rad = Math.toRadians(yaw);
        double sin = Math.sin(rad);
        double cos = Math.cos(rad);

        double velX = forward * cos - strafe * sin;
        double velZ = forward * sin + strafe * cos;

        double len = Math.sqrt(velX * velX + velZ * velZ);
        if (len > 0) {
            velX /= len;
            velZ /= len;
        }

        Vec3d v = client.player.getVelocity();
        client.player.setVelocity(velX * speed, v.y, velZ * speed);
    }
}
