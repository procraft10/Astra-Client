package com.astraclient.module;

import com.astraclient.module.setting.Setting;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class Module {
    private final String name;
    private final String description;
    private final Category category;
    private final List<Setting<?>> settings = new ArrayList<>();
    private boolean enabled;
    private int keybind = -1;

    protected Module(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
    }

    public final void setEnabled(boolean enabled) {
        if (this.enabled == enabled) {
            return;
        }
        this.enabled = enabled;
        if (enabled) {
            onEnable(MinecraftClient.getInstance());
        } else {
            onDisable(MinecraftClient.getInstance());
        }
    }

    public final void toggle() {
        setEnabled(!enabled);
    }

    public void tick(MinecraftClient client) {
    }

    protected void onEnable(MinecraftClient client) {
    }

    protected void onDisable(MinecraftClient client) {
    }

    protected <T extends Setting<?>> T setting(T setting) {
        settings.add(setting);
        return setting;
    }

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public Category category() {
        return category;
    }

    public boolean enabled() {
        return enabled;
    }

    public int keybind() {
        return keybind;
    }

    public void setKeybind(int keybind) {
        this.keybind = keybind;
    }

    public List<Setting<?>> settings() {
        return Collections.unmodifiableList(settings);
    }
}
