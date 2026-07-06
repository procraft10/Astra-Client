package com.astraclient.module.setting;

public final class TextSetting extends Setting<String> {
    public TextSetting(String name, String value) {
        super(name, value);
    }

    public TextSetting(String name, String value, String description) {
        super(name, value, description);
    }
}
