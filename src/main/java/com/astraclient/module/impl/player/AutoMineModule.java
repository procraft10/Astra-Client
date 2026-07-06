package com.astraclient.module.impl.player;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Hand;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

public final class AutoMineModule extends Module {
    private final NumberSetting range = setting(new NumberSetting("Range", 4.5, 1.0, 6.0, 0.5, "Maximum distance to break blocks"));
    private final BoolSetting instant = setting(new BoolSetting("Instant", false, "Break blocks instantly in one tick"));
    private final BoolSetting rotate = setting(new BoolSetting("Rotate", false, "Rotate towards the block being mined"));
    private final BoolSetting requireClick = setting(new BoolSetting("Require click", false, "Only break while holding attack key"));

    private BlockPos currentTarget;

    public AutoMineModule() {
        super("AutoMine", "Automatically breaks the targeted block.", Category.PLAYER);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.interactionManager == null || client.world == null) return;

        if (requireClick.get() && !client.options.attackKey.isPressed()) {
            if (currentTarget != null) {
                client.interactionManager.cancelBlockBreaking();
                currentTarget = null;
            }
            return;
        }

        HitResult hit = client.crosshairTarget;
        if (hit == null || hit.getType() != HitResult.Type.BLOCK) {
            if (currentTarget != null) {
                client.interactionManager.cancelBlockBreaking();
                currentTarget = null;
            }
            return;
        }

        BlockHitResult blockHit = (BlockHitResult) hit;
        BlockPos pos = blockHit.getBlockPos();
        BlockState state = client.world.getBlockState(pos);

        if (state.isAir()) {
            if (currentTarget != null) {
                client.interactionManager.cancelBlockBreaking();
                currentTarget = null;
            }
            return;
        }

        double dist = client.player.squaredDistanceTo(pos.toCenterPos());
        if (Math.sqrt(dist) > range.get()) {
            if (currentTarget != null) {
                client.interactionManager.cancelBlockBreaking();
                currentTarget = null;
            }
            return;
        }

        if (!pos.equals(currentTarget)) {
            client.interactionManager.cancelBlockBreaking();
            currentTarget = pos;
        }

        if (instant.get()) {
            client.interactionManager.breakBlock(pos);
            client.player.swingHand(Hand.MAIN_HAND);
            currentTarget = null;
        } else {
            client.interactionManager.updateBlockBreakingProgress(pos, blockHit.getSide());
            client.player.swingHand(Hand.MAIN_HAND);
        }
    }
}
