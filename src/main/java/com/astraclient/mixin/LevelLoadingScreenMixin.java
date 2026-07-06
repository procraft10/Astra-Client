package com.astraclient.mixin;

import com.astraclient.gui.LoadingState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLoadingScreen.class)
public abstract class LevelLoadingScreenMixin {
    @Shadow private float loadProgress;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void onRender(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        LoadingState.updateProgress(loadProgress);
        LoadingState.setTaskText("Loading world...");
        LoadingState.render(context, mouseX, mouseY, delta, (LevelLoadingScreen)(Object)this);
        ci.cancel();
    }
}
