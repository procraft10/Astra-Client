package com.astraclient.gui;

import com.astraclient.AstraClient;
import com.astraclient.module.Module;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.class_310;
import java.util.Comparator;

public final class HudRenderer {
    private HudRenderer() {
    }

    public static void register() {
        HudRenderCallback.EVENT.register((drawContext, tickDelta) -> {
            class_310 client = class_310.method_1551();
            if (client.field_1690.field_1842 || client.field_1724 == null) {
                return;
            }
            drawContext.method_25303(client.field_1772, "ASTRA", 8, 8, 0xFF84C9EE);
            int y = 22;
            for (Module module : AstraClient.MODULES.enabled().stream().sorted(Comparator.comparing(Module::name)).toList()) {
                drawContext.method_25303(client.field_1772, module.name(), 8, y, 0xFFFFFFFF);
                y += 11;
            }
        });
    }
}
