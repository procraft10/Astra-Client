package com.astraclient.module.impl.combat;

public final class RotationDelta {
    private final float deltaYaw;
    private final float deltaPitch;

    public RotationDelta(float deltaYaw, float deltaPitch) {
        this.deltaYaw = deltaYaw;
        this.deltaPitch = deltaPitch;
    }

    public float deltaYaw() {
        return deltaYaw;
    }

    public float deltaPitch() {
        return deltaPitch;
    }

    public float length() {
        return (float) Math.hypot(deltaYaw, deltaPitch);
    }
}
