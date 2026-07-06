package com.astraclient.gui;

import com.astraclient.module.impl.player.AutoArmorModule;
import com.astraclient.util.GhostSwap;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

public final class SimulatedArmorOverlay {
    private static int hudX = -1000;
    private static int hudY = -1000;
    private static double hudScale = 1.0;
    private static boolean registered;
    private static boolean vertical;

    public static int getHudX() { return hudX; }
    public static void setHudX(int x) { hudX = x; }
    public static int getHudY() { return hudY; }
    public static void setHudY(int y) { hudY = y; }
    public static double getHudScale() { return hudScale; }
    public static void setHudScale(double s) { hudScale = s; }
    public static boolean isVertical() { return vertical; }
    public static void setVertical(boolean v) { vertical = v; }

    public static void register() {
        if (registered) return;
        registered = true;
        HudRenderCallback.EVENT.register(SimulatedArmorOverlay::onHudRender);
    }

    private static void onHudRender(DrawContext context, net.minecraft.client.render.RenderTickCounter tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        if (client.currentScreen != null && !(client.currentScreen instanceof SilentInventoryScreen)) return;

        AutoArmorModule autoArmor = AutoArmorModule.getInstance();
        boolean active = autoArmor != null && autoArmor.enabled() && autoArmor.isSimulateOpen() && autoArmor.isArmorOverlay() && autoArmor.isHudVisible();

        if (!active) return;
        if (GhostSwap.isMovementPressed()) return;

        double scale = hudScale;
        int ox = hudX;
        if (ox <= -999) ox = client.getWindow().getScaledWidth() / 2 - 8;
        int oy = hudY;
        if (oy <= -999) oy = client.getWindow().getScaledHeight() / 2 - 32;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(ox, oy);
        context.getMatrices().scale((float) scale, (float) scale);

        for (int i = 0; i < 4; i++) {
            int slotIdx = 5 + i;
            net.minecraft.screen.slot.Slot slot = client.player.playerScreenHandler.getSlot(slotIdx);
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty()) {
                int sx = vertical ? 0 : i * 18;
                int sy = vertical ? i * 18 : 0;
                context.drawItem(stack, sx, sy);
                context.drawStackOverlay(client.textRenderer, stack, sx, sy);
            }
        }

        context.getMatrices().popMatrix();
    }

    // Slot x/y used for label positioning in config screen
    public static int slotX(int index) {
        return vertical ? 0 : index * 18;
    }

    public static int slotY(int index) {
        return vertical ? index * 18 : 0;
    }
}
