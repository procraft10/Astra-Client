package com.astraclient.gui;

import com.astraclient.theme.ThemeManager;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

public final class LoadingState {
    private static final Identifier BG_TEXTURE = Identifier.of("astra-client", "textures/gui/loading_background.png");
    private static String currentTask = "";
    private static float actualProgress = 0f;
    private static int clickX, clickY;
    private static boolean clicked;
    private static long startTime;

    public static void updateProgress(float progress) {
        if (actualProgress == 0f && progress > 0f) startTime = System.currentTimeMillis();
        actualProgress = Math.max(actualProgress, Math.min(1f, progress));
    }

    public static void setTaskText(String text) {
        currentTask = text;
    }

    public static void reset() {
        actualProgress = 0f;
        currentTask = "";
        clicked = false;
    }

    public static void handleClick(double mx, double my) {
        clickX = (int) mx;
        clickY = (int) my;
        clicked = true;
    }

    public static void render(DrawContext context, int mouseX, int mouseY, float delta, Screen screen) {
        MinecraftClient client = MinecraftClient.getInstance();
        int width = screen != null ? screen.width : client.getWindow().getScaledWidth();
        int height = screen != null ? screen.height : client.getWindow().getScaledHeight();

        context.drawTexture(RenderPipelines.GUI_TEXTURED, BG_TEXTURE, 0, 0, 0f, 0f, width, height, width, height);

        int barWidth = (int) (width * 0.5f);
        int barHeight = 8;
        int barX = (width - barWidth) / 2;
        int barY = (int) (height * 0.72f);

        context.fill(barX - 1, barY - 1, barX + barWidth + 1, barY + barHeight + 1, 0xFF000000);
        context.fill(barX, barY, barX + barWidth, barY + barHeight, ThemeManager.panel());

        int fillWidth = (int) (barWidth * actualProgress);
        if (fillWidth > 0) {
            float t = (System.currentTimeMillis() - startTime) / 2000f % 1f;
            int barColor = ThemeManager.lerpAccent(t);
            context.fill(barX, barY, barX + fillWidth, barY + barHeight, barColor);
        }

        int pct = (int) (actualProgress * 100f);
        String pctText = pct + "%";
        int textX = width / 2 - client.textRenderer.getWidth(pctText) / 2;
        int textY = barY + barHeight + 6;
        context.drawTextWithShadow(client.textRenderer, pctText, textX, textY, ThemeManager.muted());

        if (!currentTask.isEmpty()) {
            int taskX = width / 2 - client.textRenderer.getWidth(currentTask) / 2;
            int taskY = barY - 16;
            context.drawTextWithShadow(client.textRenderer, currentTask, taskX, taskY, ThemeManager.muted());
        }

        if (actualProgress >= 1f) {
            String done = "Done!";
            int doneX = width / 2 - client.textRenderer.getWidth(done) / 2;
            int doneY = textY + 14;
            context.drawTextWithShadow(client.textRenderer, done, doneX, doneY, ThemeManager.accent());
        }
    }

    public static boolean isClicked() {
        return clicked;
    }

    public static void consumeClick() {
        clicked = false;
    }

    public static int getClickX() { return clickX; }
    public static int getClickY() { return clickY; }
}
