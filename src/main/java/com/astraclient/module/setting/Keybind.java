package com.astraclient.module.setting;

import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

public final class Keybind {
    private boolean isKey;
    private int value;
    private int modifiers;

    private Keybind(boolean isKey, int value, int modifiers) {
        this.isKey = isKey;
        this.value = value;
        this.modifiers = modifiers;
    }

    public static Keybind none() {
        return new Keybind(true, GLFW.GLFW_KEY_UNKNOWN, 0);
    }

    public static Keybind fromKey(int key) {
        return new Keybind(true, key, 0);
    }

    public static Keybind fromKey(int key, int modifiers) {
        return new Keybind(true, key, modifiers);
    }

    public static Keybind fromButton(int button) {
        return new Keybind(false, button, 0);
    }

    public int value() {
        return value;
    }

    public boolean isSet() {
        return value != GLFW.GLFW_KEY_UNKNOWN;
    }

    public boolean isKey() {
        return isKey;
    }

    public boolean hasMods() {
        return isKey && modifiers != 0;
    }

    public void set(boolean isKey, int value, int modifiers) {
        this.isKey = isKey;
        this.value = value;
        this.modifiers = modifiers;
    }

    public void reset() {
        set(true, GLFW.GLFW_KEY_UNKNOWN, 0);
    }

    public boolean canBindTo(boolean isKey, int value, int modifiers) {
        if (isKey) {
            if (modifiers != 0 && isKeyMod(value)) return false;
            return value != GLFW.GLFW_KEY_UNKNOWN && value != GLFW.GLFW_KEY_ESCAPE;
        }
        return value != GLFW.GLFW_MOUSE_BUTTON_LEFT && value != GLFW.GLFW_MOUSE_BUTTON_RIGHT;
    }

    public boolean matches(boolean isKey, int value, int modifiers) {
        if (!isSet() || this.isKey != isKey) return false;
        if (!hasMods()) return this.value == value;
        return this.value == value && this.modifiers == modifiers;
    }

    public boolean isPressed() {
        if (!isSet()) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null || client.getWindow().getHandle() == 0) return false;
        long handle = client.getWindow().getHandle();
        if (isKey) {
            return GLFW.glfwGetKey(handle, value) == GLFW.GLFW_PRESS;
        } else {
            return GLFW.glfwGetMouseButton(handle, value) == GLFW.GLFW_PRESS;
        }
    }

    private boolean isKeyMod(int key) {
        return key >= GLFW.GLFW_KEY_LEFT_SHIFT && key <= GLFW.GLFW_KEY_RIGHT_SUPER;
    }

    @Override
    public String toString() {
        if (!isSet()) return "None";
        if (!isKey) return getButtonName(value);
        if (modifiers == 0) return getKeyName(value);

        StringBuilder sb = new StringBuilder();
        if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0) sb.append("Ctrl + ");
        if ((modifiers & GLFW.GLFW_MOD_SUPER) != 0) sb.append("Cmd + ");
        if ((modifiers & GLFW.GLFW_MOD_ALT) != 0) sb.append("Alt + ");
        if ((modifiers & GLFW.GLFW_MOD_SHIFT) != 0) sb.append("Shift + ");
        sb.append(getKeyName(value));
        return sb.toString();
    }

    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        obj.addProperty("isKey", isKey);
        obj.addProperty("value", value);
        obj.addProperty("modifiers", modifiers);
        return obj;
    }

    public static Keybind fromJson(JsonObject obj) {
        if (obj == null) return Keybind.none();
        boolean isKey = obj.has("isKey") ? obj.get("isKey").getAsBoolean() : true;
        int value = obj.has("value") ? obj.get("value").getAsInt() : GLFW.GLFW_KEY_UNKNOWN;
        int modifiers = obj.has("modifiers") ? obj.get("modifiers").getAsInt() : 0;
        return new Keybind(isKey, value, modifiers);
    }

    public static String getKeyName(int key) {
        if (key <= 0) return "None";
        String name = GLFW.glfwGetKeyName(key, 0);
        if (name != null) return name.toUpperCase();
        if (key == GLFW.GLFW_KEY_SPACE) return "SPACE";
        if (key == GLFW.GLFW_KEY_LEFT_SHIFT) return "LEFT SHIFT";
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) return "RIGHT SHIFT";
        if (key == GLFW.GLFW_KEY_LEFT_CONTROL) return "LEFT CONTROL";
        if (key == GLFW.GLFW_KEY_RIGHT_CONTROL) return "RIGHT CONTROL";
        if (key == GLFW.GLFW_KEY_LEFT_ALT) return "LEFT ALT";
        if (key == GLFW.GLFW_KEY_RIGHT_ALT) return "RIGHT ALT";
        if (key == GLFW.GLFW_KEY_LEFT_SUPER) return "LEFT SUPER";
        if (key == GLFW.GLFW_KEY_RIGHT_SUPER) return "RIGHT SUPER";
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F25) return "F" + (key - GLFW.GLFW_KEY_F1 + 1);
        return "KEY_" + key;
    }

    public static String getButtonName(int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) return "LMB";
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) return "RMB";
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) return "M3";
        return "MB" + (button - GLFW.GLFW_MOUSE_BUTTON_1 + 1);
    }
}
