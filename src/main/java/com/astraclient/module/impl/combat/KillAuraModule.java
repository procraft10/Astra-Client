package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.ListSetting;
import com.astraclient.module.setting.ModeSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.rotation.RotationManager;
import com.astraclient.module.impl.combat.RotationSmoother;
import com.astraclient.theme.ThemeManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.lwjgl.opengl.GL11;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class KillAuraModule extends Module {

    // ─── Main (LiquidBounce-style) ────────────────────────────────────
    private final ListSetting requires = setting("Main", new ListSetting("Requires",
        List.of("Click", "Weapon", "EmptyHand", "VanillaName", "NotBreaking"),
        List.of("Weapon"), "Conditions that must all be met for KillAura to activate"));
    private final ModeSetting raycast = setting("Main", new ModeSetting("Raycast", "None",
        new String[]{"None", "Enemy", "All"}, "Which entities can obstruct the attack hit-ray"));
    private final ModeSetting criticals = setting("Main", new ModeSetting("Criticals", "Smart",
        new String[]{"Smart", "Ignore", "Always"}, "Critical-hit timing mode"));
    private final BoolSetting keepSprint = setting("Main", new BoolSetting("Keep Sprint", true,
        "Preserves sprint momentum after each attack"));
    private final BoolSetting respectCooldown = setting("Main", new BoolSetting("Respect Cooldown", true,
        "Waits for attack cooldown before attacking"));
    private final BoolSetting ignoreOpenInventory = setting("Main", new BoolSetting("Ignore Open Inventory", true,
        "Skips attacks while inventory is open"));
    private final BoolSetting simulateInventoryClosing = setting("Main", new BoolSetting("Simulate Inventory Closing",
        true, "Closes and reopens inventory around attacks"));
    private final BoolSetting noInvDesync = setting("Main", new BoolSetting("NoInvDesync", false,
        "Closes inventory before attack and reopens after to prevent desync"));
    private final BoolSetting failSwing = setting("Main", new BoolSetting("FailSwing", false,
        "Performs a fake swing when no valid target is in reach"));
    private final BoolSetting fightBot = setting("Main", new BoolSetting("FightBot", false,
        "Automatically walks toward the target"));
    private final BoolSetting noSwing = setting("Main", new BoolSetting("No Swing", false,
        "Cancels swing animation on attack"));

    // ─── Range ──────────────────────────────────────────────────────────
    private final NumberSetting range = setting("Range", new NumberSetting("Range", 4.5, 1.0, 10.0, 0.1,
        "Maximum attack distance to targets"));
    private final NumberSetting wallRange = setting("Range", new NumberSetting("Through Walls Range", 3.0, 0.0, 8.0,
        0.1, "Range for attacking through walls"));
    private final NumberSetting scanExtraRange = setting("Range", new NumberSetting("Scan Extra Range", 3.0, 0.0, 7.0,
        0.1, "Additional range beyond attack range for scanning"));

    // ─── Rotations (LiquidBounce-style) ────────────────────────────────
    private final ModeSetting rotationMode = setting("Rotations", new ModeSetting("Rotation Mode", "Silent",
        new String[]{"Silent", "ChangeLook", "Off"}, "Rotation mode: Silent sends packets only, ChangeLook sets local yaw/pitch, Off disables"));
    private final NumberSetting rotationSpeedMin = setting("Rotations", new NumberSetting("Rotation Speed Min", 80.0, 1.0,
        500.0, 1.0, "Minimum rotation speed (percentage)"));
    private final NumberSetting rotationSpeedMax = setting("Rotations", new NumberSetting("Rotation Speed Max", 100.0, 1.0,
        500.0, 1.0, "Maximum rotation speed (percentage)"));
    private final ModeSetting angleSmooth = setting("Rotations", new ModeSetting("Angle Smooth", "Linear",
        new String[]{"Linear", "Sigmoid", "Interpolation", "Acceleration", "AI"},
        "Rotation smoothing algorithm"));
    private final ModeSetting rotationTiming = setting("Rotations", new ModeSetting("Rotation Timing", "Normal",
        new String[]{"Normal", "Snap", "OnTick"}, "When to apply rotation relative to attack tick"));
    private final ModeSetting movementCorrection = setting("Rotations", new ModeSetting("Movement Correction", "None",
        new String[]{"None", "Silent", "Instant"}, "Corrects local player rotation for legitimate movement"));
    private final BoolSetting shortStop = setting("Rotations", new BoolSetting("Short Stop", true,
        "Stops rotation smoothing when close to target"));
    private final BoolSetting failRotation = setting("Rotations", new BoolSetting("Fail Rotation", false,
        "Occasionally fails to rotate to appear more human"));
    private final NumberSetting resetThreshold = setting("Rotations", new NumberSetting("Reset Threshold", 2.0, 1.0,
        180.0, 1.0, "Angle threshold for resetting rotation"));
    private final IntSetting ticksUntilReset = setting("Rotations", new IntSetting("Ticks Until Reset", 5, 1, 30,
        "Ticks before rotation resets after stopping"));
    private final BoolSetting aimThroughWalls = setting("Rotations", new BoolSetting("Aim Through Walls", false,
        "Continues aiming at targets through walls"));
    private final NumberSetting keepRotationTicks = setting("Rotations", new NumberSetting("Keep Rotation Ticks", 5.0, 0.0, 40.0, 1.0,
        "Continue sending rotation packets after target is lost for this many ticks"));

    // ─── Target ─────────────────────────────────────────────────────────
    private final ModeSetting priority = setting("Target", new ModeSetting("Priority", "Distance",
        new String[]{"Distance", "Health", "Direction", "HurtTime", "Age", "Type"},
        "Target selection priority method"));
    private final BoolSetting targetPlayers = setting("Target", new BoolSetting("Players", true,
        "Targets other players"));
    private final BoolSetting targetMonsters = setting("Target", new BoolSetting("Monsters", true,
        "Targets hostile mobs"));
    private final BoolSetting targetPassive = setting("Target", new BoolSetting("Passive", false,
        "Targets passive animals"));
    private final NumberSetting fov = setting("Target", new NumberSetting("FOV", 180.0, 0.0, 180.0, 1.0,
        "Field of view for target selection"));
    private final IntSetting hurtTime = setting("Target", new IntSetting("Hurt Time", 10, 0, 10,
        "Max hurt time of valid targets"));
    private final BoolSetting ignoreShield = setting("Target", new BoolSetting("Ignore Shield", true,
        "Ignores targets holding shields"));
    private final ModeSetting targetMode = setting("Target", new ModeSetting("Target Mode", "Single",
        new String[]{"Single", "Switch", "Multi"}, "How to select targets: Single picks one, Switch cycles, Multi hits all in range"));
    private final IntSetting switchDelay = setting("Target", new IntSetting("Switch Delay", 2, 0, 20,
        "Ticks between switching to the next target in Switch mode"));
    private final IntSetting maxTargets = setting("Target", new IntSetting("Max Targets", 1, 1, 10,
        "Maximum targets to attack at once in Multi mode"));
    private final BoolSetting predict = setting("Target", new BoolSetting("Predict", false,
        "Predicts target movement for better hit accuracy"));

    // ─── Timing (Clicker) ─────────────────────────────────────────────
    private final NumberSetting minCps = setting("Timing", new NumberSetting("Min CPS", 9.0, 1.0, 30.0, 1.0,
        "Minimum clicks per second"));
    private final NumberSetting maxCps = setting("Timing", new NumberSetting("Max CPS", 13.0, 1.0, 30.0, 1.0,
        "Maximum clicks per second"));
    private final BoolSetting ignoreOnShieldBreak = setting("Timing", new BoolSetting("Ignore On Shield Break", true,
        "Ignores cooldown when breaking a shield"));
    private final BoolSetting ignoreOnMaceSmash = setting("Timing", new BoolSetting("Ignore On Mace Smash", true,
        "Ignores cooldown on mace smash attacks"));
    private final BoolSetting ignoreWhenExitingRange = setting("Timing", new BoolSetting("Ignore When Exiting Range",
        true, "Ignores cooldown when target is leaving range"));
    private final ModeSetting swingMode = setting("Timing", new ModeSetting("Swing Mode", "Post",
        new String[]{"Pre", "Post", "Off"}, "When to play swing animation: Pre swings before attack, Post after, Off disables"));

    // ─── AutoBlock ─────────────────────────────────────────────────────
    private final ModeSetting autoBlock = setting("AutoBlock", new ModeSetting("Auto Block", "Off",
        new String[]{"Off", "Vanilla", "Basic", "Fake"},
        "Auto-blocking mode for shields and swords"));

    // ─── Visual (OURS) ────────────────────────────────────────────────
    private final BoolSetting targetCircle = setting("Visual", new BoolSetting("Target Circle", true,
        "Shows an animated 3D circle around the target"));
    private final NumberSetting circleOpacity = setting("Visual", new NumberSetting("Circle Opacity", 0.85, 0.0, 1.0,
        0.05, "Opacity of the target circle"));
    private final BoolSetting rangeIndicator = setting("Visual", new BoolSetting("Range Indicator", true,
        "Shows attack range circle in the world"));
    private final NumberSetting rangeIndicatorOpacity = setting("Visual", new NumberSetting("Range Opacity", 0.7, 0.0,
        1.0, 0.05, "Opacity of the range indicator circle"));
    private final BoolSetting scanIndicator = setting("Visual", new BoolSetting("Scan Indicator", true,
        "Shows scan range circle in the world"));
    private final NumberSetting scanIndicatorOpacity = setting("Visual", new NumberSetting("Scan Opacity", 0.35, 0.0,
        1.0, 0.05, "Opacity of the scan range indicator circle"));

    // --- State ---
    private LivingEntity target;
    private final List<LivingEntity> multiTargets = new ArrayList<>();
    private int switchTimer;
    private int targetIndex;
    private LivingEntity heldTarget;
    private long heldTargetSince;
    private Rotation currentRotation;
    private float currentRotationSpeed;
    private boolean overshooting;
    private int overshootTicks;
    private float overshootYawOffset;
    private float overshootPitchOffset;
    private long nextAttackTime;
    private final Random rng = new Random();
    private boolean registered;
    private float targetCircleTime;
    private float savedYaw;
    private float savedPitch;
    // Target hold time (LiquidBounce-style: don't switch targets every tick)
    private static final long TARGET_HOLD_TIME = 400;
    // Keep rotation state
    private int keepRotTimer;
    private Rotation lastTargetRotation;
    // Predicted attack flag for keepSprint optimization (NOT used for rotation gating)
    private boolean willAttackThisTick;
    private double driftPhase;
    // Reaction delay: don't instantly track target movement
    private int reactionTicks;
    private Vec3d delayedAimPoint;

    private static KillAuraModule instance;

    public KillAuraModule() {
        super("KillAura", "Automatically attacks enemies.", Category.COMBAT);
        instance = this;
        ClientTickEvents.START_CLIENT_TICK.register(this::onStartTick);
    }

    public static KillAuraModule getInstance() {
        return instance;
    }

    public boolean hasTarget() {
        return enabled() && target != null;
    }

    public LivingEntity getTarget() {
        return target;
    }

    public boolean areRotationsEnabled() {
        return enabled() && !rotationMode.is("Off") && !movementCorrection.is("None");
    }

    /**
     * Returns true only on attack ticks (willAttackThisTick) and up to
     * keepRotTimer extra ticks after the attack. Never overrides rotation
     * between attacks — natural player rotation is sent most of the time
     * to avoid the constant-lock pattern that anti-cheats flag.
     */
    public boolean areRotationPacketsEnabled() {
        return enabled() && "Silent".equals(rotationMode.get())
            && target != null && (willAttackThisTick || keepRotTimer > 0);
    }

    /**
     * Updates RotationManager's override flag based on current module state.
     */
    private void updateOverrideFlag() {
        RotationManager.requestOverride(areRotationPacketsEnabled());
    }

    /**
     * Called from ClientPlayerEntityMixin @Inject at HEAD of sendMovementPackets.
     * Overrides the player's yaw/pitch so the vanilla movement packet includes the
     * silent rotation on EVERY tick (not just attack ticks). Continuous override
     * eliminates the detectable natural/aimbot rotation pattern.
     */
    public void onPreSendMovement() {
        if (!areRotationPacketsEnabled()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || target == null) return;

        savedYaw = client.player.getYaw();
        savedPitch = client.player.getPitch();
        client.player.setYaw(RotationManager.serverYaw());
        client.player.setPitch(RotationManager.serverPitch());
    }

    /**
     * Called from ClientPlayerEntityMixin @Inject at RETURN of sendMovementPackets.
     * Restores the player's visual rotation and dispatches the attack.
     */
    public void onPostSendMovement() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.interactionManager == null) return;

        // Restore visual rotation immediately (the vanilla packet already has the silent rotation)
        if (areRotationPacketsEnabled()) {
            client.player.setYaw(savedYaw);
            client.player.setPitch(savedPitch);
        }

        // Clear the one-shot attack flag
        willAttackThisTick = false;

        if (target == null) return;
        if (!requirementsMet(client)) return;

        if (noInvDesync.get() && client.currentScreen != null) {
            client.setScreen(null);
        }
        if (ignoreOpenInventory.get() && client.currentScreen != null) return;
        if (client.player.isUsingItem()) {
            boolean isShield = client.player.getActiveItem().isOf(Items.SHIELD);
            if (!isShield || autoBlock.is("Off")) return;
        }

        handleAutoBlock(client);

        // 1% miss chance for human-like imperfection
        if (rng.nextFloat() < 0.01f) return;

        if (respectCooldown.get() && client.player.getAttackCooldownProgress(0.5f) < 1.0f) return;
        if (!canAttack()) return;

        if (shouldCrit(client)) {
            if (client.player.isOnGround()) {
                if (criticals.is("Always")) {
                    client.player.jump();
                    return;
                }
            } else if (client.player.getVelocity().y >= 0) {
                return;
            }
        }

        unblockForAttack(client);

        attackTarget(client);
        reblockAfterAttack(client);

        if ("Multi".equals(targetMode.get()) && !multiTargets.isEmpty()) {
            for (LivingEntity mt : multiTargets) {
                if (mt == target || !mt.isAlive()) continue;
                if (client.player.distanceTo(mt) > range.get()) continue;
                String sMode = swingMode.get();
                if ("Pre".equals(sMode)) {
                    client.player.swingHand(Hand.MAIN_HAND);
                }
                client.interactionManager.attackEntity(client.player, mt);
                if ("Post".equals(sMode) && !noSwing.get()) {
                    client.player.swingHand(Hand.MAIN_HAND);
                }
            }
            reblockAfterAttack(client);
        }
    }

    // ─── Pre-tick: runs at START_CLIENT_TICK (before sendMovementPackets) ──
    private void onStartTick(MinecraftClient client) {
        if (!enabled() || client.player == null || client.world == null) return;
        if (rotationMode.is("Off")) return;

        RotationManager.tick();
        RotationManager.register();

        // Decrement keepRotTimer each tick (rotation override window)
        if (keepRotTimer > 0) keepRotTimer--;

        LivingEntity prevTarget = target;
        target = findTarget(client);

        // Target hold
        if (target != null) {
            if (heldTarget == null) {
                heldTarget = target;
                heldTargetSince = System.currentTimeMillis();
            } else if (target != heldTarget) {
                if (System.currentTimeMillis() - heldTargetSince >= TARGET_HOLD_TIME) {
                    heldTarget = target;
                    heldTargetSince = System.currentTimeMillis();
                } else {
                    target = heldTarget;
                }
            }
        } else {
            heldTarget = null;
        }

        if (target != prevTarget) {
            overshooting = false;
            // Reset reaction delay when target changes
            reactionTicks = 2 + rng.nextInt(4); // 100-300ms reaction time
        }

        // Predict whether we will attack this tick
        willAttackThisTick = target != null
            && requirementsMet(client)
            && (!respectCooldown.get() || client.player.getAttackCooldownProgress(0.5f) >= 1.0f)
            && canAttack();

        // Only override rotation on attack ticks — never every tick
        if (willAttackThisTick) {
            keepRotTimer = Math.max(keepRotTimer, 2);
        }

        if (target == null) {
            if (keepRotTimer > 0) {
                updateRotation(client);
                updateOverrideFlag();
            } else {
                updateOverrideFlag();
            }
            return;
        }

        // Reaction delay: don't instantly track new target position
        Vec3d eyes = client.player.getEyePos();
        Vec3d rawAim = getAimPoint(target);

        if (delayedAimPoint == null) {
            delayedAimPoint = rawAim;
            reactionTicks = 0;
        }

        if (reactionTicks > 0) {
            reactionTicks--;
            // Use the old aim point during reaction delay
            lastTargetRotation = Rotation.fromRotationVec(delayedAimPoint.subtract(eyes));
            // Slowly drag the delayed point toward the actual target
            delayedAimPoint = delayedAimPoint.add(rawAim.subtract(delayedAimPoint).multiply(0.3));
        } else {
            // Reaction delay expired: jump aim point to actual target with micro-randomization
            delayedAimPoint = rawAim.add(
                (rng.nextDouble() - 0.5) * 0.08,
                (rng.nextDouble() - 0.5) * 0.04,
                (rng.nextDouble() - 0.5) * 0.08
            );
            lastTargetRotation = Rotation.fromRotationVec(delayedAimPoint.subtract(eyes));
        }

        // Always rotate toward the target every tick for smooth tracking
        if (target != null) {
            if (!failRotation.get() || rng.nextFloat() >= 0.03f) {
                updateRotation(client);
            }
        }

        updateOverrideFlag();
    }

    @Override
    public void onEnable(MinecraftClient client) {
        if (!registered) {
            WorldRenderEvents.BEFORE_DEBUG_RENDER.register(this::onWorldRender);
            registered = true;
        }
        currentRotation = client.player != null
            ? new Rotation(client.player.getYaw(), client.player.getPitch())
            : Rotation.ZERO;
        randomizeRotationSpeed();
        nextAttackTime = 0;
        driftPhase = rng.nextDouble() * Math.PI * 2;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null || client.interactionManager == null) return;

        // Find target for Off/ChangeLook modes (already done in onStartTick for Silent)
        boolean silent = "Silent".equals(rotationMode.get());
        if (!silent) {
            LivingEntity prevTarget = target;
            target = findTarget(client);

            // Target hold
            if (target != null) {
                if (heldTarget == null) {
                    heldTarget = target;
                    heldTargetSince = System.currentTimeMillis();
                } else if (target != heldTarget) {
                    if (System.currentTimeMillis() - heldTargetSince >= TARGET_HOLD_TIME) {
                        heldTarget = target;
                        heldTargetSince = System.currentTimeMillis();
                    } else {
                        target = heldTarget;
                    }
                }
            } else {
                heldTarget = null;
            }

            if (target != prevTarget) {
                overshooting = false;
            }
        }

        // FightBot: walk toward the target
        if (fightBot.get() && target != null) {
            Vec3d dir = target.getBoundingBox().getCenter().subtract(client.player.getBoundingBox().getCenter());
            if (dir.horizontalLength() > range.get() + 1.0) {
                client.options.forwardKey.setPressed(true);
                if (client.player.isOnGround() && dir.y > 1.5) {
                    client.player.jump();
                }
            }
        }

        if (keepSprint.get() && target != null && willAttackThisTick) {
            client.player.setSprinting(true);
        }

        if (target == null) {
            if (failSwing.get() && client.player.hurtTime == 0 && !client.player.isUsingItem()) {
                client.player.swingHand(Hand.MAIN_HAND);
            }
            // Keep rotation after target lost (for ChangeLook mode)
            if (!silent && keepRotTimer > 0) {
                keepRotTimer--;
                updateRotation(client);
            }
            updateOverrideFlag();
            return;
        }

        // Re-calc rotation for ChangeLook mode (onStartTick already did it for Silent)
        if (!silent) {
            keepRotTimer = keepRotationTicks.get().intValue();
            Vec3d eyes = client.player.getEyePos();
            Vec3d targetVec = getAimPoint(target);
            lastTargetRotation = Rotation.fromRotationVec(targetVec.subtract(eyes));
            updateRotation(client);
        }

        updateOverrideFlag();
    }

    @Override
    public void onDisable(MinecraftClient client) {
        target = null;
        currentRotation = Rotation.ZERO;
        nextAttackTime = 0;
        keepRotTimer = 0;
        lastTargetRotation = null;
        willAttackThisTick = false;
        RotationManager.clear(this);
        RotationManager.requestOverride(false);
    }

    // --- Target Finding ---

    private LivingEntity findTarget(MinecraftClient client) {
        double rangeVal = range.get();
        final double rangeFinal = rangeVal;
        double scanVal = rangeVal + scanExtraRange.get();
        Box searchBox = client.player.getBoundingBox().expand(scanVal);
        Vec3d eyes = client.player.getEyePos();
        Vec3d lookVec = client.player.getRotationVec(1.0f);
        boolean allowThroughWalls = aimThroughWalls.get();

        List<LivingEntity> candidates = new ArrayList<>(client.world.getEntitiesByClass(
            LivingEntity.class, searchBox,
            e -> e != client.player && e.isAlive() && validType(e)
                && client.player.distanceTo(e) <= scanVal
        ));

        List<LivingEntity> valid = candidates.stream()
            .filter(e -> client.player.distanceTo(e) <= rangeFinal
                || (allowThroughWalls && client.player.distanceTo(e) <= wallRange.get()))
            .filter(e -> {
                if (fov.get() >= 180.0) return true;
                Vec3d toTarget = e.getBoundingBox().getCenter().subtract(eyes);
                double angle = Math.toDegrees(Math.acos(
                    MathHelper.clamp(lookVec.dotProduct(toTarget.normalize()), -1.0, 1.0)
                ));
                return angle <= fov.get() / 2.0;
            })
            .filter(e -> e.hurtTime <= hurtTime.get())
            .filter(e -> {
                if (allowThroughWalls) return true;
                return canSeeTarget(client, e);
            })
            .filter(e -> {
                if (!ignoreShield.get()) return true;
                if (!(e instanceof PlayerEntity p && p.isBlocking())) return true;
                if (p.getActiveItem().isOf(Items.SHIELD)) return false;
                return true;
            })
            .sorted(getComparator(client))
            .toList();

        String tMode = targetMode.get();
        if ("Multi".equals(tMode)) {
            multiTargets.clear();
            int max = Math.min(maxTargets.get(), valid.size());
            for (int i = 0; i < max; i++) {
                multiTargets.add(valid.get(i));
            }
        } else {
            multiTargets.clear();
        }

        if (valid.isEmpty()) {
            targetIndex = 0;
            switchTimer = 0;
            return null;
        }

        if ("Switch".equals(tMode)) {
            switchTimer++;
            if (switchTimer >= Math.max(1, switchDelay.get())) {
                switchTimer = 0;
                targetIndex = (targetIndex + 1) % valid.size();
            }
            if (targetIndex >= valid.size()) targetIndex = 0;
            return valid.get(targetIndex);
        }

        return valid.get(0);
    }

    @SuppressWarnings("unchecked")
    private Comparator<? super LivingEntity> getComparator(MinecraftClient client) {
        String mode = priority.get();
        if ("Health".equals(mode)) {
            return Comparator.comparingDouble(e -> ((LivingEntity) e).getHealth());
        } else if ("Direction".equals(mode)) {
            Vec3d lookVec = client.player.getRotationVec(1.0f);
            return Comparator.comparingDouble(e -> {
                Vec3d toTarget = e.getBoundingBox().getCenter().subtract(client.player.getEyePos()).normalize();
                return -lookVec.dotProduct(toTarget);
            });
        } else if ("HurtTime".equals(mode)) {
            return Comparator.comparingInt(e -> ((LivingEntity) e).hurtTime);
        } else if ("Age".equals(mode)) {
            return Comparator.comparingInt(e -> -((LivingEntity) e).age);
        } else if ("Type".equals(mode)) {
            return Comparator.comparingInt(e -> e instanceof PlayerEntity ? 0 : 1);
        } else {
            return Comparator.comparingDouble(e -> e.distanceTo(client.player));
        }
    }

    private boolean validType(LivingEntity e) {
        if (e instanceof PlayerEntity) return targetPlayers.get();
        if (e instanceof MobEntity) return targetMonsters.get();
        if (e instanceof AnimalEntity) return targetPassive.get();
        return false;
    }

    private boolean canSeeTarget(MinecraftClient client, Entity target) {
        Vec3d eyes = client.player.getEyePos();
        Vec3d targetPos = target.getBoundingBox().getCenter();
        var hit = client.world.raycast(new RaycastContext(
            eyes, targetPos,
            RaycastContext.ShapeType.COLLIDER,
            RaycastContext.FluidHandling.NONE,
            client.player
        ));
        return hit == null || hit.getType() == HitResult.Type.MISS;
    }

    private Vec3d getAimPoint(LivingEntity target) {
        Box box = target.getBoundingBox();
        double w = box.maxX - box.minX;
        double d = box.maxZ - box.minZ;
        double h = box.maxY - box.minY;
        double centerX = (box.minX + box.maxX) * 0.5;
        double centerZ = (box.minZ + box.maxZ) * 0.5;
        double centerY = box.minY + h * 0.35;

        driftPhase += 0.04 + rng.nextDouble() * 0.02;
        double hSpread = (w + d) * 0.5 * 0.12;
        double driftX = Math.sin(driftPhase) * hSpread;
        double driftZ = Math.cos(driftPhase * 0.7 + 1.2) * hSpread;
        double driftY = Math.sin(driftPhase * 1.3 + 2.5) * h * 0.04;

        Vec3d point = new Vec3d(centerX + driftX, centerY + driftY, centerZ + driftZ);
        if (predict.get()) {
            point = point.add(target.getVelocity().multiply(0.5));
        }
        return point;
    }

    private String itemType(ItemStack stack) {
        if (stack.isOf(Items.WOODEN_SWORD) || stack.isOf(Items.STONE_SWORD) || stack.isOf(Items.IRON_SWORD)
            || stack.isOf(Items.GOLDEN_SWORD) || stack.isOf(Items.DIAMOND_SWORD) || stack.isOf(Items.NETHERITE_SWORD))
            return "Sword";
        if (stack.isOf(Items.WOODEN_AXE) || stack.isOf(Items.STONE_AXE) || stack.isOf(Items.IRON_AXE)
            || stack.isOf(Items.GOLDEN_AXE) || stack.isOf(Items.DIAMOND_AXE) || stack.isOf(Items.NETHERITE_AXE))
            return "Axe";
        if (stack.isOf(Items.WOODEN_PICKAXE) || stack.isOf(Items.STONE_PICKAXE) || stack.isOf(Items.IRON_PICKAXE)
            || stack.isOf(Items.GOLDEN_PICKAXE) || stack.isOf(Items.DIAMOND_PICKAXE) || stack.isOf(Items.NETHERITE_PICKAXE))
            return "Pickaxe";
        if (stack.isOf(Items.WOODEN_SHOVEL) || stack.isOf(Items.STONE_SHOVEL) || stack.isOf(Items.IRON_SHOVEL)
            || stack.isOf(Items.GOLDEN_SHOVEL) || stack.isOf(Items.DIAMOND_SHOVEL) || stack.isOf(Items.NETHERITE_SHOVEL))
            return "Shovel";
        if (stack.isOf(Items.WOODEN_HOE) || stack.isOf(Items.STONE_HOE) || stack.isOf(Items.IRON_HOE)
            || stack.isOf(Items.GOLDEN_HOE) || stack.isOf(Items.DIAMOND_HOE) || stack.isOf(Items.NETHERITE_HOE))
            return "Hoe";
        if (stack.isOf(Items.TRIDENT)) return "Trident";
        if (stack.isOf(Items.MACE)) return "Mace";
        return null;
    }

    // --- Requirements ---

    private boolean requirementsMet(MinecraftClient client) {
        Set<String> reqs = requires.get();
        if (reqs.isEmpty()) return true;
        for (String r : reqs) {
            if (!checkRequirement(r, client)) return false;
        }
        return true;
    }

    private boolean checkRequirement(String req, MinecraftClient client) {
        ItemStack stack = client.player.getMainHandStack();
        switch (req) {
            case "Click" -> {
                return client.options.attackKey.isPressed();
            }
            case "Weapon" -> {
                if (stack.isEmpty()) return false;
                String type = itemType(stack);
                return type != null && (type.equals("Sword") || type.equals("Axe") || type.equals("Mace"));
            }
            case "EmptyHand" -> {
                return stack.isEmpty();
            }
            case "VanillaName" -> {
                String defaultName = stack.getItem().getName().getString();
                return stack.getName().getString().equals(defaultName);
            }
            case "NotBreaking" -> {
                return !client.interactionManager.isBreakingBlock();
            }
            default -> {
                return true;
            }
        }
    }

    // ─── Rotation ──────────────────────────────────
    private void updateRotation(MinecraftClient client) {
        String rotMode = rotationMode.get();
        if ("Off".equals(rotMode)) return;

        randomizeRotationSpeed();

        Rotation targetRot;
        if (target != null) {
            Vec3d eyes = client.player.getEyePos();
            Vec3d targetVec = getAimPoint(target);
            targetRot = Rotation.fromRotationVec(targetVec.subtract(eyes));
        } else if (keepRotTimer > 0 && lastTargetRotation != null) {
            targetRot = lastTargetRotation;
        } else {
            return;
        }

        targetRot = targetRot.normalize(currentRotation.yaw(), currentRotation.pitch());

        float speedMul = 2.0f;
        Rotation smoothed = smoothRotation(currentRotation, targetRot, speedMul, client);
        currentRotation = smoothed.normalize(currentRotation.yaw(), currentRotation.pitch());

        float sendYaw = MathHelper.wrapDegrees(currentRotation.yaw());
        float sendPitch = MathHelper.clamp(currentRotation.pitch(), -90f, 90f);

        // Apply noise BEFORE GCD fix so the quantization keeps values GCD-clean
        float gcd = RotationManager.gcd();
        sendYaw += (rng.nextFloat() - 0.5f) * gcd * 1.2f;
        sendPitch += (rng.nextFloat() - 0.5f) * gcd * 0.8f;

        // GCD fix: snap to GCD multiples (now noise is also GCD-aligned)
        float[] fixed = RotationManager.computeGcdFixed(sendYaw, sendPitch);
        sendYaw = fixed[0];
        sendPitch = MathHelper.clamp(fixed[1], -90f, 90f);

        RotationManager.updateServerRotation(sendYaw, sendPitch);

        // Silent mode: client.player yaw/pitch is NEVER modified here.
        // The mixin (ClientPlayerEntityMixin) temporarily applies the server
        // rotation during sendMovementPackets and restores it after.
        if ("ChangeLook".equals(rotMode)) {
            client.player.setYaw(sendYaw);
            client.player.setPitch(sendPitch);
        }
    }

    // ─── Rotation Smooth with LB AngleSmooth modes ────────────────────
    private Rotation smoothRotation(Rotation from, Rotation target, float speedMul, MinecraftClient client) {
        float yawDiff = MathHelper.wrapDegrees(target.yaw() - from.yaw());
        float pitchDiff = MathHelper.wrapDegrees(target.pitch() - from.pitch());
        float remaining = Math.max(Math.abs(yawDiff), Math.abs(pitchDiff));

        if (remaining < 0.001f) return from;

        float maxStep = currentRotationSpeed * speedMul * 0.05f;

        // ShortStop: if close enough, snap (with micro-jitter to avoid perfect lock)
        if (shortStop.get() && remaining < 0.3f) {
            float snapYaw = from.yaw() + yawDiff;
            float snapPitch = MathHelper.clamp(from.pitch() + pitchDiff, -90f, 90f);
            snapYaw += (rng.nextFloat() - 0.5f) * 0.15f;
            snapPitch = MathHelper.clamp(snapPitch + (rng.nextFloat() - 0.5f) * 0.1f, -90f, 90f);
            return new Rotation(snapYaw, snapPitch);
        }

        // FailRotation: occasionally don't rotate (skip this tick)
        if (failRotation.get() && rng.nextFloat() < 0.02f) {
            return from;
        }

        // Reset overshoot if target changes significantly
        if (overshooting && overshootTicks > 3 && remaining > 8.0f) {
            overshooting = false;
        }

        // Handle overshoot correction phase
        if (overshooting) {
            overshootTicks++;
            float recoveryYaw = overshootYawOffset * (float) Math.pow(0.55, overshootTicks);
            float recoveryPitch = overshootPitchOffset * (float) Math.pow(0.55, overshootTicks);
            if (overshootTicks > 10 || (Math.abs(recoveryYaw) < 0.05f && Math.abs(recoveryPitch) < 0.05f)) {
                overshooting = false;
            } else {
                return new Rotation(
                    from.yaw() + MathHelper.clamp(yawDiff + recoveryYaw, -maxStep, maxStep),
                    MathHelper.clamp(from.pitch() + MathHelper.clamp(pitchDiff + recoveryPitch, -maxStep, maxStep), -90f, 90f)
                );
            }
        }

        // Angle smoothing based on selected mode
        float stepYaw, stepPitch;
        float stepRatio = Math.min(maxStep / Math.max(remaining, 0.01f), 1.0f);

        switch (angleSmooth.get()) {
            case "Sigmoid" -> {
                // Smoothstep: ease in and out using RotationSmoother
                float eased = RotationSmoother.smoothStep(stepRatio);
                stepYaw = MathHelper.clamp(yawDiff * eased, -maxStep, maxStep);
                stepPitch = MathHelper.clamp(pitchDiff * eased, -maxStep, maxStep);
            }
            case "Interpolation" -> {
                // Constant lerp factor
                float factor = Math.min(1.0f, speedMul * currentRotationSpeed * 0.01f);
                stepYaw = MathHelper.clamp(yawDiff * factor, -maxStep, maxStep);
                stepPitch = MathHelper.clamp(pitchDiff * factor, -maxStep, maxStep);
            }
            case "Acceleration" -> {
                // Quadratic ease-in: start slow, accelerate (stepRatio = 0→1)
                float eased = stepRatio * stepRatio;
                stepYaw = MathHelper.clamp(yawDiff * eased, -maxStep, maxStep);
                stepPitch = MathHelper.clamp(pitchDiff * eased, -maxStep, maxStep);
            }
            case "AI" -> {
                // Smooth with random micro-adjustments
                float noise = (rng.nextFloat() - 0.5f) * 0.15f;
                float factor = MathHelper.clamp(stepRatio + noise, 0.0f, 1.0f);
                stepYaw = MathHelper.clamp(yawDiff * factor, -maxStep, maxStep);
                stepPitch = MathHelper.clamp(pitchDiff * factor, -maxStep, maxStep);
            }
            default -> { // Linear
                stepYaw = MathHelper.clamp(yawDiff, -maxStep, maxStep);
                stepPitch = MathHelper.clamp(pitchDiff, -maxStep, maxStep);
            }
        }

        Rotation stepped = new Rotation(
            from.yaw() + stepYaw,
            MathHelper.clamp(from.pitch() + stepPitch, -90f, 90f)
        );

        // ─── Overshoot trigger ─────────────────────────────────────────────
        if (remaining < 3.0f && remaining > 0.01f && rng.nextFloat() < 0.05f) {
            overshooting = true;
            overshootTicks = 0;
            overshootYawOffset = (rng.nextFloat() - 0.5f) * 2f * 0.8f;
            overshootPitchOffset = (rng.nextFloat() - 0.5f) * 2f * 0.3f;
            stepped = new Rotation(
                from.yaw() + MathHelper.clamp(yawDiff + overshootYawOffset, -maxStep * 1.5f, maxStep * 1.5f),
                MathHelper.clamp(from.pitch() + MathHelper.clamp(pitchDiff + overshootPitchOffset, -maxStep * 1.5f, maxStep * 1.5f), -90f, 90f)
            );
        }

        return stepped;
    }

    private void randomizeRotationSpeed() {
        double min = rotationSpeedMin.get();
        double max = rotationSpeedMax.get();
        currentRotationSpeed = (float) (min + rng.nextDouble() * (max - min));
    }

    // --- AutoBlock ---

    private boolean wasBlocking;
    private int unblockTicks;

    private void handleAutoBlock(MinecraftClient client) {
        String mode = autoBlock.get();
        if ("Off".equals(mode)) {
            if (wasBlocking) {
                client.options.useKey.setPressed(false);
                wasBlocking = false;
            }
            return;
        }

        if ("Fake".equals(mode)) return;

        boolean hasShield = client.player.getMainHandStack().isOf(Items.SHIELD);
        boolean holdingUse = client.options.useKey.isPressed();
        boolean inRange = target != null && client.player.distanceTo(target) <= range.get() + 1.0;

        if (!hasShield || !inRange) {
            if (wasBlocking) {
                client.options.useKey.setPressed(false);
                wasBlocking = false;
            }
            return;
        }

        if (unblockTicks > 0) {
            unblockTicks--;
            if (wasBlocking) {
                client.options.useKey.setPressed(false);
                wasBlocking = false;
            }
            return;
        }

        if ("Vanilla".equals(mode)) {
            if (!wasBlocking && !client.player.isUsingItem()) {
                client.options.useKey.setPressed(true);
                wasBlocking = true;
            }
            return;
        }

        // Basic: respond to player's actual input
        if (holdingUse && !wasBlocking && !client.player.isUsingItem()) {
            client.options.useKey.setPressed(true);
            wasBlocking = true;
        } else if (!holdingUse && wasBlocking) {
            client.options.useKey.setPressed(false);
            wasBlocking = false;
        }
    }

    private void unblockForAttack(MinecraftClient client) {
        if (wasBlocking) {
            client.options.useKey.setPressed(false);
            wasBlocking = false;
            unblockTicks = 1 + rng.nextInt(3);
        }
        AutoBlockModule abm = AutoBlockModule.getInstance();
        if (abm != null && abm.enabled()) abm.onAttack();
    }

    private void reblockAfterAttack(MinecraftClient client) {
        if (client.options.useKey.isPressed()) {
            unblockTicks = 0;
            handleAutoBlock(client);
        }
        // If AutoBlockModule is enabled, let it decide whether to reblock
    }

    // --- Attacking ---

    private boolean canAttack() {
        long now = System.currentTimeMillis();
        return now >= nextAttackTime;
    }

    private boolean shouldCrit(MinecraftClient client) {
        String mode = criticals.get();
        if ("Ignore".equals(mode)) return false;
        return canCrit(client);
    }

    private boolean canCrit(MinecraftClient client) {
        return !client.player.isOnGround() && client.player.getVelocity().y < 0
            && !client.player.isInLava() && !client.player.isTouchingWater();
    }

    private void attackTarget(MinecraftClient client) {
        String sMode = swingMode.get();
        if ("Pre".equals(sMode)) {
            client.player.swingHand(Hand.MAIN_HAND);
        }
        client.interactionManager.attackEntity(client.player, target);
        if ("Post".equals(sMode) && !noSwing.get()) {
            client.player.swingHand(Hand.MAIN_HAND);
        }
        nextAttackTime = System.currentTimeMillis() + calculateNextDelay(client);
    }

    private long calculateNextDelay(MinecraftClient client) {
        // Clicker override: if target is exiting range, attack slightly faster
        if (ignoreWhenExitingRange.get() && target != null
            && target.hurtTime <= 7
            && client.player.distanceTo(target) > range.get() * 0.85) {
            return 150 + rng.nextInt(150);
        }

        // Clicker override: slightly faster on shield break
        if (ignoreOnShieldBreak.get() && target instanceof PlayerEntity p
            && p.isBlocking() && p.getActiveItem().isOf(Items.SHIELD)) {
            return 150 + rng.nextInt(150);
        }

        double targetCps = minCps.get() + (maxCps.get() - minCps.get()) * rng.nextDouble();
        if (targetCps < 1.0) targetCps = 1.0;
        double base = 1000.0 / targetCps;

        double variance = base * (0.25 + rng.nextDouble() * 0.25);
        double gauss = variance * Math.sqrt(-2.0 * Math.log(rng.nextDouble()))
            * Math.cos(2.0 * Math.PI * rng.nextDouble());
        long delay = (long)(base + gauss);

        if (rng.nextDouble() < 0.18) {
            delay += (long)(base * (1.8 + rng.nextDouble() * 2.5));
        }

        // Human reaction time jitter (30-100ms) — adds natural delay after cooldown
        delay += 30 + rng.nextInt(71);

        return Math.max(1, Math.min(delay, (long)(base * 3.5)));
    }

    // --- Visuals ---

    // --- Range Indicator ---

    private static float[] circleCos;
    private static float[] circleSin;
    private static final int SEGMENTS = 48;

    private static void ensureCircleTables() {
        if (circleCos != null) return;
        circleCos = new float[SEGMENTS + 1];
        circleSin = new float[SEGMENTS + 1];
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = i * 2 * Math.PI / SEGMENTS;
            circleCos[i] = (float) Math.cos(angle);
            circleSin[i] = (float) Math.sin(angle);
        }
    }

    private void onWorldRender(WorldRenderContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();

        RotationManager.frame();

        if (!enabled()) return;
        if (client.player == null || client.world == null) return;
        ensureCircleTables();

        if (rangeIndicator.get()) {
            renderRangeIndicator(ctx, client, range.get(), rangeIndicatorOpacity.get().floatValue());
        }
        if (scanIndicator.get()) {
            double scanRange = range.get() + scanExtraRange.get();
            renderRangeIndicator(ctx, client, scanRange, scanIndicatorOpacity.get().floatValue());
        }

        if (targetCircle.get() && target != null) {
            renderTargetCircle(ctx, client);
        }
    }

    private void renderRangeIndicator(WorldRenderContext ctx, MinecraftClient client, double radius, float opacity) {
        Vec3d cameraPos = client.gameRenderer.getCamera().getPos();
        double px = Math.floor(client.player.getX()) + 0.5 - cameraPos.x;
        double py = Math.floor(client.player.getY()) - cameraPos.y;
        double pz = Math.floor(client.player.getZ()) + 0.5 - cameraPos.z;

        int accent = ThemeManager.accent();
        float r = ((accent >> 16) & 0xFF) / 255.0f;
        float g = ((accent >> 8) & 0xFF) / 255.0f;
        float b = (accent & 0xFF) / 255.0f;

        MatrixStack matrices = ctx.matrices();
        matrices.push();
        matrices.translate(px, py, pz);

        VertexConsumerProvider vcp = ctx.consumers();
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        VertexConsumer lineConsumer = vcp.getBuffer(RenderLayer.LINES);
        for (int i = 0; i <= SEGMENTS; i++) {
            int next = (i + 1) % (SEGMENTS + 1);
            lineConsumer.vertex(matrix, (float) (radius * circleCos[i]), 0f, (float) (radius * circleSin[i])).color(r, g, b, opacity).normal(0f, 1f, 0f);
            lineConsumer.vertex(matrix, (float) (radius * circleCos[next]), 0f, (float) (radius * circleSin[next])).color(r, g, b, opacity).normal(0f, 1f, 0f);
        }

        matrices.pop();
    }

    private void renderTargetCircle(WorldRenderContext ctx, MinecraftClient client) {
        Box box = target.getBoundingBox();
        Vec3d cameraPos = client.gameRenderer.getCamera().getPos();

        int accent = ThemeManager.accent();
        int accent2 = ThemeManager.accent2();
        float r1 = ((accent >> 16) & 0xFF) / 255.0f;
        float g1 = ((accent >> 8) & 0xFF) / 255.0f;
        float b1 = (accent & 0xFF) / 255.0f;
        float r2 = ((accent2 >> 16) & 0xFF) / 255.0f;
        float g2 = ((accent2 >> 8) & 0xFF) / 255.0f;
        float b2 = (accent2 & 0xFF) / 255.0f;

        double cx = box.getCenter().x - cameraPos.x;
        double cz = box.getCenter().z - cameraPos.z;
        double radius = Math.max(box.getLengthX(), box.getLengthZ()) * 0.5 + 0.3;
        double height = box.getLengthY();
        if (height < 0.5) height = 1.8;

        targetCircleTime += 0.035f;
        double verticalOffset = (Math.sin(targetCircleTime) * 0.5 + 0.5) * height;

        MatrixStack matrices = ctx.matrices();
        VertexConsumerProvider vcp = ctx.consumers();
        Matrix4f matrix;

        GL11.glDisable(GL11.GL_DEPTH_TEST);

        // Outer glow ring
        VertexConsumer glowConsumer = vcp.getBuffer(RenderLayer.LINES);
        matrices.push();
        matrices.translate(cx, box.minY - cameraPos.y + verticalOffset, cz);
        matrix = matrices.peek().getPositionMatrix();
        double glowRadius = radius + 0.15;
        for (int i = 0; i <= SEGMENTS; i++) {
            int next = (i + 1) % (SEGMENTS + 1);
            glowConsumer.vertex(matrix, (float)(glowRadius * circleCos[i]), 0f, (float)(glowRadius * circleSin[i])).color(r2, g2, b2, 0.25f).normal(0f, 1f, 0f);
            glowConsumer.vertex(matrix, (float)(glowRadius * circleCos[next]), 0f, (float)(glowRadius * circleSin[next])).color(r2, g2, b2, 0.25f).normal(0f, 1f, 0f);
        }
        matrices.pop();

        // Main ring
        VertexConsumer mainConsumer = vcp.getBuffer(RenderLayer.LINES);
        matrices.push();
        matrices.translate(cx, box.minY - cameraPos.y + verticalOffset, cz);
        matrix = matrices.peek().getPositionMatrix();
        float mainAlpha = circleOpacity.get().floatValue();
        for (int i = 0; i <= SEGMENTS; i++) {
            int next = (i + 1) % (SEGMENTS + 1);
            mainConsumer.vertex(matrix, (float)(radius * circleCos[i]), 0f, (float)(radius * circleSin[i])).color(r1, g1, b1, mainAlpha).normal(0f, 1f, 0f);
            mainConsumer.vertex(matrix, (float)(radius * circleCos[next]), 0f, (float)(radius * circleSin[next])).color(r1, g1, b1, mainAlpha).normal(0f, 1f, 0f);
        }
        matrices.pop();

        GL11.glEnable(GL11.GL_DEPTH_TEST);
    }
}
