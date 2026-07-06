package com.astraclient.module.impl.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class LagRangeHandler {
    private static final LagRangeHandler instance = new LagRangeHandler();

    private final Queue<TimedPacket> packetQueue = new ConcurrentLinkedQueue<>();
    private int totalBuffered;
    private volatile boolean active;
    private boolean flushing;
    private long targetDelayMs;
    private boolean jitterEnabled;
    private boolean combatDisengage;
    private boolean disengaged;
    private ClientConnection connection;
    private int packetsSentThisTick;
    private int lastTick;

    private static final int MAX_QUEUE_AGE_MS = 5000;

    private LagRangeHandler() {}

    public static LagRangeHandler getInstance() { return instance; }

    public void setActive(boolean active) {
        if (this.active && !active) {
            flushing = true;
        }
        if (!this.active && active) {
            disengaged = false;
            flushing = false;
        }
        this.active = active;
    }

    public boolean isActive() { return active; }
    public boolean isFlushing() { return flushing; }
    public void setTargetDelay(long ms) { this.targetDelayMs = ms; }
    public void setJitterEnabled(boolean v) { this.jitterEnabled = v; }
    public void setCombatDisengage(boolean v) { this.combatDisengage = v; }
    public void setConnection(ClientConnection conn) { this.connection = conn; }

    public boolean interceptOutbound(Packet<?> packet) {
        if (!active || disengaged) return false;
        if (totalBuffered >= 400) return false;

        // Only delay movement and interact packets — never delay keepalive/pong
        // as those will cause the server to disconnect for timeout
        if (packet instanceof PlayerMoveC2SPacket || packet instanceof PlayerInteractEntityC2SPacket) {
            packetQueue.add(new TimedPacket(packet, System.currentTimeMillis()));
            totalBuffered++;
            return true;
        }
        return false;
    }

    public void tick() {
        if (!active && !flushing) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        int currentTick = client.player.age;
        if (currentTick != lastTick) {
            packetsSentThisTick = 0;
            lastTick = currentTick;
        }

        if (packetQueue.isEmpty()) {
            if (flushing) {
                flushing = false;
            }
            return;
        }

        long now = System.currentTimeMillis();
        long delay = targetDelayMs;
        if (jitterEnabled) {
            delay += (long)((Math.random() - 0.5) * 30);
            if (delay < 10) delay = 10;
        }

        int maxPerTick = flushing ? 5 : 1;

        while (!packetQueue.isEmpty() && packetsSentThisTick < maxPerTick) {
            TimedPacket tp = packetQueue.peek();
            // Safety flush: if a packet has been queued for more than 5s, send it immediately
            boolean tooOld = now - tp.time > MAX_QUEUE_AGE_MS;
            if (tooOld || now - tp.time >= delay) {
                packetQueue.poll();
                totalBuffered--;
                sendPacket(tp.packet);
                packetsSentThisTick++;
            } else {
                break;
            }
        }
    }

    public void disengage() {
        if (!combatDisengage) return;
        disengaged = true;
        while (!packetQueue.isEmpty()) {
            TimedPacket tp = packetQueue.poll();
            totalBuffered--;
            sendPacket(tp.packet);
        }
    }

    public boolean hasBuffered() {
        return !packetQueue.isEmpty();
    }

    private void sendPacket(Packet<?> p) {
        if (connection != null) {
            connection.send(p);
        }
    }

    private record TimedPacket(Packet<?> packet, long time) {}
}
