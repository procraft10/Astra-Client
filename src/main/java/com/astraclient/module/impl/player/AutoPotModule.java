package com.astraclient.module.impl.player;

import com.astraclient.gui.SilentInventoryScreen;
import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.ModeSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.util.GhostSwap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.*;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;

import java.util.*;

public final class AutoPotModule extends Module {
    private final BoolSetting drinkable = setting(new BoolSetting("Drinks", true, "Use drinkable potions"));
    private final BoolSetting splashThrowables = setting(new BoolSetting("Splash / Throwables", true, "Use splash & lingering potions"));
    private final BoolSetting simulateOpen = setting(new BoolSetting("Simulate Inventory Open", true, "Silently open inventory for quick-use operations"));
    private final BoolSetting requireNoMovement = setting(new BoolSetting("Require No Movement", true, "Only use potion from inventory when not pressing movement keys"));
    private final BoolSetting cancelMovement = setting(new BoolSetting("Cancel Movement", true, "Suppress movement packets during inventory operations"));
    private final IntSetting duplicateTolerance = setting(new IntSetting("Duplicate Tolerance (ticks)", 160, 0, 600, 20,
        "Remaining duration (ticks) below which a duplicate effect is considered expired"));
    private final ModeSetting rotation = setting(new ModeSetting("Rotation", "Look Down",
        new String[]{"Look Up", "Look Down"}, "Rotation direction when using potions"));
    private final NumberSetting healthThreshold = setting(new NumberSetting("Health Threshold", 30.0, 1.0, 100.0, 1.0,
        "Health percent to trigger Instant Health potions"));
    private final BoolSetting toggleSpeed = setting(new BoolSetting("Speed", true, ""));
    private final BoolSetting toggleStrength = setting(new BoolSetting("Strength", true, ""));
    private final BoolSetting toggleJumpBoost = setting(new BoolSetting("Jump Boost", true, ""));
    private final BoolSetting toggleRegeneration = setting(new BoolSetting("Regeneration", true, ""));
    private final BoolSetting toggleFireResistance = setting(new BoolSetting("Fire Resistance", true, ""));
    private final BoolSetting toggleWaterBreathing = setting(new BoolSetting("Water Breathing", true, ""));
    private final BoolSetting toggleInvisibility = setting(new BoolSetting("Invisibility", true, ""));
    private final BoolSetting toggleNightVision = setting(new BoolSetting("Night Vision", true, ""));
    private final BoolSetting toggleHaste = setting(new BoolSetting("Haste", true, ""));
    private final BoolSetting toggleResistance = setting(new BoolSetting("Resistance", true, ""));
    private final BoolSetting toggleInstantHealth = setting(new BoolSetting("Instant Health", true, "Uses health threshold"));
    private final BoolSetting toggleTurtleMaster = setting(new BoolSetting("Turtle Master", true, ""));
    private final NumberSetting turtleMasterHealth = setting(new NumberSetting("Turtle Master Health Threshold", 30.0, 1.0, 100.0, 1.0,
        "Health percent to trigger Turtle Master potion"));

    private static AutoPotModule instance;
    private int drinkingTimer;
    private int cooldownTimer;
    private float savedYaw;
    private float savedPitch;
    private int rotationHoldTicks;
    private boolean rotationApplied;
    private int swapBackTimer;
    private boolean movementCancelled;
    private int prevSelectedSlot = -1;
    private PendingSwap pendingSwap;

    private record PendingSwap(int sourceSlot, int hotbarSlot) {}
    private record PotionResult(int slot, boolean isSplash) {}

    private static final int DRINK_TICKS = 32;
    private static final int COOLDOWN_TICKS = 3;

    public AutoPotModule() {
        super("AutoPot", "Automatically consumes beneficial potions.", Category.PLAYER);
        instance = this;
    }
    public static AutoPotModule getInstance() { return instance; }

    @Override
    public void onEnable(MinecraftClient client) { reset(); }

    @Override
    public void onDisable(MinecraftClient client) {
        cleanupRotation(client);
        if (client.player != null) client.options.useKey.setPressed(false);
        reset();
    }

    private void reset() {
        drinkingTimer = 0; cooldownTimer = 0; rotationHoldTicks = 0;
        rotationApplied = false; swapBackTimer = 0; pendingSwap = null;
        movementCancelled = false; prevSelectedSlot = -1;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null || client.interactionManager == null) return;

        if (swapBackTimer > 0) {
            swapBackTimer--;
            if (swapBackTimer == 0 && pendingSwap != null) {
                restoreSwap(client);
                restoreMovement(client);
                pendingSwap = null;
            }
        }

        if (drinkingTimer > 0) {
            client.options.useKey.setPressed(true);
            drinkingTimer--;
            if (drinkingTimer == 0) {
                client.options.useKey.setPressed(false);
                restoreSelectedSlot(client);
                cooldownTimer = COOLDOWN_TICKS;
            }
            return;
        }

        if (cooldownTimer > 0) {
            cooldownTimer--;
            return;
        }

        if (rotationHoldTicks > 0) {
            rotationHoldTicks--;
            if (rotationHoldTicks == 0 && rotationApplied) restoreRotation(client);
            return;
        }

        if (!simulateOpen.get()) return;
        if (client.player.isUsingItem()) return;
        if (client.currentScreen != null) return;
        if (requireNoMovement.get() && GhostSwap.isMovementPressed()) return;

        PotionResult result = findBestPotion(client);
        if (result == null) return;

        applyRot(client);
        usePotion(client, result);
    }

    // ── Potion effect detection ──

    private Set<RegistryEntry<StatusEffect>> getEffects(ItemStack stack) {
        Set<RegistryEntry<StatusEffect>> s = new HashSet<>();
        PotionContentsComponent c = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (c != null) {
            for (StatusEffectInstance e : c.getEffects()) s.add(e.getEffectType());
        }
        return s;
    }

    private boolean isSplash(ItemStack stack) { return stack.getItem() instanceof SplashPotionItem; }
    private boolean isDrink(ItemStack stack) { return stack.getItem() instanceof PotionItem && !(stack.getItem() instanceof SplashPotionItem) && !(stack.getItem() instanceof LingeringPotionItem); }

    private boolean shouldUse(MinecraftClient client, ItemStack stack, boolean splash) {
        Set<RegistryEntry<StatusEffect>> effects = getEffects(stack);
        if (effects.isEmpty()) return false;
        if (isDrink(stack) && !drinkable.get()) return false;
        if (splash && !splashThrowables.get()) return false;
        double hp = (client.player.getHealth() / client.player.getMaxHealth()) * 100.0;
        for (RegistryEntry<StatusEffect> e : effects) {
            if (!wantEffect(client, e, hp)) return false;
        }
        return true;
    }

    private boolean wantEffect(MinecraftClient client, RegistryEntry<StatusEffect> e, double hp) {
        if (hasFreshEffect(client, e)) return false;
        if (e == StatusEffects.SPEED && toggleSpeed.get()) return true;
        if (e == StatusEffects.STRENGTH && toggleStrength.get()) return true;
        if (e == StatusEffects.JUMP_BOOST && toggleJumpBoost.get()) return true;
        if (e == StatusEffects.REGENERATION && toggleRegeneration.get()) return true;
        if (e == StatusEffects.FIRE_RESISTANCE && toggleFireResistance.get()) return true;
        if (e == StatusEffects.WATER_BREATHING && toggleWaterBreathing.get()) return true;
        if (e == StatusEffects.INVISIBILITY && toggleInvisibility.get()) return true;
        if (e == StatusEffects.NIGHT_VISION && toggleNightVision.get()) return true;
        if (e == StatusEffects.HASTE && toggleHaste.get()) return true;
        if (e == StatusEffects.RESISTANCE && toggleResistance.get()) return true;
        if (e == StatusEffects.INSTANT_HEALTH && toggleInstantHealth.get()) return hp <= healthThreshold.get();
        if (e == StatusEffects.SLOWNESS && toggleTurtleMaster.get()) return hp <= turtleMasterHealth.get();
        return false;
    }

    private boolean hasFreshEffect(MinecraftClient client, RegistryEntry<StatusEffect> e) {
        StatusEffectInstance instance = client.player.getStatusEffect(e);
        if (instance == null) return false;
        return instance.getDuration() > duplicateTolerance.get();
    }

    // ── Potion finding ──

    private PotionResult findBestPotion(MinecraftClient client) {
        int sel = client.player.getInventory().getSelectedSlot();
        PotionResult best = null;
        int bestAmp = -1;
        for (int i = 0; i < 36; i++) {
            if (i == sel) continue;
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            boolean splash = isSplash(stack);
            if (!splash && !isDrink(stack)) continue;
            if (!shouldUse(client, stack, splash)) continue;
            int amp = getMaxAmplifier(stack);
            if (amp > bestAmp) {
                best = new PotionResult(i, splash);
                bestAmp = amp;
            }
        }
        return best;
    }

    private int getMaxAmplifier(ItemStack stack) {
        PotionContentsComponent c = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (c == null) return 0;
        int max = 0;
        for (StatusEffectInstance e : c.getEffects()) {
            if (e.getAmplifier() > max) max = e.getAmplifier();
        }
        return max;
    }

    // ── Rotation ──

    private void applyRot(MinecraftClient client) {
        savedYaw = client.player.getYaw();
        savedPitch = client.player.getPitch();
        float p = "Look Down".equals(rotation.get()) ? 90.0f : -90.0f;
        client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(
            client.player.getYaw(), p, client.player.isOnGround(), client.player.horizontalCollision));
        rotationApplied = true;
        rotationHoldTicks = 3;
    }

    private void restoreRotation(MinecraftClient client) {
        if (client.player == null || client.player.networkHandler == null) return;
        client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(
            savedYaw, savedPitch, client.player.isOnGround(), client.player.horizontalCollision));
        rotationApplied = false;
    }

    private void cleanupRotation(MinecraftClient client) {
        if (rotationApplied && client.player != null) restoreRotation(client);
    }

    // ── Usage ──

    private void usePotion(MinecraftClient client, PotionResult r) {
        int slot = r.slot();
        if (slot < 9) {
            Runnable restore = GhostSwap.silentSelect(slot);
            if (r.isSplash()) {
                client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
                client.player.swingHand(Hand.MAIN_HAND);
            } else {
                client.options.useKey.setPressed(true);
                drinkingTimer = DRINK_TICKS;
            }
            if (restore != null) restore.run();
        } else {
            if (requireNoMovement.get() && GhostSwap.isMovementPressed()) return;
            if (cancelMovement.get()) suppressMovement(client);

            if (prevSelectedSlot == -1) {
                prevSelectedSlot = client.player.getInventory().getSelectedSlot();
            }

            int targetSlot = findEmptyHotbarSlot(client);
            if (targetSlot == -1) targetSlot = prevSelectedSlot;

            int syncId = client.player.playerScreenHandler.syncId;
            var handler = client.player.currentScreenHandler;
            if (!handler.getCursorStack().isEmpty()) {
                client.interactionManager.clickSlot(syncId, -999, 0, SlotActionType.PICKUP, client.player);
            }
            client.currentScreen = SilentInventoryScreen.getInstance();
            int contSlot = containerSlot(slot);
            client.interactionManager.clickSlot(syncId, contSlot, 0, SlotActionType.PICKUP, client.player);
            client.interactionManager.clickSlot(syncId, 36 + targetSlot, 0, SlotActionType.PICKUP, client.player);
            client.interactionManager.clickSlot(syncId, contSlot, 0, SlotActionType.PICKUP, client.player);
            if (!handler.getCursorStack().isEmpty()) {
                client.interactionManager.clickSlot(syncId, -999, 0, SlotActionType.PICKUP, client.player);
            }
            client.currentScreen = null;

            pendingSwap = new PendingSwap(slot, targetSlot);

            // Ghost-switch to target slot
            client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(targetSlot));

            if (r.isSplash()) {
                client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
                client.player.swingHand(Hand.MAIN_HAND);
                swapBackTimer = 3;
            } else {
                client.options.useKey.setPressed(true);
                drinkingTimer = DRINK_TICKS;
                swapBackTimer = DRINK_TICKS + 2;
            }
        }
        cooldownTimer = COOLDOWN_TICKS;
    }

    private int findEmptyHotbarSlot(MinecraftClient client) {
        for (int i = 0; i < 9; i++) {
            if (client.player.getInventory().getStack(i).isEmpty()) return i;
        }
        return -1;
    }

    private void suppressMovement(MinecraftClient client) {
        if (!cancelMovement.get()) return;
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

    private void restoreSelectedSlot(MinecraftClient client) {
        if (prevSelectedSlot == -1) return;
        client.player.getInventory().setSelectedSlot(prevSelectedSlot);
        client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(prevSelectedSlot));
        prevSelectedSlot = -1;
    }

    private void restoreSwap(MinecraftClient client) {
        if (pendingSwap == null) return;
        int syncId = client.player.playerScreenHandler.syncId;
        int hotbarContainer = 36 + pendingSwap.hotbarSlot;
        int sourceContainer = containerSlot(pendingSwap.sourceSlot);
        if (client.currentScreen == null) client.currentScreen = SilentInventoryScreen.getInstance();
        client.interactionManager.clickSlot(syncId, hotbarContainer, 0, SlotActionType.PICKUP, client.player);
        client.interactionManager.clickSlot(syncId, sourceContainer, 0, SlotActionType.PICKUP, client.player);
        client.interactionManager.clickSlot(syncId, hotbarContainer, 0, SlotActionType.PICKUP, client.player);
        client.currentScreen = null;
        restoreSelectedSlot(client);
    }

    private static int containerSlot(int inv) {
        if (inv < 9) return 36 + inv;
        return inv;
    }
}