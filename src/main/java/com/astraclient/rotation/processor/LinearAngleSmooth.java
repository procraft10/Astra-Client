package com.astraclient.rotation.processor;

import com.astraclient.module.impl.combat.Rotation;
import net.minecraft.util.math.MathHelper;

public final class LinearAngleSmooth implements AngleSmooth {

    private final float baseHSpeed;
    private final float baseVSpeed;

    public LinearAngleSmooth(float baseHSpeed, float baseVSpeed) {
        this.baseHSpeed = baseHSpeed;
        this.baseVSpeed = baseVSpeed;
    }

    @Override
    public Rotation smooth(Rotation from, Rotation target, float hSpeed, float vSpeed) {
        float hs = hSpeed > 0 ? hSpeed : baseHSpeed;
        float vs = vSpeed > 0 ? vSpeed : baseVSpeed;
        return from.towardsLinear(target, hs, vs);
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
