package com.astraclient.gui;

import net.minecraft.class_332;

public final class AstraButtonStyle {
    public static final int BG_COLOR = 0xFF1A1A2E;
    public static final int HOVER_COLOR = 0xFF16213E;
    public static final int ACCENT_COLOR = 0xFF00E5FF;
    public static final int TEXT_COLOR = 0xFFCCCCCC;
    public static final int RADIUS = 4;

    public static void drawButtonBg(class_332 context, int x, int y, int w, int h, boolean hovered) {
        int color = hovered ? HOVER_COLOR : BG_COLOR;
        context.method_25294(x, y, x + w, y + h, 0xFF000000);
        context.method_25294(x + 1, y + 1, x + w - 1, y + h - 1, color);
        context.method_25294(x + 1, y + h - 1, x + w - 1, y + h, ACCENT_COLOR);
    }

    private AstraButtonStyle() {}
}
