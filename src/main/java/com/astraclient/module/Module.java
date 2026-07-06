package com.astraclient.module;

import com.astraclient.AstraClient;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.Keybind;
import com.astraclient.module.setting.Setting;
import com.astraclient.module.setting.SettingGroup;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;

public abstract class Module {
    private final String name;
    private final String description;
    private final Category category;
    private final List<Setting<?>> allSettings = new ArrayList<>();
    private final Map<String, SettingGroup> groups = new LinkedHashMap<>();
    private boolean enabled;
    private Keybind keybind = Keybind.none();
    private boolean keybindHold;

    private final BoolSetting hidden = new BoolSetting("Hide in Module List", false);

    // HUD layout state
    private int hudX;
    private int hudY;
    private double hudScale = 1.0;

    protected Module(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
        groups.put("", null);
    }

    public final void setEnabled(boolean enabled) {
        if (this.enabled == enabled) return;
        this.enabled = enabled;
        AstraClient.MODULES.markDirty();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        if (enabled) onEnable(client);
        else onDisable(client);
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
        allSettings.add(setting);
        return setting;
    }

    protected <T extends Setting<?>> T setting(String group, T setting) {
        SettingGroup sg = groups.get(group);
        if (sg == null) {
            sg = new SettingGroup(group);
            groups.put(group, sg);
        }
        sg.add(setting);
        allSettings.add(setting);
        return setting;
    }

    public boolean hasGroups() { return groups.size() > 1 || (groups.size() == 1 && !groups.containsKey("")); }

    public List<SettingGroup> groups() {
        List<SettingGroup> list = new ArrayList<>(groups.values());
        list.removeIf(g -> g == null || g.settings().isEmpty());
        return Collections.unmodifiableList(list);
    }

    public String name() { return name; }
    public String description() { return description; }
    public Category category() { return category; }
    public boolean enabled() { return enabled; }
    public boolean isHiddenFromList() { return hidden.get(); }

    public Keybind keybind() { return keybind; }
    public void setKeybind(Keybind keybind) { this.keybind = keybind; }
    public boolean keybindHold() { return keybindHold; }
    public void setKeybindHold(boolean hold) { this.keybindHold = hold; }

    public int hudX() { return hudX; }
    public void hudX(int x) { hudX = x; }
    public int hudY() { return hudY; }
    public void hudY(int y) { hudY = y; }
    public double hudScale() { return hudScale; }
    public void hudScale(double s) { hudScale = s; }

    public List<Setting<?>> settings() {
        List<Setting<?>> all = new ArrayList<>(allSettings);
        all.add(hidden);
        return Collections.unmodifiableList(all);
    }
}
