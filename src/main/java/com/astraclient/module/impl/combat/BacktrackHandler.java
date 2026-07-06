package com.astraclient.module.impl.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityPositionS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPositionSyncS2CPacket;

import net.minecraft.util.math.Vec3d;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class BacktrackHandler {
    private static final BacktrackHandler instance = new BacktrackHandler();

    // Delayed packets per entity — held for replay after a configurable delay
    private final Map<Integer, Queue<DelayedPacket>> delayedPackets = new ConcurrentHashMap<>();
    // Cached frozen positions from cancelled packets, used for rendering ghost hitbox
    private final Map<Integer, Vec3d> frozenPositions = new ConcurrentHashMap<>();

    private volatile boolean active;
    private int maxDelayTicks; // 50ms per tick

    private BacktrackHandler() {}

    public static BacktrackHandler getInstance() { return instance; }

    public void setActive(boolean active) {
        if (this.active && !active) flushAll();
        this.active = active;
    }

    public boolean isActive() { return active; }
    public void setMaxDelayTicks(int ticks) { this.maxDelayTicks = ticks; }

    /**
     * Intercepts inbound entity position packets.
     * Returns true if the packet should be cancelled (held for delayed replay).
     */
    public boolean interceptInbound(Packet<?> packet, PacketListener listener) {
        if (!active) return false;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return false;

        int entityId = extractEntityId(packet);
        if (entityId == -1 || entityId == client.player.getId()) return false;

        Entity entity = client.world.getEntityById(entityId);
        if (entity == null) return false;

        // Snapshot the entity's current (pre-update) position for ghost rendering
        frozenPositions.put(entityId, new Vec3d(entity.getX(), entity.getY(), entity.getZ()));

        // Store packet for delayed replay
        delayedPackets.computeIfAbsent(entityId, k -> new ConcurrentLinkedQueue<>())
            .add(new DelayedPacket(packet, listener, System.currentTimeMillis()));

        return true; // caller should cancel the packet
    }

    /**
     * Called every module tick. Releases packets whose delay has expired.
     */
    public void tick() {
        if (!active) return;
        long now = System.currentTimeMillis();
        long maxAge = maxDelayTicks * 50L;

        var iter = delayedPackets.entrySet().iterator();
        while (iter.hasNext()) {
            Map.Entry<Integer, Queue<DelayedPacket>> entry = iter.next();
            int entityId = entry.getKey();
            Queue<DelayedPacket> queue = entry.getValue();
            boolean changed = false;
            while (!queue.isEmpty() && now - queue.peek().time > maxAge) {
                releasePacket(queue.poll());
                changed = true;
            }
            if (changed && queue.isEmpty()) {
                iter.remove();
                frozenPositions.remove(entityId);
            }
        }
    }

    /**
     * Release all held packets immediately.
     */
    public void flushAll() {
        for (Queue<DelayedPacket> queue : delayedPackets.values()) {
            while (!queue.isEmpty()) releasePacket(queue.poll());
        }
        delayedPackets.clear();
        frozenPositions.clear();
    }

    /**
     * Release all held packets for a specific entity immediately.
     */
    public void flush(int entityId) {
        Queue<DelayedPacket> queue = delayedPackets.get(entityId);
        if (queue != null) {
            while (!queue.isEmpty()) releasePacket(queue.poll());
            delayedPackets.remove(entityId);
            frozenPositions.remove(entityId);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void releasePacket(DelayedPacket dp) {
        ((Packet) dp.packet).apply(dp.listener);
    }

    /** Returns the frozen (backtracked) position for ghost rendering, or null. */
    public Vec3d getBacktrackPosition(int entityId) {
        if (!active) return null;
        return frozenPositions.get(entityId);
    }

    /** Whether this entity has queued / frozen backtrack data. */
    public boolean hasBacktrackHistory(int entityId) {
        return delayedPackets.containsKey(entityId);
    }

    private int extractEntityId(Packet<?> packet) {
        if (packet instanceof EntityPositionS2CPacket p) return p.entityId();
        if (packet instanceof EntityPositionSyncS2CPacket p) return p.id();
        return -1;
    }

    private record DelayedPacket(Packet<?> packet, PacketListener listener, long time) {}
}
