package com.astraclient.module.impl.world;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.ModeSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.module.setting.TextSetting;
import com.astraclient.module.impl.combat.Rotation;
import com.astraclient.module.impl.combat.RotationSmoother;
import com.astraclient.module.impl.player.AutoToolModule;
import com.astraclient.pathfinding.PathFinder;
import com.astraclient.rotation.RotationManager;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CocoaBlock;
import net.minecraft.block.CropBlock;
import net.minecraft.block.NetherWartBlock;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Property;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;

import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

public final class NukerModule extends Module {

    // ─── Mode ──────────────────────────────────────────────────────────
    private final ModeSetting mode = setting(new ModeSetting("Mode", "Legit",
        new String[]{"Legit", "Instant"}, "Mining mode selection"));

    // ─── Area ──────────────────────────────────────────────────────────
    private final ModeSetting areaMode = setting(new ModeSetting("Area Mode", "Surround",
        new String[]{"Surround", "Floor"}, "Area shape for block scanning"));
    private final ModeSetting sortMode = setting(new ModeSetting("Sort", "Normal",
        new String[]{"Normal", "Top to Bottom", "Bottom to Top"}, "Block sorting order for mining"));

    // ─── Range ─────────────────────────────────────────────────────────
    private final NumberSetting range = setting(new NumberSetting("Range", 5.0, 1.0, 8.0, 0.5, "Maximum distance to target blocks"));
    private final NumberSetting wallRange = setting(new NumberSetting("Wall Range", 0.0, 0.0, 6.0, 0.5, "Maximum distance through walls (0 = don't mine through walls)"));

    // ─── Legit ─────────────────────────────────────────────────────────
    private final BoolSetting forceImmediateBreak = setting(new BoolSetting("Force Immediate Break", false, "Instantly breaks blocks without mining"));
    private final BoolSetting holdClick = setting(new BoolSetting("Hold Click", true, "Holds attack key while mining"));
    private final BoolSetting ignoreOpenInventory = setting(new BoolSetting("Ignore Open Inventory", false, "Continues mining with inventory open"));
    private final IntSetting switchDelay = setting(new IntSetting("Switch Delay", 0, 0, 20, "Tick delay before switching targets"));
    private final NumberSetting delayMin = setting(new NumberSetting("Delay Min", 70.0, 0.0, 1000.0, 10.0, "Minimum ms delay before mining the next block"));
    private final NumberSetting delayMax = setting(new NumberSetting("Delay Max", 70.0, 0.0, 1000.0, 10.0, "Maximum ms delay before mining the next block"));

    // ─── Instant ───────────────────────────────────────────────────────
    private final IntSetting minBps = setting(new IntSetting("Min Blocks Per Second", 40, 1, 200, "Minimum blocks broken per second"));
    private final IntSetting maxBps = setting(new IntSetting("Max Blocks Per Second", 50, 1, 200, "Maximum blocks broken per second"));
    private final BoolSetting doNotStop = setting(new BoolSetting("Do Not Stop", false, "Continues mining even without targets"));

    // ─── Filter ────────────────────────────────────────────────────────
    private final ModeSetting filterMode = setting(new ModeSetting("Filter", "Whitelist",
        new String[]{"Whitelist", "Blacklist"}, "Filter mode for block selection"));
    private final TextSetting blocksList = setting(new TextSetting("Blocks",
        "",
        "Comma-separated block name list"));
    private final BoolSetting onlyFullyGrown = setting(new BoolSetting("Only Fully Grown", false, "Only mines fully grown crops"));
    private final BoolSetting swing = setting(new BoolSetting("Swing", true, "Plays hand swing animation when mining"));

    // ─── Floor ─────────────────────────────────────────────────────────
    private final BoolSetting ignoreFloor = setting(new BoolSetting("Ignore Floor", false, "Ignores blocks at the player's feet level"));
    private final BoolSetting ignoreStanding = setting(new BoolSetting("Ignore Standing", false, "Doesn't mine the block you're standing on until all others are mined"));

    // ─── Gen Mode ──────────────────────────────────────────────────────
    public final BoolSetting genMode = setting(new BoolSetting("GenMode", false, "Enables auto-whitelist for valuable blocks, shown in a separate filter"));
    public final BoolSetting genLock = setting(new BoolSetting("Gen Lock", true, "Targets valuable blocks in Gen Servers"));
    public final TextSetting genBlocks = setting(new TextSetting("Gen Blocks",
        "netherite_block,crying_obsidian,stripped_oak_log,stripped_oak_wood,"
        + "iron_block,raw_iron_block,raw_gold_block,gold_block,"
        + "diamond_block,emerald_block,lapis_block,redstone_block,smooth_stone,"
        + "coal_ore,coal_block",
        "Comma-separated block names for GenMode auto-whitelist"));

    // ─── Visual ────────────────────────────────────────────────────────
    private final BoolSetting blockOverlay = setting(new BoolSetting("Block Overlay", true, "Shows overlay on targeted blocks"));

    // ─── Auto Tool ──────────────────────────────────────────────────────
    private final BoolSetting autoTool = setting(new BoolSetting("Auto Tool", true, "Automatically switch to the best tool for the block"));

    // ─── Abandon Block ──────────────────────────────────────────────────
    private final NumberSetting abandonBlock = setting(new NumberSetting("Abandon Block", 0.0, 0.0, 10000.0, 100.0, "Milliseconds before abandoning a block (0 = disabled)"));

    // ─── Auto-Scan & Movement ──────────────────────────────────────────
    private final BoolSetting autoScan = setting(new BoolSetting("Auto Scan", false, "Scan for blocks up to 100 blocks away"));
    private final IntSetting scanRange = setting(new IntSetting("Scan Range", 30, 1, 100, "Auto-scan range in blocks"));
    private final BoolSetting movement = setting(new BoolSetting("Movement", false, "Automatically pathfind toward detected blocks (requires Auto Scan)"));
    private final BoolSetting noSprintJump = setting(new BoolSetting("No Sprint Jump", true, "Disables sprinting and jumping while pathfinding"));
    private final BoolSetting avoidHazards = setting(new BoolSetting("Avoid Hazards", true, "Avoid lava, fire, cobwebs, and other hazards when pathfinding"));
    private final BoolSetting renderPathfinding = setting(new BoolSetting("Render Pathfinding", true, "Show pathfinding overlay on screen"));

    // ─── Closest Rotation ──────────────────────────────────────────────
    private final ModeSetting closestMode = setting(new ModeSetting("Closest Rotation", "Off",
        new String[]{"Off", "Normal", "Lock"}, "Block selection mode: Off=select nearest, Normal=follow closest to rotation, Lock=lock onto closest rotation block"));
    private final NumberSetting rotationDistanceThreshold = setting(new NumberSetting("Rotation Distance Threshold", 0.0, 0.0, 180.0, 1.0, "Max angle to begin mining block (0 = disabled)"));
    private final BoolSetting packetMine = setting(new BoolSetting("PacketMine", true, "Mines blocks via packets without requiring crosshair on the block"));
    private boolean lockAcquired;

    // ─── Kinematic Rotation State ──────────────────────────────────────────
    private float jitterYaw;
    private float jitterPitch;
    private boolean overshooting;
    private int overshootTicks;
    private float overshootYawOffset;
    private float overshootPitchOffset;
    private float microJitterYaw;
    private float microJitterPitch;

    // ─── Rotation Speed ────────────────────────────────────────────────
    private final NumberSetting minRotationSpeed = setting(new NumberSetting("Min Rotation Speed", 30.0, 1.0, 100.0, 1.0, "Minimum rotation speed (1 = slow, 100 = instant)"));
    private final NumberSetting maxRotationSpeed = setting(new NumberSetting("Max Rotation Speed", 60.0, 1.0, 100.0, 1.0, "Maximum rotation speed (1 = slow, 100 = instant)"));

    private final NumberSetting rotationRandomization = setting(new NumberSetting("Rotation Randomization", 0.0, 0.0, 0.5, 0.05, "Random offset applied to aim point"));

    private final NumberSetting humanization = setting(new NumberSetting("Humanization", 0.0, 0.0, 5.0, 0.1, "Random yaw/pitch jitter applied on each rotation tick"));

    private final ModeSetting rotationMode = setting(new ModeSetting("Rotation", "ForceLook",
        new String[]{"ForceLook", "Silent", "Off"}, "Rotation mode for block targeting"));

    // ─── State ─────────────────────────────────────────────────────────
    private BlockPos currentTarget;
    private BlockPos lastTarget;
    private int switchTimer;
    private int targetSwitchCooldown;
    private boolean registered;
    private final Random rng = new Random();
    private long lastFrameTime;
    private long lastPacketTime;

    // ─── Wall Mining State ─────────────────────────────────────────────
    private BlockPos wallMiningPos;
    private int wallMiningStage;
    private long wallMiningNextPacketTime;

    private Rotation currentRotation;
    private float currentRotationSpeed;
    private int speedRefreshTimer;
    private float currentRandX;
    private float currentRandY;
    private float currentRandZ;
    private long blockStartTime;

    private float prevBreakProgress;
    private long nextBreakTime;
    private long nextClickTime;
    private long nextMineTime;
    private Vec3d cachedHitOffset;
    private long nextHesitationEnd;
    private boolean hesitating;
    private long lastObstacleJumpTime;
    private long jumpHoldUntil;
    private long lastSprintJumpTime;
    private int sprintJumpCooldownTicks;
    private long lastStrafeSwitch;
    private float smoothYaw;
    private long lastYawUpdate;

    // ─── Pathfinding State ─────────────────────────────────────────────
    private List<BlockPos> path;
    private int pathIndex;
    private int pathRecalcTimer;
    private long nextStrafeSwitch;
    private boolean strafeLeft;
    private boolean strafeRight;
    private boolean strafeActive;
    private BlockPos movementTarget;
    private Vec3d lastStuckPos;
    private int stuckTicks;
    private int maxJumpHeight;

    // ─── Cached renders (updated per tick, not per frame) ──────────────
    private BlockPos cachedPreviewTarget;
    private BlockPos cachedNextTarget;

    // Tracks mode changes to clear stale selections
    private String previousClosestMode;

    public NukerModule() {
        super("Nuker", "Mines whitelisted/blacklisted blocks around the player.", Category.WORLD);
        genLock.setVisibilityCondition(() -> genMode.get());
    }

    @Override
    public void onEnable(MinecraftClient client) {
        if (!registered) {
            WorldRenderEvents.BEFORE_DEBUG_RENDER.register(this::onWorldRender);
            registered = true;
        }
        currentTarget = null;
        previousClosestMode = closestMode.get();
        lastTarget = null;
        switchTimer = 0;
        targetSwitchCooldown = 0;
        lockAcquired = false;
        blockStartTime = System.currentTimeMillis();
        nextBreakTime = 0;
        nextClickTime = 0;
        nextMineTime = 0;
        wallMiningPos = null;
        wallMiningStage = 0;
        wallMiningNextPacketTime = 0;
        currentRotation = client.player != null
            ? new Rotation(client.player.getYaw(), client.player.getPitch())
            : Rotation.ZERO;
        randomizeRotationSpeed();
        speedRefreshTimer = 5;
        currentRandX = 0;
        currentRandY = 0;
        currentRandZ = 0;
        jitterYaw = 0;
        jitterPitch = 0;
        cachedHitOffset = null;
        nextHesitationEnd = 0;
        hesitating = false;
        lastObstacleJumpTime = 0;
        jumpHoldUntil = 0;
        lastSprintJumpTime = 0;
        sprintJumpCooldownTicks = 0;
        lastStrafeSwitch = 0;
        smoothYaw = client.player != null ? client.player.getYaw() : 0;
        lastYawUpdate = System.currentTimeMillis();
        path = null;
        pathIndex = 0;
        pathRecalcTimer = 0;
        movementTarget = null;
        lastStuckPos = null;
        stuckTicks = 0;
        maxJumpHeight = 1;
        cachedPreviewTarget = null;
        cachedNextTarget = null;
    }

    @Override
    public void onDisable(MinecraftClient client) {
        client.options.attackKey.setPressed(false);
        cancelCurrent(client);
        currentTarget = null;
        lastTarget = null;
        lockAcquired = false;
        targetSwitchCooldown = 0;
        jitterYaw = 0;
        jitterPitch = 0;
        path = null;
        movementTarget = null;
        lastStuckPos = null;
        stuckTicks = 0;
        releaseMovementKeys(client);
        RotationManager.clear(this);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null || client.interactionManager == null) {
            return;
        }

        if (speedRefreshTimer-- <= 0) {
            speedRefreshTimer = 5;
            randomizeRotationSpeed();
        }

        RotationManager.tick();
        RotationManager.register();

        boolean canMine = ignoreOpenInventory.get() || client.currentScreen == null;

        if ("Instant".equals(mode.get())) {
            if (canMine) {
                tickInstant(client);
                client.options.attackKey.setPressed(false);
            }
        } else {
            tickLegit(client, canMine);
            updateRotation(client);
        }

        if (!"Instant".equals(mode.get())) {
            if (canMine) {
                if ((packetMine.get() || "Off".equals(rotationMode.get())) && currentTarget != null) {
                    breakTarget(client, currentTarget);
                    client.options.attackKey.setPressed(false);
                } else {
                    boolean withinThreshold = currentTarget != null && isWithinRotationThreshold(client, currentTarget);
                    if (holdClick.get()) {
                        client.options.attackKey.setPressed(currentTarget != null);
                    } else {
                        client.options.attackKey.setPressed(withinThreshold);
                    }
                }
            } else {
                client.options.attackKey.setPressed(false);
            }
        }

        tickAutoMovement(client);

        // Update cached render targets once per tick (not per frame)
        if (blockOverlay.get()) {
            if (currentTarget != null) {
                cachedNextTarget = findNextTarget(client);
            } else if (!closestMode.is("Off")) {
                cachedPreviewTarget = findNearestBlock(client);
            } else {
                cachedNextTarget = null;
                cachedPreviewTarget = null;
            }
        }
    }

    // ─── Auto-Scan & Movement ──────────────────────────────────────────

    private boolean canReachTarget(MinecraftClient client, BlockPos target) {
        Vec3d eye = client.player.getEyePos();
        Vec3d center = target.toCenterPos();
        double dist = eye.distanceTo(center);
        if (dist <= range.get()) {
            if (client.world.raycast(new RaycastContext(eye, center,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, client.player))
                .getType() == HitResult.Type.MISS) {
                return true;
            }
            if (dist <= wallRange.get()) return true;
        }
        return false;
    }

    private void tickAutoMovement(MinecraftClient client) {
        if (!autoScan.get() || !movement.get()) {
            if (path != null) {
                path = null;
                releaseMovementKeys(client);
            }
            return;
        }
        if (client.player == null || client.world == null) return;

        // Pause movement while mining the current target block
        if (currentTarget != null && canReachTarget(client, currentTarget)) {
            if (path != null) {
                path = null;
                releaseMovementKeys(client);
            }
            movementTarget = null;
            pathRecalcTimer = 0;
            return;
        }

        maxJumpHeight = PathFinder.getJumpBlockHeight(client.player);

        // Decrement recalc timer
        if (pathRecalcTimer > 0) pathRecalcTimer--;

        // Check if we reached the movement target
        if (movementTarget != null && canReachTarget(client, movementTarget)) {
            path = null;
            releaseMovementKeys(client);
            movementTarget = null;
        }

        // Stuck detection: force recalc + jump if player hasn't moved horizontally for 10 ticks
        Vec3d feet = client.player.getBoundingBox().getCenter();
        if (lastStuckPos != null) {
            double horizMoved = Math.sqrt(
                (feet.x - lastStuckPos.x) * (feet.x - lastStuckPos.x) +
                (feet.z - lastStuckPos.z) * (feet.z - lastStuckPos.z)
            );
            if (horizMoved < 0.1) {
                stuckTicks++;
                if (stuckTicks > 10 && movementTarget != null) {
                    pathRecalcTimer = 0;
                    path = null;
                    if (client.player.isOnGround() && client.player.horizontalCollision) {
                        client.options.jumpKey.setPressed(true);
                        jumpHoldUntil = System.currentTimeMillis() + 50 + rng.nextInt(100);
                    }
                    stuckTicks = 0;
                }
            } else {
                stuckTicks = 0;
            }
        }
        lastStuckPos = feet;

        // Walk every tick: follow existing path or walk directly toward target
        if (path != null && pathIndex < path.size()) {
            followPath(client);
        } else if (movementTarget != null) {
            moveDirectly(client, movementTarget);
        }

        // Only rescan when timer expires
        if (pathRecalcTimer > 0) return;
        pathRecalcTimer = 15 + rng.nextInt(10);

        List<BlockPos> targets = scanBlocksAuto(client);
        if (targets.isEmpty()) {
            if (path != null) {
                path = null;
                releaseMovementKeys(client);
            }
            movementTarget = null;
            return;
        }

        // If any target is already reachable, skip pathfinding — the mining logic handles it
        for (BlockPos t : targets) {
            if (canReachTarget(client, t)) {
                if (path != null) {
                    path = null;
                    releaseMovementKeys(client);
                }
                movementTarget = null;
                return;
            }
        }

        // Prefer the block currently being mined as movement target
        if (currentTarget != null && targets.contains(currentTarget)) {
            movementTarget = currentTarget;
        } else {
            movementTarget = targets.get(0);
        }

        BlockPos start = PathFinder.findStandable(client.world, client.player.getBlockPos());
        if (start == null) start = client.player.getBlockPos();

        path = PathFinder.findPath(client.world, start, movementTarget, 5000, maxJumpHeight, avoidHazards.get());
        pathIndex = 0;

        if (path == null || path.isEmpty()) {
            moveDirectly(client, movementTarget);
            return;
        }

        followPath(client);
    }

    private void followPath(MinecraftClient client) {
        if (path == null || pathIndex >= path.size()) {
            releaseMovementKeys(client);
            return;
        }

        BlockPos target = path.get(pathIndex);
        Vec3d targetCenter = new Vec3d(target.getX() + 0.5, target.getY() + 1.0, target.getZ() + 0.5);
        Vec3d playerCenter = client.player.getBoundingBox().getCenter();
        Vec3d delta = targetCenter.subtract(playerCenter);
        double distance = Math.sqrt(delta.x * delta.x + delta.z * delta.z);

        if (distance < 2.0) {
            pathIndex++;
            if (pathIndex >= path.size()) {
                releaseMovementKeys(client);
                return;
            }
            target = path.get(pathIndex);
            targetCenter = new Vec3d(target.getX() + 0.5, target.getY() + 1.0, target.getZ() + 0.5);
            delta = targetCenter.subtract(client.player.getBoundingBox().getCenter());
        }

        // Look-ahead: rotate toward next-next waypoint when close to current (same as FollowModule)
        float targetYaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        if (distance < 1.5 && pathIndex + 1 < path.size()) {
            BlockPos nextWp = path.get(pathIndex + 1);
            Vec3d nextCenter = new Vec3d(nextWp.getX() + 0.5, nextWp.getY() + 1.0, nextWp.getZ() + 0.5);
            Vec3d lookDelta = nextCenter.subtract(client.player.getBoundingBox().getCenter());
            targetYaw = (float) Math.toDegrees(Math.atan2(-lookDelta.x, lookDelta.z));
        }
        smoothPathYaw(targetYaw);

        client.options.forwardKey.setPressed(true);
        if (!noSprintJump.get()) {
            client.options.sprintKey.setPressed(true);
        }

        long now = System.currentTimeMillis();
        if (!noSprintJump.get()) {
            boolean needsJump = target.getY() > client.player.getBlockPos().getY() + 1;
            boolean stuckAtWall = client.player.horizontalCollision && client.player.isOnGround();
            boolean stuckLowSpeed = client.player.isOnGround() && !client.player.isTouchingWater()
                && Math.sqrt(
                    client.player.getVelocity().x * client.player.getVelocity().x +
                    client.player.getVelocity().z * client.player.getVelocity().z
                ) < 0.05;
            boolean gapAhead = client.player.isOnGround() && PathFinder.isGapAhead(client.world,
                client.player.getBoundingBox().getCenter(), client.player.getYaw());

            boolean shouldJump = needsJump || stuckAtWall || stuckLowSpeed || gapAhead;

            if (shouldJump && client.player.isOnGround() && now > jumpHoldUntil) {
                long cooldown = 600 + rng.nextInt(400);
                if (now - lastObstacleJumpTime > cooldown && now > jumpHoldUntil) {
                    client.options.jumpKey.setPressed(true);
                    lastObstacleJumpTime = now;
                    jumpHoldUntil = now + 50 + rng.nextInt(100);
                }
            }
        }
        if (now > jumpHoldUntil) {
            client.options.jumpKey.setPressed(false);
        }

        updatePathStrafe(client);
    }

    private void moveDirectly(MinecraftClient client, BlockPos target) {
        Vec3d targetCenter = new Vec3d(target.getX() + 0.5, target.getY() + 1.0, target.getZ() + 0.5);
        Vec3d playerCenter = client.player.getBoundingBox().getCenter();
        Vec3d delta = targetCenter.subtract(playerCenter);
        double distance = Math.sqrt(delta.x * delta.x + delta.z * delta.z);

        if (distance < 2.0) {
            releaseMovementKeys(client);
            return;
        }

        float targetYaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        smoothPathYaw(targetYaw);

        client.options.forwardKey.setPressed(true);
        if (!noSprintJump.get()) {
            client.options.sprintKey.setPressed(true);
        }

        long now = System.currentTimeMillis();
        if (!noSprintJump.get()) {
            boolean needsJump = target.getY() > client.player.getBlockPos().getY() + 1;
            boolean stuckAtWall = client.player.horizontalCollision && client.player.isOnGround();
            boolean stuckLowSpeed = client.player.isOnGround() && !client.player.isTouchingWater()
                && Math.sqrt(
                    client.player.getVelocity().x * client.player.getVelocity().x +
                    client.player.getVelocity().z * client.player.getVelocity().z
                ) < 0.05;
            boolean gapAhead = client.player.isOnGround() && PathFinder.isGapAhead(client.world,
                client.player.getBoundingBox().getCenter(), client.player.getYaw());

            boolean shouldJump = needsJump || stuckAtWall || stuckLowSpeed || gapAhead;

            if (shouldJump && client.player.isOnGround() && now > jumpHoldUntil) {
                long cooldown = 600 + rng.nextInt(400);
                if (now - lastObstacleJumpTime > cooldown && now > jumpHoldUntil) {
                    client.options.jumpKey.setPressed(true);
                    lastObstacleJumpTime = now;
                    jumpHoldUntil = now + 50 + rng.nextInt(100);
                }
            }
        }
        if (now > jumpHoldUntil) {
            client.options.jumpKey.setPressed(false);
        }
    }

    private void smoothPathYaw(float targetYaw) {
        long now = System.currentTimeMillis();
        long dt = now - lastYawUpdate;
        lastYawUpdate = now;

        float diff = MathHelper.wrapDegrees(targetYaw - smoothYaw);
        float absDiff = Math.abs(diff);

        float baseSpeed = Math.min(6.0f, dt / 16f * 6.0f);

        // Ease out when close to target for smoother settling
        float factor = 1.0f;
        if (absDiff < 15.0f) {
            float t = absDiff / 15.0f;
            factor = RotationSmoother.smoothStep(t);
        }

        float speed = baseSpeed * Math.max(factor, 0.1f);
        if (absDiff < speed) {
            smoothYaw = targetYaw;
        } else {
            smoothYaw += Math.signum(diff) * speed;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            client.player.setYaw(smoothYaw);
        }
    }

    private void updatePathStrafe(MinecraftClient client) {
        long now = System.currentTimeMillis();
        if (now > lastStrafeSwitch) {
            int action = rng.nextInt(4);
            if (action == 0) {
                strafeLeft = false;
                strafeRight = false;
            } else if (action == 1) {
                strafeLeft = true;
                strafeRight = false;
            } else if (action == 2) {
                strafeLeft = false;
                strafeRight = true;
            } else {
                strafeLeft = rng.nextBoolean();
                strafeRight = !strafeLeft;
            }
            lastStrafeSwitch = now + 500 + rng.nextInt(2500);
        }
        client.options.leftKey.setPressed(strafeLeft);
        client.options.rightKey.setPressed(strafeRight);
    }

    private void releaseMovementKeys(MinecraftClient client) {
        client.options.forwardKey.setPressed(false);
        client.options.sprintKey.setPressed(false);
        client.options.jumpKey.setPressed(false);
        client.options.leftKey.setPressed(false);
        client.options.rightKey.setPressed(false);
        strafeLeft = false;
        strafeRight = false;
        strafeActive = false;
    }

    private List<BlockPos> scanBlocksAuto(MinecraftClient client) {
        Set<String> genNames = genMode.get() ? parseGenBlockList() : new HashSet<>();
        int r = scanRange.get();
        BlockPos center = client.player.getBlockPos();
        List<BlockPos> candidates = new ArrayList<>();

        for (int x = -r; x <= r; x++) {
            for (int y = -r / 2; y <= r / 2; y++) {
                for (int z = -r; z <= r; z++) {
                    BlockPos pos = center.add(x, y, z);
                    BlockState state = client.world.getBlockState(pos);
                    if (state.isAir()) continue;
                    boolean isGen = genNames.contains(blockKey(state));
                    if (!isGen && !isValidBlock(state)) continue;
                    if (onlyFullyGrown.get() && !isFullyGrown(state)) continue;
                    if (ignoreFloor.get() && pos.getY() == center.getY() - 1) continue;
                    if (ignoreStanding.get() && pos.equals(client.player.getBlockPos())) continue;
                    candidates.add(pos);
                }
            }
        }

        Vec3d playerCenter = client.player.getBoundingBox().getCenter();
        candidates.sort(Comparator.comparingDouble(p -> playerCenter.squaredDistanceTo(p.toCenterPos())));
        return candidates;
    }

    // ─── World Render ──────────────────────────────────────────────────

    private void onWorldRender(WorldRenderContext ctx) {
        if (!enabled()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        updateRotation(client);

        if (blockOverlay.get()) {
            if (currentTarget != null) {
                renderBlockOverlay(ctx, currentTarget, 0x3377EE);
                if (cachedNextTarget != null) {
                    renderBlockOverlay(ctx, cachedNextTarget, 0x0033AA);
                }
            } else if (!closestMode.is("Off") && cachedPreviewTarget != null) {
                renderBlockOverlay(ctx, cachedPreviewTarget, 0x3377EE);
            }
        }

        if ((renderPathfinding.get() || (autoScan.get() && movement.get())) && path != null && !path.isEmpty()) {
            renderPathOverlay(ctx, client);
        }
    }

    private void renderPathOverlay(WorldRenderContext ctx, MinecraftClient client) {
        Vec3d cameraPos = client.gameRenderer.getCamera().getPos();
        MatrixStack matrices = ctx.matrices();
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        VertexConsumerProvider vcp = ctx.consumers();
        if (vcp == null) return;

        VertexConsumer lineConsumer = vcp.getBuffer(RenderLayer.LINES);

        float lr = 0.0f, lg = 1.0f, lb = 0.0f;

        for (int i = 0; i < path.size(); i++) {
            BlockPos pos = path.get(i);
            double cx = pos.getX() + 0.5 - cameraPos.x;
            double cy = pos.getY() + 1.0 - cameraPos.y;
            double cz = pos.getZ() + 0.5 - cameraPos.z;

            if (i > 0) {
                BlockPos prev = path.get(i - 1);
                double px = prev.getX() + 0.5 - cameraPos.x;
                double py = prev.getY() + 1.0 - cameraPos.y;
                double pz = prev.getZ() + 0.5 - cameraPos.z;
                lineConsumer.vertex(matrix, (float) px, (float) py, (float) pz).color(lr, lg, lb, 0.8f).normal(0f, 1f, 0f);
                lineConsumer.vertex(matrix, (float) cx, (float) cy, (float) cz).color(lr, lg, lb, 0.8f).normal(0f, 1f, 0f);
            }
        }

        if (movementTarget != null) {
            renderBlockOverlay(ctx, movementTarget, 0x00FF00);
        }
    }

    // ─── FOV Packet Mining ─────────────────────────────────────────────

    private void tickFovMine(MinecraftClient client) {
        long now = System.currentTimeMillis();
        if (now < nextBreakTime) return;
        int bps = minBps.get() + rng.nextInt(maxBps.get() - minBps.get() + 1);
        nextBreakTime = now + Math.max(1, 1000 / bps);

        List<BlockPos> targets = scanBlocks(client);
        if (targets.isEmpty()) return;

        if (closestMode.is("Lock") && lockAcquired && currentTarget != null && targets.contains(currentTarget)) {
            BlockPos single = currentTarget;
            targets = new ArrayList<>();
            targets.add(single);
        }

        Vec3d eyes = client.player.getEyePos();
        Vec3d lookVec = client.player.getRotationVec(1.0f);
        double threshold = rotationDistanceThreshold.get();
        BlockPos mined = null;

        for (BlockPos pos : targets) {
            Vec3d toBlock = pos.toCenterPos().subtract(eyes).normalize();
            double angle = Math.acos(MathHelper.clamp(lookVec.dotProduct(toBlock), -1, 1));
            double angleDeg = Math.toDegrees(angle);
            if (threshold > 0 && angleDeg > threshold) continue;

            BlockState state = client.world.getBlockState(pos);
            if (state.calcBlockBreakingDelta(client.player, client.world, pos) < 1.0f) continue;

            client.interactionManager.breakBlock(pos);
            if (swing.get()) client.player.swingHand(Hand.MAIN_HAND);
            mined = pos;
        }

        if (mined != null) {
            currentTarget = mined;
            lockAcquired = closestMode.is("Lock");
            blockStartTime = now;
        }
    }

    // ─── Legit Mode ─────────────────────────────────────────────────────

    private void tickLegit(MinecraftClient client, boolean canMine) {
        if (currentTarget != null) {
            BlockState state = client.world.getBlockState(currentTarget);
            boolean isGen = isGenBlock(client, currentTarget);
            if (state.isAir() || (!isGen && !isValidBlock(state))) {
                cancelCurrent(client);
                nextMineTime = 0;
            } else {
                double abandon = abandonBlock.get();
                if (abandon > 0 && !isGen && System.currentTimeMillis() - blockStartTime > abandon) {
                    BlockPos abandoned = currentTarget;
                    cancelCurrent(client);
                    lastTarget = abandoned;
                    lockAcquired = false;
                    nextMineTime = 0;
                }
                if (currentTarget != null) {
                    // Still mining current block — don't search for new target
                    return;
                }
            }
        }

        if (nextMineTime > 0 && System.currentTimeMillis() < nextMineTime) return;

        BlockPos target = findTarget(client);
        if (target != null) {
            currentTarget = target;
            boolean isNew = !target.equals(lastTarget);
            if (isNew) {
                lastTarget = target;
                blockStartTime = System.currentTimeMillis();
                randomizeRotationSpeed();
                randomizeRotationOffset();
                cachedHitOffset = new Vec3d(
                    (rng.nextFloat() - 0.5f) * 0.6,
                    (rng.nextFloat() - 0.5f) * 0.3,
                    (rng.nextFloat() - 0.5f) * 0.6
                );
            }
        }
    }

    private void selectBestTool(MinecraftClient client, BlockState state) {
        if (!autoTool.get()) return;
        if (client.player.isCreative() || client.player.isSpectator()) return;

        ItemStack current = client.player.getMainHandStack();
        double currentScore = AutoToolModule.isTool(current) ? AutoToolModule.getScore(current, state, true, false, AutoToolModule.EnchantPreference.Fortune) : -1;
        int bestSlot = -1;
        double bestScore = -1;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            double score = AutoToolModule.getScore(stack, state, true, false, AutoToolModule.EnchantPreference.Fortune);
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }

        if (bestSlot == -1 || bestSlot == client.player.getInventory().getSelectedSlot()) return;
        if (bestScore <= currentScore) return;

        client.player.getInventory().setSelectedSlot(bestSlot);
        client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(bestSlot));
    }

    private void breakTarget(MinecraftClient client, BlockPos pos) {
        double dist = client.player.getEyePos().distanceTo(pos.toCenterPos());
        boolean canSee = canSeeBlock(client, pos);
        if (canSee) {
            if (dist > range.get()) return;
        } else {
            if (wallRange.get() <= 0) return;
            if (dist > wallRange.get()) return;
        }

        // humanization: random miss chance
        if (humanization.get() > 0 && rng.nextFloat() < Math.min(0.15f, humanization.get().floatValue() * 0.03f)) return;

        ClientPlayerInteractionManager interaction = client.interactionManager;
        BlockState state = client.world.getBlockState(pos);
        if (state.isAir()) return;

        selectBestTool(client, state);

        BlockHitResult hitResult = raytraceBlock(client, pos, state);
        Direction side;
        if (hitResult != null) {
            side = hitResult.getSide();
        } else {
            Vec3d blockCenter = pos.toCenterPos();
            Vec3d diff = blockCenter.subtract(client.player.getEyePos());
            side = Direction.getFacing((float) diff.x, (float) diff.y, (float) diff.z).getOpposite();
        }

        // Wall range blocks: send packets directly to bypass client-side reach check
        if (!canSee) {
            long now = System.currentTimeMillis();
            if (!pos.equals(wallMiningPos)) {
                wallMiningPos = pos;
                wallMiningStage = 0;
                wallMiningNextPacketTime = 0;
            }
            if (forceImmediateBreak.get() || state.calcBlockBreakingDelta(client.player, client.world, pos) >= 1.0f) {
                interaction.sendSequencedPacket(client.world, seq ->
                    new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.START_DESTROY_BLOCK, pos, side, seq));
                interaction.sendSequencedPacket(client.world, seq ->
                    new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK, pos, side, seq));
                wallMiningPos = null;
                wallMiningStage = 0;
                currentTarget = null;
                nextMineTime = now + getDelay();
            } else if (now >= wallMiningNextPacketTime) {
                interaction.sendSequencedPacket(client.world, seq ->
                    new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.START_DESTROY_BLOCK, pos, side, seq));
                wallMiningStage++;
                float breakSpeed = state.calcBlockBreakingDelta(client.player, client.world, pos);
                if (breakSpeed > 0) {
                    long breakMs = (long) (1000.0 / (breakSpeed * 20.0));
                    wallMiningNextPacketTime = now + Math.max(50, breakMs / 5);
                } else {
                    wallMiningNextPacketTime = now + 100;
                }
            }
            if (client.world.getBlockState(pos).isAir()) {
                interaction.sendSequencedPacket(client.world, seq ->
                    new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK, pos, side, seq));
                wallMiningPos = null;
                wallMiningStage = 0;
                currentTarget = null;
                nextMineTime = now + getDelay();
            }
            if (swing.get()) {
                client.player.swingHand(Hand.MAIN_HAND);
            }
            return;
        }

        if (forceImmediateBreak.get()) {
            interaction.breakBlock(pos);
            if (client.world.getBlockState(pos).isAir()) {
                currentTarget = null;
                nextMineTime = System.currentTimeMillis() + getDelay();
            }
        } else {
            if (!pos.equals(interaction.currentBreakingPos)) {
                interaction.attackBlock(pos, side);
            }
            if (interaction.blockBreakingCooldown <= 0) {
                interaction.updateBlockBreakingProgress(pos, side);
            }
            if (client.world.getBlockState(pos).isAir()) {
                currentTarget = null;
                nextMineTime = System.currentTimeMillis() + getDelay();
            }
        }
        if (swing.get()) {
            client.player.swingHand(Hand.MAIN_HAND);
        }
    }

    private long getDelay() {
        double min = delayMin.get();
        double max = delayMax.get();
        if (max < min) max = min;
        if (min >= max) return (long) min;
        return (long) (min + rng.nextDouble() * (max - min));
    }

    private void cancelCurrent(MinecraftClient client) {
        if (currentTarget != null && client.interactionManager != null) {
            client.interactionManager.cancelBlockBreaking();
        }
        currentTarget = null;
        wallMiningPos = null;
        wallMiningStage = 0;
    }

    // ─── Instant Mode ───────────────────────────────────────────────────

    private boolean isGenBlock(MinecraftClient client, BlockPos pos) {
        if (!genMode.get() || !genLock.get()) return false;
        Set<String> genNames = parseGenBlockList();
        return genNames.contains(blockKey(client.world.getBlockState(pos)));
    }

    private void tickInstant(MinecraftClient client) {
        long now = System.currentTimeMillis();
        double abandon = abandonBlock.get();
        if (abandon > 0 && currentTarget != null && now - blockStartTime > abandon) {
            lastTarget = currentTarget;
            lockAcquired = false;
            currentTarget = null;
        }

        // GenLock: keep mining current gen block until it breaks
        if (genLock.get() && genMode.get() && currentTarget != null) {
            BlockState curState = client.world.getBlockState(currentTarget);
            if (!curState.isAir()) {
                client.interactionManager.breakBlock(currentTarget);
                if (swing.get()) client.player.swingHand(Hand.MAIN_HAND);
                blockStartTime = now;
                return;
            } else {
                currentTarget = null;
            }
        }

        if (now < nextBreakTime) return;
        int bps = minBps.get() + rng.nextInt(maxBps.get() - minBps.get() + 1);
        nextBreakTime = now + Math.max(1, 1000 / bps);

        // Instant mode: NO rotation, just mine instantly
        List<BlockPos> targets = scanBlocks(client);
        if (targets.isEmpty()) return;

        if (closestMode.is("Lock") && lockAcquired && currentTarget != null && targets.contains(currentTarget)) {
            BlockPos single = currentTarget;
            targets = new ArrayList<>();
            targets.add(single);
        }

        for (int i = 0; i < targets.size(); i++) {
            BlockPos pos = targets.get(i);
            double dist = client.player.getEyePos().distanceTo(pos.toCenterPos());
            boolean canSee = canSeeBlock(client, pos);
            boolean inRange;
            if (canSee) {
                inRange = dist <= range.get();
            } else {
                inRange = wallRange.get() > 0 && dist <= wallRange.get();
            }
            if (!inRange) continue;
            client.interactionManager.breakBlock(pos);
            if (swing.get()) {
                client.player.swingHand(Hand.MAIN_HAND);
            }
        }

        currentTarget = targets.get(0);
        blockStartTime = System.currentTimeMillis();
        lockAcquired = closestMode.is("Lock");
    }

    // ─── Block Scanning ────────────────────────────────────────────────

    private List<BlockPos> scanBlocks(MinecraftClient client) {
        Set<String> genNames = genMode.get() ? parseGenBlockList() : new HashSet<>();
        int r = (int) Math.ceil(range.get());
        BlockPos center = client.player.getBlockPos();
        List<BlockPos> candidates = new ArrayList<>();

        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    BlockPos pos = center.add(x, y, z);
                    BlockState state = client.world.getBlockState(pos);
                    if (state.isAir()) continue;
                    boolean isGen = genNames.contains(blockKey(state));
                    if (!isGen && !isValidBlock(state)) continue;
                    if (onlyFullyGrown.get() && !isFullyGrown(state)) continue;

                    double dist = client.player.getEyePos().distanceTo(pos.toCenterPos());
                    boolean canSee = canSeeBlock(client, pos);
                    if (canSee) {
                        if (dist > range.get()) continue;
                    } else {
                        if (wallRange.get() <= 0) continue;
                        if (dist > wallRange.get()) continue;
                    }
                    if (ignoreFloor.get() && pos.getY() == center.getY() - 1) continue;
                    if (ignoreStanding.get() && pos.equals(client.player.getBlockPos())) continue;
                    candidates.add(pos);
                }
            }
        }

        candidates = filterByArea(client, candidates);
        sortCandidates(client, candidates);
        return candidates;
    }

    private BlockPos findNearestBlock(MinecraftClient client) {
        List<BlockPos> candidates = filterWithGen(scanBlocks(client), client);
        if (candidates.isEmpty()) return null;
        Vec3d eyes = client.player.getEyePos();
        Vec3d lookVec = !closestMode.is("Off") ? currentRotation.toLookVec() : client.player.getRotationVec(1.0f);
        BlockPos best = null;
        double bestAngle = Double.MAX_VALUE;
        for (BlockPos pos : candidates) {
            Vec3d toBlock = pos.toCenterPos().subtract(eyes).normalize();
            double angle = Math.acos(MathHelper.clamp(lookVec.dotProduct(toBlock), -1, 1));
            if (angle < bestAngle) {
                bestAngle = angle;
                best = pos;
            }
        }
        return best;
    }

    private BlockPos findTarget(MinecraftClient client) {
        List<BlockPos> candidates = filterWithGen(scanBlocks(client), client);
        if (candidates.isEmpty()) return null;

        // Detect closestMode change — clear stale targets so the new mode takes effect
        String currentMode = closestMode.get();
        if (previousClosestMode == null || !currentMode.equals(previousClosestMode)) {
            currentTarget = null;
            lockAcquired = false;
            previousClosestMode = currentMode;
        }

        // GenLock: keep mining current gen block until it breaks (bypasses all other selection)
        if (genLock.get() && genMode.get() && currentTarget != null && isGenBlock(client, currentTarget)) {
            return currentTarget;
        }

        // GenLock: override closest rotation — target nearest gen block (with wall range support)
        if (genLock.get() && genMode.get()) {
            List<BlockPos> gen = filterToGenBlocks(candidates, client);
            if (!gen.isEmpty()) {
                Vec3d eyes = client.player.getEyePos();
                BlockPos best = null;
                double bestDist = Double.MAX_VALUE;
                for (BlockPos pos : gen) {
                    double dist = eyes.squaredDistanceTo(pos.toCenterPos());
                    double sightDist = Math.sqrt(dist);
                    boolean canSee = canSeeBlock(client, pos);
                    if (!canSee && (wallRange.get() <= 0 || sightDist > wallRange.get())) continue;
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = pos;
                    }
                }
                if (best != null) {
                    lockAcquired = false;
                    return best;
                }
            }
        }

        // Apply rotation distance threshold (only applies after GenLock falls through)
        candidates = filterByRotationThreshold(client, candidates);
        if (candidates.isEmpty()) return null;

        if (lastTarget != null && currentTarget == null) {
            candidates.remove(lastTarget);
            if (candidates.isEmpty()) return null;
        }

        if (closestMode.is("Lock") && lockAcquired) {
            if (currentTarget != null && candidates.contains(currentTarget)) {
                return currentTarget;
            }
            lockAcquired = false;
            return null;
        }

        // Ensure rotation distance blocks are selected when closestMode is active
        if (!closestMode.is("Off")) {
            Vec3d eyes = client.player.getEyePos();
            Vec3d lookVec = currentRotation.toLookVec();
            BlockPos best = null;
            double bestAngle = Double.MAX_VALUE;
            for (BlockPos pos : candidates) {
                Vec3d toBlock = pos.toCenterPos().subtract(eyes).normalize();
                double angle = Math.acos(MathHelper.clamp(lookVec.dotProduct(toBlock), -1, 1));
                if (angle < bestAngle) {
                    bestAngle = angle;
                    best = pos;
                }
            }
            if (best != null) {
                lockAcquired = closestMode.is("Lock");
            }
            return best;
        }

        // closestMode is "Off" — select nearest (distance-sorted) block
        // Don't return stale currentTarget here — a mode switch already cleared it above
        if (lastTarget != null) {
            BlockPos nearest = null;
            double nearestDist = Double.MAX_VALUE;
            for (BlockPos pos : candidates) {
                double d = pos.getSquaredDistance(lastTarget);
                if (d < nearestDist) {
                    nearestDist = d;
                    nearest = pos;
                }
            }
            if (nearest != null) return nearest;
        }

        return candidates.get(0);
    }

    private List<BlockPos> filterByArea(MinecraftClient client, List<BlockPos> candidates) {
        if ("Floor".equals(areaMode.get())) {
            BlockPos center = client.player.getBlockPos();
            return candidates.stream()
                .filter(p -> p.getY() <= center.getY() + 1)
                .collect(Collectors.toList());
        }
        return candidates;
    }

    private void sortCandidates(MinecraftClient client, List<BlockPos> candidates) {
        String sort = sortMode.get();
        if ("Top to Bottom".equals(sort)) {
            candidates.sort((a, b) -> Integer.compare(b.getY(), a.getY()));
        } else if ("Bottom to Top".equals(sort)) {
            candidates.sort((a, b) -> Integer.compare(a.getY(), b.getY()));
        } else {
            Vec3d eyes = client.player.getEyePos();
            candidates.sort(Comparator.comparingDouble(p -> eyes.squaredDistanceTo(p.toCenterPos())));
        }
    }

    // ─── Rotation ───────────────────────────────────────────────────────

    private void updateRotation(MinecraftClient client) {
        if ("Off".equals(rotationMode.get())) return;
        if (currentTarget == null) return;

        BlockState state = client.world.getBlockState(currentTarget);
        if (state.isAir()) return;

        Vec3d eyes = client.player.getEyePos();
        BlockHitResult hitResult = raytraceBlock(client, currentTarget, state);

        Vec3d targetPoint;
        if (hitResult != null) {
            targetPoint = hitResult.getPos().add(currentRandX, currentRandY, currentRandZ);
        } else {
            targetPoint = new Vec3d(
                currentTarget.getX() + 0.5 + currentRandX,
                currentTarget.getY() + 0.5 + currentRandY,
                currentTarget.getZ() + 0.5 + currentRandZ
            );
        }

        Rotation targetRot = Rotation.fromRotationVec(targetPoint.subtract(eyes));
        targetRot = targetRot.normalize(currentRotation.yaw(), currentRotation.pitch());

        float speedMul = 0.5625f;
        Rotation smoothed = smoothRotation(currentRotation, targetRot, speedMul, client);
        currentRotation = smoothed.normalize(currentRotation.yaw(), currentRotation.pitch());

        // Clean rotation for local movement (no jitter)
        float cleanYaw = MathHelper.wrapDegrees(currentRotation.yaw());
        float cleanPitch = MathHelper.clamp(currentRotation.pitch(), -90f, 90f);

        float sendYaw = cleanYaw;
        float sendPitch = cleanPitch;

        // Jitter/humanization only for the packet, not for local movement
        if (humanization.get() > 0 && !"ForceLook".equals(rotationMode.get())) {
            float strength = humanization.get().floatValue() * 0.35f;
            float targetYaw = (rng.nextFloat() - 0.5f) * 2 * strength;
            float targetPitch = (rng.nextFloat() - 0.5f) * 2 * strength;
            float smoothing = 0.06f;
            jitterYaw += (targetYaw - jitterYaw) * smoothing;
            jitterPitch += (targetPitch - jitterPitch) * smoothing;
            sendYaw = MathHelper.wrapDegrees(cleanYaw + jitterYaw);
            sendPitch = MathHelper.clamp(cleanPitch + jitterPitch, -90f, 90f);
        } else {
            jitterYaw = 0;
            jitterPitch = 0;
        }

        // Only set local yaw/pitch in ForceLook mode — Silent sends packets only
        if ("ForceLook".equals(rotationMode.get())) {
            client.player.setYaw(cleanYaw);
            client.player.setPitch(cleanPitch);
        }

        if (!"ForceLook".equals(rotationMode.get())) {
            RotationManager.sendPacket(sendYaw, sendPitch, "Normal");
        }
    }

    // ─── Simple Rotation Smooth ────────────────────────────────────────
    private Rotation smoothRotation(Rotation from, Rotation target, float speedMul, MinecraftClient client) {
        float yawDiff = MathHelper.wrapDegrees(target.yaw() - from.yaw());
        float pitchDiff = MathHelper.wrapDegrees(target.pitch() - from.pitch());
        float remaining = Math.max(Math.abs(yawDiff), Math.abs(pitchDiff));

        if (remaining < 0.001f) return from;

        float maxStep = currentRotationSpeed * speedMul * 0.05f;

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

        float stepYaw = MathHelper.clamp(yawDiff, -maxStep, maxStep);
        float stepPitch = MathHelper.clamp(pitchDiff, -maxStep, maxStep);

        Rotation stepped = new Rotation(
            from.yaw() + stepYaw,
            MathHelper.clamp(from.pitch() + stepPitch, -90f, 90f)
        );

        // ─── Overshoot trigger ─────────────────────────────────────────────
        if (remaining < 2.0f && remaining > 0.01f && rng.nextFloat() < 0.03f) {
            overshooting = true;
            overshootTicks = 0;
            overshootYawOffset = (rng.nextFloat() - 0.5f) * 2f * 0.3f;
            overshootPitchOffset = (rng.nextFloat() - 0.5f) * 2f * 0.15f;
            stepped = new Rotation(
                from.yaw() + MathHelper.clamp(yawDiff + overshootYawOffset, -maxStep, maxStep),
                MathHelper.clamp(from.pitch() + MathHelper.clamp(pitchDiff + overshootPitchOffset, -maxStep, maxStep), -90f, 90f)
            );
        }

        // ─── Micro-jitter with inertia ─────────────────────────────────────
        if (remaining < 10.0f && humanization.get() > 0) {
            float microStrength = humanization.get().floatValue() * 0.03f;
            float targetMicroYaw = (rng.nextFloat() - 0.5f) * 2f * microStrength;
            float targetMicroPitch = (rng.nextFloat() - 0.5f) * 2f * microStrength * 0.4f;
            microJitterYaw += (targetMicroYaw - microJitterYaw) * 0.15f;
            microJitterPitch += (targetMicroPitch - microJitterPitch) * 0.15f;
            stepped = new Rotation(
                stepped.yaw() + microJitterYaw,
                MathHelper.clamp(stepped.pitch() + microJitterPitch, -90f, 90f)
            );
        } else {
            microJitterYaw = 0;
            microJitterPitch = 0;
        }

        return stepped;
    }

    private void randomizeRotationSpeed() {
        double min = minRotationSpeed.get();
        double max = maxRotationSpeed.get();
        currentRotationSpeed = (float) (min + rng.nextDouble() * (max - min));
    }

    private void randomizeRotationOffset() {
        double amount = rotationRandomization.get();
        if (amount <= 0) {
            currentRandX = 0;
            currentRandY = 0;
            currentRandZ = 0;
            return;
        }
        currentRandX = (float) ((rng.nextDouble() - 0.5) * amount);
        currentRandY = (float) ((rng.nextDouble() - 0.5) * amount);
        currentRandZ = (float) ((rng.nextDouble() - 0.5) * amount);
    }

    private List<BlockPos> filterByRotationThreshold(MinecraftClient client, List<BlockPos> candidates) {
        double threshold = rotationDistanceThreshold.get();
        if (threshold <= 0) return candidates;
        Vec3d eyes = client.player.getEyePos();
        Vec3d lookVec = !closestMode.is("Off") ? currentRotation.toLookVec() : client.player.getRotationVec(1.0f);
        List<BlockPos> filtered = new ArrayList<>();
        for (BlockPos pos : candidates) {
            Vec3d toBlock = pos.toCenterPos().subtract(eyes).normalize();
            double angle = Math.acos(MathHelper.clamp(lookVec.dotProduct(toBlock), -1, 1));
            if (Math.toDegrees(angle) <= threshold) {
                filtered.add(pos);
            }
        }
        return filtered;
    }

    private boolean isWithinRotationThreshold(MinecraftClient client, BlockPos pos) {
        double threshold = rotationDistanceThreshold.get();
        if (threshold <= 0) return true;
        Vec3d eyes = client.player.getEyePos();
        Vec3d toBlock = pos.toCenterPos().subtract(eyes);
        if (toBlock.lengthSquared() < 0.01) return true;
        Rotation targetRot = Rotation.fromRotationVec(toBlock);
        Rotation currentLook = new Rotation(currentRotation.yaw(), currentRotation.pitch());
        return currentLook.rotationDeltaTo(targetRot).length() <= threshold;
    }

    // ─── Block Overlay ──────────────────────────────────────────────────

    private void renderBlockOverlay(WorldRenderContext ctx, BlockPos pos, int color) {
        MinecraftClient client = MinecraftClient.getInstance();
        Vec3d cameraPos = client.gameRenderer.getCamera().getPos();
        MatrixStack matrices = ctx.matrices();
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        VertexConsumerProvider vcp = ctx.consumers();
        if (vcp == null) return;

        double cx = pos.getX() + 0.5 - cameraPos.x;
        double cy = pos.getY() + 0.5 - cameraPos.y;
        double cz = pos.getZ() + 0.5 - cameraPos.z;
        double half = 0.5;

        // Abandon block progress bar
        double abandonMs = abandonBlock.get();
        if (abandonMs > 0 && pos.equals(currentTarget) && blockStartTime > 0) {
            long elapsed = System.currentTimeMillis() - blockStartTime;
            double progress = Math.min(1.0, elapsed / abandonMs);
            if (progress > 0) {
                double barWidth = 0.8;
                double barHeight = 0.05;
                double barY = pos.getY() + 1.1 - cameraPos.y;
                double barXStart = pos.getX() + 0.5 - cameraPos.x - barWidth / 2;
                double barZ = pos.getZ() + 0.5 - cameraPos.z;
                double filledWidth = barWidth * progress;

                VertexConsumer barConsumer = vcp.getBuffer(RenderLayer.LINES);
                float nx = 0f, ny = 1f, nz = 0f;
                float pr = 1f - (float)progress * 0.5f;
                float pg = (float)progress * 0.8f;
                float pb = 0.2f;
                // Draw filled portion (left to right)
                double fXEnd = barXStart + filledWidth;
                // Bottom edge
                barConsumer.vertex(matrix, (float)barXStart, (float)barY, (float)barZ).color(pr, pg, pb, 0.9f).normal(nx, ny, nz);
                barConsumer.vertex(matrix, (float)fXEnd, (float)barY, (float)barZ).color(pr, pg, pb, 0.9f).normal(nx, ny, nz);
                // Top edge
                barConsumer.vertex(matrix, (float)barXStart, (float)(barY + barHeight), (float)barZ).color(pr, pg, pb, 0.9f).normal(nx, ny, nz);
                barConsumer.vertex(matrix, (float)fXEnd, (float)(barY + barHeight), (float)barZ).color(pr, pg, pb, 0.9f).normal(nx, ny, nz);
                // Left edge
                barConsumer.vertex(matrix, (float)barXStart, (float)barY, (float)barZ).color(pr, pg, pb, 0.9f).normal(nx, ny, nz);
                barConsumer.vertex(matrix, (float)barXStart, (float)(barY + barHeight), (float)barZ).color(pr, pg, pb, 0.9f).normal(nx, ny, nz);
                // Right edge (filled portion)
                if (progress < 1.0) {
                    barConsumer.vertex(matrix, (float)fXEnd, (float)barY, (float)barZ).color(pr, pg, pb, 0.9f).normal(nx, ny, nz);
                    barConsumer.vertex(matrix, (float)fXEnd, (float)(barY + barHeight), (float)barZ).color(pr, pg, pb, 0.9f).normal(nx, ny, nz);
                }
            }
        }

        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;
        float a = 1f;

        double x1 = cx - half, y1 = cy - half, z1 = cz - half;
        double x2 = cx + half, y2 = cy + half, z2 = cz + half;

        VertexConsumer outline = vcp.getBuffer(RenderLayer.LINES);
        float nx = 0f, ny = 0f, nz = 0f;
        ol(outline, matrix, (float)x1, (float)y1, (float)z1, (float)x2, (float)y1, (float)z1, r, g, b, a, nx, ny, nz);
        ol(outline, matrix, (float)x2, (float)y1, (float)z1, (float)x2, (float)y1, (float)z2, r, g, b, a, nx, ny, nz);
        ol(outline, matrix, (float)x2, (float)y1, (float)z2, (float)x1, (float)y1, (float)z2, r, g, b, a, nx, ny, nz);
        ol(outline, matrix, (float)x1, (float)y1, (float)z2, (float)x1, (float)y1, (float)z1, r, g, b, a, nx, ny, nz);
        ol(outline, matrix, (float)x1, (float)y2, (float)z1, (float)x2, (float)y2, (float)z1, r, g, b, a, nx, ny, nz);
        ol(outline, matrix, (float)x2, (float)y2, (float)z1, (float)x2, (float)y2, (float)z2, r, g, b, a, nx, ny, nz);
        ol(outline, matrix, (float)x2, (float)y2, (float)z2, (float)x1, (float)y2, (float)z2, r, g, b, a, nx, ny, nz);
        ol(outline, matrix, (float)x1, (float)y2, (float)z2, (float)x1, (float)y2, (float)z1, r, g, b, a, nx, ny, nz);
        ol(outline, matrix, (float)x1, (float)y1, (float)z1, (float)x1, (float)y2, (float)z1, r, g, b, a, nx, ny, nz);
        ol(outline, matrix, (float)x2, (float)y1, (float)z1, (float)x2, (float)y2, (float)z1, r, g, b, a, nx, ny, nz);
        ol(outline, matrix, (float)x2, (float)y1, (float)z2, (float)x2, (float)y2, (float)z2, r, g, b, a, nx, ny, nz);
        ol(outline, matrix, (float)x1, (float)y1, (float)z2, (float)x1, (float)y2, (float)z2, r, g, b, a, nx, ny, nz);

        VertexConsumer fill = vcp.getBuffer(RenderLayer.LINES);
        drawFilledBox(matrix, fill, x1, y1, z1, x2, y2, z2, r, g, b, 0.15f);
    }

    private static void ol(VertexConsumer c, Matrix4f m,
                           float x1, float y1, float z1,
                           float x2, float y2, float z2,
                           float r, float g, float b, float a,
                           float nx, float ny, float nz) {
        c.vertex(m, x1, y1, z1).color(r, g, b, a).normal(nx, ny, nz).light(0xF0, 0xF0);
        c.vertex(m, x2, y2, z2).color(r, g, b, a).normal(nx, ny, nz).light(0xF0, 0xF0);
    }

    private static void drawFilledBox(Matrix4f matrix, VertexConsumer consumer,
                                      double x1, double y1, double z1,
                                      double x2, double y2, double z2,
                                      float r, float g, float b, float a) {
        float nx = 0f, ny = 1f, nz = 0f;
        consumer.vertex(matrix, (float)x1, (float)y1, (float)z1).color(r, g, b, a).normal(nx, ny, nz);
        consumer.vertex(matrix, (float)x2, (float)y1, (float)z1).color(r, g, b, a).normal(nx, ny, nz);
        consumer.vertex(matrix, (float)x2, (float)y1, (float)z2).color(r, g, b, a).normal(nx, ny, nz);
        consumer.vertex(matrix, (float)x1, (float)y1, (float)z2).color(r, g, b, a).normal(nx, ny, nz);

        consumer.vertex(matrix, (float)x1, (float)y2, (float)z1).color(r, g, b, a).normal(nx, ny, nz);
        consumer.vertex(matrix, (float)x2, (float)y2, (float)z1).color(r, g, b, a).normal(nx, ny, nz);
        consumer.vertex(matrix, (float)x2, (float)y2, (float)z2).color(r, g, b, a).normal(nx, ny, nz);
        consumer.vertex(matrix, (float)x1, (float)y2, (float)z2).color(r, g, b, a).normal(nx, ny, nz);

        consumer.vertex(matrix, (float)x1, (float)y1, (float)z1).color(r, g, b, a).normal(nx, ny, nz);
        consumer.vertex(matrix, (float)x1, (float)y2, (float)z1).color(r, g, b, a).normal(nx, ny, nz);
        consumer.vertex(matrix, (float)x2, (float)y1, (float)z1).color(r, g, b, a).normal(nx, ny, nz);
        consumer.vertex(matrix, (float)x2, (float)y2, (float)z1).color(r, g, b, a).normal(nx, ny, nz);
        consumer.vertex(matrix, (float)x2, (float)y1, (float)z2).color(r, g, b, a).normal(nx, ny, nz);
        consumer.vertex(matrix, (float)x2, (float)y2, (float)z2).color(r, g, b, a).normal(nx, ny, nz);
        consumer.vertex(matrix, (float)x1, (float)y1, (float)z2).color(r, g, b, a).normal(nx, ny, nz);
        consumer.vertex(matrix, (float)x1, (float)y2, (float)z2).color(r, g, b, a).normal(nx, ny, nz);
    }

    // ─── Block Helpers ──────────────────────────────────────────────────

    private BlockPos findNextTarget(MinecraftClient client) {
        List<BlockPos> candidates = filterWithGen(scanBlocks(client), client);
        if (candidates.isEmpty()) return null;
        if (currentTarget != null) {
            candidates.remove(currentTarget);
        }
        if (candidates.isEmpty()) return null;
        Vec3d eyes = client.player.getEyePos();
        Vec3d lookVec = !closestMode.is("Off") ? currentRotation.toLookVec() : client.player.getRotationVec(1.0f);
        BlockPos best = null;
        double bestAngle = Double.MAX_VALUE;
        for (BlockPos pos : candidates) {
            Vec3d toBlock = pos.toCenterPos().subtract(eyes).normalize();
            double angle = Math.acos(MathHelper.clamp(lookVec.dotProduct(toBlock), -1, 1));
            if (angle < bestAngle) {
                bestAngle = angle;
                best = pos;
            }
        }
        return best;
    }

    private Set<String> parseBlockList() {
        Set<String> names = new HashSet<>();
        String raw = blocksList.get();
        if (raw == null || raw.isEmpty()) return names;
        for (String s : raw.split(",")) {
            String trimmed = s.trim().toLowerCase();
            if (trimmed.startsWith("minecraft:")) trimmed = trimmed.substring("minecraft:".length());
            if (!trimmed.isEmpty()) names.add(trimmed);
        }
        return names;
    }

    private Set<String> parseGenBlockList() {
        Set<String> names = new HashSet<>();
        String raw = genBlocks.get();
        if (raw == null || raw.isEmpty()) return names;
        for (String s : raw.split(",")) {
            String trimmed = s.trim().toLowerCase();
            if (trimmed.startsWith("minecraft:")) trimmed = trimmed.substring("minecraft:".length());
            if (!trimmed.isEmpty()) names.add(trimmed);
        }
        return names;
    }

    private List<BlockPos> filterToGenBlocks(List<BlockPos> candidates, MinecraftClient client) {
        if (!genMode.get()) return candidates;
        Set<String> genNames = parseGenBlockList();
        if (genNames.isEmpty()) return candidates;
        List<BlockPos> gen = new ArrayList<>();
        for (BlockPos pos : candidates) {
            String key = blockKey(client.world.getBlockState(pos));
            if (genNames.contains(key)) gen.add(pos);
        }
        return gen;
    }

    private List<BlockPos> filterWithGen(List<BlockPos> candidates, MinecraftClient client) {
        if (!genMode.get()) return candidates;
        List<BlockPos> gen = filterToGenBlocks(candidates, client);
        return gen.isEmpty() ? candidates : gen;
    }

    private static String blockKey(BlockState state) {
        Block block = state.getBlock();
        String key = block.toString().toLowerCase();
        if (key.startsWith("block{minecraft:")) {
            key = key.substring("block{minecraft:".length(), key.length() - 1);
        }
        return key;
    }

    private boolean isValidBlock(BlockState state) {
        Set<String> names = parseBlockList();
        boolean whitelist = filterMode.is("Whitelist");
        String key = blockKey(state);
        if (names.isEmpty()) return !whitelist;
        return whitelist == names.contains(key);
    }

    private boolean isFullyGrown(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof CropBlock) {
            return state.get(CropBlock.AGE) >= 7;
        }
        if (block instanceof NetherWartBlock) {
            return state.get(NetherWartBlock.AGE) >= 3;
        }
        if (block instanceof CocoaBlock) {
            return state.get(CocoaBlock.AGE) >= 2;
        }
        for (Property<?> prop : state.getProperties()) {
            if (prop instanceof IntProperty intProp && "age".equals(intProp.getName())) {
                int max = intProp.getValues().stream().mapToInt(v -> v).max().orElse(Integer.MAX_VALUE);
                return state.get(intProp) >= max;
            }
        }
        return true;
    }

    private boolean canSeeBlock(MinecraftClient client, BlockPos pos) {
        Vec3d eyes = client.player.getEyePos();
        Vec3d blockCenter = pos.toCenterPos();
        double distance = eyes.distanceTo(blockCenter);
        if (distance < 0.5) return true;
        var result = client.world.raycast(new RaycastContext(
            eyes, blockCenter,
            RaycastContext.ShapeType.OUTLINE,
            RaycastContext.FluidHandling.NONE,
            client.player
        ));
        if (result == null || result.getType() == HitResult.Type.MISS) return true;
        return result.getBlockPos().equals(pos);
    }

    private BlockHitResult raytraceBlock(MinecraftClient client, BlockPos pos, BlockState state) {
        Vec3d eyes = client.player.getEyePos();
        BlockHitResult bestHit = null;
        double bestDist = Double.MAX_VALUE;

        Vec3d offset = cachedHitOffset != null ? cachedHitOffset : Vec3d.ZERO;
        Vec3d[] targets = new Vec3d[]{
            pos.toCenterPos(),
            new Vec3d(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5),
            new Vec3d(pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5),
            new Vec3d(pos.getX() + 0.5 + offset.x,
                pos.getY() + 0.2 + offset.y,
                pos.getZ() + 0.5 + offset.z),
        };

        for (Vec3d target : targets) {
            var hit = client.world.raycast(new RaycastContext(
                eyes, target,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,
                client.player
            ));
            if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) {
                double dist = eyes.distanceTo(hit.getPos());
                if (dist < bestDist) {
                    bestDist = dist;
                    bestHit = hit;
                }
            }
        }
        return bestHit;
    }
}
