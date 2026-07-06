package com.astraclient.gui;

import net.minecraft.class_10799;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_437;

public final class LoadingState {
    private static final class_2960 BG_TEXTURE = class_2960.method_60655("astra-client", "astraclient.png");
    private static final int BAR_COLOR = 0xFF00E5FF;
    private static final int BAR_BG_COLOR = 0xFF1A1A2E;
    private static final int TEXT_COLOR = 0xFFCCCCCC;
    private static final float LERP_SPEED = 0.1f;
    private static String currentTask = "";
    private static float displayedProgress = 0f;
    private static float actualProgress = 0f;
    private static int clickX, clickY;
    private static boolean clicked;

    public static void updateProgress(float progress) {
        actualProgress = Math.max(actualProgress, Math.min(1f, progress));
    }

    public static void setTaskText(String text) {
        currentTask = text;
    }

    public static void reset() {
        actualProgress = 0f;
        displayedProgress = 0f;
        currentTask = "";
        clicked = false;
    }

    public static void handleClick(double mx, double my) {
        clickX = (int) mx;
        clickY = (int) my;
        clicked = true;
    }

    public static void render(class_332 context, int mouseX, int mouseY, float delta, class_437 screen) {
        class_310 client = class_310.method_1551();
        int width = screen.field_22789;
        int height = screen.field_22790;

        displayedProgress += (actualProgress - displayedProgress) * LERP_SPEED;
        if (displayedProgress < 0.001f && actualProgress > 0f) {
            displayedProgress = actualProgress;
        }

        context.method_25290(class_10799.field_56883, BG_TEXTURE, 0, 0, 0f, 0f, width, height, width, height);

        int barWidth = (int) (width * 0.5f);
        int barHeight = 8;
        int barX = (width - barWidth) / 2;
        int barY = (int) (height * 0.72f);

        context.method_25294(barX - 1, barY - 1, barX + barWidth + 1, barY + barHeight + 1, 0xFF000000);
        context.method_25294(barX, barY, barX + barWidth, barY + barHeight, BAR_BG_COLOR);

        int fillWidth = (int) (barWidth * displayedProgress);
        if (fillWidth > 0) {
            context.method_25294(barX, barY, barX + fillWidth, barY + barHeight, BAR_COLOR);
        }

        int pct = (int) (displayedProgress * 100f);
        String pctText = pct + "%";
        int textX = width / 2 - client.field_1772.method_1727(pctText) / 2;
        int textY = barY + barHeight + 6;
        context.method_25303(client.field_1772, pctText, textX, textY, TEXT_COLOR);

        if (!currentTask.isEmpty()) {
            int taskX = width / 2 - client.field_1772.method_1727(currentTask) / 2;
            int taskY = barY - 16;
            context.method_25303(client.field_1772, currentTask, taskX, taskY, TEXT_COLOR);
        }

        if (actualProgress >= 1f) {
            String done = "Done!";
            int doneX = width / 2 - client.field_1772.method_1727(done) / 2;
            int doneY = textY + 14;
            context.method_25303(client.field_1772, done, doneX, doneY, 0xFF00FF00);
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
