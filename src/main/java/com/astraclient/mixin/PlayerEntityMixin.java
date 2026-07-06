package com.astraclient.mixin;

import com.astraclient.module.impl.combat.ReachModule;
import com.astraclient.module.impl.player.FastMineModule;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {
    @Inject(method = "getBlockBreakingSpeed", at = @At("RETURN"), cancellable = true)
    private void onGetBlockBreakingSpeed(BlockState block, CallbackInfoReturnable<Float> cir) {
        FastMineModule module = FastMineModule.getInstance();
        if (module != null && module.enabled()) {
            cir.setReturnValue(cir.getReturnValueF() * (float) module.getMultiplier());
        }
    }

    @Inject(method = "getBlockInteractionRange", at = @At("RETURN"), cancellable = true)
    private void onGetBlockInteractionRange(CallbackInfoReturnable<Double> cir) {
        ReachModule module = ReachModule.getInstance();
        if (module != null && module.enabled()) {
            cir.setReturnValue(cir.getReturnValueD() + module.getBlockRangeIncrease());
        }
    }

    @Inject(method = "getEntityInteractionRange", at = @At("RETURN"), cancellable = true)
    private void onGetEntityInteractionRange(CallbackInfoReturnable<Double> cir) {
        ReachModule module = ReachModule.getInstance();
        if (module != null && module.enabled()) {
            cir.setReturnValue(cir.getReturnValueD() + module.getEntityRangeIncrease());
        }
    }
}
