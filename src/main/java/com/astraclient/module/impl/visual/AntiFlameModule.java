package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import net.minecraft.client.MinecraftClient;

public final class AntiFlameModule extends Module {
    private static AntiFlameModule instance;

    public AntiFlameModule() {
        super("AntiFlame", "Removes the screen fire overlay when on fire.", Category.VISUAL);
        instance = this;
    }

    public static AntiFlameModule getInstance() { return instance; }
}
