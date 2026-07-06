package com.astraclient.module.impl.player;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.impl.movement.BlinkModule;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.IntSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.*;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Identifier;
import com.astraclient.gui.SilentInventoryScreen;
import com.astraclient.gui.SimulatedInventoryOverlay;
import com.astraclient.util.GhostSwap;
import com.astraclient.util.SlotHighlightUtil;

import java.util.*;

public final class InventorySortModule extends Module {
    public enum SlotSelection {
        NONE("None"), SPEAR("Spear"), MACE("Mace"), AXE("Axe"),
        SWORD("Sword"), PICKAXE("Pickaxe"), SHOVEL("Shovel"), HOE("Hoe"), THROWABLE("Throwable"),
        BLOCKS("Blocks"), COBWEBS("Cobwebs"), BUCKETS("Buckets"),
        CONSUMABLES("Consumables"),
        BOW("Bow"), CROSSBOW("Crossbow");

        private final String label;
        SlotSelection(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    public enum GappleMode {
        ENCHANTED("Enchanted"), GOLDEN("Golden");
        private final String label;
        GappleMode(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    private static final List<Item> THROWABLES = Arrays.asList(
        Items.ENDER_PEARL, Items.WIND_CHARGE, Items.FISHING_ROD,
        Items.SNOWBALL, Items.EGG, Items.EXPERIENCE_BOTTLE
    );

    // --- Safety & throttle ---
    private final BoolSetting requireNoMovement = setting(new BoolSetting("Require: NoMovement", true, "Only sort inventory when standing still"));
    private final BoolSetting requireInventoryOpen = setting(new BoolSetting("Requires Inventory Open", false, "Only runs when an inventory GUI is open"));
    private final IntSetting sortingDelay = setting(new IntSetting("Sorting Delay", 0, 0, 20, "Tick delay between sorting actions"));

    // --- Simulate ---
    private final BoolSetting simulateOpen = setting(new BoolSetting("Simulate Inventory Opening", true, "Simulate inventory open for silent sort"));

    // --- Potion priority ---
    private final BoolSetting potionPriority = setting(new BoolSetting("Potion Priority", false, "Prioritize potions in throwable category"));

    // --- Gapple priority ---
    private final BoolSetting gapplePriority = setting(new BoolSetting("Gapple Priority", false, "Prioritize golden apples in consumables"));
    private final EnumSetting<GappleMode> gappleMode = setting(new EnumSetting<>("Gapple Priority Mode", GappleMode.ENCHANTED, GappleMode.class, "Preferred gapple type for priority"));

    // --- Enchantment priority ---
    private final BoolSetting preferFortune = setting(new BoolSetting("Prefer Fortune", true, "Prefer Fortune enchanted tools when sorting"));
    private final BoolSetting preferSilkTouch = setting(new BoolSetting("Prefer Silk Touch", true, "Prefer Silk Touch enchanted tools when sorting"));

    // --- 9 slot dropdowns ---
    private final EnumSetting<SlotSelection> slot1 = setting(new EnumSetting<>("Slot 1", SlotSelection.NONE, SlotSelection.class, "Item category for hotbar slot 1"));
    private final EnumSetting<SlotSelection> slot2 = setting(new EnumSetting<>("Slot 2", SlotSelection.NONE, SlotSelection.class, "Item category for hotbar slot 2"));
    private final EnumSetting<SlotSelection> slot3 = setting(new EnumSetting<>("Slot 3", SlotSelection.NONE, SlotSelection.class, "Item category for hotbar slot 3"));
    private final EnumSetting<SlotSelection> slot4 = setting(new EnumSetting<>("Slot 4", SlotSelection.NONE, SlotSelection.class, "Item category for hotbar slot 4"));
    private final EnumSetting<SlotSelection> slot5 = setting(new EnumSetting<>("Slot 5", SlotSelection.NONE, SlotSelection.class, "Item category for hotbar slot 5"));
    private final EnumSetting<SlotSelection> slot6 = setting(new EnumSetting<>("Slot 6", SlotSelection.NONE, SlotSelection.class, "Item category for hotbar slot 6"));
    private final EnumSetting<SlotSelection> slot7 = setting(new EnumSetting<>("Slot 7", SlotSelection.NONE, SlotSelection.class, "Item category for hotbar slot 7"));
    private final EnumSetting<SlotSelection> slot8 = setting(new EnumSetting<>("Slot 8", SlotSelection.NONE, SlotSelection.class, "Item category for hotbar slot 8"));
    private final EnumSetting<SlotSelection> slot9 = setting(new EnumSetting<>("Slot 9", SlotSelection.NONE, SlotSelection.class, "Item category for hotbar slot 9"));

    // --- AntiCheat bypass ---
    private final BoolSetting antiCheatMode = setting(new BoolSetting("AntiCheat Mode", false, "Use randomized delays to bypass anti-cheat"));
    private final IntSetting acDelayMin = setting(new IntSetting("AntiCheat Delay Min", 3, 1, 20, "Minimum delay between anti-cheat actions"));
    private final IntSetting acDelayMax = setting(new IntSetting("AntiCheat Delay Max", 6, 1, 20, "Maximum delay between anti-cheat actions"));
    private final BoolSetting autoBlink = setting(new BoolSetting("Auto-Blink", false, "Automatically enable Blink while sorting, then release packets on finish"));
    private final BoolSetting highlightSlots = setting(new BoolSetting("Highlight Slots", true, "Highlight moved slots green then red"));

    // --- State ---
    private int delayTimer;
    private int hudVisibleTicks;
    private float prevYaw;
    private float prevPitch;
    private boolean autoBlinked;

    // --- AntiCheat state ---
    private List<SwapAction> pendingSwaps;
    private int swapIndex;
    private int acTimer;

    private static InventorySortModule instance;
    private static final Random RNG = new Random();

    public InventorySortModule() {
        super("InventorySort", "Automatically arranges items to user-defined hotbar slots.", Category.PLAYER);
        instance = this;
    }

    public static InventorySortModule getInstance() { return instance; }

    public boolean isSimulateOpen() { return simulateOpen.get(); }
    public boolean isHudVisible() { return hudVisibleTicks > 0; }
    public boolean isAntiCheatMode() { return antiCheatMode.get(); }

    @Override
    public void onEnable(MinecraftClient client) {
        delayTimer = 0;
        hudVisibleTicks = 0;
        simulateOpen.set(true);
        if (client.player != null) {
            prevYaw = client.player.getYaw();
            prevPitch = client.player.getPitch();
        }
        SimulatedInventoryOverlay.register();
        autoBlinked = false;
        if (autoBlink.get()) {
            BlinkModule blink = BlinkModule.getInstance();
            if (blink != null && !blink.enabled()) {
                blink.setEnabled(true);
                autoBlinked = true;
            }
        }

        SlotHighlightUtil.ensureRegistered();
        if (antiCheatMode.get()) {
            prepareAntiCheatSort(client);
        }
    }

    @Override
    public void onDisable(MinecraftClient client) {
        if (client.player != null) SlotHighlightUtil.clear(client.player.playerScreenHandler);
        delayTimer = 0;
        pendingSwaps = null;
        swapIndex = 0;
        acTimer = 0;
        if (client != null && client.currentScreen instanceof SilentInventoryScreen) {
            client.currentScreen = null;
        }
        if (autoBlinked) {
            autoBlinked = false;
            BlinkModule blink = BlinkModule.getInstance();
            if (blink != null) blink.setEnabled(false);
        }
    }

    @Override
    public void tick(MinecraftClient client) {
        if (hudVisibleTicks > 0) hudVisibleTicks--;
        if (client.player == null || client.interactionManager == null) return;
        if (!safetyChecksPass(client)) return;

        if (pendingSwaps != null) {
            tickAntiCheat(client);
        } else {
            tickNormal(client);
        }
    }

    // ---------------------------------------------------------------
    //  AntiCheat mode
    // ---------------------------------------------------------------

    private void prepareAntiCheatSort(MinecraftClient client) {
        List<SwapAction> plan = new ArrayList<>();

        for (int hotbar = 0; hotbar < 9; hotbar++) {
            SlotSelection filter = getDropdownForSlot(hotbar).get();
            if (filter == SlotSelection.NONE) continue;
            if (getItemCategory(client.player.getInventory().getStack(hotbar)) == filter) continue;

            int src;
            if (filter == SlotSelection.CONSUMABLES) {
                src = findConsumableItem(client);
            } else if (filter == SlotSelection.THROWABLE && potionPriority.get()) {
                src = findPotionSlot(client);
            } else {
                src = findItemInInventory(client, filter);
            }
            if (src == -1) continue;
            if (getItemCategory(client.player.getInventory().getStack(src)) != filter) continue;

            plan.add(SwapAction.swap(src, hotbar));
        }

        if (plan.isEmpty()) return;

        if (plan.size() > 1) {
            for (int i = plan.size() - 1; i > 0; i--) {
                Collections.swap(plan, i, RNG.nextInt(i + 1));
            }
        }

        pendingSwaps = plan;
        swapIndex = 0;
        acTimer = nextAcDelay();
        hudVisibleTicks = 0;
    }

    private void tickAntiCheat(MinecraftClient client) {
        if (swapIndex >= pendingSwaps.size()) {
            pendingSwaps = null;
            return;
        }

        if (acTimer > 0) {
            acTimer--;
            return;
        }

        SwapAction action = pendingSwaps.get(swapIndex++);
        int syncId = client.player.playerScreenHandler.syncId;

        hudVisibleTicks = sortingDelay.get() * 2;

        int cs = containerSlot(action.sourceInvIdx);
        SlotHighlightUtil.markNext(client.player.playerScreenHandler, cs, () -> highlightSlots.get());
        if (action.type == ActionType.DROP) {
            client.interactionManager.clickSlot(syncId, cs, 1, SlotActionType.THROW, client.player);
        } else {
            client.interactionManager.clickSlot(syncId, cs, action.targetHotbar, SlotActionType.SWAP, client.player);
        }

        acTimer = nextAcDelay();
    }

    // ---------------------------------------------------------------
    //  Normal mode
    // ---------------------------------------------------------------

    private void tickNormal(MinecraftClient client) {
        if (delayTimer < sortingDelay.get()) {
            delayTimer++;
            return;
        }
        delayTimer = 0;

        boolean openedSilent = false;
        if (simulateOpen.get() && client.currentScreen == null) {
            client.currentScreen = SilentInventoryScreen.getInstance();
            openedSilent = true;
        }

        try {
            executeSort(client);
        } finally {
            if (openedSilent) {
                client.currentScreen = null;
            }
        }
    }

    private void executeSort(MinecraftClient client) {
        int syncId = client.player.playerScreenHandler.syncId;

        for (int hotbarIdx = 0; hotbarIdx < 9; hotbarIdx++) {
            SlotSelection filter = getDropdownForSlot(hotbarIdx).get();
            if (filter == SlotSelection.NONE) continue;

            ItemStack currentHotbarItem = client.player.getInventory().getStack(hotbarIdx);
            if (getItemCategory(currentHotbarItem) == filter) {
                if (shouldUpgradeSlot(client, filter, currentHotbarItem, hotbarIdx)) return;
                continue;
            }

            int candidateIdx = findItemInInventory(client, filter);
            if (filter == SlotSelection.CONSUMABLES) {
                candidateIdx = findConsumableItem(client);
            } else if (filter == SlotSelection.THROWABLE && potionPriority.get()) {
                int potionSlot = findPotionSlot(client);
                if (potionSlot != -1) candidateIdx = potionSlot;
            }
            if (candidateIdx == -1) continue;

            ItemStack candidate = client.player.getInventory().getStack(candidateIdx);
            if (getItemCategory(candidate) != filter) continue;

            hudVisibleTicks = sortingDelay.get() * 2;
            doSwap(client, containerSlot(candidateIdx), hotbarIdx);
            delayTimer = 0;
            return;
        }
    }

    // ---------------------------------------------------------------
    //  Safety checks
    // ---------------------------------------------------------------

    private boolean safetyChecksPass(MinecraftClient client) {
        if (requireNoMovement.get() && isMoving(client)) {
            delayTimer = 0;
            return false;
        }

        if (requireInventoryOpen.get() && client.currentScreen == null) {
            delayTimer = 0;
            return false;
        }

        if (!simulateOpen.get() && client.currentScreen == null) {
            delayTimer = 0;
            return false;
        }

        return true;
    }

    private boolean isMoving(MinecraftClient client) {
        if (client.options.forwardKey.isPressed() || client.options.backKey.isPressed() ||
            client.options.leftKey.isPressed() || client.options.rightKey.isPressed()) {
            prevYaw = client.player.getYaw();
            prevPitch = client.player.getPitch();
            return true;
        }
        float yawDiff = Math.abs(client.player.getYaw() - prevYaw);
        float pitchDiff = Math.abs(client.player.getPitch() - prevPitch);
        boolean moving = yawDiff > 0.5f || pitchDiff > 0.5f;
        prevYaw = client.player.getYaw();
        prevPitch = client.player.getPitch();
        return moving;
    }

    // ---------------------------------------------------------------
    //  Item helpers
    // ---------------------------------------------------------------

    private boolean hasPotionInInventory(MinecraftClient client) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.getItem() instanceof PotionItem) return true;
        }
        return false;
    }

    private int findPotionSlot(MinecraftClient client) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.getItem() instanceof PotionItem) return i;
        }
        return -1;
    }

    private int findConsumableItem(MinecraftClient client) {
        if (gapplePriority.get()) {
            Item primary = gappleMode.get() == GappleMode.ENCHANTED ? Items.ENCHANTED_GOLDEN_APPLE : Items.GOLDEN_APPLE;
            Item secondary = gappleMode.get() == GappleMode.ENCHANTED ? Items.GOLDEN_APPLE : Items.ENCHANTED_GOLDEN_APPLE;
            int slot = findSpecificItemSlot(client, primary);
            if (slot != -1) return slot;
            slot = findSpecificItemSlot(client, secondary);
            if (slot != -1) return slot;
        }
        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.get(DataComponentTypes.FOOD) != null) return i;
        }
        return -1;
    }

    private int findSpecificItemSlot(MinecraftClient client, Item item) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.isOf(item)) return i;
        }
        return -1;
    }

    private boolean isGoldenApple(ItemStack stack) {
        return stack.isOf(Items.GOLDEN_APPLE) || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE);
    }

    private int findGappleSlot(MinecraftClient client) {
        Item primary = gappleMode.get() == GappleMode.ENCHANTED ? Items.ENCHANTED_GOLDEN_APPLE : Items.GOLDEN_APPLE;
        Item secondary = gappleMode.get() == GappleMode.ENCHANTED ? Items.GOLDEN_APPLE : Items.ENCHANTED_GOLDEN_APPLE;
        int slot = findSpecificItemSlot(client, primary);
        if (slot != -1) return slot;
        return findSpecificItemSlot(client, secondary);
    }

    private boolean shouldUpgradeSlot(MinecraftClient client, SlotSelection filter, ItemStack current, int hotbarIdx) {
        if (filter == SlotSelection.THROWABLE && potionPriority.get() && !(current.getItem() instanceof PotionItem)) {
            int potionSlot = findPotionSlot(client);
            if (potionSlot != -1 && potionSlot != hotbarIdx) {
                hudVisibleTicks = sortingDelay.get() * 2;
                doSwap(client, containerSlot(potionSlot), hotbarIdx);
                delayTimer = 0;
                return true;
            }
        }
        if (filter == SlotSelection.CONSUMABLES && gapplePriority.get() && !isGoldenApple(current)) {
            int gappleSlot = findGappleSlot(client);
            if (gappleSlot != -1 && gappleSlot != hotbarIdx) {
                hudVisibleTicks = sortingDelay.get() * 2;
                doSwap(client, containerSlot(gappleSlot), hotbarIdx);
                delayTimer = 0;
                return true;
            }
        }
        return false;
    }

    private int findItemInInventory(MinecraftClient client, SlotSelection filter) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            if (getItemCategory(stack) == filter) return i;
        }
        return -1;
    }

    private static int tierScore(ItemStack stack) {
        Item item = stack.getItem();
        if (item == Items.NETHERITE_SWORD || item == Items.NETHERITE_PICKAXE ||
            item == Items.NETHERITE_AXE || item == Items.NETHERITE_SHOVEL ||
            item == Items.NETHERITE_HOE) return 5;
        if (item == Items.DIAMOND_SWORD || item == Items.DIAMOND_PICKAXE ||
            item == Items.DIAMOND_AXE || item == Items.DIAMOND_SHOVEL ||
            item == Items.DIAMOND_HOE) return 4;
        if (item == Items.IRON_SWORD || item == Items.IRON_PICKAXE ||
            item == Items.IRON_AXE || item == Items.IRON_SHOVEL ||
            item == Items.IRON_HOE) return 3;
        if (item == Items.STONE_SWORD || item == Items.STONE_PICKAXE ||
            item == Items.STONE_AXE || item == Items.STONE_SHOVEL ||
            item == Items.STONE_HOE) return 2;
        if (item == Items.GOLDEN_SWORD || item == Items.GOLDEN_PICKAXE ||
            item == Items.GOLDEN_AXE || item == Items.GOLDEN_SHOVEL ||
            item == Items.GOLDEN_HOE) return 1;
        if (item == Items.WOODEN_SWORD || item == Items.WOODEN_PICKAXE ||
            item == Items.WOODEN_AXE || item == Items.WOODEN_SHOVEL ||
            item == Items.WOODEN_HOE) return 0;
        return -1;
    }

    private int enchLevel(ItemStack stack, RegistryKey<Enchantment> ench) {
        var e = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (e == null) return 0;
        for (RegistryEntry<Enchantment> entry : e.getEnchantments()) {
            if (entry.matchesKey(ench)) return e.getLevel(entry);
        }
        return 0;
    }

    private int scoreItem(ItemStack stack) {
        int score = 0;
        SlotSelection cat = getItemCategory(stack);

        // material tier
        int tier = tierScore(stack);
        if (tier >= 0) score += tier * 1000;

        // tool enchants: Efficiency, Fortune, Silk Touch
        if (cat == SlotSelection.PICKAXE || cat == SlotSelection.SHOVEL ||
            cat == SlotSelection.AXE || cat == SlotSelection.HOE) {
            score += enchLevel(stack, Enchantments.EFFICIENCY) * 100;
            if (preferFortune.get() && hasEnchantment(stack, Enchantments.FORTUNE)) score += 200;
            if (preferSilkTouch.get() && hasEnchantment(stack, Enchantments.SILK_TOUCH)) score += 150;
            score += enchLevel(stack, Enchantments.UNBREAKING) * 10;
        }

        // weapon enchants: Sharpness, Fire Aspect, sweeping, plus base damage
        if (cat == SlotSelection.SWORD || cat == SlotSelection.AXE) {
            score += enchLevel(stack, Enchantments.SHARPNESS) * 100;
            if (hasEnchantment(stack, Enchantments.FIRE_ASPECT)) score += 30;
            score += enchLevel(stack, Enchantments.UNBREAKING) * 10;
            var attr = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
            if (attr != null) {
                for (var mod : attr.modifiers()) {
                    if (mod.attribute() == EntityAttributes.ATTACK_DAMAGE) {
                        score += (int) (mod.modifier().value() * 10);
                    }
                }
            }
        }

        // bow enchants
        if (cat == SlotSelection.BOW) {
            score += enchLevel(stack, Enchantments.POWER) * 100;
            score += enchLevel(stack, Enchantments.PUNCH) * 30;
            if (hasEnchantment(stack, Enchantments.FLAME)) score += 20;
        }

        // crossbow enchants
        if (cat == SlotSelection.CROSSBOW) {
            score += enchLevel(stack, Enchantments.QUICK_CHARGE) * 100;
            if (hasEnchantment(stack, Enchantments.PIERCING)) score += 50;
            if (hasEnchantment(stack, Enchantments.MULTISHOT)) score += 50;
        }

        return score;
    }

    private boolean hasEnchantment(ItemStack stack, RegistryKey<Enchantment> ench) {
        return enchLevel(stack, ench) > 0;
    }

    public static SlotSelection getItemCategory(ItemStack stack) {
        if (stack.isEmpty()) return SlotSelection.NONE;
        Item item = stack.getItem();

        if (stack.isIn(ItemTags.SWORDS)) return SlotSelection.SWORD;
        if (stack.isIn(ItemTags.AXES)) return SlotSelection.AXE;
        if (stack.isIn(ItemTags.PICKAXES)) return SlotSelection.PICKAXE;
        if (stack.isIn(ItemTags.SHOVELS)) return SlotSelection.SHOVEL;
        if (stack.isIn(ItemTags.HOES)) return SlotSelection.HOE;

        if (item == Items.MACE || item instanceof MaceItem) return SlotSelection.MACE;
        if (item == Registries.ITEM.get(Identifier.ofVanilla("spear"))) return SlotSelection.SPEAR;

        if (item == Items.COBWEB) return SlotSelection.COBWEBS;
        if (item instanceof BlockItem) return SlotSelection.BLOCKS;
        if (item == Items.LAVA_BUCKET || item == Items.WATER_BUCKET) return SlotSelection.BUCKETS;

        if (item == Items.BOW) return SlotSelection.BOW;
        if (item == Items.CROSSBOW) return SlotSelection.CROSSBOW;

        if (item instanceof PotionItem || THROWABLES.contains(item)) return SlotSelection.THROWABLE;

        if (stack.get(DataComponentTypes.FOOD) != null) return SlotSelection.CONSUMABLES;

        return SlotSelection.NONE;
    }

    private EnumSetting<SlotSelection> getDropdownForSlot(int slot) {
        return switch (slot) {
            case 0 -> slot1; case 1 -> slot2; case 2 -> slot3;
            case 3 -> slot4; case 4 -> slot5; case 5 -> slot6;
            case 6 -> slot7; case 7 -> slot8; case 8 -> slot9;
            default -> throw new IndexOutOfBoundsException();
        };
    }

    // ---------------------------------------------------------------
    //  Click operations
    // ---------------------------------------------------------------

    private void doSwap(MinecraftClient client, int containerSlot, int hotbarIndex) {
        int syncId = client.player.playerScreenHandler.syncId;
        SlotHighlightUtil.markNext(client.player.playerScreenHandler, containerSlot, () -> highlightSlots.get());
        client.interactionManager.clickSlot(syncId, containerSlot, hotbarIndex, SlotActionType.SWAP, client.player);
    }

    private static int containerSlot(int inventoryIndex) {
        if (inventoryIndex < 9) return 36 + inventoryIndex;
        return inventoryIndex;
    }

    private int nextAcDelay() {
        int min = acDelayMin.get();
        int max = acDelayMax.get();
        if (min >= max) return min;
        return min + RNG.nextInt(max - min + 1);
    }

    // ---------------------------------------------------------------
    //  Internal types
    // ---------------------------------------------------------------

    private enum ActionType { SWAP, DROP }

    private static final class SwapAction {
        final ActionType type;
        final int sourceInvIdx;
        final int targetHotbar;

        SwapAction(ActionType type, int sourceInvIdx, int targetHotbar) {
            this.type = type;
            this.sourceInvIdx = sourceInvIdx;
            this.targetHotbar = targetHotbar;
        }

        static SwapAction swap(int sourceInvIdx, int targetHotbar) {
            return new SwapAction(ActionType.SWAP, sourceInvIdx, targetHotbar);
        }

        static SwapAction drop(int sourceInvIdx) {
            return new SwapAction(ActionType.DROP, sourceInvIdx, -1);
        }
    }

    // ---------------------------------------------------------------
    //  Legacy debug flag (removed — no log spam)
    // ---------------------------------------------------------------
}
