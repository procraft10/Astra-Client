package com.astraclient.gui;

import com.astraclient.AstraClient;
import com.astraclient.module.Module;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;

import java.util.Comparator;

public final class HudRenderer {
    private static String nowPlaying;
    private static long expiry;

    private HudRenderer() {
    }

    public static void setNowPlaying(String track) {
        nowPlaying = track;
        expiry = track != null ? System.currentTimeMillis() + 5000 : 0;
    }

    public static String now() {
        return nowPlaying != null && System.currentTimeMillis() < expiry ? nowPlaying : null;
    }

    public static void register() {
        HudRenderCallback.EVENT.register((drawContext, tickDelta) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.options.hudHidden || client.player == null) {
                return;
            }
            int sw = client.getWindow().getScaledWidth();
            drawContext.getMatrices().push();
            drawContext.getMatrices().translate(sw - 4, 4, 0);
            drawContext.getMatrices().scale(0.75f, 0.75f, 1f);
            drawContext.drawTextWithShadow(client.textRenderer, "ASTRA", 0, 0, 0xFF84C9EE);
            drawContext.getMatrices().pop();
            int y = 22;
            for (Module module : AstraClient.MODULES.enabled().stream().sorted(Comparator.comparing(Module::name)).toList()) {
                drawContext.drawTextWithShadow(client.textRenderer, module.name(), 8, y, 0xFFFFFFFF);
                y += 11;
            }

            String np = now();
            if (np != null) {
                drawContext.drawTextWithShadow(client.textRenderer, "Now Playing: " + np, 8, y + 5, 0xFF00A8CC);
            }
        });
    }
}