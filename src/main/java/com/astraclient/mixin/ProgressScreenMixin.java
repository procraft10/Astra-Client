package com.astraclient.mixin;

import com.astraclient.gui.LoadingState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ProgressScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ProgressScreen.class)
public abstract class ProgressScreenMixin {
    @Shadow private int progress;
    @Shadow private boolean done;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void onRender(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (done) {
            LoadingState.updateProgress(1f);
        } else {
            LoadingState.updateProgress(progress / 100f);
        }
        LoadingState.setTaskText("Loading...");
        LoadingState.render(context, mouseX, mouseY, delta, (ProgressScreen)(Object)this);
        ci.cancel();
    }
}
