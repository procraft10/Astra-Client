package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.ModeSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.MaceItem;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import com.astraclient.util.GhostSwap;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

public final class AutoClickerModule extends Module {
    private final ModeSetting clickMode = setting("General", new ModeSetting("Click Mode", "Left",
        new String[]{"Left", "Right", "Both"}, "Which mouse button to autoclick"));
    private final IntSetting minCps = setting("General", new IntSetting("Min CPS", 10, 1, 50, "Minimum clicks per second"));
    private final IntSetting maxCps = setting("General", new IntSetting("Max CPS", 14, 1, 50, "Maximum clicks per second"));
    private final BoolSetting triggerbot = setting("General", new BoolSetting("Triggerbot", false, "Attacks only when crosshair targets an entity"));
    private final IntSetting triggerbotReactionMin = setting("General", new IntSetting("Reaction Min", 50, 0, 500, 10, "Minimum simulated reaction delay in milliseconds"));
    private final IntSetting triggerbotReactionMax = setting("General", new IntSetting("Reaction Max", 150, 0, 500, 10, "Maximum simulated reaction delay in milliseconds"));
    private final BoolSetting weaponCooldown = setting("General", new BoolSetting("Weapon Cooldown", true, "Respects attack cooldown before swinging"));
    private final BoolSetting multitask = setting("General", new BoolSetting("Multitask", false, "Allows attacking while using items"));
    private final BoolSetting ignoreOpenInventory = setting("General", new BoolSetting("Ignore Open Inventory", true, "Prevents clicking while inventory is open"));
    private final NumberSetting triggerbotRange = setting("Range", new NumberSetting("Range", 3.0, 1.0, 6.0, 0.1, "Maximum distance for triggerbot targeting"));
    private final ModeSetting weaponFilter = setting("Weapon", new ModeSetting("Weapon Filter", "Both",
        new String[]{"Both", "Weapon Only", "Fist Only"}, "Restricts autoclick to specific weapon types"));
    private final BoolSetting breakerAura = setting("Breaker", new BoolSetting("BreakerAura", false, "Switches to axe when target raises a shield"));
    private final BoolSetting axeCooldown = setting("Breaker", new BoolSetting("Axe Cooldown Wait", true, "Waits for axe attack cooldown before swinging"));
    private final BoolSetting ignoreOnMace = setting("Breaker", new BoolSetting("Ignore on Mace", false, "Disables autoclick while holding a mace"));

    // ─── Triggers ─────────────────────────────────────────────────────────
    private final BoolSetting triggerOnHit = setting("Triggers", new BoolSetting("Trigger on Hit", false, "Auto-activates clicking after you manually land a hit"));
    private final BoolSetting disableOnDeath = setting("Triggers", new BoolSetting("Disable on Death", false, "Automatically disables AutoClicker when you die"));

    private long nextAttackTime;
    private final Random rng = new Random();

    private boolean breakerActive;
    private int breakerPrevSlot;
    private int breakerTicks;
    private Runnable breakerRestore;
    private long triggerbotTargetSeen;
    private long triggerbotDelay;
    private Entity lastTarget;
    private long lastTargetLostTime;
    private float pendingJitter;
    private boolean clickToggle;
    private boolean triggerArmed;
    private float lastAttackCooldown;

    private static AutoClickerModule instance;

    public AutoClickerModule() {
        super("AutoClicker", "Automatically clicks at a configurable CPS rate.", Category.COMBAT);
        instance = this;
    }

    public static AutoClickerModule getInstance() { return instance; }
    public Entity getLastTarget() { return lastTarget; }

    @Override
    public void onEnable(MinecraftClient client) {
        nextAttackTime = 0;
        recalculateDelay();
        breakerActive = false;
        triggerbotTargetSeen = 0;
        triggerbotDelay = 0;
        lastTarget = null;
        lastTargetLostTime = 0;
        pendingJitter = 0f;
        clickToggle = true;
        triggerArmed = false;
        lastAttackCooldown = 1.0f;
    }

    @Override
    public void onDisable(MinecraftClient client) {
        if (breakerActive) {
            breakerActive = false;
            if (client.player != null) {
                if (breakerRestore != null) {
                    breakerRestore.run();
                    breakerRestore = null;
                } else {
                    client.player.getInventory().setSelectedSlot(breakerPrevSlot);
                    client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(breakerPrevSlot));
                }
            }
        }
        triggerArmed = false;
        lastAttackCooldown = 1.0f;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.interactionManager == null) return;

        if (disableOnDeath.get() && (client.player.isDead() || client.player.getHealth() <= 0)) {
            toggle();
            return;
        }

        if (triggerOnHit.get()) {
            float currentCooldown = client.player.getAttackCooldownProgress(0.5f);
            if (lastAttackCooldown >= 0.9f && currentCooldown < 0.5f) {
                triggerArmed = true;
            }
            lastAttackCooldown = currentCooldown;
        }

        if (ignoreOpenInventory.get() && client.currentScreen != null) return;

        if (triggerOnHit.get() && !triggerArmed) return;

        long now = System.currentTimeMillis();
        if (now < nextAttackTime) return;

        String mode = clickMode.get();

        if (triggerbot.get()) {
            handleTriggerbot(client, mode);
        } else {
            handleHoldClick(client, mode);
        }

        tickBreaker(client);
    }

    private void handleTriggerbot(MinecraftClient client, String mode) {
        HitResult hit = client.crosshairTarget;
        if (!(hit instanceof EntityHitResult entityHit)) {
            trackTargetLost();
            return;
        }
        if (entityHit.getType() != HitResult.Type.ENTITY) {
            trackTargetLost();
            return;
        }

        Entity target = entityHit.getEntity();
        if (!target.isAlive() || !(target instanceof LivingEntity)) {
            trackTargetLost();
            return;
        }
        if (client.player.distanceTo(target) > triggerbotRange.get()) {
            trackTargetLost();
            return;
        }

        // Self-shield check — attacking while you're blocking flags anticheats
        if (client.player.isUsingItem() && client.player.getActiveItem().isOf(Items.SHIELD)) {
            return;
        }

        if ("Right".equals(mode)) {
            if (rng.nextInt(100) < 12) return;
            rightClick(client);
            return;
        }

        int reactMin = triggerbotReactionMin.get();
        int reactMax = triggerbotReactionMax.get();
        if (reactMax < reactMin) reactMax = reactMin;
        int react = reactMin + (reactMax > reactMin ? rng.nextInt(reactMax - reactMin + 1) : 0);

        // --- Re-acquisition jitter ---
        long now = System.currentTimeMillis();
        boolean reacquiring = lastTarget != target
            || (lastTarget != null && now - lastTargetLostTime < 300);
        lastTarget = target;

        if (triggerbotTargetSeen == 0) {
            triggerbotTargetSeen = now;
            if (react > 0) {
                long baseDelay = rng.nextInt(react / 2 + 1) + (long)(react * 0.4);
                if (reacquiring) {
                    baseDelay = (long)(baseDelay * (1.1 + rng.nextDouble() * 0.4));
                }
                triggerbotDelay = baseDelay;
            } else {
                triggerbotDelay = 0;
            }
        }

        long elapsed = now - triggerbotTargetSeen;
        if (elapsed < triggerbotDelay) return;

        // Miss chance (2%) — skip attack to simulate human imperfection without wasting CPS timer
        if (react > 0 && rng.nextInt(100) < 2) {
            // Don't call finishClick() — let the next tick re-attempt naturally
            return;
        }

        if (ignoreOnMace.get() && client.player.getMainHandStack().getItem() instanceof MaceItem) {
            finishClick();
            return;
        }

        // Cooldown — more forgiving check (0.5f like KillAura) to reduce flagging
        if (weaponCooldown.get() && client.player.getAttackCooldownProgress(0.5f) < 1.0f) {
            nextAttackTime = System.currentTimeMillis() + 50 + rng.nextInt(40);
            return;
        }

        // Weapon filter
        String filter = weaponFilter.get();
        if (!"Both".equals(filter)) {
            ItemStack held = client.player.getMainHandStack();
            boolean isFist = held.isEmpty();
            boolean isWeapon = !isFist && isDamagingWeapon(held);
            if ("Weapon Only".equals(filter) && !isWeapon) return;
            if ("Fist Only".equals(filter) && !isFist) return;
        }

        // Extra humanization before attack
        if (rng.nextInt(100) < 7) {
            nextAttackTime = System.currentTimeMillis() + 45 + rng.nextInt(60);
            return;
        }

        if (rng.nextDouble() < 0.09) {
            pendingJitter = (rng.nextFloat() - 0.5f) * 0.7f;
        }

        if (pendingJitter != 0f) {
            client.player.setYaw(client.player.getYaw() + pendingJitter);
            if (rng.nextBoolean()) {
                client.player.setPitch(client.player.getPitch() + (rng.nextFloat() - 0.5f) * 0.4f);
            }
            pendingJitter *= 0.6f;
            if (Math.abs(pendingJitter) < 0.05f) pendingJitter = 0f;
        }

        if (breakerAura.get() && target instanceof PlayerEntity p && isShieldActive(p)) {
            handleBreakerAura(client, target);
            finishClick();
            return;
        }

        if (!multitask.get() && client.player.isUsingItem()) {
            finishClick();
            return;
        }

        leftClick(client, target);
    }

    private void handleHoldClick(MinecraftClient client, String mode) {
        if ("Left".equals(mode)) {
            if (!multitask.get() && client.player.isUsingItem()) {
                finishClick();
                return;
            }
            if (ignoreOnMace.get() && client.player.getMainHandStack().getItem() instanceof MaceItem) {
                finishClick();
                return;
            }
            leftClickAny(client);
        } else if ("Right".equals(mode)) {
            if (!multitask.get() && client.player.isUsingItem()) {
                finishClick();
                return;
            }
            if (ignoreOnMace.get() && client.player.getMainHandStack().getItem() instanceof MaceItem) {
                finishClick();
                return;
            }
            rightClick(client);
        } else if ("Both".equals(mode)) {
            if (!multitask.get() && client.player.isUsingItem()) {
                finishClick();
                return;
            }
            if (ignoreOnMace.get() && client.player.getMainHandStack().getItem() instanceof MaceItem) {
                finishClick();
                return;
            }
            long prevNext = nextAttackTime;
            if (clickToggle) {
                leftClickAny(client);
            } else {
                rightClick(client);
            }
            if (nextAttackTime != prevNext) {
                clickToggle = !clickToggle;
            }
        }
    }

    private void leftClick(MinecraftClient client, Entity target) {
        client.interactionManager.attackEntity(client.player, target);
        client.player.swingHand(Hand.MAIN_HAND);
        finishClick();
    }

    private void leftClickAny(MinecraftClient client) {
        HitResult hit = client.crosshairTarget;
        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity living) {
            if (weaponCooldown.get() && client.player.getAttackCooldownProgress(0.0f) < 1.0f) {
                nextAttackTime = System.currentTimeMillis() + 50 + rng.nextInt(40);
                return;
            }
            leftClick(client, living);
        } else {
            client.player.swingHand(Hand.MAIN_HAND);
            finishClick();
        }
    }

    private void rightClick(MinecraftClient client) {
        Hand hand = Hand.MAIN_HAND;
        if (client.player.getMainHandStack().isEmpty() && !client.player.getOffHandStack().isEmpty()) {
            hand = Hand.OFF_HAND;
        }
        client.interactionManager.interactItem(client.player, hand);
        // Do NOT call swingHand — interactItem already handles the server-side
        // swing animation. An extra swing packet desyncs the interaction.
        finishClick();
    }

    private void tickBreaker(MinecraftClient client) {
        if (!breakerActive) return;

        Entity hit = client.crosshairTarget instanceof EntityHitResult ehr ? ehr.getEntity() : null;
        boolean shieldUp = hit instanceof PlayerEntity p && isShieldActive(p);

        if (shieldUp) {
            breakerTicks = 0;
        } else if (++breakerTicks > 5) {
            if (breakerRestore != null) {
                breakerRestore.run();
                breakerRestore = null;
            } else {
                client.player.getInventory().setSelectedSlot(breakerPrevSlot);
                client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(breakerPrevSlot));
            }
            breakerActive = false;
        }
    }

    // --- BreakerAura ---

    private boolean isShieldActive(PlayerEntity player) {
        if (!player.isBlocking()) return false;
        if (!player.getActiveItem().isOf(Items.SHIELD)) return false;
        Vec3d look = player.getRotationVec(1.0f);
        MinecraftClient cl = MinecraftClient.getInstance();
        Vec3d toAttacker = new Vec3d(
            cl.player.getX() - player.getX(),
            cl.player.getY() - player.getY(),
            cl.player.getZ() - player.getZ()
        ).normalize();
        return look.dotProduct(toAttacker) > 0.2;
    }

    private void handleBreakerAura(MinecraftClient client, Entity target) {
        int axeSlot = findBestAxe(client);
        if (axeSlot == -1) return;

        if (!breakerActive) {
            breakerActive = true;
            breakerPrevSlot = client.player.getInventory().getSelectedSlot();
            breakerRestore = GhostSwap.silentSelect(axeSlot);
            breakerTicks = 0;
        }

        if (breakerRestore == null) {
            if (client.player.getInventory().getSelectedSlot() != axeSlot) {
                client.player.getInventory().setSelectedSlot(axeSlot);
                client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(axeSlot));
            }
        }

        leftClick(client, target);
    }

    private int findBestAxe(MinecraftClient client) {
        int bestSlot = -1;
        float bestDamage = 0;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            if (isAxe(stack)) {
                float dmg = getBaseDamage(stack);
                if (dmg > bestDamage) {
                    bestDamage = dmg;
                    bestSlot = i;
                }
            }
        }
        return bestSlot;
    }

    private boolean isDamagingWeapon(ItemStack stack) {
        return stack.isOf(Items.WOODEN_SWORD) || stack.isOf(Items.STONE_SWORD)
            || stack.isOf(Items.IRON_SWORD) || stack.isOf(Items.GOLDEN_SWORD)
            || stack.isOf(Items.DIAMOND_SWORD) || stack.isOf(Items.NETHERITE_SWORD)
            || stack.isOf(Items.WOODEN_AXE) || stack.isOf(Items.STONE_AXE)
            || stack.isOf(Items.IRON_AXE) || stack.isOf(Items.GOLDEN_AXE)
            || stack.isOf(Items.DIAMOND_AXE) || stack.isOf(Items.NETHERITE_AXE)
            || stack.isOf(Items.WOODEN_PICKAXE) || stack.isOf(Items.STONE_PICKAXE)
            || stack.isOf(Items.IRON_PICKAXE) || stack.isOf(Items.GOLDEN_PICKAXE)
            || stack.isOf(Items.DIAMOND_PICKAXE) || stack.isOf(Items.NETHERITE_PICKAXE)
            || stack.isOf(Items.WOODEN_SHOVEL) || stack.isOf(Items.STONE_SHOVEL)
            || stack.isOf(Items.IRON_SHOVEL) || stack.isOf(Items.GOLDEN_SHOVEL)
            || stack.isOf(Items.DIAMOND_SHOVEL) || stack.isOf(Items.NETHERITE_SHOVEL)
            || stack.isOf(Items.WOODEN_HOE) || stack.isOf(Items.STONE_HOE)
            || stack.isOf(Items.IRON_HOE) || stack.isOf(Items.GOLDEN_HOE)
            || stack.isOf(Items.DIAMOND_HOE) || stack.isOf(Items.NETHERITE_HOE)
            || stack.isOf(Items.TRIDENT) || stack.isOf(Items.MACE);
    }

    private boolean isAxe(ItemStack stack) {
        return stack.isOf(Items.WOODEN_AXE) || stack.isOf(Items.STONE_AXE) || stack.isOf(Items.IRON_AXE)
            || stack.isOf(Items.GOLDEN_AXE) || stack.isOf(Items.DIAMOND_AXE) || stack.isOf(Items.NETHERITE_AXE);
    }

    private float getBaseDamage(ItemStack stack) {
        if (stack.isOf(Items.WOODEN_AXE)) return 7.0f;
        if (stack.isOf(Items.STONE_AXE)) return 9.0f;
        if (stack.isOf(Items.IRON_AXE)) return 9.0f;
        if (stack.isOf(Items.GOLDEN_AXE)) return 7.0f;
        if (stack.isOf(Items.DIAMOND_AXE)) return 9.0f;
        if (stack.isOf(Items.NETHERITE_AXE)) return 10.0f;
        return 1.0f;
    }

    private void finishClick() {
        nextAttackTime = System.currentTimeMillis() + calculateNextDelay();
    }

    private void recalculateDelay() {
        nextAttackTime = System.currentTimeMillis() + calculateNextDelay();
    }

    private long calculateNextDelay() {
        double targetCps = minCps.get() + (maxCps.get() - minCps.get()) * rng.nextDouble();
        if (targetCps < 1.0) targetCps = 1.0;
        double base = 1000.0 / targetCps;

        // Gaussian variance around base
        double variance = base * 0.35;
        double gauss = variance * Math.sqrt(-2.0 * Math.log(rng.nextDouble()))
            * Math.cos(2.0 * Math.PI * rng.nextDouble());
        long delay = (long)(base + gauss);

        // 18% chance of a long pause (human micro-stutter)
        if (rng.nextDouble() < 0.18) {
            delay += (long)(base * (1.8 + rng.nextDouble() * 2.5));
        }

        // Post-Attack Delay — extra random delay after each successful hit (mimics organic timing)
        delay += 15 + rng.nextInt(46);

        // Dynamic APS drift — add/subtract random additional variance
        delay += (rng.nextDouble() < 0.5 ? -1 : 1) * (long)(base * rng.nextDouble() * 0.2);

        return Math.max(1, Math.min(delay, (long)(base * 4.0)));
    }

    private void trackTargetLost() {
        if (lastTarget != null) {
            lastTargetLostTime = System.currentTimeMillis();
        }
        triggerbotTargetSeen = 0;
        lastTarget = null;
    }
}
