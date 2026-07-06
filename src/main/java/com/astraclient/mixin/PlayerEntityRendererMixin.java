package com.astraclient.mixin;

import com.astraclient.module.impl.combat.KillAuraModule;
import com.astraclient.rotation.RotationManager;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V", at = @At("RETURN"))
    private void onUpdateRenderState(LivingEntity entity, LivingEntityRenderState state, float tickDelta, CallbackInfo ci) {
        if (!(entity instanceof ClientPlayerEntity)) return;
        if (!(state instanceof PlayerEntityRenderState playerState)) return;

        KillAuraModule killAura = KillAuraModule.getInstance();
        if (killAura != null && killAura.areRotationsEnabled()) {
            state.bodyYaw = RotationManager.serverYaw();
            state.relativeHeadYaw = 0.0f;
            state.pitch = -RotationManager.serverPitch();
        }
    }
}
