package com.astraclient.module.impl.player;

import com.astraclient.pathfinding.PathFinder;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.fluid.Fluids;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Random;

public final class AutoFishHandler {
    private static final AutoFishHandler instance = new AutoFishHandler();
    private static final Random RNG = new Random();

    private boolean active;
    private long minReactionMs = 150;
    private long maxReactionMs = 300;
    private boolean holdSneak;
    private boolean autoWiggle;
    private boolean smartPathfinding;

    private long biteTime;
    private long lastActionTime;
    private long castTime;
    private long noFishTimeout = 15000;
    private boolean reeling;
    private boolean pendingRecast;
    private long recastTime;
    private boolean pendingRestoreSneak;
    private int wiggleTicks;
    private long ignoreSoundsUntil;
    private int wiggleInterval = 40;

    private List<BlockPos> waterPath;
    private int waterPathIndex;
    private int waterPathRecalcTimer;
    private boolean pathfindingToWater;
    private long pathfindingStartTime;

    private PacketListener packetListener;

    private AutoFishHandler() {}

    public static AutoFishHandler getInstance() { return instance; }

    public void setActive(boolean active) {
        this.active = active;
        if (!active) reset();
    }

    public boolean isActive() { return active; }

    public void setReactionRange(long min, long max) { this.minReactionMs = min; this.maxReactionMs = max; }

    public void setHoldSneak(boolean hold) { this.holdSneak = hold; }

    public void setAutoWiggle(boolean wiggle) { this.autoWiggle = wiggle; }

    public void setSmartPathfinding(boolean enabled) { this.smartPathfinding = enabled; }

    public void setPacketListener(PacketListener listener) { this.packetListener = listener; }

    public boolean interceptInbound(Packet<?> packet, PacketListener listener) {
        if (!active) return false;
        this.packetListener = listener;

        if (packet instanceof PlaySoundS2CPacket p) {
            if (SoundEvents.ENTITY_FISHING_BOBBER_SPLASH.equals(p.getSound())) {
                onFishBite();
            }
        }
        return false;
    }

    private void onFishBite() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        FishingBobberEntity bobber = client.player.fishHook;
        if (bobber == null) return;

        long now = System.currentTimeMillis();
        if (castTime == 0 || now < ignoreSoundsUntil) return;

        biteTime = now;

        long range = Math.max(1, maxReactionMs - minReactionMs);
        long delay = minReactionMs + (long)(RNG.nextDouble() * range);
        if (RNG.nextDouble() < 0.08) delay += RNG.nextInt(200);

        scheduleReel(delay);
    }

    private void scheduleReel(long delayMs) {
        if (reeling) return;
        reeling = true;
        lastActionTime = System.currentTimeMillis() + delayMs;
    }

    public void tick(MinecraftClient client) {
        if (!active) return;
        if (client.player == null || client.world == null) return;

        FishingBobberEntity bobber = client.player.fishHook;
        boolean hasBobber = bobber != null && bobber.isAlive();

        if (hasBobber && smartPathfinding) {
            if (!isBobberInWater(bobber, (ClientWorld) client.world)) {
                if (!pathfindingToWater) {
                    pathfindingToWater = true;
                    pathfindingStartTime = System.currentTimeMillis();
                    waterPath = null;
                }
            } else if (pathfindingToWater) {
                pathfindingToWater = false;
                waterPath = null;
                releaseKeys(client);
            }
        } else if (pathfindingToWater) {
            pathfindingToWater = false;
            waterPath = null;
            releaseKeys(client);
        }

        if (pathfindingToWater) {
            updatePathfinding(client);
            checkNoFishTimeout(client);
            checkReelAction(client);
            return;
        }

        updateSneak(client, hasBobber);
        updateWiggle(client, hasBobber);

        if (hasBobber) {
            checkNoFishTimeout(client);

            long sinceCast = System.currentTimeMillis() - castTime;
            if (castTime > 0 && sinceCast > 3000 && !reeling && !isBobberInWater(bobber, (ClientWorld) client.world)) {
                scheduleReel(50 + RNG.nextInt(150));
            }
        }

        checkReelAction(client);
    }

    private boolean isBobberInWater(FishingBobberEntity bobber, ClientWorld world) {
        BlockPos bobberPos = bobber.getBlockPos();
        for (int y = 0; y >= -2; y--) {
            BlockPos check = new BlockPos(bobberPos.getX(), bobberPos.getY() + y, bobberPos.getZ());
            BlockState state = world.getBlockState(check);
            if (state.isOf(Blocks.WATER) || state.getFluidState().isOf(Fluids.WATER) || state.getFluidState().isOf(Fluids.FLOWING_WATER)) {
                return true;
            }
        }
        return false;
    }

    private void updatePathfinding(MinecraftClient client) {
        long now = System.currentTimeMillis();
        if (now - pathfindingStartTime > 30000) {
            pathfindingToWater = false;
            waterPath = null;
            releaseKeys(client);
            return;
        }

        ClientWorld world = (ClientWorld) client.world;

        if (waterPathRecalcTimer > 0) {
            waterPathRecalcTimer--;
        }

        if (waterPath == null || waterPathRecalcTimer <= 0 || waterPathIndex >= waterPath.size()) {
            BlockPos nearestWater = findNearestWater(world, client.player.getBlockPos(), 32);
            if (nearestWater == null) {
                pathfindingToWater = false;
                releaseKeys(client);
                return;
            }

            BlockPos start = PathFinder.findStandable(world, client.player.getBlockPos());
            if (start == null) start = client.player.getBlockPos();
            BlockPos goal = PathFinder.findGoalWalkable(world, nearestWater, 1.0);
            if (goal == null) goal = nearestWater;

            waterPath = PathFinder.findPath(world, start, goal, 5000, 1, true);
            waterPathIndex = 0;
            waterPathRecalcTimer = 20 + RNG.nextInt(10);

            if (waterPath == null || waterPath.isEmpty()) {
                releaseKeys(client);
                return;
            }
        }

        BlockPos waypoint = waterPath.get(waterPathIndex);
        Vec3d wpCenter = new Vec3d(waypoint.getX() + 0.5, waypoint.getY() + 1.0, waypoint.getZ() + 0.5);
        Vec3d playerCenter = client.player.getBoundingBox().getCenter();
        Vec3d delta = wpCenter.subtract(playerCenter);
        double wpDist = Math.sqrt(delta.x * delta.x + delta.z * delta.z);

        if (wpDist < 2.0) {
            waterPathIndex++;
            if (waterPathIndex >= waterPath.size()) {
                releaseKeys(client);
                waterPath = null;
                return;
            }
            waypoint = waterPath.get(waterPathIndex);
            wpCenter = new Vec3d(waypoint.getX() + 0.5, waypoint.getY() + 1.0, waypoint.getZ() + 0.5);
            delta = wpCenter.subtract(client.player.getBoundingBox().getCenter());
        }

        float targetYaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float targetPitch = (float) Math.toDegrees(-Math.atan2(delta.y, Math.sqrt(delta.x * delta.x + delta.z * delta.z)));
        client.player.setYaw(targetYaw);
        client.player.setPitch(MathHelper.clamp(targetPitch, -90f, 90f));

        client.options.forwardKey.setPressed(true);

        boolean needsJump = waypoint.getY() >= client.player.getBlockPos().getY() + 1;
        boolean stuckAtWall = client.player.horizontalCollision && client.player.isOnGround();
        if ((needsJump || stuckAtWall) && client.player.isOnGround()) {
            client.player.jump();
        }
    }

    private BlockPos findNearestWater(ClientWorld world, BlockPos origin, int radius) {
        BlockPos nearest = null;
        double nearestDist = Double.MAX_VALUE;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                for (int y = -3; y <= 3; y++) {
                    BlockPos check = new BlockPos(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    BlockState state = world.getBlockState(check);
                    if (state.isOf(Blocks.WATER) || state.getFluidState().isOf(Fluids.WATER) || state.getFluidState().isOf(Fluids.FLOWING_WATER)) {
                        double dist = Math.sqrt(x * x + y * y + z * z);
                        if (dist < nearestDist) {
                            nearestDist = dist;
                            nearest = check;
                        }
                    }
                }
            }
        }
        return nearest;
    }

    private void releaseKeys(MinecraftClient client) {
        client.options.forwardKey.setPressed(false);
        client.options.sprintKey.setPressed(false);
        client.options.jumpKey.setPressed(false);
    }

    private void updateSneak(MinecraftClient client, boolean hasBobber) {
        if (holdSneak) {
            client.options.sneakKey.setPressed(hasBobber);
        } else if (pendingRestoreSneak) {
            client.options.sneakKey.setPressed(false);
            pendingRestoreSneak = false;
        }
    }

    private void updateWiggle(MinecraftClient client, boolean hasBobber) {
        if (!autoWiggle || !hasBobber) return;

        wiggleTicks++;
        if (wiggleTicks >= wiggleInterval) {
            wiggleTicks = 0;
            wiggleInterval = 30 + RNG.nextInt(50);

            if (RNG.nextDouble() < 0.6) {
                float yawShift = (RNG.nextFloat() - 0.5f) * 0.6f;
                float pitchShift = (RNG.nextFloat() - 0.5f) * 0.4f;
                client.player.setYaw(client.player.getYaw() + yawShift);
                client.player.setPitch(Math.max(-90f, Math.min(90f, client.player.getPitch() + pitchShift)));
            }
        }
    }

    private void checkNoFishTimeout(MinecraftClient client) {
        if (castTime == 0) return;
        long now = System.currentTimeMillis();
        if (now - castTime > noFishTimeout && !reeling) {
            scheduleReel(50 + RNG.nextInt(100));
        }
    }

    private void checkReelAction(MinecraftClient client) {
        long now = System.currentTimeMillis();

        if (pendingRecast && now >= recastTime) {
            pendingRecast = false;
            Hand hand = rodHand(client);
            if (hand != null) {
                client.interactionManager.interactItem(client.player, hand);
                onCastLine();
            }
            return;
        }

        if (!reeling) return;
        if (now < lastActionTime) return;

        Hand hand = rodHand(client);
        if (hand == null) {
            reeling = false;
            return;
        }

        client.interactionManager.interactItem(client.player, hand);
        client.player.swingHand(Hand.MAIN_HAND);
        reeling = false;
        biteTime = 0;

        long recastDelay = 400 + RNG.nextInt(600);
        recastTime = now + recastDelay;
        pendingRecast = true;
    }

    private Hand rodHand(MinecraftClient client) {
        if (client.player.getMainHandStack().isOf(Items.FISHING_ROD)) {
            if (client.player.getMainHandStack().getMaxDamage() - client.player.getMainHandStack().getDamage() > 1) {
                return Hand.MAIN_HAND;
            }
        }
        if (client.player.getOffHandStack().isOf(Items.FISHING_ROD)) {
            if (client.player.getOffHandStack().getMaxDamage() - client.player.getOffHandStack().getDamage() > 1) {
                return Hand.OFF_HAND;
            }
        }
        return null;
    }

    public void onCastLine() {
        if (!active) return;
        long now = System.currentTimeMillis();
        castTime = now;
        biteTime = 0;
        reeling = false;
        ignoreSoundsUntil = now + 2500;
    }

    private void reset() {
        biteTime = 0;
        lastActionTime = 0;
        castTime = 0;
        reeling = false;
        pendingRecast = false;
        wiggleTicks = 0;
        ignoreSoundsUntil = 0;
        pendingRestoreSneak = false;
        pathfindingToWater = false;
        waterPath = null;
        waterPathIndex = 0;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.options != null) {
            client.options.sneakKey.setPressed(false);
        }
        releaseKeys(client);
    }
}
