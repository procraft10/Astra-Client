package com.astraclient.module;

import com.astraclient.module.setting.BoolSetting;

public final class PlaceholderModule extends Module {
    public PlaceholderModule(String name, String description, Category category) {
        super(name, description, category);
        setting(new BoolSetting("Enabled in config", true));
    }
}
