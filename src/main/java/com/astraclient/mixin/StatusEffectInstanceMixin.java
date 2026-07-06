package com.astraclient.mixin;

import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StatusEffectInstance.class)
public class StatusEffectInstanceMixin {
    @Inject(method = "shouldShowIcon", at = @At("HEAD"), cancellable = true)
    private void onShouldShowIcon(CallbackInfoReturnable<Boolean> cir) {
        if (((StatusEffectInstance)(Object)this).getEffectType() == StatusEffects.NIGHT_VISION) {
            cir.setReturnValue(false);
        }
    }
}
