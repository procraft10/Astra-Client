package com.astraclient.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public final class AstraButtonStyle {
    public static final int BTN_W = 140;
    public static final int BTN_H = 28;

    public static final int NORMAL_BG = 0x88002030;
    public static final int NORMAL_BORDER = 0xAA00A8CC;
    public static final int NORMAL_TEXT = 0xFF88DDFF;
    public static final int HOVER_BG = 0xCC00A8CC;
    public static final int HOVER_BORDER = 0xFF00FFFF;
    public static final int HOVER_TEXT = 0xFFFFFFFF;

    private AstraButtonStyle() {
    }

    public static void drawButton(DrawContext ctx, int x, int y, int w, int h, boolean hover) {
        if (hover) drawGlow(ctx, x, y, w, h);
        ctx.fill(x, y, x + w, y + h, hover ? HOVER_BG : NORMAL_BG);
        int bc = hover ? HOVER_BORDER : NORMAL_BORDER;
        ctx.fill(x, y, x + w, y + 1, bc);
        ctx.fill(x, y + h - 1, x + w, y + h, bc);
        ctx.fill(x, y, x + 1, y + h, bc);
        ctx.fill(x + w - 1, y, x + w, y + h, bc);
    }

    public static void drawCenteredText(DrawContext ctx, Text label, int x, int y, int w, int h, boolean hover) {
        var tr = MinecraftClient.getInstance().textRenderer;
        ctx.drawCenteredTextWithShadow(tr, label, x + w / 2, y + (h - 8) / 2, hover ? HOVER_TEXT : NORMAL_TEXT);
    }

    public static boolean isHovered(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    public static void drawGlow(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x - 8, y - 8, x + w + 8, y + h + 8, 0x0C00D4FF);
        ctx.fill(x - 5, y - 5, x + w + 5, y + h + 5, 0x1800D4FF);
        ctx.fill(x - 3, y - 3, x + w + 3, y + h + 3, 0x4000D4FF);
        ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0x7000D4FF);
    }
}