package com.astraclient.module.setting;

public final class EnumSetting<E extends Enum<E>> extends Setting<E> {
    private final Class<E> type;

    public EnumSetting(String name, E value, Class<E> type) {
        super(name, value);
        this.type = type;
    }

    public EnumSetting(String name, E value, Class<E> type, String description) {
        super(name, value, description);
        this.type = type;
    }

    public Class<E> type() {
        return type;
    }
}
