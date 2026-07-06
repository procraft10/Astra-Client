package com.astraclient.module.impl.player;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.impl.movement.BlinkModule;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.ListSetting;
import com.astraclient.module.setting.TextSetting;
import com.astraclient.gui.SilentInventoryScreen;
import com.astraclient.gui.SimulatedInventoryOverlay;
import com.astraclient.util.GhostSwap;
import com.astraclient.util.SlotHighlightUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.*;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.SlotActionType;

import java.util.*;

public final class InventoryCleanerModule extends Module {
    private final BoolSetting throwJunk = setting(new BoolSetting("Throw junk", false, "Automatically throw away junk items"));
    private final TextSetting whitelist = setting(new TextSetting("Whitelist", "diamond_sword,bow,ender_pearl,golden_apple,totem_of_undying", "Items to keep when throwing junk"));
    private final TextSetting blacklist = setting(new TextSetting("Blacklist", "rotten_flesh,poisonous_potato", "Items to always throw away"));

    // Worse Gear Discard
    private final BoolSetting worseGearDiscard = setting(new BoolSetting("Worse Gear Discard", false, "Automatically throw out worse armor/tools when better ones exist"));
    private final ListSetting discardGearTypes = setting(new ListSetting("Discard Gear Types",
        List.of("Helmet", "Chestplate", "Leggings", "Boots", "Sword", "Axe", "Pickaxe", "Shovel", "Hoe", "Bow", "Crossbow", "Mace", "Trident"),
        List.of("Helmet", "Chestplate", "Leggings", "Boots", "Sword", "Axe", "Pickaxe", "Shovel", "Hoe", "Bow", "Crossbow", "Mace", "Trident"),
        "Gear categories the module is allowed to discard"));

    // Limits
    private final IntSetting blockLimit = setting(new IntSetting("Block Limit", 64, 0, 512, 8, "Max building blocks to keep (0 = unlimited)"));
    private final IntSetting foodLimit = setting(new IntSetting("Food Limit", 16, 0, 128, 4, "Max food items to keep (0 = unlimited)"));
    private final IntSetting potionLimit = setting(new IntSetting("Potion Limit", 7, 0, 30, 1, "Max potions to keep (0 = unlimited)"));
    private final IntSetting windChargeLimit = setting(new IntSetting("Wind Charge (stacks)", 1, 0, 30, 1, "Max stacks of wind charges to keep (0 = unlimited)"));
    private final BoolSetting keepGapples = setting(new BoolSetting("Keep Golden Apples", true, "Protect golden apples from food limit"));
    private final BoolSetting keepNormalFood = setting(new BoolSetting("Keep Normal Food", true, "Protect normal food from food limit"));

    // PvP Mode
    private final BoolSetting pvpMode = setting(new BoolSetting("PvP Mode", false, "Only retain PvP-essential items, discard non-essential junk and inferior duplicate gear"));
    private final IntSetting totemLimit = setting(new IntSetting("Totem Limit", 5, 0, 30, 1, "Max totems to keep (0 = unlimited)"));
    private final IntSetting shieldLimit = setting(new IntSetting("Shield Limit", 1, 0, 30, 1, "Max shields to keep (0 = unlimited)"));
    private final IntSetting pearlLimit = setting(new IntSetting("Pearl Limit", 2, 0, 30, 1, "Max stacks of ender pearls to keep (0 = unlimited)"));
    private final IntSetting cobwebMax = setting(new IntSetting("Cobwebs (stacks)", 1, 0, 30, 1, "Max stacks of cobwebs to keep (0 = unlimited)"));
    private final BoolSetting pvpDiscardWorse = setting(new BoolSetting("Discard Worse Gear", true, "Discard lower-tier duplicate gear in PvP mode"));
    private final IntSetting waterBucketLimit = setting(new IntSetting("Water Bucket Limit", 1, 0, 30, 1, "Max water buckets to keep (0 = unlimited)"));
    private final IntSetting maceLimit = setting(new IntSetting("Mace Limit", 1, 0, 30, 1, "Max maces to keep (0 = unlimited)"));
    private final IntSetting tntLimit = setting(new IntSetting("TNT Limit", 4, 0, 64, 1, "Max TNT to keep (0 = unlimited)"));

    // Simulation
    private final BoolSetting inventorySimulation = setting(new BoolSetting("Simulate Inventory Opening", false, "Silently open inventory for cleaner operations"));
    private final IntSetting clickDelayMin = setting(new IntSetting("Click Delay Min (ticks)", 0, 0, 40, 1, "Minimum delay between actions in game ticks"));
    private final IntSetting clickDelayMax = setting(new IntSetting("Click Delay Max (ticks)", 0, 0, 40, 1, "Maximum delay between actions in game ticks"));
    private final BoolSetting requireNoMovement = setting(new BoolSetting("Requires No Movement", false, "Pauses when player is moving"));
    private final BoolSetting requireInventoryOpen = setting(new BoolSetting("Requires Inventory Open", false, "Only runs when an inventory GUI is open"));
    private final BoolSetting autoBlink = setting(new BoolSetting("Auto-Blink", false, "Automatically enable Blink while cleaning, then release packets on finish"));
    private final BoolSetting highlightSlots = setting(new BoolSetting("Highlight Slots", true, "Highlight thrown slots green then red"));

    private int delayTimer;
    private int hudVisibleTicks;
    private float prevYaw;
    private float prevPitch;
    private int lastSelectedSlot;
    private int scrollCooldown;
    private boolean autoBlinked;

    private static final Random RNG = new Random();

    private static InventoryCleanerModule instance;

    public InventoryCleanerModule() {
        super("InventoryCleaner", "Advanced inventory cleaning with gear filtering and simulation delays.", Category.PLAYER);
        instance = this;
    }

    public static InventoryCleanerModule getInstance() { return instance; }
    public boolean isSimulateOpen() { return inventorySimulation.get(); }
    public boolean isHudVisible() { return hudVisibleTicks > 0; }

    @Override
    public void onEnable(MinecraftClient client) {
        delayTimer = 0;
        hudVisibleTicks = 0;
        if (client.player != null) {
            prevYaw = client.player.getYaw();
            prevPitch = client.player.getPitch();
            lastSelectedSlot = client.player.getInventory().getSelectedSlot();
        }
        scrollCooldown = 0;
        SimulatedInventoryOverlay.register();
        SlotHighlightUtil.ensureRegistered();
        autoBlinked = false;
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
        hudVisibleTicks = 0;
        scrollCooldown = 0;
        if (client.player != null) SlotHighlightUtil.clear(client.player.playerScreenHandler);
        if (autoBlinked) {
            autoBlinked = false;
            BlinkModule blink = BlinkModule.getInstance();
            if (blink != null) blink.setEnabled(false);
        }
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.interactionManager == null || client.world == null) return;
        if (!checksPass(client)) return;

        int currentSlot = client.player.getInventory().getSelectedSlot();
        if (currentSlot != lastSelectedSlot) {
            scrollCooldown = 4;
            lastSelectedSlot = currentSlot;
        }
        if (scrollCooldown > 0) {
            scrollCooldown--;
            return;
        }

        if (delayTimer > 0) {
            delayTimer--;
            return;
        }
        if (hudVisibleTicks > 0) hudVisibleTicks--;

        boolean openedSilent = false;
        if (inventorySimulation.get() && client.currentScreen == null) {
            client.currentScreen = SilentInventoryScreen.getInstance();
            openedSilent = true;
        }

        try {
            int syncId = client.player.playerScreenHandler.syncId;
            boolean didAction = false;

            if (pvpMode.get()) {
                didAction = pvpClean(client, syncId);
            } else {
                if (!didAction && blockLimit.get() > 0) didAction = enforceBlockLimit(client, syncId);
                if (!didAction && foodLimit.get() > 0) didAction = enforceFoodLimit(client, syncId);
                if (!didAction && potionLimit.get() > 0) didAction = enforcePotionLimit(client, syncId);
                if (!didAction && windChargeLimit.get() > 0) didAction = enforceWindChargeLimit(client, syncId);
                if (!didAction && throwJunk.get()) didAction = dropBlacklisted(client, syncId);
                if (!didAction && worseGearDiscard.get()) didAction = discardWorseGear(client, syncId);
            }

            if (didAction) {
                if (!autoBlink.get()) {
                    delayTimer = getClickDelay();
                }
                hudVisibleTicks = 4;
            }
        } finally {
            if (openedSilent) {
                client.currentScreen = null;
            }
        }
    }

    private int getClickDelay() {
        int min = Math.min(clickDelayMin.get(), clickDelayMax.get());
        int max = Math.max(clickDelayMin.get(), clickDelayMax.get());
        if (min >= max) return min;
        return min + RNG.nextInt(max - min + 1);
    }

    private boolean checksPass(MinecraftClient client) {
        if (requireNoMovement.get() && isMoving(client)) return false;
        if (requireInventoryOpen.get() && client.currentScreen == null) return false;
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

    private boolean dropBlacklisted(MinecraftClient client, int syncId) {
        String text = blacklist.get();
        if (text.isEmpty()) return false;

        Set<String> ids = new HashSet<>();
        for (String part : text.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) ids.add(trimmed);
        }
        if (ids.isEmpty()) return false;

        Set<String> keepIds = new HashSet<>();
        String keepText = whitelist.get();
        if (!keepText.isEmpty()) {
            for (String part : keepText.split(",")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) keepIds.add(trimmed);
            }
        }

        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            String id = Registries.ITEM.getId(stack.getItem()).toString();
            if (keepIds.contains(id)) continue;
            if (ids.contains(id)) {
                if (clickThrow(client, syncId, i)) return true;
            }
        }
        return false;
    }

    private boolean enforceBlockLimit(MinecraftClient client, int syncId) {
        int limit = blockLimit.get();
        int count = 0;

        for (int i = 0; i < 41; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem)) continue;
            count += stack.getCount();
        }

        if (count <= limit) return false;

        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem)) continue;
            if (clickThrow(client, syncId, i)) return true;
        }
        return false;
    }

    private boolean isFood(ItemStack stack) {
        return stack.get(DataComponentTypes.FOOD) != null;
    }

    private boolean isGoldenApple(ItemStack stack) {
        return stack.isOf(Items.GOLDEN_APPLE) || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE);
    }

    private boolean enforceFoodLimit(MinecraftClient client, int syncId) {
        int limit = foodLimit.get();
        if (limit <= 0) return false;

        int totalFood = 0;

        for (int i = 0; i < 41; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty() || !isFood(stack)) continue;
            if (isGoldenApple(stack) && keepGapples.get()) continue;
            if (!isGoldenApple(stack) && keepNormalFood.get()) continue;
            totalFood += stack.getCount();
        }

        if (totalFood <= limit) return false;

        for (int i = 35; i >= 0; i--) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty() || !isFood(stack)) continue;
            if (isGoldenApple(stack) && keepGapples.get()) continue;
            if (!isGoldenApple(stack) && keepNormalFood.get()) continue;

            if (clickThrow(client, syncId, i)) return true;
        }
        return false;
    }

    private boolean enforcePotionLimit(MinecraftClient client, int syncId) {
        int limit = potionLimit.get();
        if (limit <= 0) return false;

        int totalPotions = 0;
        for (int i = 0; i < 41; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty() || !isPotion(stack)) continue;
            totalPotions += stack.getCount();
        }

        if (totalPotions <= limit) return false;

        for (int i = 35; i >= 0; i--) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty() || !isPotion(stack)) continue;
            if (clickThrow(client, syncId, i)) return true;
        }
        return false;
    }

    private boolean enforceWindChargeLimit(MinecraftClient client, int syncId) {
        int limit = windChargeLimit.get() * 16;
        if (limit <= 0) return false;

        int total = 0;
        for (int i = 0; i < 41; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty() || !stack.isOf(Items.WIND_CHARGE)) continue;
            total += stack.getCount();
        }

        if (total <= limit) return false;

        for (int i = 35; i >= 0; i--) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty() || !stack.isOf(Items.WIND_CHARGE)) continue;
            if (clickThrow(client, syncId, i)) return true;
        }
        return false;
    }

    private boolean isPotion(ItemStack stack) {
        return stack.isOf(Items.POTION) || stack.isOf(Items.SPLASH_POTION) || stack.isOf(Items.LINGERING_POTION);
    }

    private boolean discardWorseGear(MinecraftClient client, int syncId) {
        Set<String> allowedTypes = discardGearTypes.get();

        List<ItemStack> pool = new ArrayList<>();
        for (int i = 0; i < 41; i++) {
            pool.add(client.player.getInventory().getStack(i));
        }
        // Include equipped armor in the comparison pool
        EquipmentSlot[] armorSlots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (EquipmentSlot slot : armorSlots) {
            pool.add(client.player.getEquippedStack(slot));
        }

        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;

            String gearType = getGearType(stack);
            if (gearType == null) continue;
            if (!allowedTypes.contains(gearType)) continue;

            ItemStack best = findBestOfType(pool, gearType, i);
            if (best != null && best != stack) {
                int myScore = scoreItem(stack);
                int bestScore = scoreItem(best);
                if (myScore < bestScore || (myScore == bestScore && stack.getDamage() >= best.getDamage())) {
                    if (clickThrow(client, syncId, i)) return true;
                }
            }
        }
        return false;
    }

    private boolean isPvPEssential(ItemStack stack) {
        Item item = stack.getItem();
        var equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        if (equippable != null) {
            var slot = equippable.slot();
            // Only player equipment slots (head/chest/legs/feet) count as PvP essential.
            // Wolf armor (string, etc.) should not be kept.
            if (slot == net.minecraft.entity.EquipmentSlot.HEAD
                || slot == net.minecraft.entity.EquipmentSlot.CHEST
                || slot == net.minecraft.entity.EquipmentSlot.LEGS
                || slot == net.minecraft.entity.EquipmentSlot.FEET) return true;
        }
        if (stack.isIn(ItemTags.SWORDS) || stack.isIn(ItemTags.AXES)) return true;
        if (stack.isIn(ItemTags.PICKAXES) || stack.isIn(ItemTags.SHOVELS) || stack.isIn(ItemTags.HOES)) return true;
        if (item == Items.BOW || item == Items.CROSSBOW) return true;
        if (item == Items.TRIDENT || item instanceof MaceItem) return true;
        if (isFood(stack)) return true;
        if (isPotion(stack)) return true;
        if (item == Items.ENDER_PEARL || item == Items.TOTEM_OF_UNDYING || item == Items.SHIELD) return true;
        if (item == Items.WIND_CHARGE) return true;
        if (item == Items.ARROW || item == Items.SPECTRAL_ARROW) return true;
        if (item == Items.COBWEB) return true;
        if (item == Items.TNT) return true;
        if (item == Items.LAVA_BUCKET || item == Items.WATER_BUCKET || item == Items.BUCKET) return true;
        if (item instanceof BlockItem) return true;
        return false;
    }

    private boolean pvpClean(MinecraftClient client, int syncId) {
        int tLimit = totemLimit.get();
        int sLimit = shieldLimit.get();
        int tCount = 0;
        int sCount = 0;
        int bLimit = blockLimit.get();
        int pLimit = pearlLimit.get() * 16;
        int cLimit = cobwebMax.get() * 64;
        int potLimit = potionLimit.get();
        int wcLimit = windChargeLimit.get() * 16;
        int wbLimit = waterBucketLimit.get();
        int mLimit = maceLimit.get();
        int tnLimit = tntLimit.get();
        int blockCount = 0;
        int pearlCount = 0;
        int cobwebCount = 0;
        int potionCount = 0;
        int windChargeCount = 0;
        int waterBucketCount = 0;
        int maceCount = 0;
        int tntCount = 0;

        Map<String, int[]> bestScorePerType = new HashMap<>();
        Map<String, Integer> bestSlotPerType = new HashMap<>();
        for (int i = 0; i < 41; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            if (stack.isOf(Items.TOTEM_OF_UNDYING)) tCount += stack.getCount();
            if (stack.isOf(Items.SHIELD)) sCount += stack.getCount();
            if (stack.isOf(Items.ENDER_PEARL)) pearlCount += stack.getCount();
            if (stack.isOf(Items.COBWEB)) cobwebCount += stack.getCount();
            if (stack.isOf(Items.WIND_CHARGE)) windChargeCount += stack.getCount();
            if (stack.isOf(Items.WATER_BUCKET)) waterBucketCount += stack.getCount();
            if (stack.getItem() instanceof MaceItem) maceCount += stack.getCount();
            if (stack.isOf(Items.TNT)) tntCount += stack.getCount();
            if (isPotion(stack)) potionCount += stack.getCount();
            if (stack.getItem() instanceof BlockItem && !stack.isOf(Items.TNT)) blockCount += stack.getCount();
            String type = getGearType(stack);
            if (type != null) {
                int sc = scoreItem(stack);
                int dmg = stack.getDamage();
                int[] existing = bestScorePerType.get(type);
                if (existing == null) {
                    bestScorePerType.put(type, new int[]{sc, dmg});
                    bestSlotPerType.put(type, i);
                } else if (sc > existing[0] || (sc == existing[0] && dmg < existing[1])) {
                    bestScorePerType.put(type, new int[]{sc, dmg});
                    bestSlotPerType.put(type, i);
                }
            }
        }
        // Include equipped armor in best-score comparison
        EquipmentSlot[] armorSlots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (EquipmentSlot slot : armorSlots) {
            ItemStack stack = client.player.getEquippedStack(slot);
            if (stack.isEmpty()) continue;
            String type = getGearType(stack);
            if (type != null) {
                int sc = scoreItem(stack);
                int dmg = stack.getDamage();
                int[] existing = bestScorePerType.get(type);
                if (existing == null || sc > existing[0] || (sc == existing[0] && dmg < existing[1])) {
                    bestScorePerType.put(type, new int[]{sc, dmg});
                    bestSlotPerType.put(type, -1);
                }
            }
        }

        // Only discard from inventory/hotbar (0-35), never from equipped armor/offhand
        for (int i = 35; i >= 0; i--) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;

            Item item = stack.getItem();

            // Protect golden apples if setting enabled
            if (isGoldenApple(stack) && keepGapples.get()) continue;

            // Discard worse duplicate gear (before excess checks — prioritize gear cleanup)
            if (pvpDiscardWorse.get()) {
                    String type = getGearType(stack);
                    if (type != null) {
                        int myScore = scoreItem(stack);
                        int[] best = bestScorePerType.get(type);
                        if (best != null && (myScore < best[0] || (myScore == best[0] && stack.getDamage() >= best[1]))) {
                            Integer bestSlot = bestSlotPerType.get(type);
                            if (bestSlot != null && bestSlot == i) continue;
                            if (clickThrow(client, syncId, i)) return true;
                        }
                    }
            }

            // Drop excess totems
            if (stack.isOf(Items.TOTEM_OF_UNDYING) && tCount > tLimit) {
                if (clickThrow(client, syncId, i)) { tCount--; return true; }
            }

            // Drop excess shields
            if (stack.isOf(Items.SHIELD) && sCount > sLimit) {
                if (clickThrow(client, syncId, i)) { sCount--; return true; }
            }

            // Drop excess pearls
            if (stack.isOf(Items.ENDER_PEARL) && pearlCount > pLimit) {
                if (clickThrow(client, syncId, i)) { pearlCount--; return true; }
            }

            // Drop excess cobwebs
            if (stack.isOf(Items.COBWEB) && cobwebCount > cLimit) {
                if (clickThrow(client, syncId, i)) { cobwebCount--; return true; }
            }

            // Drop excess wind charges
            if (stack.isOf(Items.WIND_CHARGE) && windChargeCount > wcLimit) {
                if (clickThrow(client, syncId, i)) { windChargeCount--; return true; }
            }

            // Drop excess water buckets
            if (stack.isOf(Items.WATER_BUCKET) && waterBucketCount > wbLimit) {
                if (clickThrow(client, syncId, i)) { waterBucketCount--; return true; }
            }

            // Drop excess maces (skip best mace)
            if (item instanceof MaceItem && maceCount > mLimit) {
                Integer bestMaceSlot = bestSlotPerType.get("Mace");
                if (bestMaceSlot != null && bestMaceSlot == i) continue;
                if (clickThrow(client, syncId, i)) { maceCount--; return true; }
            }

            // Drop excess blocks
            if (bLimit > 0 && blockCount > bLimit && stack.getItem() instanceof BlockItem && !stack.isOf(Items.TNT)) {
                if (clickThrow(client, syncId, i)) { blockCount--; return true; }
            }

            // Drop excess TNT
            if (tnLimit > 0 && tntCount > tnLimit && stack.isOf(Items.TNT)) {
                if (clickThrow(client, syncId, i)) { tntCount--; return true; }
            }

            // Drop excess potions
            if (isPotion(stack) && potionCount > potLimit) {
                if (clickThrow(client, syncId, i)) { potionCount--; return true; }
            }

            // Drop non-PvP-essential items
            if (!isPvPEssential(stack)) {
                if (clickThrow(client, syncId, i)) return true;
            }
        }
        return false;
    }

    private String getGearType(ItemStack stack) {
        Item item = stack.getItem();
        var equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        if (equippable != null) {
            return switch (equippable.slot()) {
                case HEAD -> "Helmet";
                case CHEST -> "Chestplate";
                case LEGS -> "Leggings";
                case FEET -> "Boots";
                default -> null;
            };
        }
        if (stack.isIn(ItemTags.SWORDS)) return "Sword";
        if (stack.isIn(ItemTags.PICKAXES)) return "Pickaxe";
        if (stack.isIn(ItemTags.SHOVELS)) return "Shovel";
        if (stack.isIn(ItemTags.AXES)) return "Axe";
        if (stack.isIn(ItemTags.HOES)) return "Hoe";
        if (item == Items.BOW) return "Bow";
        if (item == Items.CROSSBOW) return "Crossbow";
        if (item == Items.MACE || item instanceof MaceItem) return "Mace";
        if (item == Items.TRIDENT) return "Trident";
        return null;
    }

    private ItemStack findBestOfType(List<ItemStack> items, String type, int excludeIndex) {
        ItemStack best = null;
        int bestScore = -1;
        for (int i = 0; i < items.size(); i++) {
            if (i == excludeIndex) continue;
            ItemStack s = items.get(i);
            if (s.isEmpty()) continue;
            if (!type.equals(getGearType(s))) continue;
            int sc = scoreItem(s);
            if (sc > bestScore) {
                bestScore = sc;
                best = s;
            }
        }
        return best;
    }

    private int scoreItem(ItemStack stack) {
        int score = 0;
        int maxDmg = stack.getMaxDamage();
        if (maxDmg > 0) {
            score -= (stack.getDamage() * 200) / maxDmg;
        }
        Item item = stack.getItem();

        if (stack.get(DataComponentTypes.EQUIPPABLE) != null) {
            score += enchantmentScore(stack);
            if (hasEnchantment(stack, Enchantments.PROTECTION)) score += 50;
            if (hasEnchantment(stack, Enchantments.BLAST_PROTECTION)) score += 30;
            if (hasEnchantment(stack, Enchantments.PROJECTILE_PROTECTION)) score += 30;
            if (hasEnchantment(stack, Enchantments.FIRE_PROTECTION)) score += 30;
            if (hasEnchantment(stack, Enchantments.UNBREAKING)) score += 20;
            if (hasEnchantment(stack, Enchantments.MENDING)) score += 40;
            int tier = tierScore(stack);
            if (tier >= 0) score += tier * 100;
            return score;
        }

        if (stack.isIn(ItemTags.SWORDS) || stack.isIn(ItemTags.AXES)) {
            score += tierScore(stack) * 100;
            score += enchLevel(stack, Enchantments.SHARPNESS) * 100;
            if (hasEnchantment(stack, Enchantments.FIRE_ASPECT)) score += 30;
            if (hasEnchantment(stack, Enchantments.SWEEPING_EDGE)) score += 20;
            score += enchLevel(stack, Enchantments.UNBREAKING) * 10;
            if (stack.isIn(ItemTags.AXES)) {
                score += enchLevel(stack, Enchantments.EFFICIENCY) * 100;
                if (hasEnchantment(stack, Enchantments.FORTUNE)) score += 200;
                if (hasEnchantment(stack, Enchantments.SILK_TOUCH)) score += 150;
            }
            var attr = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
            if (attr != null) {
                for (var mod : attr.modifiers()) {
                    if (mod.attribute() == EntityAttributes.ATTACK_DAMAGE) {
                        score += (int) (mod.modifier().value() * 10);
                    }
                }
            }
            return score;
        }

        if (stack.isIn(ItemTags.PICKAXES) || stack.isIn(ItemTags.SHOVELS) ||
            stack.isIn(ItemTags.HOES)) {
            score += tierScore(stack) * 100;
            score += enchLevel(stack, Enchantments.EFFICIENCY) * 100;
            if (hasEnchantment(stack, Enchantments.FORTUNE)) score += 200;
            if (hasEnchantment(stack, Enchantments.SILK_TOUCH)) score += 150;
            score += enchLevel(stack, Enchantments.UNBREAKING) * 10;
            return score;
        }

        if (item == Items.BOW) {
            score += enchLevel(stack, Enchantments.POWER) * 100;
            score += enchLevel(stack, Enchantments.PUNCH) * 30;
            if (hasEnchantment(stack, Enchantments.FLAME)) score += 20;
            return score;
        }

        if (item == Items.CROSSBOW) {
            score += enchLevel(stack, Enchantments.QUICK_CHARGE) * 100;
            if (hasEnchantment(stack, Enchantments.PIERCING)) score += 50;
            if (hasEnchantment(stack, Enchantments.MULTISHOT)) score += 50;
            var charged = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
            if (charged != null && !charged.isEmpty()) score += 1000;
            return score;
        }

        if (item instanceof MaceItem) {
            score += tierScore(stack) * 100;
            score += enchLevel(stack, Enchantments.UNBREAKING) * 10;
            if (hasEnchantment(stack, Enchantments.MENDING)) score += 40;
            return score;
        }

        if (item == Items.TRIDENT) {
            score += enchLevel(stack, Enchantments.IMPALING) * 100;
            if (hasEnchantment(stack, Enchantments.LOYALTY)) score += 50;
            if (hasEnchantment(stack, Enchantments.RIPTIDE)) score += 50;
            if (hasEnchantment(stack, Enchantments.CHANNELING)) score += 30;
            score += enchLevel(stack, Enchantments.UNBREAKING) * 10;
            if (hasEnchantment(stack, Enchantments.MENDING)) score += 40;
            var attr = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
            if (attr != null) {
                for (var mod : attr.modifiers()) {
                    if (mod.attribute() == EntityAttributes.ATTACK_DAMAGE) {
                        score += (int) (mod.modifier().value() * 10);
                    }
                }
            }
            return score;
        }

        return 0;
    }

    private int tierScore(ItemStack stack) {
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
        if (item instanceof MaceItem) return 4;
        if (stack.get(DataComponentTypes.EQUIPPABLE) != null) {
            String name = Registries.ITEM.getId(item).getPath().toLowerCase();
            if (name.contains("netherite")) return 5;
            if (name.contains("diamond")) return 4;
            if (name.contains("iron") && !name.contains("chain")) return 3;
            if (name.contains("chain")) return 2;
            if (name.contains("gold")) return 1;
            if (name.contains("leather")) return 0;
            return 0;
        }
        return -1;
    }

    private boolean hasEnchantment(ItemStack stack, RegistryKey<Enchantment> ench) {
        return enchLevel(stack, ench) > 0;
    }

    private int enchLevel(ItemStack stack, RegistryKey<Enchantment> ench) {
        var e = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (e == null) return 0;
        for (RegistryEntry<Enchantment> entry : e.getEnchantments()) {
            if (entry.matchesKey(ench)) return e.getLevel(entry);
        }
        return 0;
    }

    private int enchantmentScore(ItemStack stack) {
        var e = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (e == null) return 0;
        int score = 0;
        for (RegistryEntry<Enchantment> entry : e.getEnchantments()) {
            score += e.getLevel(entry) * 5;
        }
        return score;
    }

    private boolean clickThrow(MinecraftClient client, int syncId, int inventoryIndex) {
        int cs = containerSlot(inventoryIndex);
        SlotHighlightUtil.markNext(client.player.playerScreenHandler, cs, () -> highlightSlots.get());
        client.interactionManager.clickSlot(syncId, cs, 1, SlotActionType.THROW, client.player);
        return true;
    }

    private static int containerSlot(int inventoryIndex) {
        if (inventoryIndex < 9) return 36 + inventoryIndex;     // 0-8 → 36-44 (hotbar)
        if (inventoryIndex < 36) return inventoryIndex;         // 9-35 → 9-35 (main)
        if (inventoryIndex == 36) return 5;                     // helmet
        if (inventoryIndex == 37) return 6;                     // chestplate
        if (inventoryIndex == 38) return 7;                     // leggings
        if (inventoryIndex == 39) return 8;                     // boots
        return 45;                                              // 40 → offhand
    }
}
