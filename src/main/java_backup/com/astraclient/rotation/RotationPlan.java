package com.astraclient.rotation;

public record RotationPlan(RotationMode mode, float yaw, float pitch, double smoothing, double randomSpeedPercent) {
    public static RotationPlan off() {
        return new RotationPlan(RotationMode.OFF, 0.0f, 0.0f, 0.0, 0.0);
    }
}
