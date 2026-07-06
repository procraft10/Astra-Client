package com.astraclient.rotation.processor;

import com.astraclient.module.impl.combat.Rotation;
import net.minecraft.util.math.MathHelper;

public final class SigmoidAngleSmooth implements AngleSmooth {

    private final float baseHSpeed;
    private final float baseVSpeed;
    private final float steepness;

    public SigmoidAngleSmooth(float baseHSpeed, float baseVSpeed, float steepness) {
        this.baseHSpeed = baseHSpeed;
        this.baseVSpeed = baseVSpeed;
        this.steepness = steepness;
    }

    @Override
    public Rotation smooth(Rotation from, Rotation target, float hSpeed, float vSpeed) {
        float hs = hSpeed > 0 ? hSpeed : baseHSpeed;
        float vs = vSpeed > 0 ? vSpeed : baseVSpeed;
        
        var diff = from.rotationDeltaTo(target);
        float rotDiff = diff.length();
        if (rotDiff < 0.001f) return target;

        // Sigmoid factor: starts slow, speeds up, slows down near target
        float progress = Math.min(rotDiff / Math.max(hs, vs), 1.0f);
        float sigmoid = 1.0f / (1.0f + (float) Math.exp(-steepness * (progress - 0.5f)));
        float factor = MathHelper.lerp(sigmoid, 0.1f, 1.0f);

        float lineYaw = Math.abs(diff.deltaYaw() / rotDiff) * hs * factor;
        float linePitch = Math.abs(diff.deltaPitch() / rotDiff) * vs * factor;

        return new Rotation(
            from.yaw() + MathHelper.clamp(diff.deltaYaw(), -lineYaw, lineYaw),
            MathHelper.clamp(from.pitch() + MathHelper.clamp(diff.deltaPitch(), -linePitch, linePitch), -90f, 90f)
        );
    }

    @Override
    public int calculateTicks(Rotation from, Rotation target) {
        var diff = from.rotationDeltaTo(target);
        float hTicks = Math.abs(diff.deltaYaw()) / Math.max(baseHSpeed, 0.01f);
        float vTicks = Math.abs(diff.deltaPitch()) / Math.max(baseVSpeed, 0.01f);
        return MathHelper.ceil(Math.max(hTicks, vTicks));
    }

    @Override
    public boolean running() { return true; }
}
