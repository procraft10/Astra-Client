package com.astraclient.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class LoadingState {
    private static final Identifier BACKGROUND = Identifier.of("astra-client", "textures/gui/loading_background.png");

    private static final int BAR_W = 360;
    private static final int BAR_H = 20;
    private static final int BAR_BG = 0x66002030;
    private static final int BAR_FILL = 0xFF00A8CC;
    private static final int BAR_BORDER = 0xAA00D4FF;
    private static final int TEXT_COLOR = 0xFFCCEEFF;
    private static final float LERP_SPEED = 0.15f;

    private static float displayed = 0f;
    private static float target = 0f;
    private static String title = "";
    private static String task = "";
    private static boolean active = false;

    private static String btnLabel;
    private static Runnable btnAction;
    private static int btnX, btnY;
    private static boolean btnHovered;

    public static void activate() {
        displayed = 0f;
        target = 0f;
        active = true;
    }

    public static void deactivate() {
        active = false;
    }

    public static boolean isActive() {
        return active;
    }

    public static void setProgress(float p, String t, String tk) {
        target = Math.max(target, Math.min(p, 1f));
        if (t != null) title = t;
        if (tk != null) task = tk;
    }

    public static void setCancelButton(String label, Runnable action) {
        btnLabel = label;
        btnAction = action;
    }

    public static void clearButton() {
        btnLabel = null;
        btnAction = null;
    }

    public static boolean handleClick(double mx, double my) {
        if (btnLabel != null && btnAction != null && AstraButtonStyle.isHovered(mx, my, btnX, btnY, AstraButtonStyle.BTN_W, AstraButtonStyle.BTN_H)) {
            btnAction.run();
            return true;
        }
        return false;
    }

    public static void renderBackground(DrawContext ctx, int w, int h) {
        if (!active) return;
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, BACKGROUND, 0, 0, 0.0f, 0.0f, w, h, w, h);
        ctx.fill(0, 0, w, h, 0x80000000);
    }

    public static void renderProgress(DrawContext ctx, int w, int h, float delta) {
        if (!active) return;

        displayed += (target - displayed) * Math.min(1, delta * 10 * LERP_SPEED);
        if (Math.abs(displayed - target) < 0.0005f) displayed = target;

        int barW = Math.min(BAR_W, w - 80);
        int barH = BAR_H;
        int barX = (w - barW) / 2;
        int barY = h / 2 - barH / 2;

        if (target > 0f && target < 1f) {
            float pulse = (float) (Math.sin(System.currentTimeMillis() * 0.003) * 0.5 + 0.5);
            int a = (int) (6 + pulse * 10);
            ctx.fill(barX - 6, barY - 6, barX + barW + 6, barY + barH + 6, (a << 24) | 0x00A8CC);
        }

        ctx.fill(barX, barY, barX + barW, barY + barH, BAR_BG);
        int fillEnd = barX + 1 + Math.round(displayed * (barW - 2));
        ctx.fill(barX + 1, barY + 1, fillEnd, barY + barH - 1, BAR_FILL);
        ctx.fill(barX, barY, barX + barW, barY + 1, BAR_BORDER);
        ctx.fill(barX, barY + barH - 1, barX + barW, barY + barH, BAR_BORDER);
        ctx.fill(barX, barY, barX + 1, barY + barH, BAR_BORDER);
        ctx.fill(barX + barW - 1, barY, barX + barW, barY + barH, BAR_BORDER);

        var tr = MinecraftClient.getInstance().textRenderer;
        int pct = Math.min(Math.round(displayed * 100), 100);
        ctx.drawCenteredTextWithShadow(tr, pct + "%", w / 2, barY - 18, TEXT_COLOR);

        if (!title.isEmpty()) {
            ctx.drawCenteredTextWithShadow(tr, Text.literal(title), w / 2, barY - 40, TEXT_COLOR);
        }
        if (!task.isEmpty()) {
            ctx.drawCenteredTextWithShadow(tr, Text.literal(task), w / 2, barY + barH + 10, 0xFF6F8098);
        }
    }

    public static void renderButton(DrawContext ctx, int w, int h, double mx, double my) {
        if (btnLabel == null) return;
        int bw = AstraButtonStyle.BTN_W;
        int bh = AstraButtonStyle.BTN_H;
        btnX = (w - bw) / 2;
        btnY = h / 2 + 40;
        btnHovered = AstraButtonStyle.isHovered(mx, my, btnX, btnY, bw, bh);
        AstraButtonStyle.drawButton(ctx, btnX, btnY, bw, bh, btnHovered);
        AstraButtonStyle.drawCenteredText(ctx, Text.literal(btnLabel), btnX, btnY, bw, bh, btnHovered);
    }

    public static void render(DrawContext ctx, int w, int h, float delta, double mx, double my) {
        if (!active) return;
        renderBackground(ctx, w, h);
        renderProgress(ctx, w, h, delta);
        renderButton(ctx, w, h, mx, my);
    }
}