package com.astraclient.config;

import com.astraclient.module.Module;
import com.astraclient.module.ModuleManager;
import com.astraclient.module.setting.Setting;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path configPath;

    public ConfigManager(String modId) {
        this.configPath = FabricLoader.getInstance().getConfigDir().resolve(modId).resolve("global.json");
    }

    public void load(ModuleManager modules) {
        if (!Files.exists(configPath)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(configPath)) {
            JsonObject root = GSON.fromJson(reader, JsonObject.class);
            JsonObject moduleJson = root.getAsJsonObject("modules");
            if (moduleJson == null) {
                return;
            }
            for (Module module : modules.all()) {
                JsonObject entry = moduleJson.getAsJsonObject(module.name());
                if (entry == null) {
                    continue;
                }
                if (entry.has("enabled")) {
                    module.setEnabled(entry.get("enabled").getAsBoolean());
                }
                if (entry.has("keybind")) {
                    module.setKeybind(entry.get("keybind").getAsInt());
                }
            }
        } catch (IOException ignored) {
        }
    }

    public void save(ModuleManager modules) {
        JsonObject root = new JsonObject();
        JsonObject moduleJson = new JsonObject();
        for (Module module : modules.all()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("enabled", module.enabled());
            entry.addProperty("keybind", module.keybind());
            JsonObject settings = new JsonObject();
            for (Setting<?> setting : module.settings()) {
                Object value = setting.get();
                if (value instanceof Number number) {
                    settings.addProperty(setting.name(), number);
                } else if (value instanceof Boolean bool) {
                    settings.addProperty(setting.name(), bool);
                } else {
                    settings.addProperty(setting.name(), String.valueOf(value));
                }
            }
            entry.add("settings", settings);
            moduleJson.add(module.name(), entry);
        }
        root.add("modules", moduleJson);
        try {
            Files.createDirectories(configPath.getParent());
            try (Writer writer = Files.newBufferedWriter(configPath)) {
                GSON.toJson(root, writer);
            }
        } catch (IOException ignored) {
        }
    }
}
