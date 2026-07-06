package com.astraclient.gui;

import com.astraclient.module.impl.player.AutoArmorModule;
import com.astraclient.module.impl.player.ContainerAuraModule;
import com.astraclient.module.impl.player.EasyUseModule;
import com.astraclient.module.impl.player.InventoryCleanerModule;
import com.astraclient.module.impl.player.InventorySortModule;
import com.astraclient.module.impl.player.OffhandModule;
import com.astraclient.util.GhostSwap;
import com.astraclient.util.SlotHighlightUtil;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

public final class SimulatedInventoryOverlay {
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
        HudRenderCallback.EVENT.register(SimulatedInventoryOverlay::onHudRender);
    }

    private static void onHudRender(DrawContext context, net.minecraft.client.render.RenderTickCounter tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        InventorySortModule invSort = InventorySortModule.getInstance();
        AutoArmorModule autoArmor = AutoArmorModule.getInstance();
        OffhandModule offhand = OffhandModule.getInstance();
        InventoryCleanerModule invCleaner = InventoryCleanerModule.getInstance();
        ContainerAuraModule containerAura = ContainerAuraModule.getInstance();

        boolean invSortActive = invSort != null && invSort.enabled() && invSort.isSimulateOpen() && invSort.isHudVisible();
        boolean autoArmorActive = autoArmor != null && autoArmor.enabled() && autoArmor.isSimulateOpen() && autoArmor.isHudVisible();
        boolean offhandActive = offhand != null && offhand.enabled() && offhand.isSimulateOpen() && offhand.isHudVisible();
        boolean invCleanerActive = invCleaner != null && invCleaner.enabled() && invCleaner.isSimulateOpen() && invCleaner.isHudVisible();
        boolean easyUseActive = EasyUseModule.isActiveWithSimulate();
        boolean containerAuraActive = containerAura != null && containerAura.enabled() && containerAura.isSimulateOpen() && containerAura.isHudVisible();

        if (!invSortActive && !autoArmorActive && !offhandActive && !invCleanerActive && !easyUseActive && !containerAuraActive) return;

        // Don't render while movement keys are pressed
        if (GhostSwap.isMovementPressed()) return;

        // Only render while a SilentInventoryScreen is active
        if (!(client.currentScreen instanceof SilentInventoryScreen)) return;

        double scale = hudScale;
        int w = client.getWindow().getScaledWidth();
        int h = client.getWindow().getScaledHeight();
        int ox = (int)(w / 2.0 - (176 * scale / 2)) + hudX;
        int oy = (int)(h / 2.0 - (166 * scale / 2)) + hudY;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(ox, oy);
        context.getMatrices().scale((float) scale, (float) scale);

        for (int i = 9; i < 45; i++) {
            net.minecraft.screen.slot.Slot slot = client.player.playerScreenHandler.getSlot(i);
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
}
