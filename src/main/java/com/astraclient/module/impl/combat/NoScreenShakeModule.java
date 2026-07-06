package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import net.minecraft.client.MinecraftClient;

public final class NoScreenShakeModule extends Module {
    private static NoScreenShakeModule instance;

    public NoScreenShakeModule() {
        super("NoScreenShake", "Removes the camera shake when taking damage.", Category.COMBAT);
        instance = this;
    }

    public static NoScreenShakeModule getInstance() { return instance; }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;
        if (client.player.hurtTime > 0) {
            client.player.hurtTime = 0;
        }
    }
}
