package com.astraclient.util;

import com.astraclient.gui.SimulatedChestOverlay;
import com.astraclient.gui.SimulatedInventoryOverlay;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.BooleanSupplier;

public final class SlotHighlightUtil {

    private static final List<Entry> entries = new ArrayList<>();
    private static boolean registered;

    private record Entry(ScreenHandler handler, int slotIndex, long startTime, boolean stolen, BooleanSupplier enabledCheck) {
        boolean isExpired() {
            return System.currentTimeMillis() - startTime > 2000;
        }
    }

    private SlotHighlightUtil() {}

    public static void markNext(ScreenHandler handler, int slotIndex, BooleanSupplier enabledCheck) {
        long now = System.currentTimeMillis();
        // Convert previous next entries for this handler to stolen (so green is visible for one tick)
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (e.handler == handler && !e.stolen) {
                entries.set(i, new Entry(handler, e.slotIndex, now, true, e.enabledCheck));
            }
        }
        entries.add(new Entry(handler, slotIndex, now, false, enabledCheck));
    }

    public static void markStolen(ScreenHandler handler, int slotIndex) {
        for (Entry e : entries) {
            if (e.handler == handler && e.slotIndex == slotIndex && !e.stolen) {
                entries.remove(e);
                entries.add(new Entry(handler, slotIndex, System.currentTimeMillis(), true, e.enabledCheck));
                return;
            }
        }
        entries.add(new Entry(handler, slotIndex, System.currentTimeMillis(), true, () -> true));
    }

    public static void clear(ScreenHandler handler) {
        entries.removeIf(e -> e.handler == handler);
    }

    public static void clearAll() {
        entries.clear();
    }

    public static void ensureRegistered() {
        // No longer registers a separate HudRenderCallback — overlays call render() after drawing items
    }

    public static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        if (entries.isEmpty()) return;

        Screen currentScreen = client.currentScreen;
        ScreenHandler currentHandler = client.player.currentScreenHandler;

        Iterator<Entry> it = entries.iterator();
        while (it.hasNext()) {
            Entry e = it.next();
            if (e.isExpired()) {
                it.remove();
                continue;
            }
            if (!e.enabledCheck.getAsBoolean()) {
                it.remove();
                continue;
            }
            if (e.handler != currentHandler) continue;
            if (e.slotIndex < 0 || e.slotIndex >= e.handler.slots.size()) continue;

            Slot slot = e.handler.getSlot(e.slotIndex);
            int[] bgPos = getBackgroundPosition(client, currentScreen, e.handler);
            if (bgPos == null) continue;
            int bgX = bgPos[0], bgY = bgPos[1];

            long elapsed = System.currentTimeMillis() - e.startTime;

            int color;
            float alpha;
            float scale;

            if (!e.stolen) {
                // Green next-target highlight (no animation)
                color = 0x00FF00;
                alpha = 0.6f;
                scale = 1.0f;
            } else if (elapsed < 300) {
                // Bounce in phase (0-300ms)
                float t = elapsed / 300f;
                float c1 = 1.70158f;
                float c3 = c1 + 1;
                scale = 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
                alpha = 0.6f;
                color = 0xFF0000;
            } else if (elapsed < 1500) {
                // Hold phase (300ms-1500ms)
                scale = 1.0f;
                alpha = 0.6f;
                color = 0xFF0000;
            } else {
                // Fade phase (1500ms-2000ms)
                float t = (elapsed - 1500) / 500f;
                scale = 1.0f;
                alpha = 0.6f * (1.0f - t);
                color = 0xFF0000;
            }

            if (alpha <= 0.01f) {
                it.remove();
                continue;
            }

            int centerX = bgX + slot.x + 8;
            int centerY = bgY + slot.y + 8;
            int halfW = (int) (8 * scale);
            int halfH = (int) (8 * scale);
            int argb = ((int) (alpha * 255) << 24) | (color & 0x00FFFFFF);
            context.fill(centerX - halfW, centerY - halfH, centerX + halfW, centerY + halfH, argb);
        }
    }

    private static int[] getBackgroundPosition(MinecraftClient client, Screen screen, ScreenHandler handler) {
        if (screen instanceof HandledScreen<?> hs) {
            return new int[]{hs.x, hs.y};
        }
        if (handler != client.player.playerScreenHandler) {
            // Chest handler — use SimulatedChestOverlay position
            double scale = SimulatedChestOverlay.getHudScale();
            int w = client.getWindow().getScaledWidth();
            int h = client.getWindow().getScaledHeight();
            int containerSize = 0;
            for (int i = 0; i < handler.slots.size(); i++) {
                if (handler.getSlot(i).inventory == client.player.getInventory()) {
                    containerSize = i;
                    break;
                }
            }
            if (containerSize <= 0) containerSize = 27;
            int rows = (containerSize + 8) / 9;
            int chestBgHeight = 114 + rows * 18;
            int ox = (int) (w / 2.0 - (176 * scale / 2)) + SimulatedChestOverlay.getHudX();
            int oy = (int) (h / 2.0 - (chestBgHeight * scale / 2)) + SimulatedChestOverlay.getHudY();
            return new int[]{ox, oy};
        }
        // Player inventory — use SimulatedInventoryOverlay position
        double scale = SimulatedInventoryOverlay.getHudScale();
        int w = client.getWindow().getScaledWidth();
        int h = client.getWindow().getScaledHeight();
        int ox = (int) (w / 2.0 - (176 * scale / 2)) + SimulatedInventoryOverlay.getHudX();
        int oy = (int) (h / 2.0 - (166 * scale / 2)) + SimulatedInventoryOverlay.getHudY();
        return new int[]{ox, oy};
    }
}
