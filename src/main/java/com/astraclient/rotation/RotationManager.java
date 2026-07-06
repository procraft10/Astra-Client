package com.astraclient.rotation;

import com.astraclient.module.Module;
import com.astraclient.module.impl.combat.Rotation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class RotationManager {

    // ─── Server-Side Tracking ───────────────────────────────────────────
    private static float serverYaw;
    private static float serverPitch;
    private static float lastServerYaw;
    private static float lastServerPitch;
    private static boolean overrideRequested;

    private static final List<Request> requests = new ArrayList<>();

    private static Rotation currentRotation;
    private static Rotation previousRotation;
    private static Rotation playerRotation;
    private static Rotation previousPlayerRotation;
    private static Rotation actualServerRotation = Rotation.ZERO;
    private static RotationTarget activeTarget;
    private static RotationTarget previousTarget;
    private static int resetTicks;

    private static long lastFrameTime;
    private static boolean registered;

    public static void register() {
        if (registered) return;
        registered = true;
    }

    // ─── Priority Request System ─────────────────────────────────────────

    public static void request(
        RotationTarget target,
        int priority,
        Module provider
    ) {
        if (!canUpdate()) return;
        requests.removeIf(r -> r.provider == provider);
        requests.add(new Request(target, priority, provider, 0));
        requests.sort(Comparator.comparingInt(Request::resetTicks)
            .thenComparing(Comparator.comparingInt(Request::priority).reversed()));
    }

    public static void clear(Module provider) {
        requests.removeIf(r -> r.provider == provider);
    }

    // ─── Per-Tick Update ─────────────────────────────────────────────────

    public static void tick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        // Advance reset ticks for all requests (record is immutable, replace in-place)
        for (int i = 0; i < requests.size(); i++) {
            Request req = requests.get(i);
            int updated = Math.max(0, req.resetTicks() - 1);
            requests.set(i, new Request(req.target(), req.priority(), req.provider(), updated));
        }
        requests.removeIf(r -> r.resetTicks() <= 0 && !isActive(r.target));
        requests.sort(Comparator.comparingInt(Request::resetTicks)
            .thenComparing(Comparator.comparingInt(Request::priority).reversed()));

        Request best = requests.isEmpty() ? null : requests.get(0);
        RotationTarget newTarget = best != null ? best.target : null;

        if (newTarget == null) {
            if (activeTarget != null && previousTarget == null) {
                previousTarget = activeTarget;
            }
            activeTarget = null;
            return;
        }

        previousTarget = activeTarget;
        activeTarget = newTarget;
    }

    // ─── Per-Frame Update (WorldRender) ─────────────────────────────────

    public static void frame() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        long now = System.currentTimeMillis();
        float speedMul = 1.0f;
        if (lastFrameTime != 0) {
            speedMul = Math.min(now - lastFrameTime, 50) / 50.0f;
        }
        lastFrameTime = now;

        Rotation playerRot = new Rotation(client.player.getYaw(), client.player.getPitch());
        playerRotation = playerRot;
        previousPlayerRotation = previousPlayerRotation != null ? previousPlayerRotation : playerRot;

        RotationTarget target = activeTarget != null ? activeTarget : previousTarget;
        if (target == null) {
            currentRotation = null;
            return;
        }

        Rotation from = currentRotation != null ? currentRotation : playerRot;
        boolean isFinal = activeTarget == null; // if only previousTarget remains, we're finishing

        Rotation processed = target.towards(from, isFinal);
        processed = processed.normalize(from.yaw(), from.pitch());
        float diff = processed.angleTo(playerRot);

        if (isFinal || (diff <= target.resetThreshold())) {
            currentRotation = null;
            previousTarget = null;
            activeTarget = null;
            return;
        }

        currentRotation = processed;

        // Apply movement correction
        if (target.movementCorrection() == RotationMode.CHANGELOOK) {
            client.player.setYaw(processed.yaw());
            client.player.setPitch(processed.pitch());
        }
    }

    // ─── Packet Sending ──────────────────────────────────────────────────

    public static void sendPacket(float yaw, float pitch, String packetMode) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        pitch = MathHelper.clamp(pitch, -90f, 90f);
        actualServerRotation = new Rotation(yaw, pitch, true);
        updateServerRotation(yaw, pitch);

        switch (packetMode) {
            case "Position" ->
                client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.Full(
                    client.player.getX(), client.player.getY(), client.player.getZ(),
                    yaw, pitch, client.player.isOnGround(), client.player.horizontalCollision));
            case "Mixed" -> {
                boolean flip = !(client.player.age % 2 == 0);
                client.player.networkHandler.sendPacket(
                    flip
                        ? new PlayerMoveC2SPacket.Full(client.player.getX(), client.player.getY(),
                            client.player.getZ(), yaw, pitch, client.player.isOnGround(),
                            client.player.horizontalCollision)
                        : new PlayerMoveC2SPacket.LookAndOnGround(yaw, pitch,
                            client.player.isOnGround(), client.player.horizontalCollision));
            }
            default ->
                client.player.networkHandler.sendPacket(
                    new PlayerMoveC2SPacket.LookAndOnGround(yaw, pitch,
                        client.player.isOnGround(), client.player.horizontalCollision));
        }
    }

    // ─── Server Tracking Getters/Setters ────────────────────────────────

    public static float serverYaw() { return serverYaw; }
    public static float serverPitch() { return serverPitch; }
    public static float lastServerYaw() { return lastServerYaw; }
    public static float lastServerPitch() { return lastServerPitch; }
    public static boolean shouldRedirect() { return overrideRequested; }
    public static void requestOverride(boolean active) { overrideRequested = active; }

    /** Computes GCD-fixed rotation by rounding the delta from the last sent value. */
    public static float[] computeGcdFixed(float yaw, float pitch) {
        float g = gcd();
        float fixedYaw = serverYaw + (float)(Math.round((yaw - serverYaw) / g) * g);
        float fixedPitch = serverPitch + (float)(Math.round((pitch - serverPitch) / g) * g);
        fixedPitch = MathHelper.clamp(fixedPitch, -90f, 90f);
        return new float[]{fixedYaw, fixedPitch};
    }

    /** Updates the server tracking after a rotation packet is sent. */
    public static void updateServerRotation(float yaw, float pitch) {
        lastServerYaw = serverYaw;
        lastServerPitch = serverPitch;
        serverYaw = yaw;
        serverPitch = pitch;
    }

    public static void resetServerRotation() {
        serverYaw = 0;
        serverPitch = 0;
        lastServerYaw = 0;
        lastServerPitch = 0;
        overrideRequested = false;
    }

    // ─── Getters ─────────────────────────────────────────────────────────

    public static Rotation currentRotation() { return currentRotation; }
    public static Rotation serverRotation() { return actualServerRotation; }
    public static RotationTarget activeTarget() { return activeTarget; }

    public static float gcd() {
        MinecraftClient client = MinecraftClient.getInstance();
        double f = client.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
        return (float)(f * f * f * 8.0 * 0.15);
    }

    // ─── Internals ───────────────────────────────────────────────────────

    private static boolean canUpdate() {
        MinecraftClient c = MinecraftClient.getInstance();
        return c.player != null && !c.player.isDead() && !c.player.isSpectator();
    }

    private static boolean isActive(RotationTarget t) {
        return t == activeTarget || t == previousTarget;
    }

    private record Request(RotationTarget target, int priority, Module provider, int resetTicks) {}
}
