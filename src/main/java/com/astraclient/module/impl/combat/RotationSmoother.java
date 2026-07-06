package com.astraclient.module.impl.combat;

import net.minecraft.util.math.MathHelper;

public final class RotationSmoother {

    public static float smoothStep(float t) {
        return t * t * (3f - 2f * t);
    }

    public static float smootherStep(float t) {
        return t * t * t * (t * (t * 6f - 15f) + 10f);
    }

    public static float bezier(float t) {
        float c = 1f - t;
        return 3f * c * c * t + 3f * c * t * t + t * t * t;
    }

    public static float easeOut(float t) {
        return 1f - (1f - t) * (1f - t);
    }

    public static float easeIn(float t) {
        return t * t;
    }

    public static Rotation lerpRotation(Rotation from, Rotation to, float progress, float yawSpeed, float pitchSpeed) {
        float clamped = MathHelper.clamp(progress, 0f, 1f);
        float yawDiff = MathHelper.wrapDegrees(to.yaw() - from.yaw());
        float pitchDiff = to.pitch() - from.pitch();

        float maxYaw = yawSpeed * clamped;
        float maxPitch = pitchSpeed * clamped;

        float stepYaw = MathHelper.clamp(yawDiff, -maxYaw, maxYaw);
        float stepPitch = MathHelper.clamp(pitchDiff, -maxPitch, maxPitch);

        float newYaw = from.yaw() + stepYaw;
        float newPitch = MathHelper.clamp(from.pitch() + stepPitch, -90f, 90f);

        return new Rotation(newYaw, newPitch);
    }

    public static Rotation bezierRotation(Rotation from, Rotation to, float t, float yawSpeed, float pitchSpeed) {
        float eased = bezier(t);
        return lerpRotation(from, to, eased, yawSpeed, pitchSpeed);
    }

    public static Rotation smootherStepRotation(Rotation from, Rotation to, float t, float yawSpeed, float pitchSpeed) {
        float eased = smootherStep(t);
        return lerpRotation(from, to, eased, yawSpeed, pitchSpeed);
    }

    public static float angleDelta(float from, float to) {
        return MathHelper.wrapDegrees(to - from);
    }

    public static boolean withinThreshold(Rotation current, Rotation target, float yawThreshold, float pitchThreshold) {
        return Math.abs(angleDelta(current.yaw(), target.yaw())) <= yawThreshold
            && Math.abs(angleDelta(current.pitch(), target.pitch())) <= pitchThreshold;
    }
}
