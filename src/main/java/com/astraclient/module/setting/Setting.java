package com.astraclient.module.setting;

import java.util.function.Supplier;

public abstract class Setting<T> {
    private final String name;
    private final String description;
    private T value;
    private Supplier<Boolean> visibilitySupplier = () -> true;

    protected Setting(String name, T value) {
        this(name, value, null);
    }

    protected Setting(String name, T value, String description) {
        this.name = name;
        this.value = value;
        this.description = description;
    }

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public T get() {
        return value;
    }

    public void set(T value) {
        this.value = value;
    }

    public boolean isVisible() {
        return visibilitySupplier.get();
    }

    public void setVisibilityCondition(Supplier<Boolean> condition) {
        this.visibilitySupplier = condition;
    }
}
