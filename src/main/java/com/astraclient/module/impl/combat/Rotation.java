package com.astraclient.module.impl.combat;

import com.astraclient.rotation.RotationManager;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class Rotation {
    public static final Rotation ZERO = new Rotation(0f, 0f);

    private final float yaw;
    private final float pitch;
    private final boolean isNormalized;

    public Rotation(float yaw, float pitch) {
        this(yaw, pitch, false);
    }

    public Rotation(float yaw, float pitch, boolean isNormalized) {
        this.yaw = yaw;
        this.pitch = pitch;
        this.isNormalized = isNormalized;
    }

    public float yaw() {
        return yaw;
    }

    public float pitch() {
        return pitch;
    }

    public boolean isNormalized() {
        return isNormalized;
    }

    public static Rotation fromRotationVec(Vec3d lookVec) {
        return fromRotationVec(lookVec.x, lookVec.y, lookVec.z);
    }

    public static Rotation fromRotationVec(double dx, double dy, double dz) {
        return new Rotation(
            MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(dz, dx)) - 90f),
            MathHelper.wrapDegrees((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))))
        );
    }

    public RotationDelta rotationDeltaTo(Rotation other) {
        return new RotationDelta(
            MathHelper.wrapDegrees(other.yaw - this.yaw),
            MathHelper.wrapDegrees(other.pitch - this.pitch)
        );
    }

    public float angleTo(Rotation other) {
        return Math.min(rotationDeltaTo(other).length(), 180f);
    }

    public Rotation towardsLinear(Rotation other, float horizontalFactor, float verticalFactor) {
        RotationDelta diff = this.rotationDeltaTo(other);
        float rotDiff = diff.length();
        if (rotDiff < 0.001f) return other;
        float lineYaw = Math.abs(diff.deltaYaw() / rotDiff) * horizontalFactor;
        float linePitch = Math.abs(diff.deltaPitch() / rotDiff) * verticalFactor;
        return new Rotation(
            this.yaw + MathHelper.clamp(diff.deltaYaw(), -lineYaw, lineYaw),
            MathHelper.clamp(this.pitch + MathHelper.clamp(diff.deltaPitch(), -linePitch, linePitch), -90f, 90f)
        );
    }

    public Rotation interpolateTo(Rotation other, float factor) {
        return new Rotation(
            this.yaw + (other.yaw - this.yaw) * factor,
            this.pitch + (other.pitch - this.pitch) * factor
        );
    }

    public Rotation normalize(Rotation reference) {
        return normalize(reference.yaw, reference.pitch);
    }

    public Rotation normalize(float refYaw, float refPitch) {
        if (isNormalized) return this;
        double g = RotationManager.gcd();
        RotationDelta diff = new Rotation(refYaw, refPitch).rotationDeltaTo(this);
        int g1 = (int) Math.round(diff.deltaYaw() / g);
        int g2 = (int) Math.round(diff.deltaPitch() / g);
        return new Rotation(
            refYaw + (float) (g1 * g),
            MathHelper.clamp(refPitch + (float) (g2 * g), -90f, 90f),
            true
        );
    }

    public Vec3d toLookVec() {
        float pitchRad = this.pitch * MathHelper.RADIANS_PER_DEGREE;
        float yawRad = this.yaw * MathHelper.RADIANS_PER_DEGREE;
        return new Vec3d(
            -MathHelper.sin(yawRad) * MathHelper.cos(pitchRad),
            -MathHelper.sin(pitchRad),
            MathHelper.cos(yawRad) * MathHelper.cos(pitchRad)
        );
    }

}
