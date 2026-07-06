package com.astraclient.gui;

import com.astraclient.theme.Theme;
import com.astraclient.theme.ThemeManager;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public final class ThemeSelectScreen extends Screen {
    private static final int PANEL_W = 260;
    private static final int ROW_H = 34;
    private static final int PAD = 10;
    private static final int SWATCH_W = 14;
    private static final int VISIBLE_ROWS = 6;
    private int scrollY;

    private final Screen parent;

    public ThemeSelectScreen(Screen parent) {
        super(Text.literal("Select Theme"));
        this.parent = parent;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);

        int contentH = Theme.ALL.length * ROW_H;
        int panelH = VISIBLE_ROWS * ROW_H + PAD * 2;
        int px = (width - PANEL_W) / 2;
        int py = (height - panelH) / 2;
        int listTop = py + PAD + 12;
        int listBottom = py + panelH - PAD;

        int maxScroll = Math.max(0, contentH - (listBottom - listTop));
        scrollY = Math.max(0, Math.min(scrollY, maxScroll));

        ctx.fill(px - 4, py - 4, px + PANEL_W + 4, py + panelH + 4, 0xFF000000);
        ctx.fill(px, py, px + PANEL_W, py + panelH, ThemeManager.bg());
        ctx.drawTextWithShadow(textRenderer, "Select Theme", px + PAD, py + 6, ThemeManager.accent());

        ctx.enableScissor(px + PAD, listTop, px + PANEL_W - PAD, listBottom);

        int iy = listTop - scrollY;
        for (Theme theme : Theme.ALL) {
            if (iy + ROW_H < listTop || iy > listBottom) {
                iy += ROW_H;
                continue;
            }
            boolean selected = theme.equals(ThemeManager.getTheme());
            boolean hovered = mx >= px + PAD && mx <= px + PANEL_W - PAD && my >= iy && my <= iy + ROW_H;

            int bg = selected ? (ThemeManager.accent() & 0x00FFFFFF) | 0x44000000
                 : hovered ? (ThemeManager.panel() & 0x00FFFFFF) | 0x40000000 : 0;
            if (bg != 0) {
                ctx.fill(px + PAD, iy, px + PANEL_W - PAD, iy + ROW_H, bg);
            }

            ctx.drawTextWithShadow(textRenderer, theme.name(), px + PAD + 2, iy + 4, selected ? ThemeManager.accent() : 0xFFFFFFFF);

            int swatchY = iy + 2;
            int sx = px + PANEL_W - PAD - SWATCH_W;
            drawSwatch(ctx, sx, swatchY, theme.accent());
            sx -= SWATCH_W + 2;
            drawSwatch(ctx, sx, swatchY, theme.accent2());
            sx -= SWATCH_W + 2;
            drawSwatch(ctx, sx, swatchY, theme.panel());
            sx -= SWATCH_W + 2;
            drawSwatch(ctx, sx, swatchY, theme.bg() | 0xFF000000);
            sx -= SWATCH_W + 2;
            drawSwatch(ctx, sx, swatchY, theme.muted());

            iy += ROW_H;
        }

        ctx.disableScissor();

        // Scrollbar
        if (maxScroll > 0) {
            int sbX = px + PANEL_W + 6;
            int sbTrackH = panelH;
            int thumbH = Math.max(20, sbTrackH * (listBottom - listTop) / contentH);
            int thumbY = py + (sbTrackH - thumbH) * scrollY / maxScroll;
            ctx.fill(sbX, py, sbX + 3, py + sbTrackH, 0x20FFFFFF);
            ctx.fill(sbX, thumbY, sbX + 3, thumbY + thumbH, ThemeManager.scrollThumb());
        }
    }

    private void drawSwatch(DrawContext ctx, int x, int y, int color) {
        ctx.fill(x, y, x + SWATCH_W, y + SWATCH_W, 0xFF000000);
        ctx.fill(x + 1, y + 1, x + SWATCH_W - 1, y + SWATCH_W - 1, color);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount == 0) return false;
        int maxScroll = Math.max(0, Theme.ALL.length * ROW_H - VISIBLE_ROWS * ROW_H);
        scrollY = (int) Math.max(0, Math.min(maxScroll, scrollY - verticalAmount * 20));
        return true;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        double mx = click.x();
        double my = click.y();

        int contentH = Theme.ALL.length * ROW_H;
        int panelH = VISIBLE_ROWS * ROW_H + PAD * 2;
        int px = (width - PANEL_W) / 2;
        int py = (height - panelH) / 2;
        int listTop = py + PAD + 12;

        int iy = listTop - scrollY;
        for (Theme theme : Theme.ALL) {
            if (mx >= px + PAD && mx <= px + PANEL_W - PAD && my >= iy && my <= iy + ROW_H) {
                ThemeManager.setTheme(theme);
                return true;
            }
            iy += ROW_H;
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }
}
