package com.astraclient.gui;

import com.astraclient.module.impl.player.ContainerAuraModule;
import com.astraclient.util.SlotHighlightUtil;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

public final class SimulatedChestOverlay {
    private static int hudX;
    private static int hudY;
    private static double hudScale = 1.0;
    private static boolean registered;

    public static int getHudX() { return hudX; }
    public static void setHudX(int x) { hudX = x; }
    public static int getHudY() { return hudY; }
    public static void setHudY(int y) { hudY = y; }
    public static double getHudScale() { return hudScale; }
    public static void setHudScale(double s) { hudScale = s; }

    public static void register() {
        if (registered) return;
        registered = true;
        HudRenderCallback.EVENT.register(SimulatedChestOverlay::onHudRender);
    }

    private static void onHudRender(DrawContext context, net.minecraft.client.render.RenderTickCounter tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        ContainerAuraModule containerAura = ContainerAuraModule.getInstance();
        if (containerAura == null || !containerAura.enabled() || !containerAura.isSimulateOpen()) return;

        if (client.currentScreen != null) return;

        ScreenHandler handler = client.player.currentScreenHandler;
        if (handler == client.player.playerScreenHandler) return;
        if (!isValidHandler(handler)) return;

        double scale = hudScale;
        int containerSize = getContainerSize(handler, client);
        if (containerSize <= 0) return;

        int rows = (containerSize + 8) / 9;
        int chestBgHeight = 114 + rows * 18;
        int chestBgWidth = 176;

        int w = client.getWindow().getScaledWidth();
        int h = client.getWindow().getScaledHeight();
        int ox = (int)(w / 2.0 - (chestBgWidth * scale / 2)) + hudX;
        int oy = (int)(h / 2.0 - (chestBgHeight * scale / 2)) + hudY;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(ox, oy);
        context.getMatrices().scale((float) scale, (float) scale);

        for (int i = 0; i < containerSize && i < handler.slots.size(); i++) {
            Slot slot = handler.getSlot(i);
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty()) {
                context.drawItem(stack, slot.x, slot.y);
                context.drawStackOverlay(client.textRenderer, stack, slot.x, slot.y);
            }
        }

        context.getMatrices().popMatrix();

        // Draw slot highlights on top of items
        SlotHighlightUtil.render(context);
    }

    private static boolean isValidHandler(ScreenHandler handler) {
        String name = handler.getClass().getSimpleName().toLowerCase();
        if (name.contains("crafting")) return false;
        if (name.contains("anvil")) return false;
        if (name.contains("enchantment")) return false;
        if (name.contains("grindstone")) return false;
        if (name.contains("loom")) return false;
        if (name.contains("stonecutter")) return false;
        if (name.contains("cartography")) return false;
        if (name.contains("smithing")) return false;
        return true;
    }

    public static int getContainerSize(ScreenHandler handler, MinecraftClient client) {
        for (int i = 0; i < handler.slots.size(); i++) {
            if (handler.getSlot(i).inventory == client.player.getInventory()) {
                return i;
            }
        }
        int totalSlots = handler.slots.size();
        int playerSlots = 36;
        int containerSlots = totalSlots - playerSlots;
        if (containerSlots > 0) return containerSlots;
        if (totalSlots >= 90) return 54;
        if (totalSlots >= 63) return 27;
        if (totalSlots >= 45) return 27;
        if (totalSlots >= 18) return 9;
        return totalSlots;
    }
}
