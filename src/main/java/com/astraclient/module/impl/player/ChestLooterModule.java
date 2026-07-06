package com.astraclient.module.impl.player;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.impl.movement.BlinkModule;
import com.astraclient.module.impl.player.ContainerAuraModule;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.TextSetting;
import com.astraclient.util.SlotHighlightUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;

import java.util.*;

public final class ChestLooterModule extends Module {

    private final EnumSetting<LootMode> lootMode = setting(new EnumSetting<>("Loot Mode", LootMode.WHITELIST, LootMode.class, "Which items to loot from containers"));
    private final TextSetting filterList = setting(new TextSetting("Filter List", "diamond,emerald,gold_ingot,iron_ingot,netherite,ancient_debris,ender_pearl,ender_eye,blaze_rod,shulker_shell,elytra,totem_of_undying,golden_apple,enchanted_golden_apple,experience_bottle,music_disc", "Comma-separated item IDs for whitelist/blacklist"));
    private final IntSetting delayMin = setting(new IntSetting("Delay Min (ticks)", 1, 0, 30, 1, "Minimum delay between loot actions"));
    private final IntSetting delayMax = setting(new IntSetting("Delay Max (ticks)", 3, 0, 30, 1, "Maximum delay between loot actions"));
    private final BoolSetting lootShulkerBoxes = setting(new BoolSetting("Loot Shulker Boxes", true, "Also loot from shulker boxes"));
    private final BoolSetting lootDoubleChests = setting(new BoolSetting("Loot Double Chests", true, "Also loot from double chests"));
    private final BoolSetting closeWhenDone = setting(new BoolSetting("Close When Done", true, "Close container when looting finishes"));
    private final BoolSetting closeOnFull = setting(new BoolSetting("Close On Full", true, "Close container when inventory is full"));
    private final BoolSetting autoBlink = setting(new BoolSetting("Auto-Blink", false, "Automatically enable Blink while looting, then release packets on finish"));
    private final BoolSetting highlightSlots = setting(new BoolSetting("Highlight Slots", true, "Highlight next target green and stolen slots red"));

    private final Random rng = new Random();

    private int delayTimer;
    private ScreenHandler lastHandler;
    private boolean autoBlinked;

    private static ChestLooterModule instance;

    public ChestLooterModule() {
        super("ChestLooter", "Automatically loots items from opened containers based on filter rules.", Category.PLAYER);
        instance = this;
    }

    public static ChestLooterModule getInstance() { return instance; }

    public enum LootMode {
        ALL("All"),
        WHITELIST("Whitelist"),
        BLACKLIST("Blacklist");

        private final String label;
        LootMode(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    @Override
    public void onEnable(MinecraftClient client) {
        delayTimer = 0;
        lastHandler = null;
        autoBlinked = false;
        SlotHighlightUtil.ensureRegistered();
        if (autoBlink.get()) {
            BlinkModule blink = BlinkModule.getInstance();
            if (blink != null && !blink.enabled()) {
                blink.setEnabled(true);
                autoBlinked = true;
            }
        }
    }

    @Override
    public void onDisable(MinecraftClient client) {
        delayTimer = 0;
        lastHandler = null;
        if (client.player != null) SlotHighlightUtil.clear(client.player.currentScreenHandler);
        if (autoBlinked) {
            autoBlinked = false;
            BlinkModule blink = BlinkModule.getInstance();
            if (blink != null) blink.setEnabled(false);
        }
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.interactionManager == null) return;

        ScreenHandler handler = client.player.currentScreenHandler;
        if (handler == client.player.playerScreenHandler) {
            lastHandler = null;
            delayTimer = 0;
            SlotHighlightUtil.clear(handler);
            return;
        }

        if (!isValidContainer(handler)) {
            lastHandler = handler;
            delayTimer = 0;
            return;
        }

        if (handler != lastHandler) {
            delayTimer = 0;
            lastHandler = handler;
        }

        if (delayTimer > 0) {
            delayTimer--;
            return;
        }

        boolean looted = lootContainer(client, handler);
        if (looted) {
            int min = Math.min(delayMin.get(), delayMax.get());
            int max = Math.max(delayMin.get(), delayMax.get());
            delayTimer = min + (min >= max ? 0 : rng.nextInt(max - min + 1));
        } else if (closeOnFull.get() && isInventoryFull(client)) {
            ContainerAuraModule.blacklistPosition();
            client.player.closeHandledScreen();
            lastHandler = null;
            SlotHighlightUtil.clear(handler);
        } else if (closeWhenDone.get()) {
            client.player.closeHandledScreen();
            lastHandler = null;
            SlotHighlightUtil.clear(handler);
        }
    }

    private boolean isValidContainer(ScreenHandler handler) {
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

    private boolean lootContainer(MinecraftClient client, ScreenHandler handler) {
        int syncId = handler.syncId;
        boolean lootedAny = false;
        Set<String> filter = parseFilterList();

        int containerSize = getContainerSize(handler, client);
        if (containerSize <= 0) return false;

        for (int i = 0; i < containerSize; i++) {
            if (i >= handler.slots.size()) break;

            ItemStack stack = handler.getSlot(i).getStack();
            if (stack.isEmpty()) continue;

            String fullId = Registries.ITEM.getId(stack.getItem()).toString();
            String itemId = fullId.startsWith("minecraft:") ? fullId.substring("minecraft:".length()) : fullId;
            boolean matchesFilter = filter.contains(itemId);

            boolean shouldLoot = switch (lootMode.get()) {
                case ALL -> true;
                case WHITELIST -> matchesFilter;
                case BLACKLIST -> !matchesFilter;
            };

            if (shouldLoot) {
                SlotHighlightUtil.markNext(handler, i, () -> highlightSlots.get());
                client.interactionManager.clickSlot(syncId, i, 0, SlotActionType.QUICK_MOVE, client.player);
                lootedAny = true;
                break;
            }
        }

        if (!lootedAny) SlotHighlightUtil.clear(handler);
        return lootedAny;
    }

    private int getContainerSize(ScreenHandler handler, MinecraftClient client) {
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

    private boolean isInventoryFull(MinecraftClient client) {
        if (client.player == null) return false;
        for (int i = 0; i < 36; i++) {
            if (client.player.getInventory().getStack(i).isEmpty()) return false;
        }
        return true;
    }

    private Set<String> parseFilterList() {
        Set<String> set = new HashSet<>();
        String raw = filterList.get();
        if (raw == null || raw.isEmpty()) return set;
        for (String s : raw.split(",")) {
            String trimmed = s.trim().toLowerCase();
            if (trimmed.startsWith("minecraft:")) trimmed = trimmed.substring("minecraft:".length());
            if (!trimmed.isEmpty()) set.add(trimmed);
        }
        return set;
    }
}
