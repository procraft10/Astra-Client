package com.astraclient.mixin;

import com.astraclient.module.impl.combat.CancelInteractModule;
import com.astraclient.module.impl.combat.KillAuraModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class CancelInteractMixin {
    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void onDoItemUse(CallbackInfo ci) {
        CancelInteractModule cancel = CancelInteractModule.getInstance();
        if (cancel == null || !cancel.enabled()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null) return;

        boolean holdingPearl = player.getMainHandStack().isOf(Items.ENDER_PEARL);

        KillAuraModule killAura = KillAuraModule.getInstance();
        boolean hasTarget = killAura != null && killAura.hasTarget();

        if (cancel.shouldCancel(holdingPearl, hasTarget)) {
            ci.cancel();
        }
    }
}
