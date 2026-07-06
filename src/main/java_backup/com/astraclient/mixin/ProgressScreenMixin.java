package com.astraclient.mixin;

import com.astraclient.gui.LoadingState;
import net.minecraft.class_332;
import net.minecraft.class_435;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(class_435.class)
public abstract class ProgressScreenMixin {
    @Shadow private int field_2542;
    @Shadow private boolean field_2543;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void onRender(class_332 context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        LoadingState.reset();
        if (field_2543) {
            LoadingState.updateProgress(1f);
        } else {
            LoadingState.updateProgress(field_2542 / 100f);
        }
        LoadingState.setTaskText("Loading...");
        LoadingState.render(context, mouseX, mouseY, delta, (class_435)(Object)this);
        ci.cancel();
    }
}
