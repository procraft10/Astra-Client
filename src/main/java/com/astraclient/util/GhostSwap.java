package com.astraclient.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;

public final class GhostSwap {

    private GhostSwap() {}

    public static boolean isMovementPressed() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return false;
        return client.options.forwardKey.isPressed()
            || client.options.backKey.isPressed()
            || client.options.leftKey.isPressed()
            || client.options.rightKey.isPressed()
            || client.options.sneakKey.isPressed()
            || client.options.jumpKey.isPressed();
    }

    public static Runnable silentSelect(int targetSlot) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.player.networkHandler == null) return null;
        int originalSlot = client.player.getInventory().getSelectedSlot();
        if (targetSlot >= 0 && targetSlot < 9 && targetSlot != originalSlot) {
            client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(targetSlot));
            return () -> {
                if (client.player != null && client.player.networkHandler != null) {
                    client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(originalSlot));
                }
            };
        }
        return null;
    }

    public static boolean isHotbarSlot(int slot) {
        return slot >= 0 && slot < 9;
    }
}
