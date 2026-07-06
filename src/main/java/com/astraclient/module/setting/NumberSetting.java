package com.astraclient.module.setting;

public final class NumberSetting extends Setting<Double> {
    private final double min;
    private final double max;
    private final double step;

    public NumberSetting(String name, double value, double min, double max, double step) {
        super(name, clamp(value, min, max));
        this.min = min;
        this.max = max;
        this.step = step;
    }

    public NumberSetting(String name, double value, double min, double max, double step, String description) {
        super(name, clamp(value, min, max), description);
        this.min = min;
        this.max = max;
        this.step = step;
    }

    @Override
    public void set(Double value) {
        super.set(clamp(value, min, max));
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public double step() {
        return step;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
