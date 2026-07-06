package com.astraclient.mixin;

import com.astraclient.module.impl.world.FakeBlockManager;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public abstract class WorldMixin {
    @Inject(method = "getBlockState", at = @At("HEAD"), cancellable = true)
    private void onGetBlockState(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world != null && client.world == (Object) this) {
            FakeBlockManager fbm = FakeBlockManager.getInstance();
            BlockState fake = fbm.getBlock(pos);
            if (fake != null) {
                cir.setReturnValue(fake);
            }
        }
    }
}
