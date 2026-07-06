package com.astraclient.module.impl.player;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.util.GhostSwap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.MaceItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ShearsItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.BlockPos;

public final class AutoToolModule extends Module {
    public enum EnchantPreference { None, Fortune, SilkTouch }
    public enum WeaponMode { Off, Sword, Axe, Mace }
    public enum ListMode { Whitelist, Blacklist }

    private final EnumSetting<EnchantPreference> prefer = setting(new EnumSetting<>("Prefer", EnchantPreference.Fortune, EnchantPreference.class, "Preferred enchantment for tool selection"));
    private final BoolSetting silkTouchEnderChest = setting(new BoolSetting("Silk touch ender chest", true, "Require Silk Touch for ender chests"));
    private final BoolSetting fortuneOresCrops = setting(new BoolSetting("Fortune for ores and crops", false, "Require Fortune for ores and crops"));
    private final BoolSetting antiBreak = setting(new BoolSetting("Anti break", false, "Stop using tools before they break"));
    private final IntSetting breakPercentage = setting(new IntSetting("Anti break percentage", 10, 1, 100, "Durability threshold for anti-break"));
    private final BoolSetting switchBack = setting(new BoolSetting("Switch back", false, "Return to previous slot after mining"));
    private final IntSetting swapDelay = setting(new IntSetting("Swap delay", 2, 1, 30, "Delay before switching to a new tool"));
    private final IntSetting swapBackDelay = setting(new IntSetting("Swap back delay", 3, 1, 30, "Delay before switching back to previous slot"));
    private final EnumSetting<WeaponMode> weaponMode = setting(new EnumSetting<>("Weapon mode", WeaponMode.Off, WeaponMode.class, "Auto-switch to weapon when attacking"));
    private final BoolSetting mace = setting(new BoolSetting("Mace Swap", false, "Pre-emptively swap to mace when falling"));

    private int prevSlot = -1;
    private boolean wasAttacking;
    private int delayTicks;
    private int pendingSwapSlot = -1;
    private int swapBackTicks;
    private Runnable swapRestore;

    private static AutoToolModule instance;

    public AutoToolModule() {
        super("AutoTool", "Automatically switches to the most effective tool.", Category.PLAYER);
        instance = this;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;

        boolean attacking = client.options.attackKey.isPressed();

        if (switchBack.get() && !attacking && wasAttacking && prevSlot != -1) {
            if (swapBackTicks == 0) {
                swapBackTicks = swapBackDelay.get();
            }
        }

        if (swapBackTicks > 0) {
            swapBackTicks--;
            if (swapBackTicks == 0 && prevSlot != -1) {
                if (swapRestore != null) {
                    swapRestore.run();
                    swapRestore = null;
                } else if (prevSlot != client.player.getInventory().getSelectedSlot()) {
                    client.player.getInventory().setSelectedSlot(prevSlot);
                }
                prevSlot = -1;
            }
        }

        if (delayTicks > 0) {
            delayTicks--;
            if (delayTicks == 0 && pendingSwapSlot >= 0) {
                swapRestore = GhostSwap.silentSelect(pendingSwapSlot);
                if (swapRestore == null) {
                    client.player.getInventory().setSelectedSlot(pendingSwapSlot);
                }
                pendingSwapSlot = -1;
            }
        }

        // Pre-emptive mace swap when falling toward a player
        if (mace.get() && weaponMode.get() == WeaponMode.Mace && client.player.fallDistance > 3.0f && client.player.getVelocity().y < 0) {
            Entity target = client.targetedEntity;
            if (target instanceof PlayerEntity && target.isAlive() && target != client.player) {
                int maceSlot = findBestWeaponSlot(client);
                if (maceSlot >= 0 && maceSlot != client.player.getInventory().getSelectedSlot()) {
                    if (switchBack.get()) prevSlot = client.player.getInventory().getSelectedSlot();
                    if (swapRestore != null) { swapRestore.run(); swapRestore = null; }
                    swapRestore = GhostSwap.silentSelect(maceSlot);
                    if (swapRestore == null) {
                        client.player.getInventory().setSelectedSlot(maceSlot);
                    }
                    pendingSwapSlot = -1;
                    delayTicks = 0;
                }
            }
        }

        wasAttacking = attacking;
    }

    public void onAttackBlock(BlockPos pos, BlockState state, MinecraftClient client) {
        if (client.player == null || client.player.isCreative()) return;
        if (!enabled()) return;

        if (shouldStopUsing(client.player.getMainHandStack()) && isTool(client.player.getMainHandStack())) {
            if (client.options.attackKey.isPressed()) {
                client.options.attackKey.setPressed(false);
            }
            return;
        }

        ItemStack current = client.player.getMainHandStack();
        double bestScore = -1;
        int bestSlot = -1;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            double score = getScore(stack, state, silkTouchEnderChest.get(), fortuneOresCrops.get(), prefer.get());
            if (score < 0) continue;
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }

        double currentScore = getScore(current, state, silkTouchEnderChest.get(), fortuneOresCrops.get(), prefer.get());
        if (bestSlot != -1 && (bestScore > currentScore || shouldStopUsing(current) || !isTool(current))) {
            if (switchBack.get()) prevSlot = client.player.getInventory().getSelectedSlot();
            delayTicks = swapDelay.get();
            pendingSwapSlot = bestSlot;
        }
    }

    public void onAttackEntity(MinecraftClient client) {
        if (client.player == null) return;
        if (!enabled()) return;
        WeaponMode mode = weaponMode.get();
        if (mode == WeaponMode.Off) return;

        boolean canSmash = client.player.fallDistance > 3.0f && client.player.getVelocity().y < 0;

        // Aggressive mace mode: instant swap, no delay
        if (mace.get() && (mode == WeaponMode.Mace || canSmash)) {
            int maceSlot = findBestWeaponSlot(client);
            if (maceSlot >= 0) {
                int currentSlot = client.player.getInventory().getSelectedSlot();
                if (maceSlot != currentSlot) {
                    if (switchBack.get()) prevSlot = currentSlot;
                    if (swapRestore != null) { swapRestore.run(); swapRestore = null; }
                    swapRestore = GhostSwap.silentSelect(maceSlot);
                    if (swapRestore == null) {
                        client.player.getInventory().setSelectedSlot(maceSlot);
                    }
                    pendingSwapSlot = -1;
                    delayTicks = 0;
                }
            }
            return;
        }

        int bestSlot = -1;
        double bestScore = -1;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            WeaponMode itemType = getWeaponType(stack);
            if (itemType == null) continue;

            if (canSmash && itemType == WeaponMode.Mace) {
                double score = 1000 + getWeaponScore(stack);
                if (score > bestScore) { bestScore = score; bestSlot = i; }
            } else if (itemType == mode) {
                double score = 1000 + getWeaponScore(stack);
                if (score > bestScore) { bestScore = score; bestSlot = i; }
            }
        }

        if (bestSlot == -1 || bestSlot == client.player.getInventory().getSelectedSlot()) return;

        int currentSlot = client.player.getInventory().getSelectedSlot();
        ItemStack currentStack = client.player.getInventory().getStack(currentSlot);
        WeaponMode currentType = getWeaponType(currentStack);
        if (canSmash && currentType == WeaponMode.Mace) return;
        if (!canSmash && currentType == mode) return;

        if (switchBack.get()) prevSlot = currentSlot;
        delayTicks = swapDelay.get();
        pendingSwapSlot = bestSlot;
    }

    private int findBestWeaponSlot(MinecraftClient client) {
        int bestSlot = -1;
        double bestScore = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            WeaponMode itemType = getWeaponType(stack);
            if (itemType == null) continue;
            if (itemType != WeaponMode.Mace) continue;
            double score = getWeaponScore(stack);
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    private static WeaponMode getWeaponType(ItemStack stack) {
        if (stack.isIn(ItemTags.SWORDS)) return WeaponMode.Sword;
        if (stack.isIn(ItemTags.AXES)) return WeaponMode.Axe;
        if (stack.getItem() instanceof MaceItem) return WeaponMode.Mace;
        return null;
    }

    private static double getWeaponScore(ItemStack stack) {
        double score = 0;
        score += getEnchantLevel(stack, Enchantments.SHARPNESS) * 5;
        score += getEnchantLevel(stack, Enchantments.SMITE) * 4;
        score += getEnchantLevel(stack, Enchantments.BANE_OF_ARTHROPODS) * 3;
        score += getEnchantLevel(stack, Enchantments.FIRE_ASPECT) * 2;
        score += getEnchantLevel(stack, Enchantments.DENSITY) * 5;
        score += getEnchantLevel(stack, Enchantments.BREACH) * 4;
        score += getEnchantLevel(stack, Enchantments.WIND_BURST) * 3;
        return score;
    }

    private boolean shouldStopUsing(ItemStack stack) {
        return antiBreak.get() && (stack.getMaxDamage() - stack.getDamage()) < (stack.getMaxDamage() * breakPercentage.get() / 100);
    }

    public static double getScore(ItemStack stack, BlockState state, boolean silkEnder, boolean fortuneOre, EnchantPreference prefer) {
        if (!isTool(stack)) return -1;
        if (stack.isEmpty()) return -1;

        boolean correct = stack.isSuitableFor(state);
        if (!correct) {
            boolean special = (stack.isIn(ItemTags.SWORDS) && (state.getBlock() instanceof CropBlock)) ||
                    (stack.getItem() instanceof ShearsItem && state.isIn(BlockTags.LEAVES));
            if (!special) return -1;
        }

        if (silkEnder && state.getBlock() == Blocks.ENDER_CHEST && !hasEnchant(stack, Enchantments.SILK_TOUCH)) return -1;
        if (fortuneOre && isFortunable(state.getBlock()) && !hasEnchant(stack, Enchantments.FORTUNE)) return -1;

        double score = stack.getMiningSpeedMultiplier(state) * 1000;
        score += getEnchantLevel(stack, Enchantments.UNBREAKING);
        score += getEnchantLevel(stack, Enchantments.EFFICIENCY);
        score += getEnchantLevel(stack, Enchantments.MENDING);

        if (prefer == EnchantPreference.Fortune) score += getEnchantLevel(stack, Enchantments.FORTUNE);
        if (prefer == EnchantPreference.SilkTouch) score += getEnchantLevel(stack, Enchantments.SILK_TOUCH);

        return score;
    }

    public static boolean isTool(ItemStack stack) {
        return stack.isIn(ItemTags.AXES) || stack.isIn(ItemTags.HOES) || stack.isIn(ItemTags.PICKAXES) ||
                stack.isIn(ItemTags.SHOVELS) || stack.getItem() instanceof ShearsItem;
    }

    private static boolean isFortunable(Block block) {
        if (block == Blocks.ANCIENT_DEBRIS) return false;
        return Registries.BLOCK.getId(block).getPath().contains("ore") || block instanceof CropBlock;
    }

    private static boolean hasEnchant(ItemStack stack, RegistryKey<?> enchantment) {
        var ench = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (ench == null) return false;
        return ench.getEnchantments().stream()
                .anyMatch(entry -> entry.matchesKey((RegistryKey<Enchantment>) enchantment));
    }

    private static int getEnchantLevel(ItemStack stack, RegistryKey<?> enchantment) {
        var ench = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (ench == null) return 0;
        for (RegistryEntry<Enchantment> entry : ench.getEnchantments()) {
            if (entry.matchesKey((RegistryKey<Enchantment>) enchantment)) {
                return ench.getLevel(entry);
            }
        }
        return 0;
    }

    public static AutoToolModule getInstance() {
        return instance;
    }
}
