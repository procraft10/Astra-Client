package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.util.GhostSwap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.MaceItem;
import net.minecraft.item.TridentItem;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.registry.tag.ItemTags;

public final class AttributeSwapModule extends Module {
    public enum Mode { Simple, Smart }

    private final EnumSetting<Mode> mode = setting(new EnumSetting<>("Mode", Mode.Simple, Mode.class, "Weapon swap mode between simple and smart"));
    private final IntSetting targetSlot = setting(new IntSetting("Target slot", 1, 1, 9, "Hotbar slot to swap to when attacking"));
    private final BoolSetting swapOnMiss = setting(new BoolSetting("Swap on miss", true, "Swaps weapon even when the attack misses"));
    private final BoolSetting swapBack = setting(new BoolSetting("Swap back", true, "Swaps back to previous slot after attacking"));
    private final IntSetting swapBackDelay = setting(new IntSetting("Swap back delay", 5, 0, 20, "Ticks to wait before swapping back"));
    private final BoolSetting smartShieldBreak = setting(new BoolSetting("Smart shield break", true, "Prioritizes axes against blocking players"));
    private final BoolSetting swordSwapping = setting(new BoolSetting("Sword swapping", true, "Includes swords in smart swap scoring"));
    private final BoolSetting maceSwapping = setting(new BoolSetting("Mace swapping", true, "Includes maces in smart swap scoring"));
    private final BoolSetting spearSwapping = setting(new BoolSetting("Spear swapping", true, "Includes tridents in smart swap scoring"));
    private final BoolSetting otherSwapping = setting(new BoolSetting("Other swapping", true, "Includes other weapons in smart swap scoring"));
    private final BoolSetting enchantSharpness = setting(new BoolSetting("Sharpness", true, "Factors in Sharpness enchantment for scoring"));
    private final BoolSetting enchantSmite = setting(new BoolSetting("Smite", true, "Factors in Smite enchantment for scoring"));
    private final BoolSetting enchantBane = setting(new BoolSetting("Bane of arthropods", true, "Factors in Bane of Arthropods for scoring"));
    private final BoolSetting enchantSweepingEdge = setting(new BoolSetting("Sweeping edge", true, "Factors in Sweeping Edge enchantment for scoring"));
    private final BoolSetting enchantDensity = setting(new BoolSetting("Density", true, "Factors in Density enchantment for scoring"));
    private final BoolSetting enchantBreach = setting(new BoolSetting("Breach", true, "Factors in Breach enchantment for scoring"));
    private final BoolSetting enchantWindBurst = setting(new BoolSetting("Wind burst", true, "Factors in Wind Burst enchantment for scoring"));
    private final BoolSetting regularMace = setting(new BoolSetting("Regular mace", true, "Adds base score for non-enchanted maces"));
    private final BoolSetting enchantImpaling = setting(new BoolSetting("Impaling", true, "Factors in Impaling enchantment for scoring"));

    private int backTimer;
    private boolean awaitingBack;
    private int prevSlot = -1;
    private Runnable swapRestore;

    private static AttributeSwapModule instance;

    public AttributeSwapModule() {
        super("AttributeSwap", "Swaps to a target weapon when you attack.", Category.COMBAT);
        instance = this;
    }

    public static AttributeSwapModule getInstance() {
        return instance;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;

        if (awaitingBack && mode.get() == Mode.Simple) {
            if (backTimer <= 0) {
                awaitingBack = false;
                if (prevSlot >= 0) {
                    if (swapRestore != null) {
                        swapRestore.run();
                        swapRestore = null;
                    } else if (prevSlot != client.player.getInventory().getSelectedSlot()) {
                        client.player.getInventory().setSelectedSlot(prevSlot);
                    }
                    prevSlot = -1;
                }
            } else {
                backTimer--;
            }
        }
    }

    public void onAttack(Entity target) {
        if (target == null && !swapOnMiss.get()) return;
        if (mode.get() == Mode.Simple) {
            performSimpleSwap();
        } else {
            performSmartSwap(target);
        }
    }

    private void performSimpleSwap() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        int slot = targetSlot.get() - 1;
        if (slot < 0 || slot > 8) return;
        if (client.player.getInventory().getSelectedSlot() == slot) return;

        if (swapBack.get()) {
            awaitingBack = true;
            backTimer = swapBackDelay.get();
            prevSlot = client.player.getInventory().getSelectedSlot();
        }
        if (swapRestore != null) { swapRestore.run(); swapRestore = null; }
        swapRestore = GhostSwap.silentSelect(slot);
        if (swapRestore == null) {
            client.player.getInventory().setSelectedSlot(slot);
        }
    }

    private void performSmartSwap(Entity target) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        double bestScore = -1;
        int bestSlot = -1;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;

            double score = scoreItem(stack, target);
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }

        int currentSlot = client.player.getInventory().getSelectedSlot();
        ItemStack current = client.player.getInventory().getStack(currentSlot);
        double currentScore = scoreItem(current, target);

        if (bestSlot >= 0 && bestSlot != currentSlot && bestScore > currentScore) {
            if (swapRestore != null) { swapRestore.run(); swapRestore = null; }
            swapRestore = GhostSwap.silentSelect(bestSlot);
            if (swapRestore == null) {
                client.player.getInventory().setSelectedSlot(bestSlot);
            }
        }
    }

    private double scoreItem(ItemStack stack, Entity target) {
        double score = 0;

        boolean isSword = stack.isIn(ItemTags.SWORDS);
        boolean isAxe = stack.isIn(ItemTags.AXES);
        boolean isMace = stack.getItem() instanceof MaceItem;
        boolean isSpear = stack.getItem() instanceof TridentItem;

        if (isSword && swordSwapping.get()) {
            score += scoreSword(stack, target);
        }
        if (isAxe && smartShieldBreak.get() && target instanceof PlayerEntity p && p.isBlocking()) {
            score = Math.max(score, 1.0) * 1.5;
        }
        if (isMace && maceSwapping.get()) {
            score += scoreMace(stack, target);
        }
        if (isSpear && spearSwapping.get()) {
            score += scoreSpear();
        }
        if (otherSwapping.get()) {
            score += enchLevel(stack, Enchantments.IMPALING) * 5;
        }

        return score;
    }

    private double scoreSword(ItemStack stack, Entity target) {
        double s = 0;
        boolean isUndead = target != null && target.getType().isIn(EntityTypeTags.UNDEAD);
        boolean isArthropod = target != null && target.getType().isIn(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS);

        if (enchantSharpness.get()) s += enchLevel(stack, Enchantments.SHARPNESS) * 10;
        if (enchantSmite.get() && isUndead) s += enchLevel(stack, Enchantments.SMITE) * 12;
        if (enchantBane.get() && isArthropod) s += enchLevel(stack, Enchantments.BANE_OF_ARTHROPODS) * 10;
        if (enchantSweepingEdge.get()) s += enchLevel(stack, Enchantments.SWEEPING_EDGE) * 5;

        return s;
    }

    private double scoreMace(ItemStack stack, Entity target) {
        double s = 0;
        double fallDist = target instanceof LivingEntity lt ? lt.fallDistance : 0;

        if (enchantDensity.get()) {
            int level = enchLevel(stack, Enchantments.DENSITY);
            s += level * 50 + level * fallDist * 2;
        }
        if (enchantBreach.get()) {
            int level = enchLevel(stack, Enchantments.BREACH);
            s += level * fallDist * 0.3;
        }
        if (enchantWindBurst.get()) {
            s += enchLevel(stack, Enchantments.WIND_BURST) * 20;
        }
        if (regularMace.get()) s += 40;

        return s;
    }

    private double scoreSpear() {
        return 10;
    }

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
}
