package com.astraclient.module.impl.world;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.util.GhostSwap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public final class AutoBarrierModule extends Module {
    private final NumberSetting radius = setting(new NumberSetting("Radius", 1.0, 1.0, 4.0, 1.0, "Radius of barrier placement around player"));
    private final NumberSetting placeDelay = setting(new NumberSetting("Place delay", 2.0, 1.0, 10.0, 1.0, "Tick delay between barrier placements"));
    private int tickGate;

    public AutoBarrierModule() {
        super("AutoBarrier", "Automatically places barriers around you (Minehut).", Category.WORLD);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null || client.interactionManager == null) return;
        if (++tickGate < placeDelay.get().intValue()) return;
        tickGate = 0;

        int barrierSlot = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isOf(Items.BARRIER)) {
                barrierSlot = i;
                break;
            }
        }
        if (barrierSlot == -1) return;

        int r = radius.get().intValue();
        BlockPos center = client.player.getBlockPos();
        int prevSlot = client.player.getInventory().getSelectedSlot();
        Runnable restore = GhostSwap.silentSelect(barrierSlot);
        if (restore == null) {
            client.player.getInventory().setSelectedSlot(barrierSlot);
        }

        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (x == 0 && z == 0) continue;
                BlockPos pos = center.add(x, 0, z);
                if (!client.world.getBlockState(pos).isReplaceable()) continue;
                if (!client.world.getBlockState(pos.up()).isReplaceable()) continue;
                BlockPos placePos = pos;
                Vec3d hitVec = Vec3d.ofCenter(placePos);
                BlockHitResult hit = new BlockHitResult(hitVec, Direction.UP, placePos, false);
                ActionResult result = client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND, hit);
                if (result.isAccepted()) {
                    client.player.swingHand(Hand.MAIN_HAND);
                }
            }
        }

        if (restore != null) {
            restore.run();
        } else {
            client.player.getInventory().setSelectedSlot(prevSlot);
        }
    }
}
