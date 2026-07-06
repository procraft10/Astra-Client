package com.astraclient.module.setting;

public final class IntSetting extends Setting<Integer> {
    private final int min;
    private final int max;
    private final int step;

    public IntSetting(String name, int value, int min, int max) {
        this(name, value, min, max, 1, null);
    }

    public IntSetting(String name, int value, int min, int max, String description) {
        this(name, value, min, max, 1, description);
    }

    public IntSetting(String name, int value, int min, int max, int step) {
        this(name, value, min, max, step, null);
    }

    public IntSetting(String name, int value, int min, int max, int step, String description) {
        super(name, snap(value, min, max, step), description);
        this.min = min;
        this.max = max;
        this.step = step;
    }

    @Override
    public void set(Integer value) {
        super.set(clamp(value, min, max));
    }

    public int min() {
        return min;
    }

    public int max() {
        return max;
    }

    public int step() {
        return step;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int snap(int value, int min, int max, int step) {
        int snapped = Math.round((float) value / step) * step;
        return Math.max(min, Math.min(max, snapped));
    }
}
