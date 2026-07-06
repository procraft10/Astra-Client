package com.astraclient.mixin;

import com.astraclient.module.impl.combat.NoScreenShakeModule;
import com.astraclient.module.impl.visual.ZoomModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "renderWorld", at = @At("HEAD"))
    private void onRenderWorld(RenderTickCounter tickCounter, CallbackInfo ci) {
        NoScreenShakeModule module = NoScreenShakeModule.getInstance();
        if (module != null && module.enabled()) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null && client.player.hurtTime > 0) {
                client.player.hurtTime = 0;
            }
        }
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void onGetFov(Camera camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        ZoomModule zoom = ZoomModule.getInstance();
        if (zoom != null && zoom.enabled()) {
            cir.setReturnValue(cir.getReturnValue() / zoom.getZoomFactor(tickDelta));
        }
    }
}
