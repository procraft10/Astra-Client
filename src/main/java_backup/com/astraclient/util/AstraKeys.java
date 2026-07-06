package com.astraclient.util;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.class_2960;
import net.minecraft.class_304;
import net.minecraft.class_3675;
import org.lwjgl.glfw.GLFW;

public final class AstraKeys {
    public static class_304 CLICK_GUI;

    private AstraKeys() {
    }

    public static void register() {
        CLICK_GUI = KeyBindingHelper.registerKeyBinding(new class_304(
                "key.astra-client.click_gui",
                class_3675.class_307.field_1668,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                class_304.class_11900.method_74698(class_2960.method_60655("astra-client", "astra"))
        ));
    }
}
