package com.astraclient.module.impl.player;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.impl.movement.BlinkModule;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.gui.SilentInventoryScreen;
import com.astraclient.gui.SimulatedArmorOverlay;
import com.astraclient.gui.SimulatedInventoryOverlay;
import com.astraclient.util.GhostSwap;
import com.astraclient.util.SlotHighlightUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.SlotActionType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public final class AutoArmorModule extends Module {
    public enum EnchantPriority {
        Protection,
        BlastProtection,
        ProjectileProtection,
        FireProtection;

        @Override
        public String toString() {
            return name().replaceAll("([a-z])([A-Z])", "$1 $2");
        }
    }

    private final BoolSetting requireNoMovement = setting(new BoolSetting("Requires No Movement", true, "Pause while moving"));
    private final BoolSetting requireInventoryOpen = setting(new BoolSetting("Require Inventory Open", false, "Only equip while inventory screen is open"));
    private final IntSetting delayMin = setting(new IntSetting("Delay Min (ticks)", 2, 1, 30, 1, "Minimum delay between equip actions in game ticks"));
    private final IntSetting delayMax = setting(new IntSetting("Delay Max (ticks)", 3, 1, 30, 1, "Maximum delay between equip actions in game ticks"));
    private final BoolSetting simulateOpen = setting(new BoolSetting("Simulate Inventory Opening", true, "Simulate inventory open for silent equip"));
    private final BoolSetting armorOverlay = setting(new BoolSetting("Armor Overlay", true, "Show armor equipment overlay when simulating inventory"));
    private final BoolSetting allowBinding = setting(new BoolSetting("Allow Curse of Binding", false, "Allow equipping items with Curse of Binding"));
    private final BoolSetting allowVanishing = setting(new BoolSetting("Allow Curse of Vanishing", true, "Allow equipping items with Curse of Vanishing"));
    private final BoolSetting ignoreElytra = setting(new BoolSetting("Ignore Elytra", true, "Don't replace worn elytra with chestplate"));
    private final EnumSetting<EnchantPriority> priority = setting(new EnumSetting<>("Priority", EnchantPriority.Protection, EnchantPriority.class, "Enchantment priority for armor selection"));
    private final BoolSetting cancelMovementOnEquip = setting(new BoolSetting("Cancel Movement On Equip", false, "Suppress movement packets while equipping armor"));
    private final BoolSetting autoBlink = setting(new BoolSetting("Auto-Blink", false, "Automatically enable Blink while equipping, then release packets on finish"));
    private final BoolSetting highlightSlots = setting(new BoolSetting("Highlight Slots", true, "Highlight equipped armor slot green then red"));

    private int timer;
    private int hudVisibleTicks;
    private float prevYaw;
    private float prevPitch;
    private boolean autoBlinked;
    private boolean movementCancelled;
    private final Random rng = new Random();

    private static AutoArmorModule instance;

    public AutoArmorModule() {
        super("AutoArmor", "Automatically equips the best armor from your inventory.", Category.PLAYER);
        instance = this;
    }

    public static AutoArmorModule getInstance() { return instance; }
    public boolean isSimulateOpen() { return simulateOpen.get(); }
    public boolean isArmorOverlay() { return armorOverlay.get(); }
    public boolean isHudVisible() { return hudVisibleTicks > 0; }

    // ─── Armor data record for simulation ────────────────────────────────
    private record ArmorCandidate(int slot, ItemStack stack, double score) {}

    @Override
    public void onEnable(MinecraftClient client) {
        timer = 0;
        if (client.player != null) {
            prevYaw = client.player.getYaw();
            prevPitch = client.player.getPitch();
        }
        SimulatedInventoryOverlay.register();
        SimulatedArmorOverlay.register();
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
        timer = 0;
        movementCancelled = false;
        if (client.player != null) SlotHighlightUtil.clear(client.player.playerScreenHandler);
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
        if (GhostSwap.isMovementPressed()) { timer = 0; return; }
        if (!conditionsPass(client)) return;
        if (timer > 0) { timer--; return; }

        // Build simulated inventory state
        List<ArmorCandidate>[] candidatesBySlot = buildCandidates(client);
        double[] currentScores = new double[4];
        for (int i = 0; i < 4; i++) {
            EquipmentSlot slot = armorSlots[i];
            ItemStack worn = client.player.getEquippedStack(slot);
            currentScores[i] = score(worn);
        }

        // Find the slot with the biggest improvement
        int bestSlotIdx = -1;
        ArmorCandidate bestCand = null;
        double bestDelta = 0;

        for (int i = 0; i < 4; i++) {
            EquipmentSlot slot = armorSlots[i];
            if (slot == EquipmentSlot.CHEST && ignoreElytra.get()
                && client.player.getEquippedStack(slot).isOf(Items.ELYTRA)) continue;
            for (ArmorCandidate cand : candidatesBySlot[i]) {
                double delta = cand.score - currentScores[i];
                if (delta > bestDelta) {
                    bestDelta = delta;
                    bestSlotIdx = i;
                    bestCand = cand;
                }
            }
        }

        if (bestCand == null || bestDelta <= 0) return;

        if (cancelMovementOnEquip.get()) suppressMovement(client);

        // Equip via manual pick-and-place (works even when a piece is already worn)
        boolean openedSilent = false;
        if (simulateOpen.get() && client.currentScreen == null) {
            client.currentScreen = SilentInventoryScreen.getInstance();
            openedSilent = true;
        }

        try {
            int containerSlot = invToContainer(bestCand.slot);
            int armorContainerSlot = containerSlotForArmor(bestSlotIdx);

        SlotHighlightUtil.markNext(client.player.playerScreenHandler, containerSlot, () -> highlightSlots.get());
        // Pick up the new piece
        client.interactionManager.clickSlot(
            client.player.playerScreenHandler.syncId,
            containerSlot, 0,
            SlotActionType.PICKUP, client.player
        );
        // Place onto the armor slot (swaps if occupied)
        client.interactionManager.clickSlot(
            client.player.playerScreenHandler.syncId,
            armorContainerSlot, 0,
            SlotActionType.PICKUP, client.player
        );
        // If something came back (old armor), put it back in the original slot
        if (!client.player.playerScreenHandler.getCursorStack().isEmpty()) {
            client.interactionManager.clickSlot(
                client.player.playerScreenHandler.syncId,
                containerSlot, 0,
                SlotActionType.PICKUP, client.player
            );
        }
        } finally {
            if (openedSilent) {
                client.currentScreen = null;
            }
        }

        restoreMovement(client);
        hudVisibleTicks = 4;
        scheduleDelay(client);
    }

    private void suppressMovement(MinecraftClient client) {
        if (!cancelMovementOnEquip.get()) return;
        movementCancelled = true;
        var o = client.options;
        o.forwardKey.setPressed(false);
        o.backKey.setPressed(false);
        o.leftKey.setPressed(false);
        o.rightKey.setPressed(false);
        o.jumpKey.setPressed(false);
        o.sneakKey.setPressed(false);
    }

    private void restoreMovement(MinecraftClient client) {
        if (!movementCancelled) return;
        movementCancelled = false;
    }

    private void scheduleDelay(MinecraftClient client) {
        int min = Math.min(delayMin.get(), delayMax.get());
        int max = Math.max(delayMin.get(), delayMax.get());
        timer = (min >= max ? min : rng.nextInt(min, max + 1));
        if (timer < 1) timer = 1;
    }

    private static final EquipmentSlot[] armorSlots =
        {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    @SuppressWarnings("unchecked")
    private List<ArmorCandidate>[] buildCandidates(MinecraftClient client) {
        List<ArmorCandidate>[] result = new List[4];
        for (int i = 0; i < 4; i++) result[i] = new ArrayList<>();

        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (!isArmor(stack)) continue;
            if (!isValidArmor(stack)) continue;
            EquipmentSlot slot = getSlot(stack);
            int idx = slotIndex(slot);
            if (idx < 0) continue;
            double s = score(stack);
            result[idx].add(new ArmorCandidate(i, stack, s));
        }

        for (int i = 0; i < 4; i++) {
            result[i].sort(Comparator.comparingDouble(ArmorCandidate::score).reversed());
        }
        return result;
    }

    private int slotIndex(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> 0;
            case CHEST -> 1;
            case LEGS -> 2;
            case FEET -> 3;
            default -> -1;
        };
    }

    // ─── Conditions ──────────────────────────────────────────────────────

    private boolean conditionsPass(MinecraftClient client) {
        if (requireNoMovement.get() && isMoving(client)) {
            timer = 0;
            return false;
        }
        if (requireInventoryOpen.get() && client.currentScreen == null && !simulateOpen.get()) {
            timer = 0;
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
        if (client.player.getVelocity().horizontalLengthSquared() > 0.001) {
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

    // ─── Scoring ─────────────────────────────────────────────────────────

    private double score(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (!isArmor(stack)) return -1;
        double s = 0;

        // Base protection value (weighted by damage reduction)
        s += baseProtection(stack) * 5.0;

        // Armor toughness (reduces high-damage hits)
        s += baseToughness(stack) * 1.5;

        // Protection enchantment (preferred type gets bonus)
        EnchantPriority prio = priority.get();
        RegistryKey<Enchantment> pref = switch (prio) {
            case Protection -> Enchantments.PROTECTION;
            case BlastProtection -> Enchantments.BLAST_PROTECTION;
            case ProjectileProtection -> Enchantments.PROJECTILE_PROTECTION;
            case FireProtection -> Enchantments.FIRE_PROTECTION;
        };

        // Only the preferred protection type contributes to ench value
        s += enchLevel(stack, pref) * 5.0;

        // Utility enchants
        s += enchLevel(stack, Enchantments.UNBREAKING) * 2.0;
        s += enchLevel(stack, Enchantments.THORNS) * 1.5;
        s += enchLevel(stack, Enchantments.MENDING) * 4.0;

        // Material tier bonus
        s += materialTier(stack) * 3.0;

        // Durability penalty
        int maxDmg = stack.getMaxDamage();
        if (maxDmg > 0) {
            int dmg = stack.getDamage();
            s -= (double) dmg / maxDmg * 10.0;
        }

        return s;
    }

    private static double materialTier(ItemStack stack) {
        Item item = stack.getItem();
        if (item == Items.NETHERITE_HELMET || item == Items.NETHERITE_CHESTPLATE ||
            item == Items.NETHERITE_LEGGINGS || item == Items.NETHERITE_BOOTS) return 5;
        if (item == Items.DIAMOND_HELMET || item == Items.DIAMOND_CHESTPLATE ||
            item == Items.DIAMOND_LEGGINGS || item == Items.DIAMOND_BOOTS) return 4;
        if (item == Items.IRON_HELMET || item == Items.IRON_CHESTPLATE ||
            item == Items.IRON_LEGGINGS || item == Items.IRON_BOOTS) return 3;
        if (item == Items.CHAINMAIL_HELMET || item == Items.CHAINMAIL_CHESTPLATE ||
            item == Items.CHAINMAIL_LEGGINGS || item == Items.CHAINMAIL_BOOTS) return 2;
        if (item == Items.GOLDEN_HELMET || item == Items.GOLDEN_CHESTPLATE ||
            item == Items.GOLDEN_LEGGINGS || item == Items.GOLDEN_BOOTS) return 2;
        if (item == Items.LEATHER_HELMET || item == Items.LEATHER_CHESTPLATE ||
            item == Items.LEATHER_LEGGINGS || item == Items.LEATHER_BOOTS) return 1;
        if (item == Items.TURTLE_HELMET) return 2;
        return 0;
    }

    // ─── Armor helpers ───────────────────────────────────────────────────

    private boolean isValidArmor(ItemStack stack) {
        if (!allowBinding.get() && hasCurse(stack, Enchantments.BINDING_CURSE)) return false;
        if (!allowVanishing.get() && hasCurse(stack, Enchantments.VANISHING_CURSE)) return false;
        return true;
    }

    private boolean hasCurse(ItemStack stack, RegistryKey<Enchantment> curse) {
        var ench = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (ench == null) return false;
        for (RegistryEntry<Enchantment> entry : ench.getEnchantments()) {
            if (entry.matchesKey(curse)) return true;
        }
        return false;
    }

    private boolean isArmor(ItemStack stack) {
        if (stack.isEmpty()) return false;
        EquipmentSlot slot = getSlot(stack);
        return slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST ||
               slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
    }

    private EquipmentSlot getSlot(ItemStack stack) {
        var equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        return equippable != null ? equippable.slot() : EquipmentSlot.MAINHAND;
    }

    // ─── Slot math ───────────────────────────────────────────────────────

    private int invToContainer(int invSlot) {
        if (invSlot < 9) return 36 + invSlot;
        return invSlot;
    }

    private int containerSlotForArmor(int armorIdx) {
        // PlayerScreenHandler armor slots: 5=head, 6=chest, 7=legs, 8=feet
        return switch (armorIdx) {
            case 0 -> 5; // HEAD
            case 1 -> 6; // CHEST
            case 2 -> 7; // LEGS
            case 3 -> 8; // FEET
            default -> -1;
        };
    }

    // ─── Enchantment ─────────────────────────────────────────────────────

    private int enchLevel(ItemStack stack, RegistryKey<?> enchantment) {
        var ench = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (ench == null) return 0;
        for (RegistryEntry<Enchantment> entry : ench.getEnchantments()) {
            if (entry.matchesKey((RegistryKey<Enchantment>) enchantment)) {
                return ench.getLevel(entry);
            }
        }
        return 0;
    }

    // ─── Base armor values ───────────────────────────────────────────────

    private static int baseProtection(ItemStack stack) {
        Item item = stack.getItem();
        if (item == Items.NETHERITE_HELMET || item == Items.DIAMOND_HELMET) return 3;
        if (item == Items.NETHERITE_CHESTPLATE || item == Items.DIAMOND_CHESTPLATE) return 8;
        if (item == Items.NETHERITE_LEGGINGS || item == Items.DIAMOND_LEGGINGS) return 6;
        if (item == Items.NETHERITE_BOOTS || item == Items.DIAMOND_BOOTS) return 3;
        if (item == Items.IRON_HELMET) return 2;
        if (item == Items.IRON_CHESTPLATE) return 6;
        if (item == Items.IRON_LEGGINGS) return 5;
        if (item == Items.IRON_BOOTS) return 2;
        if (item == Items.CHAINMAIL_HELMET) return 2;
        if (item == Items.CHAINMAIL_CHESTPLATE) return 5;
        if (item == Items.CHAINMAIL_LEGGINGS) return 4;
        if (item == Items.CHAINMAIL_BOOTS) return 1;
        if (item == Items.GOLDEN_HELMET) return 2;
        if (item == Items.GOLDEN_CHESTPLATE) return 5;
        if (item == Items.GOLDEN_LEGGINGS) return 3;
        if (item == Items.GOLDEN_BOOTS) return 1;
        if (item == Items.LEATHER_HELMET) return 1;
        if (item == Items.LEATHER_CHESTPLATE) return 3;
        if (item == Items.LEATHER_LEGGINGS) return 2;
        if (item == Items.LEATHER_BOOTS) return 1;
        if (item == Items.TURTLE_HELMET) return 2;
        return 0;
    }

    private static float baseToughness(ItemStack stack) {
        Item item = stack.getItem();
        if (item == Items.NETHERITE_HELMET || item == Items.NETHERITE_CHESTPLATE ||
            item == Items.NETHERITE_LEGGINGS || item == Items.NETHERITE_BOOTS) return 3;
        if (item == Items.DIAMOND_HELMET || item == Items.DIAMOND_CHESTPLATE ||
            item == Items.DIAMOND_LEGGINGS || item == Items.DIAMOND_BOOTS) return 2;
        return 0;
    }
}
