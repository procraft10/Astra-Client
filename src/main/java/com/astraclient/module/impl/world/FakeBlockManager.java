package com.astraclient.module.impl.world;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class FakeBlockManager {
    private static final FakeBlockManager INSTANCE = new FakeBlockManager();
    private final Map<BlockPos, BlockState> overrides = new ConcurrentHashMap<>();

    public static FakeBlockManager getInstance() {
        return INSTANCE;
    }

    public void setBlock(BlockPos pos, BlockState state) {
        overrides.put(pos.toImmutable(), state);
        scheduleRender(pos);
    }

    public void removeBlock(BlockPos pos) {
        overrides.remove(pos.toImmutable());
        scheduleRender(pos);
    }

    public BlockState getBlock(BlockPos pos) {
        return overrides.get(pos.toImmutable());
    }

    public boolean hasOverride(BlockPos pos) {
        return overrides.containsKey(pos.toImmutable());
    }

    public void clearAll() {
        if (overrides.isEmpty()) return;
        Set<BlockPos> keys = Set.copyOf(overrides.keySet());
        overrides.clear();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.worldRenderer != null) {
            for (BlockPos pos : keys) {
                scheduleRender(pos);
            }
        }
    }

    public Map<BlockPos, BlockState> getAll() {
        return Collections.unmodifiableMap(overrides);
    }

    public boolean isEmpty() {
        return overrides.isEmpty();
    }

    private void scheduleRender(BlockPos pos) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.worldRenderer != null) {
            client.worldRenderer.scheduleBlockRenders(
                pos.getX(), pos.getY(), pos.getZ(),
                pos.getX(), pos.getY(), pos.getZ()
            );
        }
    }
}
