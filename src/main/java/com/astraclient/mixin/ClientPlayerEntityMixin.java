package com.astraclient.mixin;

import com.astraclient.module.impl.combat.KillAuraModule;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerEntity.class)
public class ClientPlayerEntityMixin {

    @Inject(method = "sendMovementPackets", at = @At("HEAD"))
    private void astra_onPreSendMovement(CallbackInfo ci) {
        KillAuraModule ka = KillAuraModule.getInstance();
        if (ka != null && ka.enabled()) {
            ka.onPreSendMovement();
        }
    }

    @Inject(method = "sendMovementPackets", at = @At("RETURN"))
    private void astra_onPostSendMovement(CallbackInfo ci) {
        KillAuraModule ka = KillAuraModule.getInstance();
        if (ka != null && ka.enabled()) {
            ka.onPostSendMovement();
        }
    }
}
