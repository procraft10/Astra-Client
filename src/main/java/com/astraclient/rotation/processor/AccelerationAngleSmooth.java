package com.astraclient.rotation.processor;

import com.astraclient.module.impl.combat.Rotation;
import net.minecraft.util.math.MathHelper;

public final class AccelerationAngleSmooth implements AngleSmooth {

    private final float maxHSpeed;
    private final float maxVSpeed;
    private final float acceleration;

    private float currentHSpeed;
    private float currentVSpeed;

    public AccelerationAngleSmooth(float maxHSpeed, float maxVSpeed, float acceleration) {
        this.maxHSpeed = maxHSpeed;
        this.maxVSpeed = maxVSpeed;
        this.acceleration = acceleration;
    }

    @Override
    public Rotation smooth(Rotation from, Rotation target, float hSpeed, float vSpeed) {
        var diff = from.rotationDeltaTo(target);
        float rotDiff = diff.length();
        if (rotDiff < 0.001f) {
            currentHSpeed = 0;
            currentVSpeed = 0;
            return target;
        }

        float lineYaw = Math.abs(diff.deltaYaw() / rotDiff);
        float linePitch = Math.abs(diff.deltaPitch() / rotDiff);

        // Use provided speeds or fall back to max speeds
        float targetMaxH = hSpeed > 0 ? hSpeed : maxHSpeed;
        float targetMaxV = vSpeed > 0 ? vSpeed : maxVSpeed;

        // Accelerate
        currentHSpeed = Math.min(currentHSpeed + acceleration, targetMaxH);
        currentVSpeed = Math.min(currentVSpeed + acceleration, targetMaxV);

        float h = currentHSpeed * lineYaw;
        float v = currentVSpeed * linePitch;

        return new Rotation(
            from.yaw() + MathHelper.clamp(diff.deltaYaw(), -h, h),
            MathHelper.clamp(from.pitch() + MathHelper.clamp(diff.deltaPitch(), -v, v), -90f, 90f)
        );
    }

    @Override
    public int calculateTicks(Rotation from, Rotation target) {
        var diff = from.rotationDeltaTo(target);
        float hTicks = Math.abs(diff.deltaYaw()) / Math.max(maxHSpeed, 0.01f);
        float vTicks = Math.abs(diff.deltaPitch()) / Math.max(maxVSpeed, 0.01f);
        return MathHelper.ceil(Math.max(hTicks, vTicks));
    }

    @Override
    public boolean running() { return true; }

    public void reset() { currentHSpeed = 0; currentVSpeed = 0; }
}
