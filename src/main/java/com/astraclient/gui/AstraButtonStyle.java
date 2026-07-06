package com.astraclient.gui;

import com.astraclient.theme.ThemeManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public final class AstraButtonStyle {
    public static final int BTN_W = 140;
    public static final int BTN_H = 28;

    private AstraButtonStyle() {
    }

    public static void drawButton(DrawContext ctx, int x, int y, int w, int h, boolean hover) {
        int accent = ThemeManager.accent();
        int accent2 = ThemeManager.accent2();
        int accentA = (accent & 0x00FFFFFF) | 0xAA000000;
        int accentFull = accent;
        int accent2Full = accent2;
        int bg = ThemeManager.panel();
        int bgA = (bg & 0x00FFFFFF) | 0x88000000;

        if (hover) drawGlow(ctx, x, y, w, h, accent);
        ctx.fill(x, y, x + w, y + h, hover ? accentA : bgA);
        ctx.fill(x, y, x + w, y + 1, accent2Full);
        ctx.fill(x, y + h - 1, x + w, y + h, accentFull);
        ctx.fill(x, y, x + 1, y + h, accentFull);
        ctx.fill(x + w - 1, y, x + w, y + h, accentFull);
    }

    public static void drawCenteredText(DrawContext ctx, Text label, int x, int y, int w, int h, boolean hover) {
        var tr = MinecraftClient.getInstance().textRenderer;
        ctx.drawCenteredTextWithShadow(tr, label, x + w / 2, y + (h - 8) / 2, hover ? 0xFFFFFFFF : ThemeManager.muted());
    }

    public static boolean isHovered(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    public static void drawGlow(DrawContext ctx, int x, int y, int w, int h, int accent) {
        int r = (accent >> 16) & 0xFF;
        int g = (accent >> 8) & 0xFF;
        int b = accent & 0xFF;
        ctx.fill(x - 8, y - 8, x + w + 8, y + h + 8, (r << 16) | (g << 8) | b | 0x0C000000);
        ctx.fill(x - 5, y - 5, x + w + 5, y + h + 5, (r << 16) | (g << 8) | b | 0x18000000);
        ctx.fill(x - 3, y - 3, x + w + 3, y + h + 3, (r << 16) | (g << 8) | b | 0x40000000);
        ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, (r << 16) | (g << 8) | b | 0x70000000);
    }
}
