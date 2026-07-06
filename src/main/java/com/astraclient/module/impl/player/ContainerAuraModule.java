package com.astraclient.module.impl.player;

import com.astraclient.gui.SimulatedChestOverlay;
import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.impl.combat.Rotation;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.ModeSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.rotation.RotationManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.block.*;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import org.joml.Matrix4f;

import java.util.*;

public final class ContainerAuraModule extends Module {

    private final BoolSetting openChests = setting(new BoolSetting("Chests", true, "Open chests and trapped chests"));
    private final BoolSetting openFurnaces = setting(new BoolSetting("Furnaces", true, "Open furnaces, blast furnaces, and smokers"));
    private final BoolSetting openShulkers = setting(new BoolSetting("Shulkers", true, "Open shulker boxes"));
    private final BoolSetting openEnderChests = setting(new BoolSetting("Ender Chests", false, "Open ender chests"));
    private final BoolSetting openBarrels = setting(new BoolSetting("Barrels", true, "Open barrels"));
    private final BoolSetting openHoppers = setting(new BoolSetting("Hoppers", false, "Open hoppers, droppers, and dispensers"));
    private final BoolSetting openBrewing = setting(new BoolSetting("Brewing Stands", true, "Open brewing stands"));
    private final BoolSetting openOther = setting(new BoolSetting("Other", false, "Open other containers (beacons, crafting tables, etc.)"));

    private final NumberSetting range = setting(new NumberSetting("Range", 4.5, 1.0, 6.0, 0.1, "Maximum distance to open containers"));
    private final IntSetting delayMin = setting(new IntSetting("Delay Min (ticks)", 8, 1, 40, 1, "Minimum delay between opens"));
    private final IntSetting delayMax = setting(new IntSetting("Delay Max (ticks)", 14, 1, 40, 1, "Maximum delay between opens"));
    private final BoolSetting blacklistOpened = setting(new BoolSetting("Blacklist Opened", false, "Skip containers that have already been opened"));
    private final BoolSetting hideScreen = setting(new BoolSetting("Hide Screen", true, "Suppress container GUI and show inventory HUD overlay instead"));
    private final BoolSetting closeOnFull = setting(new BoolSetting("Close On Full", true, "Auto-close when inventory is full"));
    private final BoolSetting cancelMovement = setting(new BoolSetting("Cancel Movement", false, "Cancel movement while opening containers"));
    private final BoolSetting highlightContainer = setting(new BoolSetting("Highlight Container", true, "Highlight the container being opened"));

    private final ModeSetting rotationMode = setting(new ModeSetting("Rotation", "Silent",
        new String[]{"Silent", "Normal", "Off"}, "Rotation mode: Silent=packet, Normal=client, Off=no rotate"));
    private final NumberSetting minRotationSpeed = setting(new NumberSetting("Min Rotation Speed", 30.0, 1.0, 100.0, 1.0, "Minimum rotation speed (1=slow, 100=instant)"));
    private final NumberSetting maxRotationSpeed = setting(new NumberSetting("Max Rotation Speed", 60.0, 1.0, 100.0, 1.0, "Maximum rotation speed (1=slow, 100=instant)"));
    private final NumberSetting rotationRandomization = setting(new NumberSetting("Rotation Randomization", 0.0, 0.0, 0.5, 0.05, "Random offset applied to aim point"));
    private final NumberSetting humanization = setting(new NumberSetting("Humanization", 0.0, 0.0, 5.0, 0.1, "Random yaw/pitch jitter on each tick"));

    private int delayTimer;
    private BlockPos lastTarget;
    private final Set<BlockPos> opened = new HashSet<>();
    private final Random rng = new Random();
    private float currentRotationSpeed;
    private int speedRefreshTimer;
    private Rotation currentRotation;
    private float currentRandX;
    private float currentRandY;
    private float currentRandZ;

    private float jitterYaw;
    private float jitterPitch;
    private boolean overshooting;
    private int overshootTicks;
    private float overshootYawOffset;
    private float overshootPitchOffset;
    private float microJitterYaw;
    private float microJitterPitch;
    private int hudVisibleTicks;

    private boolean movementCancelled;
    private boolean registeredStartTick;
    private boolean registeredRender;
    private static ContainerAuraModule instance;

    public ContainerAuraModule() {
        super("ContainerAura", "Automatically opens nearby containers.", Category.PLAYER);
        instance = this;
    }

    public static ContainerAuraModule getInstance() { return instance; }
    public boolean isSimulateOpen() { return hideScreen.get(); }
    public boolean isHudVisible() { return hudVisibleTicks > 0; }
    public static void blacklistPosition() {
        if (instance != null && instance.lastTarget != null) {
            instance.opened.add(instance.lastTarget);
        }
    }

    private void onStartTick(MinecraftClient client) {
        if (!enabled() || client.player == null) return;
        if (cancelMovement.get() && movementCancelled) {
            forceSuppressMovement(client);
        }
    }

    private void suppressMovement(MinecraftClient client) {
        if (!cancelMovement.get()) return;
        movementCancelled = true;
        forceSuppressMovement(client);
    }

    private void forceSuppressMovement(MinecraftClient client) {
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

    @Override
    public void onEnable(MinecraftClient client) {
        SimulatedChestOverlay.register();
        delayTimer = 0;
        lastTarget = null;
        opened.clear();
        hudVisibleTicks = 0;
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
        movementCancelled = false;
        if (!registeredStartTick) {
            ClientTickEvents.START_CLIENT_TICK.register(this::onStartTick);
            registeredStartTick = true;
        }
        if (!registeredRender) {
            WorldRenderEvents.BEFORE_DEBUG_RENDER.register(this::onWorldRender);
            registeredRender = true;
        }
    }

    @Override
    public void onDisable(MinecraftClient client) {
        restoreMovement(client);
        if (client.player != null && isContainerHandler(client.player.currentScreenHandler, client)) {
            client.player.closeHandledScreen();
        }
        delayTimer = 0;
        lastTarget = null;
        opened.clear();
        hudVisibleTicks = 0;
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

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null || client.interactionManager == null) return;

        boolean chestOpen = client.player.currentScreenHandler != client.player.playerScreenHandler
            && isContainerHandler(client.player.currentScreenHandler, client);

        // Wait for ChestLooter to finish looting before opening next container
        if (chestOpen) {
            // Check if inventory is full and auto-close
            if (closeOnFull.get() && isInventoryFull(client)) {
                if (lastTarget != null) opened.add(lastTarget);
                client.player.closeHandledScreen();
                client.mouse.lockCursor();
                return;
            }
            // Close container if user presses Escape or opens inventory
            if (client.options.inventoryKey.wasPressed() || org.lwjgl.glfw.GLFW.glfwGetKey(client.getWindow().getHandle(), org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) == 1) {
                client.player.closeHandledScreen();
                client.mouse.lockCursor();
            } else {
                RotationManager.tick();
                RotationManager.register();
                updateRotation(client);
                return;
            }
        }

        if (client.currentScreen != null) return;

        if (speedRefreshTimer-- <= 0) {
            speedRefreshTimer = 5;
            randomizeRotationSpeed();
        }

        if (hudVisibleTicks > 0) hudVisibleTicks--;

        RotationManager.tick();
        RotationManager.register();

        if (delayTimer > 0) {
            delayTimer--;
            updateRotation(client);
            return;
        }

        BlockPos target = findBestContainer(client);
        if (target == null) return;

        lastTarget = target;
        interactOrRotate(client, target);

        if (blacklistOpened.get()) opened.add(target);

        int min = Math.min(delayMin.get(), delayMax.get());
        int max = Math.max(delayMin.get(), delayMax.get());
        delayTimer = min + (min >= max ? 0 : rng.nextInt(max - min + 1));
    }

    private void interactOrRotate(MinecraftClient client, BlockPos target) {
        if (hideScreen.get()) suppressMovement(client);

        if ("Off".equals(rotationMode.get())) {
            Vec3d center = Vec3d.ofCenter(target);
            BlockHitResult hit = new BlockHitResult(center, Direction.UP, target, false);
            client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND, hit);
            client.player.swingHand(Hand.MAIN_HAND);
            return;
        }

        Vec3d eyes = client.player.getEyePos();
        BlockHitResult hitResult = raytraceBlock(client, target);
        Vec3d targetPoint;
        if (hitResult != null) {
            targetPoint = hitResult.getPos().add(currentRandX, currentRandY, currentRandZ);
        } else {
            targetPoint = new Vec3d(
                target.getX() + 0.5 + currentRandX,
                target.getY() + 0.5 + currentRandY,
                target.getZ() + 0.5 + currentRandZ
            );
        }

        Rotation targetRot = Rotation.fromRotationVec(targetPoint.subtract(eyes));
        targetRot = targetRot.normalize(
            currentRotation != null ? currentRotation.yaw() : client.player.getYaw(),
            currentRotation != null ? currentRotation.pitch() : client.player.getPitch()
        );

        float sendYaw = MathHelper.wrapDegrees(targetRot.yaw());
        float sendPitch = MathHelper.clamp(targetRot.pitch(), -90f, 90f);

        if ("Normal".equals(rotationMode.get())) {
            client.player.setYaw(sendYaw);
            client.player.setPitch(sendPitch);
        } else {
            RotationManager.sendPacket(sendYaw, sendPitch, "Normal");
        }
        currentRotation = new Rotation(sendYaw, sendPitch);

        Vec3d hitPos = new Vec3d(targetPoint.x, targetPoint.y, targetPoint.z);
        BlockHitResult hit = new BlockHitResult(hitPos, Direction.UP, target, false);
        client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND, hit);
        client.player.swingHand(Hand.MAIN_HAND);
    }

    private void updateRotation(MinecraftClient client) {
        if ("Off".equals(rotationMode.get()) || currentRotation == null) return;

        Vec3d eyes = client.player.getEyePos();
        Vec3d center = Vec3d.ofCenter(lastTarget != null ? lastTarget : client.player.getBlockPos());
        Vec3d targetPoint = new Vec3d(
            center.x + currentRandX,
            center.y + 0.2 + currentRandY,
            center.z + currentRandZ
        );

        Rotation targetRot = Rotation.fromRotationVec(targetPoint.subtract(eyes));
        targetRot = targetRot.normalize(currentRotation.yaw(), currentRotation.pitch());

        float speedMul = 0.5625f;
        Rotation smoothed = smoothRotation(currentRotation, targetRot, speedMul);
        currentRotation = smoothed.normalize(currentRotation.yaw(), currentRotation.pitch());

        if (humanization.get() > 0) {
            float strength = humanization.get().floatValue() * 0.35f;
            float tYaw = (rng.nextFloat() - 0.5f) * 2 * strength;
            float tPitch = (rng.nextFloat() - 0.5f) * 2 * strength;
            float smoothing = 0.06f;
            jitterYaw += (tYaw - jitterYaw) * smoothing;
            jitterPitch += (tPitch - jitterPitch) * smoothing;
            currentRotation = new Rotation(
                currentRotation.yaw() + jitterYaw,
                MathHelper.clamp(currentRotation.pitch() + jitterPitch, -90f, 90f)
            );
        } else {
            jitterYaw = 0;
            jitterPitch = 0;
        }

        float sendYaw = MathHelper.wrapDegrees(currentRotation.yaw());
        float sendPitch = MathHelper.clamp(currentRotation.pitch(), -90f, 90f);

        if ("Normal".equals(rotationMode.get())) {
            client.player.setYaw(sendYaw);
            client.player.setPitch(sendPitch);
        }
    }

    private Rotation smoothRotation(Rotation from, Rotation target, float speedMul) {
        float yawDiff = MathHelper.wrapDegrees(target.yaw() - from.yaw());
        float pitchDiff = MathHelper.wrapDegrees(target.pitch() - from.pitch());
        float remaining = Math.max(Math.abs(yawDiff), Math.abs(pitchDiff));

        if (remaining < 0.001f) return from;

        float maxStep = currentRotationSpeed * speedMul * 0.05f;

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

    private BlockHitResult raytraceBlock(MinecraftClient client, BlockPos pos) {
        Vec3d eyes = client.player.getEyePos();
        BlockHitResult bestHit = null;
        double bestDist = Double.MAX_VALUE;

        Vec3d[] targets = new Vec3d[]{
            pos.toCenterPos(),
            new Vec3d(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5),
            new Vec3d(pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5),
            new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5),
        };

        for (Vec3d target : targets) {
            var hit = client.world.raycast(new net.minecraft.world.RaycastContext(
                eyes, target,
                net.minecraft.world.RaycastContext.ShapeType.OUTLINE,
                net.minecraft.world.RaycastContext.FluidHandling.NONE,
                client.player
            ));
            if (hit != null && hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) {
                double dist = eyes.distanceTo(hit.getPos());
                if (dist < bestDist) {
                    bestDist = dist;
                    bestHit = hit;
                }
            }
        }
        return bestHit;
    }

    private BlockPos findBestContainer(MinecraftClient client) {
        BlockPos playerPos = client.player.getBlockPos();
        int r = (int) Math.ceil(range.get());
        double rangeSq = range.get() * range.get();

        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;

        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    BlockPos pos = playerPos.add(x, y, z);
                    if (!client.world.isChunkLoaded(pos)) continue;
                    double d = playerPos.getSquaredDistance(pos);
                    if (d > rangeSq) continue;
                    BlockState state = client.world.getBlockState(pos);
                    if (!isTargetContainer(state.getBlock())) continue;
                    if (blacklistOpened.get() && opened.contains(pos)) continue;
                    if (d < bestDist && !pos.equals(lastTarget)) {
                        best = pos;
                        bestDist = d;
                    }
                }
            }
        }

        if (best == null && lastTarget != null) {
            double d = playerPos.getSquaredDistance(lastTarget);
            if (d <= rangeSq && client.world.isChunkLoaded(lastTarget)) {
                BlockState state = client.world.getBlockState(lastTarget);
                if (isTargetContainer(state.getBlock())
                    && !(blacklistOpened.get() && opened.contains(lastTarget))) {
                    best = lastTarget;
                }
            }
        }

        return best;
    }

    private boolean isContainerHandler(ScreenHandler handler, MinecraftClient client) {
        if (handler == client.player.playerScreenHandler) return false;
        String name = handler.getClass().getSimpleName().toLowerCase();
        if (name.contains("crafting")) return false;
        if (name.contains("anvil")) return false;
        if (name.contains("enchantment")) return false;
        if (name.contains("grindstone")) return false;
        if (name.contains("loom")) return false;
        if (name.contains("stonecutter")) return false;
        if (name.contains("cartography")) return false;
        if (name.contains("smithing")) return false;
        return true;
    }

    private boolean isTargetContainer(Block block) {
        if (block instanceof ShulkerBoxBlock) return openShulkers.get();

        if (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST) return openChests.get();
        if (block == Blocks.ENDER_CHEST) return openEnderChests.get();
        if (block == Blocks.FURNACE || block == Blocks.BLAST_FURNACE || block == Blocks.SMOKER) return openFurnaces.get();
        if (block == Blocks.BARREL) return openBarrels.get();
        if (block == Blocks.HOPPER || block == Blocks.DROPPER || block == Blocks.DISPENSER) return openHoppers.get();
        if (block == Blocks.BREWING_STAND) return openBrewing.get();

        if (openOther.get()) {
            return block == Blocks.BEACON
                || block == Blocks.CRAFTING_TABLE
                || block instanceof AnvilBlock
                || block == Blocks.ENCHANTING_TABLE
                || block == Blocks.GRINDSTONE
                || block == Blocks.LOOM
                || block == Blocks.STONECUTTER
                || block == Blocks.CARTOGRAPHY_TABLE
                || block == Blocks.SMITHING_TABLE;
        }

        return false;
    }

    private boolean isInventoryFull(MinecraftClient client) {
        if (client.player == null) return false;
        var inv = client.player.getInventory();
        for (int i = 0; i < 36; i++) {
            if (inv.getStack(i).isEmpty()) return false;
        }
        return true;
    }

    private void onWorldRender(WorldRenderContext context) {
        if (!enabled() || !highlightContainer.get() || lastTarget == null || MinecraftClient.getInstance().player == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        VertexConsumerProvider vcp = context.consumers();
        if (vcp == null) return;
        Matrix4f matrix = context.matrices().peek().getPositionMatrix();
        VertexConsumer consumer = vcp.getBuffer(RenderLayer.LINES);
        Vec3d camera = client.gameRenderer.getCamera().getPos();
        renderHighlight(camera, matrix, consumer, lastTarget);
    }

    private void renderHighlight(Vec3d camera, Matrix4f matrix, VertexConsumer consumer, BlockPos pos) {
        double x = pos.getX() - camera.x;
        double y = pos.getY() - camera.y;
        double z = pos.getZ() - camera.z;

        BlockState state = MinecraftClient.getInstance().world != null
            ? MinecraftClient.getInstance().world.getBlockState(pos) : null;

        if (state != null && state.getBlock() instanceof ChestBlock) {
            ChestType type = state.get(ChestBlock.CHEST_TYPE);
            if (type != ChestType.SINGLE) {
                Direction facing = state.get(ChestBlock.FACING);
                Direction otherDir = type == ChestType.LEFT ? facing.rotateYClockwise() : facing.rotateYCounterclockwise();
                BlockPos otherPos = pos.offset(otherDir);
                BlockPos min = new BlockPos(
                    Math.min(pos.getX(), otherPos.getX()),
                    Math.min(pos.getY(), otherPos.getY()),
                    Math.min(pos.getZ(), otherPos.getZ())
                );
                BlockPos max = new BlockPos(
                    Math.max(pos.getX(), otherPos.getX()) + 1,
                    Math.max(pos.getY(), otherPos.getY()) + 1,
                    Math.max(pos.getZ(), otherPos.getZ()) + 1
                );
                renderBox(matrix, consumer,
                    (float)(min.getX() - camera.x), (float)(min.getY() - camera.y), (float)(min.getZ() - camera.z),
                    (float)(max.getX() - camera.x), (float)(max.getY() - camera.y), (float)(max.getZ() - camera.z));
                return;
            }
        }

        renderBox(matrix, consumer, (float)x, (float)y, (float)z, (float)(x + 1), (float)(y + 1), (float)(z + 1));
    }

    private void renderBox(Matrix4f matrix, VertexConsumer consumer, float x1, float y1, float z1, float x2, float y2, float z2) {
        float r = 1f, g = 0f, b = 0f, a = 1f;

        consumer.vertex(matrix, x1, y1, z1).color(r, g, b, a).normal(0, -1, 0);
        consumer.vertex(matrix, x2, y1, z1).color(r, g, b, a).normal(0, -1, 0);
        consumer.vertex(matrix, x2, y1, z2).color(r, g, b, a).normal(0, -1, 0);
        consumer.vertex(matrix, x1, y1, z2).color(r, g, b, a).normal(0, -1, 0);

        consumer.vertex(matrix, x1, y2, z1).color(r, g, b, a).normal(0, 1, 0);
        consumer.vertex(matrix, x2, y2, z1).color(r, g, b, a).normal(0, 1, 0);
        consumer.vertex(matrix, x2, y2, z2).color(r, g, b, a).normal(0, 1, 0);
        consumer.vertex(matrix, x1, y2, z2).color(r, g, b, a).normal(0, 1, 0);

        consumer.vertex(matrix, x1, y1, z1).color(r, g, b, a).normal(-1, 0, 0);
        consumer.vertex(matrix, x1, y2, z1).color(r, g, b, a).normal(-1, 0, 0);
        consumer.vertex(matrix, x1, y2, z2).color(r, g, b, a).normal(-1, 0, 0);
        consumer.vertex(matrix, x1, y1, z2).color(r, g, b, a).normal(-1, 0, 0);

        consumer.vertex(matrix, x1, y1, z2).color(r, g, b, a).normal(0, 0, 1);
        consumer.vertex(matrix, x2, y1, z2).color(r, g, b, a).normal(0, 0, 1);
        consumer.vertex(matrix, x2, y2, z2).color(r, g, b, a).normal(0, 0, 1);
        consumer.vertex(matrix, x1, y2, z2).color(r, g, b, a).normal(0, 0, 1);

        consumer.vertex(matrix, x1, y1, z1).color(r, g, b, a).normal(0, 0, -1);
        consumer.vertex(matrix, x2, y1, z1).color(r, g, b, a).normal(0, 0, -1);
        consumer.vertex(matrix, x2, y2, z1).color(r, g, b, a).normal(0, 0, -1);
        consumer.vertex(matrix, x1, y2, z1).color(r, g, b, a).normal(0, 0, -1);

        consumer.vertex(matrix, x1, y1, z2).color(r, g, b, a).normal(0, 0, 1);
        consumer.vertex(matrix, x2, y1, z2).color(r, g, b, a).normal(0, 0, 1);
        consumer.vertex(matrix, x2, y2, z2).color(r, g, b, a).normal(0, 0, 1);
        consumer.vertex(matrix, x1, y2, z2).color(r, g, b, a).normal(0, 0, 1);

        consumer.vertex(matrix, x2, y1, z1).color(r, g, b, a).normal(1, 0, 0);
        consumer.vertex(matrix, x2, y2, z1).color(r, g, b, a).normal(1, 0, 0);
        consumer.vertex(matrix, x2, y2, z2).color(r, g, b, a).normal(1, 0, 0);
        consumer.vertex(matrix, x2, y1, z2).color(r, g, b, a).normal(1, 0, 0);
    }
}
