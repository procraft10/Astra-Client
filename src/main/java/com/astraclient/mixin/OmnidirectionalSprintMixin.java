package com.astraclient.mixin;

import com.astraclient.module.impl.movement.AutoSprintModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerEntity.class)
public abstract class OmnidirectionalSprintMixin {
    @Inject(method = "tickMovement", at = @At("TAIL"))
    private void onTickMovement(CallbackInfo ci) {
        AutoSprintModule module = AutoSprintModule.getInstance();
        if (module == null || !module.enabled() || !module.isOmniMode()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        boolean anyMove = client.options.forwardKey.isPressed()
            || client.options.backKey.isPressed()
            || client.options.leftKey.isPressed()
            || client.options.rightKey.isPressed();

        if (anyMove && !client.player.isSneaking() && !client.player.horizontalCollision) {
            client.player.setSprinting(true);
        }
    }
}
