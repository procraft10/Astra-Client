package com.astraclient.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.function.Consumer;

public class AstraButtonPanel {
    private static final int GAP = 11;
    private static final int OFFSET_Y = 30;

    private final Text[] labels;
    private final Consumer<Integer> onClick;

    public AstraButtonPanel(Text[] labels, Consumer<Integer> onClick) {
        this.labels = labels;
        this.onClick = onClick;
    }

    public void render(DrawContext ctx, int mx, int my, int screenW, int screenH) {
        int totalH = labels.length * AstraButtonStyle.BTN_H + (labels.length - 1) * GAP;
        int sy = (screenH - totalH) / 2 + OFFSET_Y;
        int bx = (screenW - AstraButtonStyle.BTN_W) / 2;

        for (int i = 0; i < labels.length; i++) {
            int by = sy + i * (AstraButtonStyle.BTN_H + GAP);
            boolean hov = AstraButtonStyle.isHovered(mx, my, bx, by, AstraButtonStyle.BTN_W, AstraButtonStyle.BTN_H);
            AstraButtonStyle.drawButton(ctx, bx, by, AstraButtonStyle.BTN_W, AstraButtonStyle.BTN_H, hov);
            AstraButtonStyle.drawCenteredText(ctx, labels[i], bx, by, AstraButtonStyle.BTN_W, AstraButtonStyle.BTN_H, hov);
        }
    }

    public boolean mouseClicked(double mx, double my, int screenW, int screenH) {
        int totalH = labels.length * AstraButtonStyle.BTN_H + (labels.length - 1) * GAP;
        int sy = (screenH - totalH) / 2 + OFFSET_Y;
        int bx = (screenW - AstraButtonStyle.BTN_W) / 2;
        for (int i = 0; i < labels.length; i++) {
            int by = sy + i * (AstraButtonStyle.BTN_H + GAP);
            if (AstraButtonStyle.isHovered(mx, my, bx, by, AstraButtonStyle.BTN_W, AstraButtonStyle.BTN_H)) {
                onClick.accept(i);
                return true;
            }
        }
        return false;
    }
}
