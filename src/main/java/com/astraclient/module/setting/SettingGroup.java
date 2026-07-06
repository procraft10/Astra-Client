package com.astraclient.module.setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SettingGroup {
    private final String name;
    private final List<Setting<?>> settings = new ArrayList<>();

    public SettingGroup(String name) {
        this.name = name;
    }

    public String name() { return name; }

    public List<Setting<?>> settings() {
        return Collections.unmodifiableList(settings);
    }

    public void add(Setting<?> setting) {
        settings.add(setting);
    }
}
