package com.astraclient.util;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.util.Identifier;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class AstraKeys {
    public static KeyBinding CLICK_GUI;

    private AstraKeys() {
    }

    public static void register() {
        CLICK_GUI = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.astra-client.click_gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyBinding.Category.create(Identifier.of("astra-client", "astra"))
        ));
    }
}
