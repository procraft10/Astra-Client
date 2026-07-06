package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.ModeSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.module.impl.combat.Rotation;
import com.astraclient.pathfinding.PathFinder;
import com.astraclient.rotation.RotationManager;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Random;

public final class FollowModule extends Module {
    private final ModeSetting mode = setting(new ModeSetting("Mode", "Sprint",
        new String[]{"Walk", "Sprint", "SprintJump"}, "Movement mode while following"));
    private final BoolSetting smartPathfinding = setting(new BoolSetting("Smart Pathfinding", true,
        "Avoid obstacles and pathfind around walls"));
    private final BoolSetting avoidHazards = setting(new BoolSetting("Avoid Hazards", true,
        "Avoid lava, fire, cobwebs, and other hazards when pathfinding"));
    private final BoolSetting pauseOnPickup = setting(new BoolSetting("Pause on Pickup", true, "Pause movement when picking up items in an inventory"));
    private final BoolSetting disableOnDeath = setting(new BoolSetting("Disable On Death", false,
        "Disable the module when the target player is not found"));

    private final ModeSetting rotationMode = setting(new ModeSetting("Rotation", "ForceLook",
        new String[]{"ForceLook", "Silent", "Off"}, "Rotation mode for following"));
    private final NumberSetting minRotationSpeed = setting(new NumberSetting("Min Rotation Speed", 30.0, 1.0, 100.0, 1.0, "Minimum rotation speed (1 = slow, 100 = instant)"));
    private final NumberSetting maxRotationSpeed = setting(new NumberSetting("Max Rotation Speed", 60.0, 1.0, 100.0, 1.0, "Maximum rotation speed (1 = slow, 100 = instant)"));
    private final NumberSetting rotationRandomization = setting(new NumberSetting("Rotation Randomization", 0.0, 0.0, 0.5, 0.05, "Random offset applied to aim point"));
    private final NumberSetting humanization = setting(new NumberSetting("Humanization", 0.0, 0.0, 5.0, 0.1, "Random yaw/pitch jitter applied on each rotation tick"));
    private final NumberSetting radius = setting(new NumberSetting("Radius", 1.0, 0.0, 10.0, 0.5, "How close to get to the target before stopping"));

    private String targetName;
    private List<BlockPos> path;
    private int pathIndex;
    private int pathRecalcTimer;
    private final Random rng = new Random();
    private long lastObstacleJumpTime;
    private long lastSprintJumpTime;
    private long jumpHoldUntil;
    private long lastNotFoundMessageTime;
    private BlockPos lastTargetNode;
    private boolean registered;
    private float dotAnimProgress;

    private Rotation currentRotation;
    private float currentRotationSpeed;
    // Overshoot state
    private boolean overshooting;
    private int overshootTicks;
    private float overshootYawOffset;
    private float overshootPitchOffset;
    // Micro-jitter inertia
    private float microJitterYaw;
    private float microJitterPitch;
    // Humanization jitter
    private float jitterYaw;
    private float jitterPitch;
    // Strafe state
    private long nextStrafeSwitch;
    private boolean strafeLeft;
    private boolean strafeRight;

    private boolean wasInInventory;
    private int pickupPauseTimer;

    // Stuck detection
    private Vec3d lastStuckPos;
    private int stuckTicks;

    private static FollowModule instance;

    private static final float NUKER_R = 0.2f;
    private static final float NUKER_G = 0.467f;
    private static final float NUKER_B = 0.933f;

    public FollowModule() {
        super("Follow", "Automatically follows a player with smart obstacle avoidance.", Category.MOVEMENT);
        instance = this;
    }

    public static FollowModule getInstance() { return instance; }
    public String getTargetName() { return targetName; }
    public void setTarget(String name) { this.targetName = name; }
    public void clearTarget() { this.targetName = null; }

    public static boolean nameMatches(PlayerEntity player, String targetName) {
        if (player.getName().getString().equalsIgnoreCase(targetName)) return true;
        Text displayName = player.getDisplayName();
        if (displayName != null) {
            String stripped = displayName.getString().replaceAll("§[0-9a-fk-or]", "").trim();
            if (stripped.equalsIgnoreCase(targetName)) return true;
        }
        Text customName = player.getCustomName();
        if (customName != null) {
            String stripped = customName.getString().replaceAll("§[0-9a-fk-or]", "").trim();
            if (stripped.equalsIgnoreCase(targetName)) return true;
        }
        return false;
    }

    @Override
    protected void onEnable(MinecraftClient client) {
        if (!registered) {
            WorldRenderEvents.BEFORE_DEBUG_RENDER.register(this::onWorldRender);
            registered = true;
        }
        path = null;
        pathIndex = 0;
        lastTargetNode = null;
        dotAnimProgress = 0;
        wasInInventory = false;
        pickupPauseTimer = 0;
        currentRotation = client.player != null
            ? new Rotation(client.player.getYaw(), client.player.getPitch())
            : Rotation.ZERO;
        randomizeRotationSpeed();
        lastStuckPos = null;
        stuckTicks = 0;
        jumpHoldUntil = 0;
        lastSprintJumpTime = 0;
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        targetName = null;
        path = null;
        lastTargetNode = null;
        dotAnimProgress = 0;
        wasInInventory = false;
        pickupPauseTimer = 0;
        overshooting = false;
        microJitterYaw = 0;
        microJitterPitch = 0;
        jitterYaw = 0;
        jitterPitch = 0;
        releaseKeys(client);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null || targetName == null) return;

        boolean inInventory = client.currentScreen != null;
        if (pauseOnPickup.get() && inInventory) {
            if (!wasInInventory) {
                pickupPauseTimer = 10;
            }
            wasInInventory = true;
        } else {
            wasInInventory = false;
        }

        if (pauseOnPickup.get() && pickupPauseTimer > 0) {
            pickupPauseTimer--;
            releaseKeys(client);
            return;
        }

        PlayerEntity target = null;
        for (PlayerEntity p : client.world.getPlayers()) {
            if (p == client.player) continue;
            if (nameMatches(p, targetName)) {
                target = p;
                break;
            }
        }
        if (target == null) {
            long now = System.currentTimeMillis();
            if (client.player.networkHandler != null && now - lastNotFoundMessageTime > 3000) {
                client.player.sendMessage(Text.literal("§b[★ASTRA★] §cTarget \"" + targetName + "\" not found."), false);
                lastNotFoundMessageTime = now;
            }
            if (disableOnDeath.get()) {
                setEnabled(false);
            }
            releaseKeys(client);
            return;
        }

        Vec3d targetPos = target.getBoundingBox().getCenter();
        Vec3d playerPos = client.player.getBoundingBox().getCenter();
        Vec3d delta = targetPos.subtract(playerPos);
        double distance = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        double radiusVal = Math.max(radius.get(), 0.5);

        if (distance < radiusVal) {
            releaseKeys(client);
            return;
        }

        // Close range — use direct movement for responsiveness
        boolean closeRange = distance < 4.0;
        if (smartPathfinding.get() && !closeRange) {
            tickSmartFollow(client, target);
        } else {
            tickDirectFollow(client, target, delta);
        }

        dotAnimProgress += 0.03f;
        if (dotAnimProgress > 1f) {
            dotAnimProgress -= 1f;
        }
    }

    private void tickSmartFollow(MinecraftClient client, PlayerEntity target) {
        if (pathRecalcTimer > 0) {
            pathRecalcTimer--;
        }

        BlockPos targetNode = target.getBlockPos();
        boolean needRecalc = path == null || pathRecalcTimer <= 0;

        if (!needRecalc && lastTargetNode != null && smartPathfinding.get()) {
            int dx = targetNode.getX() - lastTargetNode.getX();
            int dz = targetNode.getZ() - lastTargetNode.getZ();
            int dy = targetNode.getY() - lastTargetNode.getY();
            if (Math.abs(dx) > 3 || Math.abs(dz) > 3 || Math.abs(dy) > 2) {
                needRecalc = true;
            }
        }

        if (needRecalc) {
            recalcPath(client, target);
            lastTargetNode = targetNode;
            if (path == null || path.isEmpty()) {
                pathRecalcTimer = 20 + rng.nextInt(10);
            } else {
                pathRecalcTimer = 15 + rng.nextInt(10);
            }
        }

        if (path == null || pathIndex >= path.size()) {
            // Don't walk into walls if target is far above/below — just wait for a valid path
            int yDiff = Math.abs(target.getBlockPos().getY() - client.player.getBlockPos().getY());
            if (yDiff > 2) {
                releaseKeys(client);
                return;
            }
            fallbackToDirect(client, target);
            return;
        }

        BlockPos waypoint = path.get(pathIndex);
        Vec3d wpCenter = new Vec3d(waypoint.getX() + 0.5, waypoint.getY() + 1.0, waypoint.getZ() + 0.5);
        Vec3d playerCenter = client.player.getBoundingBox().getCenter();
        Vec3d delta = wpCenter.subtract(playerCenter);
        double wpDist = Math.sqrt(delta.x * delta.x + delta.z * delta.z);

        if (wpDist < 2.0) {
            pathIndex++;
            if (pathIndex >= path.size()) {
                recalcPath(client, target);
                // Always update rotation toward the target even when path ends
                Vec3d tPos = target.getBoundingBox().getCenter();
                Vec3d pPos = client.player.getBoundingBox().getCenter();
                updateRotation(client, tPos.subtract(pPos));
                return;
            }
            waypoint = path.get(pathIndex);
            wpCenter = new Vec3d(waypoint.getX() + 0.5, waypoint.getY() + 1.0, waypoint.getZ() + 0.5);
            delta = wpCenter.subtract(client.player.getBoundingBox().getCenter());
        }

        // Look-ahead: if the next waypoint is within 1.5 blocks, rotate toward the one after for smoother turns
        if (wpDist < 1.5 && pathIndex + 1 < path.size()) {
            BlockPos nextWp = path.get(pathIndex + 1);
            Vec3d nextCenter = new Vec3d(nextWp.getX() + 0.5, nextWp.getY() + 1.0, nextWp.getZ() + 0.5);
            Vec3d lookDelta = nextCenter.subtract(client.player.getBoundingBox().getCenter());
            updateRotation(client, lookDelta);
        } else {
            updateRotation(client, delta);
        }

        boolean blockedAhead = blockedAhead(client);
        boolean sprintJumpMode = "SprintJump".equals(mode.get());

        // Don't walk into walls — let the jump logic or path recalc clear it
        if (!blockedAhead) {
            client.options.forwardKey.setPressed(true);
        }
        String currentMode = mode.get();
        if ("Sprint".equals(currentMode) || "SprintJump".equals(currentMode)) {
            client.options.sprintKey.setPressed(true);
        }

        long now = System.currentTimeMillis();

        // Jump: SprintJump mode jumps on every ground contact; obstacle jumps handle walls/steps/gaps
        boolean needsJump = waypoint.getY() >= client.player.getBlockPos().getY() + 1;
        boolean needsJump2 = waypoint.getY() >= client.player.getBlockPos().getY() + 2;
        boolean stuckAtWall = client.player.horizontalCollision && client.player.isOnGround();
        boolean stuckLowSpeed = client.player.isOnGround()
            && Math.sqrt(
                client.player.getVelocity().x * client.player.getVelocity().x +
                client.player.getVelocity().z * client.player.getVelocity().z
            ) < 0.05;
        boolean inWater = client.player.isTouchingWater();
        boolean gapAhead = client.player.isOnGround() && PathFinder.isGapAhead(client.world,
            client.player.getBoundingBox().getCenter(), client.player.getYaw());

        // SprintJump mode: jump every time on ground with just a small anti-flag cooldown
        if (sprintJumpMode && client.player.isOnGround() && now - lastSprintJumpTime > 200 + rng.nextInt(200)) {
            client.options.jumpKey.setPressed(true);
            lastSprintJumpTime = now;
            lastObstacleJumpTime = now;
            jumpHoldUntil = now + 50 + rng.nextInt(80);
        }

        // Obstacle-assisted jumping (applies in all modes, including SprintJump)
        boolean needObstacleJump = (needsJump || stuckAtWall || stuckLowSpeed || gapAhead || inWater) && client.player.isOnGround();
        if (needObstacleJump && now - lastObstacleJumpTime > 300 + rng.nextInt(300) && now > jumpHoldUntil) {
            client.options.jumpKey.setPressed(true);
            lastObstacleJumpTime = now;
            if (sprintJumpMode) lastSprintJumpTime = now;
            // Hold jump longer for 2-block climbs
            jumpHoldUntil = now + (needsJump2 ? 150 + rng.nextInt(100) : 50 + rng.nextInt(100));
        }

        // Release jump key after hold duration
        if (now > jumpHoldUntil) {
            client.options.jumpKey.setPressed(false);
        }

        // Stuck detection: force path recalc if not moving for 15+ ticks
        Vec3d stickFeet = client.player.getBoundingBox().getCenter();
        if (lastStuckPos != null) {
            double horizMoved = Math.sqrt(
                (stickFeet.x - lastStuckPos.x) * (stickFeet.x - lastStuckPos.x) +
                (stickFeet.z - lastStuckPos.z) * (stickFeet.z - lastStuckPos.z)
            );
            if (horizMoved < 0.1) {
                stuckTicks++;
                if (stuckTicks > 8) {
                    pathRecalcTimer = 0;
                    path = null;
                    stuckTicks = 0;
                }
            } else {
                stuckTicks = 0;
            }
        }
        lastStuckPos = stickFeet;

        // Only strafe during direct movement (no path) — never during path following
        if (path == null) {
            updateStrafe(client);
        } else {
            strafeLeft = false;
            strafeRight = false;
            client.options.leftKey.setPressed(false);
            client.options.rightKey.setPressed(false);
        }
    }

    private void updateRotation(MinecraftClient client, Vec3d targetVec) {
        if ("Off".equals(rotationMode.get())) return;

        Rotation targetRot = Rotation.fromRotationVec(targetVec);
        targetRot = targetRot.normalize(currentRotation.yaw(), currentRotation.pitch());

        float speedMul = 3.0f;
        Rotation smoothed = smoothRotation(currentRotation, targetRot, speedMul);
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

        // Always set local yaw/pitch for proper client-side movement
        client.player.setYaw(cleanYaw);
        client.player.setPitch(cleanPitch);

        if (!"ForceLook".equals(rotationMode.get())) {
            RotationManager.sendPacket(sendYaw, sendPitch, "Normal");
        }
    }

    private Rotation smoothRotation(Rotation from, Rotation target, float speedMul) {
        float yawDiff = MathHelper.wrapDegrees(target.yaw() - from.yaw());
        float pitchDiff = MathHelper.wrapDegrees(target.pitch() - from.pitch());
        float remaining = Math.max(Math.abs(yawDiff), Math.abs(pitchDiff));

        if (remaining < 0.001f) return from;

        float maxStep = currentRotationSpeed * speedMul * 0.25f;

        if (overshooting && overshootTicks > 3 && remaining > 8.0f) {
            overshooting = false;
        }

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

    private void updateStrafe(MinecraftClient client) {
        long now = System.currentTimeMillis();
        if (now > nextStrafeSwitch) {
            int action = rng.nextInt(5);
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
                strafeLeft = false;
                strafeRight = false;
            }
            nextStrafeSwitch = now + 1500 + rng.nextInt(3500);
        }
        client.options.leftKey.setPressed(strafeLeft);
        client.options.rightKey.setPressed(strafeRight);
    }

    private void recalcPath(MinecraftClient client, PlayerEntity target) {
        BlockPos start = PathFinder.findStandable(client.world, client.player.getBlockPos());
        if (start == null) start = client.player.getBlockPos();
        BlockPos goalPos = PathFinder.findGoalWalkable(client.world, target.getBlockPos(),
            Math.max(radius.get(), 0.5) + 2.0);
        if (goalPos == null) goalPos = target.getBlockPos();
        int jumpHeight = PathFinder.getJumpBlockHeight(client.player);
        path = PathFinder.findPath(client.world, start, goalPos, 5000, jumpHeight, avoidHazards.get());
        pathIndex = 0;
        randomizeRotationSpeed();
    }

    private void tickDirectFollow(MinecraftClient client, PlayerEntity target, Vec3d delta) {
        updateRotation(client, delta);

        if (blockedAhead(client)) {
            releaseKeys(client);
            return;
        }

        client.options.forwardKey.setPressed(true);
        String currentMode = mode.get();
        if ("Sprint".equals(currentMode) || "SprintJump".equals(currentMode)) {
            client.options.sprintKey.setPressed(true);
        }

        long now = System.currentTimeMillis();
        boolean stuckAtWall = client.player.horizontalCollision && client.player.isOnGround();
        boolean stuckLowSpeed = client.player.isOnGround()
            && Math.sqrt(
                client.player.getVelocity().x * client.player.getVelocity().x +
                client.player.getVelocity().z * client.player.getVelocity().z
            ) < 0.05;
        boolean inWater = client.player.isTouchingWater();
        boolean gapAhead = client.player.isOnGround() && PathFinder.isGapAhead(client.world,
            client.player.getBoundingBox().getCenter(), client.player.getYaw());

        if ((stuckAtWall || stuckLowSpeed || gapAhead || inWater) && client.player.isOnGround()
            && now - lastObstacleJumpTime > 300 + rng.nextInt(200) && now > jumpHoldUntil) {
            client.options.jumpKey.setPressed(true);
            lastObstacleJumpTime = now;
            jumpHoldUntil = now + 50 + rng.nextInt(100);
        }
        if (now > jumpHoldUntil) {
            client.options.jumpKey.setPressed(false);
        }
    }

    private void fallbackToDirect(MinecraftClient client, PlayerEntity target) {
        Vec3d tPos = target.getBoundingBox().getCenter();
        Vec3d pPos = client.player.getBoundingBox().getCenter();
        Vec3d delta = tPos.subtract(pPos);

        // Don't walk into walls — if line-of-sight is blocked, wait for path recalc
        if (blockedAhead(client)) {
            releaseKeys(client);
            pathRecalcTimer = Math.min(pathRecalcTimer, 5);
            client.player.setYaw((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
            return;
        }

        updateRotation(client, delta);

        client.options.forwardKey.setPressed(true);
        String currentMode = mode.get();
        if ("Sprint".equals(currentMode) || "SprintJump".equals(currentMode)) {
            client.options.sprintKey.setPressed(true);
        }

        long now = System.currentTimeMillis();
        boolean stuckAtWall = client.player.horizontalCollision && client.player.isOnGround();
        boolean stuckLowSpeed = client.player.isOnGround()
            && Math.sqrt(
                client.player.getVelocity().x * client.player.getVelocity().x +
                client.player.getVelocity().z * client.player.getVelocity().z
            ) < 0.05;
        boolean inWater = client.player.isTouchingWater();
        boolean gapAhead = client.player.isOnGround() && PathFinder.isGapAhead(client.world,
            client.player.getBoundingBox().getCenter(), client.player.getYaw());

        if ((stuckAtWall || stuckLowSpeed || gapAhead || inWater) && client.player.isOnGround()
            && now - lastObstacleJumpTime > 300 + rng.nextInt(200) && now > jumpHoldUntil) {
            client.options.jumpKey.setPressed(true);
            lastObstacleJumpTime = now;
            jumpHoldUntil = now + 50 + rng.nextInt(100);
        }
        if (now > jumpHoldUntil) {
            client.options.jumpKey.setPressed(false);
        }
    }

    private boolean blockedAhead(MinecraftClient client) {
        if (client.player == null || client.world == null) return false;
        Vec3d pos = client.player.getBoundingBox().getCenter();
        float yaw = client.player.getYaw();
        double rad = Math.toRadians(yaw);
        double sin = -Math.sin(rad);
        double cos = Math.cos(rad);
        // Check at 0.5, 1.0, and 1.5 blocks ahead to catch diagonal and corner collisions
        for (double dist = 0.5; dist <= 1.6; dist += 0.5) {
            double checkX = pos.x + sin * dist;
            double checkZ = pos.z + cos * dist;
            for (int yOff = 0; yOff <= 2; yOff++) {
                BlockPos check = BlockPos.ofFloored(checkX, pos.y + (double) yOff, checkZ);
                if (PathFinder.isSolidObstacle(client.world.getBlockState(check))) return true;
                // Treat liquids as obstacles (water/lava avoidance)
                if (yOff <= 0 && client.world.getBlockState(check).isLiquid()) return true;
            }
        }
        // Check ground ahead for drop-offs / missing floor
        for (double dist = 0.8; dist <= 1.6; dist += 0.8) {
            double checkX = pos.x + sin * dist;
            double checkZ = pos.z + cos * dist;
            BlockPos feetPos = BlockPos.ofFloored(checkX, pos.y - 0.5, checkZ);
            BlockPos below = feetPos.down();
            if (client.world.getBlockState(below).isAir() && !client.world.getBlockState(feetPos).isLiquid()) {
                BlockPos groundBelow = findGround(client.world, feetPos, 3);
                if (groundBelow == null) return true;
            }
        }
        return false;
    }

    private BlockPos findGround(net.minecraft.client.world.ClientWorld world, BlockPos from, int maxDrop) {
        for (int y = 0; y <= maxDrop; y++) {
            BlockPos check = from.down(y);
            var state = world.getBlockState(check);
            if (!state.isAir() && !state.isLiquid()) return check;
        }
        return null;
    }

    private void releaseKeys(MinecraftClient client) {
        client.options.forwardKey.setPressed(false);
        client.options.sprintKey.setPressed(false);
        client.options.jumpKey.setPressed(false);
        client.options.leftKey.setPressed(false);
        client.options.rightKey.setPressed(false);
        strafeLeft = false;
        strafeRight = false;
    }

    private void onWorldRender(WorldRenderContext ctx) {
        if (!enabled() || path == null || path.isEmpty()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        Vec3d cameraPos = client.gameRenderer.getCamera().getPos();
        MatrixStack matrices = ctx.matrices();
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        VertexConsumerProvider vcp = ctx.consumers();
        if (vcp == null) return;

        float r = NUKER_R;
        float g = NUKER_G;
        float b = NUKER_B;
        float lineAlpha = 0.7f;

        VertexConsumer lineConsumer = vcp.getBuffer(RenderLayer.LINES);

        for (int i = 0; i < path.size(); i++) {
            BlockPos pos = path.get(i);

            double cx = pos.getX() + 0.5 - cameraPos.x;
            double cy = pos.getY() + 1.0 - cameraPos.y;
            double cz = pos.getZ() + 0.5 - cameraPos.z;

            double bx = pos.getX() - cameraPos.x;
            double by = pos.getY() - cameraPos.y;
            double bz = pos.getZ() - cameraPos.z;

            drawWireframeBox(lineConsumer, matrix,
                bx, by, bz,
                bx + 1.0, by + 1.0, bz + 1.0,
                r, g, b, 0.25f);

            if (i > 0) {
                BlockPos prev = path.get(i - 1);
                double px = prev.getX() + 0.5 - cameraPos.x;
                double py = prev.getY() + 1.0 - cameraPos.y;
                double pz = prev.getZ() + 0.5 - cameraPos.z;
                lineConsumer.vertex(matrix, (float)px, (float)py, (float)pz).color(0.8f, 1.0f, 1.0f, lineAlpha).normal(0f, 1f, 0f);
                lineConsumer.vertex(matrix, (float)cx, (float)cy, (float)cz).color(0.8f, 1.0f, 1.0f, lineAlpha).normal(0f, 1f, 0f);
            }
        }

        if (path.size() >= 2) {
            float anim = dotAnimProgress;
            int segments = path.size() - 1;
            int numDots = Math.min(segments * 2, 20);
            for (int d = 0; d < numDots; d++) {
                float t = (anim + (float) d / numDots) % 1.0f;
                float totalLen = segments;
                float posAlong = t * totalLen;
                int segIdx = MathHelper.floor(posAlong);
                if (segIdx >= segments) segIdx = segments - 1;
                float segT = posAlong - segIdx;

                BlockPos a = path.get(segIdx);
                BlockPos b2 = path.get(segIdx + 1);

                double dx = a.getX() + 0.5 + (b2.getX() - a.getX()) * segT - cameraPos.x;
                double dy = a.getY() + 1.0 + (b2.getY() - a.getY()) * segT - cameraPos.y;
                double dz = a.getZ() + 0.5 + (b2.getZ() - a.getZ()) * segT - cameraPos.z;

                float dotSize = 0.08f;
                drawWireframeBox(lineConsumer, matrix,
                    dx - dotSize, dy - dotSize, dz - dotSize,
                    dx + dotSize, dy + dotSize, dz + dotSize,
                    r, g, b, 0.8f);
            }
        }
    }

    private static void drawWireframeBox(VertexConsumer consumer, Matrix4f matrix,
                                          double x1, double y1, double z1,
                                          double x2, double y2, double z2,
                                          float r, float g, float b, float a) {
        consumer.vertex(matrix, (float)x1, (float)y1, (float)z1).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x2, (float)y1, (float)z1).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x2, (float)y1, (float)z1).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x2, (float)y1, (float)z2).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x2, (float)y1, (float)z2).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x1, (float)y1, (float)z2).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x1, (float)y1, (float)z2).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x1, (float)y1, (float)z1).color(r, g, b, a).normal(0f, 1f, 0f);

        consumer.vertex(matrix, (float)x1, (float)y2, (float)z1).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x2, (float)y2, (float)z1).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x2, (float)y2, (float)z1).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x2, (float)y2, (float)z2).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x2, (float)y2, (float)z2).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x1, (float)y2, (float)z2).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x1, (float)y2, (float)z2).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x1, (float)y2, (float)z1).color(r, g, b, a).normal(0f, 1f, 0f);

        consumer.vertex(matrix, (float)x1, (float)y1, (float)z1).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x1, (float)y2, (float)z1).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x2, (float)y1, (float)z1).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x2, (float)y2, (float)z1).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x2, (float)y1, (float)z2).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x2, (float)y2, (float)z2).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x1, (float)y1, (float)z2).color(r, g, b, a).normal(0f, 1f, 0f);
        consumer.vertex(matrix, (float)x1, (float)y2, (float)z2).color(r, g, b, a).normal(0f, 1f, 0f);
    }
}
