package com.astraclient.mixin;

import com.astraclient.module.impl.visual.AntiFlameModule;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class AntiFlameMixin {
    @Inject(method = "renderMiscOverlays", at = @At("HEAD"), cancellable = true)
    private void onRenderMiscOverlays(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        AntiFlameModule mod = AntiFlameModule.getInstance();
        if (mod != null && mod.enabled()) {
            ci.cancel();
        }
    }
}
