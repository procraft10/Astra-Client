package com.astraclient.rotation.processor;

import com.astraclient.module.impl.combat.Rotation;
import net.minecraft.util.math.MathHelper;

public final class InterpolationAngleSmooth implements AngleSmooth {

    private final float baseSpeed;

    public InterpolationAngleSmooth(float baseSpeed) {
        this.baseSpeed = baseSpeed;
    }

    @Override
    public Rotation smooth(Rotation from, Rotation target, float hSpeed, float vSpeed) {
        float hs = hSpeed > 0 ? hSpeed : baseSpeed;
        float vs = vSpeed > 0 ? vSpeed : baseSpeed;
        
        var diff = from.rotationDeltaTo(target);
        float rotDiff = diff.length();
        if (rotDiff < 0.001f) return target;

        float delta = (hs + vs) * 0.5f * 0.05f;
        float factor = Math.min(delta / Math.max(rotDiff, 0.01f), 1.0f);
        return new Rotation(
            from.yaw() + diff.deltaYaw() * factor,
            MathHelper.clamp(from.pitch() + diff.deltaPitch() * factor, -90f, 90f)
        );
    }

    @Override
    public int calculateTicks(Rotation from, Rotation target) {
        var diff = from.rotationDeltaTo(target);
        return MathHelper.ceil(diff.length() / Math.max(baseSpeed, 0.01f));
    }

    @Override
    public boolean running() { return true; }
}
