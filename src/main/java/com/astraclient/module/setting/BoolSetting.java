package com.astraclient.module.setting;

public final class BoolSetting extends Setting<Boolean> {
    public BoolSetting(String name, boolean value) {
        super(name, value);
    }

    public BoolSetting(String name, boolean value, String description) {
        super(name, value, description);
    }
}
