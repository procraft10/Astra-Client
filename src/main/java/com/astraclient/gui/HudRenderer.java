package com.astraclient.gui;

import com.astraclient.client.RadioService;
import com.astraclient.theme.ThemeManager;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;

public final class HudRenderer {
    private HudRenderer() {
    }

    public static void register() {
        HudRenderCallback.EVENT.register((drawContext, tickDelta) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.options.hudHidden || client.player == null) {
                return;
            }
            drawContext.drawTextWithShadow(client.textRenderer, "ASTRA", 8, 8, ThemeManager.accent());

            RadioService radio = RadioService.getInstance();
            if (radio.isPlaying() && !radio.getNowPlaying().isEmpty()) {
                long elapsed = System.currentTimeMillis() - radio.getNowPlayingSince();
                int alpha;
                if (elapsed < 5000) {
                    alpha = 255;
                } else if (elapsed < 7000) {
                    alpha = (int)(255 - (elapsed - 5000) * 255 / 2000);
                } else {
                    alpha = 0;
                }
                if (alpha > 0) {
                    String text = "Now Playing: " + radio.getNowPlaying();
                    int x = drawContext.getScaledWindowWidth() / 2 - client.textRenderer.getWidth(text) / 2;
                    int color = (alpha << 24) | 0x00E5FF;
                    drawContext.drawTextWithShadow(client.textRenderer, text, x, 40, color);
                }
            }
        });
    }
}
