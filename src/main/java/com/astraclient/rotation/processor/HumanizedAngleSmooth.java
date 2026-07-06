package com.astraclient.rotation.processor;

import com.astraclient.module.impl.combat.Rotation;
import com.astraclient.module.impl.combat.RotationDelta;
import net.minecraft.util.math.MathHelper;

import java.util.Random;

public final class HumanizedAngleSmooth implements AngleSmooth {

    private final float baseHSpeed;
    private final float baseVSpeed;
    private final float overshootChance;
    private final float overshootAmount;
    private final float microStrength;

    private float currentHSpeed;
    private float currentVSpeed;

    private boolean overshooting;
    private float overshootYawOffset;
    private float overshootPitchOffset;
    private int overshootTicks;

    private float microYaw;
    private float microPitch;

    private final Random rng = new Random();

    public HumanizedAngleSmooth(float baseHSpeed, float baseVSpeed, float overshootChance, float overshootAmount, float microStrength) {
        this.baseHSpeed = baseHSpeed;
        this.baseVSpeed = baseVSpeed;
        this.overshootChance = overshootChance;
        this.overshootAmount = overshootAmount;
        this.microStrength = microStrength;
    }

    @Override
    public Rotation smooth(Rotation from, Rotation target, float hSpeed, float vSpeed) {
        float hs = hSpeed > 0 ? hSpeed : baseHSpeed;
        float vs = vSpeed > 0 ? vSpeed : baseVSpeed;
        
        RotationDelta diff = from.rotationDeltaTo(target);
        float rotDiff = diff.length();
        if (rotDiff < 0.001f) {
            currentHSpeed = 0;
            currentVSpeed = 0;
            return target;
        }

        // Reset overshoot if target changed significantly
        if (overshooting && overshootTicks > 3 && rotDiff > 10.0f) {
            overshooting = false;
        }

        // Handle overshoot correction
        if (overshooting) {
            overshootTicks++;
            float recoveryYaw = overshootYawOffset * (float) Math.pow(0.55, overshootTicks);
            float recoveryPitch = overshootPitchOffset * (float) Math.pow(0.55, overshootTicks);

            if (overshootTicks > 10 || (Math.abs(recoveryYaw) < 0.05f && Math.abs(recoveryPitch) < 0.05f)) {
                overshooting = false;
                return target;
            }

            return new Rotation(
                target.yaw() + recoveryYaw,
                MathHelper.clamp(target.pitch() + recoveryPitch, -90f, 90f)
            );
        }

        float distanceFactor = MathHelper.clamp(rotDiff / 30.0f, 0.15f, 1.0f);
        float lineYaw = Math.abs(diff.deltaYaw() / rotDiff);
        float linePitch = Math.abs(diff.deltaPitch() / rotDiff);

        float targetHSpeed = hs * distanceFactor;
        float targetVSpeed = vs * distanceFactor;

        // Smooth velocity with inertia (slower accel when further from target speed)
        float accelFactor = 0.15f;
        currentHSpeed += (targetHSpeed - currentHSpeed) * accelFactor;
        currentVSpeed += (targetVSpeed - currentVSpeed) * accelFactor;

        float h = Math.max(currentHSpeed * lineYaw, 0.01f);
        float v = Math.max(currentVSpeed * linePitch, 0.01f);

        Rotation stepped = new Rotation(
            from.yaw() + MathHelper.clamp(diff.deltaYaw(), -h, h),
            MathHelper.clamp(from.pitch() + MathHelper.clamp(diff.deltaPitch(), -v, v), -90f, 90f)
        );

        // Overshoot trigger: near target with random chance
        if (rotDiff < 6.0f && overshootChance > 0 && rng.nextFloat() < overshootChance) {
            overshooting = true;
            overshootTicks = 0;
            overshootYawOffset = (rng.nextFloat() - 0.5f) * 2 * overshootAmount;
            overshootPitchOffset = (rng.nextFloat() - 0.5f) * 2 * Math.min(overshootAmount * 0.3f, 3.0f);

            float overYaw = MathHelper.clamp(diff.deltaYaw() + overshootYawOffset, -h * 2, h * 2);
            float overPitch = MathHelper.clamp(diff.deltaPitch() + overshootPitchOffset, -v * 2, v * 2);
            return new Rotation(
                from.yaw() + overYaw,
                MathHelper.clamp(from.pitch() + overPitch, -90f, 90f)
            );
        }

        if (microStrength > 0) {
            float targetMicroY = (rng.nextFloat() - 0.5f) * 2 * microStrength * 0.15f;
            float targetMicroP = (rng.nextFloat() - 0.5f) * 2 * microStrength * 0.08f;
            microYaw += (targetMicroY - microYaw) * 0.3f;
            microPitch += (targetMicroP - microPitch) * 0.3f;

            stepped = new Rotation(
                stepped.yaw() + microYaw,
                MathHelper.clamp(stepped.pitch() + microPitch, -90f, 90f)
            );
        } else {
            microYaw = 0;
            microPitch = 0;
        }

        return stepped;
    }

    @Override
    public int calculateTicks(Rotation from, Rotation target) {
        RotationDelta diff = from.rotationDeltaTo(target);
        float hTicks = Math.abs(diff.deltaYaw()) / Math.max(baseHSpeed, 0.01f);
        float vTicks = Math.abs(diff.deltaPitch()) / Math.max(baseVSpeed, 0.01f);
        return MathHelper.ceil(Math.max(hTicks, vTicks));
    }

    @Override
    public boolean running() { return true; }
}
