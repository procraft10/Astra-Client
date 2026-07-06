package com.astraclient.config;

import com.astraclient.client.RadioService;
import com.astraclient.gui.SimulatedArmorOverlay;
import com.astraclient.gui.SimulatedChestOverlay;
import com.astraclient.gui.SimulatedInventoryOverlay;
import com.astraclient.module.Module;
import com.astraclient.theme.ThemeManager;
import com.astraclient.module.ModuleManager;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.Keybind;
import com.astraclient.module.setting.Setting;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ConfigManager {
    private static final Logger LOG = LoggerFactory.getLogger("ConfigManager");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path configPath;

    public ConfigManager(String modId) {
        this.configPath = FabricLoader.getInstance().getConfigDir().resolve(modId).resolve("global.json");
        LOG.info("Config path: {}", configPath);
    }

    public void load(ModuleManager modules) {
        if (!Files.exists(configPath)) {
            LOG.info("Config file not found at {}, using defaults", configPath);
            return;
        }
        try (Reader reader = Files.newBufferedReader(configPath)) {
            JsonElement rootElement = GSON.fromJson(reader, JsonElement.class);
            if (rootElement == null || !rootElement.isJsonObject()) {
                LOG.warn("Config file at {} is not a valid JSON object, using defaults", configPath);
                return;
            }
            JsonObject root = rootElement.getAsJsonObject();

            JsonElement modulesElement = root.get("modules");
            if (modulesElement != null && modulesElement.isJsonObject()) {
                JsonObject moduleJson = modulesElement.getAsJsonObject();
                for (Module module : modules.all()) {
                    JsonElement entryElement = moduleJson.get(module.name());
                    if (entryElement == null || !entryElement.isJsonObject()) {
                        if (entryElement != null && !entryElement.isJsonObject()) {
                            LOG.warn("Config entry for module '{}' is not a JSON object (type: {}), skipping", module.name(), entryElement.getClass().getSimpleName());
                        }
                        continue;
                    }
                    JsonObject entry = entryElement.getAsJsonObject();

                    JsonElement enabledElement = entry.get("enabled");
                    if (enabledElement != null && enabledElement.isJsonPrimitive() && enabledElement.getAsJsonPrimitive().isBoolean()) {
                        module.setEnabled(enabledElement.getAsBoolean());
                    }

                    JsonElement keybindElement = entry.get("keybind");
                    if (keybindElement != null) {
                        if (keybindElement.isJsonObject()) {
                            module.setKeybind(Keybind.fromJson(keybindElement.getAsJsonObject()));
                        } else if (keybindElement.isJsonPrimitive() && keybindElement.getAsJsonPrimitive().isNumber()) {
                            int legacyKey = keybindElement.getAsInt();
                            module.setKeybind(legacyKey > 0 ? Keybind.fromKey(legacyKey) : Keybind.none());
                            LOG.info("Upgraded legacy numeric keybind for module '{}': {} -> Keybind", module.name(), legacyKey);
                        } else {
                            LOG.warn("Config keybind for module '{}' has unexpected type {}, using default", module.name(), keybindElement.getClass().getSimpleName());
                        }
                    }

                    JsonElement holdElement = entry.get("keybindHold");
                    if (holdElement != null && holdElement.isJsonPrimitive() && holdElement.getAsJsonPrimitive().isBoolean()) {
                        module.setKeybindHold(holdElement.getAsBoolean());
                    }

                    JsonElement hudXElement = entry.get("hudX");
                    if (hudXElement != null && hudXElement.isJsonPrimitive()) {
                        module.hudX(hudXElement.getAsInt());
                    }
                    JsonElement hudYElement = entry.get("hudY");
                    if (hudYElement != null && hudYElement.isJsonPrimitive()) {
                        module.hudY(hudYElement.getAsInt());
                    }
                    JsonElement hudScaleElement = entry.get("hudScale");
                    if (hudScaleElement != null && hudScaleElement.isJsonPrimitive()) {
                        module.hudScale(hudScaleElement.getAsDouble());
                    }

                    JsonElement settingsElement = entry.get("settings");
                    if (settingsElement != null && settingsElement.isJsonObject()) {
                        JsonObject settingsObj = settingsElement.getAsJsonObject();
                        for (Setting<?> setting : module.settings()) {
                            JsonElement valueElement = settingsObj.get(setting.name());
                            if (setting instanceof com.astraclient.module.setting.ListSetting listSetting) {
                                if (valueElement != null && valueElement.isJsonArray()) {
                                    Set<String> loaded = new HashSet<>();
                                    for (JsonElement elem : valueElement.getAsJsonArray()) {
                                        if (elem.isJsonPrimitive()) {
                                            loaded.add(elem.getAsString());
                                        }
                                    }
                                    ((Setting<Set<String>>) listSetting).set(loaded);
                                }
                            } else if (valueElement != null && valueElement.isJsonPrimitive()) {
                                if (setting instanceof EnumSetting<?> enumSetting) {
                                    String name = valueElement.getAsString();
                                    for (Enum<?> constant : enumSetting.type().getEnumConstants()) {
                                        if (constant.name().equals(name)) {
                                            ((Setting<Enum<?>>) enumSetting).set(constant);
                                            break;
                                        }
                                    }
                                } else {
                                    try {
                                        Object value = setting.get();
                                        if (value instanceof Boolean) {
                                            ((Setting<Boolean>) setting).set(valueElement.getAsBoolean());
                                        } else if (value instanceof Number) {
                                            if (value instanceof Integer) {
                                                ((Setting<Integer>) setting).set(valueElement.getAsInt());
                                            } else {
                                                ((Setting<Double>) setting).set(valueElement.getAsDouble());
                                            }
                                        } else {
                                            ((Setting<String>) setting).set(valueElement.getAsString());
                                        }
                                    } catch (Exception ignored) {
                                        // skip unparseable values (e.g. type mismatch from config changes)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (modulesElement != null) {
                LOG.warn("Config key 'modules' is not a JSON object (type: {}), regenerating", modulesElement.getClass().getSimpleName());
            }

            JsonElement radioElement = root.get("radio");
            if (radioElement != null && radioElement.isJsonObject()) {
                JsonObject radioJson = radioElement.getAsJsonObject();
                int index = radioJson.has("currentIndex") && radioJson.get("currentIndex").isJsonPrimitive()
                    ? radioJson.get("currentIndex").getAsInt() : -1;
                List<Integer> playlist = new ArrayList<>();

                JsonElement arrElement = radioJson.get("playlist");
                if (arrElement != null && arrElement.isJsonArray()) {
                    JsonArray arr = arrElement.getAsJsonArray();
                    for (int i = 0; i < arr.size(); i++) {
                        JsonElement elem = arr.get(i);
                        if (elem != null && elem.isJsonPrimitive()) {
                            playlist.add(elem.getAsInt());
                        }
                    }
                }

                if (index >= 0) {
                    RadioService.getInstance().setState(index, 0, playlist);
                }
            } else if (radioElement != null) {
                LOG.warn("Config key 'radio' is not a JSON object (type: {}), skipping", radioElement.getClass().getSimpleName());
            }

            JsonElement themeElement = root.get("theme");
            if (themeElement != null && themeElement.isJsonPrimitive()) {
                ThemeManager.setTheme(themeElement.getAsString());
            }

            JsonElement overlaysElement = root.get("overlays");
            if (overlaysElement != null && overlaysElement.isJsonObject()) {
                JsonObject ov = overlaysElement.getAsJsonObject();
                if (ov.has("armorX")) SimulatedArmorOverlay.setHudX(ov.get("armorX").getAsInt());
                if (ov.has("armorY")) SimulatedArmorOverlay.setHudY(ov.get("armorY").getAsInt());
                if (ov.has("armorScale")) SimulatedArmorOverlay.setHudScale(ov.get("armorScale").getAsDouble());
                if (ov.has("armorVertical")) SimulatedArmorOverlay.setVertical(ov.get("armorVertical").getAsBoolean());
                if (ov.has("inventoryX")) SimulatedInventoryOverlay.setHudX(ov.get("inventoryX").getAsInt());
                if (ov.has("inventoryY")) SimulatedInventoryOverlay.setHudY(ov.get("inventoryY").getAsInt());
                if (ov.has("inventoryScale")) SimulatedInventoryOverlay.setHudScale(ov.get("inventoryScale").getAsDouble());
                if (ov.has("chestX")) SimulatedChestOverlay.setHudX(ov.get("chestX").getAsInt());
                if (ov.has("chestY")) SimulatedChestOverlay.setHudY(ov.get("chestY").getAsInt());
                if (ov.has("chestScale")) SimulatedChestOverlay.setHudScale(ov.get("chestScale").getAsDouble());
            }
        } catch (IOException | JsonParseException e) {
            LOG.warn("Failed to load config from {}: {}. Using defaults.", configPath, e.getMessage());
        }
    }

    public void save(ModuleManager modules) {
        JsonObject root = new JsonObject();
        JsonObject moduleJson = new JsonObject();
        for (Module module : modules.all()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("enabled", module.enabled());
            entry.addProperty("keybindHold", module.keybindHold());
            entry.add("keybind", module.keybind().toJson());
            entry.addProperty("hudX", module.hudX());
            entry.addProperty("hudY", module.hudY());
            entry.addProperty("hudScale", module.hudScale());
            JsonObject settings = new JsonObject();
            for (Setting<?> setting : module.settings()) {
                Object value = setting.get();
                if (value instanceof Set<?> set) {
                    JsonArray arr = new JsonArray();
                    for (Object elem : set) {
                        arr.add(elem.toString());
                    }
                    settings.add(setting.name(), arr);
                } else if (value instanceof Number number) {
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

        JsonObject overlays = new JsonObject();
        overlays.addProperty("armorX", SimulatedArmorOverlay.getHudX());
        overlays.addProperty("armorY", SimulatedArmorOverlay.getHudY());
        overlays.addProperty("armorScale", SimulatedArmorOverlay.getHudScale());
        overlays.addProperty("armorVertical", SimulatedArmorOverlay.isVertical());
        overlays.addProperty("inventoryX", SimulatedInventoryOverlay.getHudX());
        overlays.addProperty("inventoryY", SimulatedInventoryOverlay.getHudY());
        overlays.addProperty("inventoryScale", SimulatedInventoryOverlay.getHudScale());
        overlays.addProperty("chestX", SimulatedChestOverlay.getHudX());
        overlays.addProperty("chestY", SimulatedChestOverlay.getHudY());
        overlays.addProperty("chestScale", SimulatedChestOverlay.getHudScale());
        root.add("overlays", overlays);

        root.addProperty("theme", ThemeManager.getThemeName());

        try {
            Files.createDirectories(configPath.getParent());
            try (Writer writer = Files.newBufferedWriter(configPath)) {
                GSON.toJson(root, writer);
            }
        } catch (IOException ignored) {
        }
    }
}
